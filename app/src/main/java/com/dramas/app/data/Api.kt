package com.dramas.app.data

import com.dramas.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Client de l'API du site admin (voir dossier server/). L'URL vient de BuildConfig.API_URL. */
object Api {
    private val base: String get() = BuildConfig.API_URL.trimEnd('/')

    private fun http(method: String, path: String, body: String? = null): Pair<Int, String> {
        val c = URL(base + path).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 8000
        c.readTimeout = 10000
        c.setRequestProperty("Accept", "application/json")
        if (body != null) {
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(body.toByteArray()) }
        }
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
        c.disconnect()
        return code to text
    }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

    suspend fun catalog(): Catalog = withContext(Dispatchers.IO) {
        val (code, text) = http("GET", "/api/catalog")
        if (code != 200) error("Serveur indisponible ($code)")
        val root = JSONObject(text)
        val cfg = root.getJSONObject("config")
        val config = AppConfig(
            genres = cfg.optJSONArray("genres")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
            adDailyCap = cfg.optInt("adDailyCap", 0),
            checkinRewards = cfg.optJSONArray("checkinRewards")?.let { a -> (0 until a.length()).map { a.getInt(it) } } ?: emptyList(),
            packs = cfg.optJSONArray("packs")?.objects()?.map {
                TokenPack(it.optString("id"), it.optInt("tokens"), it.optInt("bonus"), it.optDouble("priceUsd"), it.optString("label").ifBlank { null })
            } ?: emptyList(),
            vipPlans = cfg.optJSONArray("vipPlans")?.objects()?.map {
                VipPlan(it.optString("id"), it.optString("name"), it.optInt("days", 7), it.optDouble("priceUsd"))
            } ?: emptyList(),
        )
        val series = root.optJSONArray("series")?.objects()?.map { s ->
            Series(
                id = s.getInt("id"),
                title = s.optString("title"),
                genre = s.optString("genre"),
                synopsis = s.optString("synopsis"),
                badge = s.optString("badge").ifBlank { null },
                posterUrl = s.optString("posterUrl"),
                bannerUrl = s.optString("bannerUrl"),
                likes = s.optInt("likes"),
                featured = s.optBoolean("featured"),
                episodes = s.optJSONArray("episodes")?.objects()?.map { e ->
                    Episode(e.optInt("number"), e.optString("title"), e.optString("videoUrl"), e.optInt("price"))
                } ?: emptyList(),
            )
        } ?: emptyList()
        Catalog(config, series)
    }

    /** Retourne le nombre de jetons offerts, ou une erreur avec le message du serveur. */
    suspend fun redeem(code: String, deviceId: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject().put("code", code).put("deviceId", deviceId).toString()
            val (status, text) = http("POST", "/api/promo/redeem", body)
            val j = JSONObject(text)
            if (status == 200) j.getInt("reward") else error(j.optString("error", "Erreur"))
        }
    }
}

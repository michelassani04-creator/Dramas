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

    private fun JSONArray.strings(): List<String> = (0 until length()).map { optString(it) }

    suspend fun catalog(): Catalog = withContext(Dispatchers.IO) {
        val (code, text) = http("GET", "/api/catalog")
        if (code != 200) error("Serveur indisponible ($code)")
        val root = JSONObject(text)
        val cfg = root.getJSONObject("config")
        val config = AppConfig(
            genres = cfg.optJSONArray("genres")?.strings() ?: emptyList(),
            adDailyCap = cfg.optInt("adDailyCap", 0),
            checkinRewards = cfg.optJSONArray("checkinRewards")?.let { a -> (0 until a.length()).map { a.getInt(it) } } ?: emptyList(),
            packs = cfg.optJSONArray("packs")?.objects()?.map {
                TokenPack(it.optString("id"), it.optInt("tokens"), it.optInt("bonus"), it.optDouble("priceUsd"), it.optString("label").ifBlank { null })
            } ?: emptyList(),
            vipPlans = cfg.optJSONArray("vipPlans")?.objects()?.map {
                VipPlan(
                    it.optString("id"), it.optString("name"), it.optInt("days", 7), it.optDouble("priceUsd"),
                    it.optDouble("compareUsd", 0.0), it.optString("badge"), it.optBoolean("withAds"), it.optString("note"),
                )
            } ?: emptyList(),
            categoryGroups = cfg.optJSONArray("categoryGroups")?.let { a ->
                (0 until a.length()).mapNotNull { i -> a.optJSONArray(i)?.strings()?.filter { it.isNotBlank() } }
            }?.filter { it.isNotEmpty() } ?: emptyList(),
            topSections = cfg.optJSONArray("topSections")?.strings() ?: emptyList(),
            chestPoints = cfg.optInt("chestPoints", 0),
            tasks = cfg.optJSONArray("tasks")?.objects()?.map {
                RewardTask(it.optString("id"), it.optString("title"), it.optInt("reward"), it.optString("kind"), it.optString("url"), it.optInt("limit"))
            } ?: emptyList(),
            pointItems = cfg.optJSONArray("pointItems")?.objects()?.map {
                PointItem(it.optString("id"), it.optString("title"), it.optInt("points"), it.optInt("days"))
            } ?: emptyList(),
            termsUrl = cfg.optString("termsUrl"),
            privacyUrl = cfg.optString("privacyUrl"),
            supportEmail = cfg.optString("supportEmail"),
            supportUrl = cfg.optString("supportUrl"),
            onboarding = cfg.optJSONArray("onboarding")?.objects()?.map {
                OnboardingSlide(it.optString("title"), it.optString("text"))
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
                tags = s.optJSONArray("tags")?.strings()?.filter { it.isNotBlank() } ?: emptyList(),
                studio = s.optString("studio"),
                dubbed = s.optBoolean("dubbed"),
                anime = s.optBoolean("anime"),
                vipOnly = s.optBoolean("vipOnly"),
                audience = s.optString("audience"),
                comingSoon = s.optBoolean("comingSoon"),
                releaseAt = s.optString("releaseAt"),
                offerPercent = s.optInt("offerPercent"),
                views = s.optInt("views"),
                viewsDay = s.optInt("viewsDay"),
                viewsWeek = s.optInt("viewsWeek"),
                viewsMonth = s.optInt("viewsMonth"),
                viewsYear = s.optInt("viewsYear"),
            )
        } ?: emptyList()
        Catalog(config, series)
    }

    /** Compte une vue (le serveur dédoublonne par appareil, série et jour). Échec silencieux. */
    suspend fun view(seriesId: Int, deviceId: String) {
        withContext(Dispatchers.IO) {
            runCatching {
                http("POST", "/api/view", JSONObject().put("seriesId", seriesId).put("deviceId", deviceId).toString())
            }
        }
    }

    /** Diagnostic réseau : durée de l'appel /health en ms, ou null si injoignable. */
    suspend fun ping(): Long? = withContext(Dispatchers.IO) {
        runCatching {
            val t = System.currentTimeMillis()
            val (code, _) = http("GET", "/health")
            if (code == 200) System.currentTimeMillis() - t else null
        }.getOrNull()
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

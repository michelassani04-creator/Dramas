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

    private fun http(method: String, path: String, body: String? = null, token: String? = null): Pair<Int, String> {
        val c = URL(base + path).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 8000
        c.readTimeout = 10000
        c.setRequestProperty("Accept", "application/json")
        if (!token.isNullOrEmpty()) c.setRequestProperty("Authorization", "Bearer $token")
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
            simulatedPurchases = cfg.optBoolean("simulatedPurchases"),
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

    private fun call(method: String, path: String, body: JSONObject? = null, token: String? = null): JSONObject {
        val (code, text) = http(method, path, body?.toString(), token)
        val j = runCatching { JSONObject(text) }.getOrElse { JSONObject() }
        if (code !in 200..299) throw ApiException(code, j.optString("error", "Erreur ($code)"))
        return j
    }

    private fun parseMe(j: JSONObject): Me {
        val counts = HashMap<String, Int>()
        j.optJSONObject("dayCounts")?.let { o -> o.keys().forEach { k -> counts[k] = o.optInt(k) } }
        return Me(
            uid = j.optInt("uid"),
            email = j.optString("email"),
            paid = j.optInt("paid"),
            bonus = j.optInt("bonus"),
            points = j.optInt("points"),
            vipUntil = j.optString("vipUntil"),
            unlocked = j.optJSONArray("unlocked")?.strings() ?: emptyList(),
            checkinDay = j.optInt("checkinDay"),
            lastCheckin = j.optString("lastCheckin"),
            lastChest = j.optString("lastChest"),
            dayCounts = counts,
            doneTasks = j.optJSONArray("doneTasks")?.strings() ?: emptyList(),
            adsToday = j.optInt("adsToday"),
            tx = j.optJSONArray("tx")?.strings() ?: emptyList(),
            conso = j.optJSONArray("conso")?.strings() ?: emptyList(),
        )
    }

    private fun meOf(j: JSONObject): Me = parseMe(j.getJSONObject("me"))

    suspend fun guest(deviceId: String): Pair<String, Me> = withContext(Dispatchers.IO) {
        val j = call("POST", "/api/auth/guest", JSONObject().put("deviceId", deviceId))
        j.getString("token") to meOf(j)
    }

    suspend fun login(email: String, password: String, deviceId: String): Pair<String, Me> = withContext(Dispatchers.IO) {
        val j = call("POST", "/api/auth/login", JSONObject().put("email", email).put("password", password).put("deviceId", deviceId))
        j.getString("token") to meOf(j)
    }

    suspend fun register(token: String, email: String, password: String): Me = withContext(Dispatchers.IO) {
        meOf(call("POST", "/api/auth/register", JSONObject().put("email", email).put("password", password), token))
    }

    suspend fun logout(token: String) {
        withContext(Dispatchers.IO) { runCatching { call("POST", "/api/auth/logout", JSONObject(), token) } }
    }

    suspend fun me(token: String): Me = withContext(Dispatchers.IO) { meOf(call("GET", "/api/me", null, token)) }

    suspend fun unlock(token: String, seriesId: Int, episode: Int, ad: Boolean): Me = withContext(Dispatchers.IO) {
        meOf(call("POST", "/api/unlock", JSONObject().put("seriesId", seriesId).put("episode", episode).put("ad", ad), token))
    }

    suspend fun checkin(token: String): Me = withContext(Dispatchers.IO) { meOf(call("POST", "/api/checkin", JSONObject(), token)) }

    suspend fun chest(token: String): Me = withContext(Dispatchers.IO) { meOf(call("POST", "/api/chest", JSONObject(), token)) }

    suspend fun exchange(token: String, itemId: String): Me = withContext(Dispatchers.IO) {
        meOf(call("POST", "/api/exchange", JSONObject().put("itemId", itemId), token))
    }

    suspend fun task(token: String, taskId: String): Me = withContext(Dispatchers.IO) {
        meOf(call("POST", "/api/task", JSONObject().put("taskId", taskId), token))
    }

    suspend fun purchase(token: String, kind: String, id: String): Me = withContext(Dispatchers.IO) {
        meOf(call("POST", "/api/purchase", JSONObject().put("kind", kind).put("id", id), token))
    }

    /** Retourne la récompense et, si le serveur l'a créditée, le portefeuille à jour. */
    suspend fun redeem(code: String, deviceId: String, token: String): Result<Pair<Int, Me?>> = withContext(Dispatchers.IO) {
        runCatching {
            val j = call("POST", "/api/promo/redeem", JSONObject().put("code", code).put("deviceId", deviceId), token)
            j.getInt("reward") to j.optJSONObject("me")?.let { parseMe(it) }
        }
    }
}

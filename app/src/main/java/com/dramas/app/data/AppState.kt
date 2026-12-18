package com.dramas.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.dramas.app.BuildConfig
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.abs

/**
 * État de l'application. Le catalogue, les prix, les packs, le VIP et la config viennent du site admin.
 * Le portefeuille (jetons, points, VIP, épisodes débloqués) vit sur le SERVEUR : l'app affiche une copie
 * et applique chaque action tout de suite ; la réponse du serveur fait foi et remplace la copie.
 * Achats et publicités : simulés seulement si la version est « debug » ET que le serveur l'autorise.
 */
class AppState(context: Context) {
    private val sp = context.getSharedPreferences("dramas", Context.MODE_PRIVATE)

    val simulate: Boolean get() = BuildConfig.DEBUG && config.simulatedPurchases

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** Message du serveur à afficher (ex. « Jetons insuffisants »). */
    var notice by mutableStateOf<String?>(null)

    // ---------- Données du serveur ----------
    var config by mutableStateOf(AppConfig.EMPTY)
        private set
    var catalog by mutableStateOf<List<Series>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var loadError by mutableStateOf<String?>(null)
        private set

    suspend fun refresh() {
        loading = true
        try {
            val c = Api.catalog()
            config = c.config
            catalog = c.series
            loadError = null
        } catch (e: Exception) {
            loadError = "Impossible de joindre le serveur"
        } finally {
            loading = false
        }
        syncSession()
    }

    // ---------- Identité ----------
    var deviceId: String = sp.getString("deviceId", null)
        ?: UUID.randomUUID().toString().also { sp.edit().putString("deviceId", it).apply() }
        private set
    var authToken by mutableStateOf(sp.getString("token", "") ?: "")
        private set
    var email by mutableStateOf(sp.getString("email", "") ?: "")
        private set
    var uid by mutableIntStateOf(sp.getInt("uid", 0))
        private set
    /** Vrai quand l'appareil a une session serveur (nécessaire pour dépenser ou gagner des jetons). */
    val ready: Boolean get() = authToken.isNotEmpty()
    val userId: String get() = if (uid > 0) uid.toString() else (abs(deviceId.hashCode()) % 900000 + 100000).toString()

    // ---------- Portefeuille local ----------
    var paidTokens by mutableIntStateOf(sp.getInt("paid", 0))
        private set
    var bonusTokens by mutableIntStateOf(sp.getInt("bonus", 0))
        private set
    val tokens: Int get() = paidTokens + bonusTokens

    var vipUntil by mutableStateOf(sp.getString("vipUntil", "") ?: "")
        private set
    val vip: Boolean get() = vipUntil.isNotEmpty() && vipUntil >= serverDay()
    var points by mutableIntStateOf(sp.getInt("points", 0))
        private set
    var onboarded by mutableStateOf(sp.getBoolean("onboarded", false))
        private set

    fun finishOnboarding() {
        onboarded = true
        sp.edit().putBoolean("onboarded", true).apply()
    }

    var lastChest by mutableStateOf(sp.getString("lastChest", "") ?: "")
        private set
    val canOpenChest: Boolean get() = config.chestPoints > 0 && lastChest != serverDay()
    /** Compteurs du jour des tâches à limite quotidienne (id -> nombre). */
    val dayCounts = mutableStateMapOf<String, Int>().apply {
        load("dayCounts").forEach {
            val p = it.split("=")
            val n = p.getOrNull(1)?.toIntOrNull()
            if (p.size == 2 && n != null) put(p[0], n)
        }
    }
    val reminders = mutableStateListOf<Int>().apply { addAll(load("reminders").mapNotNull { it.toIntOrNull() }) }
    val followedStudios = mutableStateListOf<String>().apply { addAll(load("studios")) }
    var autoUnlock by mutableStateOf(sp.getBoolean("auto", false))
        private set
    var adsUnlockToday by mutableIntStateOf(sp.getInt("adsUnlock", 0))
        private set
    var adsTaskToday by mutableIntStateOf(sp.getInt("adsTask", 0))
        private set
    var checkinDay by mutableIntStateOf(sp.getInt("checkinDay", 0))
        private set
    var lastCheckin by mutableStateOf(sp.getString("lastCheckin", "") ?: "")
        private set

    val unlocked = mutableStateListOf<String>().apply { addAll(load("unlocked")) }
    val favorites = mutableStateListOf<Int>().apply { addAll(load("fav").mapNotNull { it.toIntOrNull() }) }
    val liked = mutableStateListOf<Int>().apply { addAll(load("liked").mapNotNull { it.toIntOrNull() }) }
    val doneTasks = mutableStateListOf<String>().apply { addAll(load("tasks")) }
    val history = mutableStateListOf<Pair<Int, Int>>().apply {
        addAll(load("history").mapNotNull {
            val p = it.split(":")
            val a = p.getOrNull(0)?.toIntOrNull()
            val b = p.getOrNull(1)?.toIntOrNull()
            if (p.size == 2 && a != null && b != null) a to b else null
        })
    }
    val transactions = mutableStateListOf<String>().apply { addAll(load("tx")) }
    val consumption = mutableStateListOf<String>().apply { addAll(load("conso")) }

    private val histDates = HashMap<Int, String>().apply {
        load("hdates").forEach {
            val p = it.split("|")
            val id = p.getOrNull(0)?.toIntOrNull()
            if (id != null && p.size == 2) put(id, p[1])
        }
    }

    fun watchedDate(id: Int): String = histDates[id] ?: ""

    private val seen = HashMap<Int, Int>().apply {
        load("seen").forEach {
            val p = it.split(":")
            val id = p.getOrNull(0)?.toIntOrNull()
            val c = p.getOrNull(1)?.toIntOrNull()
            if (id != null && c != null) put(id, c)
        }
    }

    /** Mémorise le nombre d'épisodes vus pour pouvoir signaler les nouveautés. */
    fun markSeen(s: Series) {
        if (seen[s.id] != s.episodes.size) {
            seen[s.id] = s.episodes.size
            sp.edit().putString("seen", seen.entries.joinToString("\n") { "${it.key}:${it.value}" }).apply()
        }
    }

    fun hasNew(s: Series): Boolean {
        val c = seen[s.id] ?: return false
        return s.episodes.size > c
    }

    init {
        val today = today()
        if (sp.getString("day", "") != today) {
            adsUnlockToday = 0
            adsTaskToday = 0
            dayCounts.clear()
            sp.edit().putString("day", today).apply()
            persist()
        }
    }

    private fun today() = LocalDate.now().toString()
    /** Jour UTC : c'est celui du serveur pour les connexions quotidiennes, le coffre et le VIP. */
    private fun serverDay() = LocalDate.now(ZoneOffset.UTC).toString()
    private fun load(key: String): List<String> =
        (sp.getString(key, "") ?: "").split("\n").filter { it.isNotBlank() }

    private fun persist() {
        sp.edit()
            .putInt("paid", paidTokens)
            .putInt("bonus", bonusTokens)
            .putString("vipUntil", vipUntil)
            .putInt("points", points)
            .putString("lastChest", lastChest)
            .putString("dayCounts", dayCounts.entries.joinToString("\n") { "${it.key}=${it.value}" })
            .putString("reminders", reminders.joinToString("\n"))
            .putString("studios", followedStudios.joinToString("\n"))
            .putBoolean("auto", autoUnlock)
            .putInt("adsUnlock", adsUnlockToday)
            .putInt("adsTask", adsTaskToday)
            .putInt("checkinDay", checkinDay)
            .putString("lastCheckin", lastCheckin)
            .putString("unlocked", unlocked.joinToString("\n"))
            .putString("fav", favorites.joinToString("\n"))
            .putString("liked", liked.joinToString("\n"))
            .putString("tasks", doneTasks.joinToString("\n"))
            .putString("history", history.joinToString("\n") { "${it.first}:${it.second}" })
            .putString("tx", transactions.joinToString("\n"))
            .putString("conso", consumption.joinToString("\n"))
            .putString("hdates", histDates.entries.joinToString("\n") { "${it.key}|${it.value}" })
            .apply()
    }

    // ---------- Épisodes ----------
    private fun key(s: Series, ep: Int) = "${s.id}:$ep"

    /** Prix réel : applique la réduction du jour (offerPercent) définie dans le site admin. */
    fun price(s: Series, ep: Int): Int {
        val base = s.episode(ep)?.price ?: 0
        if (base == 0 || s.offerPercent <= 0) return base
        return maxOf(1, base * (100 - s.offerPercent) / 100)
    }

    /** Série réservée aux VIP (réglage du site admin). */
    fun requiresVip(s: Series): Boolean = s.vipOnly && !vip

    fun isUnlocked(s: Series, ep: Int): Boolean {
        val e = s.episode(ep) ?: return false
        if (vip) return true
        if (s.vipOnly) return false
        return e.price == 0 || key(s, ep) in unlocked
    }

    private fun spend(n: Int): Boolean {
        if (tokens < n) return false
        val fromBonus = minOf(bonusTokens, n)
        bonusTokens -= fromBonus
        paidTokens -= (n - fromBonus)
        return true
    }

    // ---------- Session et synchronisation avec le serveur ----------
    private fun applyMe(m: Me) {
        uid = m.uid
        email = m.email
        paidTokens = m.paid
        bonusTokens = m.bonus
        points = m.points
        vipUntil = m.vipUntil
        lastChest = m.lastChest
        checkinDay = m.checkinDay
        lastCheckin = m.lastCheckin
        adsUnlockToday = m.adsToday
        unlocked.clear(); unlocked.addAll(m.unlocked)
        doneTasks.clear(); doneTasks.addAll(m.doneTasks)
        dayCounts.clear(); dayCounts.putAll(m.dayCounts)
        transactions.clear(); transactions.addAll(m.tx)
        consumption.clear(); consumption.addAll(m.conso)
        persist()
        sp.edit().putInt("uid", m.uid).putString("email", m.email).apply()
    }

    private fun setToken(t: String) {
        authToken = t
        sp.edit().putString("token", t).apply()
    }

    /** Ouvre (ou reprend) la session invité de cet appareil et recharge le portefeuille. */
    suspend fun syncSession() {
        try {
            if (authToken.isNotEmpty()) {
                try {
                    applyMe(Api.me(authToken))
                    return
                } catch (e: ApiException) {
                    if (e.code != 401) return
                }
            }
            val (t, m) = Api.guest(deviceId)
            setToken(t)
            applyMe(m)
        } catch (e: Exception) {
            // hors ligne : on garde la copie locale
        }
    }

    /** Envoie une action au serveur ; sa réponse remplace l'affichage optimiste. */
    private fun remote(block: suspend (String) -> Me) {
        val t = authToken
        scope.launch {
            try {
                applyMe(block(t))
            } catch (e: ApiException) {
                notice = e.message
                syncSession()
            } catch (e: Exception) {
                syncSession()
            }
        }
    }

    fun consumeNotice() { notice = null }

    suspend fun register(email: String, password: String): String? = try {
        applyMe(Api.register(authToken, email.trim(), password)); null
    } catch (e: ApiException) {
        e.message ?: "Erreur"
    } catch (e: Exception) {
        "Serveur injoignable"
    }

    suspend fun login(email: String, password: String): String? = try {
        val (t, m) = Api.login(email.trim(), password, deviceId)
        setToken(t)
        applyMe(m)
        null
    } catch (e: ApiException) {
        e.message ?: "Erreur"
    } catch (e: Exception) {
        "Serveur injoignable"
    }

    /** Quitte le compte : nouvel identifiant d'appareil, donc nouvelle session invité vierge. */
    suspend fun logout() {
        val t = authToken
        if (t.isNotEmpty()) Api.logout(t)
        newDevice()
        syncSession()
    }

    private fun newDevice() {
        deviceId = UUID.randomUUID().toString()
        authToken = ""; uid = 0; email = ""
        paidTokens = 0; bonusTokens = 0; points = 0; vipUntil = ""; lastChest = ""
        checkinDay = 0; lastCheckin = ""; adsUnlockToday = 0
        unlocked.clear(); doneTasks.clear(); dayCounts.clear(); transactions.clear(); consumption.clear()
        sp.edit().putString("deviceId", deviceId).putString("token", "").putString("email", "").putInt("uid", 0).apply()
        persist()
    }

    // ---------- Actions du portefeuille (affichage immédiat, validation par le serveur) ----------
    fun unlock(s: Series, ep: Int): Boolean {
        if (isUnlocked(s, ep)) return true
        if (!ready || s.vipOnly) return false
        val cost = price(s, ep)
        if (!spend(cost)) return false
        unlocked.add(key(s, ep))
        consumption.add(0, "${today()} · ${s.title} · Ép. $ep · -$cost jetons")
        remote { Api.unlock(it, s.id, ep, false) }
        return true
    }

    fun unlockWithAd(s: Series, ep: Int): Boolean {
        if (!ready || !simulate || s.vipOnly || adsUnlockToday >= config.adDailyCap) return false
        adsUnlockToday += 1
        unlocked.add(key(s, ep))
        consumption.add(0, "${today()} · ${s.title} · Ép. $ep · publicité")
        remote { Api.unlock(it, s.id, ep, true) }
        return true
    }

    fun buyPack(p: TokenPack): Boolean {
        if (!ready || !simulate) return false
        paidTokens += p.tokens
        bonusTokens += p.bonus
        remote { Api.purchase(it, "pack", p.id) }
        return true
    }

    private fun extendVip(days: Int) {
        val start = if (vip) LocalDate.parse(vipUntil) else LocalDate.now(ZoneOffset.UTC)
        vipUntil = start.plusDays(days.toLong()).toString()
    }

    fun activateVip(plan: VipPlan): Boolean {
        if (!ready || !simulate) return false
        extendVip(plan.days)
        remote { Api.purchase(it, "vip", plan.id) }
        return true
    }

    fun changeAutoUnlock(v: Boolean) { autoUnlock = v; persist() }

    // ---------- Récompenses ----------
    val canCheckin: Boolean get() = lastCheckin != serverDay() && config.checkinRewards.isNotEmpty()

    fun claimCheckin(): Int {
        if (!ready || !canCheckin) return 0
        val rewards = config.checkinRewards
        val reward = rewards[checkinDay % rewards.size]
        bonusTokens += reward
        checkinDay += 1
        lastCheckin = serverDay()
        remote { Api.checkin(it) }
        return reward
    }

    /** Code promo : validé et crédité par le serveur. */
    suspend fun redeem(code: String): Result<Int> {
        val r = Api.redeem(code, deviceId, authToken)
        r.onSuccess { (reward, m) ->
            if (m != null) applyMe(m) else { bonusTokens += reward; persist() }
        }
        return r.map { it.first }
    }

    // ---------- Bibliothèque ----------
    fun toggleFavorite(id: Int) {
        if (id in favorites) favorites.remove(id) else favorites.add(id)
        persist()
    }

    fun toggleLike(id: Int) {
        if (id in liked) liked.remove(id) else liked.add(id)
        persist()
    }

    fun removeHistory(id: Int) { history.removeAll { it.first == id }; persist() }

    fun lastEpisode(id: Int): Int = history.firstOrNull { it.first == id }?.second ?: 1

    fun saveProgress(id: Int, ep: Int) {
        history.removeAll { it.first == id }
        history.add(0, id to ep)
        histDates[id] = today()
        persist()
    }

    // ---------- Récompenses configurables (site admin) ----------
    fun taskCount(t: RewardTask): Int =
        if (t.limit > 0) (dayCounts[t.id] ?: 0) else if (t.id in doneTasks) 1 else 0

    fun taskDone(t: RewardTask): Boolean = taskCount(t) >= (if (t.limit > 0) t.limit else 1)

    /** Valide une tâche. Le serveur applique les limites ; les pubs ne sont simulées qu'en version test. */
    fun runTask(t: RewardTask): Boolean {
        if (!ready || taskDone(t) || (t.kind == "ads" && !simulate)) return false
        if (t.limit > 0) dayCounts[t.id] = (dayCounts[t.id] ?: 0) + 1 else doneTasks.add(t.id)
        bonusTokens += t.reward
        remote { Api.task(it, t.id) }
        return true
    }

    fun openChest(): Int {
        if (!ready || !canOpenChest) return 0
        points += config.chestPoints
        lastChest = serverDay()
        remote { Api.chest(it) }
        return config.chestPoints
    }

    fun exchange(item: PointItem): Boolean {
        if (!ready || points < item.points || item.days <= 0) return false
        points -= item.points
        extendVip(item.days)
        remote { Api.exchange(it, item.id) }
        return true
    }

    fun isReminded(id: Int): Boolean = id in reminders

    /** Active ou retire le rappel d'une série à venir. Retourne les jetons offerts par les tâches « reserve ». */
    fun toggleReminder(id: Int): Int {
        if (id in reminders) {
            reminders.remove(id)
            persist()
            return 0
        }
        reminders.add(id)
        var gained = 0
        config.tasks.filter { it.kind == "reserve" }.forEach { if (runTask(it)) gained += it.reward }
        persist()
        return gained
    }

    fun toggleStudio(name: String) {
        if (name in followedStudios) followedStudios.remove(name) else followedStudios.add(name)
        persist()
    }

    // ---------- Statistiques ----------
    private val countedViews = HashSet<Int>()

    /** Signale une lecture au serveur (une seule fois par série et par session ; le serveur dédoublonne aussi). */
    suspend fun recordView(s: Series) {
        if (countedViews.add(s.id)) Api.view(s.id, deviceId)
    }

    /** Réinitialise l'appareil : données locales effacées et nouvelle session invité (l'ancien compte reste sur le serveur). */
    fun wipeLocalData() {
        val t = authToken
        if (t.isNotEmpty()) scope.launch { Api.logout(t) }
        history.clear(); favorites.clear(); liked.clear()
        histDates.clear(); seen.clear(); reminders.clear(); followedStudios.clear()
        autoUnlock = false
        onboarded = false
        newDevice()
        sp.edit()
            .putString("history", "").putString("fav", "").putString("liked", "")
            .putString("hdates", "").putString("seen", "").putString("reminders", "").putString("studios", "")
            .putBoolean("onboarded", false).putString("day", today())
            .apply()
        scope.launch { syncSession() }
    }
}

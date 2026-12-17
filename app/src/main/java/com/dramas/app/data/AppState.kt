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
import java.util.UUID
import kotlin.math.abs

/**
 * État de l'application. Le catalogue, les prix, les packs, le VIP et la config viennent du site admin.
 * Le portefeuille est encore LOCAL à l'appareil (comptes + serveur de jetons = phase suivante).
 * Les achats et publicités ne sont possibles qu'en version debug (simulation) tant que
 * Google Play Billing / les régies pub ne sont pas branchés.
 */
class AppState(context: Context) {
    private val sp = context.getSharedPreferences("dramas", Context.MODE_PRIVATE)

    val simulate: Boolean = BuildConfig.DEBUG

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
    }

    // ---------- Identité ----------
    val deviceId: String = sp.getString("deviceId", null)
        ?: UUID.randomUUID().toString().also { sp.edit().putString("deviceId", it).apply() }
    val userId: String get() = (abs(deviceId.hashCode()) % 900000 + 100000).toString()

    // ---------- Portefeuille local ----------
    var paidTokens by mutableIntStateOf(sp.getInt("paid", 0))
        private set
    var bonusTokens by mutableIntStateOf(sp.getInt("bonus", 0))
        private set
    val tokens: Int get() = paidTokens + bonusTokens

    var vipUntil by mutableStateOf(sp.getString("vipUntil", "") ?: "")
        private set
    val vip: Boolean get() = vipUntil.isNotEmpty() && vipUntil >= today()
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
    val canOpenChest: Boolean get() = config.chestPoints > 0 && lastChest != today()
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

    fun unlock(s: Series, ep: Int): Boolean {
        if (isUnlocked(s, ep)) return true
        if (s.vipOnly) return false
        val cost = price(s, ep)
        if (!spend(cost)) return false
        unlocked.add(key(s, ep))
        consumption.add(0, "${today()} · ${s.title} · Ép. $ep · -$cost jetons")
        persist()
        return true
    }

    fun unlockWithAd(s: Series, ep: Int): Boolean {
        if (!simulate || s.vipOnly || adsUnlockToday >= config.adDailyCap) return false
        adsUnlockToday += 1
        unlocked.add(key(s, ep))
        consumption.add(0, "${today()} · ${s.title} · Ép. $ep · publicité")
        persist()
        return true
    }

    // ---------- Achats (simulés en debug uniquement) ----------
    fun buyPack(p: TokenPack): Boolean {
        if (!simulate) return false
        paidTokens += p.tokens
        bonusTokens += p.bonus
        transactions.add(0, "${today()} · ${p.tokens}+${p.bonus} jetons · ${p.priceText} · SIMULÉ")
        persist()
        return true
    }

    private fun extendVip(days: Int) {
        val start = if (vip) LocalDate.parse(vipUntil) else LocalDate.now()
        vipUntil = start.plusDays(days.toLong()).toString()
    }

    fun activateVip(plan: VipPlan): Boolean {
        if (!simulate) return false
        extendVip(plan.days)
        transactions.add(0, "${today()} · ${plan.name} · ${plan.priceText} · SIMULÉ")
        persist()
        return true
    }

    fun changeAutoUnlock(v: Boolean) { autoUnlock = v; persist() }

    // ---------- Récompenses ----------
    val canCheckin: Boolean get() = lastCheckin != today() && config.checkinRewards.isNotEmpty()

    fun claimCheckin(): Int {
        if (!canCheckin) return 0
        val rewards = config.checkinRewards
        val reward = rewards[checkinDay % rewards.size]
        bonusTokens += reward
        checkinDay += 1
        lastCheckin = today()
        persist()
        return reward
    }

    fun watchAdTask(): Boolean {
        if (!simulate || adsTaskToday >= 5) return false
        adsTaskToday += 1
        bonusTokens += 10
        persist()
        return true
    }

    fun completeOnce(task: String, reward: Int): Boolean {
        if (!simulate || task in doneTasks) return false
        doneTasks.add(task)
        bonusTokens += reward
        persist()
        return true
    }

    /** Appelé après validation du code par le serveur. */
    fun grantPromo(code: String, reward: Int) {
        bonusTokens += reward
        transactions.add(0, "${today()} · Code $code · +$reward jetons")
        persist()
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

    /** Valide une tâche. Les récompenses ne sont créditées qu'en version test tant que rien n'est vérifié côté serveur. */
    fun runTask(t: RewardTask): Boolean {
        if (!simulate || taskDone(t)) return false
        if (t.limit > 0) dayCounts[t.id] = (dayCounts[t.id] ?: 0) + 1 else doneTasks.add(t.id)
        bonusTokens += t.reward
        persist()
        return true
    }

    fun openChest(): Int {
        if (!canOpenChest) return 0
        points += config.chestPoints
        lastChest = today()
        persist()
        return config.chestPoints
    }

    fun exchange(item: PointItem): Boolean {
        if (points < item.points || item.days <= 0) return false
        points -= item.points
        extendVip(item.days)
        transactions.add(0, "${today()} · ${item.title} · -${item.points} points")
        persist()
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

    fun wipeLocalData() {
        sp.edit().clear().apply()
        unlocked.clear(); favorites.clear(); liked.clear(); doneTasks.clear(); history.clear()
        transactions.clear(); consumption.clear(); histDates.clear(); seen.clear()
        dayCounts.clear(); reminders.clear(); followedStudios.clear()
        onboarded = false
        paidTokens = 0; bonusTokens = 0; points = 0; vipUntil = ""; lastChest = ""
        checkinDay = 0; lastCheckin = ""; adsUnlockToday = 0; adsTaskToday = 0; autoUnlock = false
        sp.edit().putString("deviceId", deviceId).putString("day", today()).apply()
    }
}

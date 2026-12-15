package com.dramas.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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

    var vip by mutableStateOf(sp.getBoolean("vip", false))
        private set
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
            .putBoolean("vip", vip)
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

    fun price(s: Series, ep: Int): Int = s.episode(ep)?.price ?: 0

    fun isUnlocked(s: Series, ep: Int): Boolean {
        val e = s.episode(ep) ?: return false
        return e.price == 0 || vip || key(s, ep) in unlocked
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
        val cost = price(s, ep)
        if (!spend(cost)) return false
        unlocked.add(key(s, ep))
        consumption.add(0, "${today()} · ${s.title} · Ép. $ep · -$cost jetons")
        persist()
        return true
    }

    fun unlockWithAd(s: Series, ep: Int): Boolean {
        if (!simulate || adsUnlockToday >= config.adDailyCap) return false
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

    fun activateVip(plan: VipPlan): Boolean {
        if (!simulate) return false
        vip = true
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
}

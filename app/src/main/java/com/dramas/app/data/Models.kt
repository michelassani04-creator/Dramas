package com.dramas.app.data

import java.time.LocalDate
import java.util.Locale

fun compact(n: Int): String = when {
    n >= 1_000_000 -> String.format(Locale.FRANCE, "%.1fM", n / 1_000_000f)
    n >= 1_000 -> String.format(Locale.FRANCE, "%.1fK", n / 1_000f)
    else -> n.toString()
}

fun usd(v: Double): String = String.format(Locale.FRANCE, "%.2f", v) + " $"

/** "2026-12-16T10:00" -> "16 déc." */
fun shortDate(iso: String): String {
    val d = runCatching { LocalDate.parse(iso.take(10)) }.getOrNull() ?: return ""
    val m = listOf("janv.", "févr.", "mars", "avr.", "mai", "juin", "juil.", "août", "sept.", "oct.", "nov.", "déc.")
    return "${d.dayOfMonth} ${m[d.monthValue - 1]}"
}

fun fullDate(iso: String): String {
    val d = runCatching { LocalDate.parse(iso.take(10)) }.getOrNull() ?: return ""
    return "${shortDate(iso)} ${d.year}"
}

data class Episode(val number: Int, val title: String, val videoUrl: String, val price: Int)

data class Series(
    val id: Int,
    val title: String,
    val genre: String,
    val synopsis: String,
    val badge: String?,
    val posterUrl: String,
    val bannerUrl: String,
    val likes: Int,
    val featured: Boolean,
    val episodes: List<Episode>,
    val tags: List<String> = emptyList(),
    val studio: String = "",
    val dubbed: Boolean = false,
    val anime: Boolean = false,
    val vipOnly: Boolean = false,
    val audience: String = "",
    val comingSoon: Boolean = false,
    val releaseAt: String = "",
    val offerPercent: Int = 0,
    val views: Int = 0,
    val viewsDay: Int = 0,
    val viewsWeek: Int = 0,
    val viewsMonth: Int = 0,
    val viewsYear: Int = 0,
) {
    fun episode(n: Int): Episode? = episodes.getOrNull(n - 1)

    val likesText: String get() = compact(likes)

    /** Étiquettes affichées sous le titre : tags du site admin, sinon les genres. */
    val chips: List<String>
        get() = (if (tags.isNotEmpty()) tags else genre.split(",").map { it.trim() }.filter { it.isNotEmpty() })

    /** Vrai si l'étiquette figure dans les genres ou les tags (insensible à la casse). */
    fun matches(label: String): Boolean {
        val l = label.trim().lowercase()
        if (l.isEmpty()) return true
        return genre.split(",").any { it.trim().lowercase() == l } || tags.any { it.trim().lowercase() == l }
    }

    fun viewsFor(period: Int): Int = when (period) {
        0 -> viewsDay
        1 -> viewsWeek
        2 -> viewsMonth
        else -> viewsYear
    }
}

data class TokenPack(val id: String, val tokens: Int, val bonus: Int, val priceUsd: Double, val label: String?) {
    val priceText: String get() = usd(priceUsd)
    val bonusPercent: Int get() = if (tokens > 0 && bonus > 0) (bonus * 100f / tokens).toInt() else 0
}

data class VipPlan(
    val id: String,
    val name: String,
    val days: Int,
    val priceUsd: Double,
    val compareUsd: Double = 0.0,
    val badge: String = "",
    val withAds: Boolean = false,
    val note: String = "",
) {
    val priceText: String get() = usd(priceUsd)
    val compareText: String get() = if (compareUsd > priceUsd) usd(compareUsd) else ""
}

data class RewardTask(val id: String, val title: String, val reward: Int, val kind: String, val url: String, val limit: Int)

data class PointItem(val id: String, val title: String, val points: Int, val days: Int)

/** Compte et portefeuille tels que le serveur les renvoie. */
data class Me(
    val uid: Int,
    val email: String,
    val paid: Int,
    val bonus: Int,
    val points: Int,
    val vipUntil: String,
    val unlocked: List<String>,
    val checkinDay: Int,
    val lastCheckin: String,
    val lastChest: String,
    val dayCounts: Map<String, Int>,
    val doneTasks: List<String>,
    val adsToday: Int,
    val tx: List<String>,
    val conso: List<String>,
)

class ApiException(val code: Int, message: String) : Exception(message)

data class OnboardingSlide(val title: String, val text: String)

data class AppConfig(
    val genres: List<String>,
    val adDailyCap: Int,
    val checkinRewards: List<Int>,
    val packs: List<TokenPack>,
    val vipPlans: List<VipPlan>,
    val categoryGroups: List<List<String>> = emptyList(),
    val topSections: List<String> = emptyList(),
    val chestPoints: Int = 0,
    val tasks: List<RewardTask> = emptyList(),
    val pointItems: List<PointItem> = emptyList(),
    val termsUrl: String = "",
    val privacyUrl: String = "",
    val simulatedPurchases: Boolean = false,
    val supportEmail: String = "",
    val supportUrl: String = "",
    val onboarding: List<OnboardingSlide> = emptyList(),
) {
    companion object {
        val EMPTY = AppConfig(emptyList(), 0, emptyList(), emptyList(), emptyList())
    }
}

data class Catalog(val config: AppConfig, val series: List<Series>)

package com.dramas.app.data

import java.util.Locale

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
) {
    fun episode(n: Int): Episode? = episodes.getOrNull(n - 1)
    val likesText: String
        get() = when {
            likes >= 1_000_000 -> String.format(Locale.FRANCE, "%.1f M", likes / 1_000_000f)
            likes >= 1_000 -> String.format(Locale.FRANCE, "%.1f k", likes / 1_000f)
            else -> likes.toString()
        }
}

data class TokenPack(val id: String, val tokens: Int, val bonus: Int, val priceUsd: Double, val label: String?) {
    val priceText: String get() = String.format(Locale.FRANCE, "%.2f", priceUsd) + " $"
}

data class VipPlan(val id: String, val name: String, val days: Int, val priceUsd: Double) {
    val priceText: String get() = String.format(Locale.FRANCE, "%.2f", priceUsd) + " $"
}

data class AppConfig(
    val genres: List<String>,
    val adDailyCap: Int,
    val checkinRewards: List<Int>,
    val packs: List<TokenPack>,
    val vipPlans: List<VipPlan>,
) {
    companion object {
        val EMPTY = AppConfig(emptyList(), 0, emptyList(), emptyList(), emptyList())
    }
}

data class Catalog(val config: AppConfig, val series: List<Series>)

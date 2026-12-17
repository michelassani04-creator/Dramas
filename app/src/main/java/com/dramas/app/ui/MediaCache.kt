package com.dramas.app.ui

import android.content.Context
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Cache disque des vidéos (200 Mo, LRU) : un épisode déjà vu ou préchargé n'est pas retéléchargé. */
@UnstableApi
object MediaCache {
    private const val MAX_BYTES = 200L * 1024 * 1024
    private const val PRELOAD_BYTES = 1_000_000L
    private var cache: SimpleCache? = null

    @Synchronized
    private fun get(ctx: Context): SimpleCache = cache ?: SimpleCache(
        File(ctx.applicationContext.cacheDir, "media"),
        LeastRecentlyUsedCacheEvictor(MAX_BYTES),
        StandaloneDatabaseProvider(ctx.applicationContext),
    ).also { cache = it }

    fun factory(ctx: Context): CacheDataSource.Factory = CacheDataSource.Factory()
        .setCache(get(ctx))
        .setUpstreamDataSourceFactory(DefaultHttpDataSource.Factory())
        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

    /** Télécharge seulement le début (~1 Mo) d'un MP4 pour un démarrage instantané. Ignoré pour le HLS. */
    suspend fun preload(ctx: Context, url: String) {
        if (url.isBlank() || url.contains(".m3u8")) return
        withContext(Dispatchers.IO) {
            runCatching {
                val source = factory(ctx).createDataSource()
                val spec = DataSpec.Builder().setUri(url).setLength(PRELOAD_BYTES).build()
                CacheWriter(source, spec, null, null).cache()
            }
        }
    }
}

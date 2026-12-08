package com.tuneflow.core.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File
import java.net.URI

private const val CACHE_LIMIT_BYTES = 500L * 1024L * 1024L

/** What has been played from the server is kept on the device, up to a limit, and played again from there. */
@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
object PlaybackCache {
    @Volatile
    private var cache: SimpleCache? = null

    internal fun get(context: Context): SimpleCache =
        cache ?: synchronized(this) {
            cache ?: SimpleCache(
                File(context.applicationContext.cacheDir, "playback"),
                LeastRecentlyUsedCacheEvictor(CACHE_LIMIT_BYTES),
                StandaloneDatabaseProvider(context.applicationContext),
            ).also { cache = it }
        }

    /** The room the kept music takes on the device. */
    fun usedBytes(context: Context): Long = get(context).cacheSpace

    fun clear(context: Context) {
        val kept = get(context)
        kept.keys.toList().forEach { key -> runCatching { kept.removeResource(key) } }
    }
}

/**
 * The key under which a track of the music library is kept: the track and its format, never the
 * signature of the address, which changes at each sign-in. Null for what must not be kept.
 */
internal fun cacheKeyFor(url: String): String? {
    val address = runCatching { URI(url) }.getOrNull()
    val query =
        address?.rawQuery.orEmpty().split("&").filter { it.contains("=") }
            .associate { it.substringBefore("=") to it.substringAfter("=") }
    val isTrack = address?.scheme?.startsWith("http") == true && address.path?.endsWith("/rest/stream.view") == true
    val id = query["id"]
    return if (isTrack && id != null) "track:$id:${query["format"].orEmpty()}:${query["maxBitRate"].orEmpty()}" else null
}

/** Reads through the cache what has a key, and straight from the network what has none, as a radio. */
@UnstableApi
internal class SelectiveCacheDataSource(
    private val direct: DataSource,
    private val cached: DataSource,
) : DataSource {
    private var active: DataSource? = null

    override fun addTransferListener(transferListener: TransferListener) {
        direct.addTransferListener(transferListener)
        cached.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val source = if (dataSpec.key != null) cached else direct
        active = source
        return source.open(dataSpec)
    }

    override fun read(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int = requireNotNull(active).read(buffer, offset, length)

    override fun getUri(): Uri? = active?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = active?.responseHeaders.orEmpty()

    override fun close() {
        active?.close()
        active = null
    }

    class Factory(
        private val direct: DataSource.Factory,
        private val cache: SimpleCache,
        private val upstream: DataSource.Factory,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            SelectiveCacheDataSource(
                direct.createDataSource(),
                CacheDataSource.Factory()
                    .setCache(cache)
                    .setUpstreamDataSourceFactory(upstream)
                    .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                    .createDataSource(),
            )
    }
}

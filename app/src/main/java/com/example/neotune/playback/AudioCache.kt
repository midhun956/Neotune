/*
 * Ported & adapted from BitChord (com.music.bitchord.playback.AudioCache), GPL-3.0-or-later.
 */
package com.example.neotune.playback

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheKeyFactory
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.example.neotune.data.Http
import com.example.neotune.data.TrackLog
import com.example.neotune.data.innertube.StreamResolver
import com.example.neotune.data.settings.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.IOException

@UnstableApi
object AudioCache {

    private const val TAG = "NeoTune"
    private const val CACHE_DIR_NAME = "audio_cache"
    private const val CHUNK_BYTES = 2L * 1024 * 1024
    private const val PRELOAD_BYTES = 1L * 1024 * 1024
    private const val PREFETCH_DELAY_MS = 8_000L

    private val evictor = DynamicLruCacheEvictor(AppSettings.DEFAULT_CACHE_LIMIT_BYTES)
    private lateinit var cache: SimpleCache
    private lateinit var appContext: Context
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var prefetchJob: Job? = null

    private val _usedBytes = MutableStateFlow(0L)
    val usedBytes: StateFlow<Long> = _usedBytes.asStateFlow()

    /**
     * Hook for offline downloads (Phase 5): returns an existing local audio file
     * for [videoId] if the user explicitly downloaded it.
     */
    @Volatile
    var offlineFileLookup: (String) -> File? = { null }

    @Synchronized
    fun init(context: Context) {
        if (::cache.isInitialized) return
        appContext = context.applicationContext
        evictor.maxBytes = AppSettings.audioCacheLimitBytes.value
        val dir = File(appContext.noBackupFilesDir, CACHE_DIR_NAME)
        val databaseProvider = StandaloneDatabaseProvider(appContext)
        cache = SimpleCache(dir, evictor, databaseProvider)
        refreshStats()
    }

    fun updateLimit(limitBytes: Long) {
        evictor.maxBytes = limitBytes
    }

    fun usedBytes(): Long {
        if (!::cache.isInitialized) return 0L
        return cache.cacheSpace
    }

    fun refreshStats() {
        if (::cache.isInitialized) {
            _usedBytes.value = cache.cacheSpace
        }
    }

    fun clear() {
        if (!::cache.isInitialized) return
        scope.launch {
            cache.keys.toList().forEach { key ->
                runCatching { cache.removeResource(key) }
            }
            refreshStats()
        }
    }

    fun isCached(videoId: String): Boolean {
        if (!::cache.isInitialized) return false
        return cache.isCached(videoId, 0L, 64L * 1024)
    }

    fun dataSourceFactory(context: Context): DataSource.Factory {
        init(context)
        val okHttpFactory = OkHttpDataSource.Factory(Http.transportClient)
        val chunkedFactory = ChunkedDataSource.Factory(okHttpFactory, CHUNK_BYTES)
        val defaultUpstream = DefaultDataSource.Factory(context.applicationContext, chunkedFactory)

        val resolvingFactory = ResolvingDataSource.Factory(defaultUpstream) { dataSpec ->
            val uri = dataSpec.uri
            if (uri.scheme == "neotune" && uri.host == "watch") {
                val videoId = uri.getQueryParameter("v")
                    ?: throw IOException("Missing videoId in URI: $uri")

                val offlineFile = offlineFileLookup(videoId)
                if (offlineFile != null && offlineFile.exists() && offlineFile.length() > 0L) {
                    TrackLog.d(TAG, "AudioCache: serving offline download for $videoId")
                    return@Factory dataSpec.buildUpon()
                        .setUri(Uri.fromFile(offlineFile))
                        .build()
                }

                val resolvedUrl = runBlocking { StreamResolver.resolve(videoId) }
                val headers = StreamResolver.mediaHeadersFor(resolvedUrl)
                dataSpec.buildUpon()
                    .setUri(Uri.parse(resolvedUrl))
                    .setHttpRequestHeaders(headers)
                    .build()
            } else {
                dataSpec
            }
        }

        val cacheKeyFactory = CacheKeyFactory { dataSpec ->
            val uri = dataSpec.uri
            if (uri.scheme == "neotune" && uri.host == "watch") {
                uri.getQueryParameter("v") ?: uri.toString()
            } else {
                dataSpec.key ?: uri.toString()
            }
        }

        return CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(resolvingFactory)
            .setCacheKeyFactory(cacheKeyFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    fun prefetchNext(videoId: String?) {
        prefetchJob?.cancel()
        if (videoId.isNullOrBlank() || !::cache.isInitialized) return
        if (offlineFileLookup(videoId)?.exists() == true) return
        if (isCached(videoId)) return

        prefetchJob = scope.launch {
            delay(PREFETCH_DELAY_MS)
            try {
                val ds = dataSourceFactory(appContext).createDataSource() as CacheDataSource
                val spec = DataSpec.Builder()
                    .setUri(Uri.parse("neotune://watch?v=$videoId"))
                    .setPosition(0L)
                    .setLength(PRELOAD_BYTES)
                    .setKey(videoId)
                    .build()
                val writer = CacheWriter(ds, spec, null, null)
                writer.cache()
                refreshStats()
                TrackLog.d(TAG, "AudioCache: prefetched opening of $videoId")
            } catch (e: Exception) {
                TrackLog.d(TAG, "AudioCache: prefetch skipped for $videoId: ${e.message}")
            }
        }
    }
}

package com.example.neotune

import android.content.Context
import com.example.neotune.data.Http
import com.example.neotune.data.TrackLog
import com.example.neotune.data.innertube.PlayerClient
import com.example.neotune.data.innertube.StreamResolver
import com.example.neotune.data.settings.AppSettings
import com.example.neotune.playback.AudioCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

@Serializable
data class OfflineTrack(
    val song: SongResult,
    val downloadedAt: Long,
    val lastPlayedAt: Long,
    val fileSize: Long,
)

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    FAILED,
    COMPLETED,
}

object DownloadManager {
    private const val TAG = "NeoTune"
    private const val REGISTRY_FILE = "offline_registry.json"
    private const val CACHE_DIR = "offline_cache"
    private const val ARTWORK_DIR = "offline_artwork"
    private const val CHUNK_SIZE = 2L * 1024 * 1024

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private val downloadSemaphore = Semaphore(3)

    private val _progress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val progress: StateFlow<Map<String, Float>> = _progress.asStateFlow()

    private val _statuses = MutableStateFlow<Map<String, DownloadStatus>>(emptyMap())
    val statuses: StateFlow<Map<String, DownloadStatus>> = _statuses.asStateFlow()

    fun getLocalFileSync(context: Context, videoId: String): File? {
        val file = File(File(context.filesDir, CACHE_DIR), videoId)
        return file.takeIf { it.exists() && it.length() > 0L }
    }

    fun getOfflineArtworkSync(context: Context, videoId: String): File? {
        val file = File(File(context.filesDir, ARTWORK_DIR), "$videoId.jpg")
        return file.takeIf { it.exists() && it.length() > 0L }
    }

    private fun readRegistryUnlocked(context: Context): MutableMap<String, OfflineTrack> {
        val file = File(context.filesDir, REGISTRY_FILE)
        if (!file.exists()) return mutableMapOf()
        return try {
            json.decodeFromString<Map<String, OfflineTrack>>(file.readText()).toMutableMap()
        } catch (e: Exception) {
            TrackLog.w(TAG, "Failed to read offline registry: ${e.message}")
            mutableMapOf()
        }
    }

    private fun writeRegistryUnlocked(context: Context, registry: Map<String, OfflineTrack>) {
        val file = File(context.filesDir, REGISTRY_FILE)
        val tmpFile = File(context.filesDir, "$REGISTRY_FILE.tmp")
        tmpFile.writeText(json.encodeToString(registry))
        if (!tmpFile.renameTo(file)) {
            file.writeText(tmpFile.readText())
            tmpFile.delete()
        }
    }

    private suspend fun <T> withRegistryLock(
        context: Context,
        block: (MutableMap<String, OfflineTrack>) -> T,
    ): T = withContext(Dispatchers.IO) {
        mutex.withLock {
            val registry = readRegistryUnlocked(context)
            val result = block(registry)
            writeRegistryUnlocked(context, registry)
            result
        }
    }

    suspend fun loadRegistry(context: Context): Map<String, OfflineTrack> = withContext(Dispatchers.IO) {
        mutex.withLock {
            readRegistryUnlocked(context).toMap()
        }
    }

    fun getCacheLimitBytes(limitStr: String): Long = AppSettings.parseCacheLimitBytes(limitStr)

    suspend fun getTotalCacheSize(context: Context): Long = withContext(Dispatchers.IO) {
        val cacheDir = File(context.filesDir, CACHE_DIR)
        val downloadsBytes = if (cacheDir.exists()) {
            cacheDir.listFiles()?.filter { !it.name.endsWith(".download") }?.sumOf { it.length() } ?: 0L
        } else {
            0L
        }
        downloadsBytes
    }

    fun getStreamingCacheSize(context: Context): Long {
        AudioCache.init(context)
        return AudioCache.usedBytes()
    }

    suspend fun updateLastPlayed(context: Context, videoId: String) {
        withRegistryLock(context) { registry ->
            val track = registry[videoId]
            if (track != null) {
                registry[videoId] = track.copy(lastPlayedAt = System.currentTimeMillis())
            }
        }
    }

    /**
     * Downloads a track natively using [StreamResolver.resolveForDownload] and
     * bounded range requests so googlevideo serves at line rate without throttling.
     * Intentional downloads are never auto-evicted by the streaming cache.
     */
    suspend fun downloadSong(context: Context, song: SongResult, limitStr: String = ""): Boolean =
        withContext(Dispatchers.IO) {
            val videoId = song.videoId
            val cacheDir = File(context.filesDir, CACHE_DIR).apply { mkdirs() }
            val targetFile = File(cacheDir, videoId)
            if (targetFile.exists() && targetFile.length() > 0L) {
                withRegistryLock(context) { registry ->
                    if (!registry.containsKey(videoId)) {
                        registry[videoId] = OfflineTrack(
                            song = song,
                            downloadedAt = System.currentTimeMillis(),
                            lastPlayedAt = System.currentTimeMillis(),
                            fileSize = targetFile.length(),
                        )
                    }
                }
                _statuses.value = _statuses.value + (videoId to DownloadStatus.COMPLETED)
                return@withContext true
            }

            _statuses.value = _statuses.value + (videoId to DownloadStatus.QUEUED)
            downloadSemaphore.withPermit {
                val tempFile = File(cacheDir, "$videoId.download")
                try {
                    _statuses.value = _statuses.value + (videoId to DownloadStatus.DOWNLOADING)
                    _progress.value = _progress.value + (videoId to 0f)

                    val maxKbps = AppSettings.downloadQuality.value.maxKbps
                    val url = StreamResolver.resolveForDownload(videoId, maxKbps).url
                    val headers = StreamResolver.mediaHeadersFor(url)
                    val clen = android.net.Uri.parse(url).getQueryParameter("clen")?.toLongOrNull()

                    val existingBytes = if (tempFile.exists()) tempFile.length() else 0L
                    val ok = if (clen != null && clen > 0L) {
                        downloadChunked(url, headers, tempFile, existingBytes, clen) { done ->
                            _progress.value = _progress.value + (videoId to (done.toFloat() / clen).coerceIn(0f, 1f))
                        }
                    } else {
                        downloadSingle(url, headers, tempFile) { done, total ->
                            if (total > 0L) {
                                _progress.value = _progress.value + (videoId to (done.toFloat() / total).coerceIn(0f, 1f))
                            }
                        }
                    }

                    if (!ok || !tempFile.exists() || tempFile.length() <= 0L) {
                        tempFile.delete()
                        _statuses.value = _statuses.value + (videoId to DownloadStatus.FAILED)
                        return@withPermit false
                    }

                    val finalSize = tempFile.length()
                    if (targetFile.exists()) targetFile.delete()
                    if (!tempFile.renameTo(targetFile)) {
                        tempFile.copyTo(targetFile, overwrite = true)
                        tempFile.delete()
                    }

                    // Cache artwork offline in the background (best-effort)
                    cacheArtwork(context, song)

                    withRegistryLock(context) { registry ->
                        registry[videoId] = OfflineTrack(
                            song = song,
                            downloadedAt = System.currentTimeMillis(),
                            lastPlayedAt = System.currentTimeMillis(),
                            fileSize = finalSize,
                        )
                    }

                    _progress.value = _progress.value - videoId
                    _statuses.value = _statuses.value + (videoId to DownloadStatus.COMPLETED)
                    true
                } catch (e: CancellationException) {
                    _statuses.value = _statuses.value + (videoId to DownloadStatus.PAUSED)
                    throw e
                } catch (e: Exception) {
                    TrackLog.e(TAG, "Download failed for $videoId: ${e.message}", e)
                    tempFile.delete()
                    _progress.value = _progress.value - videoId
                    _statuses.value = _statuses.value + (videoId to DownloadStatus.FAILED)
                    false
                }
            }
        }

    private suspend fun downloadChunked(
        url: String,
        headers: Map<String, String>,
        tempFile: File,
        startPos: Long,
        totalBytes: Long,
        onProgress: (Long) -> Unit,
    ): Boolean {
        val maxRange = minOf(CHUNK_SIZE, PlayerClient.rangeBytesFor(url))
        var pos = startPos.coerceIn(0L, totalBytes)
        FileOutputStream(tempFile, pos > 0L).use { fos ->
            while (pos < totalBytes) {
                currentCoroutineContext().ensureActive()
                val end = minOf(pos + maxRange - 1, totalBytes - 1)
                val reqBuilder = Request.Builder()
                    .url(url)
                    .header("Range", "bytes=$pos-$end")
                headers.forEach { (k, v) -> reqBuilder.header(k, v) }

                Http.transportClient.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        TrackLog.w(TAG, "Chunk download HTTP ${resp.code} at $pos-$end")
                        return false
                    }
                    val body = resp.body
                    body.byteStream().use { input ->
                        val buf = ByteArray(65536)
                        var n: Int
                        while (input.read(buf).also { n = it } != -1) {
                            currentCoroutineContext().ensureActive()
                            fos.write(buf, 0, n)
                            pos += n
                            onProgress(pos)
                        }
                    }
                }
            }
            fos.flush()
        }
        return pos >= totalBytes
    }

    private suspend fun downloadSingle(
        url: String,
        headers: Map<String, String>,
        tempFile: File,
        onProgress: (Long, Long) -> Unit,
    ): Boolean {
        val reqBuilder = Request.Builder().url(url)
        headers.forEach { (k, v) -> reqBuilder.header(k, v) }
        Http.transportClient.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) return false
            val body = resp.body
            val total = body.contentLength()
            var written = 0L
            FileOutputStream(tempFile, false).use { fos ->
                body.byteStream().use { input ->
                    val buf = ByteArray(65536)
                    var n: Int
                    while (input.read(buf).also { n = it } != -1) {
                        currentCoroutineContext().ensureActive()
                        fos.write(buf, 0, n)
                        written += n
                        onProgress(written, total)
                    }
                }
                fos.flush()
            }
        }
        return true
    }

    private fun cacheArtwork(context: Context, song: SongResult) {
        val url = song.thumbnailUrl ?: return
        runCatching {
            val dir = File(context.filesDir, ARTWORK_DIR).apply { mkdirs() }
            val artFile = File(dir, "${song.videoId}.jpg")
            if (artFile.exists() && artFile.length() > 0L) return
            val req = Request.Builder().url(url).build()
            Http.transportClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val tmp = File(dir, "${song.videoId}.jpg.tmp")
                    tmp.writeBytes(resp.body.bytes())
                    tmp.renameTo(artFile)
                }
            }
        }
    }

    suspend fun deleteDownload(context: Context, videoId: String) {
        withContext(Dispatchers.IO) {
            File(File(context.filesDir, CACHE_DIR), videoId).delete()
            File(File(context.filesDir, CACHE_DIR), "$videoId.download").delete()
            File(File(context.filesDir, ARTWORK_DIR), "$videoId.jpg").delete()
            withRegistryLock(context) { registry ->
                registry.remove(videoId)
            }
            _progress.value = _progress.value - videoId
            _statuses.value = _statuses.value - videoId
        }
    }

    suspend fun clearCache(context: Context) {
        withContext(Dispatchers.IO) {
            val cacheDir = File(context.filesDir, CACHE_DIR)
            if (cacheDir.exists()) cacheDir.deleteRecursively()
            val artDir = File(context.filesDir, ARTWORK_DIR)
            if (artDir.exists()) artDir.deleteRecursively()
            withRegistryLock(context) { registry ->
                registry.clear()
            }
            _progress.value = emptyMap()
            _statuses.value = emptyMap()
        }
    }

    fun clearStreamingCache(context: Context) {
        AudioCache.init(context)
        AudioCache.clear()
    }
}

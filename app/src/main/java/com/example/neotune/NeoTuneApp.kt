package com.example.neotune

import android.app.Application
import androidx.compose.ui.ComposeUiFlags
import androidx.compose.ui.ExperimentalComposeUiApi
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.allowHardware
import coil3.request.crossfade
import com.example.neotune.data.YouTubeThumbnailFallback
import com.example.neotune.data.innertube.AndroidStreamHooks
import com.example.neotune.data.settings.AppSettings
import com.example.neotune.playback.AudioCache
import kotlinx.coroutines.CompletableDeferred
import kotlin.concurrent.thread
import okhttp3.OkHttpClient

class NeoTuneApp : Application(), SingletonImageLoader.Factory {

    init {
        if (!BuildConfig.DEBUG) System.setProperty("slf4j.internal.verbosity", "ERROR")
    }

    companion object {
        val backendReady = CompletableDeferred<Unit>()
    }

    private val coilHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header(
                            "User-Agent",
                            "NeoTune/${BuildConfig.VERSION_NAME} (Android; +https://github.com/midhun956/Neotune)",
                        )
                        .build(),
                )
            }
            .build()
    }

    private val emulatedGpu: Boolean by lazy {
        listOf("/vendor/lib64", "/vendor/lib", "/system/lib64", "/system/lib")
            .any { java.io.File("$it/egl/libEGL_emulation.so").exists() }
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate() {
        super.onCreate()
        if (!BuildConfig.DEBUG) {
            androidx.media3.common.util.Log.setLogLevel(androidx.media3.common.util.Log.LOG_LEVEL_OFF)
            java.util.logging.LogManager.getLogManager().reset()
            java.util.logging.Logger.getLogger("").level = java.util.logging.Level.OFF
        }
        // Prevent Compose's per-frame dispatchDraw refresh-rate voting & vendor stack walks on API 35+.
        ComposeUiFlags.isAdaptiveRefreshRateEnabled = false
        AppSettings.init(this)
        AndroidStreamHooks.installEarly()
        AudioCache.offlineFileLookup = { videoId ->
            DownloadManager.getLocalFileSync(this, videoId)
        }
        // Keep InnerTubeX / cipher cache / SimpleCache disk setup off the cold-start main thread.
        thread(name = "startup-init", isDaemon = true) {
            try {
                AndroidStreamHooks.initInnerTubeX(this)
                AudioCache.init(this)
            } finally {
                backendReady.complete(Unit)
            }
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(YouTubeThumbnailFallback())
                add(OkHttpNetworkFetcherFactory(callFactory = { coilHttpClient }))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(100L * 1024 * 1024)
                    .build()
            }
            .crossfade(150)
            .allowHardware(!emulatedGpu)
            .build()
}

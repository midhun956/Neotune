/*
 * Ported from BitChord (com.music.bitchord.data.innertube.AndroidStreamHooks), GPL-3.0-or-later.
 */
package com.example.neotune.data.innertube

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.webkit.CookieManager
import com.example.neotune.BuildConfig
import com.example.neotune.data.MonotonicClock
import com.example.neotune.data.TrackLog
import com.example.neotune.data.innertube.potoken.PoTokenGenerator
import com.example.neotune.data.innertube.potoken.PoTokenWebView

/**
 * Android platform hooks for BitChord's shared stream resolution:
 * monotonic clock, logcat echo on debug builds, device header, quality ceiling,
 * InnerTubeX config store, and WebView BotGuard PoToken minter.
 */
object AndroidStreamHooks {

    @Volatile
    var qualityMaxKbps: () -> Int = { Int.MAX_VALUE }

    @Volatile
    private var initialized = false

    fun installEarly() {
        MonotonicClock.nowMs = SystemClock::elapsedRealtime
        if (BuildConfig.DEBUG) {
            TrackLog.echo = { level, tag, message, error ->
                when (level) {
                    'D' -> Log.d(tag, message, error)
                    'I' -> Log.i(tag, message, error)
                    'W' -> Log.w(tag, message, error)
                    else -> Log.e(tag, message, error)
                }
            }
        }
        TrackLog.headerLines = {
            listOf(
                "build: ${BuildConfig.VERSION_NAME} (${BuildConfig.BUILD_TYPE})",
                "device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}",
            )
        }
        StreamResolver.maxKbps = { qualityMaxKbps() }
        StreamResolver.premiumAudio = { false }
        InnerTubeXResolver.debugLogging = BuildConfig.DEBUG
    }

    fun initInnerTubeX(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            initialized = true
        }
        val app = context.applicationContext
        val networkPrefs = app.getSharedPreferences("youtube_network", Context.MODE_PRIVATE)
        com.example.neotune.data.YouTubeAddressFamily.install(object : com.example.neotune.data.YouTubeAddressFamily.Store {
            override fun read(): String? = networkPrefs.getString("ipv4_networks", null)
            override fun write(value: String) = networkPrefs.edit().putString("ipv4_networks", value).apply()
        })
        AndroidNetworkKey.install(app)
        val prefs = app.getSharedPreferences("innertubex_player_config", Context.MODE_PRIVATE)
        val webViewSupported by lazy { runCatching { CookieManager.getInstance() }.isSuccess }
        val poTokens = PoTokenGenerator(
            createMinter = { PoTokenWebView.getNewPoTokenGenerator(app) },
            available = { webViewSupported },
        )
        InnerTubeXResolver.init(
            filesDir = app.filesDir,
            store = object : InnerTubeXResolver.ConfigStore {
                override fun getString(key: String): String? = prefs.getString(key, null)
                override fun getLong(key: String): Long? = if (prefs.contains(key)) prefs.getLong(key, 0L) else null
                override fun putString(key: String, value: String) = prefs.edit().putString(key, value).apply()
                override fun putLong(key: String, value: Long) = prefs.edit().putLong(key, value).apply()
            },
            poTokenProvider = poTokens.asTokenProvider(),
        )
    }
}

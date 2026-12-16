package com.example.neotune.perf

import android.app.Activity
import android.os.Build
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.metrics.performance.JankStats
import androidx.metrics.performance.PerformanceMetricsState
import com.example.neotune.BuildConfig
import java.util.concurrent.atomic.AtomicInteger

/**
 * Lightweight JankStats instrumentation active in debug and benchmark builds.
 * Tags current navigation tab and expanded-player visibility on the window's
 * [PerformanceMetricsState] so Perfetto traces and jank logs map slow frames
 * directly to the active UI surface.
 */
object JankMonitor {
    private const val TAG = "NeoTuneJank"
    val totalFrames = AtomicInteger(0)
    val jankFrames = AtomicInteger(0)

    fun enabled(): Boolean = BuildConfig.DEBUG || BuildConfig.BUILD_TYPE == "benchmark"
}

@Composable
fun RememberJankStatsTracker(
    screenTag: String,
    playerExpanded: Boolean,
) {
    if (!JankMonitor.enabled()) return
    val view = LocalView.current
    val stateHolder = remember(view) { PerformanceMetricsState.getHolderForHierarchy(view) }

    LaunchedEffect(stateHolder, screenTag, playerExpanded) {
        stateHolder.state?.putState("screen", screenTag)
        stateHolder.state?.putState("player_expanded", playerExpanded.toString())
    }

    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        if (window == null) return@DisposableEffect onDispose {}
        val refreshRate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.display?.refreshRate ?: 60f
        } else {
            60f
        }
        val frameBudgetNs = (1_000_000_000L / refreshRate.coerceAtLeast(60f)).toLong()
        val tracker = JankStats.createAndTrack(window) { frameData ->
            JankMonitor.totalFrames.incrementAndGet()
            if (frameData.isJank) {
                JankMonitor.jankFrames.incrementAndGet()
                val ms = frameData.frameDurationUiNanos / 1_000_000.0
                val states = frameData.states.joinToString { "${it.key}=${it.value}" }
                Log.w(
                    "NeoTuneJank",
                    "Jank frame: %.2f ms (budget %.2f ms) [%s]".format(ms, frameBudgetNs / 1_000_000.0, states),
                )
            }
        }
        onDispose {
            tracker.isTrackingEnabled = false
        }
    }
}

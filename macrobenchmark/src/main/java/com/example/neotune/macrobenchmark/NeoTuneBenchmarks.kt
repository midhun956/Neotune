package com.example.neotune.macrobenchmark

import android.graphics.Point
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NeoTuneBenchmarks {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    private companion object {
        const val TARGET_PACKAGE = "com.example.neotune.benchmark"
    }

    @Test
    fun startupCold() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.COLD,
        compilationMode = CompilationMode.Partial(),
    ) {
        pressHome()
        startActivityAndWait()
        device.wait(Until.hasObject(By.desc("home_feed_list")), 5_000)
    }

    @Test
    fun startupWarm() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        compilationMode = CompilationMode.Partial(),
    ) {
        pressHome()
        startActivityAndWait()
        device.wait(Until.hasObject(By.desc("home_feed_list")), 5_000)
    }

    @Test
    fun homeVerticalScroll() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        compilationMode = CompilationMode.Partial(),
        setupBlock = {
            pressHome()
            startActivityAndWait()
            device.wait(Until.hasObject(By.desc("home_feed_list")), 8_000)
        },
    ) {
        val feed = device.findObject(By.desc("home_feed_list")) ?: return@measureRepeated
        feed.setGestureMargin(device.displayWidth / 5)
        feed.fling(Direction.DOWN)
        device.waitForIdle()
        feed.fling(Direction.UP)
        device.waitForIdle()
    }

    @Test
    fun homeHorizontalCarouselScroll() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        compilationMode = CompilationMode.Partial(),
        setupBlock = {
            pressHome()
            startActivityAndWait()
            device.wait(Until.hasObject(By.desc("trending_carousel")), 8_000)
        },
    ) {
        val carousel = device.findObject(By.desc("trending_carousel")) ?: return@measureRepeated
        carousel.setGestureMargin(device.displayWidth / 8)
        carousel.fling(Direction.RIGHT)
        device.waitForIdle()
        carousel.fling(Direction.LEFT)
        device.waitForIdle()
    }

    @Test
    fun tabSwitchingAndPlayerSheet() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        compilationMode = CompilationMode.Partial(),
        setupBlock = {
            pressHome()
            startActivityAndWait()
            device.wait(Until.hasObject(By.desc("home_feed_list")), 8_000)
        },
    ) {
        device.findObject(By.text("Library"))?.click()
        device.waitForIdle()
        device.findObject(By.text("Search"))?.click()
        device.waitForIdle()
        device.findObject(By.text("Home"))?.click()
        device.waitForIdle()

        // Trigger pull-to-refresh gesture on Home
        val cx = device.displayWidth / 2
        device.swipe(
            arrayOf(Point(cx, device.displayHeight / 4), Point(cx, (device.displayHeight * 0.72f).toInt())),
            18,
        )
        device.waitForIdle()
    }
}

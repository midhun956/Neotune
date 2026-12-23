package com.example.neotune

import com.example.neotune.ui.components.formatAnimationSpeed
import com.example.neotune.ui.components.scaledDurationMs
import org.junit.Assert.assertEquals
import org.junit.Test

class MotionTest {

    @Test
    fun `scaledDurationMs scales inversely with speed and honors reduceMotion`() {
        assertEquals(200, scaledDurationMs(200, speed = 1.0f))
        assertEquals(100, scaledDurationMs(200, speed = 2.0f))
        assertEquals(400, scaledDurationMs(200, speed = 0.5f))
        assertEquals(0, scaledDurationMs(200, speed = 1.0f, reduceMotion = true))
        // Clamps extreme speeds safely to 0.5x..2.0x
        assertEquals(100, scaledDurationMs(200, speed = 5.0f))
        assertEquals(400, scaledDurationMs(200, speed = 0.1f))
    }

    @Test
    fun `formatAnimationSpeed formats presets cleanly`() {
        assertEquals("0.5×", formatAnimationSpeed(0.5f))
        assertEquals("0.75×", formatAnimationSpeed(0.75f))
        assertEquals("1.0×", formatAnimationSpeed(1.0f))
        assertEquals("1.5×", formatAnimationSpeed(1.5f))
        assertEquals("2.0×", formatAnimationSpeed(2.0f))
    }
}

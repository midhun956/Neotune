/*
 * Ported from BitChord (com.music.bitchord.data.MonotonicClock), GPL-3.0-or-later.
 */
package com.example.neotune.data

/**
 * Milliseconds on a monotonic clock. Android installs
 * `SystemClock.elapsedRealtime`, which keeps counting through deep sleep;
 * tests and JVM fall back to `System.nanoTime()`.
 */
object MonotonicClock {
    private val origin = System.nanoTime()

    @Volatile
    var nowMs: () -> Long = { (System.nanoTime() - origin) / 1_000_000L }
}

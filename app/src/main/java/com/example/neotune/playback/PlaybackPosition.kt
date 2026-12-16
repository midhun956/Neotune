/*
 * Ported from BitChord (com.music.bitchord.playback.PlaybackPosition), GPL-3.0-or-later.
 */
package com.example.neotune.playback

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot

/**
 * The playhead, deliberately kept out of [PlayerState].
 *
 * It moves repeatedly while playing; everything else on [PlayerState] moves on
 * discrete track/transport changes. Splitting it into its own [@Stable] holder
 * means reading [positionMs] only invalidates the leaf composables that draw
 * a scrubber, progress bar, or timestamp — never the root screen, navigation bar,
 * backdrop blurs, or album cover.
 */
@Stable
class PlaybackPosition {
    /** The latest reading of the playhead. Written through [report]. */
    var positionMs by mutableLongStateOf(0L)
        private set

    /** The latest buffered position in milliseconds. */
    var bufferedMs by mutableLongStateOf(0L)
        private set

    /** When [positionMs] was read off the player, on the [System.nanoTime] clock. */
    var sampledAtNanos by mutableLongStateOf(0L)
        private set

    /** Transport state captured with this reading. */
    var isPlaying by mutableStateOf<Boolean?>(null)
        private set

    /** Only publish a new seek identity together with its landing position. */
    internal var sampledSeeks by mutableIntStateOf(0)
        private set

    /**
     * Bumped whenever the playhead jumps on purpose (seek, skip, repeat) so
     * synced lyrics and scrub settle logic can tell a real jump from normal drift.
     */
    var seeks by mutableIntStateOf(0)

    fun report(
        positionMs: Long,
        bufferedMs: Long = this.bufferedMs,
        sampledAtNanos: Long = System.nanoTime(),
        isPlaying: Boolean? = null,
    ) {
        Snapshot.withMutableSnapshot {
            this.positionMs = positionMs.coerceAtLeast(0L)
            this.bufferedMs = bufferedMs.coerceAtLeast(0L)
            this.sampledAtNanos = sampledAtNanos
            this.isPlaying = isPlaying
            this.sampledSeeks = seeks
        }
    }
}

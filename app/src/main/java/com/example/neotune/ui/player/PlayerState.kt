/*
 * Ported & adapted from BitChord (com.music.bitchord.ui.player.PlayerState), GPL-3.0-or-later.
 */
package com.example.neotune.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import coil3.PlatformContext
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.size.Precision
import com.example.neotune.data.model.PLAYER_ART_MEMORY_CACHE_KEY_EXTRA
import com.example.neotune.data.model.PLAYER_ART_PX
import com.example.neotune.data.model.artworkAt
import com.example.neotune.playback.PlaybackPosition
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.math.abs

private const val SEEK_SETTLE_TOLERANCE_MS = 1_500L
private const val SEEK_SETTLE_TIMEOUT_MS = 3_000L
private const val ART_RETRIES = 3
private const val ART_RETRY_DELAY_MS = 1_200L

/**
 * Full-resolution cover request for the expanded player, isolated in Coil's
 * memory cache by [PLAYER_ART_MEMORY_CACHE_KEY_EXTRA] so small row or palette
 * decodes of the same URL never evict or pixelate the full cover.
 */
fun playerCoverRequest(context: PlatformContext, artworkUrl: String?): ImageRequest.Builder =
    ImageRequest.Builder(context)
        .data(artworkUrl)
        .size(PLAYER_ART_PX)
        .precision(Precision.INEXACT)
        .memoryCacheKeyExtra(PLAYER_ART_MEMORY_CACHE_KEY_EXTRA, PLAYER_ART_PX.toString())

/**
 * The expanded player's cover state: builds one stable [ImageRequest] per artwork
 * change, holds over the previous cover's memory-cache key as a placeholder to
 * prevent flashes on skip, and performs bounded retries on transient failure.
 */
@Stable
class PlayerArtwork(
    val url: String?,
    private val context: PlatformContext,
    private val holdOver: MemoryCache.Key? = null,
) {
    var loaded by mutableStateOf(false)
        private set

    var attempt by mutableIntStateOf(0)
        private set

    var failed by mutableStateOf(false)
        internal set

    private var shown: MemoryCache.Key? = null

    val lastCover: MemoryCache.Key? get() = shown ?: holdOver

    val request: ImageRequest by derivedStateOf {
        val currentAttempt = attempt
        playerCoverRequest(context, url)
            .placeholderMemoryCacheKey(holdOver)
            .apply {
                if (currentAttempt > 0) {
                    memoryCacheKeyExtra("attempt", currentAttempt.toString())
                }
            }
            .build()
    }

    fun onState(state: AsyncImagePainter.State) {
        loaded = state is AsyncImagePainter.State.Success
        if (state is AsyncImagePainter.State.Success) {
            failed = false
            shown = state.result.memoryCacheKey
        } else if (state is AsyncImagePainter.State.Error) {
            failed = true
        }
    }

    internal fun retry() {
        failed = false
        attempt++
    }
}

@Composable
fun rememberPlayerArtwork(remoteArt: String?): PlayerArtwork {
    val context = LocalPlatformContext.current
    val artUrl = remoteArt.artworkAt(PLAYER_ART_PX)
    val last = remember { arrayOfNulls<PlayerArtwork>(1) }
    val art = remember(artUrl, context) {
        PlayerArtwork(artUrl, context, last[0]?.lastCover).also { last[0] = it }
    }
    LaunchedEffect(artUrl, art.failed) {
        if (artUrl == null || !art.failed || art.attempt >= ART_RETRIES) return@LaunchedEffect
        delay(ART_RETRY_DELAY_MS)
        art.retry()
    }
    return art
}

/**
 * The seek bar's own state: tracks active finger drag and holds the dropped
 * fraction until the player's position catches up, without requiring the parent
 * screen to read [PlaybackPosition.positionMs].
 */
@Stable
class PlayerScrub {
    var scrubbing by mutableStateOf(false)
        private set
    var value by mutableFloatStateOf(0f)
        private set
    internal var pendingSeek by mutableStateOf<Float?>(null)

    fun shown(positionMs: Long, durationMs: Long): Float {
        val fraction = if (durationMs > 0L) positionMs.toFloat() / durationMs else 0f
        return when {
            scrubbing -> value
            pendingSeek != null -> pendingSeek!!
            else -> fraction.coerceIn(0f, 1f)
        }
    }

    fun drag(to: Float) {
        scrubbing = true
        value = to.coerceIn(0f, 1f)
    }

    fun release(seekTo: (Float) -> Unit) {
        pendingSeek = value
        seekTo(value)
        scrubbing = false
    }
}

@Composable
fun rememberPlayerScrub(
    trackId: String,
    position: PlaybackPosition,
    durationMs: Long,
): PlayerScrub {
    val scrub = remember { PlayerScrub() }
    var pendingSeek by scrub::pendingSeek

    LaunchedEffect(durationMs, pendingSeek) {
        val target = pendingSeek ?: return@LaunchedEffect
        if (durationMs <= 0L) return@LaunchedEffect
        snapshotFlow { position.positionMs }.first { positionMs ->
            abs(positionMs - (target * durationMs).toLong()) < SEEK_SETTLE_TOLERANCE_MS
        }
        pendingSeek = null
    }
    LaunchedEffect(pendingSeek) {
        if (pendingSeek == null) return@LaunchedEffect
        delay(SEEK_SETTLE_TIMEOUT_MS)
        pendingSeek = null
    }
    LaunchedEffect(trackId) {
        pendingSeek = null
    }
    return scrub
}

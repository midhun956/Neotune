/*
 * Ported from BitChord (com.music.bitchord.playback.Autoplay), GPL-3.0-or-later.
 */
package com.example.neotune.playback

import com.example.neotune.data.YtMusicRepository
import com.example.neotune.data.model.QueueTier
import com.example.neotune.data.model.Song
import com.example.neotune.playback.QueueCoordinator.asQueueEntry

const val MAX_QUEUED_AUTOPLAY = 10

fun autoplayQueueNeedsRefresh(
    enabled: Boolean,
    repeatAll: Boolean,
    currentIndex: Int,
    itemCount: Int,
    loadInProgress: Boolean,
): Boolean = enabled &&
    !repeatAll &&
    !loadInProgress &&
    currentIndex >= 0 &&
    currentIndex == itemCount - 1

suspend fun loadAutoplayTracks(
    existing: List<Song>,
    seedSong: Song,
    limit: Int = MAX_QUEUED_AUTOPLAY,
): Result<List<Song>> {
    val seed = seedSong.videoId
    if (seed.isBlank()) return Result.success(emptyList())
    val videos = seedSong.isVideo
    val related = YtMusicRepository.radio(seed, preferVideo = videos)
        .getOrElse { return Result.failure(it) }
    val extra = QueueBuilder.extend(existing, related, limit, preferVideos = videos)
    if (extra.isEmpty()) return Result.success(emptyList())

    return Result.success(extra.map {
        it.copy(
            radioName = seedSong.radioName,
            playbackSource = seedSong.playbackSource,
            playbackSourceType = seedSong.playbackSourceType,
            playbackSourceId = seedSong.playbackSourceId,
        ).asQueueEntry(QueueTier.AUTOPLAY)
    })
}

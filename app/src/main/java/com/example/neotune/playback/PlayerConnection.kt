/*
 * Ported & adapted from BitChord (com.music.bitchord.playback.PlayerConnection), GPL-3.0-or-later.
 */
package com.example.neotune.playback

import android.content.ComponentName
import android.net.Uri
import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.example.neotune.SongResult
import com.example.neotune.data.model.ArtistRef
import com.example.neotune.data.model.NOTIFICATION_ART_PX
import com.example.neotune.data.model.PlaybackSourceType
import com.example.neotune.data.model.QueueTier
import com.example.neotune.data.model.Song
import com.example.neotune.data.model.artworkAt
import com.example.neotune.data.settings.AppSettings
import kotlinx.coroutines.delay
import java.util.UUID

// ─── Custom Session Commands & Extras ────────────────────────────────────────

const val ACTION_TOGGLE_AUTOPLAY = "com.example.neotune.ACTION_TOGGLE_AUTOPLAY"
const val ACTION_TOGGLE_SHUFFLE = "com.example.neotune.ACTION_TOGGLE_SHUFFLE"
const val ACTION_SET_SLEEP_TIMER = "com.example.neotune.ACTION_SET_SLEEP_TIMER"
const val ACTION_CANCEL_SLEEP_TIMER = "com.example.neotune.ACTION_CANCEL_SLEEP_TIMER"
const val ACTION_CLEAR_USER_QUEUE = "com.example.neotune.ACTION_CLEAR_USER_QUEUE"
const val ACTION_REPLAY_FROM_HISTORY = "com.example.neotune.ACTION_REPLAY_FROM_HISTORY"
const val ACTION_UNDO_QUEUE = "com.example.neotune.ACTION_UNDO_QUEUE"
const val ACTION_SET_AUDIO_DEVICE = "com.example.neotune.ACTION_SET_AUDIO_DEVICE"

const val EXTRA_SLEEP_MINUTES = "sleep_minutes"
const val EXTRA_SLEEP_END_OF_TRACK = "sleep_end_of_track"
const val EXTRA_TARGET_INDEX = "target_index"
const val EXTRA_AUDIO_DEVICE_ID = "audio_device_id"

const val EXTRA_VIDEO_ID = "neotune_video_id"
const val EXTRA_DURATION_TEXT = "neotune_duration_text"
const val EXTRA_ARTIST_ID = "neotune_artist_id"
const val EXTRA_ALBUM_ID = "neotune_album_id"
const val EXTRA_ALBUM_NAME = "neotune_album_name"
const val EXTRA_THUMBNAIL_URL = "neotune_thumbnail_url"
const val EXTRA_QUEUE_TIER = "neotune_queue_tier"
const val EXTRA_QUEUE_ENTRY_ID = "neotune_queue_entry_id"
const val EXTRA_CANONICAL_INDEX = "neotune_canonical_index"
const val EXTRA_RADIO_NAME = "neotune_radio_name"
const val EXTRA_PLAYBACK_SOURCE = "neotune_playback_source"
const val EXTRA_PLAYBACK_SOURCE_TYPE = "neotune_playback_source_type"
const val EXTRA_PLAYBACK_SOURCE_ID = "neotune_playback_source_id"
const val EXTRA_IS_VIDEO = "neotune_is_video"
const val EXTRA_LOCAL_URI = "neotune_local_uri"
const val EXTRA_LOCAL_PATH = "neotune_local_path"

// Session extras published by PlaybackService
const val SESSION_EXTRA_SLEEP_END_MS = "neotune_sleep_end_ms"
const val SESSION_EXTRA_SLEEP_END_OF_TRACK = "neotune_sleep_end_of_track"
const val SESSION_EXTRA_AUTOPLAY_LOADING = "neotune_autoplay_loading"

// ─── MediaItem <-> Song <-> SongResult Conversions ───────────────────────────

val MediaItem.queueTier: QueueTier
    get() = mediaMetadata.extras?.getString(EXTRA_QUEUE_TIER)
        ?.let { runCatching { QueueTier.valueOf(it) }.getOrNull() }
        ?: QueueTier.CONTEXT

val MediaItem.queueEntryId: String?
    get() = mediaMetadata.extras?.getString(EXTRA_QUEUE_ENTRY_ID)

val MediaItem.canonicalIndex: Int?
    get() {
        val extras = mediaMetadata.extras ?: return null
        return if (extras.containsKey(EXTRA_CANONICAL_INDEX)) extras.getInt(EXTRA_CANONICAL_INDEX) else null
    }

internal fun Player.mediaItemEntryIds(): List<String> =
    (0 until mediaItemCount).map { getMediaItemAt(it).queueEntryId ?: "" }

internal fun Player.mediaItemCanonicalIndices(): List<Int?> =
    (0 until mediaItemCount).map { getMediaItemAt(it).canonicalIndex }

internal fun Player.mediaItemTiers(): List<QueueTier> =
    (0 until mediaItemCount).map { getMediaItemAt(it).queueTier }

fun withQueueMetadata(
    item: MediaItem,
    newTier: QueueTier? = null,
    newEntryId: String? = null,
    newCanonicalIndex: Int? = null,
): MediaItem {
    val extras = Bundle(item.mediaMetadata.extras ?: Bundle()).apply {
        newTier?.let { putString(EXTRA_QUEUE_TIER, it.name) }
        newEntryId?.let { putString(EXTRA_QUEUE_ENTRY_ID, it) }
        newCanonicalIndex?.let { putInt(EXTRA_CANONICAL_INDEX, it) }
    }
    val meta = item.mediaMetadata.buildUpon().setExtras(extras).build()
    return item.buildUpon().setMediaMetadata(meta).build()
}

fun Song.toMediaItem(canonicalIndex: Int? = null): MediaItem {
    val uri = when {
        !localUri.isNullOrBlank() -> Uri.parse(localUri)
        else -> Uri.parse("neotune://watch?v=$videoId")
    }
    val entryId = queueEntryId ?: UUID.randomUUID().toString()
    val artworkUrl = artworkAt(NOTIFICATION_ART_PX) ?: thumbnailUrl
    val extras = bundleOf(
        EXTRA_VIDEO_ID to videoId,
        EXTRA_DURATION_TEXT to durationText,
        EXTRA_ARTIST_ID to artistId,
        EXTRA_ALBUM_ID to albumId,
        EXTRA_ALBUM_NAME to albumName,
        EXTRA_THUMBNAIL_URL to thumbnailUrl,
        EXTRA_QUEUE_TIER to queueTier.name,
        EXTRA_QUEUE_ENTRY_ID to entryId,
        EXTRA_RADIO_NAME to radioName,
        EXTRA_PLAYBACK_SOURCE to playbackSource,
        EXTRA_PLAYBACK_SOURCE_TYPE to playbackSourceType?.name,
        EXTRA_PLAYBACK_SOURCE_ID to playbackSourceId,
        EXTRA_IS_VIDEO to isVideo,
        EXTRA_LOCAL_URI to localUri,
        EXTRA_LOCAL_PATH to localPath,
    )
    if (canonicalIndex != null) {
        extras.putInt(EXTRA_CANONICAL_INDEX, canonicalIndex)
    }

    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setAlbumTitle(albumName)
        .apply {
            if (!artworkUrl.isNullOrBlank()) {
                setArtworkUri(Uri.parse(artworkUrl))
            }
        }
        .setExtras(extras)
        .build()

    return MediaItem.Builder()
        .setMediaId(videoId)
        .setUri(uri)
        .setMediaMetadata(metadata)
        .build()
}

fun MediaItem.toSong(): Song {
    val meta = mediaMetadata
    val extras = meta.extras
    val videoId = extras?.getString(EXTRA_VIDEO_ID) ?: mediaId
    val thumb = extras?.getString(EXTRA_THUMBNAIL_URL) ?: meta.artworkUri?.toString()
    val artistName = meta.artist?.toString().orEmpty()
    val artistId = extras?.getString(EXTRA_ARTIST_ID)
    return Song(
        videoId = videoId,
        title = meta.title?.toString().orEmpty(),
        artist = artistName,
        thumbnailUrl = thumb,
        durationText = extras?.getString(EXTRA_DURATION_TEXT),
        artistId = artistId,
        artists = if (artistName.isNotBlank()) listOf(ArtistRef(artistName, artistId)) else emptyList(),
        albumId = extras?.getString(EXTRA_ALBUM_ID),
        albumName = extras?.getString(EXTRA_ALBUM_NAME) ?: meta.albumTitle?.toString(),
        isVideo = extras?.getBoolean(EXTRA_IS_VIDEO, false) ?: false,
        queueTier = queueTier,
        queueEntryId = queueEntryId,
        radioName = extras?.getString(EXTRA_RADIO_NAME),
        localUri = extras?.getString(EXTRA_LOCAL_URI),
        localPath = extras?.getString(EXTRA_LOCAL_PATH),
        playbackSource = extras?.getString(EXTRA_PLAYBACK_SOURCE),
        playbackSourceType = extras?.getString(EXTRA_PLAYBACK_SOURCE_TYPE)
            ?.let { runCatching { PlaybackSourceType.valueOf(it) }.getOrNull() },
        playbackSourceId = extras?.getString(EXTRA_PLAYBACK_SOURCE_ID),
    )
}

fun SongResult.toSong(tier: QueueTier = QueueTier.CONTEXT): Song = Song(
    videoId = videoId,
    title = title,
    artist = artist ?: "Unknown Artist",
    thumbnailUrl = thumbnailUrl,
    durationText = duration,
    albumName = album,
    queueTier = tier,
    queueEntryId = UUID.randomUUID().toString(),
)

fun Song.toSongResult(): SongResult = SongResult(
    title = title,
    artist = artist.ifBlank { null },
    thumbnailUrl = thumbnailUrl,
    videoId = videoId,
    album = albumName,
    duration = durationText,
)

// ─── Observable Playback State ───────────────────────────────────────────────

@Immutable
data class PlayerState(
    val song: Song? = null,
    val isPlaying: Boolean = false,
    val position: PlaybackPosition = PlaybackPosition(),
    val durationMs: Long = 0L,
    val error: String? = null,
    val isLoading: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val shuffleEnabled: Boolean = false,
    val autoplayEnabled: Boolean = true,
    val queue: List<Song> = emptyList(),
    val queueIndex: Int = 0,
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val sleepTimerEndMs: Long = 0L,
    val sleepEndOfTrack: Boolean = false,
)

@Composable
private fun rememberIsForeground(): Boolean {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var foreground by remember(lifecycle) {
        mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ ->
            foreground = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    return foreground
}

@Composable
fun rememberMediaController(): MediaController? {
    val context = LocalContext.current
    var controller by remember { mutableStateOf<MediaController?>(null) }

    DisposableEffect(context) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                controller = runCatching { future.get() }.getOrNull()
            },
            ContextCompat.getMainExecutor(context),
        )
        onDispose {
            MediaController.releaseFuture(future)
            controller = null
        }
    }
    return controller
}

@Composable
fun rememberPlayerState(controller: MediaController?): PlayerState {
    val position = remember { PlaybackPosition() }
    var state by remember { mutableStateOf(PlayerState(position = position)) }

    DisposableEffect(controller) {
        val mc = controller
        if (mc == null) {
            state = PlayerState(position = position)
            return@DisposableEffect onDispose {}
        }

        var queueSnapshot = emptyList<Song>()
        var queueChanged = false

        fun sync(
            error: String? = null,
            rebuildQueue: Boolean = false,
            refreshCurrentQueueItem: Boolean = false,
        ) {
            val count = mc.mediaItemCount
            if (rebuildQueue) {
                val list = ArrayList<Song>(count)
                for (i in 0 until count) {
                    list.add(mc.getMediaItemAt(i).toSong())
                }
                queueSnapshot = list
            } else if (refreshCurrentQueueItem) {
                val idx = mc.currentMediaItemIndex
                val current = mc.currentMediaItem
                if (current != null && idx in queueSnapshot.indices) {
                    queueSnapshot = queueSnapshot.toMutableList().also { it[idx] = current.toSong() }
                }
            }
            val idx = mc.currentMediaItemIndex.coerceIn(-1, queueSnapshot.size - 1)
            val currentSong = if (idx in queueSnapshot.indices) queueSnapshot[idx] else mc.currentMediaItem?.toSong()
            val extras = mc.sessionExtras
            val playing = mc.isPlaying
            position.report(
                positionMs = mc.currentPosition.coerceAtLeast(0L),
                bufferedMs = mc.bufferedPosition.coerceAtLeast(0L),
                isPlaying = playing,
            )
            state = state.copy(
                song = currentSong,
                isPlaying = playing,
                durationMs = mc.duration.takeIf { it > 0L } ?: 0L,
                error = error,
                isLoading = mc.playbackState == Player.STATE_BUFFERING,
                repeatMode = mc.repeatMode,
                shuffleEnabled = QueueShuffle.enabled.value,
                autoplayEnabled = AppSettings.autoplay.value,
                queue = queueSnapshot,
                queueIndex = idx.coerceAtLeast(0),
                hasPrevious = mc.hasPreviousMediaItem(),
                hasNext = mc.hasNextMediaItem(),
                sleepTimerEndMs = extras.getLong(SESSION_EXTRA_SLEEP_END_MS, 0L),
                sleepEndOfTrack = extras.getBoolean(SESSION_EXTRA_SLEEP_END_OF_TRACK, false),
            )
        }

        val listener = object : Player.Listener {
            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED ||
                    timeline.windowCount != queueSnapshot.size
                ) {
                    queueChanged = true
                } else if (timeline.windowCount > 0 && queueSnapshot.isNotEmpty()) {
                    val window = Timeline.Window()
                    for (i in 0 until timeline.windowCount) {
                        timeline.getWindow(i, window)
                        val item = window.mediaItem
                        val entryId = item.queueEntryId
                        if (item.mediaId != queueSnapshot[i].videoId ||
                            (entryId != null && entryId != queueSnapshot[i].queueEntryId) ||
                            item.queueTier != queueSnapshot[i].queueTier
                        ) {
                            queueChanged = true
                            break
                        }
                    }
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                val reanchor = reason == Player.DISCONTINUITY_REASON_INTERNAL &&
                    newPosition.positionMs > oldPosition.positionMs
                if (!reanchor) position.seeks++
            }

            override fun onEvents(player: Player, events: Player.Events) {
                val rebuild = queueChanged.also { queueChanged = false }
                sync(
                    error = player.playerError?.localizedMessage,
                    rebuildQueue = rebuild,
                    refreshCurrentQueueItem = events.contains(Player.EVENT_MEDIA_METADATA_CHANGED),
                )
            }

            override fun onPlayerError(error: PlaybackException) {
                sync(error = error.localizedMessage)
            }
        }
        mc.addListener(listener)
        sync(error = mc.playerError?.localizedMessage, rebuildQueue = true)
        onDispose {
            mc.removeListener(listener)
        }
    }

    val foreground = rememberIsForeground()
    LaunchedEffect(controller, state.isPlaying, foreground) {
        val mc = controller ?: return@LaunchedEffect
        if (!state.isPlaying || !foreground) return@LaunchedEffect
        while (true) {
            position.report(
                positionMs = mc.currentPosition.coerceAtLeast(0L),
                bufferedMs = mc.bufferedPosition.coerceAtLeast(0L),
                isPlaying = mc.isPlaying,
            )
            val dur = mc.duration
            if (dur > 0L && dur != state.durationMs) {
                state = state.copy(durationMs = dur)
            }
            val extras = mc.sessionExtras
            val sleepEnd = extras.getLong(SESSION_EXTRA_SLEEP_END_MS, 0L)
            val sleepEot = extras.getBoolean(SESSION_EXTRA_SLEEP_END_OF_TRACK, false)
            if (sleepEnd != state.sleepTimerEndMs || sleepEot != state.sleepEndOfTrack) {
                state = state.copy(sleepTimerEndMs = sleepEnd, sleepEndOfTrack = sleepEot)
            }
            delay(250L)
        }
    }

    return state
}

// ─── Controller Actions ──────────────────────────────────────────────────────

fun MediaController.playSongs(
    songs: List<Song>,
    startIndex: Int = 0,
    source: QueueSource = QueueSource("Queue", PlaybackSourceType.QUEUE),
) {
    if (songs.isEmpty()) return
    val currentTimeline = (0 until mediaItemCount).map { getMediaItemAt(it).toSong() }
    val curIdx = currentMediaItemIndex
    val result = QueueCoordinator.buildContextQueue(
        currentTimeline = currentTimeline,
        currentIndex = curIdx,
        newContextSongs = songs,
        selectedIndex = startIndex.coerceIn(songs.indices),
        contextSource = source,
    )
    QueueShuffle.setCanonicalContext(songs.mapIndexed { idx, s -> s.toMediaItem(canonicalIndex = idx) })
    val items = result.timeline.map { it.toMediaItem() }
    setMediaItems(items, result.startIndex, 0L)
    prepare()
    play()
}

fun MediaController.playSingleSong(
    song: Song,
    source: QueueSource = QueueSource("Search", PlaybackSourceType.SEARCH),
) {
    val currentTimeline = (0 until mediaItemCount).map { getMediaItemAt(it).toSong() }
    val curIdx = currentMediaItemIndex
    val timeline = QueueCoordinator.buildOneOffQueue(
        currentTimeline = currentTimeline,
        currentIndex = curIdx,
        tappedSong = song,
        source = source,
    )
    QueueShuffle.clearCanonicalContext()
    val startIdx = (curIdx + 1).takeIf { currentTimeline.isNotEmpty() && curIdx in currentTimeline.indices } ?: 0
    val items = timeline.map { it.toMediaItem() }
    setMediaItems(items, startIdx.coerceIn(items.indices), 0L)
    prepare()
    play()
}

fun MediaController.playNext(song: Song) {
    val currentTimeline = (0 until mediaItemCount).map { getMediaItemAt(it).toSong() }
    val curIdx = currentMediaItemIndex
    val entry = with(QueueCoordinator) { song.asQueueEntry(QueueTier.USER_QUEUE) }
    val insertIdx = QueueCoordinator.findUserQueueInsertionIndex(currentTimeline, curIdx, isNext = true)
    addMediaItem(insertIdx.coerceIn(0, mediaItemCount), entry.toMediaItem())
    if (playbackState == Player.STATE_IDLE && mediaItemCount > 0) {
        prepare()
    }
}

fun MediaController.addToQueue(song: Song) {
    val currentTimeline = (0 until mediaItemCount).map { getMediaItemAt(it).toSong() }
    val curIdx = currentMediaItemIndex
    val entry = with(QueueCoordinator) { song.asQueueEntry(QueueTier.USER_QUEUE) }
    val insertIdx = QueueCoordinator.findUserQueueInsertionIndex(currentTimeline, curIdx, isNext = false)
    addMediaItem(insertIdx.coerceIn(0, mediaItemCount), entry.toMediaItem())
    if (playbackState == Player.STATE_IDLE && mediaItemCount > 0) {
        prepare()
    }
}

fun MediaController.jumpToQueueIndex(targetIndex: Int) {
    val count = mediaItemCount
    if (targetIndex !in 0 until count) return
    val curIdx = currentMediaItemIndex
    if (targetIndex < curIdx) {
        sendCustomCommand(
            SessionCommand(ACTION_REPLAY_FROM_HISTORY, Bundle.EMPTY),
            bundleOf(EXTRA_TARGET_INDEX to targetIndex),
        )
    } else {
        seekTo(targetIndex, 0L)
        if (!isPlaying) play()
    }
}

fun MediaController.toggleAutoplay() {
    sendCustomCommand(SessionCommand(ACTION_TOGGLE_AUTOPLAY, Bundle.EMPTY), Bundle.EMPTY)
}

fun MediaController.toggleShuffle() {
    sendCustomCommand(SessionCommand(ACTION_TOGGLE_SHUFFLE, Bundle.EMPTY), Bundle.EMPTY)
}

fun MediaController.clearUserQueue() {
    sendCustomCommand(SessionCommand(ACTION_CLEAR_USER_QUEUE, Bundle.EMPTY), Bundle.EMPTY)
}

fun MediaController.setSleepTimer(minutes: Int, endOfTrack: Boolean = false) {
    sendCustomCommand(
        SessionCommand(ACTION_SET_SLEEP_TIMER, Bundle.EMPTY),
        bundleOf(
            EXTRA_SLEEP_MINUTES to minutes,
            EXTRA_SLEEP_END_OF_TRACK to endOfTrack,
        ),
    )
}

fun MediaController.cancelSleepTimer() {
    sendCustomCommand(SessionCommand(ACTION_CANCEL_SLEEP_TIMER, Bundle.EMPTY), Bundle.EMPTY)
}

fun MediaController.cycleRepeatMode() {
    repeatMode = when (repeatMode) {
        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
        else -> Player.REPEAT_MODE_OFF
    }
}

fun MediaController.setPreferredAudioDevice(deviceId: Int?) {
    sendCustomCommand(
        SessionCommand(ACTION_SET_AUDIO_DEVICE, Bundle.EMPTY),
        bundleOf(EXTRA_AUDIO_DEVICE_ID to (deviceId ?: -1)),
    )
}

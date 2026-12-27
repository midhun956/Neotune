/*
 * Ported & adapted from BitChord (com.music.bitchord.playback.PlaybackService), GPL-3.0-or-later.
 */
package com.example.neotune.playback

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.os.bundleOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.Tracks
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.neotune.LocalStorage
import com.example.neotune.MainActivity
import com.example.neotune.R
import com.example.neotune.data.NerdStats
import com.example.neotune.data.TelemetryProvenance
import com.example.neotune.data.TrackLog
import com.example.neotune.data.innertube.StreamResolver
import com.example.neotune.data.model.QueueTier
import com.example.neotune.data.model.Song
import com.example.neotune.data.settings.AppSettings
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@UnstableApi
class PlaybackService : MediaSessionService() {

    private val serviceScope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private lateinit var exoPlayer: ExoPlayer
    private lateinit var sessionPlayer: StableSessionPlayer
    private var mediaSession: MediaSession? = null

    private val equalizerProcessor = EqualizerProcessor()

    private var autoplayJob: Job? = null
    private var lastAutoplaySeedId: String? = null
    private var isAutoplayLoading = false
    private var autoplayAheadSeen = 0
    private var repeatAllStash: List<MediaItem> = emptyList()
    private var repeatAllStashSeed: String? = null
    private var lastRepeatMode = Player.REPEAT_MODE_OFF
    private val sessionSongHistory = mutableListOf<Song>()

    private var sleepTimerJob: Job? = null
    private var sleepTimerEndMs = 0L
    private var sleepEndOfTrack = false

    private var saveStateJob: Job? = null
    private val recoveredVideoIds = HashSet<String>()
    @Volatile
    private var currentAudioInputFormat: Format? = null
    private var audioFormatForVideoId: String? = null

    private val json = Json { ignoreUnknownKeys = true }

    override fun onCreate() {
        super.onCreate()
        AudioCache.init(this)

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf<AudioProcessor>(equalizerProcessor))
                    .build()
            }
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        exoPlayer = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(AudioCache.dataSourceFactory(this)))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        syncDspSettings()
        serviceScope.launch {
            AppSettings.equalizerEnabled.collect { syncDspSettings() }
        }
        serviceScope.launch {
            AppSettings.equalizerBandsDb.collect { syncDspSettings() }
        }
        serviceScope.launch {
            AppSettings.loudnessNormalization.collect { syncDspSettings() }
        }
        serviceScope.launch {
            AppSettings.audioCacheLimitBytes.collect { AudioCache.updateLimit(it) }
        }

        exoPlayer.addListener(playerListener)
        exoPlayer.addAnalyticsListener(analyticsListener)
        sessionPlayer = StableSessionPlayer(exoPlayer)

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        mediaSession = MediaSession.Builder(this, sessionPlayer)
            .setSessionActivity(pendingIntent)
            .setCallback(sessionCallback)
            .build()

        restorePlaybackState()
        updateLikeButtonLayout()
        getSystemService(AudioManager::class.java)?.registerAudioDeviceCallback(
            audioDeviceCallback,
            Handler(Looper.getMainLooper()),
        )
    }

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            val activeId = _preferredAudioDeviceId.value ?: return
            if (removedDevices.any { it.id == activeId }) {
                exoPlayer.setPreferredAudioDevice(null)
                _preferredAudioDeviceId.value = null
            }
        }
    }

    private fun syncDspSettings() {
        equalizerProcessor.setTuning(
            enabled = AppSettings.equalizerEnabled.value,
            curve = manualCurve(AppSettings.equalizerBandsDb.value),
            balance = 0f,
        )
        applyLoudnessNormalization()
    }

    private fun applyLoudnessNormalization() {
        val enabled = AppSettings.loudnessNormalization.value
        val videoId = exoPlayer.currentMediaItem?.mediaId
        val loudnessDb = if (enabled && !videoId.isNullOrBlank()) {
            StreamResolver.loudnessDbFor(videoId)
        } else {
            null
        }
        // YouTube Music reports loudnessDb relative to target (-14 LUFS); positive values are louder
        // and attenuated cleanly without boosting quiet masters into clipping.
        val gain = if (loudnessDb != null && loudnessDb > 0.0) {
            Math.pow(10.0, -loudnessDb / 20.0).toFloat().coerceIn(0.25f, 1.0f)
        } else {
            1.0f
        }
        exoPlayer.volume = gain
    }

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (sleepEndOfTrack && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                exoPlayer.pause()
                clearSleepTimer()
                return
            }

            recoveredVideoIds.clear()
            syncDspSettings()

            if (mediaItem != null) {
                val song = mediaItem.toSong()
                if (audioFormatForVideoId != song.videoId) {
                    currentAudioInputFormat = null
                }
                TrackLog.onTrackStarted(song.videoId)
                recordRecentlyPlayed(song)
                updateLikeButtonLayout()
                publishNerdStats()
            } else {
                currentAudioInputFormat = null
                audioFormatForVideoId = null
                NerdStats.clear()
            }

            QueueCoordinator.consumePlayedUserQueue(exoPlayer)
            val trimCount = queueHistoryTrimCount(exoPlayer.currentMediaItemIndex)
            if (trimCount > 0) {
                exoPlayer.rotateExpiredHistory(trimCount)
            }

            lastAutoplaySeedId = null
            prefetchNextTrack()
            maybeLoadAutoplay()
            scheduleSaveState()
        }

        override fun onTracksChanged(tracks: Tracks) {
            applyLoudnessNormalization()
            publishNerdStats()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                refreshAutoplayIfQueueEmpty()
            }
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            prefetchNextTrack()
            refreshAutoplayIfQueueEmpty()
            scheduleSaveState()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            val previous = lastRepeatMode
            lastRepeatMode = repeatMode
            when {
                repeatMode == Player.REPEAT_MODE_ALL -> stashAutoplayTracks()
                previous == Player.REPEAT_MODE_ALL -> restoreAutoplayTracks()
            }
            if (repeatMode != Player.REPEAT_MODE_ALL) {
                lastAutoplaySeedId = null
                maybeLoadAutoplay()
            }
            savePlaybackStateNow()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) {
                savePlaybackStateNow()
            } else {
                prefetchNextTrack()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val currentItem = exoPlayer.currentMediaItem ?: return
            val videoId = currentItem.mediaId
            TrackLog.e(TAG, "Player error for $videoId: ${error.errorCodeName} - ${error.message}")

            // Attempt one stream-URL invalidation & re-prepare for recoverable IO/URL-expiry errors
            if (videoId.isNotBlank() && recoveredVideoIds.add(videoId)) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                StreamResolver.invalidate(videoId)
                TrackLog.i(TAG, "Retrying $videoId after invalidating cached stream URL")
                exoPlayer.seekTo(exoPlayer.currentMediaItemIndex, pos)
                exoPlayer.prepare()
                exoPlayer.play()
                return
            }

            // If still failing and there's a next track, advance gracefully instead of getting stuck
            if (exoPlayer.hasNextMediaItem()) {
                TrackLog.w(TAG, "Skipping unplayable track $videoId to next item")
                exoPlayer.seekToNextMediaItem()
                exoPlayer.prepare()
                exoPlayer.play()
            }
        }
    }

    private val analyticsListener = object : AnalyticsListener {
        override fun onAudioInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: DecoderReuseEvaluation?,
        ) {
            val mediaId = eventTime.timeline.takeIf { !it.isEmpty && eventTime.windowIndex < it.windowCount }
                ?.getWindow(eventTime.windowIndex, Timeline.Window())
                ?.mediaItem?.mediaId
                ?: exoPlayer.currentMediaItem?.mediaId
            audioFormatForVideoId = mediaId
            currentAudioInputFormat = format
            val khz = format.sampleRate.takeIf { it > 0 }?.let { String.format(java.util.Locale.ROOT, "%.1fkHz", it / 1000.0) } ?: "?kHz"
            val kbps = format.bitrate.takeIf { it > 0 }?.let { "${it / 1000}kbps" } ?: "bitrate n/a"
            val ch = format.channelCount.takeIf { it > 0 }?.let { "${it}ch" } ?: "?ch"
            TrackLog.i("DECODE", "$mediaId <- ${format.sampleMimeType} $khz $kbps $ch", about = mediaId)
            publishNerdStats()
        }
    }

    private fun publishNerdStats() {
        val item = exoPlayer.currentMediaItem ?: return
        val videoId = item.mediaId
        val format = (currentAudioInputFormat?.takeIf { audioFormatForVideoId == videoId } ?: exoPlayer.audioFormat)
        val mime = format?.sampleMimeType ?: NerdStats.resolvedMime(videoId)
        val sampleRate = format?.sampleRate?.takeIf { it > 0 }
        val channels = format?.channelCount?.takeIf { it > 0 }
        val bitDepth = format?.pcmEncoding?.let { encoding ->
            when (encoding) {
                C.ENCODING_PCM_8BIT -> 8
                C.ENCODING_PCM_16BIT -> 16
                C.ENCODING_PCM_24BIT, C.ENCODING_PCM_24BIT_BIG_ENDIAN -> 24
                C.ENCODING_PCM_32BIT, C.ENCODING_PCM_32BIT_BIG_ENDIAN -> 32
                else -> null
            }
        }
        val (bitrate, provenance) = when {
            format?.averageBitrate != null && format.averageBitrate > 0 ->
                ((format.averageBitrate + 500) / 1000) to TelemetryProvenance.AUTHORITATIVE
            format?.bitrate != null && format.bitrate > 0 ->
                ((format.bitrate + 500) / 1000) to TelemetryProvenance.AUTHORITATIVE
            NerdStats.resolvedBitrate(videoId) != null ->
                NerdStats.resolvedBitrate(videoId) to TelemetryProvenance.DERIVED
            else -> null to TelemetryProvenance.UNKNOWN
        }
        val isLocal = item.localConfiguration?.uri?.scheme == "file" ||
            java.io.File(filesDir, "offline_cache/$videoId").exists()
        val sourceName = if (isLocal) "Offline Download" else "YouTube Music"
        val container = format?.containerMimeType ?: item.localConfiguration?.mimeType
        NerdStats.publish(
            NerdStats.Snapshot(
                mimeType = mime,
                bitrateKbps = bitrate,
                sampleRateHz = sampleRate,
                channels = channels,
                bitDepth = bitDepth,
                sourceName = sourceName,
                container = container,
                bitrateProvenance = provenance,
                mediaId = videoId,
            )
        )
    }

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnectAsync(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.ConnectionResult> {
            val builder = MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
            val result = builder.build()
            if (!controller.isTrusted) return Futures.immediateFuture(result)
            val sessionCommands = result.availableSessionCommands.buildUpon()
                .add(SessionCommand(ACTION_TOGGLE_LIKE, Bundle.EMPTY))
                .add(SessionCommand(ACTION_TOGGLE_AUTOPLAY, Bundle.EMPTY))
                .add(SessionCommand(ACTION_TOGGLE_SHUFFLE, Bundle.EMPTY))
                .add(SessionCommand(ACTION_SET_SLEEP_TIMER, Bundle.EMPTY))
                .add(SessionCommand(ACTION_CANCEL_SLEEP_TIMER, Bundle.EMPTY))
                .add(SessionCommand(ACTION_CLEAR_USER_QUEUE, Bundle.EMPTY))
                .add(SessionCommand(ACTION_REPLAY_FROM_HISTORY, Bundle.EMPTY))
                .add(SessionCommand(ACTION_SET_AUDIO_DEVICE, Bundle.EMPTY))
                .build()
            return Futures.immediateFuture(builder.setAvailableSessionCommands(sessionCommands).build())
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                ACTION_TOGGLE_LIKE -> toggleCurrentSongLike()
                ACTION_TOGGLE_AUTOPLAY -> {
                    val next = !AppSettings.autoplay.value
                    AppSettings.setAutoplay(next)
                    if (!next) {
                        autoplayJob?.cancel()
                        autoplayJob = null
                        isAutoplayLoading = false
                        lastAutoplaySeedId = null
                        dropAutoplayTracksFromQueue()
                        publishSessionExtras()
                    } else {
                        lastAutoplaySeedId = null
                        maybeLoadAutoplay()
                    }
                }
                ACTION_TOGGLE_SHUFFLE -> {
                    QueueShuffle.toggle(exoPlayer)
                    scheduleSaveState()
                }
                ACTION_SET_SLEEP_TIMER -> {
                    val minutes = args.getInt(EXTRA_SLEEP_MINUTES, 0)
                    val endOfTrack = args.getBoolean(EXTRA_SLEEP_END_OF_TRACK, false)
                    startSleepTimer(minutes, endOfTrack)
                }
                ACTION_CANCEL_SLEEP_TIMER -> clearSleepTimer()
                ACTION_CLEAR_USER_QUEUE -> {
                    QueueCoordinator.clearUserQueue(exoPlayer)
                    scheduleSaveState()
                }
                ACTION_REPLAY_FROM_HISTORY -> {
                    val targetIdx = args.getInt(EXTRA_TARGET_INDEX, -1)
                    if (targetIdx >= 0) {
                        QueueCoordinator.replayFromHistory(exoPlayer, targetIdx)
                        if (!exoPlayer.isPlaying) exoPlayer.play()
                    }
                }
                ACTION_SET_AUDIO_DEVICE -> {
                    val deviceId = args.getInt(EXTRA_AUDIO_DEVICE_ID, -1)
                    val audioManager = getSystemService(AudioManager::class.java)
                    val target = if (deviceId > 0) {
                        audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                            ?.firstOrNull { it.id == deviceId }
                    } else {
                        null
                    }
                    exoPlayer.setPreferredAudioDevice(target)
                    _preferredAudioDeviceId.value = target?.id
                    TrackLog.i(
                        TAG,
                        "Audio output switched to ${target?.productName ?: target?.type ?: "system default"}",
                    )
                }
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    private fun toggleCurrentSongLike() {
        val current = exoPlayer.currentMediaItem?.toSong() ?: return
        val liked = LocalStorage.loadLikedSongs(this).toMutableList()
        val existingIdx = liked.indexOfFirst { it.videoId == current.videoId }
        if (existingIdx >= 0) {
            liked.removeAt(existingIdx)
        } else {
            liked.add(0, current.toSongResult())
        }
        LocalStorage.saveLikedSongs(this, liked)
        updateLikeButtonLayout()
    }

    private fun updateLikeButtonLayout() {
        val session = mediaSession ?: return
        val currentId = exoPlayer.currentMediaItem?.mediaId
        val isLiked = currentId != null && LocalStorage.loadLikedSongs(this).any { it.videoId == currentId }
        val likeButton = CommandButton.Builder(
            if (isLiked) CommandButton.ICON_HEART_FILLED else CommandButton.ICON_HEART_UNFILLED,
        )
            .setSessionCommand(SessionCommand(ACTION_TOGGLE_LIKE, Bundle.EMPTY))
            .setDisplayName(if (isLiked) "Unlike" else "Like")
            .setEnabled(currentId != null)
            .build()
        session.setCustomLayout(listOf(likeButton))
    }

    private fun prefetchNextTrack() {
        val cur = exoPlayer.currentMediaItemIndex
        val nextIdx = cur + 1
        if (nextIdx in 0 until exoPlayer.mediaItemCount) {
            val nextId = exoPlayer.getMediaItemAt(nextIdx).mediaId
            AudioCache.prefetchNext(nextId)
        }
    }

    private fun maybeLoadAutoplay() {
        val enabled = AppSettings.autoplay.value
        val repeatAll = exoPlayer.repeatMode == Player.REPEAT_MODE_ALL
        val curIdx = exoPlayer.currentMediaItemIndex
        val count = exoPlayer.mediaItemCount
        if (!enabled || repeatAll || curIdx !in 0 until count) return

        val queuedAutoplay = (curIdx + 1 until count)
            .count { exoPlayer.getMediaItemAt(it).queueTier == QueueTier.AUTOPLAY }
        val nonAutoplayAhead = (curIdx + 1 until count)
            .any { exoPlayer.getMediaItemAt(it).queueTier != QueueTier.AUTOPLAY }
        val needed = MAX_QUEUED_AUTOPLAY - queuedAutoplay
        if (needed <= 0) return

        val atTailOrLow = autoplayQueueNeedsRefresh(enabled, repeatAll, curIdx, count, isAutoplayLoading) ||
            (!nonAutoplayAhead && queuedAutoplay <= 2 && !isAutoplayLoading)
        if (!atTailOrLow) return

        val seedSong = exoPlayer.getMediaItemAt(curIdx).toSong()
        if (seedSong.videoId.isBlank() || seedSong.videoId == lastAutoplaySeedId) return
        lastAutoplaySeedId = seedSong.videoId
        sessionSongHistory += seedSong

        isAutoplayLoading = true
        publishSessionExtras()
        autoplayJob?.cancel()
        autoplayJob = serviceScope.launch {
            try {
                var seedBack = 0
                repeat(2) { attempt ->
                    if (!AppSettings.autoplay.value ||
                        exoPlayer.repeatMode == Player.REPEAT_MODE_ALL ||
                        exoPlayer.currentMediaItem?.mediaId != seedSong.videoId
                    ) {
                        return@launch
                    }
                    val queueSongs = (0 until exoPlayer.mediaItemCount).map { exoPlayer.getMediaItemAt(it).toSong() }
                    val existing = queueSongs + sessionSongHistory
                    val effectiveSeed = if (seedBack == 0) {
                        seedSong
                    } else {
                        val backIdx = (exoPlayer.currentMediaItemIndex - seedBack).coerceAtLeast(0)
                        exoPlayer.getMediaItemAt(backIdx).toSong()
                    }
                    val roomNow = MAX_QUEUED_AUTOPLAY -
                        (exoPlayer.currentMediaItemIndex + 1 until exoPlayer.mediaItemCount)
                            .count { exoPlayer.getMediaItemAt(it).queueTier == QueueTier.AUTOPLAY }
                    if (roomNow <= 0) return@launch

                    val tracks = loadAutoplayTracks(existing, effectiveSeed, roomNow).getOrNull().orEmpty()
                    if (!AppSettings.autoplay.value ||
                        exoPlayer.repeatMode == Player.REPEAT_MODE_ALL ||
                        exoPlayer.currentMediaItem?.mediaId != seedSong.videoId
                    ) {
                        return@launch
                    }
                    if (tracks.isNotEmpty()) {
                        val queuedNow = (0 until exoPlayer.mediaItemCount).map { exoPlayer.getMediaItemAt(it).toSong() }
                        val fresh = tracks.filterNot { candidate ->
                            queuedNow.any { QueueBuilder.isSameRecording(it, candidate) }
                        }
                        if (fresh.isNotEmpty()) {
                            exoPlayer.addMediaItems(fresh.map { it.toMediaItem() })
                            sessionSongHistory += fresh
                            autoplayAheadSeen = (exoPlayer.currentMediaItemIndex + 1 until exoPlayer.mediaItemCount)
                                .count { exoPlayer.getMediaItemAt(it).queueTier == QueueTier.AUTOPLAY }
                            scheduleSaveState()
                            return@launch
                        }
                    }
                    if (attempt == 0) {
                        delay(1200L)
                        seedBack = 1
                    }
                }
                // Nothing could be appended; release seed so a retry can succeed later
                lastAutoplaySeedId = null
            } finally {
                isAutoplayLoading = false
                publishSessionExtras()
            }
        }
    }

    private fun refreshAutoplayIfQueueEmpty() {
        if (!AppSettings.autoplay.value || exoPlayer.repeatMode == Player.REPEAT_MODE_ALL) return
        val curIdx = exoPlayer.currentMediaItemIndex
        val count = exoPlayer.mediaItemCount
        if (curIdx !in 0 until count) return
        val aheadNow = (curIdx + 1 until count)
            .count { exoPlayer.getMediaItemAt(it).queueTier == QueueTier.AUTOPLAY }
        val tailShrank = aheadNow < autoplayAheadSeen
        autoplayAheadSeen = aheadNow
        val nonAutoplayAhead = (curIdx + 1 until count)
            .any { exoPlayer.getMediaItemAt(it).queueTier != QueueTier.AUTOPLAY }
        if (!isAutoplayLoading && (curIdx == count - 1 || (tailShrank && !nonAutoplayAhead && aheadNow <= 2))) {
            lastAutoplaySeedId = null
            maybeLoadAutoplay()
        }
    }

    private fun dropAutoplayTracksFromQueue(): List<MediaItem> {
        val dropped = mutableListOf<MediaItem>()
        for (index in exoPlayer.mediaItemCount - 1 downTo exoPlayer.currentMediaItemIndex + 1) {
            val item = exoPlayer.getMediaItemAt(index)
            if (item.queueTier != QueueTier.AUTOPLAY) continue
            dropped += item
            exoPlayer.removeMediaItem(index)
        }
        return dropped.reversed()
    }

    private fun stashAutoplayTracks() {
        if (repeatAllStash.isNotEmpty()) return
        val dropped = dropAutoplayTracksFromQueue()
        if (dropped.isEmpty()) return
        repeatAllStash = dropped
        repeatAllStashSeed = exoPlayer.currentMediaItem?.mediaId
    }

    private fun restoreAutoplayTracks() {
        val stashed = repeatAllStash
        val seed = repeatAllStashSeed
        repeatAllStash = emptyList()
        repeatAllStashSeed = null
        lastAutoplaySeedId = null
        if (stashed.isEmpty() || !AppSettings.autoplay.value) return
        if (exoPlayer.currentMediaItem?.mediaId != seed) return
        val present = (0 until exoPlayer.mediaItemCount).mapTo(mutableSetOf()) { exoPlayer.getMediaItemAt(it).mediaId }
        val restored = stashed.filter { it.mediaId !in present }
        if (restored.isEmpty()) return
        exoPlayer.addMediaItems(restored)
    }

    private fun startSleepTimer(minutes: Int, endOfTrack: Boolean) {
        sleepTimerJob?.cancel()
        if (endOfTrack) {
            sleepEndOfTrack = true
            sleepTimerEndMs = 0L
            publishSessionExtras()
            return
        }
        if (minutes <= 0) {
            clearSleepTimer()
            return
        }
        sleepEndOfTrack = false
        val durationMs = minutes * 60_000L
        sleepTimerEndMs = System.currentTimeMillis() + durationMs
        publishSessionExtras()
        sleepTimerJob = serviceScope.launch {
            delay(durationMs)
            exoPlayer.pause()
            clearSleepTimer()
        }
    }

    private fun clearSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepTimerEndMs = 0L
        sleepEndOfTrack = false
        publishSessionExtras()
    }

    private fun publishSessionExtras() {
        mediaSession?.setSessionExtras(
            bundleOf(
                SESSION_EXTRA_SLEEP_END_MS to sleepTimerEndMs,
                SESSION_EXTRA_SLEEP_END_OF_TRACK to sleepEndOfTrack,
                SESSION_EXTRA_AUTOPLAY_LOADING to isAutoplayLoading,
            ),
        )
    }

    private fun recordRecentlyPlayed(song: Song) {
        serviceScope.launch(Dispatchers.IO) {
            val current = LocalStorage.loadRecentlyPlayed(this@PlaybackService).toMutableList()
            current.removeAll { it.videoId == song.videoId }
            current.add(0, song.toSongResult())
            LocalStorage.saveRecentlyPlayed(this@PlaybackService, current.take(50))
            LocalStorage.incrementPlayCount(this@PlaybackService, song.videoId)
        }
    }

    private fun scheduleSaveState() {
        saveStateJob?.cancel()
        saveStateJob = serviceScope.launch {
            delay(1500L)
            savePlaybackStateNow()
        }
    }

    private fun savePlaybackStateNow() {
        val count = exoPlayer.mediaItemCount
        val songs = (0 until count).map { exoPlayer.getMediaItemAt(it).toSong() }
        val prefs = getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_QUEUE_JSON, json.encodeToString(songs))
            .putInt(KEY_CURRENT_INDEX, exoPlayer.currentMediaItemIndex.coerceAtLeast(0))
            .putLong(KEY_POSITION_MS, exoPlayer.currentPosition.coerceAtLeast(0L))
            .putInt(KEY_REPEAT_MODE, exoPlayer.repeatMode)
            .putBoolean(KEY_SHUFFLE, QueueShuffle.enabled.value)
            .apply()
    }

    private fun restorePlaybackState() {
        serviceScope.launch {
            val restored = kotlinx.coroutines.withContext(Dispatchers.IO) {
                val prefs = getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
                val queueJson = prefs.getString(KEY_QUEUE_JSON, null) ?: return@withContext null
                val songs = runCatching { json.decodeFromString<List<Song>>(queueJson) }.getOrNull()
                    ?.takeIf { it.isNotEmpty() }
                    ?: return@withContext null
                val index = prefs.getInt(KEY_CURRENT_INDEX, 0).coerceIn(songs.indices)
                val positionMs = prefs.getLong(KEY_POSITION_MS, 0L).coerceAtLeast(0L)
                val repeatMode = prefs.getInt(KEY_REPEAT_MODE, Player.REPEAT_MODE_OFF)
                val shuffle = prefs.getBoolean(KEY_SHUFFLE, false)
                val items = songs.map { it.toMediaItem() }
                Triple(items, index to positionMs, repeatMode to shuffle)
            } ?: return@launch

            if (exoPlayer.mediaItemCount > 0) return@launch
            val (items, posPair, modePair) = restored
            val (index, positionMs) = posPair
            val (repeatMode, shuffle) = modePair

            lastRepeatMode = repeatMode
            exoPlayer.repeatMode = repeatMode
            QueueShuffle.setEnabled(shuffle)
            exoPlayer.playWhenReady = false
            exoPlayer.setMediaItems(items, index, positionMs)
            updateLikeButtonLayout()
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        savePlaybackStateNow()
        if (!exoPlayer.playWhenReady || exoPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        getSystemService(AudioManager::class.java)?.unregisterAudioDeviceCallback(audioDeviceCallback)
        savePlaybackStateNow()
        sleepTimerJob?.cancel()
        autoplayJob?.cancel()
        serviceScope.cancel()
        mediaSession?.run {
            exoPlayer.removeListener(playerListener)
            exoPlayer.removeAnalyticsListener(analyticsListener)
            sessionPlayer.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    companion object {
        private const val TAG = "NeoTune"
        private const val ACTION_TOGGLE_LIKE = "com.example.neotune.ACTION_TOGGLE_LIKE"
        private const val STATE_PREFS = "neotune_playback_state"
        private const val KEY_QUEUE_JSON = "queue_json"
        private const val KEY_CURRENT_INDEX = "current_index"
        private const val KEY_POSITION_MS = "position_ms"
        private const val KEY_REPEAT_MODE = "repeat_mode"
        private const val KEY_SHUFFLE = "shuffle"

        private val _preferredAudioDeviceId = MutableStateFlow<Int?>(null)
        val preferredAudioDeviceId: StateFlow<Int?> = _preferredAudioDeviceId.asStateFlow()
    }
}

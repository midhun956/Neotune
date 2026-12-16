/*
 * Ported from BitChord (com.music.bitchord.data.NerdStats), GPL-3.0-or-later.
 */
package com.example.neotune.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

enum class TelemetryProvenance {
    AUTHORITATIVE,
    MEASURED,
    DERIVED,
    UNKNOWN,
}

data class StreamFormat(
    val mimeType: String? = null,
    val bitrateKbps: Int? = null,
    val sampleRateHz: Int? = null,
    val bitDepth: Int? = null,
    val channels: Int? = null,
    val isLossless: Boolean = false,
) {
    val summary: String
        get() = listOfNotNull(
            mimeType?.substringAfter('/'),
            bitDepth?.let { "$it-bit" },
            sampleRateHz?.let { "${it / 1000.0}kHz" },
            bitrateKbps?.let { "${it}kbps" },
        ).joinToString(" · ")
}

/**
 * What the audio decoder is actually being fed, for audio quality & stats display.
 */
object NerdStats {
    class Snapshot(
        val mimeType: String?,
        val bitrateKbps: Int?,
        val sampleRateHz: Int?,
        val channels: Int?,
        val bitDepth: Int? = null,
        val claimed: StreamFormat? = null,
        val sourceName: String? = null,
        val container: String? = null,
        val bitrateProvenance: TelemetryProvenance = TelemetryProvenance.UNKNOWN,
        val pcmDataRateKbps: Int? = null,
        val mediaId: String? = null,
    ) {
        val isLossless: Boolean
            get() = isLosslessMime(mimeType)

        val isDolbyAtmos: Boolean
            get() = isDolbyAtmosMime(mimeType)

        val isHiRes: Boolean
            get() = isLossless && ((bitDepth ?: 0) > 16 || (sampleRateHz ?: 0) > 48_000)

        val isHiQuality: Boolean
            get() = !isLossless && (bitrateKbps ?: 0) >= 192
    }

    private val _current = MutableStateFlow<Snapshot?>(null)
    val current: StateFlow<Snapshot?> = _current.asStateFlow()

    private val resolvedBitrates = ConcurrentHashMap<String, Int>()
    private val resolvedMimes = ConcurrentHashMap<String, String>()

    fun onStreamPicked(videoId: String, kbps: Int) = recordResolved(videoId, kbps)

    fun recordResolved(videoId: String, kbps: Int, mimeType: String? = null) {
        if (kbps > 0) resolvedBitrates[videoId] = kbps
        if (!mimeType.isNullOrBlank()) resolvedMimes[videoId] = mimeType
    }

    fun resolvedBitrate(videoId: String): Int? = resolvedBitrates[videoId]
    fun resolvedMime(videoId: String): String? = resolvedMimes[videoId]

    fun publish(snapshot: Snapshot?) {
        _current.value = snapshot
    }

    fun clear() {
        _current.value = null
    }

    fun isLosslessMime(mime: String?): Boolean {
        val m = mime?.lowercase() ?: return false
        return m.contains("flac") || m.contains("alac") || m.contains("wav") ||
            m.contains("pcm") || m.contains("raw") || m.contains("dsd") || m.contains("aiff")
    }

    fun isDolbyAtmosMime(mime: String?): Boolean {
        val m = mime?.lowercase() ?: return false
        return m.contains("eac3") || m.contains("ac4") || m.contains("ec-3")
    }
}

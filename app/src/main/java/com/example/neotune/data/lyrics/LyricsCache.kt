package com.example.neotune.data.lyrics

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Local-only cache for fetched lyrics (LRC / Enhanced LRC) and per-track timing offsets.
 */
object LyricsCache {
    private const val DIR_NAME = "offline_lyrics"
    private const val OFFSET_PREFS = "neotune_lyrics_offsets"
    private const val SOURCE_PREFIX = "[source:"
    private const val FORMAT_ENHANCED = "[format:enhanced]"

    suspend fun load(context: Context, videoId: String): Pair<String?, List<LyricLine>>? =
        withContext(Dispatchers.IO) {
            val file = File(File(context.filesDir, DIR_NAME), "$videoId.lrc")
            if (!file.exists() || file.length() == 0L) return@withContext null
            val raw = runCatching { file.readText() }.getOrNull() ?: return@withContext null

            var provider: String? = null
            var isEnhancedFormat = false
            val bodyLines = mutableListOf<String>()
            raw.lineSequence().forEachIndexed { idx, line ->
                when {
                    idx == 0 && line.startsWith(SOURCE_PREFIX) -> {
                        provider = line.removePrefix(SOURCE_PREFIX).removeSuffix("]").trim().ifBlank { null }
                    }
                    idx <= 1 && line == FORMAT_ENHANCED -> {
                        isEnhancedFormat = true
                    }
                    else -> bodyLines += line
                }
            }
            val lrcBody = bodyLines.joinToString("\n")
            val parsed = parseCachedBody(lrcBody, isEnhancedFormat)
            if (parsed.isEmpty()) return@withContext null

            // Older cache entries were written with plain toLrc(), stripping word timings.
            // Re-fetch once for providers that support word-by-word sync.
            if (!isEnhancedFormat &&
                parsed.none { it.isWordSynced } &&
                provider != null &&
                LyricsSource.entries.any { it.wordSynced && it.label == provider }
            ) {
                return@withContext null
            }

            provider to parsed
        }

    internal fun parseCachedBody(lrcBody: String, isEnhancedFormat: Boolean): List<LyricLine> {
        if (lrcBody.isBlank()) return emptyList()
        if (isEnhancedFormat) {
            LrcLib.parseLrc(lrcBody).takeIf { it.isNotEmpty() }?.let { return it }
        }
        return EnhancedLrc.parse(lrcBody).ifEmpty {
            LrcLib.parseLrc(lrcBody)
        }.ifEmpty {
            lrcBody.lines().filter { it.isNotBlank() }.map { LyricLine(timeMs = -1L, text = it) }
        }
    }

    internal fun encodeForCache(source: LyricsSource, lines: List<LyricLine>): String {
        val enhanced = lines.toEnhancedLrc()
        val hasWordSync = enhanced.isNotEmpty()
        val body = if (hasWordSync) enhanced else lines.toLrc()
        return buildString {
            append(SOURCE_PREFIX).append(source.label).append("]\n")
            if (hasWordSync) {
                append(FORMAT_ENHANCED).append('\n')
            }
            append(body)
        }
    }

    suspend fun save(context: Context, videoId: String, source: LyricsSource, lines: List<LyricLine>) {
        if (lines.isEmpty()) return
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
            val file = File(dir, "$videoId.lrc")
            val content = encodeForCache(source, lines)
            val tmp = File(dir, "$videoId.lrc.tmp")
            tmp.writeText(content)
            tmp.renameTo(file)
        }
    }

    fun getOffsetMs(context: Context, videoId: String): Long =
        context.getSharedPreferences(OFFSET_PREFS, Context.MODE_PRIVATE)
            .getLong(videoId, 0L)

    fun setOffsetMs(context: Context, videoId: String, offsetMs: Long) {
        context.getSharedPreferences(OFFSET_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(videoId, offsetMs)
            .apply()
    }
}

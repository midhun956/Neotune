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

    suspend fun load(context: Context, videoId: String): Pair<String?, List<LyricLine>>? =
        withContext(Dispatchers.IO) {
            val file = File(File(context.filesDir, DIR_NAME), "$videoId.lrc")
            if (!file.exists() || file.length() == 0L) return@withContext null
            val raw = runCatching { file.readText() }.getOrNull() ?: return@withContext null
            val firstLine = raw.lineSequence().firstOrNull().orEmpty()
            val provider = if (firstLine.startsWith("[source:")) {
                firstLine.removePrefix("[source:").removeSuffix("]").trim().ifBlank { null }
            } else {
                null
            }
            val lrcBody = if (firstLine.startsWith("[source:")) {
                raw.substringAfter('\n', "")
            } else {
                raw
            }
            val parsed = EnhancedLrc.parse(lrcBody).ifEmpty {
                LrcLib.parseLrc(lrcBody)
            }.ifEmpty {
                lrcBody.lines().filter { it.isNotBlank() }.map { LyricLine(timeMs = -1L, text = it) }
            }
            if (parsed.isEmpty()) null else (provider to parsed)
        }

    suspend fun save(context: Context, videoId: String, source: LyricsSource, lines: List<LyricLine>) {
        if (lines.isEmpty()) return
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
            val file = File(dir, "$videoId.lrc")
            val body = lines.toLrc()
            val content = "[source:${source.label}]\n$body"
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

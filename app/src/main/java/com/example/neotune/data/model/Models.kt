/*
 * Ported from BitChord (com.music.bitchord.data.model), GPL-3.0-or-later.
 */
package com.example.neotune.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/** Tier of an item in the playback queue. */
enum class QueueTier {
    /** Explicitly queued by user ("Play Next", "Add to Queue", or preserved user queue). */
    USER_QUEUE,
    /** Part of the active Album, Playlist, or Artist collection context. */
    CONTEXT,
    /** Dynamically generated radio recommendations appended when context/user queue ends. */
    AUTOPLAY,
}

/** Identity of one occurrence in a live queue, independent of its timeline index. */
@Immutable
data class QueueEntryIdentity(
    val mediaId: String,
    val queueEntryId: String?,
    val occurrence: Int,
)

@Immutable
@Serializable
data class ArtistRef(
    val name: String,
    val browseId: String? = null,
)

@Immutable
@Serializable
data class WatchTarget(
    val playlistId: String,
    val videoId: String? = null,
    val params: String? = null,
)

enum class PlaybackSourceType {
    HOME,
    SEARCH,
    HISTORY,
    REPLAY,
    EXPLORE,
    BROWSE,
    SHARED_LINK,
    QUEUE,
}

/** A playable YouTube Music or local track. */
@Immutable
@Serializable
data class Song(
    val videoId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String?,
    val durationText: String? = null,
    val artistId: String? = null,
    val artists: List<ArtistRef> = emptyList(),
    val albumId: String? = null,
    val albumName: String? = null,
    val isVideo: Boolean = false,
    val isVideoOrigin: Boolean = isVideo,
    val setVideoId: String? = null,
    val queueTier: QueueTier = QueueTier.CONTEXT,
    val queueEntryId: String? = null,
    val radioName: String? = null,
    val localUri: String? = null,
    val downloadFormat: String? = null,
    val localPath: String? = null,
    val localDateAddedSeconds: Long? = null,
    val localDateModifiedSeconds: Long? = null,
    val trackNumber: Int? = null,
    val isExplicit: Boolean? = null,
    val playbackSource: String? = null,
    val playbackSourceType: PlaybackSourceType? = null,
    val playbackSourceId: String? = null,
) {
    val fromAutoplay: Boolean get() = queueTier == QueueTier.AUTOPLAY
}

fun Song.artworkAt(px: Int): String? = thumbnailUrl.artworkAt(px)

fun Song.isSameTrackAs(other: Song?): Boolean {
    other ?: return false
    return title == other.title && artist == other.artist
}

fun playingRowMatcher(rows: List<Song>, current: Song?): (Song) -> Boolean {
    current ?: return { false }
    val sameId = rows.filter { it.videoId == current.videoId }
    if (sameId.isNotEmpty()) {
        val slot = current.setVideoId
        if (slot != null && sameId.any { it.setVideoId == slot }) {
            return { it.videoId == current.videoId && it.setVideoId == slot }
        }
        return { it.videoId == current.videoId }
    }
    val byName = rows.firstOrNull { it.isSameTrackAs(current) } ?: return { false }
    return { it == byName }
}

fun Song.durationMillis(): Long = durationText.durationMillis()

fun String?.durationMillis(): Long {
    val parts = this?.trim()?.takeIf { it.isNotEmpty() }?.split(":") ?: return 0L
    val numbers = parts.map { it.trim().toLongOrNull() ?: return 0L }
    val seconds = when (numbers.size) {
        2 -> numbers[0] * 60 + numbers[1]
        3 -> numbers[0] * 3_600 + numbers[1] * 60 + numbers[2]
        else -> return 0L
    }
    return (seconds * 1_000).coerceAtLeast(0L)
}

fun String?.artworkAt(px: Int): String? {
    if (this == null) return null
    val sized = this.replace(SIZE_HINT, "w$px-h$px")
    return when {
        isGoogleImageHost(this) -> sized.replace(PARAM_SIZE_HINT, "=s$px")
        isYouTubeThumbnailHost(this) -> upgradeYouTubeThumbnail(sized, px)
        else -> sized
    }
}

private fun isGoogleImageHost(url: String): Boolean {
    val host = url.substringAfter("://", "")
        .ifEmpty { url.substringAfter("//", "") }
        .substringBefore('/')
        .substringBefore(':')
        .substringBefore('?')
        .lowercase()
    return host == "ggpht.com" || host.endsWith(".ggpht.com") ||
        host == "googleusercontent.com" || host.endsWith(".googleusercontent.com")
}

internal fun isYouTubeThumbnailHost(url: String): Boolean {
    val host = url.substringAfter("://", "")
        .ifEmpty { url.substringAfter("//", "") }
        .substringBefore('/')
        .substringBefore(':')
        .substringBefore('?')
        .lowercase()
    return host == "i.ytimg.com" || host.endsWith(".ytimg.com") ||
        host == "img.youtube.com" || host.endsWith(".youtube.com")
}

/**
 * True when [url] looks like square/album artwork rather than a 16:9 YouTube
 * video frame thumbnail.
 */
fun isCleanSquareArtworkUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    return isGoogleImageHost(url) && !isYouTubeThumbnailHost(url)
}

/**
 * Prefers catalogue songs (`!isVideo`) with clean square album art ahead of
 * music-video uploads or landscape `ytimg.com` thumbnails. Falls back to the
 * original list when no non-video tracks are available.
 */
fun List<Song>.preferSongsOverVideos(minPreferredCount: Int = 1): List<Song> {
    if (isEmpty()) return this
    val songsOnly = filterNot { it.isVideo }
    val pool = if (songsOnly.size >= minPreferredCount) songsOnly else this
    val clean = pool.filter { isCleanSquareArtworkUrl(it.thumbnailUrl) }
    val other = pool.filterNot { isCleanSquareArtworkUrl(it.thumbnailUrl) }
    return clean + other
}

private val YT_THUMB_NAME_REGEX = Regex("/(default|mqdefault|hqdefault|sddefault|hq720|maxresdefault)\\.([a-zA-Z0-9]+)")
private val YT_UPGRADED_RENDITIONS = setOf("sddefault", "hq720", "maxresdefault")

internal fun upgradeYouTubeThumbnail(url: String, px: Int): String {
    val match = YT_THUMB_NAME_REGEX.find(url) ?: return url
    val current = match.groupValues[1]
    val target = when {
        px >= 720 -> "maxresdefault"
        px >= 240 -> "sddefault"
        current in YT_UPGRADED_RENDITIONS -> "hqdefault"
        else -> return url
    }
    return if (target == current) url else withRendition(url, match, target)
}

fun youTubeThumbnailFallback(url: String): String? {
    if (!isYouTubeThumbnailHost(url)) return null
    val match = YT_THUMB_NAME_REGEX.find(url) ?: return null
    if (match.groupValues[1] !in YT_UPGRADED_RENDITIONS) return null
    return withRendition(url, match, "hqdefault")
}

private fun withRendition(url: String, match: MatchResult, rendition: String): String =
    (url.substring(0, match.range.first) + "/$rendition.${match.groupValues[2]}" + url.substring(match.range.last + 1))
        .substringBefore('?')

private val SIZE_HINT = Regex("""w\d+-h\d+""")
private val PARAM_SIZE_HINT = Regex("""=s\d+""")

const val ROW_ART_PX = 160
const val CARD_ART_PX = 480
const val HEADER_ART_PX = 720
const val NOTIFICATION_ART_PX = 544
const val PLAYER_ART_PX = 1200
const val PLAYER_ART_MEMORY_CACHE_KEY_EXTRA = "neotune_art_px"

/**
 * Resolves a context-appropriate artwork pixel budget scaled gently by display
 * density so high-DPI screens get crisp edges without over-fetching on mdpi/hdpi.
 */
fun scaledArtPx(basePx: Int, density: Float, maxPx: Int = basePx): Int {
    val factor = (density / 2.5f).coerceIn(0.75f, 1.35f)
    return (basePx * factor).toInt().coerceIn(64, maxPx)
}

enum class BrowseType { ALBUM, ARTIST, PLAYLIST, OTHER }

@Immutable
data class BrowseItem(
    val browseId: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String?,
    val type: BrowseType,
)

@Immutable
sealed interface SearchResult {
    @Immutable
    data class TopTrack(val song: Song) : SearchResult
    @Immutable
    data class Track(val song: Song) : SearchResult
    @Immutable
    data class Browse(val item: BrowseItem) : SearchResult
}

enum class SearchFilter(
    val label: String,
    val params: String?,
) {
    ALL("All", null),
    SONGS("Songs", "EgWKAQIIAWoKEAkQChAFEAMQBA=="),
    VIDEOS("Videos", "EgWKAQIQAWoKEAkQChAFEAMQBA=="),
    ALBUMS("Albums", "EgWKAQIYAWoKEAkQChAFEAMQBA=="),
    ARTISTS("Artists", "EgWKAQIgAWoKEAkQChAFEAMQBA=="),
    PLAYLISTS("Playlists", "EgWKAQIoAWoKEAkQChAFEAMQBA==");
}

@Immutable
@Serializable
data class ShelfItem(
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String?,
    val videoId: String?,
    val browseId: String?,
    val isVideo: Boolean = false,
)

@Serializable
enum class ShelfLayout {
    CARDS,
    LIST,
    VIDEO,
}

@Immutable
@Serializable
data class HomeShelf(
    val title: String,
    val items: List<ShelfItem>,
    val subtitle: String = "",
    val moreBrowseId: String? = null,
    val moreParams: String? = null,
    val layout: ShelfLayout = ShelfLayout.CARDS,
)

fun List<HomeShelf>.withoutVideos(): List<HomeShelf> = mapNotNull { shelf ->
    if (shelf.layout == ShelfLayout.VIDEO) return@mapNotNull null
    val items = shelf.items.filterNot { it.isVideo }
    if (items.isEmpty()) null else shelf.copy(items = items)
}

fun shelfLayoutFor(title: String, items: List<ShelfItem>, fromList: Boolean): ShelfLayout {
    if (items.isEmpty()) return ShelfLayout.CARDS
    val first = items.first()
    if (fromList && first.videoId != null) return ShelfLayout.LIST
    if (title.trim().equals("Listen again", ignoreCase = true)) return ShelfLayout.LIST
    if (items.count { it.isVideo } * 2 > items.size) return ShelfLayout.VIDEO
    return ShelfLayout.CARDS
}

fun List<HomeShelf>.withoutRepeatsOf(existing: List<HomeShelf>): List<HomeShelf> {
    val shown = existing.toMutableList()
    return filter { shelf ->
        val keys = shelf.browseKeys()
        val repeat = keys.isNotEmpty() && shown.any { other ->
            val shared = other.browseKeys().count { it in keys }
            shared > 0 && shared >= REPEAT_SHELF_SHARE * minOf(shelf.items.size, other.items.size)
        }
        if (!repeat) shown += shelf
        !repeat
    }
}

private const val REPEAT_SHELF_SHARE = 0.6
private fun HomeShelf.browseKeys(): Set<String> = items.mapNotNullTo(HashSet()) { it.browseId }

@Immutable
data class HomeFeed(
    val shelves: List<HomeShelf>,
    val continuation: String?,
)

@Immutable
data class MoodGenreSection(
    val title: String,
    val items: List<MoodGenre>,
)

@Immutable
data class MoodGenre(
    val title: String,
    val browseId: String,
    val params: String?,
    val thumbnailUrl: String? = null,
    val stripeColor: Long? = null,
)

@Immutable
data class DetailPage(
    val browseId: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String?,
    val songs: UiState<List<Song>>,
    val type: BrowseType = BrowseType.OTHER,
    val continuation: String? = null,
    val sections: List<HomeShelf> = emptyList(),
    val suggestedSongs: List<Song> = emptyList(),
    val description: String? = null,
    val subscriberCountText: String? = null,
    val monthlyListenerCount: String? = null,
)

@Immutable
data class ArtistPage(
    val songs: List<Song>,
    val moreSongsBrowseId: String?,
    val sections: List<HomeShelf>,
    val thumbnailUrl: String? = null,
    val name: String? = null,
    val description: String? = null,
    val subscriberCountText: String? = null,
    val monthlyListenerCount: String? = null,
    val radio: WatchTarget? = null,
    val shuffle: WatchTarget? = null,
)

@Immutable
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    @Immutable
    data class Success<T>(val data: T) : UiState<T>
    @Immutable
    data class Error(val message: String) : UiState<Nothing>
}

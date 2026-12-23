package com.example.neotune.ui.home

import com.example.neotune.SongResult
import com.example.neotune.data.model.isCleanSquareArtworkUrl

data class HeroEntry(
    val song: SongResult,
    val eyebrow: String,
)

/**
 * Builds Mochy-inspired personalized hero carousel cards using only real local
 * user signals (recent history, play counts, liked artists, custom playlists)
 * and clean square-artwork songs before falling back to trending tracks.
 */
fun buildHeroEntries(
    featuredSong: SongResult?,
    recentTracks: List<SongResult>,
    quickPicksSongs: List<SongResult>,
    trendingSongs: List<SongResult>,
    likedSongs: List<SongResult>,
    playlists: Map<String, List<SongResult>>,
    playCounts: Map<String, Int>,
    maxItems: Int = 6,
): List<HeroEntry> {
    if (maxItems <= 0) return emptyList()
    val seen = HashSet<String>()
    val result = mutableListOf<HeroEntry>()

    fun addIfNew(song: SongResult, eyebrow: String): Boolean {
        if (result.size >= maxItems) return false
        if (!seen.add(song.videoId)) return false
        result += HeroEntry(song, eyebrow)
        return true
    }

    // 1. Most recently played ("Play again")
    val firstPlayAgain = featuredSong ?: recentTracks.firstOrNull()
    firstPlayAgain?.let { addIfNew(it, "Play again") }

    // 2. Most replayed track ("On repeat") when played at least twice
    val historyPool = (recentTracks + likedSongs + playlists.values.flatten())
        .distinctBy { it.videoId }
    val repeatCandidate = historyPool
        .filter { it.videoId !in seen && (playCounts[it.videoId] ?: 0) >= 2 }
        .sortedWith(
            compareByDescending<SongResult> { playCounts[it.videoId] ?: 0 }
                .thenByDescending { isCleanSquareArtworkUrl(it.thumbnailUrl) },
        )
        .firstOrNull()
    repeatCandidate?.let { addIfNew(it, "On repeat") }

    // 3. Matching track for a liked artist ("Because you liked <Artist>")
    val likedArtistPick = findBecauseYouLikedPick(
        likedSongs = likedSongs,
        candidates = quickPicksSongs + trendingSongs,
        seenIds = seen,
    )
    likedArtistPick?.let { (song, artist) ->
        addIfNew(song, "Because you liked $artist")
    }

    // 4. Track from a user playlist ("From <Playlist>")
    for ((playlistName, songs) in playlists) {
        if (result.size >= maxItems) break
        if (songs.isEmpty() || playlistName.isBlank()) continue
        val pick = songs.filterNot { it.videoId in seen }.preferSquareArtworkFirst().firstOrNull()
        if (pick != null) {
            addIfNew(pick, "From $playlistName")
            break
        }
    }

    // 5. Fill remaining slots with clean square-artwork picks, recent, and trending
    quickPicksSongs.preferSquareArtworkFirst().forEach { song ->
        if (result.size >= maxItems) return result
        addIfNew(song, "Picked for you")
    }
    recentTracks.preferSquareArtworkFirst().forEach { song ->
        if (result.size >= maxItems) return result
        addIfNew(song, "Recently played")
    }
    trendingSongs.preferSquareArtworkFirst().forEach { song ->
        if (result.size >= maxItems) return result
        addIfNew(song, "Trending now")
    }
    return result
}

private fun findBecauseYouLikedPick(
    likedSongs: List<SongResult>,
    candidates: List<SongResult>,
    seenIds: Set<String>,
): Pair<SongResult, String>? {
    if (likedSongs.isEmpty() || candidates.isEmpty()) return null
    val rankedCandidates = candidates.filterNot { it.videoId in seenIds }.preferSquareArtworkFirst()
    if (rankedCandidates.isEmpty()) return null

    val likedArtists = likedSongs
        .asReversed()
        .mapNotNull { extractPrimaryArtistName(it.artist) }
        .distinctBy { it.lowercase() }

    for (artist in likedArtists) {
        val needle = artist.lowercase()
        val match = rankedCandidates.firstOrNull { candidate ->
            val candidateArtist = candidate.artist?.lowercase().orEmpty()
            candidateArtist.contains(needle)
        }
        if (match != null) return match to artist
    }
    return null
}

private fun extractPrimaryArtistName(raw: String?): String? {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty() || value.equals("Unknown Artist", ignoreCase = true)) return null
    return value
        .split(",", "&", " feat. ", " feat ", " ft. ", " ft ", " x ", " X ")
        .firstOrNull()
        ?.trim()
        ?.takeIf { it.length >= 2 }
}

private fun List<SongResult>.preferSquareArtworkFirst(): List<SongResult> {
    if (isEmpty()) return this
    val clean = filter { isCleanSquareArtworkUrl(it.thumbnailUrl) }
    val other = filterNot { isCleanSquareArtworkUrl(it.thumbnailUrl) }
    return clean + other
}

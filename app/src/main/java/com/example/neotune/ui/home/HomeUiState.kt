package com.example.neotune.ui.home

import androidx.compose.runtime.Immutable
import com.example.neotune.SongResult
import com.example.neotune.data.model.ShelfItem

@Immutable
data class HomeUiState(
    val chartCountry: String = "ZZ",
    val featuredSong: SongResult? = null,
    val trendingSongs: List<SongResult> = emptyList(),
    val quickPicksSongs: List<SongResult> = emptyList(),
    val recentTracks: List<SongResult> = emptyList(),
    val regionalPlaylists: List<ShelfItem> = emptyList(),
    val isLoadingTrending: Boolean = false,
    val isLoadingQuickPicks: Boolean = false,
    val isRefreshing: Boolean = false,
    val trendingError: String? = null,
)

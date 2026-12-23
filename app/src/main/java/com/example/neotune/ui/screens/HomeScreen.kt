package com.example.neotune.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import com.example.neotune.LocalStorage
import com.example.neotune.SongResult
import com.example.neotune.data.model.CARD_ART_PX
import com.example.neotune.data.model.ShelfItem
import com.example.neotune.data.model.artworkAt
import com.example.neotune.data.model.scaledArtPx
import com.example.neotune.ui.components.LocalArtworkMotion
import com.example.neotune.ui.components.LocalDockClearance
import com.example.neotune.ui.components.NeotuneHaptics
import com.example.neotune.ui.components.PausedWhileScrolling
import com.example.neotune.ui.components.ShelfCardsRowSkeleton
import com.example.neotune.ui.components.ShelfRow
import com.example.neotune.ui.home.HomeUiState
import java.util.Locale

private val HomeCardShape = RoundedCornerShape(12.dp)
private val FeaturedCardShape = RoundedCornerShape(24.dp)
private val ThumbnailBorderColor = Color.White.copy(alpha = 0.08f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    listState: LazyListState,
    rowStateFor: (String) -> LazyListState,
    onSongClick: (SongResult) -> Unit,
    onSongLongClick: (SongResult) -> Unit,
    onChartClick: (String) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onCountrySelected: (String) -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    artworkMotion: Boolean = true,
) {
    var chooseCountry by rememberSaveable { mutableStateOf(false) }

    val onOpenCountryPicker = remember { { chooseCountry = true } }
    val featured = state.featuredSong
    val onFeaturedClick = remember(featured, onSearchClick, onSongClick) {
        { if (featured == null) onSearchClick() else onSongClick(featured) }
    }
    val density = LocalDensity.current.density
    val cardArtPx = remember(density) { scaledArtPx(CARD_ART_PX, density) }

    val trendingRowState = rowStateFor("trending:${state.chartCountry}")
    val quickPicksRowState = rowStateFor("quick_picks:${state.chartCountry}")
    val recentRowState = rowStateFor("recent")
    val chartsRowState = rowStateFor("charts:${state.chartCountry}")

    CompositionLocalProvider(LocalArtworkMotion provides artworkMotion) {
        PausedWhileScrolling(listState) {
            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = "home_pull_to_refresh" },
            ) {
                CompositionLocalProvider(LocalOverscrollFactory provides null) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .semantics { contentDescription = "home_feed_list" },
                    ) {
                        item(key = "home_header", contentType = "header") {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "NeoTune",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.Bold,
                                )
                                FilledTonalIconButton(onClick = onSettingsClick) {
                                    Icon(Icons.Default.Settings, contentDescription = "Settings")
                                }
                            }
                        }

                        item(key = "home_featured", contentType = "featured") {
                            FeaturedTrack(
                                song = featured,
                                artPx = cardArtPx,
                                label = "Play again",
                                onClick = onFeaturedClick,
                            )
                        }

                        item(key = "home_trending_header", contentType = "section_header") {
                            Column {
                                Spacer(Modifier.height(20.dp))
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(start = 20.dp, end = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "Trending",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    val countryLabel = remember(state.chartCountry) {
                                        chartCountryName(state.chartCountry)
                                    }
                                    TextButton(onClick = onOpenCountryPicker) {
                                        Icon(Icons.Default.Public, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            countryLabel,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 160.dp),
                                        )
                                        Icon(Icons.Default.ArrowDropDown, "Choose chart country")
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                        }

                        item(key = "home_trending_carousel", contentType = "carousel") {
                            when {
                                state.trendingSongs.isNotEmpty() -> HomeCarousel(
                                    songs = state.trendingSongs,
                                    listState = trendingRowState,
                                    artPx = cardArtPx,
                                    carouselDescription = "trending_carousel",
                                    onSongClick = onSongClick,
                                    onSongLongClick = onSongLongClick,
                                )
                                state.isLoadingTrending -> ShelfCardsRowSkeleton()
                                else -> Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        state.trendingError ?: "Trending tracks are unavailable.",
                                        Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    TextButton(onClick = onRetry) { Text("Retry") }
                                }
                            }
                        }

                        if (state.quickPicksSongs.isNotEmpty() || state.isLoadingQuickPicks) {
                            item(key = "home_quick_picks", contentType = "carousel") {
                                Column {
                                    Spacer(Modifier.height(20.dp))
                                    SectionHeader("Quick picks")
                                    if (state.quickPicksSongs.isEmpty()) {
                                        ShelfCardsRowSkeleton()
                                    } else {
                                        HomeCarousel(
                                            songs = state.quickPicksSongs,
                                            listState = quickPicksRowState,
                                            artPx = cardArtPx,
                                            carouselDescription = "quick_picks_carousel",
                                            onSongClick = onSongClick,
                                            onSongLongClick = onSongLongClick,
                                        )
                                    }
                                }
                            }
                        }

                        if (state.recentTracks.isNotEmpty()) {
                            item(key = "home_recent", contentType = "carousel") {
                                Column {
                                    Spacer(Modifier.height(20.dp))
                                    SectionHeader("Keep listening")
                                    HomeCarousel(
                                        songs = state.recentTracks,
                                        listState = recentRowState,
                                        artPx = cardArtPx,
                                        carouselDescription = "recent_carousel",
                                        onSongClick = onSongClick,
                                        onSongLongClick = onSongLongClick,
                                    )
                                }
                            }
                        }

                        if (state.regionalPlaylists.isNotEmpty()) {
                            item(key = "home_charts", contentType = "charts_carousel") {
                                Column {
                                    Spacer(Modifier.height(20.dp))
                                    SectionHeader("More charts")
                                    PausedWhileScrolling(chartsRowState) {
                                        ShelfRow(
                                            state = chartsRowState,
                                            contentPadding = PaddingValues(horizontal = 20.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            items(
                                                items = state.regionalPlaylists,
                                                key = { chart -> chart.browseId ?: chart.title },
                                                contentType = { "chart_card" },
                                            ) { chart ->
                                                HomeChartCard(
                                                    chart = chart,
                                                    artPx = cardArtPx,
                                                    onChartClick = onChartClick,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "home_clearance", contentType = "clearance") {
                            HomeDockClearanceSpacer()
                        }
                    }
                }
            }
        }
    }

    if (chooseCountry) {
        ChartCountryDialog(
            selected = state.chartCountry,
            onDismiss = { chooseCountry = false },
            onSelect = { code ->
                onCountrySelected(code)
                chooseCountry = false
            },
        )
    }
}

@Composable
private fun HomeDockClearanceSpacer() {
    Spacer(Modifier.height(24.dp + LocalDockClearance.current.value))
}

@Composable
private fun rememberHomeArtworkRequest(url: String?, artPx: Int): ImageRequest? {
    val context = LocalContext.current
    return remember(context, url, artPx) {
        url.artworkAt(artPx)?.let { artwork ->
            ImageRequest.Builder(context)
                .data(artwork)
                .size(artPx)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }
}

@Composable
private fun HomeChartCard(
    chart: ShelfItem,
    artPx: Int,
    onChartClick: (String) -> Unit,
) {
    val artwork = rememberHomeArtworkRequest(chart.thumbnailUrl, artPx)
    val onClick = remember(chart.browseId, onChartClick) {
        {
            chart.browseId?.let(onChartClick)
            Unit
        }
    }
    Column(
        Modifier
            .width(150.dp)
            .clickable(onClick = onClick),
    ) {
        Box(
            Modifier
                .size(150.dp)
                .clip(HomeCardShape)
                .border(0.5.dp, ThumbnailBorderColor, HomeCardShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (artwork != null) {
                AsyncImage(
                    model = artwork,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(Icons.Default.Album, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            chart.title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.SemiBold,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun chartCountryName(code: String): String =
    if (code == "ZZ") "Worldwide" else Locale.Builder().setRegion(code).build().displayCountry

@Composable
private fun ChartCountryDialog(selected: String, onDismiss: () -> Unit, onSelect: (String) -> Unit) {
    var filter by rememberSaveable { mutableStateOf("") }
    val locale = Locale.getDefault()
    val countries = remember(locale) {
        LocalStorage.chartCountries
            .map { code -> code to chartCountryName(code) }
            .sortedWith(compareBy({ it.first != "ZZ" }, { it.second }))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chart country") },
        text = {
            Column {
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    singleLine = true,
                    label = { Text("Find a country") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                val matches = remember(countries, filter) {
                    val q = filter.trim()
                    if (q.isEmpty()) countries
                    else countries.filter { (code, name) ->
                        name.contains(q, true) || code.equals(q, true)
                    }
                }
                if (matches.isEmpty()) Text("No matching countries", Modifier.padding(vertical = 16.dp))
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(matches, key = { it.first }) { (code, name) ->
                        ListItem(
                            headlineContent = { Text(name) },
                            trailingContent = { if (code == selected) Icon(Icons.Default.Check, "Selected") },
                            modifier = Modifier.clickable { onSelect(code) },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun FeaturedTrack(song: SongResult?, artPx: Int, label: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val artwork = rememberHomeArtworkRequest(song?.thumbnailUrl, artPx)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(FeaturedCardShape)
            .background(colors.primaryContainer),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .drawWithCache {
                    val center = Offset(size.width * 0.95f, size.height * 0.38f)
                    val radius = size.height * 0.79f
                    val ringColor = colors.onPrimaryContainer.copy(alpha = 0.12f)
                    val outerColor = colors.onPrimaryContainer.copy(alpha = 0.09f)
                    val hubColor = colors.primary.copy(alpha = 0.5f)
                    val stroke = Stroke(1.dp.toPx())
                    onDrawBehind {
                        drawCircle(outerColor, radius, center)
                        for (ring in 2..8) {
                            drawCircle(ringColor, radius * ring / 9, center, style = stroke)
                        }
                        drawCircle(hubColor, radius * 0.22f, center)
                        drawCircle(colors.primaryContainer, radius * 0.045f, center)
                    }
                },
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (song != null) Text(label, style = MaterialTheme.typography.labelLarge, color = colors.onPrimaryContainer)
                Text(
                    song?.title ?: "Find your next song",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onPrimaryContainer,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                song?.artist?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Button(onClick = onClick) {
                    Icon(if (song == null) Icons.Default.Search else Icons.Default.PlayArrow, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (song == null) "Search music" else "Play")
                }
            }
            if (artwork != null) {
                AsyncImage(
                    model = artwork,
                    contentDescription = null,
                    modifier = Modifier
                        .size(88.dp)
                        .clip(HomeCardShape),
                    contentScale = ContentScale.Crop,
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    val baseStyle = MaterialTheme.typography.titleMedium
    val style = remember(baseStyle) { baseStyle.copy(fontWeight = FontWeight.Bold) }
    Text(
        title,
        style = style,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp),
    )
}

@Composable
private fun HomeCarousel(
    songs: List<SongResult>,
    listState: LazyListState,
    artPx: Int,
    carouselDescription: String,
    onSongClick: (SongResult) -> Unit,
    onSongLongClick: (SongResult) -> Unit,
) {
    PausedWhileScrolling(listState) {
        ShelfRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.semantics { contentDescription = carouselDescription },
        ) {
            items(
                items = songs,
                key = { song -> song.videoId },
                contentType = { "song_card" },
            ) { song ->
                val cardClick = remember(song, onSongClick) { { onSongClick(song) } }
                val cardLongClick = remember(song, onSongLongClick) { { onSongLongClick(song) } }
                HomeCard(
                    song = song,
                    artPx = artPx,
                    onClick = cardClick,
                    onLongClick = cardLongClick,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeCard(song: SongResult, artPx: Int, onClick: () -> Unit, onLongClick: () -> Unit) {
    val view = LocalView.current
    val handleLongClick = remember(view, onLongClick) {
        {
            NeotuneHaptics.playLongPress(view)
            onLongClick()
        }
    }
    val artwork = rememberHomeArtworkRequest(song.thumbnailUrl, artPx)
    Column(
        modifier = Modifier
            .width(150.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = handleLongClick,
            )
            .padding(bottom = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(150.dp)
                .clip(HomeCardShape)
                .border(0.5.dp, ThumbnailBorderColor, HomeCardShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (artwork != null) {
                AsyncImage(
                    model = artwork,
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    Icons.Filled.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HomeCardCaption(song.title, song.artist.orEmpty())
    }
}

@Composable
private fun HomeCardCaption(title: String, artist: String) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val artistColor = remember(onSurface) { onSurface.copy(alpha = 0.6f) }
    Spacer(Modifier.height(8.dp))
    Text(
        title,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    Text(
        artist,
        style = MaterialTheme.typography.bodySmall,
        color = artistColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

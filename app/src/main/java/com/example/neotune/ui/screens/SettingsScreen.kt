package com.example.neotune.ui.screens

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.neotune.BuildConfig
import com.example.neotune.DownloadManager
import com.example.neotune.SearchViewModel
import com.example.neotune.data.LocalBackupManager
import com.example.neotune.data.lyrics.LyricsSource
import com.example.neotune.data.settings.AppIcon
import com.example.neotune.data.settings.AppIconManager
import com.example.neotune.data.settings.AppSettings
import com.example.neotune.data.settings.AudioQuality
import com.example.neotune.data.settings.GlassStyle
import com.example.neotune.data.settings.SwipeSongAction
import com.example.neotune.data.settings.ThemeMode
import com.example.neotune.data.settings.ThemeStyle
import com.example.neotune.playback.AudioCache
import com.example.neotune.playback.EqLayout
import com.example.neotune.playback.EqualizerPreset
import com.example.neotune.ui.components.ChartCountryDialog
import com.example.neotune.ui.components.LocalAnimationSpeed
import com.example.neotune.ui.components.LocalReduceMotion
import com.example.neotune.ui.components.NeotuneDialog
import com.example.neotune.ui.components.NeotuneHaptics
import com.example.neotune.ui.components.chartCountryName
import com.example.neotune.ui.components.formatAnimationSpeed
import com.example.neotune.ui.components.isGlassSupported
import com.example.neotune.ui.components.mochyPressScale
import com.example.neotune.ui.components.neotuneCardSurface
import com.example.neotune.ui.components.neotunePillSurface
import com.example.neotune.ui.components.scaledDurationMs
import com.example.neotune.ui.theme.LocalIsLiquidGlassTheme
import com.example.neotune.ui.theme.MaterialYouPalette
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class SettingsPage(val title: String) {
    Root("Settings"),
    Appearance("Appearance"),
    Motion("Motion & Haptics"),
    Playback("Playback & Audio"),
    Equalizer("Equalizer"),
    Lyrics("Lyrics"),
    Storage("Storage & Region"),
    Backup("Backup & Restore"),
    About("About"),
}

private val SettingsCardShape = RoundedCornerShape(22.dp)
private val SpeedPresets = listOf(0.5f, 0.75f, 1.0f, 1.5f, 2.0f)
private val EqBandLabels = listOf("60", "150", "400", "1k", "2.5k", "6k", "14k")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SearchViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var currentPage by rememberSaveable { mutableStateOf(SettingsPage.Root) }
    var showCountryPicker by rememberSaveable { mutableStateOf(false) }

    val speed = LocalAnimationSpeed.current
    val reduceMotion = LocalReduceMotion.current

    BackHandler {
        when (currentPage) {
            SettingsPage.Root -> onBack()
            SettingsPage.Equalizer -> currentPage = SettingsPage.Playback
            else -> currentPage = SettingsPage.Root
        }
    }

    LaunchedEffect(context) {
        AudioCache.init(context)
        AudioCache.refreshStats()
    }

    if (currentPage == SettingsPage.About) {
        AboutScreen(onBack = { currentPage = SettingsPage.Root })
        return
    }

    val themeStyle by AppSettings.themeStyle.collectAsStateWithLifecycle()
    val themeMode by AppSettings.themeMode.collectAsStateWithLifecycle()
    val glassStyle by AppSettings.glassStyle.collectAsStateWithLifecycle()
    val materialPalette by AppSettings.materialPalette.collectAsStateWithLifecycle()
    val audioQuality by AppSettings.audioQuality.collectAsStateWithLifecycle()
    val downloadQuality by AppSettings.downloadQuality.collectAsStateWithLifecycle()
    val eqEnabled by AppSettings.equalizerEnabled.collectAsStateWithLifecycle()
    val hapticsEnabled by AppSettings.hapticsEnabled.collectAsStateWithLifecycle()
    val enabledLyrics by AppSettings.enabledLyricsSources.collectAsStateWithLifecycle()
    val streamingCacheBytes by AudioCache.usedBytes.collectAsStateWithLifecycle()
    val chartCountry = viewModel.chartCountry.value

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = currentPage.title,
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            NeotuneHaptics.playTick(view)
                            when (currentPage) {
                                SettingsPage.Root -> onBack()
                                SettingsPage.Equalizer -> currentPage = SettingsPage.Playback
                                else -> currentPage = SettingsPage.Root
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        AnimatedContent(
            targetState = currentPage,
            transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                val dur = scaledDurationMs(220, speed, reduceMotion)
                val slideIn = slideInHorizontally(tween(dur)) { if (forward) it / 5 else -it / 5 }
                val slideOut = slideOutHorizontally(tween(dur)) { if (forward) -it / 5 else it / 5 }
                (fadeIn(tween(dur)) + slideIn) togetherWith (fadeOut(tween(dur)) + slideOut)
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .semantics { contentDescription = "settings_screen" },
            label = "settingsPageTransition",
        ) { page ->
            when (page) {
                SettingsPage.Root -> SettingsHubPage(
                    themeStyle = themeStyle,
                    themeMode = themeMode,
                    glassStyle = glassStyle,
                    materialPalette = materialPalette,
                    animSpeed = speed,
                    reduceMotion = reduceMotion,
                    hapticsEnabled = hapticsEnabled,
                    audioQuality = audioQuality,
                    downloadQuality = downloadQuality,
                    eqEnabled = eqEnabled,
                    enabledLyricsCount = enabledLyrics.size,
                    streamingCacheBytes = streamingCacheBytes,
                    chartCountry = chartCountry,
                    likedCount = viewModel.likedSongs.value.size,
                    playlistCount = viewModel.playlists.value.size,
                    onNavigate = {
                        NeotuneHaptics.playTick(view)
                        currentPage = it
                    },
                )

                SettingsPage.Appearance -> AppearanceSettingsPage(viewModel = viewModel)

                SettingsPage.Motion -> MotionAndHapticsPage()

                SettingsPage.Playback -> PlaybackSettingsPage(
                    onOpenEqualizer = {
                        NeotuneHaptics.playTick(view)
                        currentPage = SettingsPage.Equalizer
                    },
                )

                SettingsPage.Equalizer -> EqualizerSettingsPage()

                SettingsPage.Lyrics -> LyricsSettingsPage()

                SettingsPage.Storage -> StorageSettingsPage(
                    viewModel = viewModel,
                    streamingCacheBytes = streamingCacheBytes,
                    chartCountry = chartCountry,
                    onOpenCountryPicker = { showCountryPicker = true },
                )

                SettingsPage.Backup -> BackupSettingsPage(viewModel = viewModel)

                SettingsPage.About -> Unit
            }
        }
    }

    if (showCountryPicker) {
        ChartCountryDialog(
            selected = chartCountry,
            onDismiss = { showCountryPicker = false },
            onSelect = { code ->
                NeotuneHaptics.playTick(view)
                viewModel.setChartCountry(code)
                showCountryPicker = false
            },
        )
    }
}

@Composable
private fun SettingsHubPage(
    themeStyle: ThemeStyle,
    themeMode: ThemeMode,
    glassStyle: GlassStyle,
    materialPalette: MaterialYouPalette,
    animSpeed: Float,
    reduceMotion: Boolean,
    hapticsEnabled: Boolean,
    audioQuality: AudioQuality,
    downloadQuality: AudioQuality,
    eqEnabled: Boolean,
    enabledLyricsCount: Int,
    streamingCacheBytes: Long,
    chartCountry: String,
    likedCount: Int,
    playlistCount: Int,
    onNavigate: (SettingsPage) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        SettingsGroup(title = "Look & Feel") {
            SettingsNavRow(
                icon = Icons.Default.Palette,
                title = "Appearance",
                subtitle = "${themeStyle.label} • ${themeMode.label} • App icon",
                onClick = { onNavigate(SettingsPage.Appearance) },
            )
            SettingsDivider(Modifier.padding(horizontal = 16.dp))
            SettingsNavRow(
                icon = Icons.Default.Animation,
                title = "Motion & Haptics",
                subtitle = "${if (reduceMotion) "Reduced motion" else "${formatAnimationSpeed(animSpeed)} speed"} • Haptics ${if (hapticsEnabled) "on" else "off"}",
                onClick = { onNavigate(SettingsPage.Motion) },
            )
        }

        SettingsGroup(title = "Audio & Lyrics") {
            SettingsNavRow(
                icon = Icons.Default.GraphicEq,
                title = "Playback & Audio",
                subtitle = "${audioQuality.label} • DL ${downloadQuality.name.lowercase().replaceFirstChar { it.uppercase() }}${if (eqEnabled) " • EQ on" else ""}",
                onClick = { onNavigate(SettingsPage.Playback) },
            )
            SettingsDivider(Modifier.padding(horizontal = 16.dp))
            SettingsNavRow(
                icon = Icons.Default.Lyrics,
                title = "Lyrics",
                subtitle = "$enabledLyricsCount active providers • Word sync & size",
                onClick = { onNavigate(SettingsPage.Lyrics) },
            )
        }

        SettingsGroup(title = "Data & Region") {
            SettingsNavRow(
                icon = Icons.Default.Storage,
                title = "Storage & Region",
                subtitle = "${formatBytes(streamingCacheBytes)} cache • ${chartCountryName(chartCountry)}",
                onClick = { onNavigate(SettingsPage.Storage) },
            )
            SettingsDivider(Modifier.padding(horizontal = 16.dp))
            SettingsNavRow(
                icon = Icons.Default.Backup,
                title = "Backup & Restore",
                subtitle = "$likedCount liked • $playlistCount playlists",
                onClick = { onNavigate(SettingsPage.Backup) },
            )
        }

        SettingsGroup(title = "Application") {
            SettingsNavRow(
                icon = Icons.Default.Info,
                title = "About NeoTune",
                subtitle = "Version ${BuildConfig.VERSION_NAME} • Updates & license",
                onClick = { onNavigate(SettingsPage.About) },
            )
        }

        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun AppearanceSettingsPage(viewModel: SearchViewModel) {
    val view = LocalView.current
    val themeStyle by AppSettings.themeStyle.collectAsStateWithLifecycle()
    val themeMode by AppSettings.themeMode.collectAsStateWithLifecycle()
    val glassStyle by AppSettings.glassStyle.collectAsStateWithLifecycle()
    val materialPalette by AppSettings.materialPalette.collectAsStateWithLifecycle()
    val pureBlackDark by AppSettings.pureBlackDark.collectAsStateWithLifecycle()
    val glassPerformance by AppSettings.glassPerformance.collectAsStateWithLifecycle()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val showHomeHero by AppSettings.showHomeHeroSection.collectAsStateWithLifecycle()
    val showOutputLabel by AppSettings.showNowPlayingOutputLabel.collectAsStateWithLifecycle()
    val npStyle = viewModel.nowPlayingBackgroundStyle.value

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Theme Style Picker with Live Mini Previews
        SettingsGroup(title = "Theme Engine") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ThemeStylePreviewCard(
                    style = ThemeStyle.MATERIAL_YOU,
                    selected = themeStyle == ThemeStyle.MATERIAL_YOU,
                    palette = materialPalette,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        NeotuneHaptics.playConfirm(view)
                        AppSettings.setThemeStyle(ThemeStyle.MATERIAL_YOU)
                    },
                )
                ThemeStylePreviewCard(
                    style = ThemeStyle.LIQUID_GLASS,
                    selected = themeStyle == ThemeStyle.LIQUID_GLASS,
                    palette = materialPalette,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        NeotuneHaptics.playConfirm(view)
                        AppSettings.setThemeStyle(ThemeStyle.LIQUID_GLASS)
                    },
                )
            }
        }

        // Theme Mode (System / Light / Dark) — sleek single-track segmented control
        SettingsGroup(title = "Appearance Mode") {
            Box(modifier = Modifier.padding(12.dp)) {
                SegmentedOptionRow(
                    options = ThemeMode.entries,
                    selected = themeMode,
                    labelFor = { it.label },
                    iconFor = { mode ->
                        when (mode) {
                            ThemeMode.SYSTEM -> Icons.Default.Palette
                            ThemeMode.LIGHT -> Icons.Default.LightMode
                            ThemeMode.DARK -> Icons.Default.DarkMode
                        }
                    },
                    onSelect = { mode ->
                        NeotuneHaptics.playTick(view)
                        AppSettings.setThemeMode(mode)
                    },
                )
            }
        }

        // Contextual Theme Settings: Material You Palettes OR Glass Surface density
        if (themeStyle == ThemeStyle.MATERIAL_YOU) {
            SettingsGroup(title = "Color Palette") {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            "Choose your wallpaper's dynamic colors or pick a curated tonal palette."
                        } else {
                            "Choose a curated Material You tonal palette for surfaces and controls."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    MaterialYouPalette.entries.chunked(3).forEach { rowPalettes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rowPalettes.forEach { palette ->
                                PaletteSwatchCard(
                                    palette = palette,
                                    selected = materialPalette == palette,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        NeotuneHaptics.playTick(view)
                                        AppSettings.setMaterialPalette(palette)
                                    },
                                )
                            }
                        }
                    }
                    SettingsDivider(Modifier.padding(vertical = 2.dp))
                    SettingsSwitchRow(
                        title = "Pure Black (AMOLED)",
                        subtitle = "Use true #000000 backgrounds when dark mode is active",
                        checked = pureBlackDark,
                        onCheckedChange = {
                            NeotuneHaptics.playToggle(view, it)
                            AppSettings.setPureBlackDark(it)
                        },
                    )
                }
            }
        } else {
            SettingsGroup(title = "Glass Surface") {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SegmentedOptionRow(
                        options = GlassStyle.entries,
                        selected = glassStyle,
                        labelFor = { it.label },
                        onSelect = { style ->
                            NeotuneHaptics.playTick(view)
                            AppSettings.setGlassStyle(style)
                        },
                    )
                    Text(
                        text = glassStyle.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Pure Black Backdrop",
                        subtitle = "Use true #000000 beneath dark glass surfaces",
                        checked = pureBlackDark,
                        onCheckedChange = {
                            NeotuneHaptics.playToggle(view, it)
                            AppSettings.setPureBlackDark(it)
                        },
                    )
                    if (isGlassSupported()) {
                        SettingsDivider()
                        SettingsSwitchRow(
                            title = "Glass Performance Mode",
                            subtitle = "Skip lens refraction shader for smoother scrolling on older GPUs",
                            checked = glassPerformance,
                            onCheckedChange = {
                                NeotuneHaptics.playToggle(view, it)
                                AppSettings.setGlassPerformance(it)
                            },
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            title = "Reduce Dynamic Blur",
                            subtitle = "Replace live backdrop capture with static translucent glass",
                            checked = reduceDynamicBlur,
                            onCheckedChange = {
                                NeotuneHaptics.playToggle(view, it)
                                AppSettings.setReduceDynamicBlur(it)
                            },
                        )
                    }
                }
            }
        }

        // Interface & Now Playing Preferences
        SettingsGroup(title = "Now Playing Background") {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val activeBg = com.example.neotune.ui.components.NowPlayingBackgroundStyle.fromId(npStyle)
                val styles = com.example.neotune.ui.components.NowPlayingBackgroundStyle.entries
                styles.chunked(3).forEach { rowStyles ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowStyles.forEach { bgOption ->
                            NowPlayingBackgroundSwatch(
                                style = bgOption,
                                selected = activeBg == bgOption,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    NeotuneHaptics.playTick(view)
                                    viewModel.setNowPlayingBackgroundStyle(bgOption.id)
                                },
                            )
                        }
                        repeat(3 - rowStyles.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
                Text(
                    text = activeBg.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SettingsGroup(title = "Interface") {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingsSwitchRow(
                    title = "Home Hero Banner",
                    subtitle = "Show the swipeable featured card carousel at the top of Home",
                    checked = showHomeHero,
                    onCheckedChange = {
                        NeotuneHaptics.playToggle(view, it)
                        AppSettings.setShowHomeHeroSection(it)
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Show Output Device Label",
                    subtitle = "Display the active speaker or headphones name under player controls",
                    checked = showOutputLabel,
                    onCheckedChange = {
                        NeotuneHaptics.playToggle(view, it)
                        AppSettings.setShowNowPlayingOutputLabel(it)
                    },
                )
            }
        }

        AppIconSettingsGroup()

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun <T> SegmentedOptionRow(
    options: List<T>,
    selected: T,
    labelFor: (T) -> String,
    iconFor: ((T) -> ImageVector)? = null,
    enabled: Boolean = true,
    onSelect: (T) -> Unit,
) {
    val isGlass = LocalIsLiquidGlassTheme.current
    val trackColor = if (isGlass) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f)
    }
    val thumbColor = if (isGlass) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val activeText = if (isGlass) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(trackColor)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val interaction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (isSelected) thumbColor else Color.Transparent)
                    .clickable(
                        enabled = enabled,
                        interactionSource = interaction,
                        indication = null,
                    ) { onSelect(option) }
                    .padding(vertical = 9.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (iconFor != null) {
                        Icon(
                            imageVector = iconFor(option),
                            contentDescription = null,
                            tint = if (isSelected) activeText else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Text(
                        text = labelFor(option),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = when {
                            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            isSelected -> activeText
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun NowPlayingBackgroundSwatch(
    style: com.example.neotune.ui.components.NowPlayingBackgroundStyle,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(16.dp)
    val previewBrush = when (style) {
        com.example.neotune.ui.components.NowPlayingBackgroundStyle.MESH -> Brush.linearGradient(
            listOf(Color(0xFF8C3B78), Color(0xFF284880), Color(0xFF132E35)),
        )
        com.example.neotune.ui.components.NowPlayingBackgroundStyle.GRADIENT -> Brush.verticalGradient(
            listOf(Color(0xFF4A5C88), Color(0xFF141822)),
        )
        com.example.neotune.ui.components.NowPlayingBackgroundStyle.BLURRED -> Brush.radialGradient(
            listOf(Color(0xFFB56E4A), Color(0xFF3E2A2A), Color(0xFF0E0D10)),
        )
        com.example.neotune.ui.components.NowPlayingBackgroundStyle.SOLID -> Brush.verticalGradient(
            listOf(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.surfaceContainerLow),
        )
        com.example.neotune.ui.components.NowPlayingBackgroundStyle.AMOLED -> Brush.verticalGradient(
            listOf(Color.Black, Color.Black),
        )
    }

    Column(
        modifier = modifier
            .mochyPressScale(interaction, 0.95f)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(shape)
                .background(previewBrush)
                .border(
                    width = if (selected) 2.dp else 0.75.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    },
                    shape = shape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (style == com.example.neotune.ui.components.NowPlayingBackgroundStyle.MESH) {
                Box(
                    Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE08C6A).copy(alpha = 0.45f)),
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(
                            if (style == com.example.neotune.ui.components.NowPlayingBackgroundStyle.SOLID) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.White
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = if (style == com.example.neotune.ui.components.NowPlayingBackgroundStyle.SOLID) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            Color.Black
                        },
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
        Text(
            text = style.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ThemeStylePreviewCard(
    style: ThemeStyle,
    selected: Boolean,
    palette: MaterialYouPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(18.dp)
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    }

    Column(
        modifier = modifier
            .mochyPressScale(interaction, 0.96f)
            .clip(shape)
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                else Color.Transparent,
            )
            .border(if (selected) 2.dp else 1.dp, borderColor, shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Miniature UI mockup
        val previewBg = if (style == ThemeStyle.LIQUID_GLASS) {
            Brush.verticalGradient(listOf(Color(0xFF1A1A1E), Color(0xFF09090B)))
        } else {
            val seed = if (palette == MaterialYouPalette.DYNAMIC) MaterialYouPalette.VIOLET else palette
            Brush.verticalGradient(
                listOf(
                    seed.swatchPrimary.copy(alpha = 0.38f),
                    Color(0xFF141319),
                ),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(78.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(previewBg)
                .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                .padding(8.dp),
        ) {
            // Fake top bar pills
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    Modifier
                        .size(width = 24.dp, height = 8.dp)
                        .clip(CircleShape)
                        .background(
                            if (style == ThemeStyle.LIQUID_GLASS) Color.White
                            else palette.swatchPrimary,
                        ),
                )
                Box(
                    Modifier
                        .size(width = 16.dp, height = 8.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f)),
                )
            }
            // Fake bottom mini bar
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(22.dp)
                    .clip(CircleShape)
                    .background(
                        if (style == ThemeStyle.LIQUID_GLASS) Color.White.copy(alpha = 0.16f)
                        else palette.swatchSecondary.copy(alpha = 0.32f),
                    )
                    .border(0.5.dp, Color.White.copy(alpha = 0.22f), CircleShape),
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 6.dp)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(
                            if (style == ThemeStyle.LIQUID_GLASS) Color.White.copy(alpha = 0.85f)
                            else palette.swatchTertiary,
                        ),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = style.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    text = if (style == ThemeStyle.LIQUID_GLASS) "Monochrome" else "Dynamic",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PaletteSwatchCard(
    palette: MaterialYouPalette,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .mochyPressScale(interaction, 0.94f)
            .clip(shape)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = shape,
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // 3-tone Material You circular swatch
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawArc(
                    color = palette.swatchPrimary,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true,
                )
                drawArc(
                    color = palette.swatchSecondary,
                    startAngle = 0f,
                    sweepAngle = 90f,
                    useCenter = true,
                )
                drawArc(
                    color = palette.swatchTertiary,
                    startAngle = 90f,
                    sweepAngle = 90f,
                    useCenter = true,
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
        Text(
            text = palette.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MotionAndHapticsPage() {
    val view = LocalView.current
    val animSpeed by AppSettings.animationSpeed.collectAsStateWithLifecycle()
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val hapticsEnabled by AppSettings.hapticsEnabled.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val bounceScale = remember { Animatable(1f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        SettingsGroup(title = "Animation Speed") {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Global Tempo",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (reduceAnimation) "Instant (Reduce Motion enabled)" else "${scaledDurationMs(400, animSpeed, false)} ms standard transition",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = formatAnimationSpeed(animSpeed),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                // Fixed live preview — reacts immediately when speed or reduceMotion changes!
                AnimationSpeedPreview(
                    speed = animSpeed,
                    reduceMotion = reduceAnimation,
                )

                // Interactive tap-to-bounce spring tester
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = bounceScale.value
                            scaleY = bounceScale.value
                        }
                        .neotunePillSurface(RoundedCornerShape(14.dp), selected = false)
                        .clickable {
                            NeotuneHaptics.playTick(view)
                            scope.launch {
                                bounceScale.snapTo(0.88f)
                                if (reduceAnimation) {
                                    bounceScale.snapTo(1f)
                                } else {
                                    bounceScale.animateTo(
                                        targetValue = 1f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = 380f * animSpeed * animSpeed,
                                        ),
                                    )
                                }
                            }
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Tap to test spring response",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Slider(
                    value = animSpeed,
                    onValueChange = { value ->
                        val snapped = (value * 20f).roundToInt() / 20f
                        if (snapped != animSpeed) {
                            NeotuneHaptics.playTick(view)
                            AppSettings.setAnimationSpeed(snapped)
                        }
                    },
                    valueRange = 0.5f..2.0f,
                    enabled = !reduceAnimation,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SpeedPresets.forEach { preset ->
                        val selected = abs(animSpeed - preset) < 0.03f
                        Box(
                            modifier = Modifier
                                .neotunePillSurface(RoundedCornerShape(50), selected = selected)
                                .clickable(enabled = !reduceAnimation) {
                                    NeotuneHaptics.playTick(view)
                                    AppSettings.setAnimationSpeed(preset)
                                }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = formatAnimationSpeed(preset),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = contentColorForPill(selected),
                            )
                        }
                    }
                }

                SettingsDivider()
                SettingsSwitchRow(
                    title = "Reduce Animations",
                    subtitle = "Switch to crisp instant transitions across the whole app",
                    checked = reduceAnimation,
                    onCheckedChange = {
                        NeotuneHaptics.playToggle(view, it)
                        AppSettings.setReduceAnimation(it)
                    },
                )
            }
        }

        SettingsGroup(title = "Haptics") {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Vibration,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Haptic Feedback",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Crisp tactile pulses for navigation, switches, and gestures",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = hapticsEnabled,
                        onCheckedChange = { enabled ->
                            AppSettings.setHapticsEnabled(enabled)
                            if (enabled) NeotuneHaptics.playConfirm(view)
                        },
                    )
                }

                if (hapticsEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            "Tick" to { NeotuneHaptics.playTick(view) },
                            "Tap" to { NeotuneHaptics.playClick(view) },
                            "Confirm" to { NeotuneHaptics.playConfirm(view) },
                        ).forEach { (label, fire) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .neotunePillSurface(RoundedCornerShape(12.dp), selected = false)
                                    .clickable { fire() }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

/**
 * Fixed live preview driven by an Animatable inside LaunchedEffect(speed, reduceMotion)
 * so slider and preset adjustments take effect immediately without stale transition state.
 */
@Composable
private fun AnimationSpeedPreview(
    speed: Float,
    reduceMotion: Boolean,
) {
    val progress = remember { Animatable(0f) }
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val thumbColor = MaterialTheme.colorScheme.primary

    LaunchedEffect(speed, reduceMotion) {
        if (reduceMotion) {
            progress.snapTo(0.5f)
            return@LaunchedEffect
        }
        var movingForward = progress.value < 0.5f
        while (true) {
            val target = if (movingForward) 1f else 0f
            val distance = abs(target - progress.value).coerceAtLeast(0.05f)
            val fullCycleMs = (900f / speed.coerceIn(0.5f, 2.0f)).roundToInt().coerceIn(220, 2200)
            val durationMs = (fullCycleMs * distance).roundToInt().coerceAtLeast(100)
            progress.animateTo(
                targetValue = target,
                animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
            )
            movingForward = !movingForward
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .padding(4.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pillW = 54.dp.toPx()
            val travel = (size.width - pillW).coerceAtLeast(0f)
            drawRoundRect(
                color = if (reduceMotion) thumbColor.copy(alpha = 0.45f) else thumbColor,
                topLeft = Offset(x = travel * progress.value, y = 0f),
                size = Size(pillW, size.height),
                cornerRadius = CornerRadius(size.height / 2f),
            )
        }
    }
}

@Composable
private fun PlaybackSettingsPage(
    onOpenEqualizer: () -> Unit,
) {
    val view = LocalView.current
    val audioQuality by AppSettings.audioQuality.collectAsStateWithLifecycle()
    val downloadQuality by AppSettings.downloadQuality.collectAsStateWithLifecycle()
    val autoplay by AppSettings.autoplay.collectAsStateWithLifecycle()
    val loudnessNorm by AppSettings.loudnessNormalization.collectAsStateWithLifecycle()
    val eqEnabled by AppSettings.equalizerEnabled.collectAsStateWithLifecycle()
    val eqPresetName by AppSettings.equalizerPreset.collectAsStateWithLifecycle()
    val swipeRight by AppSettings.swipeRightAction.collectAsStateWithLifecycle()
    val swipeLeft by AppSettings.swipeLeftAction.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        SettingsGroup(title = "Streaming Quality") {
            Column(Modifier.padding(16.dp)) {
                Text(
                    "Preferred bitrate while streaming. Higher bitrates use more data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                AudioQuality.entries.forEachIndexed { index, quality ->
                    SettingsRadioRow(
                        selected = audioQuality == quality,
                        title = quality.label,
                        onClick = {
                            NeotuneHaptics.playTick(view)
                            AppSettings.setAudioQuality(quality)
                        },
                    )
                    if (index < AudioQuality.entries.lastIndex) SettingsDivider()
                }
            }
        }

        SettingsGroup(title = "Download Quality") {
            Column(Modifier.padding(16.dp)) {
                Text(
                    "Bitrate saved to device for offline listening.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                AudioQuality.entries.forEachIndexed { index, quality ->
                    SettingsRadioRow(
                        selected = downloadQuality == quality,
                        title = quality.label,
                        onClick = {
                            NeotuneHaptics.playTick(view)
                            AppSettings.setDownloadQuality(quality)
                        },
                    )
                    if (index < AudioQuality.entries.lastIndex) SettingsDivider()
                }
            }
        }

        SettingsGroup(title = "Behavior & DSP") {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SettingsSwitchRow(
                    title = "Autoplay Radio",
                    subtitle = "Automatically queue similar tracks when your queue ends",
                    checked = autoplay,
                    onCheckedChange = {
                        NeotuneHaptics.playToggle(view, it)
                        AppSettings.setAutoplay(it)
                    },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Loudness Normalization",
                    subtitle = "Balance overly loud masters down to a consistent listening level",
                    checked = loudnessNorm,
                    onCheckedChange = {
                        NeotuneHaptics.playToggle(view, it)
                        AppSettings.setLoudnessNormalization(it)
                    },
                )
            }
        }

        SettingsGroup(title = "Equalizer") {
            SettingsNavRow(
                icon = Icons.Default.Equalizer,
                title = "7-Band Equalizer",
                subtitle = if (eqEnabled) {
                    "Enabled • Preset: ${formatPresetLabel(eqPresetName)}"
                } else {
                    "Off • 16 presets & custom curve"
                },
                onClick = onOpenEqualizer,
            )
        }

        SettingsGroup(title = "Song Swipe Gestures") {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SwipeActionRow(
                    title = "Swipe Right",
                    selected = swipeRight,
                    onSelect = {
                        NeotuneHaptics.playTick(view)
                        AppSettings.setSwipeRightAction(it)
                    },
                )
                SettingsDivider()
                SwipeActionRow(
                    title = "Swipe Left",
                    selected = swipeLeft,
                    onSelect = {
                        NeotuneHaptics.playTick(view)
                        AppSettings.setSwipeLeftAction(it)
                    },
                )
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SwipeActionRow(
    title: String,
    selected: SwipeSongAction,
    onSelect: (SwipeSongAction) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        SegmentedOptionRow(
            options = SwipeSongAction.entries,
            selected = selected,
            labelFor = { it.label },
            onSelect = onSelect,
        )
    }
}

@Composable
private fun EqualizerSettingsPage() {
    val view = LocalView.current
    val eqEnabled by AppSettings.equalizerEnabled.collectAsStateWithLifecycle()
    val eqPresetName by AppSettings.equalizerPreset.collectAsStateWithLifecycle()
    val bandsDb by AppSettings.equalizerBandsDb.collectAsStateWithLifecycle()
    val safeBands = if (bandsDb.size == EqLayout.MANUAL_COUNT) bandsDb else List(EqLayout.MANUAL_COUNT) { 0f }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        SettingsGroup(title = "Master Control") {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SettingsSwitchRow(
                    title = "Enable Equalizer",
                    subtitle = "Active curve: ${formatPresetLabel(eqPresetName)}",
                    checked = eqEnabled,
                    onCheckedChange = {
                        NeotuneHaptics.playToggle(view, it)
                        AppSettings.setEqualizerEnabled(it)
                    },
                )

                // Live Frequency Response Curve Visualization
                EqualizerCurvePreview(
                    bandsDb = safeBands,
                    enabled = eqEnabled,
                )

                if (safeBands.any { abs(it) > 0.05f }) {
                    OutlinedButton(
                        onClick = {
                            NeotuneHaptics.playTick(view)
                            AppSettings.setEqualizerPreset(EqualizerPreset.FLAT.name, EqualizerPreset.FLAT.bands)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Reset to Flat")
                    }
                }
            }
        }

        SettingsGroup(title = "7-Band Tuning") {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                safeBands.forEachIndexed { index, db ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${EqBandLabels[index]} Hz",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(56.dp),
                        )
                        Slider(
                            value = db,
                            enabled = eqEnabled,
                            onValueChange = { next ->
                                val snapped = (next * 2f).roundToInt() / 2f
                                val updated = safeBands.toMutableList()
                                updated[index] = snapped
                                val matching = EqualizerPreset.matching(updated)
                                AppSettings.setEqualizerPreset(matching.name, updated)
                            },
                            valueRange = -EqLayout.MANUAL_RANGE_DB..EqLayout.MANUAL_RANGE_DB,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = String.format(Locale.US, "%+.1f", db),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (eqEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(42.dp),
                        )
                    }
                }
            }
        }

        SettingsGroup(title = "Presets (${EqualizerPreset.entries.size - 1})") {
            FlowRow(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EqualizerPreset.entries.filter { it != EqualizerPreset.CUSTOM }.forEach { preset ->
                    val selected = eqPresetName == preset.name
                    Box(
                        modifier = Modifier
                            .neotunePillSurface(RoundedCornerShape(50), selected = selected)
                            .clickable(enabled = eqEnabled) {
                                NeotuneHaptics.playTick(view)
                                AppSettings.setEqualizerPreset(preset.name, preset.bands)
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = formatPresetLabel(preset.name),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (!eqEnabled) {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            } else {
                                contentColorForPill(selected)
                            },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun EqualizerCurvePreview(
    bandsDb: List<Float>,
    enabled: Boolean,
) {
    val lineColor = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val bgColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.045f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .padding(horizontal = 12.dp, vertical = 14.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val midY = size.height / 2f
            drawLine(gridColor, Offset(0f, midY), Offset(size.width, midY), strokeWidth = 1.dp.toPx())
            drawLine(gridColor.copy(alpha = 0.06f), Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
            drawLine(gridColor.copy(alpha = 0.06f), Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())

            if (bandsDb.size < 2) return@Canvas
            val stepX = size.width / (bandsDb.size - 1)
            val points = bandsDb.mapIndexed { idx, db ->
                val norm = (db / EqLayout.MANUAL_RANGE_DB).coerceIn(-1f, 1f)
                Offset(idx * stepX, midY - norm * (size.height * 0.44f))
            }
            val curvePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 0 until points.lastIndex) {
                    val p0 = points[i]
                    val p1 = points[i + 1]
                    val cx = (p0.x + p1.x) / 2f
                    cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                }
            }
            drawPath(
                path = curvePath,
                color = lineColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
            )
            points.forEach { pt ->
                drawCircle(color = lineColor, radius = 3.5.dp.toPx(), center = pt)
            }
        }
    }
}

@Composable
private fun LyricsSettingsPage() {
    val view = LocalView.current
    val prioritizeWordSync by AppSettings.lyricsPrioritizeWordSync.collectAsStateWithLifecycle()
    val fontScale by AppSettings.lyricsFontSizeScale.collectAsStateWithLifecycle()
    val sourceOrder by AppSettings.lyricsSourceOrder.collectAsStateWithLifecycle()
    val enabledSources by AppSettings.enabledLyricsSources.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        SettingsGroup(title = "Sync & Display") {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SettingsSwitchRow(
                    title = "Prioritize Word-by-Word Sync",
                    subtitle = "Prefer syllable-timed lyrics over whole-line timestamps when available",
                    checked = prioritizeWordSync,
                    onCheckedChange = {
                        NeotuneHaptics.playToggle(view, it)
                        AppSettings.setLyricsPrioritizeWordSync(it)
                    },
                )
                SettingsDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Lyrics Text Size",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${(fontScale * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = "And the stars keep shining bright",
                        fontSize = (18f * fontScale).sp,
                        lineHeight = (24f * fontScale).sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                    )
                }
                Slider(
                    value = fontScale,
                    onValueChange = { AppSettings.setLyricsFontSizeScale((it * 20f).roundToInt() / 20f) },
                    valueRange = 0.8f..1.35f,
                )
            }
        }

        SettingsGroup(title = "Providers & Priority") {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                sourceOrder.forEachIndexed { index, source ->
                    val enabled = source in enabledSources
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = source.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (source.wordSynced) {
                                    Box(
                                        modifier = Modifier
                                            .neotunePillSurface(RoundedCornerShape(50), selected = false)
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = "Word",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            Text(
                                text = source.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            enabled = index > 0,
                            onClick = {
                                NeotuneHaptics.playTick(view)
                                val next = sourceOrder.toMutableList()
                                next.removeAt(index)
                                next.add(index - 1, source)
                                AppSettings.setLyricsSourceOrder(next)
                            },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            enabled = index < sourceOrder.lastIndex,
                            onClick = {
                                NeotuneHaptics.playTick(view)
                                val next = sourceOrder.toMutableList()
                                next.removeAt(index)
                                next.add(index + 1, source)
                                AppSettings.setLyricsSourceOrder(next)
                            },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp))
                        }
                        Switch(
                            checked = enabled,
                            onCheckedChange = {
                                NeotuneHaptics.playToggle(view, it)
                                AppSettings.setLyricsSourceEnabled(source, it)
                            },
                        )
                    }
                    if (index < sourceOrder.lastIndex) SettingsDivider(Modifier.padding(horizontal = 16.dp))
                }
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    OutlinedButton(
                        onClick = {
                            NeotuneHaptics.playTick(view)
                            AppSettings.resetLyricsSources()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Reset default priority")
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun StorageSettingsPage(
    viewModel: SearchViewModel,
    streamingCacheBytes: Long,
    chartCountry: String,
    onOpenCountryPicker: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val limitStr = viewModel.cacheStorageLimit.value
    val limitBytes = DownloadManager.getCacheLimitBytes(limitStr)
    val sizeFormatted = remember(streamingCacheBytes) { formatBytes(streamingCacheBytes) }
    var showClearDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        SettingsGroup(title = "Region") {
            SettingsNavRow(
                icon = Icons.Default.Public,
                title = "Home Chart Country",
                subtitle = chartCountryName(chartCountry),
                onClick = onOpenCountryPicker,
            )
        }

        SettingsGroup(title = "Streaming Cache") {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Storage Used", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = if (limitStr == "Unlimited") sizeFormatted else "$sizeFormatted of $limitStr",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                val progress = if (limitStr == "Unlimited" || limitBytes <= 0L) {
                    0f
                } else {
                    (streamingCacheBytes.toFloat() / limitBytes.toFloat()).coerceIn(0f, 1f)
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (progress > 0.9f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f),
                )

                OutlinedButton(
                    onClick = {
                        DownloadManager.clearStreamingCache(context)
                        Toast.makeText(context, "Streaming cache cleared", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Clear streaming cache ($sizeFormatted)")
                }
            }
        }

        SettingsGroup(title = "Cache Limit") {
            Column(Modifier.padding(16.dp)) {
                Text(
                    "Older streamed audio is evicted automatically once the cache exceeds this limit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                val limits = listOf("500 MB", "1.0 GB", "2.0 GB", "5.0 GB", "Unlimited")
                limits.forEachIndexed { index, limitOption ->
                    SettingsRadioRow(
                        selected = limitStr == limitOption,
                        title = limitOption,
                        onClick = {
                            NeotuneHaptics.playTick(view)
                            viewModel.setCacheLimit(limitOption)
                        },
                    )
                    if (index < limits.lastIndex) SettingsDivider(Modifier.padding(vertical = 2.dp))
                }
            }
        }

        SettingsGroup(title = "Offline Downloads") {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "${viewModel.downloadedSongs.value.size} tracks • ${formatBytes(viewModel.currentCacheSize.value)} saved offline",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    enabled = viewModel.downloadedSongs.value.isNotEmpty() && viewModel.activeDownloads.value.isEmpty(),
                    onClick = { showClearDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Remove all downloads", fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }

    if (showClearDialog) {
        NeotuneDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Remove all downloads?") },
            text = { Text("Downloaded audio and artwork will be removed from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearCache()
                        showClearDialog = false
                    },
                ) {
                    Text("Remove downloads", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun BackupSettingsPage(viewModel: SearchViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                LocalBackupManager.exportToUri(context, uri)
                    .onSuccess { count ->
                        Toast.makeText(context, "Exported $count library items", Toast.LENGTH_SHORT).show()
                    }
                    .onFailure {
                        Toast.makeText(context, "Export failed: ${it.message}", Toast.LENGTH_SHORT).show()
                    }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                LocalBackupManager.importFromUri(context, uri)
                    .onSuccess { backup ->
                        viewModel.reloadLibrary()
                        Toast.makeText(
                            context,
                            "Restored ${backup.likedSongs.size} liked, ${backup.playlists.size} playlists & ${backup.savedAlbums.size} albums",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                    .onFailure {
                        Toast.makeText(context, "Import failed: ${it.message}", Toast.LENGTH_SHORT).show()
                    }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        SettingsGroup(title = "Library Snapshot") {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SnapshotStatCell("Liked", viewModel.likedSongs.value.size, Modifier.weight(1f))
                    SnapshotStatCell("Playlists", viewModel.playlists.value.size, Modifier.weight(1f))
                    SnapshotStatCell("Albums", viewModel.savedAlbums.value.size, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SnapshotStatCell("Artists", viewModel.savedArtists.value.size, Modifier.weight(1f))
                    SnapshotStatCell("History", viewModel.recentlyPlayed.value.size, Modifier.weight(1f))
                    SnapshotStatCell("Plays", viewModel.playCounts.value.size, Modifier.weight(1f))
                }
            }
        }

        SettingsGroup(title = "Local-First Backup (v2)") {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "NeoTune never uploads your library to any server. Export your liked songs, playlists, saved albums, followed artists, play history, and play counts into a portable JSON file. Restoring merges non-destructively.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = { exportLauncher.launch("neotune-backup-v2.json") },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Export backup", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json")) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Restore from backup")
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SnapshotStatCell(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.045f))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun AppIconSettingsGroup() {
    val context = LocalContext.current
    val view = LocalView.current
    var activeIcon by remember { mutableStateOf(AppIconManager.getActiveIcon(context)) }
    val rows = remember { AppIcon.entries.chunked(3) }

    SettingsGroup(title = "App Icon") {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column {
                Text(
                    "Launcher Icon",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "Choose your Chord Pulse icon style. Your launcher may take a moment to update.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            rows.forEach { rowIcons ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowIcons.forEach { icon ->
                        val selected = activeIcon == icon
                        val interactionSource = remember { MutableInteractionSource() }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .mochyPressScale(interactionSource, pressedScale = 0.92f)
                                .clip(RoundedCornerShape(16.dp))
                                .selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    interactionSource = interactionSource,
                                    indication = null,
                                ) {
                                    if (!selected) {
                                        NeotuneHaptics.playTick(view)
                                        AppIconManager.setIcon(context, icon)
                                        activeIcon = icon
                                        Toast.makeText(
                                            context,
                                            "Icon set to ${icon.label}",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                }
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Image(
                                    painter = painterResource(icon.previewRes),
                                    contentDescription = icon.label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                        ),
                                )
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .padding(4.dp)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(12.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = icon.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    repeat(3 - rowIcons.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun contentColorForPill(selected: Boolean): Color {
    val isGlass = LocalIsLiquidGlassTheme.current
    return when {
        selected && isGlass -> MaterialTheme.colorScheme.onPrimary
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .neotuneCardSurface(shape = SettingsCardShape),
            content = content,
        )
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isGlass = LocalIsLiquidGlassTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .mochyPressScale(interactionSource, pressedScale = 0.985f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (isGlass) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isGlass) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SettingsRadioRow(
    selected: Boolean,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, enabled = enabled, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
    )
}

private fun formatPresetLabel(name: String): String =
    name.lowercase(Locale.US)
        .split("_")
        .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }

private fun formatBytes(bytes: Long): String {
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes Bytes"
    }
}

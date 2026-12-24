package com.example.neotune.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.neotune.BuildConfig
import com.example.neotune.DownloadManager
import com.example.neotune.SearchViewModel
import com.example.neotune.data.LocalBackupManager
import com.example.neotune.data.settings.AppIcon
import com.example.neotune.data.settings.AppIconManager
import com.example.neotune.data.settings.AppSettings
import com.example.neotune.data.settings.AudioQuality
import com.example.neotune.playback.AudioCache
import com.example.neotune.playback.EqualizerPreset
import com.example.neotune.ui.components.ChartCountryDialog
import com.example.neotune.ui.components.LocalAnimationSpeed
import com.example.neotune.ui.components.LocalReduceMotion
import com.example.neotune.ui.components.NeotuneHaptics
import com.example.neotune.ui.components.chartCountryName
import com.example.neotune.ui.components.formatAnimationSpeed
import com.example.neotune.ui.components.isGlassSupported
import com.example.neotune.ui.components.mochyPressScale
import com.example.neotune.ui.components.scaledDurationMs
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class SettingsPage(val title: String) {
    Root("Settings"),
    Appearance("Appearance"),
    Playback("Playback"),
    Storage("Storage"),
    Backup("Backup & Restore"),
    About("About"),
}

private val SettingsCardShape = RoundedCornerShape(20.dp)
private val SpeedPresets = listOf(0.5f, 0.75f, 1.0f, 1.5f, 2.0f)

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

    BackHandler(enabled = currentPage != SettingsPage.Root) {
        currentPage = SettingsPage.Root
    }

    LaunchedEffect(context) {
        AudioCache.init(context)
        AudioCache.refreshStats()
    }

    if (currentPage == SettingsPage.About) {
        AboutScreen(onBack = { currentPage = SettingsPage.Root })
        return
    }

    val chartCountry = viewModel.chartCountry.value
    val countryLabel = remember(chartCountry) { chartCountryName(chartCountry) }
    val audioQuality by AppSettings.audioQuality.collectAsStateWithLifecycle()
    val streamingCacheBytes by AudioCache.usedBytes.collectAsStateWithLifecycle()
    val liquidGlass by AppSettings.liquidGlassEnabled.collectAsStateWithLifecycle()
    val animationSpeed by AppSettings.animationSpeed.collectAsStateWithLifecycle()

    Scaffold(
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
                            if (currentPage == SettingsPage.Root) onBack()
                            else currentPage = SettingsPage.Root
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
        val duration = scaledDurationMs(220, speed, reduceMotion)
        AnimatedContent(
            targetState = currentPage,
            transitionSpec = {
                val forward = targetState != SettingsPage.Root
                val enterOffset: (Int) -> Int = if (forward) { { it / 5 } } else { { -it / 5 } }
                val exitOffset: (Int) -> Int = if (forward) { { -it / 6 } } else { { it / 6 } }
                (fadeIn(tween(duration)) + slideInHorizontally(tween(duration), enterOffset)) togetherWith
                    (fadeOut(tween((duration * 0.8f).roundToInt().coerceAtLeast(1))) +
                        slideOutHorizontally(tween(duration), exitOffset))
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            label = "settingsPage",
        ) { page ->
            when (page) {
                SettingsPage.Root -> SettingsHubPage(
                    appTheme = viewModel.appThemeStyle.value,
                    liquidGlass = liquidGlass,
                    animationSpeed = animationSpeed,
                    audioQualityLabel = audioQuality.label,
                    cacheUsageText = formatBytes(streamingCacheBytes),
                    countryLabel = countryLabel,
                    onOpenPage = { target ->
                        NeotuneHaptics.playTick(view)
                        currentPage = target
                    },
                    onOpenCountryPicker = {
                        NeotuneHaptics.playTick(view)
                        showCountryPicker = true
                    },
                )

                SettingsPage.Appearance -> AppearanceSettingsPage(viewModel = viewModel)
                SettingsPage.Playback -> PlaybackSettingsPage()
                SettingsPage.Storage -> StorageSettingsPage(
                    viewModel = viewModel,
                    streamingCacheBytes = streamingCacheBytes,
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
                viewModel.setChartCountry(code)
                showCountryPicker = false
            },
        )
    }
}

@Composable
private fun SettingsHubPage(
    appTheme: String,
    liquidGlass: Boolean,
    animationSpeed: Float,
    audioQualityLabel: String,
    cacheUsageText: String,
    countryLabel: String,
    onOpenPage: (SettingsPage) -> Unit,
    onOpenCountryPicker: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        SettingsGroup(title = "Personalize") {
            val themeLabel = if (appTheme == "amoled") "AMOLED Black" else "Material You"
            val glassLabel = if (isGlassSupported() && liquidGlass) "Liquid Glass" else "Standard"
            SettingsNavRow(
                icon = Icons.Default.Palette,
                title = "Appearance",
                subtitle = "$themeLabel • $glassLabel • ${formatAnimationSpeed(animationSpeed)} motion",
                onClick = { onOpenPage(SettingsPage.Appearance) },
            )
            SettingsDivider()
            SettingsNavRow(
                icon = Icons.Default.Public,
                title = "Chart Country",
                subtitle = "Home trending charts: $countryLabel",
                onClick = onOpenCountryPicker,
            )
        }

        SettingsGroup(title = "Listening") {
            SettingsNavRow(
                icon = Icons.Default.GraphicEq,
                title = "Playback",
                subtitle = "$audioQualityLabel • Autoplay & equalizer",
                onClick = { onOpenPage(SettingsPage.Playback) },
            )
        }

        SettingsGroup(title = "Data & Storage") {
            SettingsNavRow(
                icon = Icons.Default.Storage,
                title = "Storage",
                subtitle = "$cacheUsageText streaming cache • Offline downloads",
                onClick = { onOpenPage(SettingsPage.Storage) },
            )
            SettingsDivider()
            SettingsNavRow(
                icon = Icons.Default.Backup,
                title = "Backup & Restore",
                subtitle = "Export or import your local library as JSON",
                onClick = { onOpenPage(SettingsPage.Backup) },
            )
        }

        SettingsGroup(title = "App") {
            SettingsNavRow(
                icon = Icons.Default.Info,
                title = "About",
                subtitle = "Version ${BuildConfig.VERSION_NAME} • Check for updates",
                onClick = { onOpenPage(SettingsPage.About) },
            )
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun AppearanceSettingsPage(viewModel: SearchViewModel) {
    val view = LocalView.current
    val currentStyle = viewModel.nowPlayingBackgroundStyle.value
    val appTheme = viewModel.appThemeStyle.value
    val liquidGlass by AppSettings.liquidGlassEnabled.collectAsStateWithLifecycle()
    val glassPerformance by AppSettings.glassPerformance.collectAsStateWithLifecycle()
    val reduceBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val animationSpeed by AppSettings.animationSpeed.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        SettingsGroup(title = "Theme") {
            Column(Modifier.padding(16.dp)) {
                Text("Application Theme", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "Choose the visual style for the app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
                SettingsRadioRow(
                    selected = appTheme == "material",
                    title = "Material You",
                    subtitle = "Dynamic colors from your wallpaper",
                    onClick = {
                        NeotuneHaptics.playTick(view)
                        viewModel.setAppThemeStyle("material")
                    },
                )
                SettingsDivider(Modifier.padding(vertical = 4.dp))
                SettingsRadioRow(
                    selected = appTheme == "amoled",
                    title = "Pitch Black AMOLED",
                    subtitle = "True black surfaces with custom accent color",
                    onClick = {
                        NeotuneHaptics.playTick(view)
                        viewModel.setAppThemeStyle("amoled")
                    },
                )

                if (appTheme == "amoled") {
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val activeAccent = viewModel.amoledAccentColor.value
                        val presets = listOf(
                            Triple("purple", Color(0xFFD0BCFF), "Purple"),
                            Triple("green", Color(0xFFA5D6A7), "Green"),
                            Triple("blue", Color(0xFF90CAF9), "Blue"),
                            Triple("coral", Color(0xFFF48FB1), "Pink"),
                            Triple("orange", Color(0xFFFFCC80), "Orange"),
                        )
                        presets.forEach { (name, color, label) ->
                            val interactionSource = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .mochyPressScale(interactionSource, pressedScale = 0.88f)
                                    .semantics { contentDescription = label }
                                    .selectable(
                                        selected = activeAccent == name,
                                        role = Role.RadioButton,
                                        interactionSource = interactionSource,
                                        indication = null,
                                    ) {
                                        NeotuneHaptics.playTick(view)
                                        viewModel.setAmoledAccent(name)
                                    }
                                    .padding(4.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (activeAccent == name) 3.dp else 0.dp,
                                        color = if (activeAccent == name) Color.White else Color.Transparent,
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (activeAccent == name) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color(0xFF1C1B1F),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        AppIconSettingsGroup()

        SettingsGroup(title = "Now Playing Background") {
            Column(Modifier.padding(16.dp)) {
                SettingsRadioRow(
                    selected = currentStyle == "gradient",
                    title = "Dynamic Album Art Gradient",
                    subtitle = "Atmospheric colors extracted from the cover",
                    onClick = {
                        NeotuneHaptics.playTick(view)
                        viewModel.setNowPlayingBackgroundStyle("gradient")
                    },
                )
                SettingsDivider(Modifier.padding(vertical = 4.dp))
                SettingsRadioRow(
                    selected = currentStyle == "solid",
                    title = "Solid Theme Color",
                    subtitle = "Clean, distraction-free player background",
                    onClick = {
                        NeotuneHaptics.playTick(view)
                        viewModel.setNowPlayingBackgroundStyle("solid")
                    },
                )
            }
        }

        SettingsGroup(title = "Liquid Glass") {
            Column(Modifier.padding(16.dp)) {
                SettingsSwitchRow(
                    title = "Liquid Glass Navigation",
                    subtitle = if (isGlassSupported()) {
                        "Refractive floating navigation bar & mini-player"
                    } else {
                        "Requires Android 12+ (using fallback)"
                    },
                    checked = liquidGlass,
                    enabled = isGlassSupported(),
                    onCheckedChange = { AppSettings.setLiquidGlassEnabled(it) },
                )
                if (isGlassSupported() && liquidGlass) {
                    SettingsDivider(Modifier.padding(vertical = 10.dp))
                    SettingsSwitchRow(
                        title = "Glass Performance Mode",
                        subtitle = "Lighter frost blur without refraction shader",
                        checked = glassPerformance,
                        onCheckedChange = { AppSettings.setGlassPerformance(it) },
                    )
                    SettingsDivider(Modifier.padding(vertical = 10.dp))
                    SettingsSwitchRow(
                        title = "Reduce Dynamic Blur",
                        subtitle = "Use solid surfaces for maximum frame stability",
                        checked = reduceBlur,
                        onCheckedChange = { AppSettings.setReduceDynamicBlur(it) },
                    )
                }
            }
        }

        SettingsGroup(title = "Motion & Animations") {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Animation,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                "Animation Speed",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                when {
                                    reduceAnimation -> "Disabled (reduce animations on)"
                                    animationSpeed < 0.9f -> "Relaxed & silky"
                                    animationSpeed > 1.15f -> "Snappy & responsive"
                                    else -> "Balanced default"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = if (reduceAnimation) "Off" else formatAnimationSpeed(animationSpeed),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                }

                AnimationSpeedPreview(
                    speed = animationSpeed,
                    reduceMotion = reduceAnimation,
                )

                Slider(
                    value = animationSpeed,
                    onValueChange = { raw ->
                        val snapped = (raw * 20f).roundToInt() / 20f
                        AppSettings.setAnimationSpeed(snapped)
                    },
                    valueRange = 0.5f..2.0f,
                    enabled = !reduceAnimation,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SpeedPresets.forEach { preset ->
                        FilterChip(
                            selected = !reduceAnimation && kotlin.math.abs(animationSpeed - preset) < 0.03f,
                            enabled = !reduceAnimation,
                            onClick = {
                                NeotuneHaptics.playTick(view)
                                AppSettings.setAnimationSpeed(preset)
                            },
                            label = { Text(formatAnimationSpeed(preset)) },
                        )
                    }
                }

                SettingsDivider()
                SettingsSwitchRow(
                    title = "Reduce Animations",
                    subtitle = "Skip spring and transition motion across the app",
                    checked = reduceAnimation,
                    onCheckedChange = { AppSettings.setReduceAnimation(it) },
                )
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun AnimationSpeedPreview(
    speed: Float,
    reduceMotion: Boolean,
) {
    val cycleMs = scaledDurationMs(900, speed, reduceMotion)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val thumbColor = MaterialTheme.colorScheme.primary
    val transition = rememberInfiniteTransition(label = "speedPreview")
    val progress = if (reduceMotion) {
        remember { mutableStateOf(0.5f) }
    } else {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = cycleMs.coerceAtLeast(250), easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "previewDot",
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .padding(4.dp),
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            val pillW = 48.dp.toPx()
            val travel = (size.width - pillW).coerceAtLeast(0f)
            val eased = progress.value * progress.value * (3f - 2f * progress.value)
            drawRoundRect(
                color = if (reduceMotion) thumbColor.copy(alpha = 0.5f) else thumbColor,
                topLeft = androidx.compose.ui.geometry.Offset(x = travel * eased, y = 0f),
                size = androidx.compose.ui.geometry.Size(pillW, size.height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2f),
            )
        }
    }
}

@Composable
private fun PlaybackSettingsPage() {
    val view = LocalView.current
    val audioQuality by AppSettings.audioQuality.collectAsStateWithLifecycle()
    val autoplay by AppSettings.autoplay.collectAsStateWithLifecycle()
    val eqEnabled by AppSettings.equalizerEnabled.collectAsStateWithLifecycle()
    val eqPresetName by AppSettings.equalizerPreset.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        SettingsGroup(title = "Audio Quality") {
            Column(Modifier.padding(16.dp)) {
                Text(
                    "Streaming Quality",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "Applies to new tracks streamed from YouTube Music.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                AudioQuality.entries.forEachIndexed { index, q ->
                    SettingsRadioRow(
                        selected = audioQuality == q,
                        title = q.label,
                        onClick = {
                            NeotuneHaptics.playTick(view)
                            AppSettings.setAudioQuality(q)
                        },
                    )
                    if (index < AudioQuality.entries.lastIndex) {
                        SettingsDivider(Modifier.padding(vertical = 2.dp))
                    }
                }
            }
        }

        SettingsGroup(title = "Queue & Radio") {
            Column(Modifier.padding(16.dp)) {
                SettingsSwitchRow(
                    title = "Autoplay Radio",
                    subtitle = "Continue with related tracks when your queue ends",
                    checked = autoplay,
                    onCheckedChange = { AppSettings.setAutoplay(it) },
                )
            }
        }

        val swipeRight by AppSettings.swipeRightAction.collectAsStateWithLifecycle()
        val swipeLeft by AppSettings.swipeLeftAction.collectAsStateWithLifecycle()
        SettingsGroup(title = "Swipe Actions") {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Choose what happens when you swipe a song row left or right.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Swipe right",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        com.example.neotune.data.settings.SwipeSongAction.entries.forEach { action ->
                            FilterChip(
                                selected = swipeRight == action,
                                onClick = {
                                    NeotuneHaptics.playTick(view)
                                    AppSettings.setSwipeRightAction(action)
                                },
                                label = { Text(action.label) },
                            )
                        }
                    }
                }
                SettingsDivider()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Swipe left",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        com.example.neotune.data.settings.SwipeSongAction.entries.forEach { action ->
                            FilterChip(
                                selected = swipeLeft == action,
                                onClick = {
                                    NeotuneHaptics.playTick(view)
                                    AppSettings.setSwipeLeftAction(action)
                                },
                                label = { Text(action.label) },
                            )
                        }
                    }
                }
            }
        }

        SettingsGroup(title = "Equalizer") {
            Column(Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.Equalizer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Enable Equalizer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Active preset: ${eqPresetName.replace('_', ' ')}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(checked = eqEnabled, onCheckedChange = { AppSettings.setEqualizerEnabled(it) })
                }
                if (eqEnabled) {
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(
                            EqualizerPreset.FLAT,
                            EqualizerPreset.BASS_BOOST,
                            EqualizerPreset.VOCAL,
                            EqualizerPreset.TREBLE_BOOST,
                            EqualizerPreset.ROCK,
                            EqualizerPreset.ELECTRONIC,
                            EqualizerPreset.ACOUSTIC,
                        ).forEach { preset ->
                            FilterChip(
                                selected = eqPresetName == preset.name,
                                onClick = {
                                    NeotuneHaptics.playTick(view)
                                    AppSettings.setEqualizerPreset(preset.name, preset.bands)
                                },
                                label = { Text(preset.name.replace('_', ' ')) },
                            )
                        }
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
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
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
                    text = "${formatBytes(viewModel.currentCacheSize.value)} saved for offline listening",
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
        AlertDialog(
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
                        Toast.makeText(context, "Exported $count tracks to backup", Toast.LENGTH_SHORT).show()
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
                            "Imported ${backup.likedSongs.size} liked & ${backup.playlists.size} playlists",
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
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        SettingsGroup(title = "Local-First Library") {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "NeoTune never uploads your listening data to a cloud server. Export your liked songs, playlists, and settings to a JSON file to back them up or move them to another device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = { exportLauncher.launch("neotune-backup.json") },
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
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = SettingsCardShape,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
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
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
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
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f),
    )
}

private fun formatBytes(bytes: Long): String {
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format("%.2f GB", gb)
        mb >= 1.0 -> String.format("%.1f MB", mb)
        kb >= 1.0 -> String.format("%.0f KB", kb)
        else -> "$bytes Bytes"
    }
}

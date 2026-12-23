package com.example.neotune.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.neotune.BuildConfig
import com.example.neotune.DownloadManager
import com.example.neotune.SearchViewModel
import com.example.neotune.data.LocalBackupManager
import com.example.neotune.data.settings.AppSettings
import com.example.neotune.data.settings.AudioQuality
import com.example.neotune.playback.AudioCache
import com.example.neotune.playback.EqualizerPreset
import com.example.neotune.ui.components.isGlassSupported
import androidx.compose.ui.platform.LocalView
import com.example.neotune.ui.components.NeotuneHaptics
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SearchViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val streamingCacheBytes by AudioCache.usedBytes.collectAsStateWithLifecycle()
    LaunchedEffect(context) {
        AudioCache.init(context)
        AudioCache.refreshStats()
    }
    val currentStyle = viewModel.nowPlayingBackgroundStyle.value
    val view = LocalView.current
    var showAbout by rememberSaveable { mutableStateOf(false) }

    if (showAbout) {
        AboutScreen(onBack = { showAbout = false })
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Appearance Header
            Text(
                text = "Appearance",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Now Playing Background",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Choose the background style for the music player sheet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    // Radio Button 1: Dynamic Gradient
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                NeotuneHaptics.playTick(view)
                                viewModel.setNowPlayingBackgroundStyle("gradient")
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = currentStyle == "gradient",
                            onClick = { viewModel.setNowPlayingBackgroundStyle("gradient") }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Dynamic Album Art Gradient",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Atmospheric colors extracted from image",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                    )

                    // Radio Button 2: Solid Theme Color
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                NeotuneHaptics.playTick(view)
                                viewModel.setNowPlayingBackgroundStyle("solid")
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = currentStyle == "solid",
                            onClick = { viewModel.setNowPlayingBackgroundStyle("solid") }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Solid Theme Color",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Standard system background colors",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // App Theme Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Application Theme",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Choose the overall visual theme for the application.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    val appTheme = viewModel.appThemeStyle.value

                    // Radio Button 1: Material You
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                NeotuneHaptics.playTick(view)
                                viewModel.setAppThemeStyle("material")
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = appTheme == "material",
                            onClick = { viewModel.setAppThemeStyle("material") }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Material You Color Theming",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Dynamic colors extracted from your device wallpaper",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                    )

                    // Radio Button 2: Pitch Black AMOLED
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                NeotuneHaptics.playTick(view)
                                viewModel.setAppThemeStyle("amoled")
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = appTheme == "amoled",
                            onClick = { viewModel.setAppThemeStyle("amoled") }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Pitch Black AMOLED Theme",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Black surfaces with your choice of accent color",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                        }
                    }

                    if (appTheme == "amoled") {
                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val activeAccent = viewModel.amoledAccentColor.value
                            val presets = listOf(
                                Triple("purple", Color(0xFFD0BCFF), "Purple"),
                                Triple("green", Color(0xFFA5D6A7), "Green"),
                                Triple("blue", Color(0xFF90CAF9), "Blue"),
                                Triple("coral", Color(0xFFF48FB1), "Pink"),
                                Triple("orange", Color(0xFFFFCC80), "Orange")
                            )

                            presets.forEach { (name, color, label) ->
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .semantics { contentDescription = label }
                                        .selectable(selected = activeAccent == name, role = Role.RadioButton) {
                                            NeotuneHaptics.playTick(view)
                                            viewModel.setAmoledAccent(name)
                                        }
                                        .padding(5.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (activeAccent == name) 3.dp else 0.dp,
                                            color = if (activeAccent == name) Color.White else Color.Transparent,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (activeAccent == name) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = Color(0xFF1C1B1F),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))


            // Offline Caching Section
            Text(
                text = "Storage",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Streaming cache",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    
                    val currentSize = streamingCacheBytes
                    val limitStr = viewModel.cacheStorageLimit.value
                    val limitBytes = com.example.neotune.DownloadManager.getCacheLimitBytes(limitStr)
                    
                    val sizeFormatted = remember(currentSize) { formatBytes(currentSize) }
                    val limitFormatted = limitStr
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Storage Used",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Text(
                            text = if (limitStr == "Unlimited") sizeFormatted else "$sizeFormatted of $limitFormatted",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    if (limitStr != "Unlimited") {
                        val progress = (currentSize.toFloat() / limitBytes.toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (progress > 0.9f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                        )
                    } else {
                        LinearProgressIndicator(
                            progress = { 0f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Streaming cache limit",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Older streamed audio is cleared when the cache reaches this size.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    val limits = listOf("500 MB", "1.0 GB", "2.0 GB", "5.0 GB", "Unlimited")
                    limits.forEach { limitOption ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    NeotuneHaptics.playTick(view)
                                    viewModel.setCacheLimit(limitOption)
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = limitStr == limitOption,
                                onClick = { viewModel.setCacheLimit(limitOption) }
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = limitOption,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                    Spacer(modifier = Modifier.height(16.dp))

                    Text("Downloads", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(formatBytes(viewModel.currentCacheSize.value) + " saved for offline listening",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    var showClearDialog by remember { mutableStateOf(false) }

                    Button(
                        enabled = viewModel.downloadedSongs.value.isNotEmpty() && viewModel.activeDownloads.value.isEmpty(),
                        onClick = { showClearDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Remove all downloads", fontWeight = FontWeight.Bold)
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
                                    }
                                ) {
                                    Text("Remove downloads", color = MaterialTheme.colorScheme.error)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showClearDialog = false }) {
                                    Text("Cancel")
                                }
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Liquid Glass & Playback Section
            val scope = rememberCoroutineScope()
            val liquidGlass by AppSettings.liquidGlassEnabled.collectAsStateWithLifecycle()
            val glassPerformance by AppSettings.glassPerformance.collectAsStateWithLifecycle()
            val audioQuality by AppSettings.audioQuality.collectAsStateWithLifecycle()
            val autoplay by AppSettings.autoplay.collectAsStateWithLifecycle()
            val eqEnabled by AppSettings.equalizerEnabled.collectAsStateWithLifecycle()
            val eqPresetName by AppSettings.equalizerPreset.collectAsStateWithLifecycle()

            Text(
                text = "Audio & Liquid Glass",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Liquid Glass Navigation", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (isGlassSupported()) "Refractive floating bar & mini-player" else "Requires Android 12+ (using fallback)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                        Switch(
                            checked = liquidGlass,
                            enabled = isGlassSupported(),
                            onCheckedChange = { AppSettings.setLiquidGlassEnabled(it) }
                        )
                    }

                    if (isGlassSupported() && liquidGlass) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Glass Performance Mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "Lighter frost blur without refraction shader for max smoothness",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                            }
                            Switch(
                                checked = glassPerformance,
                                onCheckedChange = { AppSettings.setGlassPerformance(it) }
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Autoplay Radio", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Continue with related tracks when queue ends", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                        }
                        Switch(checked = autoplay, onCheckedChange = { AppSettings.setAutoplay(it) })
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                    Text("Streaming Quality", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    AudioQuality.entries.forEach { q ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { AppSettings.setAudioQuality(q) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = audioQuality == q, onClick = { AppSettings.setAudioQuality(q) })
                            Spacer(Modifier.width(8.dp))
                            Text(q.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Equalizer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Preset: $eqPresetName", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                        }
                        Switch(checked = eqEnabled, onCheckedChange = { AppSettings.setEqualizerEnabled(it) })
                    }
                    if (eqEnabled) {
                        Spacer(Modifier.height(8.dp))
                        listOf(
                            EqualizerPreset.FLAT,
                            EqualizerPreset.BASS_BOOST,
                            EqualizerPreset.VOCAL,
                            EqualizerPreset.TREBLE_BOOST,
                            EqualizerPreset.ROCK,
                            EqualizerPreset.ELECTRONIC,
                            EqualizerPreset.ACOUSTIC,
                        ).forEach { preset ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { AppSettings.setEqualizerPreset(preset.name, preset.bands) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = eqPresetName == preset.name,
                                    onClick = { AppSettings.setEqualizerPreset(preset.name, preset.bands) }
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(preset.name.replace('_', ' '), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Local Backup & Streaming Cache Section
            val exportLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/json")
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
                ActivityResultContracts.OpenDocument()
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

            Text(
                text = "Local Backup & Streaming Cache",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { exportLauncher.launch("neotune-backup.json") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Export Local Library Backup")
                    }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Import Local Library Backup")
                    }
                    OutlinedButton(
                        onClick = {
                            DownloadManager.clearStreamingCache(context)
                            Toast.makeText(context, "Streaming cache cleared", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Clear Streaming Cache (${formatBytes(streamingCacheBytes)})")
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
            // About App Section
            Text(
                text = "About",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        NeotuneHaptics.playTick(view)
                        showAbout = true
                    },
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "NeoTune",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME} • Check for updates",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Open About",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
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

package com.example.neotune.ui.components

import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.neotune.data.AppUpdater
import com.example.neotune.data.model.ArtistRef

private val ARTIST_SPLIT_REGEX = Regex(
    """\s*(?:,|;|/|&|\bfeat(?:\.|\b)|\bft(?:\.|\b)|\bwith\b|\bx\b)\s*""",
    RegexOption.IGNORE_CASE,
)

/**
 * Splits a display artist credit into individual selectable artist names,
 * preferring structured [knownArtists] from playback metadata when present.
 */
fun splitArtistNames(
    raw: String?,
    knownArtists: List<ArtistRef> = emptyList(),
): List<String> {
    val structured = knownArtists
        .map { it.name.trim() }
        .filter { it.isNotEmpty() && !it.equals("Unknown Artist", ignoreCase = true) }
        .distinctBy { it.lowercase() }
    if (structured.size > 1) return structured

    val value = raw?.trim().orEmpty()
    if (value.isEmpty() || value.equals("Unknown Artist", ignoreCase = true)) {
        return structured.ifEmpty { emptyList() }
    }
    val split = value
        .split(ARTIST_SPLIT_REGEX)
        .map { it.trim().trimEnd('.').trim() }
        .filter { it.isNotEmpty() && !it.equals("Unknown Artist", ignoreCase = true) }
        .distinctBy { it.lowercase() }
    return split.ifEmpty { listOf(value) }
}

/**
 * Bottom sheet for choosing one individual artist when a track credits multiple artists.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistPickerSheet(
    artists: List<String>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "Select artist",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
            )
            artists.forEach { name ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onSelect(name)
                        }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private data class OutputRouteInfo(
    val deviceId: Int,
    val label: String,
    val detail: String,
    val icon: ImageVector,
    val isExternal: Boolean,
)

private fun readOutputRoutes(context: Context): List<OutputRouteInfo> {
    val audioManager = context.getSystemService(AudioManager::class.java) ?: return emptyList()
    val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
    val seen = HashSet<String>()
    val result = mutableListOf<OutputRouteInfo>()
    for (device in devices) {
        // Exclude SCO (voice-call mono route) so Bluetooth earbuds don't appear twice
        val (typeLabel, icon, isExternal) = when (device.type) {
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> Triple("Bluetooth", Icons.Filled.BluetoothAudio, true)
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            -> Triple("Bluetooth LE", Icons.Filled.BluetoothAudio, true)
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            -> Triple("Wired headphones", Icons.Filled.Headphones, true)
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE,
            -> Triple("USB audio", Icons.Filled.Usb, true)
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> Triple("Phone speaker", Icons.Filled.Speaker, false)
            else -> continue
        }
        val name = device.productName?.toString()?.trim().orEmpty()
        val label = if (isExternal && name.isNotEmpty() && !name.equals(Build.MODEL, ignoreCase = true)) {
            name
        } else {
            typeLabel
        }
        if (seen.add("$typeLabel:${label.lowercase()}")) {
            result += OutputRouteInfo(
                deviceId = device.id,
                label = label,
                detail = if (isExternal) typeLabel else "Built-in output",
                icon = icon,
                isExternal = isExternal,
            )
        }
    }
    return result.sortedByDescending { it.isExternal }
}

fun activeAudioOutputInfo(context: Context, selectedDeviceId: Int? = null): Pair<ImageVector, String> {
    val routes = runCatching { readOutputRoutes(context) }.getOrDefault(emptyList())
    val active = selectedDeviceId?.let { id -> routes.firstOrNull { it.deviceId == id } }
        ?: routes.firstOrNull()
    return if (active != null) {
        active.icon to active.label
    } else {
        Icons.Filled.Speaker to "Phone speaker"
    }
}

fun activeAudioOutputIcon(context: Context, selectedDeviceId: Int? = null): ImageVector =
    activeAudioOutputInfo(context, selectedDeviceId).first

@Composable
fun AudioOutputSheet(
    selectedDeviceId: Int?,
    onSelectDevice: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val routes = remember(selectedDeviceId) {
        runCatching { readOutputRoutes(context) }.getOrDefault(emptyList())
    }
    val activeId = selectedDeviceId?.takeIf { id -> routes.any { it.deviceId == id } }
        ?: routes.firstOrNull()?.deviceId

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Audio output",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                if (routes.isEmpty()) {
                    Text(
                        text = "Using default system audio output.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                    )
                } else {
                    routes.forEach { route ->
                        val isActive = route.deviceId == activeId
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isActive) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onSelectDevice(route.deviceId)
                                    onDismiss()
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = route.icon,
                                    contentDescription = null,
                                    tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = route.label,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = route.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (isActive) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Active output",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Startup update popup shown whenever a newer GitHub release is available.
 */
@Composable
fun UpdateAvailableDialog(
    release: AppUpdater.ReleaseInfo,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val apkSize = release.apkAsset?.sizeBytes?.takeIf { it > 0L }?.let {
        Formatter.formatShortFileSize(context, it)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(26.dp),
                )
            }
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Update available",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = listOfNotNull(release.tagName, apkSize).joinToString(" • "),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (release.notes.isNotBlank()) {
                    ReleaseNotesText(markdown = release.notes)
                } else {
                    Text(
                        text = "A new version of Neotune (${release.tagName}) is ready to install.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onUpdate,
                shape = RoundedCornerShape(50),
            ) {
                Text("Update", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Later")
            }
        },
    )
}

internal sealed interface ReleaseNotesBlock {
    data class Heading(val level: Int, val text: String) : ReleaseNotesBlock
    data class Bullet(val indent: Int, val text: String) : ReleaseNotesBlock
    data class Numbered(val marker: String, val text: String) : ReleaseNotesBlock
    data object Divider : ReleaseNotesBlock
    data class Paragraph(val text: String) : ReleaseNotesBlock
}

private val HEADING_REGEX = Regex("""^(#{1,6})\s+(.+?)\s*#*$""")
private val BULLET_REGEX = Regex("""^(\s*)[-*•]\s+(.+)$""")
private val NUMBERED_REGEX = Regex("""^\s*(\d+\.)\s+(.+)$""")
private val DIVIDER_REGEX = Regex("""^\s*(?:---+|\*\*\*+|___+)\s*$""")
private val INLINE_MD_REGEX = Regex(
    """\*\*(.+?)\*\*|__(.+?)__|`([^`]+)`|\[([^\]]+)]\(([^)]+)\)|(?<!\*)\*([^*]+)\*(?!\*)|(?<!_)_([^_]+)_(?!_)""",
)

internal fun parseReleaseNotesBlocks(markdown: String): List<ReleaseNotesBlock> {
    val blocks = mutableListOf<ReleaseNotesBlock>()
    val paragraph = mutableListOf<String>()

    fun flushParagraph() {
        if (paragraph.isNotEmpty()) {
            blocks += ReleaseNotesBlock.Paragraph(paragraph.joinToString(" "))
            paragraph.clear()
        }
    }

    markdown.lineSequence().forEach { rawLine ->
        val trimmed = rawLine.trim()
        if (trimmed.isEmpty()) {
            flushParagraph()
            return@forEach
        }
        DIVIDER_REGEX.matchEntire(trimmed)?.let {
            flushParagraph()
            blocks += ReleaseNotesBlock.Divider
            return@forEach
        }
        HEADING_REGEX.matchEntire(trimmed)?.let { m ->
            flushParagraph()
            blocks += ReleaseNotesBlock.Heading(level = m.groupValues[1].length, text = m.groupValues[2].trim())
            return@forEach
        }
        BULLET_REGEX.matchEntire(rawLine)?.let { m ->
            flushParagraph()
            val indentLevel = (m.groupValues[1].replace("\t", "  ").length / 2).coerceAtMost(2)
            blocks += ReleaseNotesBlock.Bullet(indent = indentLevel, text = m.groupValues[2].trim())
            return@forEach
        }
        NUMBERED_REGEX.matchEntire(rawLine)?.let { m ->
            flushParagraph()
            blocks += ReleaseNotesBlock.Numbered(marker = m.groupValues[1], text = m.groupValues[2].trim())
            return@forEach
        }
        paragraph += trimmed
    }
    flushParagraph()
    return blocks
}

internal fun buildInlineMarkdown(
    text: String,
    boldColor: Color,
    codeBg: Color,
    linkColor: Color,
): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (match in INLINE_MD_REGEX.findAll(text)) {
        if (match.range.first > cursor) {
            append(text.substring(cursor, match.range.first))
        }
        when {
            match.groups[1] != null || match.groups[2] != null -> {
                val inner = match.groups[1]?.value ?: match.groups[2]!!.value
                pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = boldColor))
                append(inner)
                pop()
            }
            match.groups[3] != null -> {
                pushStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        background = codeBg,
                        color = boldColor,
                    ),
                )
                append(" ")
                append(match.groups[3]!!.value)
                append(" ")
                pop()
            }
            match.groups[4] != null -> {
                pushStyle(SpanStyle(color = linkColor, fontWeight = FontWeight.Medium))
                append(match.groups[4]!!.value)
                pop()
            }
            match.groups[6] != null || match.groups[7] != null -> {
                val inner = match.groups[6]?.value ?: match.groups[7]!!.value
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                append(inner)
                pop()
            }
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}

/**
 * Lightweight Compose renderer for GitHub release notes Markdown.
 */
@Composable
fun ReleaseNotesText(
    markdown: String,
    modifier: Modifier = Modifier,
) {
    val blocks = remember(markdown) { parseReleaseNotesBlocks(markdown) }
    val bodyColor = MaterialTheme.colorScheme.onSurfaceVariant
    val strongColor = MaterialTheme.colorScheme.onSurface
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val linkColor = MaterialTheme.colorScheme.primary
    val bodyStyle = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        blocks.forEachIndexed { index, block ->
            when (block) {
                is ReleaseNotesBlock.Heading -> {
                    if (index > 0) Spacer(Modifier.height(if (block.level <= 2) 6.dp else 4.dp))
                    Text(
                        text = buildInlineMarkdown(block.text, strongColor, codeBg, linkColor),
                        style = when (block.level) {
                            1, 2 -> MaterialTheme.typography.titleSmall
                            else -> MaterialTheme.typography.labelLarge
                        },
                        fontWeight = FontWeight.Bold,
                        color = if (block.level <= 2) strongColor else linkColor,
                    )
                }
                is ReleaseNotesBlock.Bullet -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.indent * 12).dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = if (block.indent == 0) "•" else "◦",
                            style = bodyStyle,
                            color = linkColor,
                            modifier = Modifier.padding(end = 7.dp),
                        )
                        Text(
                            text = buildInlineMarkdown(block.text, strongColor, codeBg, linkColor),
                            style = bodyStyle,
                            color = bodyColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                is ReleaseNotesBlock.Numbered -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = block.marker,
                            style = bodyStyle,
                            fontWeight = FontWeight.SemiBold,
                            color = linkColor,
                            modifier = Modifier.padding(end = 6.dp),
                        )
                        Text(
                            text = buildInlineMarkdown(block.text, strongColor, codeBg, linkColor),
                            style = bodyStyle,
                            color = bodyColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                ReleaseNotesBlock.Divider -> {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                    )
                }
                is ReleaseNotesBlock.Paragraph -> {
                    Text(
                        text = buildInlineMarkdown(block.text, strongColor, codeBg, linkColor),
                        style = bodyStyle,
                        color = bodyColor,
                    )
                }
            }
        }
    }
}

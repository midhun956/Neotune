package com.example.neotune.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.toBitmap
import com.example.neotune.data.model.ROW_ART_PX
import com.example.neotune.data.model.artworkAt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class NowPlayingBackgroundStyle(
    val id: String,
    val label: String,
    val subtitle: String,
    val usesLightForeground: Boolean,
) {
    MESH("mesh", "Live Mesh", "Animated Apple Music–style drifting glow", true),
    GRADIENT("gradient", "Gradient", "Smooth vertical artwork color wash", true),
    BLURRED("blurred", "Blurred", "Full-bleed frosted album cover backdrop", true),
    SOLID("solid", "Solid", "Clean surface matching your active theme", false),
    AMOLED("amoled", "Pure Black", "True #000000 minimal OLED canvas", true),
    ;

    companion object {
        fun fromId(id: String?): NowPlayingBackgroundStyle =
            entries.firstOrNull { it.id == id } ?: GRADIENT
    }
}

data class ArtworkPaletteColors(
    val primary: Color = Color(0xFF3A3548),
    val secondary: Color = Color(0xFF233245),
    val accent: Color = Color(0xFF4A2E3F),
    val deep: Color = Color(0xFF0E0E12),
)

@Composable
fun rememberArtworkPaletteColors(
    videoId: String,
    thumbnailUrl: String?,
): ArtworkPaletteColors {
    val context = LocalContext.current
    var target by remember { mutableStateOf(ArtworkPaletteColors()) }

    LaunchedEffect(videoId, thumbnailUrl) {
        val url = thumbnailUrl.artworkAt(ROW_ART_PX)
        if (url == null) {
            target = ArtworkPaletteColors()
            return@LaunchedEffect
        }
        val extracted = runCatching {
            val result = withContext(Dispatchers.IO) {
                val request = ImageRequest.Builder(context)
                    .data(url)
                    .size(ROW_ART_PX)
                    .precision(Precision.INEXACT)
                    .allowHardware(false)
                    .build()
                context.imageLoader.execute(request)
            }
            if (result is SuccessResult) {
                val bitmap = result.image.toBitmap()
                val palette = withContext(Dispatchers.IO) { Palette.from(bitmap).maximumColorCount(16).generate() }
                fun tune(rgb: Int?, scale: Float, floor: Float, ceiling: Float): Color {
                    if (rgb == null) return Color(0xFF242429)
                    val c = Color(rgb)
                    return Color(
                        red = (c.red * scale).coerceIn(floor, ceiling),
                        green = (c.green * scale).coerceIn(floor, ceiling),
                        blue = (c.blue * scale).coerceIn(floor, ceiling),
                        alpha = 1f,
                    )
                }
                val topSwatch = palette.vibrantSwatch ?: palette.lightVibrantSwatch ?: palette.dominantSwatch
                val secSwatch = palette.darkVibrantSwatch ?: palette.mutedSwatch ?: palette.dominantSwatch
                val accSwatch = palette.lightMutedSwatch ?: palette.vibrantSwatch ?: palette.darkMutedSwatch
                val deepRgb = palette.getDarkMutedColor(palette.getDarkVibrantColor(0xFF0C0C10.toInt()))
                ArtworkPaletteColors(
                    primary = tune(topSwatch?.rgb, 0.72f, 0.14f, 0.88f),
                    secondary = tune(secSwatch?.rgb, 0.62f, 0.10f, 0.78f),
                    accent = tune(accSwatch?.rgb, 0.66f, 0.12f, 0.82f),
                    deep = tune(deepRgb, 0.24f, 0.03f, 0.15f),
                )
            } else {
                ArtworkPaletteColors()
            }
        }.getOrDefault(ArtworkPaletteColors())
        target = extracted
    }

    val spec = tween<Color>(durationMillis = 900)
    val cPrimary by animateColorAsState(target.primary, spec, label = "meshPrimary")
    val cSecondary by animateColorAsState(target.secondary, spec, label = "meshSecondary")
    val cAccent by animateColorAsState(target.accent, spec, label = "meshAccent")
    val cDeep by animateColorAsState(target.deep, spec, label = "meshDeep")
    return ArtworkPaletteColors(cPrimary, cSecondary, cAccent, cDeep)
}

@Composable
fun NowPlayingBackground(
    style: NowPlayingBackgroundStyle,
    thumbnailUrl: String?,
    palette: ArtworkPaletteColors,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    when (style) {
        NowPlayingBackgroundStyle.AMOLED -> {
            Box(modifier = modifier.fillMaxSize().background(Color.Black))
        }

        NowPlayingBackgroundStyle.SOLID -> {
            Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        }

        NowPlayingBackgroundStyle.GRADIENT -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(palette.deep.copy(alpha = 1f))
                    .background(
                        Brush.verticalGradient(
                            0.0f to palette.primary.copy(alpha = 1f),
                            0.48f to palette.secondary.copy(alpha = 1f),
                            1.0f to palette.deep.copy(alpha = 1f),
                        ),
                    ),
            )
        }

        NowPlayingBackgroundStyle.MESH -> {
            LiveMeshBackground(
                palette = palette,
                isPlaying = isPlaying,
                modifier = modifier,
            )
        }

        NowPlayingBackgroundStyle.BLURRED -> {
            BlurredArtworkBackground(
                thumbnailUrl = thumbnailUrl,
                fallbackPalette = palette,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun LiveMeshBackground(
    palette: ArtworkPaletteColors,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val speed = LocalAnimationSpeed.current
    val reduceMotion = LocalReduceMotion.current
    var phase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, reduceMotion, speed) {
        if (!isPlaying || reduceMotion) return@LaunchedEffect
        var lastNanos = System.nanoTime()
        while (true) {
            withFrameNanos { now ->
                val dtSec = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
                lastNanos = now
                // Gentle Apple Music–style drift cycle (~22 seconds per revolution at 1.0x speed)
                phase = (phase + dtSec * 0.28f * speed.coerceIn(0.5f, 1.8f)) % (2f * PI.toFloat())
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF08080C)),
    ) {
        val w = size.width
        val h = size.height
        val maxDim = maxOf(w, h)

        // Subtle base wash so corners never drop flat black abruptly
        drawRect(
            brush = Brush.verticalGradient(
                0f to palette.secondary.copy(alpha = 0.55f),
                0.55f to palette.deep.copy(alpha = 0.90f),
                1f to Color(0xFF070709),
            ),
        )

        fun drawOrb(center: Offset, radius: Float, color: Color, alpha: Float) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = alpha), color.copy(alpha = alpha * 0.35f), Color.Transparent),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }

        // Orb 1 — dominant vibrant glow drifting across upper-left to center
        drawOrb(
            center = Offset(
                x = w * (0.28f + 0.26f * sin(phase)),
                y = h * (0.22f + 0.14f * cos(phase * 0.9f)),
            ),
            radius = maxDim * 0.72f,
            color = palette.primary,
            alpha = 0.78f,
        )

        // Orb 2 — secondary deep chroma drifting across right mid-screen
        drawOrb(
            center = Offset(
                x = w * (0.78f + 0.18f * cos(phase + 1.4f)),
                y = h * (0.42f + 0.20f * sin(phase * 1.1f + 0.8f)),
            ),
            radius = maxDim * 0.68f,
            color = palette.secondary,
            alpha = 0.68f,
        )

        // Orb 3 — warm/muted accent weaving softly near lower-left
        drawOrb(
            center = Offset(
                x = w * (0.34f + 0.28f * cos(phase * 0.8f + 2.7f)),
                y = h * (0.68f + 0.16f * sin(phase + 2.1f)),
            ),
            radius = maxDim * 0.64f,
            color = palette.accent,
            alpha = 0.56f,
        )

        // Orb 4 — soft upper-right highlight breathing gently
        drawOrb(
            center = Offset(
                x = w * (0.72f + 0.20f * sin(phase * 0.7f + 3.8f)),
                y = h * (0.16f + 0.12f * cos(phase * 1.2f + 2.5f)),
            ),
            radius = maxDim * 0.54f,
            color = palette.primary,
            alpha = 0.45f,
        )

        // Subtle legibility scrim so lyrics and controls stay crisp on bright covers
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.16f),
                0.5f to Color.Black.copy(alpha = 0.28f),
                1f to Color.Black.copy(alpha = 0.52f),
            ),
        )
    }
}

@Composable
private fun BlurredArtworkBackground(
    thumbnailUrl: String?,
    fallbackPalette: ArtworkPaletteColors,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val requestPx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 240 else 48
    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(56.dp)
    } else {
        Modifier
    }
    val saturationMatrix = remember {
        ColorMatrix().apply { setToSaturation(1.32f) }
    }
    val request = remember(context, thumbnailUrl, requestPx) {
        thumbnailUrl.artworkAt(requestPx)?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(requestPx)
                .precision(Precision.INEXACT)
                .build()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0D))
            .background(
                Brush.verticalGradient(
                    listOf(fallbackPalette.primary.copy(alpha = 1f), fallbackPalette.deep.copy(alpha = 1f)),
                ),
            ),
    ) {
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = ColorFilter.colorMatrix(saturationMatrix),
                modifier = Modifier
                    .fillMaxSize()
                    .then(blurModifier),
            )
        }
        // Rich dark gradient veil for effortless text & icon contrast
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.28f),
                        0.45f to Color.Black.copy(alpha = 0.36f),
                        1.0f to Color.Black.copy(alpha = 0.68f),
                    ),
                ),
        )
    }
}

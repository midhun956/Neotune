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
import androidx.compose.ui.graphics.nativeCanvas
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
            DitheredVerticalGradientBackground(
                palette = palette,
                modifier = modifier,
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
private fun DitheredVerticalGradientBackground(
    palette: ArtworkPaletteColors,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(palette.deep.copy(alpha = 1f)),
    ) {
        val h = size.height
        val w = size.width
        val stops = floatArrayOf(0f, 0.25f, 0.52f, 0.78f, 1f)
        val colors = intArrayOf(
            colorToArgbInt(palette.primary, 1f),
            colorToArgbInt(lerpColor(palette.primary, palette.secondary, 0.45f), 1f),
            colorToArgbInt(palette.secondary, 1f),
            colorToArgbInt(lerpColor(palette.secondary, palette.deep, 0.58f), 1f),
            colorToArgbInt(palette.deep, 1f),
        )
        drawContext.canvas.nativeCanvas.drawRect(
            0f,
            0f,
            w,
            h,
            android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.DITHER_FLAG).apply {
                isDither = true
                shader = android.graphics.LinearGradient(
                    0f,
                    0f,
                    0f,
                    h,
                    colors,
                    stops,
                    android.graphics.Shader.TileMode.CLAMP,
                )
            },
        )
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = 1f,
)

private fun colorToArgbInt(color: Color, alphaOverride: Float): Int =
    android.graphics.Color.argb(
        (alphaOverride.coerceIn(0f, 1f) * 255f + 0.5f).toInt(),
        (color.red.coerceIn(0f, 1f) * 255f + 0.5f).toInt(),
        (color.green.coerceIn(0f, 1f) * 255f + 0.5f).toInt(),
        (color.blue.coerceIn(0f, 1f) * 255f + 0.5f).toInt(),
    )

@Composable
private fun LiveMeshBackground(
    palette: ArtworkPaletteColors,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val speed = LocalAnimationSpeed.current
    val reduceMotion = LocalReduceMotion.current
    var phase by remember { mutableFloatStateOf(0f) }

    // Reusable dithered paints avoid per-frame allocations at 120Hz.
    val orbPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.DITHER_FLAG).apply {
            isDither = true
        }
    }
    val rectPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.DITHER_FLAG).apply {
            isDither = true
        }
    }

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
        val nativeCanvas = drawContext.canvas.nativeCanvas

        // Smooth dithered base wash
        rectPaint.shader = android.graphics.LinearGradient(
            0f,
            0f,
            0f,
            h,
            intArrayOf(
                colorToArgbInt(palette.secondary, 0.58f),
                colorToArgbInt(lerpColor(palette.secondary, palette.deep, 0.65f), 0.85f),
                colorToArgbInt(palette.deep, 0.96f),
                colorToArgbInt(Color(0xFF07070A), 1f),
            ),
            floatArrayOf(0f, 0.38f, 0.72f, 1f),
            android.graphics.Shader.TileMode.CLAMP,
        )
        nativeCanvas.drawRect(0f, 0f, w, h, rectPaint)

        // 6-stop smooth cubic falloff + native dithering eliminates concentric 8-bit banding.
        val orbStops = floatArrayOf(0f, 0.22f, 0.44f, 0.66f, 0.84f, 1f)
        fun drawOrb(cx: Float, cy: Float, radius: Float, color: Color, alpha: Float) {
            orbPaint.shader = android.graphics.RadialGradient(
                cx,
                cy,
                radius,
                intArrayOf(
                    colorToArgbInt(color, alpha),
                    colorToArgbInt(color, alpha * 0.76f),
                    colorToArgbInt(color, alpha * 0.46f),
                    colorToArgbInt(color, alpha * 0.22f),
                    colorToArgbInt(color, alpha * 0.07f),
                    colorToArgbInt(color, 0f),
                ),
                orbStops,
                android.graphics.Shader.TileMode.CLAMP,
            )
            nativeCanvas.drawCircle(cx, cy, radius, orbPaint)
        }

        // Orb 1 — dominant vibrant glow drifting across upper-left to center
        drawOrb(
            cx = w * (0.28f + 0.26f * sin(phase)),
            cy = h * (0.22f + 0.14f * cos(phase * 0.9f)),
            radius = maxDim * 0.78f,
            color = palette.primary,
            alpha = 0.74f,
        )

        // Orb 2 — secondary deep chroma drifting across right mid-screen
        drawOrb(
            cx = w * (0.78f + 0.18f * cos(phase + 1.4f)),
            cy = h * (0.42f + 0.20f * sin(phase * 1.1f + 0.8f)),
            radius = maxDim * 0.74f,
            color = palette.secondary,
            alpha = 0.66f,
        )

        // Orb 3 — warm/muted accent weaving softly near lower-left
        drawOrb(
            cx = w * (0.34f + 0.28f * cos(phase * 0.8f + 2.7f)),
            cy = h * (0.68f + 0.16f * sin(phase + 2.1f)),
            radius = maxDim * 0.70f,
            color = palette.accent,
            alpha = 0.52f,
        )

        // Orb 4 — soft upper-right highlight breathing gently
        drawOrb(
            cx = w * (0.72f + 0.20f * sin(phase * 0.7f + 3.8f)),
            cy = h * (0.16f + 0.12f * cos(phase * 1.2f + 2.5f)),
            radius = maxDim * 0.62f,
            color = palette.primary,
            alpha = 0.42f,
        )

        // Dithered legibility scrim so lyrics and controls stay crisp on bright covers
        rectPaint.shader = android.graphics.LinearGradient(
            0f,
            0f,
            0f,
            h,
            intArrayOf(
                colorToArgbInt(Color.Black, 0.14f),
                colorToArgbInt(Color.Black, 0.24f),
                colorToArgbInt(Color.Black, 0.42f),
                colorToArgbInt(Color.Black, 0.54f),
            ),
            floatArrayOf(0f, 0.35f, 0.72f, 1f),
            android.graphics.Shader.TileMode.CLAMP,
        )
        nativeCanvas.drawRect(0f, 0f, w, h, rectPaint)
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

/*
 * The glass rendering itself is Kyant0/backdrop (Apache-2.0), vendored at
 * [com.example.neotune.ui.components.backdrop] — see that package for the
 * upstream attribution. This file is the integration glue, adapted from
 * EchoMusicApp/Echo-Music's GlassEffectConfig/Modifier.liquidGlass (GPL-3.0).
 */
package com.example.neotune.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.neotune.data.settings.AppSettings
import com.example.neotune.ui.components.backdrop.Backdrop
import com.example.neotune.ui.components.backdrop.backdrops.LayerBackdrop
import com.example.neotune.ui.components.backdrop.drawBackdrop
import com.example.neotune.ui.components.backdrop.effects.blur
import com.example.neotune.ui.components.backdrop.effects.colorControls
import com.example.neotune.ui.components.backdrop.effects.lens
import com.example.neotune.ui.components.backdrop.highlight.Highlight
import com.example.neotune.ui.components.backdrop.highlight.HighlightElement
import com.example.neotune.ui.components.backdrop.internal.ShapeProvider
import com.example.neotune.ui.components.backdrop.shadow.Shadow
import com.example.neotune.ui.theme.LocalGlassStyle
import com.example.neotune.ui.theme.LocalIsLiquidGlassTheme

/** Whether hardware-accelerated live backdrop glass rendering is active (API 31+ & Liquid Glass theme). */
val LocalLiquidGlassEnabled = staticCompositionLocalOf { false }

/** The backdrop content (app UI) that a liquid glass surface samples from. */
val LocalAppBackdrop = staticCompositionLocalOf<Backdrop> { error("No AppBackdrop provided") }

/** Whether the app backdrop content is currently being recorded into [LocalAppBackdrop]. */
val LocalLiveBackdropActive = compositionLocalOf { false }

internal val LocalGlassExport = compositionLocalOf<LayerBackdrop?> { null }

fun isGlassSupported(sdkInt: Int = Build.VERSION.SDK_INT): Boolean = sdkInt >= Build.VERSION_CODES.S

private const val VIBRANCY = 0.85f
private const val LENS_HEIGHT = 0.45f
private const val LENS_AMOUNT = 0.45f
private const val LENS_MAX_DP = 44f
private const val GLASS_RESOLUTION_SCALE = 0.33f
private const val FROST_RESOLUTION_SCALE = 0.25f

internal val GLASS_EDGE_WIDTH = 0.75.dp
internal val GLASS_EDGE_COLOR = Color.White.copy(alpha = 0.12f)

@Composable
internal fun glassEdgeColor(): Color {
    val glassStyle = LocalGlassStyle.current
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    return if (isLight) {
        Color.Black.copy(alpha = glassStyle.borderAlphaLight)
    } else {
        Color.White.copy(alpha = glassStyle.borderAlphaDark)
    }
}

@Composable
internal fun glassTintColor(elevated: Boolean = false): Color {
    val glassStyle = LocalGlassStyle.current
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val base = if (isLight) Color(0xFFFAFAFC) else Color(0xFF141417)
    val baseAlpha = if (isLight) glassStyle.surfaceOpacityLight else glassStyle.surfaceOpacityDark
    val alpha = if (elevated) (baseAlpha + 0.14f).coerceAtMost(0.92f) else baseAlpha
    return base.copy(alpha = alpha)
}

@Composable
internal fun glassSheetContainerColor(): Color {
    val glassStyle = LocalGlassStyle.current
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    // Compose ModalBottomSheet/Dialog render in their own window without backdrop blur,
    // so use a rich smoked frosted fill instead of washed-out low-opacity grey.
    val darkAlpha = when (glassStyle) {
        com.example.neotune.data.settings.GlassStyle.CLEAR -> 0.88f
        com.example.neotune.data.settings.GlassStyle.BALANCED -> 0.93f
        com.example.neotune.data.settings.GlassStyle.FROSTED -> 0.97f
    }
    val lightAlpha = when (glassStyle) {
        com.example.neotune.data.settings.GlassStyle.CLEAR -> 0.91f
        com.example.neotune.data.settings.GlassStyle.BALANCED -> 0.95f
        com.example.neotune.data.settings.GlassStyle.FROSTED -> 0.98f
    }
    return if (isLight) {
        Color(0xFFF6F6F8).copy(alpha = lightAlpha)
    } else {
        Color(0xFF141418).copy(alpha = darkAlpha)
    }
}

@Composable
fun glassContentColor(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) Color.Black else Color.White

@Composable
fun glassIndicatorColor(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
        Color.Black.copy(alpha = 0.10f)
    } else {
        Color.White.copy(alpha = 0.16f)
    }

/**
 * Lightweight visual match for liquid glass over stable backgrounds.
 * Used for floating pills/buttons (search bar, top bar back/settings circles).
 */
@Composable
fun Modifier.lightweightLiquidGlass(
    shape: CornerBasedShape,
    fallbackColor: Color,
): Modifier {
    val isGlassTheme = LocalIsLiquidGlassTheme.current
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val fill = if (isGlassTheme) {
        if (isLight) Color.White.copy(alpha = 0.72f) else Color(0xFF1E1E22).copy(alpha = 0.76f)
    } else {
        fallbackColor
    }
    val edge = if (isGlassTheme) {
        if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.12f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
    }

    return clip(shape)
        .background(color = fill, shape = shape)
        .border(0.5.dp, edge, shape)
}

/**
 * Clean outer container surface for grouped cards, settings sections, and dialogs.
 * Intentionally avoids glossy directional rims on static panels so nested controls never
 * look double-beveled or cheap.
 */
@Composable
fun Modifier.neotuneCardSurface(
    shape: Shape,
    elevated: Boolean = false,
): Modifier {
    val isGlassTheme = LocalIsLiquidGlassTheme.current
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val fill = if (isGlassTheme) {
        if (isLight) {
            if (elevated) Color.White.copy(alpha = 0.90f) else Color.White.copy(alpha = 0.76f)
        } else {
            if (elevated) Color(0xFF1B1B20) else Color(0xFF141418)
        }
    } else {
        if (elevated) MaterialTheme.colorScheme.surfaceContainerHigh
        else MaterialTheme.colorScheme.surfaceContainerLow
    }
    val edge = if (isGlassTheme) {
        if (isLight) Color.Black.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.08f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isLight) 0.22f else 0.12f)
    }

    return clip(shape)
        .background(fill, shape)
        .border(0.5.dp, edge, shape)
}

/**
 * Minimal chip/pill surface for filter chips, segmented items, and audio output rows.
 * Uses clean tonal fills instead of cheap double-bordered bevel rims.
 */
@Composable
fun Modifier.neotunePillSurface(
    shape: CornerBasedShape,
    selected: Boolean = false,
): Modifier {
    val isGlassTheme = LocalIsLiquidGlassTheme.current
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val fill = if (isGlassTheme) {
        when {
            selected && isLight -> Color(0xFF141417)
            selected -> Color.White
            isLight -> Color.Black.copy(alpha = 0.06f)
            else -> Color.White.copy(alpha = 0.085f)
        }
    } else {
        if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f)
    }
    return clip(shape)
        .background(fill, shape)
}

@Composable
fun Modifier.liquidGlassRim(shape: CornerBasedShape): Modifier {
    if (!LocalIsLiquidGlassTheme.current || !isGlassSupported()) return this
    val shapeProvider = remember(shape) { ShapeProvider { shape } }
    return then(
        HighlightElement(
            shapeProvider = shapeProvider,
            highlight = { Highlight.Default },
        ),
    )
}

@Composable
fun Modifier.liquidGlass(
    shape: CornerBasedShape,
    surfaceTint: Color? = null,
): Modifier {
    if (!isGlassSupported()) return this
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val glassStyle = LocalGlassStyle.current
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val edge = glassEdgeColor()
    if (reduceDynamicBlur) {
        return background(MaterialTheme.colorScheme.surfaceContainer, shape)
            .border(GLASS_EDGE_WIDTH, edge, shape)
    }
    val glassPerformance by AppSettings.glassPerformance.collectAsStateWithLifecycle()
    val backdrop = LocalAppBackdrop.current
    val exportedBackdrop = LocalGlassExport.current
    val density = LocalDensity.current
    val resolutionScale = if (glassPerformance) FROST_RESOLUTION_SCALE else GLASS_RESOLUTION_SCALE
    val blurRadiusDp = if (glassPerformance) glassStyle.frostBlurRadiusDp else glassStyle.blurRadiusDp
    val blurPx = with(density) { blurRadiusDp.dp.toPx() } * resolutionScale
    val lensHeightPx = with(density) { (LENS_HEIGHT * LENS_MAX_DP).dp.toPx() } * resolutionScale
    val lensAmountPx = with(density) { (LENS_AMOUNT * LENS_MAX_DP).dp.toPx() } * resolutionScale
    val themeTint = if (isLight) Color(0xFFFAFAFC) else Color(0xFF141417)
    val defaultAlpha = if (isLight) glassStyle.surfaceOpacityLight else glassStyle.surfaceOpacityDark
    val surfaceTintColor = surfaceTint ?: themeTint.copy(alpha = defaultAlpha)
    val shapeBlock: () -> Shape = remember(shape) { { shape } }
    val effectsBlock: com.example.neotune.ui.components.backdrop.BackdropEffectScope.() -> Unit =
        remember(glassPerformance, blurPx, lensHeightPx, lensAmountPx) {
            {
                colorControls(saturation = 1f + 0.45f * VIBRANCY)
                blur(blurPx)
                if (!glassPerformance && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    lens(
                        refractionHeight = lensHeightPx,
                        refractionAmount = lensAmountPx,
                        depthEffect = true,
                        chromaticAberration = false,
                    )
                }
            }
        }
    val onDrawSurfaceBlock: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit =
        remember(surfaceTintColor) {
            {
                drawRect(color = surfaceTintColor, size = size)
            }
        }

    return drawBackdrop(
        backdrop = backdrop,
        shape = shapeBlock,
        effects = effectsBlock,
        highlight = DefaultHighlightProvider,
        shadow = DefaultShadowProvider,
        onDrawSurface = onDrawSurfaceBlock,
        exportedBackdrop = exportedBackdrop,
        backdropScale = resolutionScale,
    )
}

private val DefaultHighlightProvider: () -> Highlight? = { Highlight.Default }
private val DefaultShadowProvider: () -> Shadow? = { Shadow.Default }

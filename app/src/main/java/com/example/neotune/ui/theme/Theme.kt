package com.example.neotune.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.neotune.data.settings.GlassStyle
import com.example.neotune.data.settings.ThemeMode
import com.example.neotune.data.settings.ThemeStyle

val LocalThemeStyle = staticCompositionLocalOf { ThemeStyle.LIQUID_GLASS }
val LocalGlassStyle = staticCompositionLocalOf { GlassStyle.BALANCED }
val LocalPureBlackDark = staticCompositionLocalOf { true }
val LocalIsLiquidGlassTheme = staticCompositionLocalOf { true }
val LocalHapticsEnabled = staticCompositionLocalOf { true }

fun buildLiquidGlassDarkScheme(pureBlack: Boolean): ColorScheme {
    val bg = if (pureBlack) Color.Black else GlassObsidian
    val lowest = if (pureBlack) Color.Black else Color(0xFF0A0A0C)
    val low = if (pureBlack) Color(0xFF0E0E10) else Color(0xFF141417)
    val mid = if (pureBlack) Color(0xFF161619) else Color(0xFF1C1C20)
    val high = if (pureBlack) Color(0xFF202024) else Color(0xFF26262B)
    val highest = if (pureBlack) Color(0xFF2B2B30) else Color(0xFF313137)
    return darkColorScheme(
        primary = GlassWhite,
        onPrimary = GlassInk,
        primaryContainer = Color.White.copy(alpha = 0.16f),
        onPrimaryContainer = GlassWhite,
        secondary = GlassOffWhite,
        onSecondary = GlassInk,
        secondaryContainer = Color.White.copy(alpha = 0.12f),
        onSecondaryContainer = GlassWhite,
        tertiary = GlassSilver,
        onTertiary = GlassInk,
        tertiaryContainer = Color.White.copy(alpha = 0.10f),
        onTertiaryContainer = GlassOffWhite,
        background = bg,
        onBackground = GlassWhite,
        surface = bg,
        onSurface = GlassWhite,
        surfaceVariant = high,
        onSurfaceVariant = GlassSilver,
        surfaceContainerLowest = lowest,
        surfaceContainerLow = low,
        surfaceContainer = mid,
        surfaceContainerHigh = high,
        surfaceContainerHighest = highest,
        outline = Color.White.copy(alpha = 0.24f),
        outlineVariant = Color.White.copy(alpha = 0.11f),
        inverseSurface = GlassWhite,
        inverseOnSurface = GlassInk,
        inversePrimary = GlassInk,
    )
}

fun buildLiquidGlassLightScheme(): ColorScheme = lightColorScheme(
    primary = GlassInk,
    onPrimary = Color.White,
    primaryContainer = Color.Black.copy(alpha = 0.10f),
    onPrimaryContainer = GlassInk,
    secondary = Color(0xFF3A3A40),
    onSecondary = Color.White,
    secondaryContainer = Color.Black.copy(alpha = 0.08f),
    onSecondaryContainer = GlassInk,
    tertiary = GlassSlate,
    onTertiary = Color.White,
    tertiaryContainer = Color.Black.copy(alpha = 0.06f),
    onTertiaryContainer = GlassInk,
    background = Color(0xFFF3F3F5),
    onBackground = GlassInk,
    surface = Color(0xFFF3F3F5),
    onSurface = GlassInk,
    surfaceVariant = Color(0xFFE4E4E8),
    onSurfaceVariant = GlassSlate,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFAFC),
    surfaceContainer = Color(0xFFEEEEF1),
    surfaceContainerHigh = Color(0xFFE6E6EB),
    surfaceContainerHighest = Color(0xFFDCDCE2),
    outline = Color.Black.copy(alpha = 0.22f),
    outlineVariant = Color.Black.copy(alpha = 0.09f),
    inverseSurface = GlassInk,
    inverseOnSurface = GlassWhite,
    inversePrimary = GlassWhite,
)

fun buildMaterialSeedScheme(palette: MaterialYouPalette, darkTheme: Boolean): ColorScheme {
    val seedPrimary = if (palette == MaterialYouPalette.DYNAMIC) MaterialYouPalette.VIOLET.swatchPrimary else palette.swatchPrimary
    val seedSecondary = if (palette == MaterialYouPalette.DYNAMIC) MaterialYouPalette.VIOLET.swatchSecondary else palette.swatchSecondary
    val seedTertiary = if (palette == MaterialYouPalette.DYNAMIC) MaterialYouPalette.VIOLET.swatchTertiary else palette.swatchTertiary

    return if (darkTheme) {
        val primary = lerp(seedPrimary, Color.White, 0.42f)
        val secondary = lerp(seedSecondary, Color.White, 0.45f)
        val tertiary = lerp(seedTertiary, Color.White, 0.40f)
        val bg = lerp(Color(0xFF101014), seedPrimary, 0.04f)
        darkColorScheme(
            primary = primary,
            onPrimary = lerp(seedPrimary, Color.Black, 0.72f),
            primaryContainer = lerp(Color(0xFF1E1E24), seedPrimary, 0.36f),
            onPrimaryContainer = lerp(primary, Color.White, 0.75f),
            secondary = secondary,
            onSecondary = lerp(seedSecondary, Color.Black, 0.72f),
            secondaryContainer = lerp(Color(0xFF1E1E24), seedSecondary, 0.26f),
            onSecondaryContainer = lerp(secondary, Color.White, 0.72f),
            tertiary = tertiary,
            onTertiary = lerp(seedTertiary, Color.Black, 0.72f),
            tertiaryContainer = lerp(Color(0xFF1E1E24), seedTertiary, 0.28f),
            onTertiaryContainer = lerp(tertiary, Color.White, 0.72f),
            background = bg,
            onBackground = Color(0xFFECEBEF),
            surface = bg,
            onSurface = Color(0xFFECEBEF),
            surfaceVariant = lerp(Color(0xFF282830), seedPrimary, 0.08f),
            onSurfaceVariant = lerp(Color(0xFFC4C2CC), seedPrimary, 0.08f),
            surfaceContainerLowest = lerp(Color(0xFF0A0A0D), seedPrimary, 0.03f),
            surfaceContainerLow = lerp(Color(0xFF16161B), seedPrimary, 0.04f),
            surfaceContainer = lerp(Color(0xFF1C1C22), seedPrimary, 0.05f),
            surfaceContainerHigh = lerp(Color(0xFF25252D), seedPrimary, 0.06f),
            surfaceContainerHighest = lerp(Color(0xFF2F2F38), seedPrimary, 0.07f),
        )
    } else {
        val primary = lerp(seedPrimary, Color.Black, 0.14f)
        val secondary = lerp(seedSecondary, Color.Black, 0.16f)
        val tertiary = lerp(seedTertiary, Color.Black, 0.14f)
        val bg = lerp(Color(0xFFFAF9FC), seedPrimary, 0.03f)
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = lerp(Color.White, seedPrimary, 0.22f),
            onPrimaryContainer = lerp(seedPrimary, Color.Black, 0.62f),
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = lerp(Color.White, seedSecondary, 0.18f),
            onSecondaryContainer = lerp(seedSecondary, Color.Black, 0.58f),
            tertiary = tertiary,
            onTertiary = Color.White,
            tertiaryContainer = lerp(Color.White, seedTertiary, 0.20f),
            onTertiaryContainer = lerp(seedTertiary, Color.Black, 0.58f),
            background = bg,
            onBackground = Color(0xFF1A1920),
            surface = bg,
            onSurface = Color(0xFF1A1920),
            surfaceVariant = lerp(Color(0xFFECEAF0), seedPrimary, 0.07f),
            onSurfaceVariant = lerp(Color(0xFF4A4854), seedPrimary, 0.08f),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = lerp(Color(0xFFF6F5F9), seedPrimary, 0.03f),
            surfaceContainer = lerp(Color(0xFFF0EEF4), seedPrimary, 0.04f),
            surfaceContainerHigh = lerp(Color(0xFFE9E7EE), seedPrimary, 0.05f),
            surfaceContainerHighest = lerp(Color(0xFFE2DFE8), seedPrimary, 0.06f),
        )
    }
}

private fun ColorScheme.withPureBlackSurfaces(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0C0C0E),
    surfaceContainer = Color(0xFF141417),
    surfaceContainerHigh = Color(0xFF1E1E22),
    surfaceContainerHighest = Color(0xFF28282E),
)

@Composable
fun NeotuneTheme(
    themeStyle: ThemeStyle = ThemeStyle.LIQUID_GLASS,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    glassStyle: GlassStyle = GlassStyle.BALANCED,
    materialPalette: MaterialYouPalette = MaterialYouPalette.DYNAMIC,
    pureBlackDark: Boolean = true,
    hapticsEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current

    val colorScheme = when (themeStyle) {
        ThemeStyle.LIQUID_GLASS -> {
            if (darkTheme) buildLiquidGlassDarkScheme(pureBlackDark) else buildLiquidGlassLightScheme()
        }
        ThemeStyle.MATERIAL_YOU -> {
            val base = if (materialPalette == MaterialYouPalette.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                buildMaterialSeedScheme(materialPalette, darkTheme)
            }
            if (darkTheme && pureBlackDark) base.withPureBlackSurfaces() else base
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(themeStyle, darkTheme, pureBlackDark, colorScheme.background) {
            val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
            @Suppress("DEPRECATION")
            window.navigationBarColor = if (darkTheme && pureBlackDark && themeStyle != ThemeStyle.LIQUID_GLASS) {
                android.graphics.Color.BLACK
            } else {
                Color.Transparent.toArgb()
            }
            val wic = WindowCompat.getInsetsController(window, view)
            val isLightBg = colorScheme.background.luminance() > 0.5f
            wic.isAppearanceLightStatusBars = isLightBg
            wic.isAppearanceLightNavigationBars = isLightBg
        }
    }

    CompositionLocalProvider(
        LocalThemeStyle provides themeStyle,
        LocalGlassStyle provides glassStyle,
        LocalPureBlackDark provides (darkTheme && pureBlackDark),
        LocalIsLiquidGlassTheme provides (themeStyle == ThemeStyle.LIQUID_GLASS),
        LocalHapticsEnabled provides hapticsEnabled,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content,
        )
    }
}
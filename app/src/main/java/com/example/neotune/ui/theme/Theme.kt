package com.example.neotune.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat


private val DarkColorScheme = darkColorScheme(
    primary = Purple80,
    secondary = PurpleGrey80,
    tertiary = Pink80
)

private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40
)

@Composable
fun NeotuneTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    themeStyle: String = "material",
    amoledAccent: String = "purple",
    content: @Composable () -> Unit
) {
    val amoledPrimary = when (amoledAccent) {
        "green" -> Color(0xFFA5D6A7)
        "blue" -> Color(0xFF90CAF9)
        "coral" -> Color(0xFFF48FB1)
        "orange" -> Color(0xFFFFCC80)
        else -> Purple80
    }

    val amoledColorScheme = darkColorScheme(
        primary = amoledPrimary,
        onPrimary = Color(0xFF19151F),
        primaryContainer = lerp(Color(0xFF16141A), amoledPrimary, 0.25f),
        onPrimaryContainer = lerp(amoledPrimary, Color.White, 0.7f),
        secondary = amoledPrimary,
        secondaryContainer = lerp(Color.Black, amoledPrimary, 0.20f),
        onSecondaryContainer = amoledPrimary,
        tertiary = Pink80,
        background = Color.Black,
        surface = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color(0xFF101013),
        surfaceContainer = Color(0xFF18181C),
        surfaceContainerHigh = Color(0xFF222227),
        surfaceContainerHighest = Color(0xFF2C2C32),
        surfaceVariant = Color(0xFF222227),
        onBackground = Color.White,
        onSurface = Color.White,
        onSurfaceVariant = Color.LightGray
    )

    val colorScheme = when {
        themeStyle == "material" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        themeStyle == "amoled" -> amoledColorScheme
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(themeStyle, amoledAccent, darkTheme) {
            val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
            @Suppress("DEPRECATION")
            window.navigationBarColor = if (themeStyle == "amoled") {
                android.graphics.Color.BLACK
            } else {
                Color.Transparent.toArgb()
            }
            val wic = WindowCompat.getInsetsController(window, view)
            wic.isAppearanceLightStatusBars = colorScheme.background.luminance() > 0.5f
            wic.isAppearanceLightNavigationBars = (themeStyle != "amoled" && !darkTheme)
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
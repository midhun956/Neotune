/*
 * Ported from BitChord (com.music.bitchord.ui.components.FloatingBottomBar), GPL-3.0-or-later.
 */
package com.example.neotune.ui.components

import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val LocalDockClearance = staticCompositionLocalOf<State<Dp>> {
    mutableStateOf(0.dp)
}

@Immutable
data class BottomTab(
    val label: String,
    val icon: ImageVector,
)

internal val PILL_INSET = 4.dp
internal val NAV_BAR_GUTTER = 19.dp
internal val NAV_BAR_LIFT = 6.dp
private val GESTURE_BAR_FLOOR = 15.dp

internal val floatingBarInsets: WindowInsets
    @Composable get() = WindowInsets.navigationBars.union(WindowInsets(bottom = GESTURE_BAR_FLOOR))

internal val TAB_VERTICAL_PADDING = 6.5.dp
internal val TAB_ICON_LABEL_GAP = 1.dp
internal val TAB_ICON_SIZE = 28.dp

@Composable
internal fun tabLabelStyle(): TextStyle =
    MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.5.sp)

internal val GlassSpring = spring<Float>(dampingRatio = 0.72f, stiffness = 320f)

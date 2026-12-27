package com.example.neotune.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.neotune.ui.theme.LocalIsLiquidGlassTheme

private val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
private val DialogShape = RoundedCornerShape(28.dp)

@Composable
fun NeotuneDragHandle(modifier: Modifier = Modifier) {
    val isGlass = LocalIsLiquidGlassTheme.current
    val handleColor = if (isGlass) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
    }
    Box(
        modifier = modifier
            .padding(vertical = 12.dp)
            .width(38.dp)
            .height(4.dp)
            .clip(CircleShape)
            .background(handleColor),
    )
}

/**
 * Shared bottom sheet wrapper that renders frosted monochrome Liquid Glass when
 * Liquid Glass theme is active, and soft tonal Material You surfaces otherwise.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NeotuneBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    shape: Shape = SheetShape,
    contentWindowInsets: @Composable () -> WindowInsets = { BottomSheetDefaults.windowInsets },
    dragHandle: @Composable (() -> Unit)? = { NeotuneDragHandle() },
    content: @Composable ColumnScope.() -> Unit,
) {
    val isGlass = LocalIsLiquidGlassTheme.current
    val containerColor = if (isGlass) {
        glassSheetContainerColor()
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val scrimColor = if (isGlass) {
        Color.Black.copy(alpha = 0.48f)
    } else {
        BottomSheetDefaults.ScrimColor
    }
    val tonalElevation: Dp = if (isGlass) 0.dp else BottomSheetDefaults.Elevation

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = shape,
        containerColor = containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = tonalElevation,
        scrimColor = scrimColor,
        dragHandle = dragHandle,
        contentWindowInsets = contentWindowInsets,
        content = content,
    )
}

/**
 * Shared AlertDialog wrapper matching the active Liquid Glass or Material You theme.
 */
@Composable
fun NeotuneDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    shape: Shape = DialogShape,
    properties: DialogProperties = DialogProperties(),
) {
    val isGlass = LocalIsLiquidGlassTheme.current
    val containerColor = if (isGlass) {
        glassSheetContainerColor()
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val edgeModifier = if (isGlass) {
        modifier.border(GLASS_EDGE_WIDTH, glassEdgeColor(), shape)
    } else {
        modifier
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = edgeModifier,
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        shape = shape,
        containerColor = containerColor,
        iconContentColor = MaterialTheme.colorScheme.onSurface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        tonalElevation = if (isGlass) 0.dp else AlertDialogDefaults.TonalElevation,
        properties = properties,
    )
}

/**
 * Shared custom dialog container used by compact popovers such as audio output selection.
 */
@Composable
fun NeotuneCustomDialog(
    onDismissRequest: () -> Unit,
    shape: Shape = DialogShape,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = properties,
    ) {
        Box(
            modifier = Modifier.neotuneCardSurface(
                shape = shape,
                elevated = true,
            ),
        ) {
            content()
        }
    }
}

package com.example.neotune.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Minimalist custom glyphs for Liquid Glass Now Playing controls,
 * inspired by Mornye / Apple Music's clean geometric iconography.
 * Material You mode uses Material 3 Rounded icons with expressive squircle morphs.
 */
@Composable
fun GlassPlayGlyph(
    color: Color,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.28f, h * 0.16f)
            lineTo(w * 0.84f, h * 0.50f)
            lineTo(w * 0.28f, h * 0.84f)
            close()
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawPath(path = path, color = color)
    }
}

@Composable
fun GlassPauseGlyph(
    color: Color,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val barW = w * 0.21f
        val barH = h * 0.68f
        val top = (h - barH) / 2f
        val radius = CornerRadius(barW * 0.42f, barW * 0.42f)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.21f, top),
            size = Size(barW, barH),
            cornerRadius = radius,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.58f, top),
            size = Size(barW, barH),
            cornerRadius = radius,
        )
    }
}

@Composable
fun GlassSkipGlyph(
    forward: Boolean,
    color: Color,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        fun triangle(startX: Float, tipX: Float) = Path().apply {
            moveTo(startX, h * 0.26f)
            lineTo(tipX, h * 0.50f)
            lineTo(startX, h * 0.74f)
            close()
        }
        val stroke = Stroke(width = w * 0.055f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val (t1, t2) = if (forward) {
            triangle(w * 0.14f, w * 0.50f) to triangle(w * 0.50f, w * 0.86f)
        } else {
            triangle(w * 0.86f, w * 0.50f) to triangle(w * 0.50f, w * 0.14f)
        }
        drawPath(t1, color = color, style = stroke)
        drawPath(t1, color = color)
        drawPath(t2, color = color, style = stroke)
        drawPath(t2, color = color)
    }
}

@Composable
fun GlassLyricsGlyph(
    color: Color,
    filled: Boolean,
    size: Dp = 22.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeW = w * 0.085f
        val bubble = Path().apply {
            moveTo(w * 0.22f, h * 0.16f)
            lineTo(w * 0.78f, h * 0.16f)
            quadraticTo(w * 0.90f, h * 0.16f, w * 0.90f, h * 0.28f)
            lineTo(w * 0.90f, h * 0.62f)
            quadraticTo(w * 0.90f, h * 0.74f, w * 0.78f, h * 0.74f)
            lineTo(w * 0.42f, h * 0.74f)
            lineTo(w * 0.20f, h * 0.90f)
            lineTo(w * 0.24f, h * 0.74f)
            lineTo(w * 0.22f, h * 0.74f)
            quadraticTo(w * 0.10f, h * 0.74f, w * 0.10f, h * 0.62f)
            lineTo(w * 0.10f, h * 0.28f)
            quadraticTo(w * 0.10f, h * 0.16f, w * 0.22f, h * 0.16f)
            close()
        }
        if (filled) {
            drawPath(bubble, color = color)
            // Quote marks carved softly using dark cutout approximation isn't needed on translucent chips
        } else {
            drawPath(
                bubble,
                color = color,
                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            // Minimalist quote bars inside bubble
            drawLine(
                color = color,
                start = Offset(w * 0.28f, h * 0.37f),
                end = Offset(w * 0.72f, h * 0.37f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = color,
                start = Offset(w * 0.28f, h * 0.54f),
                end = Offset(w * 0.56f, h * 0.54f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun GlassQueueGlyph(
    color: Color,
    size: Dp = 22.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeW = w * 0.09f
        // Top mini dot + line, followed by two crisp horizontal bars (Apple/Mornye queue glyph)
        drawCircle(color = color, radius = w * 0.065f, center = Offset(w * 0.18f, h * 0.26f))
        drawLine(color, Offset(w * 0.34f, h * 0.26f), Offset(w * 0.86f, h * 0.26f), strokeW, StrokeCap.Round)
        drawCircle(color = color, radius = w * 0.065f, center = Offset(w * 0.18f, h * 0.50f))
        drawLine(color, Offset(w * 0.34f, h * 0.50f), Offset(w * 0.86f, h * 0.50f), strokeW, StrokeCap.Round)
        drawCircle(color = color, radius = w * 0.065f, center = Offset(w * 0.18f, h * 0.74f))
        drawLine(color, Offset(w * 0.34f, h * 0.74f), Offset(w * 0.68f, h * 0.74f), strokeW, StrokeCap.Round)
    }
}

@Composable
fun GlassMoreGlyph(
    color: Color,
    size: Dp = 22.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val r = w * 0.09f
        drawCircle(color = color, radius = r, center = Offset(w * 0.22f, h * 0.50f))
        drawCircle(color = color, radius = r, center = Offset(w * 0.50f, h * 0.50f))
        drawCircle(color = color, radius = r, center = Offset(w * 0.78f, h * 0.50f))
    }
}

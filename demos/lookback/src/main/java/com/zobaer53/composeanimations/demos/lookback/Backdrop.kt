package com.zobaer53.composeanimations.demos.lookback

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

private val Floor = Color(0xFFEFF8F3)
private const val ColorMillis = 350

/** A soft blob in layer 1, at a fraction of the screen, radius in dp. */
private class Blob(val x: Float, val y: Float, val radiusDp: Float)

private val Blobs = listOf(
    Blob(0.08f, 0.16f, 130f),
    Blob(0.96f, 0.40f, 150f),
    Blob(0.16f, 0.84f, 140f),
)

/** A sparkle (four-point star) or a dot in layer 2, at a fraction of the screen, size in dp. */
private class Speck(val x: Float, val y: Float, val sizeDp: Float, val star: Boolean)

private val Specks = listOf(
    Speck(0.10f, 0.30f, 7f, star = true),
    Speck(0.22f, 0.46f, 2.5f, star = false),
    Speck(0.86f, 0.24f, 9f, star = true),
    Speck(0.74f, 0.33f, 3f, star = false),
    Speck(0.92f, 0.58f, 6f, star = true),
    Speck(0.06f, 0.62f, 3f, star = false),
    Speck(0.14f, 0.72f, 8f, star = true),
    Speck(0.84f, 0.74f, 2.5f, star = false),
    Speck(0.62f, 0.20f, 2.5f, star = false),
    Speck(0.32f, 0.22f, 5f, star = true),
)

/**
 * The screen background: a vertical gradient plus two parallax layers. Layer 1 (soft blobs and a
 * halo behind Nori) shifts a little and layer 2 (sparkles and dots) shifts more, both opposite to
 * where she looks, so she reads as standing in front of them.
 *
 * Content is drawn once per palette; per frame only the layers' translation changes (read in
 * [graphicsLayer] from [shiftX] / [shiftY], each -1..1), so nothing is redrawn.
 *
 * @param halo Nori's head in this composable's coordinates, or [Offset.Unspecified] before layout.
 */
@Composable
internal fun Backdrop(
    style: LookStyle,
    shiftX: () -> Float,
    shiftY: () -> Float,
    halo: () -> Offset,
    modifier: Modifier = Modifier,
) {
    val wash = animateColorAsState(style.wash, tween(ColorMillis), label = "wash")
    val glow = animateColorAsState(style.glow, tween(ColorMillis), label = "glow")
    val star = animateColorAsState(style.palette.shade, tween(ColorMillis), label = "star")
    val dot = animateColorAsState(style.palette.main, tween(ColorMillis), label = "dot")

    Box(
        modifier.drawBehind {
            drawRect(Brush.verticalGradient(0f to wash.value, 0.55f to Color.White, 1f to Floor))
        },
    ) {
        Spacer(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    translationX = -shiftX() * 6.dp.toPx()
                    translationY = -shiftY() * 4.dp.toPx()
                }
                .drawBehind {
                    val color = glow.value
                    for (blob in Blobs) {
                        drawGlow(color, 0.55f, Offset(size.width * blob.x, size.height * blob.y), blob.radiusDp.dp.toPx())
                    }
                    val head = halo()
                    if (head.isSpecified) drawGlow(color, 0.9f, head, 190.dp.toPx())
                },
        )
        Spacer(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    translationX = -shiftX() * 14.dp.toPx()
                    translationY = -shiftY() * 9.dp.toPx()
                }
                .drawBehind {
                    for (speck in Specks) {
                        val at = Offset(size.width * speck.x, size.height * speck.y)
                        val s = speck.sizeDp.dp.toPx()
                        if (speck.star) drawSparkle(star.value.copy(alpha = 0.45f), at, s) else drawCircle(dot.value.copy(alpha = 0.6f), s, at)
                    }
                },
        )
    }
}

private fun DrawScope.drawGlow(color: Color, alpha: Float, center: Offset, radius: Float) {
    drawCircle(
        Brush.radialGradient(listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)), center = center, radius = radius),
        radius = radius,
        center = center,
    )
}

/** A four-point star of half-size [r], with concave sides. */
internal fun DrawScope.drawSparkle(color: Color, center: Offset, r: Float) {
    val waist = r * 0.22f
    val path = Path().apply {
        moveTo(center.x, center.y - r)
        quadraticTo(center.x + waist, center.y - waist, center.x + r, center.y)
        quadraticTo(center.x + waist, center.y + waist, center.x, center.y + r)
        quadraticTo(center.x - waist, center.y + waist, center.x - r, center.y)
        quadraticTo(center.x - waist, center.y - waist, center.x, center.y - r)
        close()
    }
    drawPath(path, color)
}

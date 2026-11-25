package com.zobaer53.composeanimations.demos.lookback

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.zobaer53.composeanimations.characters.nori.Nori
import com.zobaer53.composeanimations.characters.nori.NoriExpression
import kotlinx.coroutines.launch

/**
 * Four still Nori thumbnails as radio buttons (one per [LookStyle]), then the gyro toggle.
 * Long-pressing the toggle (or its "Recentre" accessibility action) calls [onRecentre].
 */
@Composable
internal fun PalettePicker(
    selected: Int,
    onSelect: (Int) -> Unit,
    gyroOn: Boolean,
    gyroAvailable: Boolean,
    onGyroChange: (Boolean) -> Unit,
    onRecentre: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LookStyle.All.forEachIndexed { index, style ->
                Thumbnail(style, selected = index == selected, onClick = { onSelect(index) })
            }
        }
        Spacer(Modifier.width(16.dp))
        Box(Modifier.size(1.dp, 28.dp).background(Muted.copy(alpha = 0.3f)))
        Spacer(Modifier.width(16.dp))
        GyroToggle(gyroOn, gyroAvailable, onGyroChange, onRecentre)
    }
}

@Composable
private fun Thumbnail(style: LookStyle, selected: Boolean, onClick: () -> Unit) {
    val emphasis = animateFloatAsState(
        if (selected) 1f else 0f,
        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
        label = "thumbnail",
    )
    Column(
        Modifier
            .selectable(
                selected = selected,
                interactionSource = null,
                indication = ripple(bounded = false, radius = 28.dp),
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics { contentDescription = style.label },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Nori(
                expression = NoriExpression.Curious,
                palette = style.palette,
                animated = false,
                modifier = Modifier
                    .size(35.dp, 44.dp)
                    .graphicsLayer {
                        // Unselected ones shrink and fade a little but keep some colour: the colour is the label.
                        val e = emphasis.value
                        val scale = 0.86f + 0.14f * e
                        scaleX = scale
                        scaleY = scale
                        alpha = 0.7f + 0.3f * e
                        colorFilter = if (e >= 0.999f) {
                            null
                        } else {
                            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.55f + 0.45f * e.coerceIn(0f, 1f)) })
                        }
                    },
            )
        }
        Spacer(Modifier.height(2.dp))
        Canvas(Modifier.size(4.dp)) {
            drawCircle(style.palette.shade, alpha = emphasis.value.coerceIn(0f, 1f))
        }
    }
}

@Composable
private fun GyroToggle(on: Boolean, available: Boolean, onChange: (Boolean) -> Unit, onRecentre: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    // A little wobble of the glyph confirms a recentre.
    val wobble = remember { Animatable(0f) }
    val recentre = {
        onRecentre()
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            wobble.snapTo(-18f)
            wobble.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = Spring.StiffnessMedium))
        }
        Unit
    }
    val fill = animateColorAsState(if (on) Ink else Color.White, tween(200), label = "gyroFill")
    val glyph = animateColorAsState(if (on) Color.White else Ink, tween(200), label = "gyroGlyph")
    val slash = animateFloatAsState(if (on) 0f else 1f, tween(200), label = "gyroSlash")

    Box(
        Modifier
            .size(48.dp)
            .combinedClickable(
                enabled = available,
                interactionSource = null,
                indication = ripple(bounded = false, radius = 24.dp),
                role = Role.Switch,
                onLongClickLabel = "Recentre",
                onLongClick = recentre,
                onClick = { onChange(!on) },
            )
            .semantics {
                contentDescription = "Follow phone tilt"
                toggleableState = ToggleableState(on)
                stateDescription = when {
                    !available -> "Not available on this device"
                    on -> "On"
                    else -> "Off"
                }
                if (available) {
                    customActions = listOf(CustomAccessibilityAction("Recentre") { recentre(); true })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            Modifier
                .size(44.dp)
                .graphicsLayer { alpha = if (available) 1f else 0.38f },
        ) {
            val radius = size.minDimension / 2
            drawCircle(fill.value, radius)
            val border = 1.5.dp.toPx()
            drawCircle(Ink, radius - border / 2, style = Stroke(border), alpha = slash.value)
            rotate(wobble.value) { drawGyroGlyph(glyph.value, fill.value, slash.value) }
        }
    }
}

/** A phone tilted 20 degrees with two motion arcs; [slash] 0..1 crosses it out. */
private fun DrawScope.drawGyroGlyph(color: Color, background: Color, slash: Float) {
    val c = center
    val stroke = 1.6.dp.toPx()
    val phone = Size(11.dp.toPx(), 18.dp.toPx())
    rotate(20f, c) {
        drawRoundRect(
            color,
            topLeft = Offset(c.x - phone.width / 2, c.y - phone.height / 2),
            size = phone,
            cornerRadius = CornerRadius(2.5.dp.toPx()),
            style = Stroke(stroke),
        )
        drawLine(
            color,
            Offset(c.x - 1.5.dp.toPx(), c.y + phone.height / 2 - 2.6.dp.toPx()),
            Offset(c.x + 1.5.dp.toPx(), c.y + phone.height / 2 - 2.6.dp.toPx()),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
    // Motion arcs, top right and bottom left.
    val arc = 15.dp.toPx()
    val arcSize = Size(arc * 2, arc * 2)
    val topLeft = Offset(c.x - arc, c.y - arc)
    drawArc(color, -70f, 40f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
    drawArc(color, 110f, 40f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
    if (slash > 0f) {
        val half = 12.dp.toPx() * slash
        val from = Offset(c.x - half, c.y - half)
        val to = Offset(c.x + half, c.y + half)
        // A gap in the background colour first, so the slash reads over the phone outline.
        drawLine(background, from, to, strokeWidth = stroke * 3, cap = StrokeCap.Round)
        drawLine(color, from, to, strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

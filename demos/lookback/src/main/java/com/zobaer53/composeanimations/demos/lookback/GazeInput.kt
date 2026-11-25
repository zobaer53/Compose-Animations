package com.zobaer53.composeanimations.demos.lookback

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Where Nori should look, as head targets in -1..1. A finger dragging on the stage always wins,
 * then the phone's tilt (if the toggle is on and there is a sensor), then straight ahead.
 *
 * Everything here is snapshot state that is read only from frame loops and Nori's lambdas, so
 * dragging and tilting never recompose.
 */
@Stable
internal class LookTarget(private val tilt: TiltState) {
    /** Mirrors the saveable toggle. */
    var gyroOn by mutableStateOf(true)
    var dragging by mutableStateOf(false)
    /** The finger relative to Nori's head, -1..1 each; only meaningful while [dragging]. */
    var drag by mutableStateOf(Offset.Zero)

    private val useTilt get() = gyroOn && tilt.available

    fun yaw(): Float = if (dragging) drag.x else if (useTilt) tilt.x else 0f
    fun pitch(): Float = if (dragging) drag.y else if (useTilt) tilt.y else 0f
    fun roll(): Float = if (!dragging && useTilt) tilt.roll else 0f
}

/**
 * The stage gesture. A tap on Nori's head (within 1.25 x [headRadius] of [headCenter], both in
 * this node's coordinates) boops; once the finger moves past touch slop she looks at it, wherever
 * it goes. It is absolute, not a drag delta: the finger is the point she looks at.
 *
 * [headCenter] and [headRadius] are read when a gesture starts, never in composition.
 */
internal fun Modifier.lookGesture(
    look: LookTarget,
    headCenter: () -> Offset,
    headRadius: () -> Float,
    onBoop: () -> Unit,
): Modifier = pointerInput(look) {
    awaitEachGesture {
        val down = awaitFirstDown()
        val center = headCenter()
        val reach = size.width * 0.42f
        val onHead = (down.position - center).getDistance() <= headRadius() * 1.25f
        var dragged = false
        // finally: if pointerInput restarts mid-drag, she must not stay stuck looking at the finger.
        try {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) {
                    if (!dragged && onHead && !change.isConsumed) {
                        change.consume()
                        onBoop()
                    }
                    break
                }
                if (!dragged && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                    dragged = true
                    look.dragging = true
                }
                if (dragged) {
                    val toFinger = (change.position - center) / reach
                    look.drag = Offset(toFinger.x.coerceIn(-1f, 1f), toFinger.y.coerceIn(-1f, 1f))
                    change.consume()
                }
            }
        } finally {
            look.dragging = false
        }
    }
}

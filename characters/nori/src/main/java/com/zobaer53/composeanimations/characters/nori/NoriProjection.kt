package com.zobaer53.composeanimations.characters.nori

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// The fake 3D. Head-local coordinates are Nori units relative to the skull centre: +x screen
// right, +y down, +z toward the viewer. Nothing here knows about pixels or colours.

/** Full head turn at yaw = ±1, in degrees. */
internal const val MaxYawDegrees = 28f
/** Full head tilt at pitch = ±1, in degrees. */
internal const val MaxPitchDegrees = 18f
/** Full head tip at roll = ±1, in degrees. */
internal const val MaxRollDegrees = 10f
/** The neck axis sits this many units behind the skull centre, so turning also shifts the head. */
private const val PivotBack = 6f
/** Rings (the beanie cuff) are seen from slightly above even when the head is level. */
private const val RingViewDegrees = 8f

internal const val DegreesToRadians = (PI / 180.0).toFloat()

/**
 * One head pose. [yaw] and [pitch] are in radians; positive yaw turns the face to screen-right,
 * positive pitch tips it down.
 */
internal class NoriPose(val yaw: Float, val pitch: Float) {
    val s = sin(yaw)
    val c = cos(yaw)
    val sp = sin(pitch)
    val cp = cos(pitch)

    /** sin of the angle rings are seen at: level rings are thin ellipses, tipped ones fatter. */
    val ringTilt = sin(pitch + RingViewDegrees * DegreesToRadians)

    /** Whole-head shift from turning about a neck that sits behind the skull centre. */
    val shift = Offset(PivotBack * s, 0.5f * PivotBack * sp)

    /** Screen position (units, relative to the skull centre, before [shift]) of a head point. */
    fun project(x: Float, y: Float, z: Float): Offset {
        val x1 = x * c + z * s
        val z1 = -x * s + z * c
        return Offset(x1, y * cp + z1 * sp)
    }

    /** Depth after turning but before tipping. */
    fun turnedDepth(x: Float, z: Float): Float = -x * s + z * c

    /** Depth toward the viewer after the full rotation; > 0 is in front of the skull centre. */
    fun depth(x: Float, y: Float, z: Float): Float = -y * sp + turnedDepth(x, z) * cp

    /** Horizontal foreshortening of a surface feature whose rest depth is [z]. */
    fun foreshortenX(x: Float, z: Float): Float = (turnedDepth(x, z) / z).coerceIn(0.3f, 1.12f)

    /** Vertical foreshortening of a surface feature. */
    fun foreshortenY(x: Float, y: Float, z: Float): Float {
        val z1 = turnedDepth(x, z)
        if (z1 <= 0.01f) return 0.7f
        return ((-y * sp + z1 * cp) / z1).coerceIn(0.7f, 1.08f)
    }

    /**
     * A point on a vertical cylinder of radius [r] around the neck axis, at [longitudeDegrees]
     * (0 = facing the viewer at rest) and height [y]. The turned longitude is clamped short of
     * the silhouette so features squeeze against the edge instead of wrapping behind it.
     */
    fun onCylinder(r: Float, longitudeDegrees: Float, y: Float): Offset {
        val a = ((longitudeDegrees + yaw / DegreesToRadians).coerceIn(-86f, 86f)) * DegreesToRadians
        val z1 = r * cos(a)
        return Offset(r * sin(a), y * cp + z1 * sp)
    }

    /** How much a cylinder point at [longitudeDegrees] faces the viewer, -1..1. */
    fun facing(longitudeDegrees: Float): Float = cos(longitudeDegrees * DegreesToRadians + yaw)

    /** Centre height of a horizontal ring at rest height [y]. Rings are yaw-invariant. */
    fun ringCentreY(y: Float): Float = y * cp

    /**
     * The point of a ring (rest height [y], radius [r]) at turned angle [angle] radians
     * (0 = nearest the viewer).
     */
    fun ringPoint(y: Float, r: Float, angle: Float): Offset =
        Offset(r * sin(angle), ringCentreY(y) + r * ringTilt * cos(angle))

    /**
     * Appends the ring's front arc as one cubic, from its left end to its right end, or the other
     * way when [leftToRight] is false. The path must already be at the start point.
     */
    fun ringFrontArc(path: Path, y: Float, r: Float, leftToRight: Boolean) {
        val yc = ringCentreY(y)
        val k = 4f / 3f * r * ringTilt
        if (leftToRight) {
            path.cubicTo(-r, yc + k, r, yc + k, r, yc)
        } else {
            path.cubicTo(r, yc + k, -r, yc + k, -r, yc)
        }
    }
}

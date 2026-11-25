package com.zobaer53.composeanimations.demos.lookback

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sqrt

/** Tilt (from the neutral pose) that turns Nori's head all the way. */
private const val MaxTilt = (30 * PI / 180).toFloat()
/** Twist (from the neutral pose) that tips Nori's head all the way. */
private const val MaxRollTilt = (40 * PI / 180).toFloat()

// Sign conventions, derived on paper; flip one here if a real tilt turns her the wrong way.
// Expected: swing the right edge away and she looks screen-left (at you); tip the top edge away
// and she looks down; twist the phone clockwise and her head tips anticlockwise (stays upright).
private const val YawSign = 1f
private const val PitchSign = 1f
private const val RollSign = 1f

/** Below this cosine (about 72 degrees off neutral, or face down) the neutral pose is reset. */
private const val LostCosine = 0.3f
/** Per event, how far the neutral pose drifts toward the current one: about 12 s at 50 Hz. */
private const val DriftPerEvent = 0.0015f
/** Low-pass time constants. Nori's own head spring is the second stage. */
private const val RotationTauSeconds = 0.06f
private const val GravityTauSeconds = 0.16f

/**
 * How the phone is tilted relative to the pose it was in when the neutral was last set, as targets
 * for Nori's head. Written by the sensor listener (on the main thread); read only in frame loops
 * and lambdas so that tilting never recomposes anything.
 */
@Stable
internal class TiltState {
    /** -1..1; positive = Nori should look toward screen-right. */
    var x by mutableFloatStateOf(0f)
        internal set
    /** -1..1; positive = look down. */
    var y by mutableFloatStateOf(0f)
        internal set
    /** -1..1; positive = tip the head clockwise. */
    var roll by mutableFloatStateOf(0f)
        internal set
    /** False when the device has no usable motion sensor. */
    var available by mutableStateOf(true)
        internal set

    /** Set by [recalibrate]; the listener's next event becomes the neutral pose. */
    internal var calibrationPending = true

    /** Makes the next sensor event the neutral pose, so the phone's current pose means "straight". */
    fun recalibrate() {
        calibrationPending = true
    }

    internal fun reset() {
        x = 0f
        y = 0f
        roll = 0f
    }
}

/**
 * Reads the game rotation vector (falling back to gravity, then the accelerometer) while the
 * screen is resumed and [enabled]. The neutral pose is reset on every resume, on enabling and on
 * rotation, and drifts slowly toward however the phone is being held.
 */
@Composable
internal fun rememberTiltState(enabled: Boolean): TiltState {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(SensorManager::class.java) }
    val source = remember(manager) { manager?.let(::pickTiltSource) }
    val state = remember(source) { TiltState().apply { available = source != null } }

    // Keyed on the configuration, which changes with a rotation, so the display is read again.
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    val rotation = remember(view, configuration) { view.display?.rotation ?: Surface.ROTATION_0 }
    val listener = remember(state, source) { source?.let { TiltListener(state, it.kind) } }

    LifecycleResumeEffect(enabled, source, rotation) {
        if (enabled && manager != null && source != null && listener != null) {
            listener.displayRotation = rotation
            listener.restart()
            state.recalibrate()
            manager.registerListener(listener, source.sensor, SensorManager.SENSOR_DELAY_GAME)
        } else {
            state.reset()
        }
        onPauseOrDispose {
            if (listener != null) manager?.unregisterListener(listener)
        }
    }
    return state
}

private enum class TiltKind { RotationVector, Gravity }

private class TiltSource(val sensor: Sensor, val kind: TiltKind)

private fun pickTiltSource(manager: SensorManager): TiltSource? {
    // The rotation vector also sees the phone swung like a door while upright, which gravity can't.
    manager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)?.let { return TiltSource(it, TiltKind.RotationVector) }
    manager.getDefaultSensor(Sensor.TYPE_GRAVITY)?.let { return TiltSource(it, TiltKind.Gravity) }
    manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { return TiltSource(it, TiltKind.Gravity) }
    return null
}

/** Turns sensor events into [TiltState] targets. All buffers are preallocated; events are frequent. */
private class TiltListener(private val state: TiltState, private val kind: TiltKind) : SensorEventListener {
    var displayRotation = Surface.ROTATION_0

    private val matrix = FloatArray(9)
    private val vector = FloatArray(4)
    private val vector3 = FloatArray(3)
    // Rotation vector: the screen normal and device-up at neutral, in world coordinates.
    private val normal0 = FloatArray(3)
    private val up0 = FloatArray(3)
    // Gravity: the normalised gravity vector at neutral, in device coordinates.
    private val gravity0 = FloatArray(3)
    private val gravity = FloatArray(3)
    // Scratch: the result of a remap to screen axes.
    private val screen = FloatArray(2)

    private var lastTimestamp = 0L

    fun restart() {
        lastTimestamp = 0L
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onSensorChanged(event: SensorEvent) {
        when (kind) {
            TiltKind.RotationVector -> onRotationVector(event)
            TiltKind.Gravity -> onGravity(event)
        }
    }

    private fun onRotationVector(event: SensorEvent) {
        // Some devices send five values, which getRotationMatrixFromVector rejects on old releases.
        if (event.values.size >= 4) {
            for (i in 0 until 4) vector[i] = event.values[i]
            SensorManager.getRotationMatrixFromVector(matrix, vector)
        } else {
            for (i in 0 until 3) vector3[i] = event.values[i]
            SensorManager.getRotationMatrixFromVector(matrix, vector3)
        }
        val r = matrix

        if (state.calibrationPending) {
            state.calibrationPending = false
            normal0[0] = r[2]; normal0[1] = r[5]; normal0[2] = r[8]
            up0[0] = r[1]; up0[1] = r[4]; up0[2] = r[7]
        }

        // Where the viewer sat at neutral, seen from the phone now (device axes: x right, y up,
        // z out of the screen).
        val vx = r[0] * normal0[0] + r[3] * normal0[1] + r[6] * normal0[2]
        val vy = r[1] * normal0[0] + r[4] * normal0[1] + r[7] * normal0[2]
        val vz = r[2] * normal0[0] + r[5] * normal0[1] + r[8] * normal0[2]
        // Which way was up at neutral, seen from the phone now.
        val wx = r[0] * up0[0] + r[3] * up0[1] + r[6] * up0[2]
        val wy = r[1] * up0[0] + r[4] * up0[1] + r[7] * up0[2]

        if (vz < LostCosine) {
            // Turned away or face down: start over from wherever the phone ends up.
            state.calibrationPending = true
            return
        }

        toScreen(vx, vy)
        val sx = screen[0]
        val sy = screen[1]
        toScreen(wx, wy)
        val ux = screen[0]
        val uy = screen[1]

        val yaw = YawSign * atan2(sx, vz) / MaxTilt
        val pitch = PitchSign * -atan2(sy, vz) / MaxTilt
        val roll = RollSign * atan2(ux, uy) / MaxRollTilt
        publish(event.timestamp, yaw, pitch, roll, RotationTauSeconds)

        // Let neutral creep toward the current pose: absorbs gyro drift and posture changes.
        drift(normal0, r[2], r[5], r[8])
        drift(up0, r[1], r[4], r[7])
    }

    private fun onGravity(event: SensorEvent) {
        val gx = event.values[0]
        val gy = event.values[1]
        val gz = event.values[2]
        val length = sqrt(gx * gx + gy * gy + gz * gz)
        if (length < 1e-3f) return
        toScreen(gx / length, gy / length)
        gravity[0] = screen[0]
        gravity[1] = screen[1]
        gravity[2] = gz / length

        if (state.calibrationPending) {
            state.calibrationPending = false
            gravity.copyInto(gravity0)
        }
        if (gravity[0] * gravity0[0] + gravity[1] * gravity0[1] + gravity[2] * gravity0[2] < LostCosine) {
            state.calibrationPending = true
            return
        }

        val tiltX = sideTilt(gravity) - sideTilt(gravity0)
        val tiltY = wrap(backTilt(gravity) - backTilt(gravity0))
        publish(event.timestamp, YawSign * tiltX / MaxTilt, PitchSign * tiltY / MaxTilt, 0f, GravityTauSeconds)

        drift(gravity0, gravity[0], gravity[1], gravity[2])
    }

    /** Low-passes the raw targets into [state], using the real time between events. */
    private fun publish(timestamp: Long, yaw: Float, pitch: Float, roll: Float, tau: Float) {
        val alpha = if (lastTimestamp == 0L) {
            1f
        } else {
            val dt = ((timestamp - lastTimestamp) / 1e9f).coerceIn(0f, 0.25f)
            1f - exp(-dt / tau)
        }
        lastTimestamp = timestamp
        state.x += (yaw.coerceIn(-1f, 1f) - state.x) * alpha
        state.y += (pitch.coerceIn(-1f, 1f) - state.y) * alpha
        state.roll += (roll.coerceIn(-1f, 1f) - state.roll) * alpha
    }

    /** Remaps device x/y into [screen] x/y (both y-up) for the current display rotation. */
    private fun toScreen(x: Float, y: Float) {
        when (displayRotation) {
            Surface.ROTATION_90 -> { screen[0] = -y; screen[1] = x }
            Surface.ROTATION_180 -> { screen[0] = -x; screen[1] = -y }
            Surface.ROTATION_270 -> { screen[0] = y; screen[1] = -x }
            else -> { screen[0] = x; screen[1] = y }
        }
    }

    private fun drift(neutral: FloatArray, x: Float, y: Float, z: Float) {
        val nx = neutral[0] + (x - neutral[0]) * DriftPerEvent
        val ny = neutral[1] + (y - neutral[1]) * DriftPerEvent
        val nz = neutral[2] + (z - neutral[2]) * DriftPerEvent
        val length = sqrt(nx * nx + ny * ny + nz * nz)
        if (length < 1e-6f) return
        neutral[0] = nx / length
        neutral[1] = ny / length
        neutral[2] = nz / length
    }
}

/** Sideways lean of a gravity vector (screen axes), in radians. */
private fun sideTilt(g: FloatArray) = atan2(g[0], hypot(g[1], g[2]))

/** Backward lean of a gravity vector (screen axes): 0 upright, PI / 2 flat on its back. */
private fun backTilt(g: FloatArray) = atan2(g[2], g[1])

private fun wrap(angle: Float): Float {
    val twoPi = (2 * PI).toFloat()
    var a = angle
    while (a > PI) a -= twoPi
    while (a < -PI) a += twoPi
    return a
}

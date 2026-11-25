package com.zobaer53.composeanimations.characters.nori

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Nori, a chibi kid in an oversized cat-ear beanie and a hoodie, drawn as a bust that turns its
 * head in pseudo-3D.
 *
 * Geometry is in "Nori units" (1 unit = 1% of canvas height). Nori draws centred and needs a width
 * of at least 0.8 x the height. The canvas has no semantics; hosts add their own.
 *
 * Nori owns the springs: the head follows the targets, the beanie ears, hair and drawstrings lag
 * behind it, and the eyes run ahead. Every animated value is read inside the draw block behind one
 * frame tick, so animating only redraws: no recomposition or relayout per frame.
 *
 * @param expression the face; morph it with [animateNoriExpressionAsState].
 * @param palette the outfit colours. A new palette crossfades inside Nori over 350 ms.
 * @param boops bump it to play the boop. The initial value never plays, so restoring a screen
 *   doesn't replay it. The boop is played entirely inside Nori; the host need not change
 *   [expression].
 * @param animated false draws one still frame with no coroutines (thumbnails, covers): the pose is
 *   read straight from the lambdas, with no springs, blink, breathing or loops.
 * @param yaw target head turn, -1 = screen-left .. 1 = screen-right.
 * @param pitch target head tilt, -1 = looking up .. 1 = looking down.
 * @param roll target head tip, -1 = anticlockwise .. 1 = clockwise.
 *
 * [yaw], [pitch] and [roll] are targets that Nori springs toward. They are only called from Nori's
 * frame loop or draw block, never in composition, so they may read snapshot state freely. Values
 * outside -1..1 are clamped.
 */
@Composable
fun Nori(
    expression: NoriExpression,
    palette: NoriPalette,
    modifier: Modifier = Modifier,
    boops: Int = 0,
    animated: Boolean = true,
    yaw: () -> Float = { 0f },
    pitch: () -> Float = { 0f },
    roll: () -> Float = { 0f },
) {
    if (animated) {
        AnimatedNori(expression, palette, modifier, boops, yaw, pitch, roll)
    } else {
        StillNori(expression, palette, modifier, yaw, pitch, roll)
    }
}

/** Centre of the head in a canvas of [canvasSize], head straight: (width / 2, height * 0.46). */
fun noriHead(canvasSize: Size): Offset = Offset(canvasSize.width / 2f, canvasSize.height * 0.46f)

/** Radius covering head and beanie, for hit-testing a boop: height * 0.27. */
fun noriHeadRadius(canvasSize: Size): Float = canvasSize.height * 0.27f

@Composable
private fun StillNori(
    expression: NoriExpression,
    palette: NoriPalette,
    modifier: Modifier,
    yaw: () -> Float,
    pitch: () -> Float,
    roll: () -> Float,
) {
    Canvas(modifier) {
        drawNori(
            palette = palette,
            face = expression,
            yaw = yaw().coerceIn(-1f, 1f) * MaxYawDegrees * DegreesToRadians,
            pitch = pitch().coerceIn(-1f, 1f) * MaxPitchDegrees * DegreesToRadians,
            rollDegrees = roll().coerceIn(-1f, 1f) * MaxRollDegrees,
            eyeLeadX = 0f,
            eyeLeadY = 0f,
            earLeftDegrees = 0f,
            earRightDegrees = 0f,
            earStretch = 0f,
            hairLag = 0f,
            stringDegrees = 0f,
            breath = 0f,
            blink = 0f,
            squash = 0f,
            burst = 0f,
        )
    }
}

@Composable
private fun AnimatedNori(
    expression: NoriExpression,
    palette: NoriPalette,
    modifier: Modifier,
    boops: Int,
    yaw: () -> Float,
    pitch: () -> Float,
    roll: () -> Float,
) {
    val currentYaw by rememberUpdatedState(yaw)
    val currentPitch by rememberUpdatedState(pitch)
    val currentRoll by rememberUpdatedState(roll)

    // Read only in the draw block, so a new face only redraws.
    val face = animateNoriExpressionAsState(expression)

    // Palette crossfade; a new palette mid-fade starts from the colours on screen.
    var paletteFrom by remember { mutableStateOf(palette) }
    var paletteTo by remember { mutableStateOf(palette) }
    val paletteProgress = remember { Animatable(1f) }
    LaunchedEffect(palette) {
        if (palette == paletteTo) return@LaunchedEffect
        paletteFrom = lerp(paletteFrom, paletteTo, paletteProgress.value)
        paletteTo = palette
        paletteProgress.snapTo(0f)
        paletteProgress.animateTo(1f, tween(durationMillis = 350, easing = LinearEasing))
    }

    // One loop integrates the whole rig, then bumps the tick the draw block reads.
    val rig = remember { NoriRig() }
    val tick = remember { mutableLongStateOf(0L) }
    LaunchedEffect(rig) {
        var last = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                val dt = ((now - last) / 1e9f).coerceIn(0f, 1f / 30f)
                last = now
                rig.step(dt, currentYaw(), currentPitch(), currentRoll())
                tick.longValue = now
            }
        }
    }

    // The boop: squash flat, spring back tall, happy face, ears flick apart, hearts.
    val squash = remember { Animatable(0f) }
    val joy = remember { Animatable(0f) }
    val burst = remember { Animatable(0f) }
    val initialBoops = remember { boops }
    LaunchedEffect(boops) {
        if (boops == initialBoops) return@LaunchedEffect
        rig.earLeft.v -= 4f
        rig.earRight.v += 4f
        launch {
            burst.snapTo(0f)
            burst.animateTo(1f, tween(durationMillis = 1_100, easing = LinearEasing))
            burst.snapTo(0f)
        }
        launch {
            joy.animateTo(1f, tween(durationMillis = 100))
            delay(900)
            joy.animateTo(0f, tween(durationMillis = 350))
        }
        squash.animateTo(-0.2f, tween(durationMillis = 90, easing = LinearOutSlowInEasing))
        squash.animateTo(0.1f, tween(durationMillis = 120))
        squash.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = Spring.StiffnessMedium))
    }

    Canvas(modifier) {
        tick.longValue
        val j = joy.value
        val drawnFace = if (j > 0f) lerp(face.value, NoriExpression.Delighted, j) else face.value
        val headYaw = rig.yaw.x
        val headPitch = rig.pitch.x
        drawNori(
            palette = lerp(paletteFrom, paletteTo, paletteProgress.value),
            face = drawnFace,
            yaw = headYaw * MaxYawDegrees * DegreesToRadians,
            pitch = headPitch * MaxPitchDegrees * DegreesToRadians,
            rollDegrees = rig.roll.x * MaxRollDegrees + SwayDegrees * sin(rig.swayPhase),
            eyeLeadX = ((rig.targetYaw - headYaw) * 1.5f).coerceIn(-1f, 1f),
            eyeLeadY = ((rig.targetPitch - headPitch) * 1.5f).coerceIn(-1f, 1f),
            earLeftDegrees = ((rig.earLeft.x - headYaw) * 38f).coerceIn(-22f, 22f),
            earRightDegrees = ((rig.earRight.x - headYaw) * 38f).coerceIn(-22f, 22f),
            earStretch = (rig.earStretch.x - headPitch) * 0.12f,
            hairLag = (rig.hair.x - headYaw) * 4f,
            stringDegrees = ((rig.strings.x - headYaw) * 30f).coerceIn(-28f, 28f),
            breath = sin(rig.breathPhase),
            blink = rig.blink,
            squash = squash.value,
            burst = burst.value,
        )
    }
}

/** A damped spring integrated by semi-implicit Euler. */
private class Follower {
    var x = 0f
    var v = 0f

    fun step(target: Float, k: Float, zeta: Float, dt: Float) {
        v += (k * (target - x) - 2f * zeta * sqrt(k) * v) * dt
        x += v * dt
    }

    fun snap(to: Float) {
        x = to
        v = 0f
    }
}

/**
 * Every moving part of Nori as plain floats. Only the frame loop writes it and only the draw block
 * reads it, behind the frame tick, so none of it needs to be snapshot state.
 */
private class NoriRig {
    val yaw = Follower()
    val pitch = Follower()
    val roll = Follower()
    val earLeft = Follower()
    val earRight = Follower()
    val earStretch = Follower()
    val hair = Follower()
    val strings = Follower()

    var targetYaw = 0f
    var targetPitch = 0f

    var breathPhase = 0f
    var swayPhase = 0f
    private var driftPhase = 0f

    var blink = 0f
    private var time = 0f
    private var blinkStart = -10f
    private var doubleBlink = false
    private var nextBlink = Random.nextFloat() * 3f + 2f
    private var nextTwitch = Random.nextFloat() * 5f + 4f
    private var started = false

    fun step(dt: Float, yawIn: Float, pitchIn: Float, rollIn: Float) {
        time += dt
        breathPhase = (breathPhase + dt * BreathSpeed) % TwoPi
        swayPhase = (swayPhase + dt * SwaySpeed) % TwoPi
        driftPhase = (driftPhase + dt * DriftSpeed) % TwoPi

        targetYaw = (yawIn.coerceIn(-1f, 1f) + DriftAmount * sin(driftPhase)).coerceIn(-1f, 1f)
        targetPitch = pitchIn.coerceIn(-1f, 1f)
        val targetRoll = rollIn.coerceIn(-1f, 1f)

        if (!started) {
            // Start already facing the target, so opening the screen doesn't swing the head.
            started = true
            yaw.snap(targetYaw)
            pitch.snap(targetPitch)
            roll.snap(targetRoll)
            earLeft.snap(targetYaw)
            earRight.snap(targetYaw)
            hair.snap(targetYaw)
            strings.snap(targetYaw)
            earStretch.snap(targetPitch)
        }

        yaw.step(targetYaw, HeadStiffness, HeadDamping, dt)
        pitch.step(targetPitch, HeadStiffness, HeadDamping, dt)
        roll.step(targetRoll, HeadStiffness, HeadDamping, dt)
        // Different stiffness on purpose, so the two ears fall out of sync.
        earLeft.step(yaw.x, 70f, 0.28f, dt)
        earRight.step(yaw.x, 82f, 0.28f, dt)
        earStretch.step(pitch.x, 70f, 0.3f, dt)
        hair.step(yaw.x, 130f, 0.45f, dt)
        strings.step(yaw.x, 38f, 0.18f, dt)

        // Blink every 2-5 s: 70 ms shut, 120 ms open, sometimes twice.
        if (time >= nextBlink) {
            blinkStart = time
            doubleBlink = Random.nextFloat() < 0.2f
            nextBlink = time + 2f + Random.nextFloat() * 3f
        }
        val sinceBlink = time - blinkStart
        blink = blinkShape(sinceBlink) + if (doubleBlink) blinkShape(sinceBlink - 0.26f) else 0f

        // An ear twitches now and then.
        if (time >= nextTwitch) {
            val kick = if (Random.nextBoolean()) 3f else -3f
            if (Random.nextBoolean()) earLeft.v += kick else earRight.v += kick
            nextTwitch = time + 4f + Random.nextFloat() * 5f
        }
    }

    private fun blinkShape(t: Float): Float = when {
        t < 0f -> 0f
        t < 0.07f -> t / 0.07f
        t < 0.19f -> 1f - (t - 0.07f) / 0.12f
        else -> 0f
    }
}

private const val TwoPi = 2f * PI.toFloat()
private const val HeadStiffness = 110f
private const val HeadDamping = 0.62f

/** Radians per second: about one slow breath every four seconds. */
private const val BreathSpeed = 1.6f
private const val SwaySpeed = 0.7f
private const val SwayDegrees = 1.2f
private const val DriftSpeed = 0.45f
private const val DriftAmount = 0.04f

@Preview(showBackground = true, widthDp = 420, heightDp = 220)
@Composable
private fun NoriPresetsPreview() {
    val faces = listOf(
        NoriExpression.Curious,
        NoriExpression.Attentive,
        NoriExpression.Delighted,
        NoriExpression.Proud,
        NoriExpression.Sleepy,
    )
    Column {
        Row {
            faces.forEach { Nori(it, NoriPalette.Rose, Modifier.size(80.dp, 100.dp), animated = false) }
        }
        Row {
            NoriPalette.All.forEach { Nori(NoriExpression.Curious, it, Modifier.size(80.dp, 100.dp), animated = false) }
        }
    }
}

@Preview(showBackground = true, widthDp = 560, heightDp = 120)
@Composable
private fun NoriPosesPreview() {
    val poses = listOf(-1f to 0f, -0.5f to 0f, 0f to 0f, 0.5f to 0f, 1f to 0f, 0f to -1f, 0f to 1f)
    Row {
        poses.forEach { (yaw, pitch) ->
            Nori(
                NoriExpression.Curious,
                NoriPalette.Lilac,
                Modifier.size(80.dp, 100.dp),
                animated = false,
                yaw = { yaw },
                pitch = { pitch },
            )
        }
    }
}

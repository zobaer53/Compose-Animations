package com.zobaer53.composeanimations.demos.lookback

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import com.zobaer53.composeanimations.characters.nori.Nori
import com.zobaer53.composeanimations.characters.nori.NoriExpression
import com.zobaer53.composeanimations.characters.nori.animateNoriExpressionAsState
import com.zobaer53.composeanimations.characters.nori.noriHead
import com.zobaer53.composeanimations.characters.nori.noriHeadRadius
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

internal val Ink = Color(0xFF2A2230)
internal val Muted = Color(0xFF8A7F8E)

/** Backdrop spring: critically damped and slower than Nori's head, so the backdrop lags. */
private const val BackdropStiffness = 60f
private val BackdropDamping = 2f * sqrt(BackdropStiffness)
/** Attentive turns on above this target strength (or while dragging) and off below the second. */
private const val AlertOn = 0.65f
private const val AlertOff = 0.45f
/** Target movement (since the last activity) that counts as activity. */
private const val ActivityStep = 0.04f
private const val SleepyAfterNanos = 12_000_000_000L
private const val ProudMillis = 1_200L

/** Things the frame loop should treat as activity although the target didn't move. */
private class Nudge {
    var pending = false
}

@Composable
internal fun LookBackScreen(modifier: Modifier = Modifier) {
    var styleIndex by rememberSaveable { mutableIntStateOf(0) }
    var gyroOn by rememberSaveable { mutableStateOf(true) }
    // Not saveable on purpose: restoring the screen must not replay the boop or the proud face.
    var boops by remember { mutableIntStateOf(0) }
    var paletteChanges by remember { mutableIntStateOf(0) }
    val style = LookStyle.All[styleIndex]
    val haptics = LocalHapticFeedback.current

    val tilt = rememberTiltState(enabled = gyroOn)
    val look = remember(tilt) { LookTarget(tilt) }
    SideEffect { look.gyroOn = gyroOn }
    val followsTilt = gyroOn && tilt.available

    val nudge = remember { Nudge() }
    val boop = {
        boops++
        nudge.pending = true
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
    }

    // Backdrop offset and mood, driven by one frame loop that reads the look target. Only the
    // mood flags are read in composition, and they are written only when they change.
    val bgX = remember { mutableFloatStateOf(0f) }
    val bgY = remember { mutableFloatStateOf(0f) }
    var alert by remember { mutableStateOf(false) }
    var sleepy by remember { mutableStateOf(false) }
    LaunchedEffect(look) {
        var vx = 0f
        var vy = 0f
        var last = 0L
        var lastActive = 0L
        var anchorYaw = 0f
        var anchorPitch = 0f
        while (true) {
            withFrameNanos { now ->
                if (last == 0L) {
                    last = now
                    lastActive = now
                }
                val dt = ((now - last) / 1e9f).coerceAtMost(1f / 30f)
                last = now
                val yaw = look.yaw().coerceIn(-1f, 1f)
                val pitch = look.pitch().coerceIn(-1f, 1f)

                vx += (BackdropStiffness * (yaw - bgX.floatValue) - BackdropDamping * vx) * dt
                vy += (BackdropStiffness * (pitch - bgY.floatValue) - BackdropDamping * vy) * dt
                bgX.floatValue += vx * dt
                bgY.floatValue += vy * dt

                val strength = max(abs(yaw), abs(pitch))
                val nowAlert = look.dragging || strength > (if (alert) AlertOff else AlertOn)
                if (nowAlert != alert) alert = nowAlert

                if (nudge.pending || look.dragging ||
                    abs(yaw - anchorYaw) > ActivityStep || abs(pitch - anchorPitch) > ActivityStep
                ) {
                    nudge.pending = false
                    lastActive = now
                    anchorYaw = yaw
                    anchorPitch = pitch
                }
                val nowSleepy = now - lastActive > SleepyAfterNanos
                if (nowSleepy != sleepy) sleepy = nowSleepy
            }
        }
    }

    var proud by remember { mutableStateOf(false) }
    LaunchedEffect(paletteChanges) {
        if (paletteChanges == 0) return@LaunchedEffect
        proud = true
        delay(ProudMillis)
        proud = false
    }
    val target = when {
        proud -> NoriExpression.Proud
        alert -> NoriExpression.Attentive
        sleepy -> NoriExpression.Sleepy
        else -> NoriExpression.Curious
    }
    val expression by animateNoriExpressionAsState(target)

    // Nori's head in root coordinates and the screen's origin, for the halo behind her.
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var headInRoot by remember { mutableStateOf(Offset.Unspecified) }

    Box(
        modifier
            .fillMaxSize()
            .background(Color.White)
            .onGloballyPositioned { rootOrigin = it.positionInRoot() },
    ) {
        Backdrop(
            style = style,
            shiftX = { bgX.floatValue },
            shiftY = { bgY.floatValue },
            halo = { if (headInRoot.isSpecified) headInRoot - rootOrigin else Offset.Unspecified },
            modifier = Modifier.matchParentSize(),
        )
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Box(Modifier.fillMaxWidth()) {
                Column(Modifier.align(Alignment.TopStart)) {
                    Text("Compose Animations", color = Muted, fontSize = 12.sp)
                    Text("Look back", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                val tint = animateColorAsState(lerp(style.palette.shade, Ink, 0.22f).copy(alpha = 0.78f), tween(350), label = "tint")
                Headline(tint, Modifier.align(Alignment.TopEnd))
            }

            // The stage: Nori centred, and the gesture that steers her and boops her.
            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                val density = LocalDensity.current
                val height = min(maxHeight.value, maxWidth.value / 0.8f).dp
                val width = height * 0.8f
                // Nori is centred, so her head is known from the constraints alone.
                val noriSize = with(density) { Size(width.toPx(), height.toPx()) }
                val stageSize = with(density) { Size(maxWidth.toPx(), maxHeight.toPx()) }
                val head = rememberUpdatedState(
                    Offset((stageSize.width - noriSize.width) / 2, (stageSize.height - noriSize.height) / 2) +
                        noriHead(noriSize),
                )
                val headRadius = rememberUpdatedState(noriHeadRadius(noriSize))
                Box(
                    Modifier
                        .matchParentSize()
                        .lookGesture(look, headCenter = { head.value }, headRadius = { headRadius.value }, onBoop = boop),
                )
                Nori(
                    expression = expression,
                    palette = style.palette,
                    boops = boops,
                    yaw = look::yaw,
                    pitch = look::pitch,
                    roll = look::roll,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(width, height)
                        .onGloballyPositioned { headInRoot = it.positionInRoot() + noriHead(it.size.toSize()) }
                        .semantics {
                            contentDescription = "Nori"
                            role = Role.Button
                            onClick(label = "Boop") {
                                boop()
                                true
                            }
                        },
                )
            }

            Text(
                if (followsTilt) "Tilt your phone and Nori follows · tap to boop" else "Drag and Nori follows · tap to boop",
                modifier = Modifier.fillMaxWidth(),
                color = Muted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            Spacer(Modifier.height(12.dp))
            PalettePicker(
                selected = styleIndex,
                onSelect = {
                    if (it != styleIndex) {
                        styleIndex = it
                        paletteChanges++
                        nudge.pending = true
                    }
                },
                gyroOn = gyroOn,
                gyroAvailable = tilt.available,
                onGyroChange = { gyroOn = it },
                onRecentre = tilt::recalibrate,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}

/**
 * "Wherever you go, Nori looks back." with fixed line breaks so it never reflows. Only this
 * composable reads [tint], so a palette change recomposes just the text.
 */
@Composable
private fun Headline(tint: State<Color>, modifier: Modifier = Modifier) {
    val text = buildAnnotatedString {
        append("Wherever\nyou go,\n")
        withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = tint.value)) {
            append("Nori looks\nback.")
        }
    }
    Text(
        text,
        modifier = modifier.semantics { heading() },
        color = Ink,
        fontFamily = FontFamily.Serif,
        fontSize = 30.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.5).sp,
        textAlign = TextAlign.End,
    )
}

@Preview(widthDp = 400, heightDp = 800)
@Composable
private fun LookBackScreenPreview() {
    MaterialTheme(colorScheme = lightColorScheme()) {
        LookBackScreen()
    }
}

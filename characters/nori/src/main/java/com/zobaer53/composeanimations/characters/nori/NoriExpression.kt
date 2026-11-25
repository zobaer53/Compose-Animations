package com.zobaer53.composeanimations.characters.nori

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Every number Nori's face and beanie ears are drawn from. Moods are presets of these numbers,
 * so switching mood morphs the face instead of swapping pictures.
 */
@Immutable
data class NoriExpression(
    /** 0 = eyes wide open, 1 = upper lids fully shut. */
    val lidCover: Float,
    /** > 0 inner brow ends raised (worried), < 0 lowered (determined). */
    val browTilt: Float,
    /** 0 = brows resting, 1 = raised high. */
    val browLift: Float,
    /** 1 = normal pupil size. */
    val pupilScale: Float,
    /** -1 = looking left, 1 = looking right, added on top of the head pose. */
    val gazeX: Float,
    /** -1 = looking up, 1 = looking down, added on top of the head pose. */
    val gazeY: Float,
    /** -1 = frown, 1 = smile. */
    val smile: Float,
    /** 0 = closed, 1 = round "o" mouth. */
    val mouthOpen: Float,
    /** 0 = normal eyes, 1 = closed "^ ^" happy eyes. */
    val happyEyes: Float,
    /** Cheek blush, 0..1. */
    val blush: Float,
    /** -1 = beanie ears flop outward, 0 = rest, 1 = straight up. */
    val earPerk: Float,
    /** 0..1 star highlight in the eyes. */
    val sparkle: Float,
) {
    companion object {
        /** The default idle face: open, a small smile. */
        val Curious = NoriExpression(
            lidCover = 0.06f, browTilt = 0f, browLift = 0.25f, pupilScale = 1f, gazeX = 0f, gazeY = 0f,
            smile = 0.35f, mouthOpen = 0f, happyEyes = 0f, blush = 0.45f, earPerk = 0f, sparkle = 0f,
        )
        /** Tracking hard: brows up, ears up, a little "o". */
        val Attentive = NoriExpression(
            lidCover = 0f, browTilt = 0f, browLift = 0.7f, pupilScale = 1.12f, gazeX = 0f, gazeY = 0f,
            smile = 0.15f, mouthOpen = 0.35f, happyEyes = 0f, blush = 0.35f, earPerk = 0.8f, sparkle = 0.3f,
        )
        /** The boop face. */
        val Delighted = NoriExpression(
            lidCover = 0f, browTilt = 0f, browLift = 0.5f, pupilScale = 1f, gazeX = 0f, gazeY = 0f,
            smile = 1f, mouthOpen = 0.25f, happyEyes = 1f, blush = 1f, earPerk = 1f, sparkle = 0f,
        )
        /** Showing off a new colour. */
        val Proud = NoriExpression(
            lidCover = 0.3f, browTilt = -0.3f, browLift = 0.2f, pupilScale = 1f, gazeX = 0f, gazeY = 0f,
            smile = 0.8f, mouthOpen = 0f, happyEyes = 0f, blush = 0.7f, earPerk = 0.4f, sparkle = 1f,
        )
        /** Left alone for a while. */
        val Sleepy = NoriExpression(
            lidCover = 0.55f, browTilt = 0.2f, browLift = 0f, pupilScale = 0.95f, gazeX = 0f, gazeY = 0.3f,
            smile = 0.1f, mouthOpen = 0f, happyEyes = 0f, blush = 0.3f, earPerk = -0.6f, sparkle = 0f,
        )
    }
}

fun lerp(start: NoriExpression, stop: NoriExpression, fraction: Float) = NoriExpression(
    lidCover = lerp(start.lidCover, stop.lidCover, fraction),
    browTilt = lerp(start.browTilt, stop.browTilt, fraction),
    browLift = lerp(start.browLift, stop.browLift, fraction),
    pupilScale = lerp(start.pupilScale, stop.pupilScale, fraction),
    gazeX = lerp(start.gazeX, stop.gazeX, fraction),
    gazeY = lerp(start.gazeY, stop.gazeY, fraction),
    smile = lerp(start.smile, stop.smile, fraction),
    mouthOpen = lerp(start.mouthOpen, stop.mouthOpen, fraction),
    happyEyes = lerp(start.happyEyes, stop.happyEyes, fraction),
    blush = lerp(start.blush, stop.blush, fraction),
    earPerk = lerp(start.earPerk, stop.earPerk, fraction),
    sparkle = lerp(start.sparkle, stop.sparkle, fraction),
)

private fun lerp(start: Float, stop: Float, fraction: Float) = start + (stop - start) * fraction

/**
 * Morphs toward [target]. A new target mid-morph starts from wherever the face currently is, so
 * the face never jumps.
 */
@Composable
fun animateNoriExpressionAsState(
    target: NoriExpression,
    animationSpec: AnimationSpec<Float> = tween(durationMillis = 400),
): State<NoriExpression> {
    var from by remember { mutableStateOf(target) }
    var to by remember { mutableStateOf(target) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(target) {
        if (target == to) return@LaunchedEffect
        from = lerp(from, to, progress.value)
        to = target
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec)
    }
    return remember { derivedStateOf { lerp(from, to, progress.value) } }
}

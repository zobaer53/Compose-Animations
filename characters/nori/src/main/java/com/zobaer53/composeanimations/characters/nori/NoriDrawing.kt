package com.zobaer53.composeanimations.characters.nori

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private val Outline = Color(0xFF3A2A33)
private val Skin = Color(0xFFFFE3CF)
private val SkinShade = Color(0xFFF6C9B0)
private val NoseLine = Color(0xFFE0A58C)
private val Hair = Color(0xFF7A4A32)
private val HairShade = Color(0xFF5E3826)
private val HairLight = Color(0xFFA36A48)
private val Brow = Color(0xFF4A2A1E)
private val Iris = Color(0xFF6B4A3A)
private val IrisDark = Color(0xFF3F2A22)
private val IrisLight = Color(0xFFB07A55)
private val Blush = Color(0xFFFF7E8F)
private val MouthInside = Color(0xFF6B1F2A)
private val Tongue = Color(0xFFFF7E8F)

// All geometry is in "Nori units": 1 unit = 1% of the canvas height. drawNori scales the canvas
// so that one drawing unit is one Nori unit, x = 0 is the centre line and y = 0 the top edge.

/** Skull centre height. Head geometry is relative to (0, HeadY). */
private const val HeadY = 46f
/** The head tips and squashes about the neck. */
private val Neck = Offset(0f, 72f)

// Beanie: a dome on a cuff. The cuff is the band between two horizontal rings.
private const val CuffTopY = -17f
private const val CuffTopR = 24.4f
private const val CuffBottomY = -10.5f
private const val CuffBottomR = 27f
/** How far the dome rises above the cuff's top ring. */
private const val DomeHeight = 14.5f

/** Cat ears: base points on the dome (± x), and the plane they face, turned outward. */
private const val EarX = 14f
private const val EarY = -26f
private const val EarZ = 4f
private const val EarOutwardDegrees = 18f

/**
 * Draws Nori centred horizontally in the canvas. Needs a canvas at least 0.8 x as wide as tall.
 *
 * @param yaw head turn in radians, positive = face toward screen-right.
 * @param pitch head tilt in radians, positive = looking down.
 * @param rollDegrees head tip, clockwise-positive, about the neck.
 * @param eyeLeadX how far the eyes run ahead of the head toward the target, -1..1.
 * @param earLeftDegrees extra swing of the left cat ear (negative = tip to the left).
 * @param earStretch extra ear height as a fraction (springy follow of pitch).
 * @param hairLag how far, in units, hair tips trail the head.
 * @param stringDegrees swing of the hoodie drawstrings.
 * @param breath the breathing cycle position, -1..1.
 * @param blink 0 = eyes open, 1 = mid-blink.
 * @param squash > 0 stretched tall, < 0 squashed flat (the boop).
 * @param burst progress of the boop hearts, 0..1; 0 draws nothing.
 */
internal fun DrawScope.drawNori(
    palette: NoriPalette,
    face: NoriExpression,
    yaw: Float,
    pitch: Float,
    rollDegrees: Float,
    eyeLeadX: Float,
    eyeLeadY: Float,
    earLeftDegrees: Float,
    earRightDegrees: Float,
    earStretch: Float,
    hairLag: Float,
    stringDegrees: Float,
    breath: Float,
    blink: Float,
    squash: Float,
    burst: Float,
) {
    val u = size.height / 100f
    if (u <= 0f) return
    val style = NoriStyle(
        // Silhouette outline with a 1 dp floor so thumbnails keep a readable edge; interior lines
        // get a thinner floor so small faces don't clog up.
        outline = max(0.8f, 1.dp.toPx() / u),
        line = max(0.8f, 0.6.dp.toPx() / u),
        detail = u >= 1.2.dp.toPx(),
    )
    val pose = NoriPose(yaw, pitch)
    withTransform({
        translate(left = center.x)
        scale(u, u, pivot = Offset.Zero)
    }) {
        drawBody(palette, pose, stringDegrees, breath, style)
        withTransform({
            rotate(rollDegrees, pivot = Neck)
            scale(1f - squash * 0.5f, 1f + squash, pivot = Neck)
            translate(left = pose.shift.x, top = HeadY + pose.shift.y)
        }) {
            drawHead(
                palette, face, pose, eyeLeadX, eyeLeadY, earLeftDegrees, earRightDegrees, earStretch,
                hairLag, blink, squash, style,
            )
        }
        if (burst > 0f && burst < 1f) {
            drawBoopBurst(Offset(pose.shift.x, HeadY - 14f), palette, burst, style)
        }
    }
}

private class NoriStyle(val outline: Float, val line: Float, val detail: Boolean)

// ---------------------------------------------------------------------------------------------
// Body: hood, neck, torso with collar, drawstrings. Doesn't rotate with the head.

private fun DrawScope.drawBody(palette: NoriPalette, pose: NoriPose, stringDegrees: Float, breath: Float, style: NoriStyle) {
    val outline = style.outline
    withTransform({
        translate(left = 1f * pose.s)
        scale(1f, 1f + 0.012f * breath, pivot = Offset(0f, 98f))
    }) {
        // The hood bunched up behind the neck peeks out on the side the head turns away from.
        val hood = Path().apply {
            val x = -3f * pose.s
            moveTo(x - 23f, 74f)
            cubicTo(x - 25f, 66f, x - 18f, 59f, x, 59f)
            cubicTo(x + 18f, 59f, x + 25f, 66f, x + 23f, 74f)
            cubicTo(x + 21f, 80f, x - 21f, 80f, x - 23f, 74f)
            close()
        }
        drawOutlined(hood, palette.shade, outline)

        val neck = Path().apply { addRect(Rect(-5.5f, 62f, 5.5f, 80f)) }
        drawOutlined(neck, SkinShade, outline)

        val torso = Path().apply {
            moveTo(-22f, 98f)
            quadraticTo(-27f, 98f, -27f, 93f)
            lineTo(-26f, 84f)
            cubicTo(-25.5f, 78f, -18f, 73.5f, -11f, 73f)
            cubicTo(-9f, 79.67f, 9f, 79.67f, 11f, 73f)
            cubicTo(18f, 73.5f, 25.5f, 78f, 26f, 84f)
            lineTo(27f, 93f)
            quadraticTo(27f, 98f, 22f, 98f)
            close()
        }
        drawOutlined(torso, palette.main, outline)

        // A soft fold where the arms meet the body.
        if (style.detail) {
            for (side in Sides) {
                val fold = Path().apply {
                    moveTo(side * 19f, 87f)
                    quadraticTo(side * 18.5f, 92f, side * 19.5f, 97f)
                }
                drawPath(fold, Outline, alpha = 0.3f, style = Stroke(width = style.line, cap = StrokeCap.Round))
            }
        }

        // Collar flaps cross at the front; the right one goes under.
        for (side in floatArrayOf(1f, -1f)) {
            val flap = Path().apply {
                moveTo(side * -11f, 73f)
                cubicTo(side * -10.5f, 79f, side * -6f, 83.5f, side * 1.5f, 85.2f)
                lineTo(side * 1.4f, 78.3f)
                lineTo(0f, 78f)
                cubicTo(side * -5f, 78f, side * -10f, 76.33f, side * -11f, 73f)
                close()
            }
            drawOutlined(flap, palette.shade, outline * 0.8f)
        }

        // Drawstrings hang from the flaps and swing a little behind the head.
        for (side in Sides) {
            val anchor = Offset(side * 4.2f, 81f)
            val swing = stringDegrees * (if (side < 0f) 1f else 0.85f) + side * 4f
            rotate(swing, pivot = anchor) {
                val tip = anchor + Offset(0f, 12f)
                drawLine(Outline, anchor, tip, strokeWidth = 1.6f + outline * 2f, cap = StrokeCap.Round)
                drawLine(palette.light, anchor, tip, strokeWidth = 1.6f, cap = StrokeCap.Round)
                drawCircle(Outline, radius = 1.5f + outline, center = tip)
                drawCircle(palette.accent, radius = 1.5f, center = tip)
            }
            drawCircle(Outline, radius = 1f, center = anchor)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Head, drawn back to front in head-local units (skull centre at the origin).

private fun DrawScope.drawHead(
    palette: NoriPalette,
    face: NoriExpression,
    pose: NoriPose,
    eyeLeadX: Float,
    eyeLeadY: Float,
    earLeftDegrees: Float,
    earRightDegrees: Float,
    earStretch: Float,
    hairLag: Float,
    blink: Float,
    squash: Float,
    style: NoriStyle,
) {
    val outline = style.outline

    // H1/H10 setup. An ear that has turned behind the dome is drawn first and the dome covers its
    // base; one in front is drawn after the dome. Between the two it crossfades, so the swap
    // never pops.
    val ears = Sides.map { side ->
        val base = pose.project(side * EarX, EarY, EarZ)
        val front = (pose.depth(side * EarX, EarY, EarZ) / 1.5f).coerceIn(0f, 1f)
        val perk = face.earPerk
        val rest = if (perk >= 0f) lerp(13.5f, 4f, perk) else lerp(13.5f, 38f, -perk)
        val swing = if (side < 0f) earLeftDegrees else earRightDegrees
        val facing = cos(pose.yaw + side * EarOutwardDegrees * DegreesToRadians)
        Ear(
            base = base,
            degrees = side * rest + swing,
            halfWidth = 7.2f * facing.coerceIn(0.5f, 1.1f),
            height = 15f * (1f + earStretch + 0.5f * squash),
            front = front,
        )
    }
    for (ear in ears) if (ear.front < 1f) drawEar(ear, palette, style, inFront = false)

    // H2: back hair, a sheet behind the skull, so it slides the other way.
    withTransform({ translate(left = -4f * pose.s, top = -4f * pose.sp) }) {
        drawOutlined(backHair(hairLag), HairShade, outline)
    }

    // H3: face. The far cheek pulls in and steepens, the chin slides toward the turn.
    val facePath = facePath(pose)
    drawOutlined(facePath, Skin, outline)

    // H4: blush, clipped to the face so the far one never leaks past the cheek.
    if (face.blush > 0.01f) {
        clipPath(facePath) {
            for (side in Sides) {
                val c = pose.project(side * 15.5f, 10.5f, 15f)
                val rx = 3.6f * pose.foreshortenX(side * 15.5f, 15f)
                drawOval(
                    Blush,
                    topLeft = Offset(c.x - rx, c.y - 2f),
                    size = Size(rx * 2f, 4f),
                    alpha = face.blush.coerceIn(0f, 1f) * 0.55f,
                )
            }
        }
    }

    // H5: eyes. They lead the head toward where it's going.
    val yawNorm = pose.yaw / (MaxYawDegrees * DegreesToRadians)
    val pitchNorm = pose.pitch / (MaxPitchDegrees * DegreesToRadians)
    val gazeX = (face.gazeX + 0.9f * eyeLeadX + 0.25f * yawNorm).coerceIn(-1f, 1f)
    val gazeY = (face.gazeY + 0.9f * eyeLeadY + 0.25f * pitchNorm).coerceIn(-1f, 1f)
    val faceRight = 25f - 4f * max(0f, pose.s)
    val faceLeft = -25f + 4f * max(0f, -pose.s)
    for (side in Sides) {
        val c = pose.project(side * 8.2f, 4.5f, 19.5f)
        val sx = pose.foreshortenX(side * 8.2f, 19.5f)
        val sy = pose.foreshortenY(side * 8.2f, 4.5f, 19.5f)
        val rx = 5f * sx
        val x = if (side > 0f) min(c.x, faceRight - 1.2f - rx) else max(c.x, faceLeft + 1.2f + rx)
        drawEye(
            Offset(x, c.y), rx, 6f * sy, sx, inner = -side, face, gazeX, gazeY, blink, style,
        )
    }

    // H6: nose and mouth. The nose sits furthest forward, so it moves most.
    if (style.detail) {
        val n = pose.project(0f, 9.5f, 24.5f)
        val nose = Path().apply {
            moveTo(n.x - 0.7f, n.y)
            quadraticTo(n.x, n.y + 0.7f, n.x + 0.7f, n.y)
        }
        drawPath(nose, NoseLine, style = Stroke(width = 0.9f, cap = StrokeCap.Round))
    }
    drawMouth(pose.project(0f, 14f, 21f), pose.foreshortenX(0f, 21f), face, style)

    // H7: side locks. The far one narrows to nothing, the near one slides onto the cheek.
    for (side in Sides) drawSideLock(pose, side, hairLag, style)

    // H8: fringe.
    drawFringe(pose, hairLag, style)

    // H11 (drawn here, before the beanie, so a beanie pulled low covers them): brows.
    for (side in Sides) {
        val x = side * 8.2f
        val c = pose.project(x, -3.6f - 1.8f * face.browLift, 20.5f)
        val half = 3.4f * pose.foreshortenX(x, 20.5f)
        // "inner" is toward the other brow.
        val innerY = c.y - face.browTilt * 1.4f
        val outerY = c.y + face.browTilt * 0.7f
        val brow = Path().apply {
            moveTo(c.x + side * half, outerY)
            quadraticTo(c.x, c.y - 0.9f, c.x - side * half, innerY)
        }
        drawPath(
            brow, Brow, alpha = 0.9f,
            style = Stroke(width = max(1.4f, style.line * 1.4f), cap = StrokeCap.Round),
        )
    }

    // H9: beanie dome, then the ears that are in front, then the cuff on top of both.
    drawDome(pose, palette, style)
    for (ear in ears) if (ear.front > 0f) drawEar(ear, palette, style, inFront = true)
    drawCuff(pose, palette, style)
}

// ---------------------------------------------------------------------------------------------
// Head parts.

private fun backHair(hairLag: Float): Path = Path().apply {
    // Bob ends: tufts hang lowest at the sides and tuck up behind the chin in the middle.
    fun lag(x: Float) = hairLag * (0.4f + 0.6f * abs(x) / 24f)
    moveTo(-22f, -19f)
    lineTo(22f, -19f)
    cubicTo(27f, -15f, 28f, 10f, 27.2f, 19f)
    val points = listOf(
        Offset(24f + lag(24f), 27.5f), Offset(19f, 22.5f),
        Offset(13f + lag(13f), 26f), Offset(7f, 20f),
        Offset(0f + lag(0f), 20.5f), Offset(-7f, 20f),
        Offset(-13f + lag(13f), 26f), Offset(-19f, 22.5f),
        Offset(-24f + lag(24f), 27.5f), Offset(-27.2f, 19f),
    )
    var from = Offset(27.2f, 19f)
    for ((i, to) in points.withIndex()) {
        if (i % 2 == 0) {
            // Down to a rounded tip.
            quadraticTo(from.x + (to.x - from.x) * 0.15f, to.y, to.x, to.y)
        } else {
            // Back up into the notch.
            quadraticTo(from.x + (to.x - from.x) * 0.55f, from.y - 0.5f, to.x, to.y)
        }
        from = to
    }
    cubicTo(-28f, 10f, -27f, -15f, -22f, -19f)
    close()
}

private fun facePath(pose: NoriPose): Path = Path().apply {
    val dx = 4.5f * pose.s
    val right = 25f - 4f * max(0f, pose.s)
    val left = -25f + 4f * max(0f, -pose.s)
    val chinY = 23.5f + 1.5f * pose.sp
    moveTo(left, 0f)
    cubicTo(left, 15f, -14f + dx, chinY, dx, chinY)
    cubicTo(14f + dx, chinY, right, 15f, right, 0f)
    cubicTo(right, -12.7f, 13.8f, -23f, 0f, -23f)
    cubicTo(-13.8f, -23f, left, -12.7f, left, 0f)
    close()
}

/**
 * One eye in the repo's style: white oval, big iris, pupil, two highlights, a lid that closes
 * from the top, a lash line when nearly shut, and "^" arcs for happy eyes.
 *
 * @param inner which way (±1) points toward the other eye.
 */
private fun DrawScope.drawEye(
    center: Offset,
    rx: Float,
    ry: Float,
    sx: Float,
    inner: Float,
    face: NoriExpression,
    gazeX: Float,
    gazeY: Float,
    blink: Float,
    style: NoriStyle,
) {
    val line = style.line
    val bounds = Rect(center.x - rx, center.y - ry, center.x + rx, center.y + ry)
    val open = (1f - face.happyEyes).coerceIn(0f, 1f)
    val lookUp = (-gazeY).coerceIn(0f, 1f)
    val cover = max(face.lidCover * (1f - lookUp * 0.8f), blink).coerceIn(0f, 1f)

    if (open > 0f) {
        val eye = Path().apply { addOval(bounds) }
        clipPath(eye) {
            drawRect(Color.White, topLeft = bounds.topLeft, size = bounds.size, alpha = open)
            val irisR = 3.9f * face.pupilScale
            val iris = center + Offset(gazeX * 1.8f * sx, gazeY * 1.6f)
            val irisRect = Rect(iris.x - irisR * sx, iris.y - irisR, iris.x + irisR * sx, iris.y + irisR)
            drawOval(
                Brush.verticalGradient(
                    0f to IrisDark, 0.45f to Iris, 1f to IrisLight,
                    startY = irisRect.top, endY = irisRect.bottom,
                ),
                topLeft = irisRect.topLeft, size = irisRect.size, alpha = open,
            )
            val pupilR = 2.4f * face.pupilScale
            drawOval(
                Outline,
                topLeft = Offset(iris.x - pupilR * sx, iris.y - pupilR),
                size = Size(pupilR * 2f * sx, pupilR * 2f),
                alpha = open,
            )
            drawCircle(Color.White, radius = 1.2f, center = iris + Offset(-1.3f * sx, -1.5f), alpha = open)
            drawCircle(Color.White, radius = 0.6f, center = iris + Offset(1.2f * sx, 1.4f), alpha = open)
            if (face.sparkle > 0.01f) {
                drawSparkle(iris + Offset(1.4f * sx, -1.7f), 1.9f, Color.White, open * face.sparkle.coerceIn(0f, 1f))
            }

            // Upper lid. Worried lids droop at the outer corner; looking up lifts them so the
            // pupils never hide under a half-shut lid.
            if (cover > 0.01f) {
                val edge = bounds.top + bounds.height * cover
                val tilt = face.browTilt * bounds.height * 0.25f * (1f - cover)
                val innerY = edge - tilt
                val outerY = edge + tilt
                val leftY = if (inner > 0f) outerY else innerY
                val rightY = if (inner > 0f) innerY else outerY
                val lid = Path().apply {
                    moveTo(bounds.left - 1f, bounds.top - 1f)
                    lineTo(bounds.right + 1f, bounds.top - 1f)
                    lineTo(bounds.right + 1f, rightY)
                    quadraticTo(center.x, (leftY + rightY) / 2f + 0.8f, bounds.left - 1f, leftY)
                    close()
                }
                drawPath(lid, Skin, alpha = open)
                val lidLine = Path().apply {
                    moveTo(bounds.left, leftY)
                    quadraticTo(center.x, (leftY + rightY) / 2f + 0.8f, bounds.right, rightY)
                }
                drawPath(
                    lidLine, Outline, alpha = open * (cover / 0.15f).coerceIn(0f, 1f),
                    style = Stroke(width = line * 1.6f, cap = StrokeCap.Round),
                )
            }
        }
        // A nearly shut eye swaps its outline for a lash line, so a blink reads as closed eyes
        // instead of an empty oval.
        val shut = ((cover - 0.75f) / 0.25f).coerceIn(0f, 1f)
        drawPath(eye, Outline, alpha = open * (1f - shut), style = Stroke(width = line * 1.1f))
        // The thick upper-lid arc while the eye is open.
        val arcAlpha = open * (1f - (cover / 0.3f)).coerceIn(0f, 1f)
        if (arcAlpha > 0f) {
            drawArc(
                Outline, startAngle = 196f, sweepAngle = 148f, useCenter = false,
                topLeft = bounds.topLeft, size = bounds.size, alpha = arcAlpha,
                style = Stroke(width = line * 1.6f, cap = StrokeCap.Round),
            )
            // A little flick at the outer corner.
            val outerX = if (inner > 0f) bounds.left else bounds.right
            val dir = -inner
            drawLine(
                Outline,
                Offset(outerX - dir * 0.3f, center.y - ry * 0.45f),
                Offset(outerX + dir * 1.2f * sx, center.y - ry * 0.75f),
                strokeWidth = line * 1.3f, cap = StrokeCap.Round, alpha = arcAlpha,
            )
        }
        if (shut > 0f) {
            val lash = Path().apply {
                moveTo(bounds.left, center.y + 0.6f)
                quadraticTo(center.x, center.y + ry * 0.75f, bounds.right, center.y + 0.6f)
            }
            drawPath(lash, Outline, alpha = open * shut, style = Stroke(width = line * 1.5f, cap = StrokeCap.Round))
        }
    }

    if (face.happyEyes > 0.01f) {
        val arc = Path().apply {
            moveTo(bounds.left + 0.3f, center.y + 1.6f)
            quadraticTo(center.x, center.y - ry * 1.1f, bounds.right - 0.3f, center.y + 1.6f)
        }
        drawPath(
            arc, Outline, alpha = face.happyEyes.coerceIn(0f, 1f),
            style = Stroke(width = line * 1.7f, cap = StrokeCap.Round),
        )
    }
}

private fun DrawScope.drawMouth(center: Offset, sx: Float, face: NoriExpression, style: NoriStyle) {
    val line = style.line
    // The boop grin: a small open "D" with a tongue, when smiling hard with the mouth open.
    val grin = ((face.smile - 0.6f) / 0.4f).coerceIn(0f, 1f) * (face.mouthOpen * 4f).coerceIn(0f, 1f)
    if (grin > 0.01f) {
        val w = 3.4f * sx
        val d = Path().apply {
            moveTo(center.x - w, center.y - 0.6f)
            quadraticTo(center.x, center.y + 0.1f, center.x + w, center.y - 0.6f)
            cubicTo(center.x + w, center.y + 4.6f * grin, center.x - w, center.y + 4.6f * grin, center.x - w, center.y - 0.6f)
            close()
        }
        drawPath(d, Outline, alpha = grin, style = Stroke(width = line * 1.6f, join = StrokeJoin.Round))
        drawPath(d, MouthInside, alpha = grin)
        clipPath(d) {
            drawOval(
                Tongue, alpha = grin,
                topLeft = Offset(center.x - 2.2f * sx, center.y + 1.3f * grin),
                size = Size(4.4f * sx, 3.2f),
            )
        }
    }

    // The round "o".
    val open = face.mouthOpen * (1f - grin)
    if (open > 0.01f) {
        val alpha = (open * 3f).coerceAtMost(1f)
        val o = Path().apply {
            addOval(Rect(center.x - 1.8f * open * sx - 0.3f, center.y - 2.3f * open + 0.4f, center.x + 1.8f * open * sx + 0.3f, center.y + 2.3f * open + 0.8f))
        }
        drawPath(o, Outline, alpha = alpha, style = Stroke(width = line * 1.4f))
        drawPath(o, MouthInside, alpha = alpha)
    }

    // The resting line fades out as either open mouth takes over.
    val lineAlpha = (1f - max(face.mouthOpen * (1f - grin), grin) * 4f).coerceIn(0f, 1f)
    if (lineAlpha > 0f) {
        val w = 3.2f * sx
        val smile = Path().apply {
            moveTo(center.x - w, center.y)
            quadraticTo(center.x, center.y + face.smile * 2.4f * 2f, center.x + w, center.y)
        }
        drawPath(smile, Outline, alpha = lineAlpha, style = Stroke(width = line * 1.3f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawSideLock(pose: NoriPose, side: Float, hairLag: Float, style: NoriStyle) {
    // On a cylinder of radius 25 at ±66° longitude.
    val lon = side * 66f
    val top = pose.onCylinder(25f, lon, -12f)
    val facing = pose.facing(lon)
    // Rest depth is 25 cos 66° ≈ 10.2.
    val w = 3.2f * (0.25f + 0.75f * (25f * facing) / 10.2f).coerceIn(0f, 1.3f)
    if (w < 0.15f) return
    // As a lock turns toward the viewer it slides onto the cheek; its outer edge stays on the
    // face silhouette, so it reads as side hair coming forward instead of leaving skin outside it.
    val faceEdge = 25.6f - 4f * max(0f, side * pose.s)
    val outerX = if (side > 0f) max(top.x + w, faceEdge) else min(top.x - w, -faceEdge)
    val tipRest = pose.project(side * 21f, 17f, 9f)
    val tip = Offset(tipRest.x + hairLag, tipRest.y)
    val o = side // outward
    val innerTop = Offset(top.x - o * w * 0.9f, top.y)
    val outerTop = Offset(outerX, top.y)
    val lock = Path().apply {
        moveTo(innerTop.x, innerTop.y)
        lineTo(outerTop.x, outerTop.y)
        cubicTo(outerTop.x + o * 0.8f, outerTop.y + 14f, tip.x + o * (abs(outerTop.x - tip.x) * 0.35f + w * 0.4f), tip.y - 7f, tip.x, tip.y)
        cubicTo(tip.x - o * w * 0.35f, tip.y - 8f, innerTop.x - o * w * 0.1f, innerTop.y + 12f, innerTop.x, innerTop.y)
        close()
    }
    drawOutlined(lock, Hair, style.outline)
}

private fun DrawScope.drawFringe(pose: NoriPose, hairLag: Float, style: NoriStyle) {
    val r = 24.5f
    // Five tufts, all swept the same way, with notches between them.
    val sweep = 4f + hairLag * 1.5f
    val tufts = floatArrayOf(-44f, -22f, 0f, 22f, 44f)
    val top = -12f
    val notchY = -5f
    fun tipY(i: Int) = if (i == 0 || i == 4) -0.6f else -1f
    fun p(lon: Float, y: Float) = pose.onCylinder(r, lon, y)
    val path = Path()
    val start = p(-58f, top)
    path.moveTo(start.x, start.y)
    // Along the top (hidden under the cuff), sampled so it follows the curve.
    for (lon in -40..58 step 18) {
        val q = p(lon.toFloat(), top)
        path.lineTo(q.x, q.y)
    }
    // Down the right side to the outer tuft, then zigzag back across the bottom.
    var fromLon = 58f
    var fromY = top
    for (i in tufts.indices.reversed()) {
        val tipLon = tufts[i] + sweep
        val ty = tipY(i)
        val c1 = p((fromLon + tipLon) / 2f + 2f, (fromY + ty) / 2f + 0.5f)
        val t = p(tipLon, ty)
        path.quadraticTo(c1.x, c1.y, t.x, t.y)
        val nextLon = if (i == 0) -58f else (tufts[i] + tufts[i - 1]) / 2f
        val nextY = if (i == 0) top else notchY
        val c2 = p((tipLon + nextLon) / 2f + 2.5f, (ty + nextY) / 2f + 1f)
        val n = p(nextLon, nextY)
        path.quadraticTo(c2.x, c2.y, n.x, n.y)
        fromLon = nextLon
        fromY = nextY
    }
    path.close()
    drawOutlined(path, Hair, style.outline)

    // Streaks of shine across two of the tufts.
    for (from in floatArrayOf(-42f, 28f)) {
        val streak = Path()
        val a = p(from, -5.6f)
        val m = p(from + 5f, -5.1f)
        val b = p(from + 10f, -5.6f)
        streak.moveTo(a.x, a.y)
        streak.quadraticTo(m.x * 2f - (a.x + b.x) / 2f, m.y * 2f - (a.y + b.y) / 2f, b.x, b.y)
        drawPath(streak, HairLight, alpha = 0.5f, style = Stroke(width = 1.1f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawDome(pose: NoriPose, palette: NoriPalette, style: NoriStyle) {
    val yc = pose.ringCentreY(CuffTopY)
    val r = CuffTopR + 0.6f
    val top = yc - DomeHeight
    val dome = Path().apply {
        moveTo(-r, yc)
        cubicTo(-r - 1.4f, yc - DomeHeight * 0.62f, -r * 0.62f, top, 0f, top)
        cubicTo(r * 0.62f, top, r + 1.4f, yc - DomeHeight * 0.62f, r, yc)
        pose.ringFrontArc(this, CuffTopY, r, leftToRight = false)
        close()
    }
    drawOutlined(dome, palette.main, style.outline)

    // A soft highlight on the upper left.
    val shine = Path().apply {
        moveTo(-r * 0.7f, yc - DomeHeight * 0.55f)
        quadraticTo(-r * 0.55f, top + 1.2f, -r * 0.2f, top + 1.6f)
    }
    drawPath(shine, Color.White, alpha = 0.35f, style = Stroke(width = 1.6f, cap = StrokeCap.Round))

    if (style.detail) {
        // Centre seam over the crown down to the cuff; it slides with the turn.
        val crown = pose.project(0f, CuffTopY - DomeHeight, 0f)
        val mid = pose.project(0f, CuffTopY - DomeHeight * 0.67f, r * 0.74f)
        val front = pose.ringPoint(CuffTopY, r, pose.yaw)
        val seam = Path().apply {
            moveTo(crown.x, crown.y)
            quadraticTo(mid.x * 2f - (crown.x + front.x) / 2f, mid.y * 2f - (crown.y + front.y) / 2f, front.x, front.y)
        }
        drawPath(seam, Outline, alpha = 0.22f, style = Stroke(width = style.line * 0.9f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawCuff(pose: NoriPose, palette: NoriPalette, style: NoriStyle) {
    val ycT = pose.ringCentreY(CuffTopY)
    val ycB = pose.ringCentreY(CuffBottomY)
    val rT = CuffTopR
    val rB = CuffBottomR
    val midY = (ycT + ycB) / 2f
    val cuff = Path().apply {
        moveTo(-rT, ycT)
        pose.ringFrontArc(this, CuffTopY, rT, leftToRight = true)
        quadraticTo(rB + 0.6f, midY, rB, ycB)
        pose.ringFrontArc(this, CuffBottomY, rB, leftToRight = false)
        quadraticTo(-rB - 0.6f, midY, -rT, ycT)
        close()
    }
    drawOutlined(cuff, palette.shade, style.outline)

    if (style.detail) {
        // Knit ribs slide around the cuff as the head turns: the strongest rotation cue.
        clipPath(cuff) {
            for (k in -10..9) {
                val a = (k * 18f + 9f) * DegreesToRadians + pose.yaw
                val facing = cos(a)
                if (facing <= 0.1f) continue
                val p0 = pose.ringPoint(CuffTopY, rT, a)
                val p1 = pose.ringPoint(CuffBottomY, rB, a)
                drawLine(
                    Outline,
                    p0 + (p1 - p0) * 0.14f,
                    p0 + (p1 - p0) * 0.86f,
                    strokeWidth = style.line * 0.8f,
                    cap = StrokeCap.Round,
                    alpha = 0.25f * facing,
                )
            }
        }
    }

    // Star pin on the cuff, right of centre; it hides as it turns away.
    val pinLon = 40f
    val facing = pose.facing(pinLon)
    val visible = ((facing - 0.15f) / 0.2f).coerceIn(0f, 1f)
    if (visible > 0f) {
        val a = pinLon * DegreesToRadians + pose.yaw
        val top = pose.ringPoint(CuffTopY, rT, a)
        val bottom = pose.ringPoint(CuffBottomY, rB, a)
        val c = (top + bottom) / 2f
        val star = starPath(c, 2.6f, sqrt(facing.coerceIn(0f, 1f)))
        if (style.detail) {
            drawPath(star, Outline, alpha = visible, style = Stroke(width = style.line * 1.6f, join = StrokeJoin.Round))
        }
        drawPath(star, palette.accent, alpha = visible)
    }
}

private class Ear(val base: Offset, val degrees: Float, val halfWidth: Float, val height: Float, val front: Float)

private fun earPath(w: Float, h: Float, baseY: Float, closed: Boolean): Path = Path().apply {
    moveTo(-w, baseY)
    quadraticTo(-w * 0.78f, -h * 0.5f, -w * 0.2f, -h * 0.93f)
    quadraticTo(0f, -h * 1.08f, w * 0.2f, -h * 0.93f)
    quadraticTo(w * 0.78f, -h * 0.5f, w, baseY)
    if (closed) close()
}

/**
 * A beanie cat ear. Behind the dome it gets a full outline and the dome covers its base. In front
 * only its two sides are stroked, so its base melts into the dome; it fades in by [Ear.front].
 */
private fun DrawScope.drawEar(ear: Ear, palette: NoriPalette, style: NoriStyle, inFront: Boolean) {
    val w = ear.halfWidth
    val h = ear.height
    val body = earPath(w, h, 2.5f, closed = true)
    val inner = earPath(w * 0.55f, h * 0.66f, 0f, closed = true)
    val draw: DrawScope.() -> Unit = {
        withTransform({
            translate(ear.base.x, ear.base.y)
            rotate(ear.degrees, pivot = Offset.Zero)
        }) {
            if (inFront) {
                drawPath(
                    earPath(w, h, 2.5f, closed = false), Outline,
                    style = Stroke(width = style.outline * 2f, join = StrokeJoin.Round, cap = StrokeCap.Round),
                )
                drawPath(body, palette.main)
            } else {
                drawOutlined(body, palette.main, style.outline)
            }
            withTransform({ translate(top = -1.2f) }) { drawPath(inner, palette.light) }
        }
    }
    if (inFront && ear.front < 1f) {
        // Fade the whole ear as one layer, so its outline doesn't show through its own fill.
        val reach = h * 1.3f + w + 4f
        val bounds = Rect(ear.base.x - reach, ear.base.y - reach, ear.base.x + reach, ear.base.y + reach)
        val canvas = drawContext.canvas
        canvas.saveLayer(bounds, Paint().apply { alpha = ear.front })
        draw()
        canvas.restore()
    } else {
        draw()
    }
}

// ---------------------------------------------------------------------------------------------
// The boop: hearts and sparkles thrown up around the beanie.

private fun DrawScope.drawBoopBurst(origin: Offset, palette: NoriPalette, burst: Float, style: NoriStyle) {
    val travel = 1f - (1f - burst) * (1f - burst)
    val alpha = (1f - burst * burst).coerceIn(0f, 1f)
    val pop = (burst / 0.15f).coerceIn(0f, 1f)
    // Overshoots a little as it pops in.
    val grow = pop * (1f + 0.25f * sin(pop * PI.toFloat()))
    for (i in 0 until 9) {
        val angle = (-160f + i * 17.5f) * DegreesToRadians
        val rise = 10f + (i * 7 % 9)
        val startAt = origin + Offset(cos(angle) * 31f, sin(angle) * 22f)
        val wobble = sin(burst * 7f + i * 1.7f) * 2.2f * burst
        val p = startAt + Offset(wobble, -rise * travel)
        if (i % 2 == 0) {
            val color = if (i % 4 == 0) Blush else palette.main
            val heart = heartPath(p, 3.2f * grow)
            drawPath(heart, Outline, alpha = alpha, style = Stroke(width = style.line * 1.4f, join = StrokeJoin.Round))
            drawPath(heart, color, alpha = alpha)
        } else {
            drawSparkle(p, 2.6f * grow * (1f - burst * 0.3f), palette.accent, alpha)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Shared helpers.

private val Sides = floatArrayOf(-1f, 1f).toList()

private fun DrawScope.drawOutlined(path: Path, fill: Color, outline: Float) {
    drawPath(path, Outline, style = Stroke(width = outline * 2f, join = StrokeJoin.Round))
    drawPath(path, fill)
}

private fun DrawScope.drawSparkle(c: Offset, r: Float, color: Color, alpha: Float) {
    val star = Path().apply {
        moveTo(c.x, c.y - r)
        quadraticTo(c.x, c.y, c.x + r, c.y)
        quadraticTo(c.x, c.y, c.x, c.y + r)
        quadraticTo(c.x, c.y, c.x - r, c.y)
        quadraticTo(c.x, c.y, c.x, c.y - r)
        close()
    }
    drawPath(star, color, alpha = alpha)
}

private fun heartPath(c: Offset, s: Float): Path = Path().apply {
    moveTo(c.x, c.y + s * 0.9f)
    cubicTo(c.x - s * 1.7f, c.y - s * 0.1f, c.x - s * 0.7f, c.y - s * 1.35f, c.x, c.y - s * 0.45f)
    cubicTo(c.x + s * 0.7f, c.y - s * 1.35f, c.x + s * 1.7f, c.y - s * 0.1f, c.x, c.y + s * 0.9f)
    close()
}

/** A five-point star, squeezed horizontally by [squeeze] as it turns away. */
private fun starPath(c: Offset, r: Float, squeeze: Float): Path = Path().apply {
    for (i in 0 until 10) {
        val radius = if (i % 2 == 0) r else r * 0.45f
        val a = (-90f + i * 36f) * DegreesToRadians
        val x = c.x + cos(a) * radius * squeeze
        val y = c.y + sin(a) * radius
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

private fun lerp(start: Float, stop: Float, fraction: Float) = start + (stop - start) * fraction

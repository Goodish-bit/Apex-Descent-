package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.domain.CourseCatalog
import com.example.domain.PhysicsSnapshot
import com.example.domain.RiderGear
import com.example.ui.theme.InkCharcoal
import com.example.ui.theme.NewsprintCream
import com.example.ui.theme.RaceVermilion
import kotlin.math.sin

/**
 * First-person articulated downhill mountain bike cockpit layered over the 3D GL trail.
 * Reacts in real time to steering angle, fork compression, braking dive, speed blur, and customized rider gloves/jersey.
 */
@Composable
fun BikeCockpitOverlay(
    snapshot: PhysicsSnapshot,
    riderGear: RiderGear,
    framePaintId: String,
    forkLevel: Int,
    modifier: Modifier = Modifier
) {
    val gloveSwatch = CourseCatalog.glovesById(riderGear.glovesColorId).color
    val jerseySwatch = CourseCatalog.jerseyById(riderGear.jerseyColorId).color
    val paintSwatch = CourseCatalog.paintById(framePaintId).color
    val stanchionColor = if (forkLevel >= 3) Color(0xFFD8A83B) else Color(0xFF282625) // Gold Kashima at level 3+!

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Speed edge streaks above 42 km/h
        if (snapshot.speedKmh > 42f && !snapshot.isRecovering) {
            val intensity = ((snapshot.speedKmh - 42f) / 36f).coerceIn(0f, 1f)
            val phase = (snapshot.distanceMeters * 0.7f)
            for (i in 0 until 10) {
                val frac = ((i * 0.137f + sin(phase + i).toFloat() * 0.04f) % 1f + 1f) % 1f
                val sideLeft = i % 2 == 0
                val x0 = if (sideLeft) 0f else w
                val x1 = if (sideLeft) w * 0.14f * intensity else w - w * 0.14f * intensity
                val y = h * (0.12f + frac * 0.76f)
                drawLine(
                    color = NewsprintCream.copy(alpha = 0.22f * intensity),
                    start = Offset(x0, y),
                    end = Offset(x1, y + (y - h * 0.5f) * 0.12f),
                    strokeWidth = 2.2f
                )
            }
        }

        // Dust / mud vignette when skidding
        if (snapshot.skidIntensity > 0.2f) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color(0x66402F1D).copy(alpha = snapshot.skidIntensity * 0.45f)),
                    center = Offset(w * 0.5f, h * 0.42f),
                    radius = w * 0.75f
                )
            )
        }

        // Suspension & steering transforms
        val cx = w * 0.5f
        val baseBarY = h * 0.905f + snapshot.forkCompression * (h * 0.055f) +
            (if (snapshot.isPedaling) sin(snapshot.elapsedMs * 0.016f) * 6f else 0f)
        val barRotDeg = snapshot.steerAngle * 15f + snapshot.rollAngle * 14f
        val tireShiftX = snapshot.steerAngle * (w * 0.045f)

        // Knobby spinning front tire peeking ahead of handlebars
        val tireW = (w * 0.036f).coerceIn(22f, 44f)
        val tireH = h * 0.26f
        val tireTop = baseBarY - tireH * 0.96f
        val tireX = cx + tireShiftX
        drawRoundRect(
            color = Color(0xFF1A1816),
            topLeft = Offset(tireX - tireW * 0.5f, tireTop),
            size = Size(tireW, tireH),
            cornerRadius = CornerRadius(tireW * 0.45f, tireW * 0.45f)
        )
        // Animated knobs
        val treadOffset = ((snapshot.wheelRotation * 18f) % 24f)
        var ty = tireTop + treadOffset
        while (ty < baseBarY) {
            drawRect(
                color = Color(0xFF2D2926),
                topLeft = Offset(tireX - tireW * 0.46f, ty),
                size = Size(tireW * 0.30f, 8f)
            )
            drawRect(
                color = Color(0xFF2D2926),
                topLeft = Offset(tireX + tireW * 0.16f, ty + 6f),
                size = Size(tireW * 0.30f, 8f)
            )
            ty += 22f
        }

        // Subtle crown / mudguard fender painted in bike frame color
        drawRoundRect(
            color = paintSwatch,
            topLeft = Offset(tireX - tireW * 0.95f, baseBarY - h * 0.048f),
            size = Size(tireW * 1.9f, 14f),
            cornerRadius = CornerRadius(6f, 6f)
        )

        rotate(degrees = barRotDeg, pivot = Offset(cx, baseBarY)) {
            val barHalfW = (w * 0.30f).coerceIn(190f, 380f)
            val gripW = (barHalfW * 0.24f)

            // Braided brake cables sweeping cleanly over stem
            val leftCable = Path().apply {
                moveTo(cx - barHalfW * 0.58f, baseBarY - 6f)
                cubicTo(cx - barHalfW * 0.32f, baseBarY - h * 0.14f, cx - 22f, baseBarY - h * 0.10f, cx - 10f, baseBarY + 28f)
            }
            val rightCable = Path().apply {
                moveTo(cx + barHalfW * 0.58f, baseBarY - 6f)
                cubicTo(cx + barHalfW * 0.26f, baseBarY - h * 0.12f, cx + 18f, baseBarY - h * 0.08f, cx + 12f, baseBarY + 28f)
            }
            drawPath(leftCable, color = Color(0xFF171514), style = Stroke(width = 4.2f, cap = StrokeCap.Round))
            drawPath(rightCable, color = Color(0xFF171514), style = Stroke(width = 4.2f, cap = StrokeCap.Round))

            // Dual-crown fork top caps & stanchions
            for (side in listOf(-1f, 1f)) {
                val fx = cx + side * (tireW * 1.55f)
                drawRoundRect(
                    color = Color(0xFF1B1918),
                    topLeft = Offset(fx - 16f, baseBarY - 12f),
                    size = Size(32f, 64f),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawCircle(color = stanchionColor, radius = 12f, center = Offset(fx, baseBarY + 6f))
                drawCircle(color = RaceVermilion, radius = 4f, center = Offset(fx, baseBarY + 6f))
            }

            // Handlebar riser tube
            val barPath = Path().apply {
                moveTo(cx - barHalfW, baseBarY + 8f)
                lineTo(cx - barHalfW * 0.48f, baseBarY - 10f)
                lineTo(cx - 42f, baseBarY - 4f)
                lineTo(cx + 42f, baseBarY - 4f)
                lineTo(cx + barHalfW * 0.48f, baseBarY - 10f)
                lineTo(cx + barHalfW, baseBarY + 8f)
            }
            drawPath(barPath, color = Color(0xFF1F1D1B), style = Stroke(width = 22f, cap = StrokeCap.Round))
            drawPath(barPath, color = Color(0xFF47423E), style = Stroke(width = 6f, cap = StrokeCap.Round))

            // Center CNC stem clamp
            drawRoundRect(
                color = InkCharcoal,
                topLeft = Offset(cx - 28f, baseBarY - 22f),
                size = Size(56f, 38f),
                cornerRadius = CornerRadius(8f, 8f)
            )
            drawRect(color = paintSwatch, topLeft = Offset(cx - 18f, baseBarY - 12f), size = Size(36f, 6f))

            // Brake levers (pull inward slightly when braking)
            val leverPull = if (snapshot.isBraking) 10f else 0f
            drawLine(
                color = Color(0xFF8C8680),
                start = Offset(cx - barHalfW * 0.62f, baseBarY - 6f),
                end = Offset(cx - barHalfW * 0.80f, baseBarY - 26f + leverPull),
                strokeWidth = 7f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFF8C8680),
                start = Offset(cx + barHalfW * 0.62f, baseBarY - 6f),
                end = Offset(cx + barHalfW * 0.80f, baseBarY - 26f + leverPull),
                strokeWidth = 7f,
                cap = StrokeCap.Round
            )

            // Left & right gloved hands + jersey forearms
            for (side in listOf(-1f, 1f)) {
                val gx = cx + side * (barHalfW - gripW * 0.42f)
                val gy = baseBarY + 6f
                // Forearm sleeve
                val armPath = Path().apply {
                    moveTo(gx - side * 26f, gy + 16f)
                    lineTo(gx + side * 22f, gy + 8f)
                    lineTo(gx + side * 88f, h + 40f)
                    lineTo(gx + side * 12f, h + 40f)
                    close()
                }
                drawPath(armPath, color = jerseySwatch)
                // Glove knuckle pad
                drawRoundRect(
                    color = gloveSwatch,
                    topLeft = Offset(gx - 30f, gy - 20f),
                    size = Size(60f, 38f),
                    cornerRadius = CornerRadius(14f, 14f)
                )
                drawRoundRect(
                    color = InkCharcoal.copy(alpha = 0.72f),
                    topLeft = Offset(gx - 22f, gy - 8f),
                    size = Size(44f, 10f),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
        }
    }
}

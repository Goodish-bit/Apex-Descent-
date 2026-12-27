package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.domain.BikeSlot
import com.example.domain.BikeUpgrades
import com.example.domain.CourseCatalog
import com.example.ui.theme.InkCharcoal
import com.example.ui.theme.NewsprintCream
import com.example.ui.theme.RaceVermilion
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun BikeSideViewCanvas(
    framePaintId: String,
    upgrades: BikeUpgrades,
    selectedSlot: BikeSlot,
    onSelectSlot: (BikeSlot) -> Unit,
    modifier: Modifier = Modifier
) {
    val frameColor = CourseCatalog.paintById(framePaintId).color
    val stanchionColor = when {
        upgrades.forkLevel >= 4 -> Color(0xFFE0B43E) // Factory Gold
        upgrades.forkLevel >= 2 -> Color(0xFFBA9238)
        else -> Color(0xFF343230)
    }
    val shockCoilColor = when {
        upgrades.shockLevel >= 4 -> RaceVermilion
        upgrades.shockLevel >= 2 -> Color(0xFFE5AA31)
        else -> Color(0xFF282625)
    }
    val rimColor = if (upgrades.wheelsLevel >= 3) Color(0xFF2B2826) else Color(0xFF45403C)
    val rotorRadiusRatio = 0.24f + (upgrades.wheelsLevel - 1) * 0.025f

    BoxWithConstraints(modifier = modifier) {
        val boxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val boxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val rearAxle = Offset(w * 0.23f, h * 0.69f)
            val frontAxle = Offset(w * 0.77f, h * 0.69f)
            val wheelR = minOf(w * 0.165f, h * 0.265f)
            val bb = Offset(w * 0.45f, h * 0.70f)
            val seatCluster = Offset(w * 0.42f, h * 0.44f)
            val headTop = Offset(w * 0.635f, h * 0.36f)
            val headBot = Offset(w * 0.665f, h * 0.445f)

            // Draw wheels (spokes, rims, knobby tires, brake discs)
            for ((idx, axle) in listOf(rearAxle, frontAxle).withIndex()) {
                // Tire carcass
                drawCircle(
                    color = Color(0xFF141312),
                    radius = wheelR,
                    center = axle,
                    style = Stroke(width = wheelR * 0.20f)
                )
                // Knobby outer lugs
                val knobCount = 28
                for (i in 0 until knobCount) {
                    val ang = (i.toFloat() / knobCount) * 6.28318f
                    val p0 = Offset(axle.x + cos(ang) * (wheelR * 1.04f), axle.y + sin(ang) * (wheelR * 1.04f))
                    val p1 = Offset(axle.x + cos(ang) * (wheelR * 1.15f), axle.y + sin(ang) * (wheelR * 1.15f))
                    drawLine(color = Color(0xFF141312), start = p0, end = p1, strokeWidth = 4.5f)
                }
                // Inner rim
                drawCircle(
                    color = rimColor,
                    radius = wheelR * 0.88f,
                    center = axle,
                    style = Stroke(width = 4f + upgrades.wheelsLevel * 1.1f)
                )
                // Yellow tire sidewall decal accents
                drawArc(
                    color = Color(0xFFE5C442),
                    startAngle = -30f,
                    sweepAngle = 22f,
                    useCenter = false,
                    topLeft = Offset(axle.x - wheelR * 0.94f, axle.y - wheelR * 0.94f),
                    size = Size(wheelR * 1.88f, wheelR * 1.88f),
                    style = Stroke(width = 3.2f)
                )
                drawArc(
                    color = Color(0xFFE5C442),
                    startAngle = 150f,
                    sweepAngle = 22f,
                    useCenter = false,
                    topLeft = Offset(axle.x - wheelR * 0.94f, axle.y - wheelR * 0.94f),
                    size = Size(wheelR * 1.88f, wheelR * 1.88f),
                    style = Stroke(width = 3.2f)
                )
                // Spokes
                for (i in 0 until 16) {
                    val ang = (i.toFloat() / 16f) * 6.28318f
                    drawLine(
                        color = Color(0xFF7D7770).copy(alpha = 0.55f),
                        start = axle,
                        end = Offset(axle.x + cos(ang) * wheelR * 0.86f, axle.y + sin(ang) * wheelR * 0.86f),
                        strokeWidth = 1.6f
                    )
                }
                // Brake rotor
                drawCircle(
                    color = Color(0xFFBDB7B0),
                    radius = wheelR * rotorRadiusRatio,
                    center = axle,
                    style = Stroke(width = 4.5f)
                )
                if (idx == 0) {
                    // Cassette
                    drawCircle(color = Color(0xFF6B655F), radius = wheelR * 0.21f, center = axle)
                }
                drawCircle(color = frameColor, radius = 9f, center = axle)
            }

            // Rear swingarm / chainstay / seatstay
            val stayStroke = 10f + upgrades.frameLevel * 1.2f
            drawLine(color = frameColor, start = rearAxle, end = bb, strokeWidth = stayStroke, cap = StrokeCap.Round)
            drawLine(color = frameColor, start = rearAxle, end = seatCluster, strokeWidth = stayStroke * 0.85f, cap = StrokeCap.Round)

            // Main triangle
            val mainStroke = 16f + upgrades.frameLevel * 2f
            drawLine(color = frameColor, start = bb, end = headBot, strokeWidth = mainStroke, cap = StrokeCap.Round)
            drawLine(color = frameColor, start = seatCluster, end = headTop, strokeWidth = mainStroke * 0.78f, cap = StrokeCap.Round)
            drawLine(color = frameColor, start = bb, end = seatCluster, strokeWidth = mainStroke * 0.72f, cap = StrokeCap.Round)
            drawLine(color = frameColor, start = headTop, end = headBot, strokeWidth = 18f, cap = StrokeCap.Round)

            // Frame highlight stripe
            drawLine(
                color = NewsprintCream.copy(alpha = 0.6f),
                start = Offset(bb.x + (headBot.x - bb.x) * 0.25f, bb.y + (headBot.y - bb.y) * 0.25f),
                end = Offset(bb.x + (headBot.x - bb.x) * 0.72f, bb.y + (headBot.y - bb.y) * 0.72f),
                strokeWidth = 4.2f,
                cap = StrokeCap.Round
            )

            // Rear coil shock
            val shockA = Offset(w * 0.43f, h * 0.56f)
            val shockB = Offset(w * 0.525f, h * 0.495f)
            drawLine(color = Color(0xFF1E1C1B), start = shockA, end = shockB, strokeWidth = 14f, cap = StrokeCap.Round)
            for (i in 1..5) {
                val t = i / 6f
                val sx = shockA.x + (shockB.x - shockA.x) * t
                val sy = shockA.y + (shockB.y - shockA.y) * t
                drawLine(
                    color = shockCoilColor,
                    start = Offset(sx - 6f, sy - 10f),
                    end = Offset(sx + 6f, sy + 10f),
                    strokeWidth = 5f,
                    cap = StrokeCap.Round
                )
            }

            // Dual-crown downhill fork
            val forkCrownTop = Offset(headTop.x + 16f, headTop.y - 16f)
            val forkMid = Offset(
                forkCrownTop.x + (frontAxle.x - forkCrownTop.x) * 0.48f,
                forkCrownTop.y + (frontAxle.y - forkCrownTop.y) * 0.48f
            )
            // Upper stanchions
            drawLine(color = stanchionColor, start = forkCrownTop, end = forkMid, strokeWidth = 14f, cap = StrokeCap.Round)
            // Lower fork legs
            drawLine(color = Color(0xFF171615), start = forkMid, end = frontAxle, strokeWidth = 19f, cap = StrokeCap.Round)
            // Crown clamps
            drawLine(color = InkCharcoal, start = headTop, end = forkCrownTop, strokeWidth = 12f, cap = StrokeCap.Round)
            drawLine(
                color = InkCharcoal,
                start = headBot,
                end = Offset(forkCrownTop.x + 14f, headBot.y - 6f),
                strokeWidth = 10f,
                cap = StrokeCap.Round
            )

            // Stem, handlebars & saddle
            val barPos = Offset(forkCrownTop.x + 4f, forkCrownTop.y - 18f)
            drawLine(color = Color(0xFF232120), start = forkCrownTop, end = barPos, strokeWidth = 10f, cap = StrokeCap.Round)
            drawCircle(color = RaceVermilion, radius = 6f, center = barPos)
            drawLine(
                color = Color(0xFF1F1E1C),
                start = Offset(barPos.x - 16f, barPos.y - 4f),
                end = Offset(barPos.x + 22f, barPos.y + 4f),
                strokeWidth = 9f,
                cap = StrokeCap.Round
            )

            // Seatpost & racing saddle
            val seatTop = Offset(seatCluster.x - 14f, seatCluster.y - 36f)
            drawLine(color = Color(0xFF1E1C1A), start = seatCluster, end = seatTop, strokeWidth = 8f)
            val saddle = Path().apply {
                moveTo(seatTop.x - 28f, seatTop.y + 4f)
                lineTo(seatTop.x + 26f, seatTop.y - 4f)
                lineTo(seatTop.x + 22f, seatTop.y + 8f)
                lineTo(seatTop.x - 24f, seatTop.y + 10f)
                close()
            }
            drawPath(saddle, color = InkCharcoal)

            // Crankset & pedal
            drawCircle(color = Color(0xFF1A1816), radius = 16f, center = bb)
            drawLine(color = Color(0xFF2B2825), start = bb, end = Offset(bb.x + 24f, bb.y + 20f), strokeWidth = 7f, cap = StrokeCap.Round)
            drawRect(color = Color(0xFFD68D36), topLeft = Offset(bb.x + 16f, bb.y + 16f), size = Size(18f, 7f))
        }

        // Interactive hotspot pins for the 4 upgrade slots
        val hotspots = listOf(
            BikeSlot.FRAME to Pair(0.53f, 0.50f),
            BikeSlot.FORK to Pair(0.685f, 0.45f),
            BikeSlot.SHOCK to Pair(0.455f, 0.56f),
            BikeSlot.WHEELS to Pair(0.77f, 0.69f)
        )

        hotspots.forEach { (slot, norm) ->
            val isSel = slot == selectedSlot
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (norm.first * boxW).roundToInt() - 24.dp.roundToPx(),
                            (norm.second * boxH).roundToInt() - 24.dp.roundToPx()
                        )
                    }
                    .minimumInteractiveComponentSize()
                    .testTag("garage_hotspot_${slot.name.lowercase()}")
                    .clickable { onSelectSlot(slot) },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (isSel) RaceVermilion else InkCharcoal.copy(alpha = 0.72f))
                        .border(2.dp, if (isSel) NewsprintCream else NewsprintCream.copy(alpha = 0.8f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Inspect ${slot.label}",
                        tint = if (isSel) InkCharcoal else NewsprintCream,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.domain.PhysicsSnapshot
import com.example.domain.RiderGear
import com.example.ui.theme.NewsprintCream
import kotlin.math.sin

/**
 * Screen-space FX overlay layered over the true 3D OpenGL ES bike cockpit and trail.
 * Handles high-speed radial edge streaks and skid dust vignette while leaving the
 * articulated 3D mountain bike unobstructed.
 */
@Composable
fun BikeCockpitOverlay(
    snapshot: PhysicsSnapshot,
    riderGear: RiderGear,
    framePaintId: String,
    forkLevel: Int,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Speed edge streaks above 42 km/h
        if (snapshot.speedKmh > 42f && !snapshot.isRecovering) {
            val intensity = ((snapshot.speedKmh - 42f) / 36f).coerceIn(0f, 1f)
            val phase = snapshot.distanceMeters * 0.7f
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
    }
}

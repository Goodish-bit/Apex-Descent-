package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.example.domain.CourseSpec
import com.example.ui.theme.InkCharcoal
import com.example.ui.theme.NewsprintCream
import com.example.ui.theme.RaceVermilion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Interactive 3D-projected dark-charcoal World Atlas globe matching the motorsport zine aesthetic.
 * Supports drag rotation, zoom scaling, glowing vermilion rim, compass ticks, and tapping course pins.
 */
@Composable
fun WorldAtlasGlobe(
    courses: List<CourseSpec>,
    selectedCourse: CourseSpec,
    zoom: Float,
    focusLonDeg: Float,
    focusLatDeg: Float,
    onSelectCourse: (CourseSpec) -> Unit,
    onRotationChanged: (lat: Float, lon: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var camLon by remember(focusLonDeg) { mutableFloatStateOf(focusLonDeg) }
    var camLat by remember(focusLatDeg) { mutableFloatStateOf(focusLatDeg) }
    var pinPositions by remember { mutableStateOf<Map<String, Offset>>(emptyMap()) }

    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    camLon -= dragAmount.x * 0.35f
                    camLat = (camLat + dragAmount.y * 0.35f).coerceIn(-75f, 75f)
                    onRotationChanged(camLat, camLon)
                }
            }
            .pointerInput(courses, pinPositions) {
                detectTapGestures { tap ->
                    val hit = pinPositions.entries
                        .minByOrNull { hypot(it.value.x - tap.x, it.value.y - tap.y) }
                    if (hit != null && hypot(hit.value.x - tap.x, hit.value.y - tap.y) < 62f) {
                        courses.firstOrNull { it.id == hit.key }?.let(onSelectCourse)
                    }
                }
            }
    ) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val baseR = minOf(size.width, size.height) * 0.42f * zoom.coerceIn(0.8f, 1.55f)

        // Atmospheric vermilion rim glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(RaceVermilion.copy(alpha = 0.25f), Color.Transparent),
                center = Offset(cx, cy),
                radius = baseR * 1.28f
            ),
            radius = baseR * 1.28f,
            center = Offset(cx, cy)
        )

        // Globe sphere body
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF28201B), Color(0xFF141110), Color(0xFF0E0B0A)),
                center = Offset(cx - baseR * 0.25f, cy - baseR * 0.25f),
                radius = baseR * 1.25f
            ),
            radius = baseR,
            center = Offset(cx, cy)
        )

        // Outer compass tick ring
        val tickR = baseR * 1.07f
        for (i in 0 until 72) {
            val ang = (i * 5f) * PI.toFloat() / 180f
            val major = i % 6 == 0
            val inner = tickR - (if (major) 14f else 7f)
            drawLine(
                color = if (major) NewsprintCream.copy(alpha = 0.65f) else NewsprintCream.copy(alpha = 0.22f),
                start = Offset(cx + cos(ang) * inner, cy + sin(ang) * inner),
                end = Offset(cx + cos(ang) * tickR, cy + sin(ang) * tickR),
                strokeWidth = if (major) 2.2f else 1.2f
            )
        }

        fun project(latDeg: Double, lonDeg: Double): Triple<Float, Float, Float> {
            val lat = Math.toRadians(latDeg)
            val lon = Math.toRadians(lonDeg - camLon)
            val cLat = Math.toRadians(camLat.toDouble())
            val x = cos(lat) * sin(lon)
            val y = cos(cLat) * sin(lat) - sin(cLat) * cos(lat) * cos(lon)
            val z = sin(cLat) * sin(lat) + cos(cLat) * cos(lat) * cos(lon)
            return Triple(cx + (x * baseR).toFloat(), cy - (y * baseR).toFloat(), z.toFloat())
        }

        // Latitude / longitude graticules
        val gridColor = NewsprintCream.copy(alpha = 0.08f)
        for (lat in -60..60 step 20) {
            val path = Path()
            var started = false
            for (lon in -180..180 step 10) {
                val (px, py, pz) = project(lat.toDouble(), lon.toDouble())
                if (pz > 0f) {
                    if (!started) { path.moveTo(px, py); started = true } else path.lineTo(px, py)
                } else started = false
            }
            drawPath(path, gridColor, style = Stroke(1.2f))
        }
        for (lon in -180..150 step 30) {
            val path = Path()
            var started = false
            for (lat in -85..85 step 8) {
                val (px, py, pz) = project(lat.toDouble(), lon.toDouble())
                if (pz > 0f) {
                    if (!started) { path.moveTo(px, py); started = true } else path.lineTo(px, py)
                } else started = false
            }
            drawPath(path, gridColor, style = Stroke(1.2f))
        }

        // Simplified continental silhouettes in warm parchment tone
        val landColor = Color(0xFFB5A087).copy(alpha = 0.62f)
        val landStroke = Color(0xFFE0CEB5).copy(alpha = 0.38f)
        for (poly in WORLD_CONTINENTS) {
            val path = Path()
            var visiblePts = 0
            var started = false
            for ((lat, lon) in poly) {
                val (px, py, pz) = project(lat, lon)
                if (pz > -0.05f) {
                    visiblePts++
                    if (!started) { path.moveTo(px, py); started = true } else path.lineTo(px, py)
                }
            }
            if (visiblePts >= 3) {
                path.close()
                drawPath(path, landColor)
                drawPath(path, landStroke, style = Stroke(1.4f))
            }
        }

        // Glowing vermilion horizon border
        drawCircle(
            color = RaceVermilion.copy(alpha = 0.85f),
            radius = baseR,
            center = Offset(cx, cy),
            style = Stroke(width = 3.2f)
        )

        // Course pins on visible hemisphere
        val newPositions = mutableMapOf<String, Offset>()
        for (c in courses) {
            val (px, py, pz) = project(c.latitude, c.longitude)
            if (pz <= 0.0f) continue
            val pos = Offset(px, py)
            newPositions[c.id] = pos
            val isSel = c.id == selectedCourse.id
            if (isSel) {
                drawCircle(color = RaceVermilion.copy(alpha = 0.28f), radius = 28f, center = pos)
                drawCircle(color = RaceVermilion, radius = 16f, center = pos, style = Stroke(width = 3f))
                drawCircle(color = NewsprintCream, radius = 7f, center = pos)
            } else {
                drawCircle(color = NewsprintCream, radius = 10f, center = pos)
                drawCircle(color = RaceVermilion, radius = 6.5f, center = pos)
                drawCircle(color = InkCharcoal, radius = 2f, center = pos)
            }
        }
        pinPositions = newPositions
    }
}

private val WORLD_CONTINENTS: List<List<Pair<Double, Double>>> = listOf(
    // North America
    listOf(
        70.0 to -162.0, 70.0 to -100.0, 58.0 to -65.0, 44.0 to -66.0, 26.0 to -80.0,
        28.0 to -96.0, 18.0 to -95.0, 9.0 to -80.0, 16.0 to -98.0, 32.0 to -117.0, 52.0 to -130.0
    ),
    // South America
    listOf(
        11.0 to -75.0, 6.0 to -52.0, -7.0 to -35.0, -23.0 to -42.0, -35.0 to -54.0,
        -55.0 to -68.0, -40.0 to -74.0, -18.0 to -71.0, -4.0 to -81.0
    ),
    // Europe
    listOf(
        70.0 to 25.0, 60.0 to 48.0, 46.0 to 42.0, 38.0 to 22.0, 40.0 to 15.0,
        36.0 to -6.0, 44.0 to -9.0, 52.0 to -5.0, 58.0 to 5.0
    ),
    // Africa
    listOf(
        35.0 to -6.0, 33.0 to 12.0, 31.0 to 32.0, 12.0 to 50.0, -10.0 to 40.0,
        -34.0 to 22.0, -33.0 to 18.0, -16.0 to 12.0, 4.0 to 9.0, 14.0 to -17.0
    ),
    // Asia
    listOf(
        68.0 to 45.0, 72.0 to 140.0, 62.0 to 170.0, 42.0 to 142.0, 22.0 to 118.0,
        8.0 to 105.0, 10.0 to 78.0, 24.0 to 62.0, 35.0 to 42.0, 55.0 to 45.0
    ),
    // Australia & NZ
    listOf(
        -12.0 to 132.0, -16.0 to 146.0, -28.0 to 153.0, -38.0 to 146.0,
        -34.0 to 115.0, -20.0 to 118.0
    ),
    listOf(-35.0 to 173.0, -46.0 to 167.0, -44.0 to 172.0, -37.0 to 176.0),
    // Antarctica arc
    listOf(-70.0 to -65.0, -68.0 to -20.0, -72.0 to 40.0, -70.0 to 120.0, -76.0 to 170.0, -78.0 to -120.0)
)

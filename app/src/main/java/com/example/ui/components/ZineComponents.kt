package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.ScreenRoute
import com.example.ui.theme.AntonFontFamily
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.DividerLine
import com.example.ui.theme.InkCharcoal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MutedStone
import com.example.ui.theme.NewsprintCream
import com.example.ui.theme.RaceVermilion
import kotlin.math.sin

/**
 * Deckled torn-paper card shape inspired by downhill race start sheets & thermal timing slips.
 */
fun tornPaperShape(seed: Int = 1, jitterPx: Float = 5.5f) = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val stepsX = 14
    val stepsY = 18

    moveTo(0f, jitterPx * 0.5f)
    for (i in 1..stepsX) {
        val x = w * i / stepsX
        val j = sin((i * 2.1f + seed * 3.7f)).toFloat() * jitterPx
        lineTo(x, (j + jitterPx) * 0.55f)
    }
    for (i in 1..stepsY) {
        val y = h * i / stepsY
        val j = sin((i * 1.9f + seed * 2.3f)).toFloat() * jitterPx
        lineTo(w - (j + jitterPx) * 0.45f, y)
    }
    for (i in stepsX downTo 0) {
        val x = w * i / stepsX
        val j = sin((i * 2.4f + seed * 4.1f)).toFloat() * jitterPx
        lineTo(x, h - (j + jitterPx) * 0.55f)
    }
    for (i in stepsY downTo 0) {
        val y = h * i / stepsY
        val j = sin((i * 2.2f + seed * 1.7f)).toFloat() * jitterPx
        lineTo((j + jitterPx) * 0.45f, y)
    }
    close()
}

fun Modifier.halftoneDots(
    dotColor: Color = Color.Black.copy(alpha = 0.14f),
    spacingPx: Float = 20f,
    radiusPx: Float = 2.6f
): Modifier = drawBehind {
    var y = spacingPx * 0.5f
    var row = 0
    while (y < size.height + spacingPx) {
        var x = if (row % 2 == 0) spacingPx * 0.5f else spacingPx
        while (x < size.width + spacingPx) {
            drawCircle(dotColor, radius = radiusPx, center = Offset(x, y))
            x += spacingPx
        }
        y += spacingPx * 0.85f
        row++
    }
}

@Composable
fun RedTapeBadge(
    text: String,
    modifier: Modifier = Modifier,
    rotationDeg: Float = -4.5f,
    backgroundColor: Color = RaceVermilion,
    textColor: Color = InkCharcoal
) {
    Box(
        modifier = modifier
            .rotate(rotationDeg)
            .background(backgroundColor)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontFamily = AntonFontFamily,
            fontSize = 18.sp,
            color = textColor,
            letterSpacing = 0.6.sp,
            maxLines = 1
        )
    }
}

@Composable
fun ZinePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "zine_primary_btn",
    showArrow: Boolean = true,
    enabled: Boolean = true,
    backgroundColor: Color = RaceVermilion,
    contentColor: Color = InkCharcoal,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    minHeight: Dp = 52.dp,
    fontSize: androidx.compose.ui.unit.TextUnit = 19.sp
) {
    val bg = if (enabled) backgroundColor else DividerLine
    val fg = if (enabled) contentColor else MutedStone
    Surface(
        modifier = modifier
            .testTag(testTag)
            .heightIn(min = minHeight)
            .clip(tornPaperShape(seed = text.hashCode(), jitterPx = 3f))
            .clickable(enabled = enabled, onClick = onClick),
        color = bg,
        contentColor = fg
    ) {
        Row(
            modifier = Modifier.padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = text,
                fontFamily = AntonFontFamily,
                fontSize = fontSize,
                letterSpacing = 0.8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showArrow) {
                Spacer(Modifier.width(12.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun ZineCreamButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "zine_cream_btn",
    leadingIcon: @Composable (() -> Unit)? = null,
    showArrow: Boolean = false,
    minHeight: Dp = 52.dp,
    fontSize: androidx.compose.ui.unit.TextUnit = 18.sp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp)
) {
    Surface(
        modifier = modifier
            .testTag(testTag)
            .heightIn(min = minHeight)
            .clip(tornPaperShape(seed = text.hashCode() + 7, jitterPx = 2.8f))
            .clickable(onClick = onClick),
        color = NewsprintCream,
        contentColor = InkCharcoal
    ) {
        Row(
            modifier = Modifier.padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                fontFamily = AntonFontFamily,
                fontSize = fontSize,
                letterSpacing = 0.6.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showArrow) {
                Spacer(Modifier.width(10.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun ZineTopNavBar(
    activeRoute: ScreenRoute,
    credits: Int,
    onSelectRoute: (ScreenRoute) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    shortHeight: Boolean = false
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (shortHeight) 16.dp else 16.dp,
                vertical = if (shortHeight) 2.dp else 8.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Brand wordmark
        Text(
            text = if (compact) "APEX" else "APEX DESCENT",
            fontFamily = AntonFontFamily,
            fontSize = if (compact || shortHeight) 20.sp else 24.sp,
            color = NewsprintCream,
            letterSpacing = 0.6.sp,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clickable { onSelectRoute(ScreenRoute.MainMenu) }
                .padding(end = 8.dp)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 10.dp)
        ) {
            NavTabItem(
                label = "RIDE",
                selected = activeRoute is ScreenRoute.SeriesSelect,
                onClick = { onSelectRoute(ScreenRoute.SeriesSelect()) },
                testTag = "nav_ride",
                compact = compact
            )
            NavTabItem(
                label = if (compact) "ATLAS" else "WORLD ATLAS",
                selected = activeRoute is ScreenRoute.WorldAtlas,
                onClick = { onSelectRoute(ScreenRoute.WorldAtlas) },
                testTag = "nav_atlas",
                compact = compact
            )
            NavTabItem(
                label = "BIKE",
                selected = activeRoute is ScreenRoute.Garage,
                onClick = { onSelectRoute(ScreenRoute.Garage) },
                testTag = "nav_bike",
                compact = compact
            )
            NavTabItem(
                label = "RIDER",
                selected = activeRoute is ScreenRoute.RiderProfile,
                onClick = { onSelectRoute(ScreenRoute.RiderProfile) },
                testTag = "nav_rider",
                compact = compact
            )
            if (!compact) {
                Box(
                    modifier = Modifier
                        .background(InkCharcoal.copy(alpha = 0.72f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "$credits CR",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = RaceVermilion
                    )
                }
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(18.dp)
                    .background(DividerLine)
            )
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("nav_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = "Settings",
                    tint = NewsprintCream,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun NavTabItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    compact: Boolean
) {
    Column(
        modifier = Modifier
            .testTag(testTag)
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 6.dp else 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontFamily = BarlowCondensedFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 13.sp else 15.sp,
            letterSpacing = 0.8.sp,
            color = if (selected) NewsprintCream else MutedStone,
            maxLines = 1
        )
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .width(if (selected) 28.dp else 0.dp)
                .height(3.dp)
                .background(RaceVermilion)
        )
    }
}

@Composable
fun ElevationProfileChart(
    profile: List<Float>,
    progress: Float = 0f,
    lineColor: Color = InkCharcoal,
    fillColor: Color = Color(0xFFD7C8B0),
    dotColor: Color = RaceVermilion,
    height: Dp = 64.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxWidth().height(height)) {
        if (profile.size < 2) return@Canvas
        val pad = 8.dp.toPx()
        val w = size.width - pad * 2f
        val h = size.height - pad * 2f

        val linePath = Path()
        val fillPath = Path()

        profile.forEachIndexed { i, v ->
            val x = pad + (i.toFloat() / (profile.size - 1)) * w
            val y = pad + (1f - v.coerceIn(0f, 1f)) * h
            if (i == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height - pad * 0.5f)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(pad + w, size.height - pad * 0.5f)
        fillPath.close()

        // Sector dashed guides
        for (frac in listOf(0.33f, 0.66f)) {
            val sx = pad + w * frac
            drawLine(
                color = lineColor.copy(alpha = 0.25f),
                start = Offset(sx, pad),
                end = Offset(sx, size.height - pad * 0.5f),
                strokeWidth = 1.5f
            )
        }

        drawPath(fillPath, color = fillColor.copy(alpha = 0.72f))
        drawPath(
            linePath,
            color = lineColor,
            style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Sector dots
        for (frac in listOf(0.33f, 0.66f)) {
            val idxF = frac * (profile.size - 1)
            val i0 = idxF.toInt().coerceIn(0, profile.size - 2)
            val t = idxF - i0
            val yVal = profile[i0] + (profile[i0 + 1] - profile[i0]) * t
            drawRect(
                color = lineColor,
                topLeft = Offset(pad + w * frac - 4f, pad + (1f - yVal) * h - 4f),
                size = Size(8f, 8f)
            )
        }

        // Rider progress marker
        val clampedProg = progress.coerceIn(0f, 1f)
        val pIdxF = clampedProg * (profile.size - 1)
        val pi0 = pIdxF.toInt().coerceIn(0, profile.size - 2)
        val pt = pIdxF - pi0
        val pyVal = profile[pi0] + (profile[pi0 + 1] - profile[pi0]) * pt
        val dotCenter = Offset(pad + w * clampedProg, pad + (1f - pyVal) * h)
        drawCircle(color = dotColor, radius = 9f, center = dotCenter)
        drawCircle(color = lineColor, radius = 9f, center = dotCenter, style = Stroke(width = 2.5f))
    }
}

@Composable
fun BarcodeGraphic(
    modifier: Modifier = Modifier,
    color: Color = InkCharcoal
) {
    Canvas(modifier = modifier.height(26.dp)) {
        val pattern = listOf(3, 1, 2, 1, 4, 2, 1, 3, 1, 1, 2, 3, 1, 2, 1, 4, 1, 2, 3, 1, 2, 1, 1, 3)
        val totalUnits = pattern.sum().toFloat()
        val unitW = size.width / totalUnits
        var x = 0f
        pattern.forEachIndexed { i, units ->
            val w = units * unitW
            if (i % 2 == 0) {
                drawRect(color = color, topLeft = Offset(x, 0f), size = Size(w * 0.92f, size.height))
            }
            x += w
        }
    }
}

@Composable
fun ZineToastBanner(
    message: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(InkCharcoal.copy(alpha = 0.94f))
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(RaceVermilion))
            Spacer(Modifier.width(10.dp))
            Text(
                text = message.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = NewsprintCream
            )
        }
    }
}

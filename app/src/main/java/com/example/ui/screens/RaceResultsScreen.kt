package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.CourseBiome
import com.example.domain.CourseCatalog
import com.example.domain.RaceResult
import com.example.domain.formatAirTime
import com.example.domain.formatRaceTime
import com.example.ui.components.BarcodeGraphic
import com.example.ui.components.RedTapeBadge
import com.example.ui.components.ZineCreamButton
import com.example.ui.components.ZinePrimaryButton
import com.example.ui.components.tornPaperShape
import com.example.ui.theme.AntonFontFamily
import com.example.ui.theme.InkCharcoal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NewsprintCream
import com.example.ui.theme.NewsprintPaper
import com.example.ui.theme.RaceVermilion
import kotlin.math.abs

@Composable
fun RaceResultsScreen(
    result: RaceResult,
    onRideAgain: () -> Unit,
    onOpenTrails: () -> Unit,
    onMainMenu: () -> Unit
) {
    BackHandler(onBack = onOpenTrails)
    val course = remember(result.courseId) { CourseCatalog.courseById(result.courseId) }
    val isUrban = course.biome == CourseBiome.URBAN_COASTAL || course.biome == CourseBiome.OLD_TOWN_URBAN
    val bgRes = if (isUrban) R.drawable.img_trail_urban else R.drawable.img_trail_alpine
    val previewPainter = if (LocalInspectionMode.current) painterResource(bgRes) else null

    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val reveal by animateFloatAsState(if (shown) 1f else 0f, spring(stiffness = Spring.StiffnessMediumLow), label = "slip")

    Box(modifier = Modifier.fillMaxSize().background(InkCharcoal)) {
        AsyncImage(
            model = bgRes,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().alpha(0.32f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(InkCharcoal.copy(alpha = 0.7f), InkCharcoal.copy(alpha = 0.9f))))
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .alpha(reveal)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            val isWide = maxWidth >= 600.dp
            val shortHeight = maxHeight < 480.dp

            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                if (isWide) {
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(bottom = if (shortHeight) 8.dp else 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ResultTimeBlock(course, result, shortHeight = shortHeight, modifier = Modifier.weight(0.48f))
                        TimingSlipCard(
                            course,
                            result,
                            shortHeight = shortHeight,
                            modifier = Modifier
                                .width(if (shortHeight) 320.dp else 340.dp)
                                .rotate(if (shortHeight) 1.5f else 2.2f)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        ResultTimeBlock(course, result)
                        TimingSlipCard(course, result, modifier = Modifier.fillMaxWidth())
                    }
                }

                // Bottom action strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ZinePrimaryButton(
                        text = "RIDE AGAIN",
                        showArrow = false,
                        minHeight = if (shortHeight) 48.dp else 52.dp,
                        fontSize = if (shortHeight) 17.sp else 19.sp,
                        testTag = "results_ride_again_btn",
                        onClick = onRideAgain,
                        modifier = Modifier.weight(1.2f)
                    )
                    ZineCreamButton(
                        text = "TRAILS",
                        minHeight = if (shortHeight) 48.dp else 52.dp,
                        fontSize = if (shortHeight) 16.sp else 18.sp,
                        testTag = "results_trails_btn",
                        leadingIcon = { Icon(Icons.Filled.Landscape, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        onClick = onOpenTrails,
                        modifier = Modifier.weight(1f)
                    )
                    ZineCreamButton(
                        text = "MENU",
                        minHeight = if (shortHeight) 48.dp else 52.dp,
                        fontSize = if (shortHeight) 16.sp else 18.sp,
                        testTag = "results_menu_btn",
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        onClick = onMainMenu,
                        modifier = Modifier.weight(0.8f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultTimeBlock(
    course: com.example.domain.CourseSpec,
    result: RaceResult,
    modifier: Modifier = Modifier,
    shortHeight: Boolean = false
) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(modifier = Modifier.background(NewsprintCream).padding(horizontal = 6.dp, vertical = 2.dp)) {
                Text(course.numberFormatted, fontFamily = AntonFontFamily, fontSize = 14.sp, color = InkCharcoal)
            }
            Text("${course.name}  /  ${result.runMode.label}", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = NewsprintCream)
        }
        Spacer(Modifier.height(if (shortHeight) 6.dp else 10.dp))
        if (result.isNewPersonalBest) {
            RedTapeBadge(text = "PERSONAL BEST", rotationDeg = -3.5f)
            Spacer(Modifier.height(if (shortHeight) 4.dp else 8.dp))
        }
        Text(
            text = formatRaceTime(result.totalTimeMs),
            fontFamily = AntonFontFamily,
            fontSize = if (shortHeight) 48.sp else 62.sp,
            lineHeight = if (shortHeight) 46.sp else 58.sp,
            color = NewsprintCream
        )
        Spacer(Modifier.height(4.dp))
        val sub = when {
            result.previousBestMs == null -> "First recorded time"
            result.totalTimeMs < result.previousBestMs -> String.format(java.util.Locale.US, "%.2f S faster than PB", abs(result.previousBestMs - result.totalTimeMs) / 1000f)
            else -> String.format(java.util.Locale.US, "+%.2f S behind PB", (result.totalTimeMs - result.previousBestMs) / 1000f)
        }
        Text(sub, fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = NewsprintCream.copy(alpha = 0.8f))
        Spacer(Modifier.height(if (shortHeight) 6.dp else 10.dp))
        Text(
            text = "+${result.creditsEarned} CR   •   +${result.xpEarned} XP",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = RaceVermilion
        )
        result.newlyUnlockedCourseName?.let { unlocked ->
            Spacer(Modifier.height(4.dp))
            Text(
                text = "NEW TRAIL UNLOCKED: $unlocked",
                fontFamily = AntonFontFamily,
                fontSize = if (shortHeight) 14.sp else 16.sp,
                color = NewsprintCream
            )
        }
    }
}

@Composable
private fun TimingSlipCard(
    course: com.example.domain.CourseSpec,
    result: RaceResult,
    modifier: Modifier = Modifier,
    shortHeight: Boolean = false
) {
    Column(
        modifier = modifier
            .clip(tornPaperShape(seed = course.number * 19, jitterPx = 5f))
            .background(NewsprintPaper)
            .padding(if (shortHeight) 14.dp else 20.dp),
        verticalArrangement = Arrangement.spacedBy(if (shortHeight) 5.dp else 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("APEX DESCENT", fontFamily = AntonFontFamily, fontSize = if (shortHeight) 18.sp else 20.sp, color = InkCharcoal)
            Icon(Icons.Filled.Flag, contentDescription = null, tint = InkCharcoal, modifier = Modifier.size(if (shortHeight) 22.dp else 28.dp))
        }
        Text("TIMING SLIP  /  ${result.assistLevel.label}", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = InkCharcoal.copy(alpha = 0.7f))
        HorizontalDivider(color = InkCharcoal.copy(alpha = 0.35f))
        SlipRow("TOP SPEED", String.format(java.util.Locale.US, "%.1f km/h", result.topSpeedKmh), shortHeight)
        HorizontalDivider(color = InkCharcoal.copy(alpha = 0.2f))
        SlipRow("LONGEST AIR", formatAirTime(result.longestAirMs), shortHeight)
        HorizontalDivider(color = InkCharcoal.copy(alpha = 0.2f))
        SlipRow(
            "RECOVERIES",
            if (result.recoveries == 0) "CLEAN (0)" else "${result.recoveries}  +${result.recoveries * 3} S",
            shortHeight
        )
        HorizontalDivider(color = InkCharcoal.copy(alpha = 0.35f))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BarcodeGraphic(modifier = Modifier.width(if (shortHeight) 104.dp else 120.dp))
            Text("${course.series.shortCode} / ${course.numberFormatted}", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = InkCharcoal.copy(alpha = 0.72f))
        }
    }
}

@Composable
private fun SlipRow(label: String, value: String, shortHeight: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = InkCharcoal.copy(alpha = 0.78f))
        Text(value, fontFamily = AntonFontFamily, fontSize = if (shortHeight) 16.sp else 18.sp, color = InkCharcoal)
    }
}

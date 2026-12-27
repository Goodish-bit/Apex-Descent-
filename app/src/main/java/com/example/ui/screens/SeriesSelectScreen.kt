package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.CareerState
import com.example.domain.CourseBiome
import com.example.domain.CourseCatalog
import com.example.domain.CourseSeries
import com.example.domain.CourseSpec
import com.example.domain.ScreenRoute
import com.example.ui.components.RedTapeBadge
import com.example.ui.components.ZineTopNavBar
import com.example.ui.components.tornPaperShape
import com.example.ui.theme.AntonFontFamily
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.InkCharcoal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MutedStone
import com.example.ui.theme.NewsprintCream
import com.example.ui.theme.RaceVermilion

@Composable
fun SeriesSelectScreen(
    initialSeries: CourseSeries,
    career: CareerState,
    onNavigate: (ScreenRoute) -> Unit,
    onOpenCourse: (String) -> Unit,
    onUnlockCourse: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var activeSeries by remember(initialSeries) { mutableStateOf(initialSeries) }
    val courses = remember(activeSeries) { CourseCatalog.coursesForSeries(activeSeries) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(InkCharcoal)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val compact = maxWidth < 600.dp
        val shortHeight = maxHeight < 480.dp

        Column(modifier = Modifier.fillMaxSize()) {
            ZineTopNavBar(
                activeRoute = ScreenRoute.SeriesSelect(activeSeries),
                credits = career.credits,
                onSelectRoute = onNavigate,
                onOpenSettings = onOpenSettings,
                compact = compact,
                shortHeight = shortHeight
            )

            // Series tabs & Explore Destinations link
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = if (shortHeight) 2.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 26.dp)) {
                    CourseSeries.entries.forEach { series ->
                        val selected = series == activeSeries
                        Column(
                            modifier = Modifier
                                .testTag("series_tab_${series.name.lowercase()}")
                                .minimumInteractiveComponentSize()
                                .clickable { activeSeries = series }
                        ) {
                            Text(
                                text = if (compact) series.label.removeSuffix(" SERIES") else series.label,
                                fontFamily = AntonFontFamily,
                                fontSize = when {
                                    compact -> 22.sp
                                    shortHeight -> 24.sp
                                    else -> 28.sp
                                },
                                color = if (selected) NewsprintCream else MutedStone.copy(alpha = 0.55f)
                            )
                            Spacer(Modifier.height(if (shortHeight) 2.dp else 4.dp))
                            Box(
                                modifier = Modifier
                                    .width(if (selected) (if (compact) 68.dp else 120.dp) else 0.dp)
                                    .height(if (shortHeight) 3.dp else 4.dp)
                                    .background(RaceVermilion)
                            )
                        }
                    }
                }
                if (!compact) {
                    Row(
                        modifier = Modifier
                            .testTag("explore_destinations_link")
                            .minimumInteractiveComponentSize()
                            .clickable { onNavigate(ScreenRoute.WorldAtlas) }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Public, contentDescription = null, tint = NewsprintCream, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "EXPLORE DESTINATIONS →",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = NewsprintCream
                        )
                    }
                }
            }

            if (compact) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(courses, key = { it.id }) { course ->
                        TrailCard(
                            course = course,
                            unlocked = course.id in career.unlockedCourseIds,
                            credits = career.credits,
                            onClick = {
                                if (course.id in career.unlockedCourseIds) onOpenCourse(course.id)
                                else onUnlockCourse(course.id)
                            },
                            modifier = Modifier.height(250.dp)
                        )
                    }
                }
            } else {
                LazyRow(
                    contentPadding = PaddingValues(
                        horizontal = 20.dp,
                        vertical = if (shortHeight) 6.dp else 12.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(if (shortHeight) 14.dp else 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    items(courses, key = { it.id }) { course ->
                        TrailCard(
                            course = course,
                            unlocked = course.id in career.unlockedCourseIds,
                            credits = career.credits,
                            onClick = {
                                if (course.id in career.unlockedCourseIds) onOpenCourse(course.id)
                                else onUnlockCourse(course.id)
                            },
                            modifier = Modifier
                                .width(if (shortHeight) 216.dp else 250.dp)
                                .fillMaxHeight(if (shortHeight) 0.96f else 0.92f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrailCard(
    course: CourseSpec,
    unlocked: Boolean,
    credits: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isUrban = course.biome == CourseBiome.URBAN_COASTAL || course.biome == CourseBiome.OLD_TOWN_URBAN
    val resId = if (isUrban) R.drawable.img_trail_urban else R.drawable.img_trail_alpine
    val tintOverlay = when (course.biome) {
        CourseBiome.PINE_FOREST, CourseBiome.ROOT_TECHNICAL -> Color(0xFF142A17).copy(alpha = 0.36f)
        CourseBiome.MUD_CHUTE -> Color(0xFF2B1C12).copy(alpha = 0.42f)
        CourseBiome.DESERT_CANYON, CourseBiome.KNIFE_EDGE -> Color(0xFF5A2A12).copy(alpha = 0.36f)
        CourseBiome.ALPINE_SLATE, CourseBiome.DOLOMITE_CRAG -> Color(0xFF1C2736).copy(alpha = 0.32f)
        else -> Color.Transparent
    }
    val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null

    Box(
        modifier = modifier
            .testTag("trail_card_${course.id}")
            .clip(tornPaperShape(seed = course.number * 13, jitterPx = 4f))
            .background(InkCharcoal)
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = resId,
            contentDescription = course.name,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (unlocked) 0.92f else 0.48f)
        )
        Box(modifier = Modifier.fillMaxSize().background(tintOverlay))
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.1f), Color.Black.copy(alpha = 0.35f), InkCharcoal.copy(alpha = 0.94f))
                    )
                )
        )

        // Rotated red course number badge
        RedTapeBadge(
            text = course.numberFormatted,
            rotationDeg = if (course.number % 2 == 0) -6f else 4f,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
        )

        // Lock badge for locked courses
        if (!unlocked) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(InkCharcoal.copy(alpha = 0.88f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Locked",
                    tint = NewsprintCream,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Bottom info
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Text(
                text = "${course.difficulty}  /  ${course.lengthKmFormatted}",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                color = NewsprintCream.copy(alpha = 0.82f),
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = course.name,
                fontFamily = AntonFontFamily,
                fontSize = 26.sp,
                lineHeight = 28.sp,
                color = NewsprintCream,
                maxLines = 1
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (unlocked) "↓ ${course.dropMeters} M" else "${course.unlockCost} CR TO UNLOCK",
                    fontFamily = BarlowCondensedFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = if (unlocked) NewsprintCream else if (credits >= course.unlockCost) RaceVermilion else MutedStone
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = NewsprintCream,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Bottom vermilion accent strip
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(3.dp)
                .background(if (unlocked) RaceVermilion else MutedStone.copy(alpha = 0.35f))
        )
    }
}

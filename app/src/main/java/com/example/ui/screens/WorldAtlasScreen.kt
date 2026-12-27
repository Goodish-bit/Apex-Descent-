package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.CareerState
import com.example.domain.CourseCatalog
import com.example.domain.ScreenRoute
import com.example.ui.components.WorldAtlasGlobe
import com.example.ui.components.ZinePrimaryButton
import com.example.ui.components.ZineTopNavBar
import com.example.ui.theme.AntonFontFamily
import com.example.ui.theme.DividerLine
import com.example.ui.theme.InkCharcoal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MutedStone
import com.example.ui.theme.NewsprintCream
import com.example.ui.theme.RaceVermilion
import kotlin.math.abs

@Composable
fun WorldAtlasScreen(
    career: CareerState,
    onNavigate: (ScreenRoute) -> Unit,
    onOpenCourse: (String) -> Unit,
    onUnlockCourse: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val allCourses = CourseCatalog.indexSortedCourses
    var selectedCourse by remember { mutableStateOf(CourseCatalog.courseById("porto_sol")) }
    var zoom by remember { mutableFloatStateOf(1.0f) }
    var displayLat by remember { mutableFloatStateOf(selectedCourse.latitude.toFloat()) }
    var displayLon by remember { mutableFloatStateOf(selectedCourse.longitude.toFloat()) }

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
                activeRoute = ScreenRoute.WorldAtlas,
                credits = career.credits,
                onSelectRoute = onNavigate,
                onOpenSettings = onOpenSettings,
                compact = compact,
                shortHeight = shortHeight
            )

            if (compact) {
                // Stacked layout for portrait phones
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                ) {
                    WorldAtlasGlobe(
                        courses = allCourses,
                        selectedCourse = selectedCourse,
                        zoom = zoom,
                        focusLonDeg = selectedCourse.longitude.toFloat(),
                        focusLatDeg = selectedCourse.latitude.toFloat(),
                        onSelectCourse = {
                            selectedCourse = it
                            displayLat = it.latitude.toFloat()
                            displayLon = it.longitude.toFloat()
                        },
                        onRotationChanged = { lat, lon -> displayLat = lat; displayLon = lon },
                        modifier = Modifier.fillMaxSize()
                    )
                    AtlasZoomControls(
                        onZoomIn = { zoom = (zoom + 0.18f).coerceAtMost(1.55f) },
                        onZoomOut = { zoom = (zoom - 0.18f).coerceAtLeast(0.8f) },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp)
                    )
                    CoordinatePill(
                        lat = displayLat,
                        lon = displayLon,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
                    )
                }
                CourseIndexPanel(
                    courses = allCourses,
                    selectedId = selectedCourse.id,
                    unlockedIds = career.unlockedCourseIds,
                    onSelect = {
                        if (it.id == selectedCourse.id) {
                            if (it.id in career.unlockedCourseIds) onOpenCourse(it.id) else onUnlockCourse(it.id)
                        } else {
                            selectedCourse = it
                            displayLat = it.latitude.toFloat()
                            displayLon = it.longitude.toFloat()
                        }
                    },
                    onOpenSelected = {
                        if (selectedCourse.id in career.unlockedCourseIds) onOpenCourse(selectedCourse.id)
                        else onUnlockCourse(selectedCourse.id)
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp)
                )
            } else {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CourseIndexPanel(
                        courses = allCourses,
                        selectedId = selectedCourse.id,
                        unlockedIds = career.unlockedCourseIds,
                        onSelect = {
                            if (it.id == selectedCourse.id) {
                                if (it.id in career.unlockedCourseIds) onOpenCourse(it.id) else onUnlockCourse(it.id)
                            } else {
                                selectedCourse = it
                                displayLat = it.latitude.toFloat()
                                displayLon = it.longitude.toFloat()
                            }
                        },
                        onOpenSelected = {
                            if (selectedCourse.id in career.unlockedCourseIds) onOpenCourse(selectedCourse.id)
                            else onUnlockCourse(selectedCourse.id)
                        },
                        shortHeight = shortHeight,
                        modifier = Modifier.weight(0.42f).fillMaxHeight()
                    )
                    Box(modifier = Modifier.weight(0.58f).fillMaxHeight()) {
                        WorldAtlasGlobe(
                            courses = allCourses,
                            selectedCourse = selectedCourse,
                            zoom = zoom,
                            focusLonDeg = selectedCourse.longitude.toFloat(),
                            focusLatDeg = selectedCourse.latitude.toFloat(),
                            onSelectCourse = {
                                selectedCourse = it
                                displayLat = it.latitude.toFloat()
                                displayLon = it.longitude.toFloat()
                            },
                            onRotationChanged = { lat, lon -> displayLat = lat; displayLon = lon },
                            modifier = Modifier.fillMaxSize()
                        )
                        // Floating selected trail label
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 18.dp, end = 12.dp)
                                .background(InkCharcoal.copy(alpha = 0.88f))
                                .border(1.dp, RaceVermilion)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "${selectedCourse.numberFormatted}  ${selectedCourse.name}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = NewsprintCream
                            )
                        }
                        AtlasZoomControls(
                            onZoomIn = { zoom = (zoom + 0.18f).coerceAtMost(1.55f) },
                            onZoomOut = { zoom = (zoom - 0.18f).coerceAtLeast(0.8f) },
                            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp)
                        )
                        CoordinatePill(
                            lat = displayLat,
                            lon = displayLon,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseIndexPanel(
    courses: List<com.example.domain.CourseSpec>,
    selectedId: String,
    unlockedIds: Set<String>,
    onSelect: (com.example.domain.CourseSpec) -> Unit,
    onOpenSelected: () -> Unit,
    modifier: Modifier = Modifier,
    shortHeight: Boolean = false
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "WORLD ATLAS",
                fontFamily = AntonFontFamily,
                fontSize = if (shortHeight) 24.sp else 34.sp,
                color = NewsprintCream
            )
            Icon(
                Icons.Filled.Public,
                contentDescription = null,
                tint = NewsprintCream,
                modifier = Modifier.size(if (shortHeight) 22.dp else 28.dp)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = if (shortHeight) 3.dp else 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("COURSE INDEX", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = MutedStone)
            Text("${courses.size} TRAILS", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = RaceVermilion)
        }
        HorizontalDivider(color = NewsprintCream.copy(alpha = 0.55f))
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(courses, key = { it.id }) { c ->
                val isSel = c.id == selectedId
                val unlocked = c.id in unlockedIds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("atlas_item_${c.id}")
                        .background(if (isSel) RaceVermilion else InkCharcoal)
                        .clickable { onSelect(c) }
                        .padding(horizontal = 10.dp, vertical = if (shortHeight) 5.dp else 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = c.countryCode,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = if (isSel) InkCharcoal else MutedStone,
                        modifier = Modifier.width(34.dp)
                    )
                    Text(
                        text = c.name,
                        fontFamily = AntonFontFamily,
                        fontSize = if (shortHeight) 16.sp else 18.sp,
                        color = if (isSel) InkCharcoal else NewsprintCream,
                        modifier = Modifier.weight(1f)
                    )
                    if (!unlocked) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Locked",
                            tint = if (isSel) InkCharcoal else MutedStone,
                            modifier = Modifier.size(16.dp)
                        )
                    } else if (isSel) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Open trail",
                            tint = InkCharcoal,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                HorizontalDivider(color = DividerLine.copy(alpha = 0.65f))
            }
        }
        Spacer(Modifier.height(if (shortHeight) 4.dp else 8.dp))
        val active = courses.firstOrNull { it.id == selectedId }
        val activeUnlocked = active?.id in unlockedIds
        ZinePrimaryButton(
            text = if (activeUnlocked) "OPEN ${active?.name ?: "TRAIL"}" else "UNLOCK (${active?.unlockCost ?: 0} CR)",
            onClick = onOpenSelected,
            minHeight = if (shortHeight) 48.dp else 52.dp,
            fontSize = if (shortHeight) 16.sp else 19.sp,
            testTag = "atlas_open_selected_btn",
            modifier = Modifier.fillMaxWidth().padding(bottom = if (shortHeight) 2.dp else 8.dp)
        )
    }
}

@Composable
private fun AtlasZoomControls(
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.background(InkCharcoal.copy(alpha = 0.85f)).border(1.dp, DividerLine)) {
            IconButton(onClick = onZoomIn, modifier = Modifier.testTag("atlas_zoom_in")) {
                Icon(Icons.Filled.Add, contentDescription = "Zoom in", tint = NewsprintCream)
            }
        }
        Box(modifier = Modifier.background(InkCharcoal.copy(alpha = 0.85f)).border(1.dp, DividerLine)) {
            IconButton(onClick = onZoomOut, modifier = Modifier.testTag("atlas_zoom_out")) {
                Icon(Icons.Filled.Remove, contentDescription = "Zoom out", tint = NewsprintCream)
            }
        }
    }
}

@Composable
private fun CoordinatePill(lat: Float, lon: Float, modifier: Modifier = Modifier) {
    val latDir = if (lat >= 0f) "N" else "S"
    val lonDir = if (lon >= 0f) "E" else "W"
    val text = String.format(java.util.Locale.US, "%.2f° %s  /  %.2f° %s", abs(lat), latDir, abs(lon), lonDir)
    Box(
        modifier = modifier
            .background(InkCharcoal.copy(alpha = 0.85f))
            .padding(horizontal = 14.dp, vertical = 5.dp)
    ) {
        Text(text, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = NewsprintCream)
    }
}

package com.example.ui.screens

import android.app.ActivityManager
import android.content.Context
import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.domain.CareerState
import com.example.domain.CourseCatalog
import com.example.domain.GameSettings
import com.example.domain.RunMode
import com.example.domain.SteerAssist
import com.example.domain.formatRaceTime
import com.example.engine.CourseSpline
import com.example.engine.PhysicsEngine
import com.example.engine.TrailGLRenderer
import com.example.ui.components.ElevationProfileChart
import com.example.ui.components.ZinePrimaryButton
import com.example.ui.components.tornPaperShape
import com.example.ui.theme.AntonFontFamily
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.InkCharcoal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MutedStone
import com.example.ui.theme.NewsprintCream
import com.example.ui.theme.NewsprintPaper
import com.example.ui.theme.RaceVermilion

@Composable
fun PreRaceBriefingScreen(
    courseId: String,
    career: CareerState,
    settings: GameSettings,
    runMode: RunMode,
    assist: SteerAssist,
    onSetRunMode: (RunMode) -> Unit,
    onCycleAssist: () -> Unit,
    onStartRun: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val course = remember(courseId) { CourseCatalog.courseById(courseId) }
    val pb = career.pbFor(courseId, assist)
    var notesExpanded by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val glViewRef = remember { mutableStateOf<GLSurfaceView?>(null) }
    val useEs3 = remember(context) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        (am?.deviceConfigurationInfo?.reqGlEsVersion ?: 0) >= 0x30000
    }

    DisposableEffect(courseId) {
        onDispose { glViewRef.value?.onPause() }
    }

    Box(modifier = Modifier.fillMaxSize().background(InkCharcoal)) {
        // Live 3D trailhead preview background
        if (!isPreview) {
            AndroidView(
                factory = {
                    val spline = CourseSpline(course)
                    val physics = PhysicsEngine(spline, assist, career.upgrades)
                    val renderer = TrailGLRenderer(
                        spline = spline,
                        physics = physics,
                        quality = settings.graphicsQuality,
                        previewOnly = true,
                        useEs3 = useEs3
                    )
                    GLSurfaceView(context).apply {
                        setEGLContextClientVersion(if (useEs3) 3 else 2)
                        setRenderer(renderer)
                        renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                        glViewRef.value = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Subtle vignette for text contrast
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(InkCharcoal.copy(alpha = 0.42f), Color.Transparent, InkCharcoal.copy(alpha = 0.72f))
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp)
        ) {
            val isWide = maxWidth >= 600.dp
            val shortHeight = maxHeight < 480.dp

            // Back button + series label top-left
            Row(
                modifier = Modifier.align(Alignment.TopStart),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.background(InkCharcoal.copy(alpha = 0.8f))) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("briefing_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = NewsprintCream)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = course.series.label,
                    fontFamily = AntonFontFamily,
                    fontSize = if (shortHeight) 16.sp else 18.sp,
                    color = NewsprintCream,
                    letterSpacing = 0.8.sp
                )
            }

            if (isWide) {
                // Left bottom trail title
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 8.dp, bottom = if (shortHeight) 6.dp else 10.dp)
                ) {
                    Text(
                        text = "${course.numberFormatted}   ${course.difficulty}  /  ${if (runMode == RunMode.RACE) "TIME TRIAL" else "FREE RUN"}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = NewsprintCream
                    )
                    Text(
                        text = course.name,
                        fontFamily = AntonFontFamily,
                        fontSize = if (shortHeight) 44.sp else 54.sp,
                        lineHeight = if (shortHeight) 42.sp else 52.sp,
                        color = NewsprintCream
                    )
                }

                // Right torn cream Start List sheet
                StartListCard(
                    course = course,
                    runMode = runMode,
                    assist = assist,
                    pbText = formatRaceTime(pb?.bestTimeMs ?: 0L),
                    notesExpanded = notesExpanded,
                    onToggleNotes = { notesExpanded = !notesExpanded },
                    onSetRunMode = onSetRunMode,
                    onCycleAssist = onCycleAssist,
                    onStartRun = onStartRun,
                    shortHeight = shortHeight,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(if (shortHeight) 330.dp else 340.dp)
                        .fillMaxHeight(if (shortHeight) 0.98f else 0.95f)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 56.dp),
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text(
                        text = "${course.numberFormatted}  ${course.difficulty}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = NewsprintCream
                    )
                    Text(
                        text = course.name,
                        fontFamily = AntonFontFamily,
                        fontSize = 40.sp,
                        color = NewsprintCream
                    )
                    Spacer(Modifier.height(10.dp))
                    StartListCard(
                        course = course,
                        runMode = runMode,
                        assist = assist,
                        pbText = formatRaceTime(pb?.bestTimeMs ?: 0L),
                        notesExpanded = notesExpanded,
                        onToggleNotes = { notesExpanded = !notesExpanded },
                        onSetRunMode = onSetRunMode,
                        onCycleAssist = onCycleAssist,
                        onStartRun = onStartRun,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun StartListCard(
    course: com.example.domain.CourseSpec,
    runMode: RunMode,
    assist: SteerAssist,
    pbText: String,
    notesExpanded: Boolean,
    onToggleNotes: () -> Unit,
    onSetRunMode: (RunMode) -> Unit,
    onCycleAssist: () -> Unit,
    onStartRun: () -> Unit,
    modifier: Modifier = Modifier,
    shortHeight: Boolean = false
) {
    Column(
        modifier = modifier
            .clip(tornPaperShape(seed = course.number * 7, jitterPx = 4.5f))
            .background(NewsprintPaper)
            .padding(if (shortHeight) 14.dp else 20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "APEX DESCENT",
                    fontFamily = AntonFontFamily,
                    fontSize = if (shortHeight) 18.sp else 20.sp,
                    color = InkCharcoal
                )
                Text(
                    text = "START LIST / ${course.numberFormatted}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = InkCharcoal.copy(alpha = 0.72f)
                )
            }
            Spacer(Modifier.height(if (shortHeight) 6.dp else 12.dp))

            // RACE / PRACTICE segmented toggle
            Row(modifier = Modifier.fillMaxWidth().border(1.5.dp, InkCharcoal)) {
                RunMode.entries.forEach { mode ->
                    val selected = mode == runMode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("briefing_mode_${mode.name.lowercase()}")
                            .background(if (selected) InkCharcoal else Color.Transparent)
                            .clickable { onSetRunMode(mode) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.label,
                            fontFamily = AntonFontFamily,
                            fontSize = if (shortHeight) 15.sp else 16.sp,
                            color = if (selected) NewsprintCream else InkCharcoal
                        )
                    }
                }
            }

            Spacer(Modifier.height(if (shortHeight) 6.dp else 14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("PERSONAL BEST", fontFamily = JetBrainsMonoFontFamily, fontSize = if (shortHeight) 10.sp else 11.sp, color = InkCharcoal.copy(alpha = 0.7f))
                Text(pbText, fontFamily = JetBrainsMonoFontFamily, fontSize = if (shortHeight) 11.sp else 12.sp, fontWeight = FontWeight.Bold, color = InkCharcoal)
            }
            Spacer(Modifier.height(if (shortHeight) 2.dp else 6.dp))
            ElevationProfileChart(
                profile = course.elevationProfile,
                progress = 0f,
                height = if (shortHeight) 40.dp else 58.dp
            )
            Spacer(Modifier.height(if (shortHeight) 4.dp else 8.dp))

            // Stats row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(course.lengthKmFormatted, fontFamily = AntonFontFamily, fontSize = if (shortHeight) 16.sp else 19.sp, color = InkCharcoal)
                Text("↓ ${course.dropMeters} M", fontFamily = AntonFontFamily, fontSize = if (shortHeight) 16.sp else 19.sp, color = InkCharcoal)
                Text("${course.jumpCount} JUMPS", fontFamily = AntonFontFamily, fontSize = if (shortHeight) 16.sp else 19.sp, color = InkCharcoal)
            }

            Spacer(Modifier.height(if (shortHeight) 4.dp else 10.dp))
            HorizontalDivider(color = InkCharcoal.copy(alpha = 0.25f))

            // Expandable course notes
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("briefing_notes_toggle")
                    .clickable(onClick = onToggleNotes)
                    .padding(vertical = if (shortHeight) 4.dp else 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("COURSE NOTES", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = InkCharcoal)
                Icon(
                    imageVector = if (notesExpanded) Icons.Filled.Remove else Icons.Filled.Add,
                    contentDescription = "Toggle notes",
                    tint = InkCharcoal,
                    modifier = Modifier.size(18.dp)
                )
            }
            AnimatedVisibility(visible = notesExpanded) {
                Column(modifier = Modifier.padding(bottom = 6.dp)) {
                    course.courseNotes.forEach { note ->
                        Text(
                            text = "• $note",
                            fontFamily = BarlowCondensedFontFamily,
                            fontSize = 14.sp,
                            color = InkCharcoal.copy(alpha = 0.85f),
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = InkCharcoal.copy(alpha = 0.25f))

            // Steer assist selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("briefing_assist_button")
                    .clickable(onClick = onCycleAssist)
                    .padding(vertical = if (shortHeight) 4.dp else 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("STEER ASSIST", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = InkCharcoal)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = assist.shortLabel,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (assist == SteerAssist.MANUAL) RaceVermilion else InkCharcoal
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = InkCharcoal,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(if (shortHeight) 6.dp else 10.dp))
        ZinePrimaryButton(
            text = "START RUN",
            onClick = onStartRun,
            minHeight = if (shortHeight) 48.dp else 52.dp,
            fontSize = if (shortHeight) 17.sp else 19.sp,
            testTag = "briefing_start_run_button",
            modifier = Modifier.fillMaxWidth()
        )
    }
}

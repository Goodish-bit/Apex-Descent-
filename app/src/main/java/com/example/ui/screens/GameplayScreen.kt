package com.example.ui.screens

import android.app.ActivityManager
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PedalBike
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.domain.CareerState
import com.example.domain.ControlInput
import com.example.domain.CourseCatalog
import com.example.domain.GameSettings
import com.example.domain.PhysicsSnapshot
import com.example.domain.RunMode
import com.example.domain.SteerAssist
import com.example.domain.formatAirTime
import com.example.domain.formatRaceTime
import com.example.engine.CourseSpline
import com.example.engine.PhysicsEngine
import com.example.engine.ProceduralAudioEngine
import com.example.engine.TrailGLRenderer
import com.example.ui.components.BikeCockpitOverlay
import com.example.ui.components.ElevationProfileChart
import com.example.ui.components.ZineCreamButton
import com.example.ui.components.ZinePrimaryButton
import com.example.ui.theme.AntonFontFamily
import com.example.ui.theme.InkCharcoal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NewsprintCream
import com.example.ui.theme.RaceVermilion
import com.example.ui.theme.TrailAmber
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun GameplayScreen(
    courseId: String,
    runMode: RunMode,
    assist: SteerAssist,
    career: CareerState,
    settings: GameSettings,
    externalControl: ControlInput,
    pauseToggleEvent: Int,
    onFinish: (rawTimeMs: Long, topSpeedKmh: Float, longestAirMs: Long, recoveries: Int) -> Unit,
    onQuitToMenu: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val isPreview = LocalInspectionMode.current
    val course = remember(courseId) { CourseCatalog.courseById(courseId) }
    val spline = remember(courseId) { CourseSpline(course) }
    val physics = remember(courseId, assist, career.upgrades, settings.steerSensitivity) {
        PhysicsEngine(spline, assist, career.upgrades, settings.steerSensitivity)
    }
    val audio = remember { ProceduralAudioEngine() }

    var snapshot by remember { mutableStateOf(PhysicsSnapshot(totalLengthMeters = course.lengthMeters.toFloat())) }
    var isPaused by remember { mutableStateOf(false) }
    var finishReported by remember { mutableStateOf(false) }

    // Touch inputs (combined with physical gamepad/keyboard externalControl)
    var touchSteer by remember { mutableFloatStateOf(0f) }
    var touchPedal by remember { mutableStateOf(false) }
    var touchBrake by remember { mutableStateOf(false) }
    var touchSkid by remember { mutableStateOf(false) }

    val glViewRef = remember { mutableStateOf<GLSurfaceView?>(null) }
    val useEs3 = remember(context) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        (am?.deviceConfigurationInfo?.reqGlEsVersion ?: 0) >= 0x30000
    }
    val paintColor = remember(career.framePaintId) {
        val c = CourseCatalog.paintById(career.framePaintId).color
        floatArrayOf(c.red, c.green, c.blue)
    }
    val gloveColor = remember(career.riderGear.glovesColorId) {
        val c = CourseCatalog.glovesById(career.riderGear.glovesColorId).color
        floatArrayOf(c.red, c.green, c.blue)
    }
    val jerseyColor = remember(career.riderGear.jerseyColorId) {
        val c = CourseCatalog.jerseyById(career.riderGear.jerseyColorId).color
        floatArrayOf(c.red, c.green, c.blue)
    }

    val renderer = remember(spline, physics, settings.graphicsQuality, career.framePaintId, career.riderGear.glovesColorId, career.riderGear.jerseyColorId, career.upgrades.forkLevel, useEs3) {
        TrailGLRenderer(
            spline = spline,
            physics = physics,
            quality = settings.graphicsQuality,
            previewOnly = false,
            onSnapshot = { snap ->
                view.post {
                    snapshot = snap
                    audio.updateState(
                        speedKmh = snap.speedKmh,
                        skidIntensity = snap.skidIntensity,
                        isAirborne = snap.isAirborne,
                        isPedaling = snap.isPedaling,
                        isPaused = isPaused
                    )
                    if (snap.finished && !finishReported) {
                        finishReported = true
                        onFinish(snap.elapsedMs, snap.topSpeedKmh, snap.longestAirMs, snap.recoveries)
                    }
                }
            },
            onAudioEvents = { ev ->
                if (ev.countdownTick >= 0) audio.triggerCountdown(ev.countdownTick)
                if (ev.jumpLaunch) {
                    audio.triggerJump()
                }
                if (ev.landingImpact > 0f) {
                    audio.triggerLanding(ev.landingImpact)
                    if (settings.hapticsEnabled && ev.landingImpact > 0.35f) {
                        view.post { view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK) }
                    }
                }
                if (ev.crash) {
                    audio.triggerCrash()
                    if (settings.hapticsEnabled) {
                        view.post { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }
                    }
                }
                if (ev.finish) {
                    audio.triggerFinish()
                }
            },
            framePaintColor = paintColor,
            gloveColor = gloveColor,
            jerseyColor = jerseyColor,
            forkLevel = career.upgrades.forkLevel,
            useEs3 = useEs3
        )
    }

    // Push combined touch + gamepad input to GL thread every update
    LaunchedEffect(touchSteer, touchPedal, touchBrake, touchSkid, externalControl, isPaused) {
        val combinedSteer = if (abs(touchSteer) > 0.04f) touchSteer else externalControl.steer
        val combinedPedal = if (touchPedal) 1f else externalControl.pedal
        val combinedBrake = if (touchBrake) 1f else externalControl.brake
        val combinedSkid = touchSkid || externalControl.skid
        renderer.currentInput = ControlInput(
            steer = combinedSteer.coerceIn(-1f, 1f),
            pedal = combinedPedal.coerceIn(0f, 1f),
            brake = combinedBrake.coerceIn(0f, 1f),
            skid = combinedSkid
        )
        renderer.isPaused = isPaused
    }

    LaunchedEffect(pauseToggleEvent) {
        if (pauseToggleEvent > 0 && !finishReported) {
            isPaused = !isPaused
        }
    }

    LaunchedEffect(settings.sfxEnabled, settings.sfxVolume) {
        audio.configure(settings.sfxEnabled, settings.sfxVolume)
    }

    DisposableEffect(courseId) {
        audio.configure(settings.sfxEnabled, settings.sfxVolume)
        audio.start()
        onDispose {
            audio.stop()
            glViewRef.value?.onPause()
        }
    }

    BackHandler {
        isPaused = !isPaused
    }

    Box(modifier = Modifier.fillMaxSize().background(InkCharcoal)) {
        // Real-time 3D OpenGL ES Trail Surface
        if (!isPreview) {
            AndroidView(
                factory = {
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

        // Articulated first-person bike cockpit overlay
        BikeCockpitOverlay(
            snapshot = snapshot,
            riderGear = career.riderGear,
            framePaintId = career.framePaintId,
            forkLevel = career.upgrades.forkLevel
        )

        // HUD Layer
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            val compact = maxWidth < 600.dp
            val shortHeight = maxHeight < 480.dp

            // TOP-LEFT: Course badge, timer, meters remaining
            Column(modifier = Modifier.align(Alignment.TopStart)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .background(RaceVermilion)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(course.numberFormatted, fontFamily = AntonFontFamily, fontSize = 13.sp, color = InkCharcoal)
                    }
                    Text(
                        text = "${course.name.split(" ").first()} | S${snapshot.sectorIndex}/3",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = NewsprintCream,
                        modifier = Modifier
                            .background(InkCharcoal.copy(alpha = 0.7f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.height(if (shortHeight) 1.dp else 2.dp))
                Text(
                    text = formatRaceTime(snapshot.elapsedMs),
                    fontFamily = AntonFontFamily,
                    fontSize = if (compact || shortHeight) 30.sp else 36.sp,
                    color = NewsprintCream,
                    letterSpacing = 0.8.sp
                )
                val remaining = (course.lengthMeters - snapshot.distanceMeters).coerceAtLeast(0f).roundToInt()
                Text(
                    text = "$remaining M TO GO",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = NewsprintCream.copy(alpha = 0.88f)
                )
            }

            // TOP-CENTER: Live elevation progress profile (hidden on very narrow portrait width)
            if (!compact) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .width(if (shortHeight) 210.dp else 240.dp)
                        .padding(top = if (shortHeight) 2.dp else 4.dp)
                ) {
                    ElevationProfileChart(
                        profile = course.elevationProfile,
                        progress = snapshot.progress,
                        lineColor = NewsprintCream,
                        fillColor = Color.Transparent,
                        dotColor = RaceVermilion,
                        height = if (shortHeight) 34.dp else 42.dp
                    )
                }
            }

            // TOP-RIGHT: Speed km/h + Pause
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = snapshot.speedKmh.roundToInt().toString().padStart(2, '0'),
                        fontFamily = AntonFontFamily,
                        fontSize = if (compact || shortHeight) 30.sp else 36.sp,
                        lineHeight = if (shortHeight) 28.sp else 32.sp,
                        color = NewsprintCream
                    )
                    Text(
                        text = "km/h",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = NewsprintCream.copy(alpha = 0.82f)
                    )
                }
                Box(
                    modifier = Modifier
                        .background(InkCharcoal.copy(alpha = 0.78f))
                        .border(1.dp, NewsprintCream.copy(alpha = 0.25f))
                ) {
                    IconButton(
                        onClick = { isPaused = true },
                        modifier = Modifier.testTag("hud_pause_button")
                    ) {
                        Icon(Icons.Filled.Pause, contentDescription = "Pause", tint = NewsprintCream)
                    }
                }
            }

            // Live airborne badge
            AnimatedVisibility(
                visible = snapshot.isAirborne && snapshot.airTimeMs > 220L,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = if (compact) 68.dp else if (shortHeight) 42.dp else 56.dp)
            ) {
                Box(
                    modifier = Modifier
                        .background(TrailAmber)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "AIR  ${formatAirTime(snapshot.airTimeMs)}",
                        fontFamily = AntonFontFamily,
                        fontSize = 16.sp,
                        color = InkCharcoal
                    )
                }
            }

            // Start countdown overlay
            if (snapshot.countdownSec > 0.05f && !isPaused) {
                val label = when {
                    snapshot.countdownSec > 2.0f -> "3"
                    snapshot.countdownSec > 1.0f -> "2"
                    snapshot.countdownSec > 0.25f -> "1"
                    else -> "DROP!"
                }
                Text(
                    text = label,
                    fontFamily = AntonFontFamily,
                    fontSize = if (shortHeight) 82.sp else 96.sp,
                    color = if (label == "DROP!") RaceVermilion else NewsprintCream,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            // Crash recovery overlay
            if (snapshot.isRecovering && !isPaused) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .background(InkCharcoal.copy(alpha = 0.88f))
                        .border(2.dp, RaceVermilion)
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("CRASH  +3.0 S PENALTY", fontFamily = AntonFontFamily, fontSize = 24.sp, color = RaceVermilion)
                    Text("RECOVERING ON TRAIL...", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = NewsprintCream)
                }
            }

            // BOTTOM-LEFT: Curved steering slider matching reference HUD
            CurvedSteerSlider(
                value = if (abs(touchSteer) > 0.04f) touchSteer else externalControl.steer,
                onValueChange = { touchSteer = it },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = if (shortHeight) 4.dp else 8.dp)
                    .width(if (compact) 170.dp else if (shortHeight) 196.dp else 210.dp)
                    .height(if (shortHeight) 70.dp else 84.dp)
                    .testTag("hud_steer_slider")
            )

            // BOTTOM-RIGHT: SKID / BRAKE / PEDAL multi-touch thumb buttons
            if (shortHeight && !compact) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    HoldThumbButton(
                        label = "SKID",
                        icon = Icons.Filled.RadioButtonChecked,
                        pressed = touchSkid || externalControl.skid,
                        activeColor = TrailAmber,
                        baseColor = InkCharcoal.copy(alpha = 0.78f),
                        textColor = NewsprintCream,
                        onPressedChange = { touchSkid = it },
                        modifier = Modifier
                            .width(64.dp)
                            .height(64.dp)
                            .testTag("hud_skid_button")
                    )
                    HoldThumbButton(
                        label = "BRAKE",
                        icon = Icons.Filled.RotateLeft,
                        pressed = touchBrake || externalControl.brake > 0.2f,
                        activeColor = NewsprintCream,
                        baseColor = InkCharcoal.copy(alpha = 0.80f),
                        textColor = NewsprintCream,
                        onPressedChange = { touchBrake = it },
                        modifier = Modifier
                            .size(72.dp)
                            .testTag("hud_brake_button")
                    )
                    HoldThumbButton(
                        label = "PEDAL",
                        icon = Icons.Filled.PedalBike,
                        pressed = touchPedal || externalControl.pedal > 0.2f,
                        activeColor = RaceVermilion.copy(alpha = 1f),
                        baseColor = RaceVermilion.copy(alpha = 0.90f),
                        textColor = InkCharcoal,
                        onPressedChange = { touchPedal = it },
                        modifier = Modifier
                            .size(84.dp)
                            .testTag("hud_pedal_button")
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 6.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HoldThumbButton(
                        label = "SKID",
                        icon = Icons.Filled.RadioButtonChecked,
                        pressed = touchSkid || externalControl.skid,
                        activeColor = TrailAmber,
                        baseColor = InkCharcoal.copy(alpha = 0.78f),
                        textColor = NewsprintCream,
                        onPressedChange = { touchSkid = it },
                        modifier = Modifier
                            .width(if (compact) 108.dp else 128.dp)
                            .height(54.dp)
                            .testTag("hud_skid_button")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HoldThumbButton(
                            label = "BRAKE",
                            icon = Icons.Filled.RotateLeft,
                            pressed = touchBrake || externalControl.brake > 0.2f,
                            activeColor = NewsprintCream,
                            baseColor = InkCharcoal.copy(alpha = 0.80f),
                            textColor = NewsprintCream,
                            onPressedChange = { touchBrake = it },
                            modifier = Modifier
                                .size(if (compact) 74.dp else 86.dp)
                                .testTag("hud_brake_button")
                        )
                        HoldThumbButton(
                            label = "PEDAL",
                            icon = Icons.Filled.PedalBike,
                            pressed = touchPedal || externalControl.pedal > 0.2f,
                            activeColor = RaceVermilion.copy(alpha = 1f),
                            baseColor = RaceVermilion.copy(alpha = 0.90f),
                            textColor = InkCharcoal,
                            onPressedChange = { touchPedal = it },
                            modifier = Modifier
                                .size(if (compact) 84.dp else 96.dp)
                                .testTag("hud_pedal_button")
                        )
                    }
                }
            }
        }

        // Pause Overlay
        if (isPaused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(InkCharcoal.copy(alpha = 0.82f))
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .width(320.dp)
                        .background(InkCharcoal)
                        .border(2.dp, RaceVermilion)
                        .padding(horizontal = 22.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("PAUSED", fontFamily = AntonFontFamily, fontSize = 32.sp, color = NewsprintCream)
                    Text("${course.numberFormatted}  ${course.name}  /  ${runMode.label}", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = RaceVermilion)
                    Spacer(Modifier.height(2.dp))
                    ZinePrimaryButton(
                        text = "RESUME",
                        showArrow = false,
                        minHeight = 48.dp,
                        testTag = "pause_resume_button",
                        onClick = { isPaused = false },
                        modifier = Modifier.fillMaxWidth()
                    )
                    ZineCreamButton(
                        text = "RESTART RUN",
                        minHeight = 48.dp,
                        testTag = "pause_restart_button",
                        onClick = {
                            physics.reset()
                            finishReported = false
                            isPaused = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    ZineCreamButton(
                        text = "QUIT TO TRAILS",
                        minHeight = 48.dp,
                        testTag = "pause_quit_button",
                        onClick = onQuitToMenu,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun CurvedSteerSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val updateFromX: (Float) -> Unit = { x ->
                        val norm = ((x / size.width.coerceAtLeast(1)) * 2f - 1f).coerceIn(-1f, 1f)
                        onValueChange(norm)
                    }
                    updateFromX(down.position.x)
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change != null && change.pressed) {
                            updateFromX(change.position.x)
                            change.consume()
                        } else break
                    } while (event.changes.any { it.id == down.id && it.pressed })
                    onValueChange(0f)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val baseY = h * 0.62f

            // Arc track line
            val arcPath = Path().apply {
                for (i in 0..24) {
                    val u = (i / 24f) * 2f - 1f
                    val px = cx + u * (w * 0.44f)
                    val py = baseY + (u * u) * (h * 0.28f)
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
            }
            drawPath(arcPath, color = NewsprintCream.copy(alpha = 0.72f), style = Stroke(width = 3f, cap = StrokeCap.Round))

            // Tick marks
            for (i in -6..6) {
                val u = i / 6f
                val px = cx + u * (w * 0.44f)
                val py = baseY + (u * u) * (h * 0.28f)
                val len = if (i % 3 == 0) 14f else 8f
                drawLine(
                    color = NewsprintCream.copy(alpha = 0.85f),
                    start = Offset(px, py - len),
                    end = Offset(px, py + 2f),
                    strokeWidth = if (i == 0) 3.5f else 2f
                )
            }

            // Draggable steering knob
            val u = value.coerceIn(-1f, 1f)
            val kx = cx + u * (w * 0.42f)
            val ky = baseY + (u * u) * (h * 0.28f)
            drawCircle(color = InkCharcoal.copy(alpha = 0.68f), radius = 28f, center = Offset(kx, ky))
            drawCircle(color = NewsprintCream, radius = 24f, center = Offset(kx, ky))
            drawCircle(color = RaceVermilion, radius = 24f, center = Offset(kx, ky), style = Stroke(width = 3.5f))
            // Three grip bars inside knob
            for (dx in listOf(-6f, 0f, 6f)) {
                drawLine(
                    color = InkCharcoal,
                    start = Offset(kx + dx, ky - 8f),
                    end = Offset(kx + dx, ky + 8f),
                    strokeWidth = 2.8f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun HoldThumbButton(
    label: String,
    icon: ImageVector,
    pressed: Boolean,
    activeColor: Color,
    baseColor: Color,
    textColor: Color,
    onPressedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (pressed) activeColor else baseColor
    val fg = if (pressed && activeColor == NewsprintCream) InkCharcoal else textColor

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .border(1.5.dp, if (pressed) NewsprintCream else NewsprintCream.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    onPressedChange(true)
                    down.consume()
                    do {
                        val event = awaitPointerEvent()
                        val active = event.changes.any { it.id == down.id && it.pressed }
                        if (!active) break
                    } while (true)
                    onPressedChange(false)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(imageVector = icon, contentDescription = label, tint = fg, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(2.dp))
            Text(text = label, fontFamily = AntonFontFamily, fontSize = 14.sp, color = fg, letterSpacing = 0.6.sp)
        }
    }
}

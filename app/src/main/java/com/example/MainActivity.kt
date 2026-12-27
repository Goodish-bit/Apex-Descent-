package com.example

import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.ScreenRoute
import com.example.ui.components.ZineToastBanner
import com.example.ui.screens.GarageScreen
import com.example.ui.screens.GameplayScreen
import com.example.ui.screens.HowToRideDialog
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.PreRaceBriefingScreen
import com.example.ui.screens.RaceResultsScreen
import com.example.ui.screens.RiderProfileScreen
import com.example.ui.screens.SeriesSelectScreen
import com.example.ui.screens.SettingsDialog
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.WorldAtlasScreen
import com.example.ui.theme.ApexDescentTheme
import com.example.viewmodel.ApexViewModel
import kotlinx.coroutines.delay
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    private val viewModel: ApexViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        refreshConnectedController()

        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.statusBars())
        }

        setContent {
            ApexDescentTheme {
                val stack by viewModel.backStack.collectAsStateWithLifecycle()
                val route = stack.lastOrNull() ?: ScreenRoute.Splash
                val career by viewModel.careerState.collectAsStateWithLifecycle()
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val runMode by viewModel.selectedRunMode.collectAsStateWithLifecycle()
                val assistOverride by viewModel.selectedAssistOverride.collectAsStateWithLifecycle()
                val authUser by viewModel.authUser.collectAsStateWithLifecycle()
                val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
                val showSettings by viewModel.showSettings.collectAsStateWithLifecycle()
                val showHowTo by viewModel.showHowToRide.collectAsStateWithLifecycle()
                val controllerName by viewModel.controllerName.collectAsStateWithLifecycle()
                val externalControl by viewModel.externalControl.collectAsStateWithLifecycle()
                val pauseEvent by viewModel.pauseToggleEvent.collectAsStateWithLifecycle()
                val banner by viewModel.statusBanner.collectAsStateWithLifecycle()

                LaunchedEffect(banner) {
                    if (banner != null) {
                        delay(2600L)
                        viewModel.clearStatusBanner()
                    }
                }

                // Keep screen awake during active downhill runs
                LaunchedEffect(route) {
                    if (route is ScreenRoute.Gameplay) {
                        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    when (route) {
                        is ScreenRoute.Splash -> SplashScreen(
                            onStart = { viewModel.navigateTo(ScreenRoute.MainMenu, replaceTop = true) }
                        )

                        is ScreenRoute.MainMenu -> MainMenuScreen(
                            onNavigate = { viewModel.navigateTo(it) },
                            onOpenSettings = { viewModel.openSettings(true) },
                            onOpenHowToRide = { viewModel.openHowToRide(true) },
                            credits = career.credits,
                            controllerName = controllerName
                        )

                        is ScreenRoute.SeriesSelect -> SeriesSelectScreen(
                            initialSeries = route.initialSeries,
                            career = career,
                            onNavigate = { viewModel.navigateTab(it) },
                            onOpenCourse = { id -> viewModel.navigateTo(ScreenRoute.PreRaceBriefing(id)) },
                            onUnlockCourse = { id -> viewModel.unlockCourse(id) },
                            onOpenSettings = { viewModel.openSettings(true) },
                            onBack = { viewModel.goBack() }
                        )

                        is ScreenRoute.WorldAtlas -> WorldAtlasScreen(
                            career = career,
                            onNavigate = { viewModel.navigateTab(it) },
                            onOpenCourse = { id -> viewModel.navigateTo(ScreenRoute.PreRaceBriefing(id)) },
                            onUnlockCourse = { id -> viewModel.unlockCourse(id) },
                            onOpenSettings = { viewModel.openSettings(true) },
                            onBack = { viewModel.goBack() }
                        )

                        is ScreenRoute.PreRaceBriefing -> PreRaceBriefingScreen(
                            courseId = route.courseId,
                            career = career,
                            settings = settings,
                            runMode = runMode,
                            assist = assistOverride ?: settings.defaultAssist,
                            onSetRunMode = { viewModel.setRunMode(it) },
                            onCycleAssist = { viewModel.cycleBriefingAssist() },
                            onStartRun = {
                                viewModel.navigateTo(
                                    ScreenRoute.Gameplay(
                                        courseId = route.courseId,
                                        runMode = runMode,
                                        assist = assistOverride ?: settings.defaultAssist
                                    )
                                )
                            },
                            onBack = { viewModel.goBack() }
                        )

                        is ScreenRoute.Gameplay -> GameplayScreen(
                            courseId = route.courseId,
                            runMode = route.runMode,
                            assist = route.assist,
                            career = career,
                            settings = settings,
                            externalControl = externalControl,
                            pauseToggleEvent = pauseEvent,
                            onFinish = { rawMs, topSpd, airMs, rec ->
                                viewModel.finishRace(
                                    courseId = route.courseId,
                                    runMode = route.runMode,
                                    assist = route.assist,
                                    rawTimeMs = rawMs,
                                    topSpeedKmh = topSpd,
                                    longestAirMs = airMs,
                                    recoveries = rec
                                )
                            },
                            onQuitToMenu = { viewModel.navigateTab(ScreenRoute.SeriesSelect()) }
                        )

                        is ScreenRoute.RaceResults -> RaceResultsScreen(
                            result = route.result,
                            onRideAgain = {
                                viewModel.navigateTo(
                                    ScreenRoute.Gameplay(
                                        courseId = route.result.courseId,
                                        runMode = route.result.runMode,
                                        assist = route.result.assistLevel
                                    ),
                                    replaceTop = true
                                )
                            },
                            onOpenTrails = { viewModel.navigateTab(ScreenRoute.SeriesSelect()) },
                            onMainMenu = { viewModel.navigateTo(ScreenRoute.MainMenu, replaceTop = true) }
                        )

                        is ScreenRoute.Garage -> GarageScreen(
                            career = career,
                            onNavigate = { viewModel.navigateTab(it) },
                            onUpgrade = { viewModel.upgradeBike(it) },
                            onSelectPaint = { viewModel.selectFramePaint(it) },
                            onOpenSettings = { viewModel.openSettings(true) },
                            onBack = { viewModel.goBack() }
                        )

                        is ScreenRoute.RiderProfile -> RiderProfileScreen(
                            career = career,
                            authUser = authUser,
                            isSyncing = isSyncing,
                            onNavigate = { viewModel.navigateTab(it) },
                            onOpenCourse = { id -> viewModel.navigateTo(ScreenRoute.PreRaceBriefing(id)) },
                            onUpdateGear = { viewModel.updateRiderGear(it) },
                            onSignInGoogle = { ctx -> viewModel.signInWithGoogle(ctx) },
                            onSignOutGoogle = { ctx -> viewModel.signOutGoogle(ctx) },
                            onSyncNow = { viewModel.syncCloudNow() },
                            onOpenSettings = { viewModel.openSettings(true) },
                            onBack = { viewModel.goBack() }
                        )
                    }

                    // Transient status toast banner
                    AnimatedVisibility(
                        visible = banner != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .padding(top = 56.dp)
                    ) {
                        banner?.let { ZineToastBanner(message = it) }
                    }

                    if (showSettings) {
                        SettingsDialog(
                            settings = settings,
                            controllerName = controllerName,
                            onUpdate = { viewModel.updateSettings(it) },
                            onDismiss = { viewModel.openSettings(false) }
                        )
                    }

                    if (showHowTo) {
                        HowToRideDialog(onDismiss = { viewModel.openHowToRide(false) })
                    }
                }
            }
        }
    }

    private fun refreshConnectedController() {
        val ids = InputDevice.getDeviceIds()
        var found: String? = null
        for (id in ids) {
            val dev = InputDevice.getDevice(id) ?: continue
            val isGamepad = (dev.sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (dev.sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            if (isGamepad) {
                found = dev.name
                break
            }
        }
        viewModel.updateControllerInfo(found)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if ((event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK &&
            event.action == MotionEvent.ACTION_MOVE
        ) {
            viewModel.updateControllerInfo(event.device?.name)
            val rawX = event.getAxisValue(MotionEvent.AXIS_X)
            val steer = if (abs(rawX) > 0.12f) rawX else 0f
            val rTrigger = maxOf(
                event.getAxisValue(MotionEvent.AXIS_RTRIGGER),
                event.getAxisValue(MotionEvent.AXIS_GAS)
            ).coerceIn(0f, 1f)
            val lTrigger = maxOf(
                event.getAxisValue(MotionEvent.AXIS_LTRIGGER),
                event.getAxisValue(MotionEvent.AXIS_BRAKE)
            ).coerceIn(0f, 1f)

            viewModel.updateExternalControl {
                it.copy(
                    steer = steer,
                    pedal = if (rTrigger > 0.08f) rTrigger else 0f,
                    brake = if (lTrigger > 0.08f) lTrigger else 0f
                )
            }
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (event.repeatCount == 0 && (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD) {
            viewModel.updateControllerInfo(event.device?.name)
        }
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> {
                viewModel.updateExternalControl { it.copy(steer = -1f) }; true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> {
                viewModel.updateExternalControl { it.copy(steer = 1f) }; true
            }
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_R2 -> {
                viewModel.updateExternalControl { it.copy(pedal = 1f) }; true
            }
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_L2 -> {
                viewModel.updateExternalControl { it.copy(brake = 1f) }; true
            }
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_R1 -> {
                viewModel.updateExternalControl { it.copy(skid = true) }; true
            }
            KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ESCAPE -> {
                if (viewModel.currentRoute is ScreenRoute.Gameplay) {
                    viewModel.emitGamepadPause()
                    true
                } else super.onKeyDown(keyCode, event)
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A,
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> {
                viewModel.updateExternalControl { it.copy(steer = 0f) }; true
            }
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_R2 -> {
                viewModel.updateExternalControl { it.copy(pedal = 0f) }; true
            }
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_L2 -> {
                viewModel.updateExternalControl { it.copy(brake = 0f) }; true
            }
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_R1 -> {
                viewModel.updateExternalControl { it.copy(skid = false) }; true
            }
            else -> super.onKeyUp(keyCode, event)
        }
    }
}

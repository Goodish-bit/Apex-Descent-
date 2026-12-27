package com.example.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CareerRepository
import com.example.domain.BikeSlot
import com.example.domain.CareerState
import com.example.domain.ControlInput
import com.example.domain.CourseCatalog
import com.example.domain.GameSettings
import com.example.domain.RaceResult
import com.example.domain.RiderGear
import com.example.domain.RunMode
import com.example.domain.ScreenRoute
import com.example.domain.SteerAssist
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ApexViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    val repository = CareerRepository(application.applicationContext)

    val careerState: StateFlow<CareerState> = repository.careerStateFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = CareerState()
    )

    val settings: StateFlow<GameSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = GameSettings()
    )

    private val _backStack = MutableStateFlow<List<ScreenRoute>>(listOf(ScreenRoute.Splash))
    val backStack: StateFlow<List<ScreenRoute>> = _backStack.asStateFlow()

    val currentRoute: ScreenRoute get() = _backStack.value.lastOrNull() ?: ScreenRoute.Splash

    private val _showSettings = MutableStateFlow(false)
    val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

    private val _showHowToRide = MutableStateFlow(false)
    val showHowToRide: StateFlow<Boolean> = _showHowToRide.asStateFlow()

    private val _selectedRunMode = MutableStateFlow(RunMode.RACE)
    val selectedRunMode: StateFlow<RunMode> = _selectedRunMode.asStateFlow()

    private val _selectedAssistOverride = MutableStateFlow<SteerAssist?>(null)
    val selectedAssistOverride: StateFlow<SteerAssist?> = _selectedAssistOverride.asStateFlow()

    private val _authUser = MutableStateFlow<FirebaseUser?>(repository.cloudSync.currentUser)
    val authUser: StateFlow<FirebaseUser?> = _authUser.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    // Live physical gamepad / keyboard state
    private val _controllerName = MutableStateFlow<String?>(null)
    val controllerName: StateFlow<String?> = _controllerName.asStateFlow()

    private val _externalControl = MutableStateFlow(ControlInput())
    val externalControl: StateFlow<ControlInput> = _externalControl.asStateFlow()

    private val _pauseToggleEvent = MutableStateFlow(0)
    val pauseToggleEvent: StateFlow<Int> = _pauseToggleEvent.asStateFlow()

    private val authListener = FirebaseAuth.AuthStateListener { auth ->
        _authUser.value = auth.currentUser
    }

    init {
        repository.cloudSync.addAuthListener(authListener)
    }

    override fun onCleared() {
        repository.cloudSync.removeAuthListener(authListener)
        super.onCleared()
    }

    fun navigateTo(route: ScreenRoute, replaceTop: Boolean = false) {
        val list = _backStack.value.toMutableList()
        if (replaceTop && list.isNotEmpty()) {
            list[list.lastIndex] = route
        } else if (list.lastOrNull() != route) {
            list.add(route)
        }
        _backStack.value = list
    }

    fun navigateTab(route: ScreenRoute) {
        _backStack.value = listOf(ScreenRoute.MainMenu, route)
    }

    fun goBack(): Boolean {
        if (_showSettings.value) {
            _showSettings.value = false
            return true
        }
        if (_showHowToRide.value) {
            _showHowToRide.value = false
            return true
        }
        val list = _backStack.value
        if (list.size > 1) {
            _backStack.value = list.dropLast(1)
            return true
        }
        return false
    }

    fun setRunMode(mode: RunMode) {
        _selectedRunMode.value = mode
    }

    fun cycleBriefingAssist() {
        val current = _selectedAssistOverride.value ?: settings.value.defaultAssist
        _selectedAssistOverride.value = current.next()
    }

    fun effectiveAssist(): SteerAssist =
        _selectedAssistOverride.value ?: settings.value.defaultAssist

    fun openSettings(open: Boolean) {
        _showSettings.value = open
    }

    fun openHowToRide(open: Boolean) {
        _showHowToRide.value = open
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun postBanner(msg: String) {
        _statusBanner.value = msg
    }

    fun updateControllerInfo(name: String?) {
        _controllerName.value = name
    }

    fun updateExternalControl(update: (ControlInput) -> ControlInput) {
        _externalControl.value = update(_externalControl.value)
    }

    fun emitGamepadPause() {
        _pauseToggleEvent.value = _pauseToggleEvent.value + 1
    }

    fun finishRace(
        courseId: String,
        runMode: RunMode,
        assist: SteerAssist,
        rawTimeMs: Long,
        topSpeedKmh: Float,
        longestAirMs: Long,
        recoveries: Int
    ) {
        viewModelScope.launch {
            val result: RaceResult = repository.recordRaceFinish(
                courseId = courseId,
                runMode = runMode,
                assist = assist,
                rawTimeMs = rawTimeMs,
                topSpeedKmh = topSpeedKmh,
                longestAirMs = longestAirMs,
                recoveries = recoveries
            )
            navigateTo(ScreenRoute.RaceResults(result), replaceTop = true)
            if (_authUser.value != null) {
                repository.syncWithCloud()
            }
        }
    }

    fun upgradeBike(slot: BikeSlot) {
        viewModelScope.launch {
            val ok = repository.purchaseUpgrade(slot)
            _statusBanner.value = if (ok) {
                "${slot.label} upgraded"
            } else {
                val lvl = careerState.value.upgrades.levelOf(slot)
                if (lvl >= 5) "${slot.label} already maxed" else "Need ${CourseCatalog.upgradeCost(lvl)} CR"
            }
            if (ok && _authUser.value != null) {
                repository.syncWithCloud()
            }
        }
    }

    fun selectFramePaint(paintId: String) {
        viewModelScope.launch {
            repository.selectFramePaint(paintId)
            if (_authUser.value != null) repository.syncWithCloud()
        }
    }

    fun updateRiderGear(gear: RiderGear) {
        viewModelScope.launch {
            repository.updateRiderGear(gear)
            if (_authUser.value != null) repository.syncWithCloud()
        }
    }

    fun unlockCourse(courseId: String) {
        viewModelScope.launch {
            val ok = repository.unlockCourseWithCredits(courseId)
            val c = CourseCatalog.courseById(courseId)
            _statusBanner.value = if (ok) {
                "${c.name} unlocked"
            } else {
                "Need ${c.unlockCost} CR or finish previous trail"
            }
            if (ok && _authUser.value != null) repository.syncWithCloud()
        }
    }

    fun updateSettings(newSettings: GameSettings) {
        viewModelScope.launch {
            repository.updateSettings(newSettings)
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        _isSyncing.value = true
        repository.cloudSync.signInWithGoogle(
            activityContext = activityContext,
            scope = viewModelScope,
            onSuccess = {
                _authUser.value = repository.cloudSync.currentUser
                syncCloudNow()
            },
            onError = { msg ->
                _isSyncing.value = false
                _statusBanner.value = msg
            },
            onCancelled = {
                _isSyncing.value = false
                _statusBanner.value = "Google Sign-In cancelled"
            }
        )
    }

    fun signOutGoogle(activityContext: Context) {
        _isSyncing.value = true
        repository.cloudSync.signOut(activityContext, viewModelScope) {
            _authUser.value = null
            _isSyncing.value = false
            _statusBanner.value = "Signed out — playing offline"
        }
    }

    fun syncCloudNow() {
        if (_authUser.value == null) return
        viewModelScope.launch {
            _isSyncing.value = true
            val res = repository.syncWithCloud()
            _isSyncing.value = false
            _statusBanner.value = if (res.isSuccess) {
                "Cloud save synced"
            } else {
                "Offline — saved locally (${res.exceptionOrNull()?.localizedMessage ?: "sync skipped"})"
            }
        }
    }
}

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.CareerState
import com.example.domain.CourseCatalog
import com.example.domain.GameSettings
import com.example.domain.GraphicsQuality
import com.example.domain.RiderGear
import com.example.domain.ScreenRoute
import com.example.domain.SteerAssist
import com.example.domain.SwatchOption
import com.example.domain.formatRaceTime
import com.example.ui.components.ZineCreamButton
import com.example.ui.components.ZinePrimaryButton
import com.example.ui.components.ZineTopNavBar
import com.example.ui.components.halftoneDots
import com.example.ui.theme.AntonFontFamily
import com.example.ui.theme.AsphaltSlate
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.DividerLine
import com.example.ui.theme.InkCharcoal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MutedStone
import com.example.ui.theme.NewsprintCream
import com.example.ui.theme.RaceVermilion
import com.google.firebase.auth.FirebaseUser

@Composable
fun RiderProfileScreen(
    career: CareerState,
    authUser: FirebaseUser?,
    isSyncing: Boolean,
    onNavigate: (ScreenRoute) -> Unit,
    onOpenCourse: (String) -> Unit,
    onUpdateGear: (RiderGear) -> Unit,
    onSignInGoogle: (android.content.Context) -> Unit,
    onSignOutGoogle: (android.content.Context) -> Unit,
    onSyncNow: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var assistFilter by remember { mutableStateOf(SteerAssist.MANUAL) }
    var panelTab by remember { mutableIntStateOf(0) } // 0 = Personal Bests, 1 = Rider Gear & Cloud
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_hero_rider) else null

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
                activeRoute = ScreenRoute.RiderProfile,
                credits = career.credits,
                onSelectRoute = onNavigate,
                onOpenSettings = onOpenSettings,
                compact = compact,
                shortHeight = shortHeight
            )

            if (compact) {
                Column(modifier = Modifier.weight(1f).padding(horizontal = 16.dp)) {
                    RiderPanelTabs(panelTab, onSelect = { panelTab = it })
                    Spacer(Modifier.height(10.dp))
                    if (panelTab == 0) {
                        PersonalBestsSection(career, assistFilter, onAssistChange = { assistFilter = it }, onOpenCourse = onOpenCourse, modifier = Modifier.weight(1f))
                    } else {
                        RiderGearAndCloudSection(career, authUser, isSyncing, onUpdateGear, { onSignInGoogle(context) }, { onSignOutGoogle(context) }, onSyncNow, modifier = Modifier.weight(1f))
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    // Left halftone red rider portrait card
                    Box(
                        modifier = Modifier
                            .weight(0.38f)
                            .fillMaxHeight()
                            .background(RaceVermilion)
                            .halftoneDots(dotColor = InkCharcoal.copy(alpha = 0.14f), spacingPx = 18f, radiusPx = 2.4f)
                    ) {
                        AsyncImage(
                            model = R.drawable.img_hero_rider,
                            contentDescription = "Rider portrait",
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Column(modifier = Modifier.align(Alignment.TopStart).padding(16.dp)) {
                            Text("RIDER", fontFamily = AntonFontFamily, fontSize = 36.sp, color = InkCharcoal)
                            Text(
                                text = "${career.riderGear.callsign}  •  LVL ${career.riderLevel}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = InkCharcoal,
                                modifier = Modifier
                                    .background(NewsprintCream)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        // Live gear swatch strip at bottom
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .background(InkCharcoal.copy(alpha = 0.88f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MiniSwatchChip("HELMET", CourseCatalog.helmetById(career.riderGear.helmetColorId).color)
                            MiniSwatchChip("GOGGLES", CourseCatalog.gogglesById(career.riderGear.gogglesColorId).color)
                            MiniSwatchChip("JERSEY", CourseCatalog.jerseyById(career.riderGear.jerseyColorId).color)
                            MiniSwatchChip("GLOVES", CourseCatalog.glovesById(career.riderGear.glovesColorId).color)
                        }
                    }

                    // Right leaderboard / customization tabs
                    Column(modifier = Modifier.weight(0.62f).fillMaxHeight()) {
                        RiderPanelTabs(panelTab, onSelect = { panelTab = it })
                        Spacer(Modifier.height(if (shortHeight) 6.dp else 10.dp))
                        if (panelTab == 0) {
                            PersonalBestsSection(
                                career,
                                assistFilter,
                                onAssistChange = { assistFilter = it },
                                onOpenCourse = onOpenCourse,
                                shortHeight = shortHeight,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            RiderGearAndCloudSection(career, authUser, isSyncing, onUpdateGear, { onSignInGoogle(context) }, { onSignOutGoogle(context) }, onSyncNow, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RiderPanelTabs(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().border(1.dp, DividerLine),
        horizontalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        listOf("PERSONAL BESTS", "GEAR & CLOUD SYNC").forEachIndexed { idx, label ->
            val active = selected == idx
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("rider_tab_$idx")
                    .background(if (active) NewsprintCream else AsphaltSlate)
                    .clickable { onSelect(idx) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontFamily = AntonFontFamily,
                    fontSize = 15.sp,
                    color = if (active) InkCharcoal else MutedStone
                )
            }
        }
    }
}

@Composable
private fun PersonalBestsSection(
    career: CareerState,
    assistFilter: SteerAssist,
    onAssistChange: (SteerAssist) -> Unit,
    onOpenCourse: (String) -> Unit,
    modifier: Modifier = Modifier,
    shortHeight: Boolean = false
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "PERSONAL BESTS",
                fontFamily = AntonFontFamily,
                fontSize = if (shortHeight) 22.sp else 30.sp,
                color = NewsprintCream
            )
            Icon(
                Icons.Filled.Timer,
                contentDescription = null,
                tint = NewsprintCream,
                modifier = Modifier.size(if (shortHeight) 20.dp else 24.dp)
            )
        }
        Spacer(Modifier.height(if (shortHeight) 4.dp else 6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SteerAssist.entries.forEach { a ->
                val sel = a == assistFilter
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pb_filter_${a.name.lowercase()}")
                        .background(if (sel) NewsprintCream else Color.Transparent)
                        .border(1.dp, if (sel) NewsprintCream else DividerLine)
                        .clickable { onAssistChange(a) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(a.label, fontFamily = AntonFontFamily, fontSize = if (shortHeight) 14.sp else 15.sp, color = if (sel) InkCharcoal else NewsprintCream)
                }
            }
        }
        Spacer(Modifier.height(if (shortHeight) 4.dp else 8.dp))
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(CourseCatalog.indexSortedCourses, key = { it.id }) { c ->
                val pb = career.pbFor(c.id, assistFilter)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (c.id in career.unlockedCourseIds) onOpenCourse(c.id)
                        }
                        .padding(vertical = if (shortHeight) 5.dp else 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(c.numberFormatted, fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = RaceVermilion, modifier = Modifier.width(34.dp))
                    Text(c.name, fontFamily = AntonFontFamily, fontSize = if (shortHeight) 16.sp else 18.sp, color = NewsprintCream, modifier = Modifier.weight(1f))
                    Text(formatRaceTime(pb?.bestTimeMs ?: 0L), fontFamily = JetBrainsMonoFontFamily, fontSize = 13.sp, color = if (pb != null) NewsprintCream else MutedStone)
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MutedStone, modifier = Modifier.size(18.dp))
                }
                HorizontalDivider(color = DividerLine.copy(alpha = 0.6f))
            }
        }
        Text("RACE TIMES ONLY", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = MutedStone, modifier = Modifier.padding(vertical = if (shortHeight) 3.dp else 6.dp))
    }
}

@Composable
private fun RiderGearAndCloudSection(
    career: CareerState,
    authUser: FirebaseUser?,
    isSyncing: Boolean,
    onUpdateGear: (RiderGear) -> Unit,
    onSignInGoogle: () -> Unit,
    onSignOutGoogle: () -> Unit,
    onSyncNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    var callsignDraft by remember(career.riderGear.callsign) { mutableStateOf(career.riderGear.callsign) }

    Column(modifier = modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Callsign input
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = callsignDraft,
                onValueChange = { if (it.length <= 24) callsignDraft = it },
                label = { Text("RIDER CALLSIGN", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RaceVermilion,
                    unfocusedBorderColor = DividerLine,
                    focusedTextColor = NewsprintCream,
                    unfocusedTextColor = NewsprintCream,
                    focusedLabelColor = RaceVermilion,
                    unfocusedLabelColor = MutedStone
                ),
                modifier = Modifier.weight(1f).testTag("rider_callsign_input")
            )
            ZinePrimaryButton(
                text = "SAVE",
                showArrow = false,
                testTag = "rider_save_callsign_btn",
                onClick = { onUpdateGear(career.riderGear.copy(callsign = callsignDraft)) }
            )
        }

        GearSwatchRow("HELMET", CourseCatalog.helmetColors, career.riderGear.helmetColorId) {
            onUpdateGear(career.riderGear.copy(helmetColorId = it))
        }
        GearSwatchRow("GOGGLES", CourseCatalog.gogglesColors, career.riderGear.gogglesColorId) {
            onUpdateGear(career.riderGear.copy(gogglesColorId = it))
        }
        GearSwatchRow("JERSEY", CourseCatalog.jerseyColors, career.riderGear.jerseyColorId) {
            onUpdateGear(career.riderGear.copy(jerseyColorId = it))
        }
        GearSwatchRow("GLOVES", CourseCatalog.glovesColors, career.riderGear.glovesColorId) {
            onUpdateGear(career.riderGear.copy(glovesColorId = it))
        }

        HorizontalDivider(color = DividerLine)

        // Optional Google Cloud Save card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(AsphaltSlate)
                .border(1.dp, if (authUser != null) RaceVermilion.copy(alpha = 0.7f) else DividerLine)
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = if (authUser != null) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                    contentDescription = null,
                    tint = if (authUser != null) RaceVermilion else MutedStone,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (authUser != null) "CLOUD SAVE CONNECTED" else "OPTIONAL CLOUD SAVE",
                    fontFamily = AntonFontFamily,
                    fontSize = 18.sp,
                    color = NewsprintCream
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (authUser != null) {
                    "Signed in as ${authUser.email ?: authUser.displayName ?: "Google Rider"}. Career, upgrades, and PBs sync safely."
                } else {
                    "Your career is saved offline on this device. Sign in with Google anytime to back up and sync across devices."
                },
                fontFamily = BarlowCondensedFontFamily,
                fontSize = 14.sp,
                color = MutedStone
            )
            Spacer(Modifier.height(10.dp))
            if (authUser == null) {
                Button(
                    onClick = onSignInGoogle,
                    enabled = !isSyncing,
                    colors = ButtonDefaults.buttonColors(containerColor = NewsprintCream, contentColor = InkCharcoal),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("google_signin_button")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = InkCharcoal, strokeWidth = 2.dp)
                    } else {
                        Text("SIGN IN WITH GOOGLE", fontFamily = AntonFontFamily, fontSize = 16.sp)
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ZinePrimaryButton(
                        text = if (isSyncing) "SYNCING..." else "SYNC NOW",
                        showArrow = false,
                        enabled = !isSyncing,
                        testTag = "cloud_sync_now_btn",
                        onClick = onSyncNow,
                        modifier = Modifier.weight(1f)
                    )
                    ZineCreamButton(
                        text = "SIGN OUT",
                        testTag = "cloud_sign_out_btn",
                        onClick = onSignOutGoogle,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun GearSwatchRow(
    label: String,
    options: List<SwatchOption>,
    selectedId: String,
    onSelect: (String) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = MutedStone, modifier = Modifier.width(74.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(options, key = { it.id }) { opt ->
                val sel = opt.id == selectedId
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("gear_${label.lowercase()}_${opt.id}")
                        .clickable { onSelect(opt.id) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(opt.color)
                            .border(if (sel) 2.5.dp else 1.dp, if (sel) NewsprintCream else DividerLine, CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniSwatchChip(label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(color).border(1.dp, NewsprintCream, CircleShape))
        Spacer(Modifier.height(2.dp))
        Text(label, fontFamily = JetBrainsMonoFontFamily, fontSize = 8.sp, color = NewsprintCream)
    }
}

@Composable
fun SettingsDialog(
    settings: GameSettings,
    controllerName: String?,
    onUpdate: (GameSettings) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .background(InkCharcoal)
                .border(2.dp, RaceVermilion)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            val twoColumn = maxWidth >= 560.dp

            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("SETTINGS", fontFamily = AntonFontFamily, fontSize = 24.sp, color = NewsprintCream)
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("settings_close_button")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = NewsprintCream)
                    }
                }

                if (twoColumn) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ControllerStatusBadge(controllerName)
                            GraphicsQualitySelector(settings, onUpdate)
                            SteerAssistSelector(settings, onUpdate)
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AudioHapticsAndSensitivity(settings, onUpdate)
                        }
                    }
                } else {
                    ControllerStatusBadge(controllerName)
                    GraphicsQualitySelector(settings, onUpdate)
                    SteerAssistSelector(settings, onUpdate)
                    AudioHapticsAndSensitivity(settings, onUpdate)
                }
            }
        }
    }
}

@Composable
private fun ControllerStatusBadge(controllerName: String?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AsphaltSlate)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Filled.Gamepad, contentDescription = null, tint = if (controllerName != null) RaceVermilion else MutedStone)
        Column {
            Text(
                text = if (controllerName != null) "CONTROLLER CONNECTED" else "NO GAMEPAD DETECTED",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = NewsprintCream
            )
            Text(
                text = controllerName ?: "Pair a Bluetooth/USB controller anytime for analog steering & triggers.",
                fontFamily = BarlowCondensedFontFamily,
                fontSize = 13.sp,
                color = MutedStone
            )
        }
    }
}

@Composable
private fun GraphicsQualitySelector(settings: GameSettings, onUpdate: (GameSettings) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("GRAPHICS QUALITY", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = MutedStone)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GraphicsQuality.entries.forEach { q ->
                val sel = q == settings.graphicsQuality
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .background(if (sel) RaceVermilion else AsphaltSlate)
                        .clickable { onUpdate(settings.copy(graphicsQuality = q)) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(q.label.take(7), fontFamily = AntonFontFamily, fontSize = 13.sp, color = if (sel) InkCharcoal else NewsprintCream)
                }
            }
        }
    }
}

@Composable
private fun SteerAssistSelector(settings: GameSettings, onUpdate: (GameSettings) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("DEFAULT STEER ASSIST", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = MutedStone)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SteerAssist.entries.forEach { a ->
                val sel = a == settings.defaultAssist
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .background(if (sel) NewsprintCream else AsphaltSlate)
                        .clickable { onUpdate(settings.copy(defaultAssist = a)) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(a.label, fontFamily = AntonFontFamily, fontSize = 14.sp, color = if (sel) InkCharcoal else NewsprintCream)
                }
            }
        }
    }
}

@Composable
private fun AudioHapticsAndSensitivity(settings: GameSettings, onUpdate: (GameSettings) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("AUDIO EFFECTS (SYNTH)", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = NewsprintCream)
            Switch(
                checked = settings.sfxEnabled,
                onCheckedChange = { onUpdate(settings.copy(sfxEnabled = it)) },
                colors = SwitchDefaults.colors(checkedThumbColor = InkCharcoal, checkedTrackColor = RaceVermilion)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("HAPTIC FEEDBACK", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = NewsprintCream)
            Switch(
                checked = settings.hapticsEnabled,
                onCheckedChange = { onUpdate(settings.copy(hapticsEnabled = it)) },
                colors = SwitchDefaults.colors(checkedThumbColor = InkCharcoal, checkedTrackColor = RaceVermilion)
            )
        }
        Text(
            "STEERING SENSITIVITY  ${String.format(java.util.Locale.US, "%.1fx", settings.steerSensitivity)}",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            color = MutedStone
        )
        Slider(
            value = settings.steerSensitivity,
            onValueChange = { onUpdate(settings.copy(steerSensitivity = it)) },
            valueRange = 0.6f..1.5f,
            colors = SliderDefaults.colors(thumbColor = RaceVermilion, activeTrackColor = RaceVermilion)
        )
    }
}

@Composable
fun HowToRideDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .background(NewsprintCream)
                .padding(horizontal = 22.dp, vertical = 16.dp)
        ) {
            val twoColumn = maxWidth >= 560.dp

            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("HOW TO RIDE", fontFamily = AntonFontFamily, fontSize = 24.sp, color = InkCharcoal)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = InkCharcoal)
                    }
                }
                if (twoColumn) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            TouchControlsGuide()
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            GamepadControlsGuide()
                        }
                    }
                } else {
                    TouchControlsGuide()
                    HorizontalDivider(color = InkCharcoal.copy(alpha = 0.25f))
                    GamepadControlsGuide()
                }
                Spacer(Modifier.height(4.dp))
                ZinePrimaryButton(
                    text = "GOT IT",
                    onClick = onDismiss,
                    showArrow = false,
                    minHeight = 48.dp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun TouchControlsGuide() {
    Text("TOUCH CONTROLS", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = RaceVermilion)
    Text("• Drag the bottom-left STEER SLIDER to carve berms and dodge rocks.", fontFamily = BarlowCondensedFontFamily, fontSize = 15.sp, color = InkCharcoal)
    Text("• Hold PEDAL (red) out of gates and on flats to build top speed.", fontFamily = BarlowCondensedFontFamily, fontSize = 15.sp, color = InkCharcoal)
    Text("• Hold BRAKE before tight corners to shift weight forward and scrub speed.", fontFamily = BarlowCondensedFontFamily, fontSize = 15.sp, color = InkCharcoal)
    Text("• Tap/hold SKID to kick the rear tire loose and snap switchbacks fast.", fontFamily = BarlowCondensedFontFamily, fontSize = 15.sp, color = InkCharcoal)
}

@Composable
private fun GamepadControlsGuide() {
    Text("GAME CONTROLLER / KEYBOARD", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = RaceVermilion)
    Text("• Left Stick / D-Pad / A & D: Steer", fontFamily = BarlowCondensedFontFamily, fontSize = 15.sp, color = InkCharcoal)
    Text("• R2 / RT / A Button / W or Up: Pedal", fontFamily = BarlowCondensedFontFamily, fontSize = 15.sp, color = InkCharcoal)
    Text("• L2 / LT / B Button / S or Down: Brake", fontFamily = BarlowCondensedFontFamily, fontSize = 15.sp, color = InkCharcoal)
    Text("• X / Square / Space: Rear-Wheel Skid", fontFamily = BarlowCondensedFontFamily, fontSize = 15.sp, color = InkCharcoal)
    Text("• Start / Escape: Pause Run", fontFamily = BarlowCondensedFontFamily, fontSize = 15.sp, color = InkCharcoal)
}

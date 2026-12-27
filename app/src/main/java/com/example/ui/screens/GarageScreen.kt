package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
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
import com.example.domain.BikeSlot
import com.example.domain.CareerState
import com.example.domain.CourseCatalog
import com.example.domain.ScreenRoute
import com.example.ui.components.BikeSideViewCanvas
import com.example.ui.components.ZineCreamButton
import com.example.ui.components.ZinePrimaryButton
import com.example.ui.components.ZineTopNavBar
import com.example.ui.theme.AntonFontFamily
import com.example.ui.theme.AsphaltSlate
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.DividerLine
import com.example.ui.theme.InkCharcoal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MutedStone
import com.example.ui.theme.NewsprintCream
import com.example.ui.theme.RaceVermilion

@Composable
fun GarageScreen(
    career: CareerState,
    onNavigate: (ScreenRoute) -> Unit,
    onUpgrade: (BikeSlot) -> Unit,
    onSelectPaint: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var selectedSlot by remember { mutableStateOf(BikeSlot.FRAME) }
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_garage_workshop) else null

    val level = career.upgrades.levelOf(selectedSlot)
    val cost = CourseCatalog.upgradeCost(level)
    val canUpgrade = level < 5 && career.credits >= cost
    val paint = CourseCatalog.paintById(career.framePaintId)

    Box(modifier = Modifier.fillMaxSize().background(InkCharcoal)) {
        // Workshop interior photo backdrop
        AsyncImage(
            model = R.drawable.img_garage_workshop,
            contentDescription = "Bike workshop garage",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            InkCharcoal.copy(alpha = 0.65f),
                            InkCharcoal.copy(alpha = 0.18f),
                            InkCharcoal.copy(alpha = 0.88f)
                        )
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val compact = maxWidth < 600.dp
            val shortHeight = maxHeight < 480.dp
            val slimDock = shortHeight && !compact

            Column(modifier = Modifier.fillMaxSize()) {
                ZineTopNavBar(
                    activeRoute = ScreenRoute.Garage,
                    credits = career.credits,
                    onSelectRoute = onNavigate,
                    onOpenSettings = onOpenSettings,
                    compact = compact,
                    shortHeight = shortHeight
                )

                // Bike canvas on workshop repair stand with floating corner badges
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = if (compact) 8.dp else if (shortHeight) 24.dp else 48.dp)
                ) {
                    BikeSideViewCanvas(
                        framePaintId = career.framePaintId,
                        upgrades = career.upgrades,
                        selectedSlot = selectedSlot,
                        onSelectSlot = { selectedSlot = it },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Floating top-left prototype badge
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(top = if (shortHeight) 2.dp else 6.dp)
                            .rotate(-2.5f)
                            .background(NewsprintCream)
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "DH  /  PROTOTYPE",
                            fontFamily = AntonFontFamily,
                            fontSize = if (shortHeight) 13.sp else 15.sp,
                            color = InkCharcoal
                        )
                    }

                    // Floating top-right credits & rating pill
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = if (shortHeight) 2.dp else 6.dp)
                            .background(InkCharcoal.copy(alpha = 0.85f))
                            .border(1.dp, DividerLine)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${career.credits} CR  •  RATING ${(career.upgrades.averageRating * 100).toInt()}%",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = if (shortHeight) 10.sp else 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = NewsprintCream
                        )
                    }
                }

                // Bottom upgrade & paint control deck
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(InkCharcoal.copy(alpha = 0.90f))
                        .padding(
                            horizontal = 16.dp,
                            vertical = if (slimDock) 6.dp else 14.dp
                        )
                ) {
                    if (slimDock) {
                        // Row 1: Component tabs + inline paint swatches
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.weight(1.35f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BikeSlot.entries.forEach { slot ->
                                    val isSel = slot == selectedSlot
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("garage_tab_${slot.name.lowercase()}")
                                            .background(if (isSel) RaceVermilion else AsphaltSlate)
                                            .clickable { selectedSlot = slot },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = if (slot == BikeSlot.WHEELS) "WHEELS" else slot.label,
                                                fontFamily = AntonFontFamily,
                                                fontSize = 12.sp,
                                                color = if (isSel) InkCharcoal else NewsprintCream
                                            )
                                            Text(
                                                text = "LVL ${career.upgrades.levelOf(slot)}/5",
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 9.sp,
                                                color = if (isSel) InkCharcoal else MutedStone
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.weight(0.65f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("PAINT", fontFamily = JetBrainsMonoFontFamily, fontSize = 9.sp, color = MutedStone)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    items(CourseCatalog.framePaints, key = { it.id }) { sw ->
                                        val isSel = sw.id == career.framePaintId
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("paint_${sw.id}")
                                                .clickable { onSelectPaint(sw.id) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(sw.color)
                                                    .border(
                                                        width = if (isSel) 2.dp else 1.dp,
                                                        color = if (isSel) NewsprintCream else DividerLine,
                                                        shape = CircleShape
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        // Row 2: Selected slot info + level pips + action buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "${selectedSlot.label} — ${paint.label}",
                                        fontFamily = AntonFontFamily,
                                        fontSize = 18.sp,
                                        color = NewsprintCream,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "0${selectedSlot.index}/04  ${selectedSlot.statTitle}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 9.sp,
                                        color = RaceVermilion,
                                        maxLines = 1
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    for (i in 1..5) {
                                        Box(
                                            modifier = Modifier
                                                .width(24.dp)
                                                .height(5.dp)
                                                .background(if (i <= level) RaceVermilion else DividerLine)
                                        )
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ZineCreamButton(
                                    text = if (level >= 5) "MAXED" else "UPGRADE  $cost CR",
                                    onClick = { onUpgrade(selectedSlot) },
                                    minHeight = 48.dp,
                                    fontSize = 15.sp,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    testTag = "garage_upgrade_btn"
                                )
                                ZinePrimaryButton(
                                    text = "CHOOSE TRAIL",
                                    onClick = { onNavigate(ScreenRoute.SeriesSelect()) },
                                    minHeight = 48.dp,
                                    fontSize = 15.sp,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    testTag = "garage_choose_trail_btn"
                                )
                            }
                        }
                    } else {
                        // Component tabs
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BikeSlot.entries.forEach { slot ->
                                val isSel = slot == selectedSlot
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("garage_tab_${slot.name.lowercase()}")
                                        .background(if (isSel) RaceVermilion else AsphaltSlate)
                                        .clickable { selectedSlot = slot },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = if (slot == BikeSlot.WHEELS) "WHEELS" else slot.label,
                                            fontFamily = AntonFontFamily,
                                            fontSize = 13.sp,
                                            color = if (isSel) InkCharcoal else NewsprintCream
                                        )
                                        Text(
                                            text = "LVL ${career.upgrades.levelOf(slot)}/5",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 9.sp,
                                            color = if (isSel) InkCharcoal else MutedStone
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "0${selectedSlot.index} / 04   ${selectedSlot.statTitle}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                    color = RaceVermilion
                                )
                                Text(
                                    text = "${selectedSlot.label} — ${paint.label}",
                                    fontFamily = AntonFontFamily,
                                    fontSize = 24.sp,
                                    color = NewsprintCream
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    for (i in 1..5) {
                                        Box(
                                            modifier = Modifier
                                                .width(26.dp)
                                                .height(6.dp)
                                                .background(if (i <= level) RaceVermilion else DividerLine)
                                        )
                                    }
                                }
                            }

                            if (!compact) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ZineCreamButton(
                                        text = if (level >= 5) "MAXED" else "UPGRADE  $cost CR",
                                        onClick = { onUpgrade(selectedSlot) },
                                        testTag = "garage_upgrade_btn"
                                    )
                                    ZinePrimaryButton(
                                        text = "CHOOSE TRAIL",
                                        onClick = { onNavigate(ScreenRoute.SeriesSelect()) },
                                        testTag = "garage_choose_trail_btn"
                                    )
                                }
                            }
                        }

                        // Frame paint swatches
                        Spacer(Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("PAINT", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = MutedStone)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(CourseCatalog.framePaints, key = { it.id }) { sw ->
                                    val isSel = sw.id == career.framePaintId
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("paint_${sw.id}")
                                            .clickable { onSelectPaint(sw.id) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(sw.color)
                                                .border(
                                                    width = if (isSel) 2.5.dp else 1.dp,
                                                    color = if (isSel) NewsprintCream else DividerLine,
                                                    shape = CircleShape
                                                )
                                        )
                                    }
                                }
                            }
                        }

                        if (compact) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ZineCreamButton(
                                    text = if (level >= 5) "MAXED" else "UPGRADE $cost",
                                    onClick = { onUpgrade(selectedSlot) },
                                    testTag = "garage_upgrade_btn",
                                    modifier = Modifier.weight(1f)
                                )
                                ZinePrimaryButton(
                                    text = "TRAILS",
                                    onClick = { onNavigate(ScreenRoute.SeriesSelect()) },
                                    testTag = "garage_choose_trail_btn",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

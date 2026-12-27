package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PedalBike
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.ScreenRoute
import com.example.ui.components.ZineCreamButton
import com.example.ui.components.ZinePrimaryButton
import com.example.ui.components.halftoneDots
import com.example.ui.theme.AntonFontFamily
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.InkCharcoal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MutedStone
import com.example.ui.theme.NewsprintCream
import com.example.ui.theme.RaceVermilion

@Composable
fun SplashScreen(onStart: () -> Unit) {
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { revealed = true }
    val alpha by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "splash_fade"
    )
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_hero_rider) else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RaceVermilion)
            .halftoneDots(dotColor = InkCharcoal.copy(alpha = 0.14f), spacingPx = 18f, radiusPx = 2.4f)
            .clickable(onClick = onStart)
            .testTag("splash_root")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .alpha(alpha)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val isWide = maxWidth >= 600.dp
            val shortHeight = maxHeight < 480.dp
            val footerHeight = if (shortHeight) 36.dp else 48.dp

            // Bottom slanted charcoal footer bar
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(footerHeight)
                    .background(InkCharcoal)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "© APEX DESCENT  /  1.0",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = if (shortHeight) 10.sp else 11.sp,
                        color = MutedStone
                    )
                    Text(
                        text = "ALPINE SERIES  01",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = if (shortHeight) 10.sp else 11.sp,
                        color = MutedStone
                    )
                }
            }

            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = footerHeight, start = 28.dp, end = 20.dp, top = if (shortHeight) 8.dp else 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(0.46f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "APEX\nDESCENT",
                            fontFamily = AntonFontFamily,
                            fontSize = if (shortHeight) 58.sp else 72.sp,
                            lineHeight = if (shortHeight) 52.sp else 64.sp,
                            color = InkCharcoal
                        )
                        Spacer(Modifier.height(if (shortHeight) 16.dp else 28.dp))
                        ZineCreamButton(
                            text = "TAP TO START",
                            onClick = onStart,
                            showArrow = true,
                            minHeight = if (shortHeight) 48.dp else 52.dp,
                            testTag = "splash_start_button",
                            modifier = Modifier.width(if (shortHeight) 216.dp else 230.dp)
                        )
                    }
                    AsyncImage(
                        model = R.drawable.img_hero_rider,
                        contentDescription = "Downhill mountain biker illustration",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxHeight(if (shortHeight) 0.94f else 0.90f)
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 36.dp, bottom = 68.dp, start = 22.dp, end = 22.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "APEX\nDESCENT",
                        fontFamily = AntonFontFamily,
                        fontSize = 68.sp,
                        lineHeight = 60.sp,
                        color = InkCharcoal
                    )
                    AsyncImage(
                        model = R.drawable.img_hero_rider,
                        contentDescription = "Downhill mountain biker illustration",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(vertical = 12.dp)
                    )
                    ZineCreamButton(
                        text = "TAP TO START",
                        onClick = onStart,
                        showArrow = true,
                        testTag = "splash_start_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun MainMenuScreen(
    onNavigate: (ScreenRoute) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHowToRide: () -> Unit,
    credits: Int,
    controllerName: String?
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_hero_rider) else null
    val trailPreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_trail_alpine) else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(InkCharcoal)
    ) {
        // Diagonal red split background inspired by main menu poster layout
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val path = Path().apply {
                        moveTo(size.width * 0.56f, 0f)
                        lineTo(size.width, 0f)
                        lineTo(size.width, size.height)
                        lineTo(size.width * 0.41f, size.height)
                        close()
                    }
                    drawPath(path, color = RaceVermilion)
                }
                .halftoneDots(dotColor = InkCharcoal.copy(alpha = 0.08f), spacingPx = 22f, radiusPx = 2.4f)
        )

        // Subtle monochrome trail texture behind left title
        AsyncImage(
            model = R.drawable.img_trail_alpine,
            contentDescription = null,
            placeholder = trailPreview,
            error = trailPreview,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth(0.58f)
                .fillMaxHeight()
                .alpha(0.18f)
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            val isWide = maxWidth >= 600.dp
            val shortHeight = maxHeight < 480.dp

            // Settings gear button top-right
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .background(InkCharcoal.copy(alpha = 0.85f))
            ) {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("menu_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = "Settings",
                        tint = NewsprintCream,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.52f)
                            .padding(end = 16.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        MenuTitleAndActions(
                            onNavigate = onNavigate,
                            onOpenHowToRide = onOpenHowToRide,
                            credits = credits,
                            controllerName = controllerName,
                            isCompact = false,
                            shortHeight = shortHeight
                        )
                    }
                    AsyncImage(
                        model = R.drawable.img_hero_rider,
                        contentDescription = "Apex Descent rider art",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(0.48f)
                            .fillMaxHeight(if (shortHeight) 0.92f else 0.86f)
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Spacer(Modifier.height(24.dp))
                    AsyncImage(
                        model = R.drawable.img_hero_rider,
                        contentDescription = "Apex Descent rider art",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                    )
                    MenuTitleAndActions(
                        onNavigate = onNavigate,
                        onOpenHowToRide = onOpenHowToRide,
                        credits = credits,
                        controllerName = controllerName,
                        isCompact = true
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuTitleAndActions(
    onNavigate: (ScreenRoute) -> Unit,
    onOpenHowToRide: () -> Unit,
    credits: Int,
    controllerName: String?,
    isCompact: Boolean,
    shortHeight: Boolean = false
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (controllerName != null) {
            Box(
                modifier = Modifier
                    .background(InkCharcoal.copy(alpha = 0.8f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "PAD: ${controllerName.uppercase().take(20)}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = NewsprintCream
                )
            }
            Spacer(Modifier.height(if (shortHeight) 4.dp else 8.dp))
        }
        Text(
            text = "APEX\nDESCENT",
            fontFamily = AntonFontFamily,
            fontSize = when {
                isCompact -> 54.sp
                shortHeight -> 58.sp
                else -> 74.sp
            },
            lineHeight = when {
                isCompact -> 50.sp
                shortHeight -> 52.sp
                else -> 68.sp
            },
            color = NewsprintCream
        )
        Spacer(Modifier.height(if (shortHeight) 4.dp else 6.dp))
        Text(
            text = "$credits CR  /  OFFLINE READY",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            color = NewsprintCream.copy(alpha = 0.72f)
        )
        Spacer(Modifier.height(if (shortHeight) 12.dp else 22.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ZinePrimaryButton(
                text = "RIDE NOW",
                onClick = { onNavigate(ScreenRoute.SeriesSelect()) },
                minHeight = if (shortHeight) 48.dp else 52.dp,
                fontSize = if (shortHeight) 17.sp else 19.sp,
                testTag = "menu_ride_now_button",
                modifier = Modifier.weight(1f)
            )
            ZineCreamButton(
                text = "WORLD ATLAS",
                onClick = { onNavigate(ScreenRoute.WorldAtlas) },
                minHeight = if (shortHeight) 48.dp else 52.dp,
                fontSize = if (shortHeight) 16.sp else 18.sp,
                testTag = "menu_world_atlas_button",
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Public,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(if (shortHeight) 8.dp else 16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickLink(
                icon = Icons.Filled.PedalBike,
                label = "BIKE",
                testTag = "menu_bike_link",
                onClick = { onNavigate(ScreenRoute.Garage) }
            )
            QuickLink(
                icon = Icons.Filled.Timer,
                label = "RIDER",
                testTag = "menu_rider_link",
                onClick = { onNavigate(ScreenRoute.RiderProfile) }
            )
            QuickLink(
                icon = Icons.Filled.MenuBook,
                label = "HOW TO RIDE",
                testTag = "menu_howto_link",
                onClick = onOpenHowToRide
            )
        }
    }
}

@Composable
private fun QuickLink(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .testTag(testTag)
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = NewsprintCream,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            fontFamily = BarlowCondensedFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            letterSpacing = 0.8.sp,
            color = NewsprintCream
        )
    }
}

package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val ColorOutlineSubtle = DividerLine.copy(alpha = 0.65f)

private val ApexColorScheme = darkColorScheme(
    primary = RaceVermilion,
    onPrimary = InkCharcoal,
    primaryContainer = RaceVermilionDark,
    onPrimaryContainer = NewsprintCream,
    secondary = NewsprintCream,
    onSecondary = InkCharcoal,
    secondaryContainer = AsphaltElevated,
    onSecondaryContainer = NewsprintCream,
    tertiary = TrailAmber,
    onTertiary = InkCharcoal,
    background = InkCharcoal,
    onBackground = NewsprintCream,
    surface = AsphaltSlate,
    onSurface = NewsprintCream,
    surfaceVariant = AsphaltElevated,
    onSurfaceVariant = MutedStone,
    outline = DividerLine,
    outlineVariant = ColorOutlineSubtle,
    error = DangerRed,
    onError = InkCharcoal
)

private val ApexShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(2.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(4.dp)
)

@Composable
fun ApexDescentTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ApexColorScheme,
        typography = ApexTypography,
        shapes = ApexShapes,
        content = content
    )
}

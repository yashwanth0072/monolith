package com.monolith.finance.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

private val MonolithDarkScheme = darkColorScheme(
    primary = MonolithColors.PrimaryText,
    onPrimary = MonolithColors.OnPrimary,
    primaryContainer = MonolithColors.SurfaceElevated,
    onPrimaryContainer = MonolithColors.PrimaryText,
    secondary = MonolithColors.SecondaryText,
    onSecondary = MonolithColors.OnPrimary,
    secondaryContainer = MonolithColors.SurfaceElevated,
    onSecondaryContainer = MonolithColors.PrimaryText,
    tertiary = MonolithColors.Income,
    onTertiary = MonolithColors.OnPrimary,
    background = MonolithColors.Background,
    onBackground = MonolithColors.PrimaryText,
    surface = MonolithColors.Surface,
    onSurface = MonolithColors.PrimaryText,
    surfaceVariant = MonolithColors.SurfaceElevated,
    onSurfaceVariant = MonolithColors.SecondaryText,
    outline = MonolithColors.Outline,
    outlineVariant = MonolithColors.OutlineVariant,
    error = MonolithColors.Error,
    onError = MonolithColors.OnPrimary,
    errorContainer = MonolithColors.SurfaceElevated,
    onErrorContainer = MonolithColors.Error,
    scrim = MonolithColors.Background,
)

private val MonolithShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val LocalHideBalances = staticCompositionLocalOf { false }

@Composable
fun MonolithTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MonolithDarkScheme,
        typography = MonolithTypography,
        shapes = MonolithShapes,
        content = content,
    )
}

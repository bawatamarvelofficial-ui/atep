package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CampusSyncColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = CardWhite,
    primaryContainer = ElectricBlueSoft,
    onPrimaryContainer = NavyPrimary,
    secondary = ElectricBlue,
    onSecondary = CardWhite,
    secondaryContainer = CyanSoft,
    onSecondaryContainer = CyanDeepText,
    tertiary = CyanAccent,
    onTertiary = NavyPrimary,
    tertiaryContainer = CyanSoft,
    onTertiaryContainer = NavyPrimary,
    background = AppBackground,
    onBackground = TextPrimary,
    surface = CardWhite,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = TextSecondary,
    outline = BorderLight,
    outlineVariant = SurfaceMuted,
    error = StatusError,
    onError = CardWhite,
    errorContainer = StatusErrorBg,
    onErrorContainer = StatusError
)

val CampusSyncShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun CampusSyncTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CampusSyncColorScheme,
        typography = CampusSyncTypography,
        shapes = CampusSyncShapes,
        content = content
    )
}

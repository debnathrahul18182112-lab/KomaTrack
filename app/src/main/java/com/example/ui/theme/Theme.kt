package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val KomaDarkColorScheme = darkColorScheme(
    primary = Indigo500,
    onPrimary = Color.White,
    primaryContainer = Indigo600,
    onPrimaryContainer = Color.White,
    secondary = Sky400,
    onSecondary = Surface950,
    secondaryContainer = Surface700,
    onSecondaryContainer = Zinc100,
    tertiary = Amber400,
    onTertiary = Surface950,
    background = Surface950,
    onBackground = Zinc100,
    surface = Surface900,
    onSurface = Zinc100,
    surfaceVariant = Surface800,
    onSurfaceVariant = Zinc400,
    outline = Zinc800,
    outlineVariant = Zinc700,
    error = Red400,
    onError = Surface950
)

private val KomaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KomaTrackTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KomaDarkColorScheme,
        typography = Typography,
        shapes = KomaShapes,
        content = content
    )
}

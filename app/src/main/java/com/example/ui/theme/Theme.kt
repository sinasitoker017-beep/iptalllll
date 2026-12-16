package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val JarvisDarkColorScheme = darkColorScheme(
    primary = JarvisCyan,
    onPrimary = JarvisObsidian,
    primaryContainer = JarvisSurfaceElevated,
    onPrimaryContainer = JarvisIceBlue,
    secondary = JarvisTurquoise,
    onSecondary = JarvisObsidian,
    secondaryContainer = JarvisSurface,
    onSecondaryContainer = JarvisTurquoise,
    tertiary = JarvisAzure,
    onTertiary = JarvisTextPrimary,
    background = JarvisObsidian,
    onBackground = JarvisTextPrimary,
    surface = JarvisCarbon,
    onSurface = JarvisTextPrimary,
    surfaceVariant = JarvisSurface,
    onSurfaceVariant = JarvisTextSecondary,
    outline = JarvisOutline,
    outlineVariant = JarvisOutline.copy(alpha = 0.5f),
    error = JarvisError,
    onError = JarvisTextPrimary,
)

private val JarvisShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun JarvisTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = JarvisDarkColorScheme,
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content
    )
}

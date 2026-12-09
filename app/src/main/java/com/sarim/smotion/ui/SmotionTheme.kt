package com.sarim.smotion.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SmotionColorScheme = darkColorScheme(
    primary = Color(0xFFF5C451),           // Refined Studio Gold
    onPrimary = Color(0xFF14110A),
    primaryContainer = Color(0xFF2B2412),
    onPrimaryContainer = Color(0xFFFFE7A3),
    secondary = Color(0xFF38BDF8),         // Crisp Electric Cyan
    onSecondary = Color(0xFF061A26),
    secondaryContainer = Color(0xFF102436),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = Color(0xFF34D399),          // Emerald Active Status
    onTertiary = Color(0xFF052419),
    background = Color(0xFF080B11),        // Deep Obsidian Canvas
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF111622),           // Elevated Card Surface
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF171E2E),    // Inset Field / Chip Surface
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF232E42),           // Subtle Hairline Border
    outlineVariant = Color(0xFF1B2436),
    error = Color(0xFFEF4444),
    onError = Color(0xFFFFFFFF)
)

private val SmotionShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun SmotionTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SmotionColorScheme,
        shapes = SmotionShapes,
        content = content
    )
}

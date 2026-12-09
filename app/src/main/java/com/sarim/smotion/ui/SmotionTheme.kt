package com.sarim.smotion.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SmotionColorScheme = darkColorScheme(
    primary = Color(0xFFFFC933),           // Warm Editorial Gold
    onPrimary = Color(0xFF12100A),
    primaryContainer = Color(0xFF33290D),
    onPrimaryContainer = Color(0xFFFFE58F),
    secondary = Color(0xFF38BDF8),         // Studio Cyan Accent
    onSecondary = Color(0xFF061B29),
    secondaryContainer = Color(0xFF102A3C),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = Color(0xFFF472B6),
    background = Color(0xFF0B0E14),        // Deep Obsidian Studio Canvas
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF131822),           // Elevated Card Surface
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF1C2331),    // Interactive Chip / Field Surface
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF2D3748),
    error = Color(0xFFEF4444),
    onError = Color(0xFFFFFFFF)
)

private val SmotionShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun SmotionTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SmotionColorScheme,
        shapes = SmotionShapes,
        content = content
    )
}

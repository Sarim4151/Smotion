package com.sarim.smotion.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SmotionColorScheme = darkColorScheme(
    primary = Color(0xFFFFD400),
    onPrimary = Color(0xFF141414),
    secondary = Color(0xFF7DD3FC),
    background = Color(0xFF121316),
    surface = Color(0xFF1B1D23),
    surfaceVariant = Color(0xFF252831),
    onBackground = Color(0xFFF4F1EA),
    onSurface = Color(0xFFF4F1EA)
)

@Composable
fun SmotionTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SmotionColorScheme,
        content = content
    )
}

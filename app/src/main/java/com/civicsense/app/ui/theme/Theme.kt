package com.civicsense.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFF00796B), secondary = Color(0xFF1565C0), tertiary = Color(0xFFEF6C00)
)
private val Dark = darkColorScheme(
    primary = Color(0xFF4DB6AC), secondary = Color(0xFF64B5F6), tertiary = Color(0xFFFFB74D)
)

@Composable
fun CivicSenseTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) Dark else Light, content = content)
}

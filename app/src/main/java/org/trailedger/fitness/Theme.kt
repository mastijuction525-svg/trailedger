package org.trailedger.fitness

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF4DD0E1),
    onPrimary = Color(0xFF002027),
    primaryContainer = Color(0xFF004E59),
    secondary = Color(0xFFFFB74D),
    tertiary = Color(0xFF81C784),
    background = Color(0xFF0B0F12),
    onBackground = Color(0xFFE6EEF1),
    surface = Color(0xFF11171B),
    onSurface = Color(0xFFE6EEF1),
    surfaceVariant = Color(0xFF1B2429),
    onSurfaceVariant = Color(0xFFA9B7BD),
    error = Color(0xFFFF8A80)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF007C8C),
    secondary = Color(0xFFB26A00),
    tertiary = Color(0xFF2E7D32)
)

@Composable
fun TrailLedgerTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}

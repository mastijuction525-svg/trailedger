package org.trailedger.fitness

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val DarkColors = darkColorScheme(
    primary = Color(0xFF4DD0E1),
    onPrimary = Color(0xFF002027),
    primaryContainer = Color(0xFF004E59),
    onPrimaryContainer = Color(0xFFB8F3FA),
    secondary = Color(0xFFFFB74D),
    onSecondary = Color(0xFF3A2500),
    secondaryContainer = Color(0xFF5A3D00),
    tertiary = Color(0xFF81C784),
    background = Color(0xFF0B0F12),
    onBackground = Color(0xFFE6EEF1),
    surface = Color(0xFF11171B),
    onSurface = Color(0xFFE6EEF1),
    surfaceVariant = Color(0xFF1B2429),
    onSurfaceVariant = Color(0xFFA9B7BD),
    error = Color(0xFFFF8A80),
    outline = Color(0xFF30424A)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF007C8C),
    secondary = Color(0xFFB26A00),
    tertiary = Color(0xFF2E7D32)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

private val BaseTypography = Typography()
private val AppTypography = BaseTypography.copy(
    headlineMedium = BaseTypography.headlineMedium.copy(fontWeight = FontWeight.Bold),
    titleLarge = BaseTypography.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = BaseTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = BaseTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
)

@Composable
fun TrailLedgerTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}

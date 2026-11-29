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
    primary = Color(0xFFFC4C02),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF7A2A00),
    onPrimaryContainer = Color(0xFFFFDCCB),
    secondary = Color(0xFF4DD0E1),
    onSecondary = Color(0xFF002027),
    secondaryContainer = Color(0xFF004E59),
    onSecondaryContainer = Color(0xFFB8F3FA),
    tertiary = Color(0xFF62C476),
    onTertiary = Color(0xFF06250D),
    background = Color(0xFF0A0C0E),
    onBackground = Color(0xFFF2F4F5),
    surface = Color(0xFF13171B),
    onSurface = Color(0xFFF2F4F5),
    surfaceVariant = Color(0xFF1D2329),
    onSurfaceVariant = Color(0xFFAAB2B8),
    error = Color(0xFFFF8A80),
    outline = Color(0xFF303840),
    outlineVariant = Color(0xFF242B31)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFFE8410B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDCCB),
    onPrimaryContainer = Color(0xFF5C1C00),
    secondary = Color(0xFF007C8C),
    onSecondary = Color(0xFFFFFFFF),
    tertiary = Color(0xFF2E7D32),
    background = Color(0xFFF7F7F7),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFECEFF1),
    onSurfaceVariant = Color(0xFF546069),
    outline = Color(0xFFCBD2D7)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

private val BaseTypography = Typography()
private val AppTypography = BaseTypography.copy(
    headlineMedium = BaseTypography.headlineMedium.copy(fontWeight = FontWeight.Bold),
    titleLarge = BaseTypography.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = BaseTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = BaseTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelMedium = BaseTypography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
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

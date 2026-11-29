package org.trailedger.core.designsystem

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

object TrailColors {
    val Signal = Color(0xFFFC4C02)
    val SignalSoft = Color(0xFFFF8A50)
    val Lime = Color(0xFFC8F560)
    val Cyan = Color(0xFF4DD0E1)
    val Mint = Color(0xFF62C476)
    val Ink = Color(0xFF0A0C0E)
    val InkRaised = Color(0xFF13171B)
    val InkOverlay = Color(0xFF1D2329)
    val Mist = Color(0xFFF2F4F5)
    val Slate = Color(0xFFAAB2B8)
}

object TrailSpacing {
    val XS = 4.dp
    val SM = 8.dp
    val MD = 12.dp
    val LG = 16.dp
    val XL = 20.dp
    val XXL = 28.dp
}

object TrailRadius {
    val SM = 12.dp
    val MD = 16.dp
    val LG = 22.dp
    val XL = 28.dp
}

private val DarkColors = darkColorScheme(
    primary = TrailColors.Signal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF7A2A00),
    onPrimaryContainer = Color(0xFFFFDCCB),
    secondary = TrailColors.Cyan,
    onSecondary = Color(0xFF002027),
    secondaryContainer = Color(0xFF004E59),
    onSecondaryContainer = Color(0xFFB8F3FA),
    tertiary = TrailColors.Mint,
    onTertiary = Color(0xFF06250D),
    background = TrailColors.Ink,
    onBackground = TrailColors.Mist,
    surface = TrailColors.InkRaised,
    onSurface = TrailColors.Mist,
    surfaceVariant = TrailColors.InkOverlay,
    onSurfaceVariant = TrailColors.Slate,
    error = Color(0xFFFF8A80),
    outline = Color(0xFF303840),
    outlineVariant = Color(0xFF242B31)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFFE8410B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCCB),
    onPrimaryContainer = Color(0xFF5C1C00),
    secondary = Color(0xFF007C8C),
    onSecondary = Color.White,
    tertiary = Color(0xFF2E7D32),
    background = Color(0xFFF7F7F7),
    surface = Color.White,
    surfaceVariant = Color(0xFFECEFF1),
    onSurfaceVariant = Color(0xFF546069),
    outline = Color(0xFFCBD2D7)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(TrailRadius.MD),
    large = RoundedCornerShape(TrailRadius.LG),
    extraLarge = RoundedCornerShape(TrailRadius.XL)
)

private val BaseTypography = Typography()
private val AppTypography = BaseTypography.copy(
    displaySmall = BaseTypography.displaySmall.copy(fontWeight = FontWeight.Black),
    headlineMedium = BaseTypography.headlineMedium.copy(fontWeight = FontWeight.Bold),
    titleLarge = BaseTypography.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = BaseTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = BaseTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelMedium = BaseTypography.labelMedium.copy(fontWeight = FontWeight.Bold),
    labelSmall = BaseTypography.labelSmall.copy(fontWeight = FontWeight.Bold)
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

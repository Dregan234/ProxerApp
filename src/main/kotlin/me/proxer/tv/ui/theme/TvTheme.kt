package me.proxer.tv.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Shapes
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme

val ProxerOrange = Color(0xFFFF7A1A)
val ProxerOrangeBright = Color(0xFFFFA24D)
val ProxerCharcoal = Color(0xFF121214)
val ProxerNearBlack = Color(0xFF0A0A0C)
val ProxerSurface = Color(0xFF17171A)
val ProxerSurfaceVariant = Color(0xFF212126)
val ProxerSurfaceElevated = Color(0xFF2A2A31)

private val ProxerTvColorScheme = darkColorScheme(
    primary = ProxerOrange,
    onPrimary = Color(0xFF1A0D00),
    primaryContainer = Color(0xFF3A2412),
    onPrimaryContainer = Color(0xFFFFDCC2),
    inversePrimary = Color(0xFFB25A12),
    secondary = Color(0xFFD8C2B0),
    onSecondary = Color(0xFF2A1D12),
    secondaryContainer = Color(0xFF33261C),
    onSecondaryContainer = Color(0xFFF0E0D0),
    tertiary = Color(0xFFFFB77C),
    onTertiary = Color(0xFF2A1700),
    tertiaryContainer = Color(0xFF3F2A14),
    onTertiaryContainer = Color(0xFFFFDCC2),
    background = ProxerNearBlack,
    onBackground = Color(0xFFF0F0F2),
    surface = ProxerSurface,
    onSurface = Color(0xFFF2F2F4),
    surfaceVariant = ProxerSurfaceVariant,
    onSurfaceVariant = Color(0xFFB8B8C0),
    surfaceTint = ProxerOrange,
    inverseSurface = Color(0xFFEDEDED),
    inverseOnSurface = Color(0xFF1A1A1A),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF2A0000),
    errorContainer = Color(0xFF4A1414),
    onErrorContainer = Color(0xFFFFDAD6),
    border = ProxerOrange,
    borderVariant = Color(0xFF303038),
    scrim = Color(0xCC000000)
)

private val ProxerTvShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private val ProxerTvTypography = Typography()

@Composable
fun ProxerTvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ProxerTvColorScheme,
        shapes = ProxerTvShapes,
        typography = ProxerTvTypography,
        content = content
    )
}

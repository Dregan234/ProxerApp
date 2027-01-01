package me.proxer.tv.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Shapes
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme

val ProxerRed = Color(0xFFE5483F)
val ProxerRedLight = Color(0xFFC14535)
val ProxerRedDeep = Color(0xFF8A0E0E)
val ProxerRedContainer = Color(0xFF4A1010)
val ProxerCharcoal = Color(0xFF111317)
val ProxerNearBlack = Color(0xFF08090B)
val ProxerSurface = Color(0xFF111317)
val ProxerSurfaceVariant = Color(0xFF181B21)
val ProxerSurfaceElevated = Color(0xFF22262E)
val ProxerOutline = Color(0xFF2E333D)
val ProxerTextPrimary = Color(0xFFF4F5F7)
val ProxerTextSecondary = Color(0xFFA6ADB8)
val ProxerError = Color(0xFFFF8A80)

private val ProxerTvColorScheme = darkColorScheme(
    primary = ProxerRed,
    onPrimary = Color.White,
    primaryContainer = ProxerRedContainer,
    onPrimaryContainer = Color(0xFFFFDAD6),
    inversePrimary = ProxerRedDeep,
    secondary = Color(0xFFE0C6C2),
    onSecondary = Color(0xFF2A1614),
    secondaryContainer = Color(0xFF3A2220),
    onSecondaryContainer = Color(0xFFF5DDD8),
    tertiary = Color(0xFFFF8A80),
    onTertiary = Color(0xFF3A0908),
    tertiaryContainer = Color(0xFF4A1414),
    onTertiaryContainer = Color(0xFFFFDAD6),
    background = ProxerNearBlack,
    onBackground = ProxerTextPrimary,
    surface = ProxerSurface,
    onSurface = ProxerTextPrimary,
    surfaceVariant = ProxerSurfaceVariant,
    onSurfaceVariant = ProxerTextSecondary,
    surfaceTint = ProxerRed,
    inverseSurface = Color(0xFFEDEDED),
    inverseOnSurface = Color(0xFF14161A),
    error = ProxerError,
    onError = Color(0xFF3A0908),
    errorContainer = Color(0xFF4A1414),
    onErrorContainer = Color(0xFFFFDAD6),
    border = ProxerOutline,
    borderVariant = ProxerOutline,
    scrim = Color(0xE6000000)
)

private val ProxerTvShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

private val ProxerTvTypography = Typography(
    displayLarge = TextStyle(
        fontSize = 44.sp,
        lineHeight = 50.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp
    ),
    displayMedium = TextStyle(
        fontSize = 38.sp,
        lineHeight = 44.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp
    ),
    displaySmall = TextStyle(
        fontSize = 32.sp,
        lineHeight = 38.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp
    ),
    headlineLarge = TextStyle(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp
    ),
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.1).sp
    ),
    headlineSmall = TextStyle(
        fontSize = 21.sp,
        lineHeight = 27.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleSmall = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.3.sp
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp
    )
)

/** Shared layout tokens for the TV UI, tuned for a 960x540dp logical canvas. */
object TvDimens {
    val ScreenHorizontal = 36.dp
    val ScreenVertical = 24.dp
    val CardRadius = 12.dp
    val ButtonRadius = 10.dp
    val SectionSpacing = 22.dp
    val HomePosterWidth = 136.dp
    val RelatedPosterWidth = 124.dp
    val SearchPosterWidth = 168.dp

    private const val ReferenceWidthDp = 960f
    private const val ReferenceHeightDp = 540f

    /**
     * Scales the 960x540dp design canvas to the actual TV logical size, so the whole UI grows or shrinks
     * proportionally with the device instead of keeping fixed dp sizes.
     */
    fun densityFor(systemDensity: Density, screenWidthDp: Int, screenHeightDp: Int): Density {
        if (screenWidthDp <= 0 || screenHeightDp <= 0) return systemDensity

        val scale = minOf(
            screenWidthDp.toFloat() / ReferenceWidthDp,
            screenHeightDp.toFloat() / ReferenceHeightDp
        )

        return Density(
            density = systemDensity.density * scale,
            fontScale = systemDensity.fontScale
        )
    }
}

@Composable
fun ProxerTvTheme(content: @Composable () -> Unit) {
    val configuration = LocalConfiguration.current
    val systemDensity = LocalDensity.current
    val scaledDensity = TvDimens.densityFor(
        systemDensity = systemDensity,
        screenWidthDp = configuration.screenWidthDp,
        screenHeightDp = configuration.screenHeightDp
    )

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        MaterialTheme(
            colorScheme = ProxerTvColorScheme,
            shapes = ProxerTvShapes,
            typography = ProxerTvTypography,
            content = content
        )
    }
}

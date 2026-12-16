package com.kibelenny.scry.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.kibelenny.scry.R

// "Ember": warm graphite with one ember accent. Tokens from docs/design/README.md; keep in sync with it
// and with res/values*/colors.xml (the window before Compose draws).

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF8A3D),
    onPrimary = Color(0xFF2A1405),
    primaryContainer = Color(0xFF3A2416),
    onPrimaryContainer = Color(0xFFFF8A3D),
    secondary = Color(0xFFFF8A3D),
    onSecondary = Color(0xFF2A1405),
    secondaryContainer = Color(0xFF3A2416),
    onSecondaryContainer = Color(0xFFFF8A3D),
    tertiary = Color(0xFFFF8A3D),
    onTertiary = Color(0xFF2A1405),
    background = Color(0xFF14110E),
    onBackground = Color(0xFFF2ECE6),
    surface = Color(0xFF14110E),
    onSurface = Color(0xFFF2ECE6),
    surfaceVariant = Color(0xFF2C2620),
    onSurfaceVariant = Color(0xFFA89F96),
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color(0xFF100D0B),
    surfaceContainerLow = Color(0xFF1A1612),
    surfaceContainer = Color(0xFF201B17),
    surfaceContainerHigh = Color(0xFF2C2620),
    surfaceContainerHighest = Color(0xFF3D352D),
    inverseSurface = Color(0xFFF2ECE6),
    inverseOnSurface = Color(0xFF201B17),
    inversePrimary = Color(0xFFB4500F),
    outline = Color(0xFF4A4038),
    outlineVariant = Color(0xFF2E2822),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF3A1A17),
    errorContainer = Color(0xFF3A1A17),
    onErrorContainer = Color(0xFFFF8A80),
    scrim = Color(0xFF000000),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFFB4500F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFCE3D2),
    onPrimaryContainer = Color(0xFF9A4408),
    secondary = Color(0xFFB4500F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFCE3D2),
    onSecondaryContainer = Color(0xFF9A4408),
    tertiary = Color(0xFFB4500F),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF6F1EB),
    onBackground = Color(0xFF1E1915),
    surface = Color(0xFFF6F1EB),
    onSurface = Color(0xFF1E1915),
    surfaceVariant = Color(0xFFECE5DD),
    onSurfaceVariant = Color(0xFF6B6158),
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFE8E0),
    surfaceContainer = Color(0xFFECE5DD),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFE0D6CB),
    inverseSurface = Color(0xFF2C2620),
    inverseOnSurface = Color(0xFFF2ECE6),
    inversePrimary = Color(0xFFFF8A3D),
    outline = Color(0xFFB9AEA3),
    outlineVariant = Color(0xFFE0D6CB),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF8C1D18),
    scrim = Color(0xFF000000),
)

/** Colours that aren't Material roles: the status dot and the power glyph. */
@Immutable
data class StatusColors(val connected: Color, val connecting: Color, val off: Color, val power: Color)

private val DarkStatus = StatusColors(Color(0xFF4ADE80), Color(0xFFF5B841), Color(0xFF6B6158), Color(0xFFE5484D))
private val LightStatus = StatusColors(Color(0xFF1E8E4E), Color(0xFF9A6A00), Color(0xFFB9AEA3), Color(0xFFC62F35))

val LocalStatusColors = staticCompositionLocalOf { DarkStatus }

/** True in the dark scheme: keys draw a highlight on their top edge there, a shadow edge at the bottom in light. */
val LocalIsDark = staticCompositionLocalOf { true }

// Both are variable fonts; each weight is an instance of the one file.
private fun variable(res: Int, weight: FontWeight) =
    Font(res, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

private val SpaceGrotesk = FontFamily(
    variable(R.font.space_grotesk, FontWeight.Medium),
    variable(R.font.space_grotesk, FontWeight.SemiBold),
)

private val Inter = FontFamily(
    variable(R.font.inter, FontWeight.Normal),
    variable(R.font.inter, FontWeight.Medium),
)

private fun grotesk(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) =
    TextStyle(fontFamily = SpaceGrotesk, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = tracking.em)

private fun inter(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Inter, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

private val AppTypography = Typography(
    displayLarge = grotesk(48, 56, FontWeight.SemiBold, -0.02),
    displayMedium = grotesk(40, 48, FontWeight.SemiBold, -0.02),
    displaySmall = grotesk(34, 40, FontWeight.SemiBold, -0.02),
    headlineLarge = grotesk(32, 38, FontWeight.SemiBold, -0.02),
    headlineMedium = grotesk(28, 34, FontWeight.SemiBold, -0.02),
    headlineSmall = grotesk(24, 30, FontWeight.SemiBold, -0.01),
    titleLarge = grotesk(22, 28, FontWeight.SemiBold),
    titleMedium = grotesk(16, 22, FontWeight.SemiBold),
    titleSmall = grotesk(15, 20, FontWeight.Medium),
    labelLarge = grotesk(14, 18, FontWeight.Medium),
    labelMedium = grotesk(13, 16, FontWeight.Medium),
    labelSmall = grotesk(11, 14, FontWeight.Medium),
    bodyLarge = inter(16, 24),
    bodyMedium = inter(14, 20),
    bodySmall = inter(12, 16),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** The Ember theme. Follows the system light/dark setting; no dynamic colour, Ember is the identity. */
@Composable
fun ScryTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalStatusColors provides if (dark) DarkStatus else LightStatus,
        LocalIsDark provides dark,
    ) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

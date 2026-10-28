package io.github.origami019.meallens.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/** Fallback palette when dynamic color is off. Seeds: olive #5B7F4B / amber #C98A2E. */
val BrandGreen = Color(0xFF5B7F4B)
val BrandAmber = Color(0xFFC98A2E)

val LightColors = lightColorScheme(
    primary = Color(0xFF4C6B3F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCDEBC1),
    onPrimaryContainer = Color(0xFF0A2000),
    secondary = Color(0xFF7A5A2E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFE0B2),
    onSecondaryContainer = Color(0xFF2A1700),
    tertiary = Color(0xFF3E6470),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC1E8F5),
    onTertiaryContainer = Color(0xFF001F27),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFCFDF6),
    onBackground = Color(0xFF1A1C18),
    surface = Color(0xFFFCFDF6),
    onSurface = Color(0xFF1A1C18),
    surfaceVariant = Color(0xFFE1E4D5),
    onSurfaceVariant = Color(0xFF44483D),
    outline = Color(0xFF75796C),
    outlineVariant = Color(0xFFC5C9B9),
    inverseSurface = Color(0xFF2F312B),
    inverseOnSurface = Color(0xFFF1F1E9),
    scrim = Color(0xFF000000),
)

val DarkColors = darkColorScheme(
    primary = Color(0xFFB1D49F),
    onPrimary = Color(0xFF1C370E),
    primaryContainer = Color(0xFF344F26),
    onPrimaryContainer = Color(0xFFCDEBC1),
    secondary = Color(0xFFE6C07A),
    onSecondary = Color(0xFF412D00),
    secondaryContainer = Color(0xFF5E4300),
    onSecondaryContainer = Color(0xFFFFDFA0),
    tertiary = Color(0xFFA5CCD9),
    onTertiary = Color(0xFF07333E),
    tertiaryContainer = Color(0xFF254A55),
    onTertiaryContainer = Color(0xFFC1E8F5),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF12140F),
    onBackground = Color(0xFFE2E4D8),
    surface = Color(0xFF12140F),
    onSurface = Color(0xFFE2E4D8),
    surfaceVariant = Color(0xFF44483D),
    onSurfaceVariant = Color(0xFFC5C9B9),
    outline = Color(0xFF8F9385),
    outlineVariant = Color(0xFF44483D),
    inverseSurface = Color(0xFFE2E4D8),
    inverseOnSurface = Color(0xFF2F312B),
    scrim = Color(0xFF000000),
)

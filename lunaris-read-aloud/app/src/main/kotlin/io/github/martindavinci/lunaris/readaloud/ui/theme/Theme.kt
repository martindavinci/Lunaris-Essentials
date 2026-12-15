package io.github.martindavinci.lunaris.readaloud.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.github.martindavinci.lunaris.readaloud.settings.ThemeMode

private const val TILE_ALPHA = 0.14f

private val DarkColors = darkColorScheme(
    primary = ReadAccent,
    onPrimary = ReadOnAccent,
    primaryContainer = ReadDeep,
    onPrimaryContainer = ReadOnDeep,
    secondary = ReadAccent,
    onSecondary = ReadOnAccent,
    secondaryContainer = ReadDeep,
    onSecondaryContainer = ReadOnDeep,
    background = LunarisBackground,
    onBackground = LunarisOnSurface,
    surface = LunarisSurface,
    onSurface = LunarisOnSurface,
    surfaceVariant = LunarisSurfaceVariant,
    onSurfaceVariant = LunarisOnSurfaceVariant,
    surfaceContainer = LunarisSurfaceVariant,
    surfaceContainerHigh = LunarisSurfaceHigh,
    surfaceContainerHighest = LunarisSurfaceVariant,
    surfaceTint = Color.Transparent,
    outline = ReadControlBorder,
    outlineVariant = LunarisOutline,
    error = LunarisError,
    errorContainer = LunarisWarning,
    onErrorContainer = LunarisOnWarning,
    inverseSurface = LunarisOnSurface,
    inverseOnSurface = LunarisSurface,
    inversePrimary = ReadLightAccent,
)

private val LightColors = lightColorScheme(
    primary = ReadLightAccent,
    onPrimary = ReadLightOnAccent,
    primaryContainer = ReadDeep,
    onPrimaryContainer = ReadOnDeep,
    secondary = ReadLightAccent,
    onSecondary = ReadLightOnAccent,
    secondaryContainer = ReadDeep,
    onSecondaryContainer = ReadOnDeep,
    background = LunarisLightBackground,
    onBackground = LunarisLightOnSurface,
    surface = LunarisLightSurface,
    onSurface = LunarisLightOnSurface,
    surfaceVariant = LunarisLightSurfaceVariant,
    onSurfaceVariant = LunarisLightOnSurfaceVariant,
    surfaceContainer = LunarisLightSurface,
    surfaceContainerHigh = LunarisLightSurface,
    surfaceContainerHighest = LunarisLightSurfaceVariant,
    surfaceTint = Color.Transparent,
    outline = ReadLightControlBorder,
    outlineVariant = LunarisLightOutline,
    errorContainer = LunarisLightWarning,
    onErrorContainer = LunarisLightOnWarning,
    inverseSurface = LunarisSurfaceVariant,
    inverseOnSurface = LunarisOnSurface,
    inversePrimary = ReadAccentSoft,
)

/** The soft square behind an icon. */
val ColorScheme.iconTile: Color get() = primary.copy(alpha = TILE_ALPHA)


@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun LunarisReadAloudTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (themeMode.isDark()) DarkColors else LightColors,
        typography = LunarisTypography,
        content = content,
    )
}

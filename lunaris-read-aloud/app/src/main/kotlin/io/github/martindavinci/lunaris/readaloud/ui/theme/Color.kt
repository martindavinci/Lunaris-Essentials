package io.github.martindavinci.lunaris.readaloud.ui.theme

import androidx.compose.ui.graphics.Color

// Violet in place of the family azure, on the same neutral surfaces. Red stays for warnings.
val LunarisBackground = Color(0xFF15171C)
val LunarisSurface = Color(0xFF1E2127)
val LunarisSurfaceVariant = Color(0xFF2B2F37)
val LunarisSurfaceHigh = Color(0xFF262A31)
val LunarisOnSurface = Color(0xFFECEEF1)
val LunarisOnSurfaceVariant = Color(0xFFAAB0B9)
val LunarisOutline = Color(0xFF3B414A)
val ReadAccent = Color(0xFFB388FF)
val ReadOnAccent = Color(0xFF210A45)
val ReadAccentSoft = Color(0xFFC9B6EE)
val LunarisWarning = Color(0xFF93221B)
val LunarisOnWarning = Color(0xFFFFDAD6)
val LunarisError = Color(0xFFF2B8B5)

// The deep violet, in both themes: the button that opens a document, Boost, and what is switched on.
val ReadDeep = Color(0xFF43236F)
val ReadOnDeep = Color(0xFFF6F1FC)

// The sentence being read.
val ReadSentence = Color(0xFF3A2560)
val ReadOnSentence = Color(0xFFF6F1FC)
val ReadLightSentence = Color(0xFFE6DAFB)
val ReadLightOnSentence = Color(0xFF171A1F)

// The player bar under the text: graphite with a touch of violet, apart from the page.
val ReadBar = Color(0xFF272038)
val ReadBarTrack = Color(0xFF3D3354)
val ReadOnBarSoft = Color(0xFFB6ADC9)
val ReadLightBar = Color(0xFFECE5F8)
val ReadLightBarTrack = Color(0xFFD5CAEC)
val ReadLightOnBarSoft = Color(0xFF574E6A)

// Borders of controls: 3:1 on the background, as WCAG asks for what can be touched.
val ReadControlBorder = Color(0xFF78808C)
val ReadLightControlBorder = Color(0xFF7E8691)

// Light palette: the same violet, darkened for contrast on white.
val LunarisLightBackground = Color(0xFFF6F7F9)
val LunarisLightSurface = Color(0xFFFFFFFF)
val LunarisLightSurfaceVariant = Color(0xFFECEEF2)
val LunarisLightOnSurface = Color(0xFF171A1F)
val LunarisLightOnSurfaceVariant = Color(0xFF5A616B)
val LunarisLightOutline = Color(0xFFD2D6DD)
val ReadLightAccent = Color(0xFF6D3BC4)
val ReadLightOnAccent = Color(0xFFFFFFFF)
val LunarisLightWarning = Color(0xFFFBE3E0)
val LunarisLightOnWarning = Color(0xFF8C1D18)

/** WCAG contrast ratio, from 1 (same colour) to 21 (black on white). */
fun contrastRatio(a: Color, b: Color): Double {
    val la = relativeLuminance(a)
    val lb = relativeLuminance(b)
    return (maxOf(la, lb) + CONTRAST_OFFSET) / (minOf(la, lb) + CONTRAST_OFFSET)
}

private fun relativeLuminance(c: Color): Double =
    LUMA_RED * linear(c.red) + LUMA_GREEN * linear(c.green) + LUMA_BLUE * linear(c.blue)

private fun linear(channel: Float): Double {
    val v = channel.toDouble()
    return if (v <= SRGB_KNEE) v / SRGB_LINEAR_DIVISOR else Math.pow((v + SRGB_OFFSET) / (1 + SRGB_OFFSET), SRGB_GAMMA)
}

private const val CONTRAST_OFFSET = 0.05
private const val LUMA_RED = 0.2126
private const val LUMA_GREEN = 0.7152
private const val LUMA_BLUE = 0.0722
private const val SRGB_KNEE = 0.03928
private const val SRGB_LINEAR_DIVISOR = 12.92
private const val SRGB_OFFSET = 0.055
private const val SRGB_GAMMA = 2.4

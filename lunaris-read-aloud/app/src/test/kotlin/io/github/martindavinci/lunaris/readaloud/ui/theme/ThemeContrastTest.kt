package io.github.martindavinci.lunaris.readaloud.ui.theme

import androidx.compose.ui.graphics.Color
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class ThemeContrastTest {

    private fun assertContrast(name: String, fg: Color, bg: Color, minimum: Double) {
        assertWithMessage(name).that(contrastRatio(fg, bg)).isAtLeast(minimum)
    }

    @Test fun textPairs_reach4point5() {
        val pairs = listOf(
            Triple("accent on dark background", ReadAccent, LunarisBackground),
            Triple("on-accent on accent", ReadOnAccent, ReadAccent),
            Triple("light accent on light surface", ReadLightAccent, LunarisLightSurface),
            Triple("on light accent", ReadLightOnAccent, ReadLightAccent),
            Triple("filled button", ReadOnDeep, ReadDeep),
            Triple("read sentence, dark", ReadOnSentence, ReadSentence),
            Triple("read sentence, light", ReadLightOnSentence, ReadLightSentence),
            Triple("secondary text, dark", LunarisOnSurfaceVariant, LunarisSurfaceVariant),
        )
        pairs.forEach { (name, fg, bg) -> assertContrast(name, fg, bg, TEXT_MINIMUM) }
    }

    @Test fun controlBorders_reach3() {
        assertContrast("border, dark", ReadControlBorder, LunarisBackground, CONTROL_MINIMUM)
        assertContrast("border, light", ReadLightControlBorder, LunarisLightSurface, CONTROL_MINIMUM)
    }

    @Test fun palette_matchesTheDesign() {
        assertWithMessage("accent").that(ReadAccent).isEqualTo(Color(0xFFB388FF))
        assertWithMessage("light accent").that(ReadLightAccent).isEqualTo(Color(0xFF6D3BC4))
        assertWithMessage("deep").that(ReadDeep).isEqualTo(Color(0xFF43236F))
        assertWithMessage("sentence").that(ReadSentence).isEqualTo(Color(0xFF3A2560))
        assertWithMessage("light sentence").that(ReadLightSentence).isEqualTo(Color(0xFFE6DAFB))
    }

    private companion object {
        const val TEXT_MINIMUM = 4.5
        const val CONTROL_MINIMUM = 3.0
    }
}

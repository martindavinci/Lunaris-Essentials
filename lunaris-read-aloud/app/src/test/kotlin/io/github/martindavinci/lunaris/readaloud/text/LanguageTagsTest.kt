package io.github.martindavinci.lunaris.readaloud.text

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LanguageTagsTest {

    @Test fun tags_reduceToLanguageAndRegion() {
        val cases = mapOf(
            "it" to "it", "ita" to "it", "ITA" to "it", "eng" to "en", "fre" to "fr", "it_IT" to "it-IT",
            "IT-it" to "it-IT", " en-gb " to "en-GB", "zh-Hant-TW" to "zh-TW", "es-419" to "es-419",
            "zh-Hans" to "zh-CN", "en-UK" to "en-GB", "Italian" to "it", "italiano" to "it", "it,en" to "it",
            "it_IT.UTF-8" to "it-IT", "en-u-ca-gregory" to "en", "jp" to "ja", "kr" to "ko", "\"en-GB\"" to "en-GB",
            "(it)" to "it",
        )
        cases.forEach { (tag, canonical) -> assertThat(LanguageTags.parse(tag)).isEqualTo(canonical) }
    }

    @Test fun noLanguage_isNull() {
        listOf("", "   ", null, "und", "mul", "zxx", "UND", "und-US").forEach {
            assertThat(LanguageTags.parse(it)).isNull()
        }
    }

    @Test fun primary_dropsTheRegion() {
        assertThat(LanguageTags.primary("it-IT")).isEqualTo("it")
        assertThat(LanguageTags.primary(null)).isNull()
    }
}

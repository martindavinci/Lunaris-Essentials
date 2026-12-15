package io.github.martindavinci.lunaris.readaloud.engine

/**
 * The voices to offer: offline ones first, then those that need the internet (decision 8), each group by
 * language and best quality first.
 */
class VoiceCatalog(installed: List<VoiceInfo>) {
    val voices: List<VoiceInfo> = installed.sortedWith(
        compareBy<VoiceInfo>({ it.network }, { it.locale.lowercase() }, { -it.quality }, { it.name }),
    )

    fun byName(name: String?): VoiceInfo? = voices.firstOrNull { it.name == name }

    /** What reads when [voice] needs a network that is gone: the best offline voice of its language. */
    fun fallbackFor(voice: VoiceInfo): VoiceInfo? =
        voices.filter { !it.network && it.language == voice.language }
            .minByOrNull { if (it.locale.equals(voice.locale, ignoreCase = true)) 0 else 1 }

    /** The voice for a document in [lang] when the person chose none: same region first, offline first. */
    fun bestFor(lang: String?): VoiceInfo? {
        if (lang.isNullOrBlank()) return null
        val language = lang.substringBefore('-').lowercase()
        return voices.filter { it.language == language }
            .minByOrNull { (if (it.locale.equals(lang, ignoreCase = true)) 0 else 2) + (if (it.network) 1 else 0) }
    }
}

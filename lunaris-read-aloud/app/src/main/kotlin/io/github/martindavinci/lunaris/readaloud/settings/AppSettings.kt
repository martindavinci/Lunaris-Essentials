package io.github.martindavinci.lunaris.readaloud.settings

/** How the voice is made: the engine speaks at the asked speed, or files are made ahead and sped up here. */
enum class AudioMode { DIRECT, PREPARED }

/**
 * Two remembered speeds: [boostOn] switches from [normalRate] to [boostRate], from the player or the notification.
 * [alarmOnFailure]: a short tone when reading stops with the screen off. [textScale] multiplies the reading text.
 * [followEachParagraph]: after a scroll by hand, the text goes back to the voice at the next paragraph.
 * [voices]: the voice chosen for each language, by language code. [voiceMax]: the fastest speed each voice
 * has really read at, by voice name.
 */
data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val normalRate: Float = DEFAULT_NORMAL_RATE,
    val boostRate: Float = DEFAULT_BOOST_RATE,
    val boostOn: Boolean = false,
    val audioMode: AudioMode = AudioMode.PREPARED,
    val alarmOnFailure: Boolean = true,
    val stopAtChapterEnd: Boolean = false,
    val followEachParagraph: Boolean = true,
    val textScale: Float = 1.0f,
    val voices: Map<String, String> = emptyMap(),
    val voiceMax: Map<String, Float> = emptyMap(),
) {
    val currentRate: Float get() = if (boostOn) boostRate else normalRate

    companion object {
        const val MIN_RATE = 0.5f
        const val MAX_RATE = 4.0f
        const val DEFAULT_NORMAL_RATE = 1.0f
        const val DEFAULT_BOOST_RATE = 2.5f
    }
}

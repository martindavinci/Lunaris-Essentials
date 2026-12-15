package io.github.martindavinci.lunaris.readaloud.service

import io.github.martindavinci.lunaris.readaloud.engine.VoiceChoice
import io.github.martindavinci.lunaris.readaloud.store.DocumentRecord
import io.github.martindavinci.lunaris.readaloud.text.LanguageTags
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The voices of the reading: the one chosen for each language, the one reading now, and the fastest speed
 * each has really finished a sentence at, saved only when it grows.
 */
internal class SessionVoices(private val record: suspend (String, Float) -> Unit, private val scope: CoroutineScope) {
    private var chosen: Map<String, String> = emptyMap()
    private val reached = mutableMapOf<String, Float>()

    /** The voice reading now, by name; null for the engine's default. */
    var current: String? = null

    fun choiceFor(doc: DocumentRecord?): VoiceChoice {
        val lang = doc?.lang
        return VoiceChoice(LanguageTags.primary(lang)?.let(chosen::get), lang)
    }

    /** True when the choices changed since the last call. */
    fun update(choices: Map<String, String>): Boolean {
        val changed = choices != chosen
        chosen = choices
        return changed
    }

    fun finished(rate: Float) {
        val name = current ?: return
        if (rate <= (reached[name] ?: 0f)) return
        reached[name] = rate
        scope.launch { record(name, rate) }
    }
}

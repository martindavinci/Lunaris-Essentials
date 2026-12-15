package io.github.martindavinci.lunaris.readaloud.ui.voice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.martindavinci.lunaris.readaloud.engine.VoiceCatalog
import io.github.martindavinci.lunaris.readaloud.engine.VoiceInfo
import io.github.martindavinci.lunaris.readaloud.service.ReadingControls
import io.github.martindavinci.lunaris.readaloud.settings.SettingsStore
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import io.github.martindavinci.lunaris.readaloud.text.LanguageTags
import javax.inject.Inject
import javax.inject.Named
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The phone's voices, and a short sample read with one of them. */
interface VoiceSource {
    suspend fun voices(): List<VoiceInfo>
    fun sample(voice: VoiceInfo, text: String, rate: Float)
    fun close()
}

/** [code]: the short id in the voice's name ("itd"); [maxRate]: the fastest speed it has read at, once known. */
data class VoiceRow(val name: String, val locale: String, val code: String, val network: Boolean, val chosen: Boolean, val maxRate: Float?)

/** One language: [isDocument] for the language of the document being read, which comes first. */
data class VoiceGroup(val lang: String, val isDocument: Boolean, val voices: List<VoiceRow>)

data class VoiceUiState(val groups: List<VoiceGroup> = emptyList(), val loading: Boolean = true)

sealed interface VoiceAction {
    data class Choose(val voice: VoiceInfo) : VoiceAction
    data class Sample(val voice: VoiceInfo) : VoiceAction
}

@HiltViewModel
class VoiceViewModel @Inject constructor(
    private val source: VoiceSource,
    private val store: SentenceStore,
    private val controls: ReadingControls,
    private val settings: SettingsStore,
    @param:Named(SAMPLE_TEXT) private val sampleText: String,
) : ViewModel() {
    private val catalog = MutableStateFlow<VoiceCatalog?>(null)
    private val docLang = flow { emit(controls.state.value.docId?.let { store.document(it)?.lang }?.let(LanguageTags::primary)) }

    val state: StateFlow<VoiceUiState> = combine(catalog, docLang, settings.settings) { catalog, lang, s ->
        if (catalog == null) VoiceUiState() else VoiceUiState(groups(catalog, lang, s.voices, s.voiceMax), loading = false)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, VoiceUiState())

    init {
        viewModelScope.launch { catalog.value = VoiceCatalog(source.voices()) }
    }

    fun onAction(action: VoiceAction) {
        viewModelScope.launch {
            when (action) {
                is VoiceAction.Choose -> settings.setVoice(LanguageTags.primary(action.voice.locale) ?: action.voice.language, action.voice.name)
                is VoiceAction.Sample -> {
                    val session = controls.state.value
                    if (session.reading) controls.pause()
                    source.sample(action.voice, session.detail.ifBlank { sampleText }, session.rate)
                }
            }
        }
    }

    override fun onCleared() {
        source.close()
    }

    private fun groups(catalog: VoiceCatalog, docLang: String?, chosen: Map<String, String>, max: Map<String, Float>): List<VoiceGroup> {
        val byLang = catalog.voices.groupBy { it.language }
        val langs = (listOfNotNull(docLang) + byLang.keys.sorted()).distinct()
        return langs.map { lang ->
            val voices = byLang[lang].orEmpty()
            VoiceGroup(lang, lang == docLang, voices.map { v -> row(v, chosen[lang] == v.name, max[v.name]) })
        }
    }

    private fun row(voice: VoiceInfo, chosen: Boolean, max: Float?) =
        VoiceRow(voice.name, voice.locale, code(voice.name), voice.network, chosen, max)

    /** "it-it-x-itd-network" gives "itd": the part that tells voices of one language apart. */
    private fun code(name: String): String = name.split('-').let { parts ->
        val x = parts.indexOf("x")
        if (x >= 0 && x + 1 < parts.size) parts[x + 1] else name
    }

    companion object {
        const val SAMPLE_TEXT = "voice_sample"
    }
}

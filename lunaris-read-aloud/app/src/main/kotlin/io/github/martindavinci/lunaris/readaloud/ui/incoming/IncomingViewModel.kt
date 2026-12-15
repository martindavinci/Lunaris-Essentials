package io.github.martindavinci.lunaris.readaloud.ui.incoming

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.martindavinci.lunaris.readaloud.importer.Incoming
import io.github.martindavinci.lunaris.readaloud.importer.IncomingText
import io.github.martindavinci.lunaris.readaloud.importer.LockedPdf
import io.github.martindavinci.lunaris.readaloud.importer.OpenOutcome
import io.github.martindavinci.lunaris.readaloud.importer.PasteTitle
import io.github.martindavinci.lunaris.readaloud.importer.TextImporter
import io.github.martindavinci.lunaris.readaloud.player.ReadingMachine
import io.github.martindavinci.lunaris.readaloud.service.ReadingControls
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import javax.inject.Inject
import javax.inject.Named
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Where text comes from besides an intent: the clipboard, read only on a tap, and files. */
interface IncomingSources {
    fun clipboard(): String?
    suspend fun open(uri: String, mime: String?): OpenOutcome
    suspend fun unlock(pdf: LockedPdf, password: String): OpenOutcome
    fun forget(pdf: LockedPdf)
}

/** A locked PDF waiting for its password; [wrong] after one that did not open it. The password is never kept. */
data class PasswordAsk(val pdf: LockedPdf, val wrong: Boolean)

/** A text that arrived while another one is being read: read it now, keep it for later, or drop it. */
data class Offer(
    val title: String,
    val length: Int,
    val minutes: Int,
    val rate: Float,
    val readingTitle: String,
    val preview: String,
)

enum class IncomingNotice { ONLY_LINK, EMPTY_CLIPBOARD, UNSUPPORTED, TOO_BIG, UNREADABLE, PROTECTED, DAMAGED, SCAN, TWO_COLUMNS }

/** [languageFor]: a text just received whose language could not be told; it is read once the person says it. */
data class IncomingUiState(
    val offer: Offer? = null,
    val notice: IncomingNotice? = null,
    val languageFor: Long? = null,
    val password: PasswordAsk? = null,
)

sealed interface IncomingAction {
    data object Paste : IncomingAction
    data object ReadNow : IncomingAction
    data object Add : IncomingAction
    data object Cancel : IncomingAction
    data object Dismiss : IncomingAction
    data class SetLanguage(val lang: String) : IncomingAction
    data object CancelLanguage : IncomingAction

    class Unlock(val password: String) : IncomingAction
    data object CancelPassword : IncomingAction
}

/** Everything that brings text in: shares, "open with", the paste button and the file picker. */
@HiltViewModel
class IncomingViewModel @Inject constructor(
    private val importer: TextImporter,
    private val store: SentenceStore,
    private val controls: ReadingControls,
    private val sources: IncomingSources,
    @param:Named(UNTITLED) private val untitled: String,
) : ViewModel() {
    private val _state = MutableStateFlow(IncomingUiState())
    val state: StateFlow<IncomingUiState> = _state.asStateFlow()
    private var pending: String? = null
    private val _openReader = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** A text or file just started reading: the reading screen opens. */
    val openReader: SharedFlow<Unit> = _openReader.asSharedFlow()

    fun receive(request: IncomingText.Request) {
        when (val incoming = IncomingText.classify(request)) {
            is Incoming.Text -> text(incoming.text)
            is Incoming.OnlyLink -> notice(IncomingNotice.ONLY_LINK)
            is Incoming.File -> openFile(incoming.uri, incoming.mime)
            Incoming.Empty -> Unit
        }
    }

    fun openFile(uri: String, mime: String?) {
        viewModelScope.launch { handle(sources.open(uri, mime)) }
    }

    private suspend fun handle(outcome: OpenOutcome) {
        _state.value = _state.value.copy(password = (outcome as? OpenOutcome.Locked)?.let { PasswordAsk(it.pdf, it.wrong) })
        when (outcome) {
            is OpenOutcome.Opened -> {
                readOrAsk(outcome.docId)
                if (outcome.twoColumns) notice(IncomingNotice.TWO_COLUMNS)
            }
            is OpenOutcome.Locked -> Unit
            OpenOutcome.Unsupported -> notice(IncomingNotice.UNSUPPORTED)
            OpenOutcome.TooBig -> notice(IncomingNotice.TOO_BIG)
            OpenOutcome.Unreadable -> notice(IncomingNotice.UNREADABLE)
            OpenOutcome.Protected -> notice(IncomingNotice.PROTECTED)
            OpenOutcome.Damaged -> notice(IncomingNotice.DAMAGED)
            OpenOutcome.Scan -> notice(IncomingNotice.SCAN)
        }
    }

    fun onAction(action: IncomingAction) {
        when (action) {
            IncomingAction.Paste -> sources.clipboard()?.takeIf { it.isNotBlank() }?.let(::text)
                ?: notice(IncomingNotice.EMPTY_CLIPBOARD)
            IncomingAction.ReadNow -> take(play = true)
            IncomingAction.Add -> take(play = false)
            IncomingAction.Cancel -> {
                pending = null
                _state.value = _state.value.copy(offer = null)
            }
            IncomingAction.Dismiss -> _state.value = _state.value.copy(notice = null)
            is IncomingAction.SetLanguage -> _state.value.languageFor?.let { id ->
                _state.value = _state.value.copy(languageFor = null)
                viewModelScope.launch {
                    store.setLanguage(id, action.lang)
                    read(id)
                }
            }
            IncomingAction.CancelLanguage -> _state.value = _state.value.copy(languageFor = null)
            is IncomingAction.Unlock -> _state.value.password?.let { ask ->
                viewModelScope.launch { handle(sources.unlock(ask.pdf, action.password)) }
            }
            IncomingAction.CancelPassword -> _state.value.password?.let { ask ->
                sources.forget(ask.pdf)
                _state.value = _state.value.copy(password = null)
            }
        }
    }

    /** While another text is read, ask; otherwise read it at once. */
    private fun text(text: String) {
        val session = controls.state.value
        if (!session.reading) {
            pending = text
            take(play = true)
            return
        }
        pending = text
        val minutes = (text.length / (ReadingMachine.SEED_CHARS_PER_SECOND * session.rate) / SECONDS).roundToInt()
        _state.value = _state.value.copy(
            offer = Offer(
                title = PasteTitle.of(text, untitled), length = text.length, minutes = minutes, rate = session.rate,
                readingTitle = session.title, preview = text.take(PREVIEW_CHARS),
            ),
        )
    }

    private fun take(play: Boolean) {
        val text = pending ?: return
        pending = null
        _state.value = _state.value.copy(offer = null)
        viewModelScope.launch {
            val id = importer.paste(text, untitled)
            if (play) readOrAsk(id)
        }
    }

    /** Never the phone's language in silence: a text whose language is unknown asks first. */
    private suspend fun readOrAsk(id: Long) {
        if (store.document(id)?.lang == null) {
            _state.value = _state.value.copy(languageFor = id)
            return
        }
        read(id)
    }

    private suspend fun read(id: Long) {
        controls.play(id, null)
        _openReader.tryEmit(Unit)
    }

    private fun notice(notice: IncomingNotice) {
        _state.value = _state.value.copy(notice = notice)
    }

    companion object {
        /** The title of a pasted text with no words in its first lines. */
        const val UNTITLED = "untitled"
        private const val SECONDS = 60f
        private const val PREVIEW_CHARS = 280
    }
}

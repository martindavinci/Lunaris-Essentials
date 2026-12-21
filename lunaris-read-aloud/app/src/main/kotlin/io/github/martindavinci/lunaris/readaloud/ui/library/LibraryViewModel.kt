package io.github.martindavinci.lunaris.readaloud.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.martindavinci.lunaris.readaloud.service.DeathMarker
import io.github.martindavinci.lunaris.readaloud.service.ReadingControls
import io.github.martindavinci.lunaris.readaloud.service.SessionUi
import io.github.martindavinci.lunaris.readaloud.settings.AppSettings
import io.github.martindavinci.lunaris.readaloud.settings.SettingsStore
import io.github.martindavinci.lunaris.readaloud.store.DocProgress
import io.github.martindavinci.lunaris.readaloud.store.DocumentRecord
import io.github.martindavinci.lunaris.readaloud.store.ImportStatus
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LibraryUiState(
    val rows: List<LibraryRow> = emptyList(),
    val shelf: Shelf = Shelf(),
    val session: SessionUi = SessionUi(),
    /** A document without a language that is about to be read: the person picks one first. */
    val languageFor: Long? = null,
    /** A reading Android stopped by killing the app, to resume. */
    val killed: Long? = null,
)

sealed interface LibraryAction {
    data class Play(val id: Long) : LibraryAction
    data class SetLanguage(val id: Long, val lang: String) : LibraryAction
    data object CancelLanguage : LibraryAction
    data class Remove(val id: Long) : LibraryAction
    data object ResumeKilled : LibraryAction
    data object DismissKilled : LibraryAction
    data object PlayPause : LibraryAction
}

/** Whether a document's file can still be opened. */
fun interface FileCheck {
    fun exists(uri: String): Boolean
}

@HiltViewModel
class LibraryViewModel internal constructor(
    private val store: SentenceStore,
    private val controls: ReadingControls,
    private val files: FileCheck,
    settings: Flow<AppSettings>,
    marker: DeathMarker,
    io: CoroutineDispatcher,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) : ViewModel() {
    @Inject constructor(store: SentenceStore, controls: ReadingControls, files: FileCheck, settings: SettingsStore, marker: DeathMarker) :
        this(store, controls, files, settings.settings, marker, Dispatchers.IO)

    private val local = MutableStateFlow(Local(killed = marker.takeAtLaunch()))
    private val _openReader = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Once per document started from here: the reading screen opens. */
    val openReader: SharedFlow<Unit> = _openReader.asSharedFlow()

    // The place is saved at every sentence: recount only when a document changes block or status.
    private val progress = store.documents()
        .map { docs -> docs.map { Triple(it.id, it.place?.let { p -> p.section to p.block }, it.status) } }
        .distinctUntilChanged()
        .map { withContext(io) { store.progress() } }

    // Checking files asks other apps' providers: off the main thread, and only when the files listed change.
    private val missing = store.documents()
        .map { docs -> docs.mapNotNull { doc -> doc.uri?.let { doc.id to it } } }
        .distinctUntilChanged()
        .map { uris -> withContext(io) { uris.filterNot { (_, uri) -> files.exists(uri) }.map { it.first }.toSet() } }

    private val rows = combine(store.documents(), progress, missing, settings) { docs, progress, missing, s ->
        docs.map { row(it, progress[it.id], it.id in missing, s.currentRate) }
    }

    val state: StateFlow<LibraryUiState> = combine(rows, controls.state, local) { rows, session, local ->
        LibraryUiState(rows, Shelf.of(rows, session.docId, clock(), zone()), session, local.languageFor, local.killed)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LibraryUiState())

    fun onAction(action: LibraryAction) {
        viewModelScope.launch {
            when (action) {
                is LibraryAction.Play -> play(action.id)
                is LibraryAction.SetLanguage -> {
                    store.setLanguage(action.id, action.lang)
                    local.value = local.value.copy(languageFor = null)
                    controls.play(action.id, null)
                    _openReader.tryEmit(Unit)
                }
                LibraryAction.CancelLanguage -> local.value = local.value.copy(languageFor = null)
                is LibraryAction.Remove -> {
                    if (controls.state.value.docId == action.id) controls.stop()
                    store.remove(action.id)
                }
                LibraryAction.ResumeKilled -> local.value.killed?.let {
                    local.value = local.value.copy(killed = null)
                    play(it)
                }
                LibraryAction.DismissKilled -> local.value = local.value.copy(killed = null)
                LibraryAction.PlayPause -> if (controls.state.value.reading) controls.pause() else controls.resume()
            }
        }
    }

    /** Never the phone's language in silence: a document that does not say its own asks once. */
    private suspend fun play(id: Long) {
        val doc = store.document(id) ?: return
        if (doc.lang == null) {
            local.value = local.value.copy(languageFor = id)
            return
        }
        controls.play(id, null)
        _openReader.tryEmit(Unit)
    }

    private fun row(doc: DocumentRecord, progress: DocProgress?, missing: Boolean, rate: Float): LibraryRow {
        val total = progress?.total ?: 0L
        val done = progress?.done ?: 0L
        return LibraryRow(
            id = doc.id, title = doc.title, format = doc.format, started = doc.place != null,
            failed = doc.status is ImportStatus.Failed, missing = missing,
            progress = doc.place?.let { if (total > 0) done.toFloat() / total else 0f },
            minutesLeft = minutesLeft(total - done, rate), openedMillis = doc.openedMillis, chapter = progress?.chapter,
        )
    }

    private data class Local(val languageFor: Long? = null, val killed: Long? = null)
}

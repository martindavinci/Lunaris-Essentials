package io.github.martindavinci.lunaris.readaloud.ui.contents

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.martindavinci.lunaris.readaloud.service.ReadingControls
import io.github.martindavinci.lunaris.readaloud.store.Bookmark
import io.github.martindavinci.lunaris.readaloud.store.Place
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** A chapter of the contents; [title] null when the document gives none. */
data class SectionRow(val index: Int, val title: String?, val current: Boolean)

data class ContentsUiState(
    val title: String = "",
    val sections: List<SectionRow> = emptyList(),
    val bookmarks: List<Bookmark> = emptyList(),
    /** The bookmark just removed, while it can still be put back. */
    val undo: Bookmark? = null,
)

sealed interface ContentsAction {
    data class Go(val place: Place) : ContentsAction
    data object Mark : ContentsAction
    data class Remove(val mark: Bookmark) : ContentsAction
    data object Undo : ContentsAction
    data object UndoGone : ContentsAction
}

/** Contents and bookmarks of the document being read. Going somewhere follows the tap rule of the reading. */
@HiltViewModel
class ContentsVm @Inject constructor(
    private val store: SentenceStore,
    private val controls: ReadingControls,
) : ViewModel() {
    private val _state = MutableStateFlow(ContentsUiState())
    val state: StateFlow<ContentsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { load() }
    }

    fun onAction(action: ContentsAction) {
        viewModelScope.launch {
            when (action) {
                is ContentsAction.Go -> controls.tap(action.place)
                ContentsAction.Mark -> mark()
                is ContentsAction.Remove -> {
                    val removed = store.removeBookmark(action.mark.id)
                    _state.value = _state.value.copy(undo = removed)
                    refreshMarks()
                }
                ContentsAction.Undo -> _state.value.undo?.let {
                    store.restoreBookmark(it)
                    _state.value = _state.value.copy(undo = null)
                    refreshMarks()
                }
                ContentsAction.UndoGone -> _state.value = _state.value.copy(undo = null)
            }
        }
    }

    private suspend fun load() {
        val session = controls.state.value
        val id = session.docId ?: return
        val sections = store.sections(id).map { SectionRow(it.index, it.title, it.index == session.place?.section) }
        _state.value = _state.value.copy(title = session.title, sections = sections, bookmarks = store.bookmarks(id))
    }

    /** Marks the sentence being read, with its own words as the bookmark's text. */
    private suspend fun mark() {
        val session = controls.state.value
        val id = session.docId ?: return
        val place = session.place ?: return
        val block = store.blocks(id, place.section).getOrNull(place.block) ?: return
        val text = block.sentences.getOrNull(place.sentence)?.let(block.text::substring) ?: block.text
        store.addBookmark(id, place, text)
        refreshMarks()
    }

    private suspend fun refreshMarks() {
        val id = controls.state.value.docId ?: return
        _state.value = _state.value.copy(bookmarks = store.bookmarks(id))
    }
}

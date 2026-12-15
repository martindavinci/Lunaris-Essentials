package io.github.martindavinci.lunaris.readaloud.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.martindavinci.lunaris.readaloud.service.ReadingControls
import io.github.martindavinci.lunaris.readaloud.store.Place
import io.github.martindavinci.lunaris.readaloud.store.SearchText
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** A match: its chapter, a piece of text around it, and where in that piece the match is. */
data class SearchRow(val place: Place, val chapter: String?, val snippet: String, val match: IntRange)

data class SearchUiState(val query: String = "", val results: List<SearchRow> = emptyList(), val chapters: Int = 0)

sealed interface SearchAction {
    data class Query(val text: String) : SearchAction
    data class Open(val place: Place) : SearchAction
}

/** Search in the document being read, accents and case ignored. Opening a result follows the tap rule. */
@HiltViewModel
class SearchVm @Inject constructor(
    private val store: SentenceStore,
    private val controls: ReadingControls,
) : ViewModel() {
    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()
    private var searching: Job? = null

    fun onAction(action: SearchAction) {
        when (action) {
            is SearchAction.Query -> search(action.text)
            is SearchAction.Open -> viewModelScope.launch { controls.tap(action.place) }
        }
    }

    private fun search(query: String) {
        _state.value = _state.value.copy(query = query)
        searching?.cancel()
        searching = viewModelScope.launch {
            val id = controls.state.value.docId ?: return@launch
            val titles = store.sections(id).associate { it.index to it.title }
            val needle = SearchText.fold(query.trim())
            val rows = store.search(id, query).map { hit -> row(hit.place, titles[hit.place.section], hit.text, needle) }
            _state.value = _state.value.copy(results = rows, chapters = rows.map { it.place.section }.distinct().size)
        }
    }

    /** Folding keeps one letter per letter for the scripts read here, so a position in the folded text fits the text. */
    private fun row(place: Place, chapter: String?, text: String, needle: String): SearchRow {
        val at = SearchText.fold(text).indexOf(needle).coerceAtLeast(0)
        val start = (at - AROUND).coerceAtLeast(0)
        val end = (at + needle.length + AROUND).coerceAtMost(text.length)
        val match = (at - start) until (at - start + needle.length).coerceAtMost(end - start)
        return SearchRow(place, chapter, text.substring(start, end), match)
    }

    private companion object {
        const val AROUND = 60
    }
}

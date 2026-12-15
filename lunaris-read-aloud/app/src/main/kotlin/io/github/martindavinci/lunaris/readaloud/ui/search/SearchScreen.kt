package io.github.martindavinci.lunaris.readaloud.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.store.Place
import io.github.martindavinci.lunaris.readaloud.ui.ScreenScaffold
import io.github.martindavinci.lunaris.readaloud.ui.theme.LunarisReadAloudTheme

private val Side = 16.dp
private val RowVertical = 10.dp
private const val ELLIPSIS = "…"

@Composable
fun SearchRoute(onBack: () -> Unit) {
    val viewModel: SearchVm = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    SearchScreen(state, viewModel::onAction, onBack)
}

/** Search in the text; a result is opened by the tap rule: while reading the voice jumps there. */
@Composable
internal fun SearchScreen(state: SearchUiState, onAction: (SearchAction) -> Unit, onBack: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    ScreenScaffold(stringResource(R.string.search_title), onBack) {
        OutlinedTextField(
            value = state.query,
            onValueChange = { onAction(SearchAction.Query(it)) },
            placeholder = { Text(stringResource(R.string.search_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = Side).focusRequester(focus),
        )
        if (state.query.isNotBlank()) {
            Text(
                pluralStringResource(R.plurals.search_results, state.results.size, state.results.size) + " " +
                    pluralStringResource(R.plurals.search_chapters, state.chapters, state.chapters),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(Side),
            )
        }
        LazyColumn(Modifier.weight(1f)) {
            items(state.results, key = { "${it.place.section}:${it.place.block}" }) { row ->
                Column(Modifier.fillMaxWidth().clickable { onAction(SearchAction.Open(row.place)); onBack() }.padding(horizontal = Side, vertical = RowVertical)) {
                    row.chapter?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
                    Text(highlighted(row))
                }
            }
            item { Text(stringResource(R.string.search_rule), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(Side)) }
        }
    }
}

private fun highlighted(row: SearchRow) = buildAnnotatedString {
    append(ELLIPSIS)
    append(row.snippet.substring(0, row.match.first))
    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(row.snippet.substring(row.match)) }
    append(row.snippet.substring(row.match.last + 1))
    append(ELLIPSIS)
}

@Preview
@Composable
private fun SearchPreview() {
    val rows = listOf(SearchRow(Place(6, 2, 1), "Capitolo 7 · Il ritorno", "Qualcuno aveva ridipinto la porta di verde", 28 until 33))
    LunarisReadAloudTheme { Surface { SearchScreen(SearchUiState("porta", rows, 1), {}, {}) } }
}

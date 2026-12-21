package io.github.martindavinci.lunaris.readaloud.ui.library

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.martindavinci.lunaris.readaloud.R

private val HeaderPadding = 16.dp
private val HeaderBottom = 4.dp

/** The document to continue, then the others opened today and before; a long press offers to remove one. */
@Composable
internal fun ShelfList(
    state: LibraryUiState,
    onAction: (LibraryAction) -> Unit,
    onPick: () -> Unit,
    onOpenReader: () -> Unit,
    modifier: Modifier,
    onRemove: (LibraryRow) -> Unit,
) {
    val shelf = state.shelf
    LazyColumn(modifier) {
        shelf.current?.let { row ->
            item(key = row.id) {
                val live = row.id == state.session.docId
                val info = ContinueInfo(
                    title = row.title,
                    chapter = if (live) state.session.chapter ?: row.chapter else row.chapter,
                    progress = if (live) state.session.progress else row.progress ?: 0f,
                    minutesLeft = row.minutesLeft,
                    reading = live && state.session.reading,
                )
                val play = { onAction(LibraryAction.Play(row.id)) }
                ContinueCard(
                    info,
                    onOpen = if (live) onOpenReader else play,
                    onPlayPause = if (live) ({ onAction(LibraryAction.PlayPause) }) else play,
                    onRemove = { onRemove(row) },
                )
            }
        }
        listOf(R.string.library_today to shelf.today, R.string.library_earlier to shelf.earlier).forEach { (title, rows) ->
            if (rows.isNotEmpty()) {
                item(key = title) { Header(title) }
                items(rows, key = { it.id }) { row ->
                    LibraryRowItem(row, { onAction(LibraryAction.Play(row.id)) }, { onRemove(row) }, onPick)
                }
            }
        }
    }
}

@Composable
private fun Header(title: Int) {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = HeaderPadding, end = HeaderPadding, top = HeaderPadding, bottom = HeaderBottom),
    )
}

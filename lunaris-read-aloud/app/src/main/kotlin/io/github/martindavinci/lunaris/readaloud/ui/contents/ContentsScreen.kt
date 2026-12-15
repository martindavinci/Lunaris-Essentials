package io.github.martindavinci.lunaris.readaloud.ui.contents

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.store.Bookmark
import io.github.martindavinci.lunaris.readaloud.store.Place
import io.github.martindavinci.lunaris.readaloud.ui.ScreenScaffold
import io.github.martindavinci.lunaris.readaloud.ui.theme.LunarisReadAloudTheme
import kotlinx.coroutines.launch

private val Side = 16.dp
private val RowVertical = 12.dp
private const val MARK_LINES = 2

@Composable
fun ContentsRoute(onBack: () -> Unit) {
    val viewModel: ContentsVm = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    ContentsScreen(state, viewModel::onAction, onBack)
}

/** Chapters and bookmarks. A tap goes there by the tap rule; a long press removes a bookmark, with Undo. */
@Composable
internal fun ContentsScreen(state: ContentsUiState, onAction: (ContentsAction) -> Unit, onBack: () -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val removed = stringResource(R.string.contents_removed)
    val undo = stringResource(R.string.undo)
    fun remove(mark: Bookmark) {
        onAction(ContentsAction.Remove(mark))
        // Launched here, not in an effect keyed on the undo state: clearing that state would cancel it.
        scope.launch {
            val result = snackbar.showSnackbar(removed, undo, duration = SnackbarDuration.Short)
            onAction(if (result == SnackbarResult.ActionPerformed) ContentsAction.Undo else ContentsAction.UndoGone)
        }
    }
    Box(Modifier.fillMaxSize()) {
        ScreenScaffold(stringResource(R.string.contents_title), onBack) {
            LazyColumn(Modifier.weight(1f)) {
                items(state.sections, key = { "s${it.index}" }) { section ->
                    Text(
                        section.title ?: stringResource(R.string.contents_section, section.index + 1),
                        fontWeight = if (section.current) FontWeight.Bold else FontWeight.Normal,
                        color = if (section.current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth()
                            .combinedClickable(onClick = { onAction(ContentsAction.Go(Place(section.index, 0, 0))); onBack() })
                            .padding(horizontal = Side, vertical = RowVertical),
                    )
                }
                item {
                    Text(stringResource(R.string.contents_bookmarks), style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(Side))
                }
                items(state.bookmarks, key = { "b${it.id}" }) { mark ->
                    Text(
                        mark.text,
                        maxLines = MARK_LINES,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                            .combinedClickable(
                                onClick = { onAction(ContentsAction.Go(mark.place)); onBack() },
                                onLongClick = { remove(mark) },
                                onLongClickLabel = stringResource(R.string.library_remove),
                            )
                            .padding(horizontal = Side, vertical = RowVertical),
                    )
                }
                item {
                    Text(stringResource(R.string.contents_hint), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(Side))
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { onAction(ContentsAction.Mark) },
            icon = { Icon(Icons.Filled.BookmarkAdd, contentDescription = null) },
            text = { Text(stringResource(R.string.contents_mark)) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(Side),
        )
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@Preview
@Composable
private fun ContentsPreview() {
    val state = ContentsUiState(
        title = "La casa sul faro",
        sections = listOf(SectionRow(0, "1. L'arrivo", false), SectionRow(1, "7. Il ritorno", true)),
        bookmarks = listOf(Bookmark(1, 1, Place(1, 2, 0), "Qualcuno aveva ridipinto la porta di verde.", 0)),
    )
    LunarisReadAloudTheme { Surface { ContentsScreen(state, {}, {}) } }
}

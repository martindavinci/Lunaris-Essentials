package io.github.martindavinci.lunaris.readaloud.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.store.Format
import io.github.martindavinci.lunaris.readaloud.ui.theme.LunarisReadAloudTheme

private val IconSize = 28.dp
private val IconCorner = 8.dp
private val BarPadding = 16.dp
private val EmptyPadding = 32.dp
private val ButtonSpacing = 12.dp

/** What the picker offers: text, Markdown, EPUB, PDF, and files whose type the phone does not know. */
private val PICKER_TYPES = arrayOf(
    "text/plain", "text/markdown", "text/x-markdown", "application/epub+zip", "application/pdf", "application/octet-stream",
)

@Composable
fun LibraryRoute(onOpenSettings: () -> Unit, onOpenFile: (String) -> Unit, onPaste: () -> Unit, onOpenReader: () -> Unit) {
    val viewModel: LibraryViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.openReader.collect { onOpenReader() } }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { onOpenFile(it.toString()) }
    }
    LibraryScreen(state, viewModel::onAction, onOpenSettings, { picker.launch(PICKER_TYPES) }, onPaste, onOpenReader)
}

@Composable
internal fun LibraryScreen(
    state: LibraryUiState,
    onAction: (LibraryAction) -> Unit,
    onOpenSettings: () -> Unit,
    onPick: () -> Unit,
    onPaste: () -> Unit,
    onOpenReader: () -> Unit,
) {
    var removing by remember { mutableStateOf<LibraryRow?>(null) }
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        TopBar(onOpenSettings)
        if (state.killed != null) {
            KilledBanner(onResume = { onAction(LibraryAction.ResumeKilled) }, onDismiss = { onAction(LibraryAction.DismissKilled) })
        }
        Row(Modifier.fillMaxWidth().padding(BarPadding), horizontalArrangement = Arrangement.spacedBy(ButtonSpacing)) {
            Button(onClick = onPick, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.library_open)) }
            OutlinedButton(onClick = onPaste) { Text(stringResource(R.string.library_paste)) }
        }
        if (state.rows.isEmpty()) {
            Empty(Modifier.weight(1f))
        } else {
            Text(
                stringResource(R.string.library_recent),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = BarPadding),
            )
            LazyColumn(Modifier.weight(1f)) {
                items(state.rows, key = { it.id }) { row ->
                    LibraryRowItem(row, { onAction(LibraryAction.Play(row.id)) }, { removing = row }, onPick)
                }
            }
        }
        if (state.session.docId != null) {
            MiniPlayer(state.session, onPlayPause = { onAction(LibraryAction.PlayPause) }, onOpen = onOpenReader)
        }
    }
    state.languageFor?.let { id ->
        LanguageQuestion(onChoose = { onAction(LibraryAction.SetLanguage(id, it)) }, onDismiss = { onAction(LibraryAction.CancelLanguage) })
    }
    removing?.let { row ->
        RemoveQuestion(row.title, onRemove = { onAction(LibraryAction.Remove(row.id)); removing = null }, onDismiss = { removing = null })
    }
}

@Composable
private fun TopBar(onOpenSettings: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = BarPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BarPadding / 2),
    ) {
        Image(
            painter = painterResource(R.drawable.lunaris_icon),
            contentDescription = null,
            modifier = Modifier.size(IconSize).clip(RoundedCornerShape(IconCorner)),
        )
        Text(stringResource(R.string.library_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        IconButton(onClick = onOpenSettings) {
            Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings_title))
        }
    }
}

@Composable
private fun Empty(modifier: Modifier) {
    Box(modifier.fillMaxWidth().padding(EmptyPadding), contentAlignment = Alignment.Center) {
        Column(verticalArrangement = Arrangement.spacedBy(ButtonSpacing)) {
            Text(stringResource(R.string.library_empty), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            Text(
                stringResource(R.string.library_empty_share),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Preview
@Composable
private fun LibraryScreenPreview() {
    val rows = listOf(
        LibraryRow(1, "La casa sul faro", Format.EPUB, started = true, failed = false, missing = false),
        LibraryRow(2, "Capitolo 12, tradotto", Format.PASTED, started = false, failed = false, missing = false),
        LibraryRow(3, "Contratto affitto.pdf", Format.PDF, started = true, failed = false, missing = true),
    )
    LunarisReadAloudTheme { Surface { LibraryScreen(LibraryUiState(rows = rows), {}, {}, {}, {}, {}) } }
}

@Preview
@Composable
private fun LibraryEmptyPreview() {
    LunarisReadAloudTheme { Surface { LibraryScreen(LibraryUiState(), {}, {}, {}, {}, {}) } }
}

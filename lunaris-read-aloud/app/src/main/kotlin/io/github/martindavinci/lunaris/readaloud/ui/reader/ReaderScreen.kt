package io.github.martindavinci.lunaris.readaloud.ui.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.player.Status
import io.github.martindavinci.lunaris.readaloud.service.SessionText
import io.github.martindavinci.lunaris.readaloud.service.SessionUi
import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import io.github.martindavinci.lunaris.readaloud.store.Place
import io.github.martindavinci.lunaris.readaloud.ui.player.PlayerSheet
import io.github.martindavinci.lunaris.readaloud.ui.player.ReaderBar
import io.github.martindavinci.lunaris.readaloud.ui.theme.LunarisReadAloudTheme
import kotlinx.coroutines.launch

private val BarSpace = 196.dp
private val ChipLift = 188.dp

@Composable
fun ReaderRoute(onBack: () -> Unit, onOpenVoice: () -> Unit, onOpenContents: () -> Unit, onOpenSearch: () -> Unit) {
    val viewModel: ReaderViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    ReaderScreen(state, viewModel::onAction, ReaderLinks(onBack, onOpenVoice, onOpenContents, onOpenSearch))
}

/** Where the reading screen leads. */
class ReaderLinks(val back: () -> Unit, val voice: () -> Unit, val contents: () -> Unit, val search: () -> Unit)

@Composable
internal fun ReaderScreen(state: ReaderUiState, onAction: (ReaderAction) -> Unit, links: ReaderLinks) {
    val listState = rememberLazyListState()
    val follow = remember { FollowVoice() }
    var showBack by remember { mutableStateOf(false) }
    var showPlayer by remember { mutableStateOf(false) }
    var showTextSize by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val byHand = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && follow.following) {
                    follow.userScrolled()
                    showBack = true
                }
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(state.current, state.sentence, showBack) {
        val playing = state.session.status == Status.Playing || state.session.status is Status.Recovering
        follow.voiceAt(state.current, playing, state.settings.followEachParagraph, listState.isScrollInProgress)
        showBack = follow.showBack
        followVoice(state, listState, follow)
    }

    Box(Modifier.fillMaxSize().systemBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(state.session, links) { showTextSize = true }
            BlockList(state, listState, BarSpace, { onAction(ReaderAction.Tap(it)) }, Modifier.weight(1f).nestedScroll(byHand))
        }
        if (showBack) {
            ExtendedFloatingActionButton(
                onClick = {
                    follow.backToVoice()
                    showBack = false
                    scope.launch { followVoice(state, listState, follow) }
                },
                icon = { Icon(Icons.Filled.ArrowDownward, contentDescription = null) },
                text = { Text(stringResource(R.string.reader_back_to_voice)) },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = ChipLift),
            )
        }
        ReaderBar(state, onAction, onOpen = { showPlayer = true }, modifier = Modifier.align(Alignment.BottomCenter))
        if (showPlayer) PlayerSheet(state, onAction, links.voice) { showPlayer = false }
    }
    if (showTextSize) TextSizeDialog(state.settings.textScale, { onAction(ReaderAction.TextScale(it)) }) { showTextSize = false }
}

private suspend fun followVoice(state: ReaderUiState, listState: LazyListState, follow: FollowVoice) {
    val index = state.current ?: return
    val info = listState.layoutInfo
    val top = info.visibleItemsInfo.firstOrNull { it.index == index }?.offset
    if (follow.shouldScroll(top, info.viewportEndOffset - info.viewportStartOffset)) listState.animateScrollToItem(index)
}

@Composable
private fun TopBar(session: SessionUi, links: ReaderLinks, onTextSize: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = links.back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) }
        Column(Modifier.weight(1f)) {
            Text(session.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            session.chapter?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
        IconButton(onClick = links.search) { Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.reader_search)) }
        IconButton(onClick = links.contents) { Icon(Icons.AutoMirrored.Filled.List, contentDescription = stringResource(R.string.reader_contents)) }
        IconButton(onClick = onTextSize) { Icon(Icons.Filled.TextFields, contentDescription = stringResource(R.string.reader_text_size)) }
    }
}

@Preview
@Composable
private fun ReaderPreview() {
    val text = "Dal molo si vedeva già il faro. Qualcuno aveva ridipinto la porta di verde. Si fermò a guardarla."
    val items = listOf(
        ReaderItem(0, 0, BlockKind.HEADING, 2, "7. Il ritorno", listOf(0 until 13), spoken = true),
        ReaderItem(0, 1, BlockKind.PARAGRAPH, 0, text, listOf(0 until 31, 32 until 74, 75 until text.length), spoken = true),
        ReaderItem(0, 2, BlockKind.CODE, 0, "val faro = true", emptyList(), spoken = false),
    )
    val session = SessionUi(docId = 1, title = "La casa sul faro", chapter = "Capitolo 7", status = Status.Playing,
        stateTitle = SessionText.title(Status.Playing), action = SessionText.action(Status.Playing), rate = 3.4f, place = Place(0, 1, 1))
    val state = ReaderUiState(session, items, current = 1, sentence = 1, sentenceInChapter = 5, sentencesInChapter = 21)
    LunarisReadAloudTheme { Surface { ReaderScreen(state, {}, ReaderLinks({}, {}, {}, {})) } }
}

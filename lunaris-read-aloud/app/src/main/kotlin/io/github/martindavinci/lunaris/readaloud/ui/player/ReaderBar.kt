package io.github.martindavinci.lunaris.readaloud.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.ui.library.rateLabel
import io.github.martindavinci.lunaris.readaloud.ui.reader.ReaderAction
import io.github.martindavinci.lunaris.readaloud.ui.reader.ReaderUiState

private val BarMargin = 8.dp
private val BarRadius = 20.dp
private val BarShape = RoundedCornerShape(BarRadius)
private val BarPadding = 10.dp
private val ProgressHeight = 3.dp
private val ProgressTop = 4.dp
private val ProgressShape = RoundedCornerShape(2.dp)
private val HandleWidth = 36.dp
private val HandleHeight = 4.dp
private val HandleTop = 6.dp
private val HandleShape = RoundedCornerShape(2.dp)
private val PullDistance = 24.dp
private const val HANDLE_ALPHA = 0.6f
private val BarSpacing = 10.dp
private val BoltSize = 18.dp
private const val SEPARATOR = " · "

/**
 * The compact player under the text: where the voice is in the chapter, what it is doing, Boost, play/pause.
 * A tap or a pull upwards opens the panel; the handle on top shows that it can be pulled.
 */
@Composable
internal fun ReaderBar(state: ReaderUiState, onAction: (ReaderAction) -> Unit, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val pull = remember(density) { PullUp(with(density) { PullDistance.toPx() }) }
    val drag = rememberDraggableState { if (pull.drag(it)) onOpen() }
    Surface(modifier.fillMaxWidth().padding(BarMargin), shape = BarShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(
            Modifier.clickable(onClickLabel = stringResource(R.string.player_open), onClick = onOpen)
                .draggable(drag, Orientation.Vertical, onDragStopped = { pull.reset() }),
        ) {
            ChapterLine(chapterProgress(state.sentenceInChapter, state.sentencesInChapter))
            Handle(Modifier.align(Alignment.CenterHorizontally).padding(top = HandleTop))
            BarRow(state, onAction)
        }
    }
}

@Composable
private fun BarRow(state: ReaderUiState, onAction: (ReaderAction) -> Unit) {
    val session = state.session
    Row(
        Modifier.padding(start = BarPadding, end = BarPadding, bottom = BarPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BarSpacing),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                listOfNotNull(stringResource(session.stateTitle), session.chapter).joinToString(SEPARATOR),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                state.resumeFrom?.let { stringResource(R.string.reader_resumes_from, it) } ?: progressLine(state),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BoostChip(session.boostOn, session.rate) { onAction(ReaderAction.ToggleBoost) }
        FilledIconButton(onClick = { onAction(ReaderAction.PlayPause) }) {
            if (session.reading) {
                Icon(Icons.Filled.Pause, contentDescription = stringResource(R.string.player_pause))
            } else {
                Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.player_play))
            }
        }
    }
}

/** How far the voice is in the chapter, 0 to 1. [sentence] counts from 1. */
internal fun chapterProgress(sentence: Int, sentences: Int): Float =
    if (sentences <= 0) 0f else (sentence.toFloat() / sentences).coerceIn(0f, 1f)

@Composable
private fun ChapterLine(progress: Float) {
    // Kept clear of the rounded corners, where the start of the line would hide.
    Box(
        Modifier.padding(start = BarRadius, end = BarRadius, top = ProgressTop).fillMaxWidth().height(ProgressHeight)
            .background(MaterialTheme.colorScheme.outlineVariant, ProgressShape),
    ) {
        Box(Modifier.fillMaxWidth(progress).height(ProgressHeight).background(MaterialTheme.colorScheme.primary, ProgressShape))
    }
}

@Composable
private fun Handle(modifier: Modifier) {
    Box(
        modifier.size(HandleWidth, HandleHeight)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = HANDLE_ALPHA), HandleShape),
    )
}

@Composable
internal fun progressLine(state: ReaderUiState): String =
    stringResource(R.string.reader_sentence_of, state.sentenceInChapter, state.sentencesInChapter) + SEPARATOR +
        pluralStringResource(R.plurals.reader_minutes, state.minutesLeftInChapter, state.minutesLeftInChapter)

/** Boost on or off, with the speed it reads at now. */
@Composable
internal fun BoostChip(on: Boolean, rate: Float, onToggle: () -> Unit) {
    FilterChip(
        selected = on,
        onClick = onToggle,
        label = { Text(rateLabel(rate)) },
        leadingIcon = {
            Icon(
                painterResource(if (on) R.drawable.ic_boost_on else R.drawable.ic_boost),
                contentDescription = stringResource(R.string.action_boost),
                modifier = Modifier.size(BoltSize),
            )
        },
    )
}

package io.github.martindavinci.lunaris.readaloud.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.player.Step
import io.github.martindavinci.lunaris.readaloud.ui.reader.ReaderAction
import io.github.martindavinci.lunaris.readaloud.ui.reader.ReaderUiState
import io.github.martindavinci.lunaris.readaloud.ui.theme.onReaderBarSoft
import io.github.martindavinci.lunaris.readaloud.ui.theme.readerBar

private val BarMargin = 8.dp
private val BarShape = RoundedCornerShape(BarRadius)
private val BarPadding = 20.dp
private val ControlsPadding = 9.dp
private val LineTop = 9.dp
private val NumbersTop = 4.dp
private val PlaySize = 62.dp
private val PlayIconSize = 29.dp
private val MoveSize = 53.dp
private val MoveIconSize = 26.dp
private val PullDistance = 24.dp
private const val SEPARATOR = " · "

/**
 * The compact player under the text: state and chapter, where the voice is in the chapter,
 * then chapter and sentence back, play/pause in the middle, sentence forward and Boost.
 * A tap or a pull upwards opens the panel; the handle on top shows that it can be pulled.
 * The bar keeps one height in every state, so play never moves under the finger.
 */
@Composable
internal fun ReaderBar(state: ReaderUiState, onAction: (ReaderAction) -> Unit, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val pull = remember(density) { PullUp(with(density) { PullDistance.toPx() }) }
    val drag = rememberDraggableState { if (pull.drag(it)) onOpen() }
    Surface(modifier.fillMaxWidth().padding(BarMargin), shape = BarShape, color = MaterialTheme.colorScheme.readerBar) {
        Column(
            Modifier.clickable(onClickLabel = stringResource(R.string.player_open), onClick = onOpen)
                .draggable(drag, Orientation.Vertical, onDragStopped = { pull.reset() }),
        ) {
            Handle(Modifier.align(Alignment.CenterHorizontally).padding(top = HandleTop))
            Text(
                listOfNotNull(stringResource(state.session.stateTitle), state.session.chapter).joinToString(SEPARATOR),
                Modifier.padding(start = BarPadding, end = BarPadding, top = HandleTop),
                style = MaterialTheme.typography.bodyMedium.scaled(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            ChapterLine(chapterProgress(state.sentenceInChapter, state.sentencesInChapter), Modifier.padding(top = LineTop))
            Numbers(state)
            Controls(state, onAction)
        }
    }
}

/** Sentence on the left (or where a pause resumes), minutes to the end of the chapter on the right. */
@Composable
private fun Numbers(state: ReaderUiState) {
    Row(Modifier.fillMaxWidth().padding(start = BarPadding, end = BarPadding, top = NumbersTop), horizontalArrangement = Arrangement.spacedBy(BarPadding)) {
        Text(
            state.resumeFrom?.let { stringResource(R.string.reader_resumes_from, it) }
                ?: stringResource(R.string.reader_sentence_of, state.sentenceInChapter, state.sentencesInChapter),
            Modifier.weight(1f),
            style = MaterialTheme.typography.labelSmall.scaled(),
            color = MaterialTheme.colorScheme.onReaderBarSoft,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            pluralStringResource(R.plurals.reader_minutes_to_end, state.minutesLeftInChapter, state.minutesLeftInChapter),
            style = MaterialTheme.typography.labelSmall.scaled(),
            color = MaterialTheme.colorScheme.onReaderBarSoft,
            maxLines = 1,
        )
    }
}

/** Both sides take the same width, so play sits in the middle of the bar. */
@Composable
private fun Controls(state: ReaderUiState, onAction: (ReaderAction) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(ControlsPadding), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
            BarMove(Icons.Filled.SkipPrevious, R.string.player_prev_chapter, soft = true) {
                onAction(ReaderAction.Skip(Step.SECTION, forward = false))
            }
            BarMove(Icons.AutoMirrored.Filled.KeyboardArrowLeft, R.string.player_prev_sentence) {
                onAction(ReaderAction.Skip(Step.SENTENCE, forward = false))
            }
        }
        FilledIconButton(onClick = { onAction(ReaderAction.PlayPause) }, modifier = Modifier.size(PlaySize)) {
            if (state.session.reading) {
                Icon(Icons.Filled.Pause, contentDescription = stringResource(R.string.player_pause), Modifier.size(PlayIconSize))
            } else {
                Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.player_play), Modifier.size(PlayIconSize))
            }
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            BarMove(Icons.AutoMirrored.Filled.KeyboardArrowRight, R.string.player_next_sentence) {
                onAction(ReaderAction.Skip(Step.SENTENCE, forward = true))
            }
            BoostChip(state.session.boostOn, state.session.rate) { onAction(ReaderAction.ToggleBoost) }
        }
    }
}

/** A step back or forward at the bar's size; [soft] for the chapter, quieter than the sentence. */
@Composable
private fun BarMove(icon: ImageVector, label: Int, soft: Boolean = false, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(MoveSize)) {
        Icon(
            icon,
            contentDescription = stringResource(label),
            modifier = Modifier.size(MoveIconSize),
            tint = if (soft) MaterialTheme.colorScheme.onReaderBarSoft else LocalContentColor.current,
        )
    }
}

@Composable
internal fun progressLine(state: ReaderUiState): String =
    stringResource(R.string.reader_sentence_of, state.sentenceInChapter, state.sentencesInChapter) + SEPARATOR +
        pluralStringResource(R.plurals.reader_minutes, state.minutesLeftInChapter, state.minutesLeftInChapter)

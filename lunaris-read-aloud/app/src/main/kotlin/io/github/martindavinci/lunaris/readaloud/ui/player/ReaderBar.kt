package io.github.martindavinci.lunaris.readaloud.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
private val BarShape = RoundedCornerShape(20.dp)
private val BarPadding = 10.dp
private val BarSpacing = 10.dp
private val BoltSize = 18.dp
private const val SEPARATOR = " · "

/** The compact player under the text: what the voice is doing, Boost, play/pause. A tap opens the panel. */
@Composable
internal fun ReaderBar(state: ReaderUiState, onAction: (ReaderAction) -> Unit, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val session = state.session
    Surface(modifier.fillMaxWidth().padding(BarMargin), shape = BarShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            Modifier.clickable(onClick = onOpen).padding(BarPadding),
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

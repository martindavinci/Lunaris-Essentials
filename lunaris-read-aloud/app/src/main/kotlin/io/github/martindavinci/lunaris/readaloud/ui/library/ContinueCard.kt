package io.github.martindavinci.lunaris.readaloud.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.ui.theme.onReaderBarSoft
import io.github.martindavinci.lunaris.readaloud.ui.theme.readerBar
import io.github.martindavinci.lunaris.readaloud.ui.theme.readerBarTrack
import kotlin.math.roundToInt

private val CardMargin = 14.dp
private val CardShape = RoundedCornerShape(20.dp)
private val CardPadding = 16.dp
private val CardSpacing = 8.dp
private val PlaySize = 52.dp
private val PlayIcon = 26.dp
private val LineHeight = 4.dp
private val LineShape = RoundedCornerShape(2.dp)
private const val PERCENT = 100

/** What the card shows: the reading under way when there is one, otherwise the document it stopped at. */
internal data class ContinueInfo(
    val title: String,
    val chapter: String?,
    val progress: Float,
    val minutesLeft: Int,
    val reading: Boolean,
)

/** The document to continue, on top of the list, in the colours of the reader bar. */
@Composable
internal fun ContinueCard(info: ContinueInfo, onOpen: () -> Unit, onPlayPause: () -> Unit, onRemove: () -> Unit) {
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = CardMargin, vertical = CardSpacing),
        shape = CardShape,
        color = MaterialTheme.colorScheme.readerBar,
    ) {
        Column(
            Modifier.combinedClickable(onClick = onOpen, onLongClick = onRemove, onLongClickLabel = stringResource(R.string.library_remove))
                .padding(CardPadding),
            verticalArrangement = Arrangement.spacedBy(CardSpacing),
        ) {
            Text(
                stringResource(R.string.library_continue).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onReaderBarSoft,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CardPadding)) {
                Column(Modifier.weight(1f)) {
                    Text(info.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    info.chapter?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onReaderBarSoft,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                FilledIconButton(onClick = onPlayPause, modifier = Modifier.size(PlaySize)) {
                    if (info.reading) {
                        Icon(Icons.Filled.Pause, contentDescription = stringResource(R.string.player_pause), Modifier.size(PlayIcon))
                    } else {
                        Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.player_play), Modifier.size(PlayIcon))
                    }
                }
            }
            Line(info.progress)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val style = MaterialTheme.typography.labelMedium
                val color = MaterialTheme.colorScheme.onReaderBarSoft
                Text(stringResource(R.string.progress_percent, (info.progress * PERCENT).roundToInt()), style = style, color = color)
                Text(stringResource(R.string.library_left_to_end, durationText(info.minutesLeft)), style = style, color = color)
            }
        }
    }
}

@Composable
private fun Line(progress: Float) {
    Box(Modifier.fillMaxWidth().height(LineHeight).background(MaterialTheme.colorScheme.readerBarTrack, LineShape)) {
        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(LineHeight).background(MaterialTheme.colorScheme.primary, LineShape))
    }
}

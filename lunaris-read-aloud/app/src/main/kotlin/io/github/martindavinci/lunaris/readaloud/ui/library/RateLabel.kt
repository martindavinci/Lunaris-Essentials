package io.github.martindavinci.lunaris.readaloud.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import io.github.martindavinci.lunaris.readaloud.service.SessionUi

private val PlayerPadding = 12.dp
private val PlayerSpacing = 12.dp

/** The reading under way: title, chapter, what it is doing, speed, and play/pause. */
@Composable
internal fun MiniPlayer(session: SessionUi, onPlayPause: () -> Unit, onOpen: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, tonalElevation = 2.dp) {
        Column {
            LinearProgressIndicator(progress = { session.progress }, modifier = Modifier.fillMaxWidth())
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(PlayerPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PlayerSpacing),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        listOfNotNull(session.title, session.chapter).joinToString(SEPARATOR),
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        stringResource(session.stateTitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Text(rateLabel(session.rate), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                FilledIconButton(onClick = onPlayPause) {
                    if (session.reading) {
                        Icon(Icons.Filled.Pause, contentDescription = stringResource(R.string.player_pause))
                    } else {
                        Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.player_play))
                    }
                }
            }
        }
    }
}

/** "3,4x" in the phone's own number format. */
@Composable
internal fun rateLabel(rate: Float): String = stringResource(R.string.rate_value, rate)

private const val SEPARATOR = " · "

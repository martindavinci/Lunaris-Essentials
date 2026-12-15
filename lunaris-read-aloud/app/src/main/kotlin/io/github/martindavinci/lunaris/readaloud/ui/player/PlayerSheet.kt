package io.github.martindavinci.lunaris.readaloud.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.player.Step
import io.github.martindavinci.lunaris.readaloud.ui.reader.ReaderAction
import io.github.martindavinci.lunaris.readaloud.ui.reader.ReaderUiState

private val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
private val SheetPadding = 20.dp
private val SheetSpacing = 18.dp
private val PlaySize = 64.dp
private const val SCRIM_ALPHA = 0.5f
private const val PERCENT = 100

/** The full player over the text: where the voice is, moves, speeds, sleep timer, voice, stop. */
@Composable
internal fun PlayerSheet(state: ReaderUiState, onAction: (ReaderAction) -> Unit, onOpenVoice: () -> Unit, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val session = state.session
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = SCRIM_ALPHA))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            Modifier.fillMaxWidth().clickable(remember { MutableInteractionSource() }, indication = null) {},
            shape = SheetShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(SheetPadding), verticalArrangement = Arrangement.spacedBy(SheetSpacing)) {
                Text(
                    listOfNotNull(session.title, session.chapter).joinToString(" · "),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(session.detail, style = MaterialTheme.typography.bodyLarge)
                Text(
                    progressLine(state) + " · " + stringResource(R.string.progress_percent, (session.progress * PERCENT).toInt()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Transport(session.reading, onAction)
                SpeedCards(state.settings, session.boostOn) { normal, boost -> onAction(ReaderAction.SetRates(normal, boost)) }
                TimerChips(state.sleep) { onAction(ReaderAction.Sleep(it)) }
                Row(Modifier.fillMaxWidth().clickable(onClick = onOpenVoice), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.settings_voices), Modifier.padding(start = SheetPadding / 2).weight(1f))
                }
                TextButton(onClick = { onAction(ReaderAction.Stop); onClose() }) {
                    Text(stringResource(R.string.player_stop), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun Transport(reading: Boolean, onAction: (ReaderAction) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        Move(Icons.Filled.SkipPrevious, R.string.player_prev_chapter) { onAction(ReaderAction.Skip(Step.SECTION, forward = false)) }
        Move(Icons.AutoMirrored.Filled.KeyboardArrowLeft, R.string.player_prev_sentence) { onAction(ReaderAction.Skip(Step.SENTENCE, forward = false)) }
        FilledIconButton(onClick = { onAction(ReaderAction.PlayPause) }, modifier = Modifier.size(PlaySize)) {
            if (reading) {
                Icon(Icons.Filled.Pause, contentDescription = stringResource(R.string.player_pause))
            } else {
                Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.player_play))
            }
        }
        Move(Icons.AutoMirrored.Filled.KeyboardArrowRight, R.string.player_next_sentence) { onAction(ReaderAction.Skip(Step.SENTENCE, forward = true)) }
        Move(Icons.Filled.SkipNext, R.string.player_next_chapter) { onAction(ReaderAction.Skip(Step.SECTION, forward = true)) }
    }
}

@Composable
private fun Move(icon: ImageVector, label: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(icon, contentDescription = stringResource(label)) }
}

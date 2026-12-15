package io.github.martindavinci.lunaris.readaloud.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.ui.reader.SleepChoice

private val ChipSpacing = 6.dp

/** Sleep timer: off, 15, 30 or 60 minutes of reading, or the end of the chapter. */
@Composable
internal fun TimerChips(selected: SleepChoice, onSelect: (SleepChoice) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ChipSpacing)) {
        Text(stringResource(R.string.player_timer), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(ChipSpacing)) {
            SleepChoice.entries.forEach { choice ->
                FilterChip(selected = choice == selected, onClick = { onSelect(choice) }, label = { Text(label(choice)) })
            }
        }
    }
}

@Composable
private fun label(choice: SleepChoice): String = when (choice) {
    SleepChoice.OFF -> stringResource(R.string.timer_off)
    SleepChoice.CHAPTER_END -> stringResource(R.string.timer_chapter_end)
    else -> stringResource(R.string.timer_minutes, choice.minutes ?: 0)
}

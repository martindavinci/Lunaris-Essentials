package io.github.martindavinci.lunaris.readaloud.ui.incoming

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.ui.library.LanguageQuestion
import io.github.martindavinci.lunaris.readaloud.ui.library.rateLabel
import io.github.martindavinci.lunaris.readaloud.ui.theme.LunarisReadAloudTheme
import java.text.NumberFormat

private val Spacing = 8.dp
private const val PREVIEW_LINES = 4

/** The offer for a text received while another is read, and the notices about what could not come in. */
@Composable
fun IncomingDialogs(state: IncomingUiState, onAction: (IncomingAction) -> Unit) {
    state.offer?.let { OfferDialog(it, onAction) }
    state.password?.let { PasswordDialog(it, onAction) }
    if (state.languageFor != null) {
        LanguageQuestion(onChoose = { onAction(IncomingAction.SetLanguage(it)) }, onDismiss = { onAction(IncomingAction.CancelLanguage) })
    }
    state.notice?.let { notice ->
        AlertDialog(
            onDismissRequest = { onAction(IncomingAction.Dismiss) },
            text = { Text(stringResource(noticeText(notice))) },
            confirmButton = { TextButton(onClick = { onAction(IncomingAction.Dismiss) }) { Text(stringResource(R.string.got_it)) } },
        )
    }
}

@Composable
private fun OfferDialog(offer: Offer, onAction: (IncomingAction) -> Unit) {
    AlertDialog(
        onDismissRequest = { onAction(IncomingAction.Cancel) },
        title = { Text(stringResource(R.string.incoming_title)) },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing)) {
                Text(offer.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.incoming_length, NumberFormat.getIntegerInstance().format(offer.length)) +
                        " · " + pluralStringResource(R.plurals.incoming_minutes, offer.minutes, offer.minutes, rateLabel(offer.rate)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(offer.preview, maxLines = PREVIEW_LINES, overflow = TextOverflow.Ellipsis)
                Text(
                    stringResource(R.string.incoming_while_reading, offer.readingTitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { onAction(IncomingAction.Add) }) { Text(stringResource(R.string.incoming_add)) }
            }
        },
        confirmButton = { TextButton(onClick = { onAction(IncomingAction.ReadNow) }) { Text(stringResource(R.string.incoming_read_now)) } },
        dismissButton = { TextButton(onClick = { onAction(IncomingAction.Cancel) }) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun noticeText(notice: IncomingNotice): Int = when (notice) {
    IncomingNotice.ONLY_LINK -> R.string.incoming_only_link
    IncomingNotice.EMPTY_CLIPBOARD -> R.string.incoming_empty_clipboard
    IncomingNotice.UNSUPPORTED -> R.string.incoming_unsupported
    IncomingNotice.TOO_BIG -> R.string.incoming_too_big
    IncomingNotice.UNREADABLE -> R.string.incoming_unreadable
    IncomingNotice.PROTECTED -> R.string.incoming_protected
    IncomingNotice.DAMAGED -> R.string.incoming_damaged
    IncomingNotice.SCAN -> R.string.incoming_scan
    IncomingNotice.TWO_COLUMNS -> R.string.incoming_two_columns
}

@Preview
@Composable
private fun OfferPreview() {
    val offer = Offer("Capitolo 13, tradotto", 48_312, 16, 3.4f, "La casa sul faro", "Capitolo 13. La nave arrivò all'alba.")
    LunarisReadAloudTheme { Surface { IncomingDialogs(IncomingUiState(offer = offer)) {} } }
}

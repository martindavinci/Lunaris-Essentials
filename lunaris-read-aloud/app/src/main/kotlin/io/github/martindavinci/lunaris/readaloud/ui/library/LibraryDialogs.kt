package io.github.martindavinci.lunaris.readaloud.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.martindavinci.lunaris.readaloud.R
import java.util.Locale

private val ListMaxHeight = 360.dp
private val BannerPadding = 16.dp

/** Languages offered for a text that does not say its own: those of the app, the phone's first. */
private val LANGUAGES = listOf("it", "en", "de", "es", "fr", "pt", "nl", "pl", "ja", "ko", "zh")

/** Asks once which language a document is in. Nothing is chosen in advance. */
@Composable
internal fun LanguageQuestion(onChoose: (String) -> Unit, onDismiss: () -> Unit) {
    val ui = LocalConfiguration.current.locales[0]
    val languages = remember(ui) { LANGUAGES.sortedBy { if (it == ui.language) 0 else 1 } }
    var choice by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.language_question)) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = ListMaxHeight).verticalScroll(rememberScrollState())) {
                languages.forEach { tag ->
                    Row(Modifier.fillMaxWidth().selectable(choice == tag) { choice = tag }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = choice == tag, onClick = { choice = tag })
                        Text(Locale.forLanguageTag(tag).getDisplayLanguage(ui).replaceFirstChar { it.titlecase(ui) })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { choice?.let(onChoose) }, enabled = choice != null) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
internal fun RemoveQuestion(title: String, onRemove: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(stringResource(R.string.library_remove_question, title)) },
        confirmButton = { TextButton(onClick = onRemove) { Text(stringResource(R.string.library_remove)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Android killed the app while it read: say so and offer to go on from the saved sentence. */
@Composable
internal fun KilledBanner(onResume: () -> Unit, onDismiss: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = BannerPadding),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(Modifier.padding(BannerPadding)) {
            Text(stringResource(R.string.library_killed), color = MaterialTheme.colorScheme.onErrorContainer)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
                TextButton(onClick = onResume) { Text(stringResource(R.string.library_resume)) }
            }
        }
    }
}

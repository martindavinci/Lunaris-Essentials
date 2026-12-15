package io.github.martindavinci.lunaris.readaloud.ui.voice

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.engine.VoiceInfo
import io.github.martindavinci.lunaris.readaloud.ui.ScreenScaffold
import io.github.martindavinci.lunaris.readaloud.ui.library.rateLabel
import io.github.martindavinci.lunaris.readaloud.ui.theme.LunarisReadAloudTheme
import java.util.Locale

private val Side = 16.dp
private const val SEPARATOR = " · "

@Composable
fun VoiceRoute(onBack: () -> Unit, onOpenAndroidVoices: () -> Unit) {
    val viewModel: VoiceViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    VoiceScreen(state, viewModel::onAction, onBack, onOpenAndroidVoices)
}

/** One voice per language; a tap on the speaker reads a sample at the speed in use. */
@Composable
internal fun VoiceScreen(state: VoiceUiState, onAction: (VoiceAction) -> Unit, onBack: () -> Unit, onOpenAndroidVoices: () -> Unit) {
    val ui = LocalConfiguration.current.locales[0]
    ScreenScaffold(stringResource(R.string.voice_title), onBack) {
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(Modifier.weight(1f)) {
            item { Text(stringResource(R.string.voice_intro), Modifier.padding(Side), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            state.groups.forEach { group ->
                val inSentence = Locale.forLanguageTag(group.lang).getDisplayLanguage(ui)
                val language = inSentence.replaceFirstChar { it.titlecase(ui) }
                item(key = group.lang) {
                    Text(
                        if (group.isDocument) stringResource(R.string.voice_document_language, language) else language,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = Side, top = Side, end = Side),
                    )
                }
                if (group.voices.isEmpty()) {
                    item { Text(stringResource(R.string.voice_missing, inSentence), Modifier.padding(Side)) }
                }
                items(group.voices, key = { it.name }) { row -> VoiceRowItem(group.voices.indexOf(row) + 1, row, ui, onAction) }
            }
            item { TextButton(onClick = onOpenAndroidVoices, modifier = Modifier.padding(Side)) { Text(stringResource(R.string.voice_android_settings)) } }
        }
    }
}

@Composable
private fun VoiceRowItem(number: Int, row: VoiceRow, ui: Locale, onAction: (VoiceAction) -> Unit) {
    val voice = VoiceInfo(row.name, row.locale, row.network, quality = 0)
    Row(
        Modifier.fillMaxWidth().clickable { onAction(VoiceAction.Choose(voice)) }.padding(horizontal = Side / 2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = row.chosen, onClick = { onAction(VoiceAction.Choose(voice)) })
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.voice_name, number, row.code))
            val details = listOfNotNull(
                Locale.forLanguageTag(row.locale).getDisplayName(ui),
                if (row.network) stringResource(R.string.voice_uses_internet) else null,
                row.maxRate?.let { stringResource(R.string.voice_reaches, rateLabel(it)) },
            )
            Text(details.joinToString(SEPARATOR), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = { onAction(VoiceAction.Sample(voice)) }) {
            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = stringResource(R.string.voice_sample))
        }
    }
}

@Preview
@Composable
private fun VoicePreview() {
    val groups = listOf(
        VoiceGroup("it", true, listOf(
            VoiceRow("it-it-x-itb-local", "it-IT", "itb", network = false, chosen = true, maxRate = 3.9f),
            VoiceRow("it-it-x-itd-network", "it-IT", "itd", network = true, chosen = false, maxRate = null),
        )),
        VoiceGroup("de", false, emptyList()),
    )
    LunarisReadAloudTheme { Surface { VoiceScreen(VoiceUiState(groups, loading = false), {}, {}, {}) } }
}

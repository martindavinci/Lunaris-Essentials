package io.github.martindavinci.lunaris.readaloud.ui.settings

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.martindavinci.lunaris.readaloud.settings.AppLanguage
import io.github.martindavinci.lunaris.readaloud.ui.theme.LunarisReadAloudTheme

@Preview
@Composable
private fun SettingsContentPreview() {
    LunarisReadAloudTheme {
        Surface {
            SettingsContent(
                state = SettingsUiState(),
                language = AppLanguage.SYSTEM,
                onAction = {},
                onBack = {},
                onSetLanguage = {},
                onOpenLicenses = {},
                links = ReadingLinks({}, {}),
            )
        }
    }
}

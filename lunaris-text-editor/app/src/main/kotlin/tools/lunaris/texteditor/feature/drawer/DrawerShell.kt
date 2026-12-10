package tools.lunaris.texteditor.feature.drawer

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun DrawerShell(
    section: DrawerSection,
    showFolders: Boolean = true,
    onSection: (DrawerSection) -> Unit,
    onSettings: () -> Unit,
    recentsSlot: @Composable () -> Unit,
    foldersSlot: @Composable () -> Unit,
    extensionsSlot: @Composable () -> Unit,
) {
    Row(Modifier.fillMaxSize()) {
        val shown = if (section == DrawerSection.FOLDERS && !showFolders) DrawerSection.RECENTS else section
        NavRail(shown, onSection, onSettings, showFolders)
        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.weight(1f).fillMaxHeight()) {
            when (shown) {
                DrawerSection.RECENTS -> recentsSlot()
                DrawerSection.FOLDERS -> foldersSlot()
                DrawerSection.EXTENSIONS -> extensionsSlot()
            }
        }
    }
}

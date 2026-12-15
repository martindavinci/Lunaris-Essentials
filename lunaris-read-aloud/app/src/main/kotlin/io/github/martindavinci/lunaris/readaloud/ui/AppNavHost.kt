package io.github.martindavinci.lunaris.readaloud.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.github.martindavinci.lunaris.readaloud.ui.incoming.IncomingAction
import io.github.martindavinci.lunaris.readaloud.ui.incoming.IncomingDialogs
import io.github.martindavinci.lunaris.readaloud.ui.incoming.IncomingViewModel
import io.github.martindavinci.lunaris.readaloud.ui.library.LibraryRoute
import io.github.martindavinci.lunaris.readaloud.ui.settings.SettingsRoute

@Composable
fun AppNavHost(incoming: IncomingViewModel) {
    val nav = rememberNavController()
    val incomingState by incoming.state.collectAsStateWithLifecycle()
    Surface(color = MaterialTheme.colorScheme.background) {
        NavHost(navController = nav, startDestination = Routes.LIBRARY) {
            composable(Routes.LIBRARY) {
                LibraryRoute(
                    onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                    onOpenFile = { uri -> incoming.openFile(uri, null) },
                    onPaste = { incoming.onAction(IncomingAction.Paste) },
                    onOpenReader = {},
                )
            }
            composable(Routes.SETTINGS) { entry ->
                // A popped screen stays clickable until its exit animation ends: a second tap on its
                // back arrow must not act on the screen below.
                SettingsRoute(onBack = { if (nav.currentBackStackEntry == entry) nav.popBackStack() })
            }
        }
        IncomingDialogs(incomingState, incoming::onAction)
    }
}

object Routes {
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
}

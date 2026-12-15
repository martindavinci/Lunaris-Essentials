package io.github.martindavinci.lunaris.readaloud.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.github.martindavinci.lunaris.readaloud.ui.contents.ContentsRoute
import io.github.martindavinci.lunaris.readaloud.ui.incoming.IncomingAction
import io.github.martindavinci.lunaris.readaloud.ui.incoming.IncomingDialogs
import io.github.martindavinci.lunaris.readaloud.ui.incoming.IncomingViewModel
import io.github.martindavinci.lunaris.readaloud.ui.library.LibraryRoute
import io.github.martindavinci.lunaris.readaloud.ui.reader.ReaderRoute
import io.github.martindavinci.lunaris.readaloud.ui.search.SearchRoute
import io.github.martindavinci.lunaris.readaloud.ui.settings.SystemPages
import io.github.martindavinci.lunaris.readaloud.ui.voice.VoiceRoute
import io.github.martindavinci.lunaris.readaloud.ui.settings.SettingsRoute

@Composable
fun AppNavHost(incoming: IncomingViewModel) {
    val nav = rememberNavController()
    val incomingState by incoming.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val openReader = {
        if (nav.currentDestination?.route != Routes.READER) nav.navigate(Routes.READER) { launchSingleTop = true }
    }
    LaunchedEffect(incoming) { incoming.openReader.collect { openReader() } }
    Surface(color = MaterialTheme.colorScheme.background) {
        NavHost(navController = nav, startDestination = Routes.LIBRARY) {
            composable(Routes.LIBRARY) {
                LibraryRoute(
                    onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                    onOpenFile = { uri -> incoming.openFile(uri, null) },
                    onPaste = { incoming.onAction(IncomingAction.Paste) },
                    onOpenReader = openReader,
                )
            }
            composable(Routes.READER) { entry ->
                ReaderRoute(
                    onBack = { if (nav.currentBackStackEntry == entry) nav.popBackStack() },
                    onOpenVoice = { nav.navigate(Routes.VOICE) },
                    onOpenContents = { nav.navigate(Routes.CONTENTS) },
                    onOpenSearch = { nav.navigate(Routes.SEARCH) },
                )
            }
            composable(Routes.VOICE) { entry ->
                VoiceRoute(
                    onBack = { if (nav.currentBackStackEntry == entry) nav.popBackStack() },
                    onOpenAndroidVoices = { SystemPages.openVoices(context) },
                )
            }
            composable(Routes.CONTENTS) { entry -> ContentsRoute(onBack = { if (nav.currentBackStackEntry == entry) nav.popBackStack() }) }
            composable(Routes.SEARCH) { entry -> SearchRoute(onBack = { if (nav.currentBackStackEntry == entry) nav.popBackStack() }) }
            composable(Routes.SETTINGS) { entry ->
                // A popped screen stays clickable until its exit animation ends: a second tap on its
                // back arrow must not act on the screen below.
                SettingsRoute(
                    onBack = { if (nav.currentBackStackEntry == entry) nav.popBackStack() },
                    onOpenVoices = { nav.navigate(Routes.VOICE) },
                )
            }
        }
        IncomingDialogs(incomingState, incoming::onAction)
    }
}

object Routes {
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
    const val READER = "reader"
    const val VOICE = "voice"
    const val CONTENTS = "contents"
    const val SEARCH = "search"
}

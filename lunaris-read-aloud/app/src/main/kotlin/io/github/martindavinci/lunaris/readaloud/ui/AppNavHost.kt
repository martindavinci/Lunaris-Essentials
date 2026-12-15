package io.github.martindavinci.lunaris.readaloud.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.github.martindavinci.lunaris.readaloud.ui.library.LibraryRoute
import io.github.martindavinci.lunaris.readaloud.ui.settings.SettingsRoute

@Composable
fun AppNavHost() {
    val nav = rememberNavController()
    Surface(color = MaterialTheme.colorScheme.background) {
        NavHost(navController = nav, startDestination = Routes.LIBRARY) {
            composable(Routes.LIBRARY) {
                LibraryRoute(onOpenSettings = { nav.navigate(Routes.SETTINGS) })
            }
            composable(Routes.SETTINGS) { entry ->
                // A popped screen stays clickable until its exit animation ends: a second tap on its
                // back arrow must not act on the screen below.
                SettingsRoute(onBack = { if (nav.currentBackStackEntry == entry) nav.popBackStack() })
            }
        }
    }
}

object Routes {
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
}

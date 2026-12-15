package io.github.martindavinci.lunaris.readaloud

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.github.martindavinci.lunaris.readaloud.settings.AppLocales
import io.github.martindavinci.lunaris.readaloud.ui.AppNavHost
import io.github.martindavinci.lunaris.readaloud.ui.incoming.IncomingRequests
import io.github.martindavinci.lunaris.readaloud.ui.incoming.IncomingViewModel
import io.github.martindavinci.lunaris.readaloud.ui.theme.LunarisReadAloudTheme
import io.github.martindavinci.lunaris.readaloud.ui.theme.isDark

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private val incoming: IncomingViewModel by viewModels()

    // Below Android 13 the in-app language is applied here; above, the system does it.
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocales.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Only a new launch carries a new share: a recreated activity would take it twice.
        if (savedInstanceState == null) incoming.receive(IncomingRequests.of(intent))
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val settings = state.settings ?: return@setContent
            val dark = settings.theme.isDark()
            LaunchedEffect(dark) {
                val barStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }
            LunarisReadAloudTheme(themeMode = settings.theme) { AppNavHost(incoming) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        incoming.receive(IncomingRequests.of(intent))
    }
}

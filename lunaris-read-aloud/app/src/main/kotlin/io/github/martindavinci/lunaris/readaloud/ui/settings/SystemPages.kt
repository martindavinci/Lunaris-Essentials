package io.github.martindavinci.lunaris.readaloud.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/** Android's own pages the settings link to: the voice engine and this app's battery limits. */
internal object SystemPages {
    private const val TTS_SETTINGS = "com.android.settings.TTS_SETTINGS"
    private const val PACKAGE = "package"

    fun openVoices(context: Context) = open(context, Intent(TTS_SETTINGS), Intent(Settings.ACTION_SETTINGS))

    /** The app's page: on most phones battery limits are one tap from there ("No restrictions"). */
    fun openBattery(context: Context) = open(
        context,
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts(PACKAGE, context.packageName, null)),
        Intent(Settings.ACTION_SETTINGS),
    )

    private fun open(context: Context, wanted: Intent, fallback: Intent) {
        try {
            context.startActivity(wanted)
        } catch (_: ActivityNotFoundException) {
            try {
                context.startActivity(fallback)
            } catch (_: ActivityNotFoundException) {
                // A phone without a settings app: nothing to open.
            }
        }
    }
}

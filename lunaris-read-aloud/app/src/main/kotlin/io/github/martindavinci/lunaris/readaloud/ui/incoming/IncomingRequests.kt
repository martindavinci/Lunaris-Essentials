package io.github.martindavinci.lunaris.readaloud.ui.incoming

import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import io.github.martindavinci.lunaris.readaloud.importer.IncomingText

/** An intent as [IncomingText] reads it. Nothing in it is trusted: it only says where to look. */
object IncomingRequests {
    fun of(intent: Intent?): IncomingText.Request {
        if (intent == null) return IncomingText.Request(action = null)
        val text = if (intent.action == Intent.ACTION_PROCESS_TEXT) {
            intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
        } else {
            intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
        }
        return IncomingText.Request(
            action = intent.action,
            mime = intent.type,
            text = text,
            subject = intent.getStringExtra(Intent.EXTRA_SUBJECT),
            stream = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.toString(),
            data = intent.data?.toString(),
        )
    }
}

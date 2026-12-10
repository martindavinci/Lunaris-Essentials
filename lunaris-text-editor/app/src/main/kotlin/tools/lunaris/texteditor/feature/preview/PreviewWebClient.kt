package tools.lunaris.texteditor.feature.preview

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient

/**
 * Keeps the preview on the rendered document: no navigation happens inside the WebView. A link
 * the user taps opens in another app, but only for web and mail addresses; everything else
 * (intent:, javascript:, file:, redirects without a tap) is dropped.
 */
class PreviewWebClient : WebViewClient() {
    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val uri = request.url
        if (request.hasGesture() && uri.scheme?.lowercase() in EXTERNAL_SCHEMES) openExternally(view, uri)
        return true
    }

    private fun openExternally(view: WebView, uri: Uri) {
        val intent = Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE)
        try {
            view.context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            // No app for the link: nothing to open.
        }
    }

    private companion object {
        val EXTERNAL_SCHEMES = setOf("http", "https", "mailto")
    }
}

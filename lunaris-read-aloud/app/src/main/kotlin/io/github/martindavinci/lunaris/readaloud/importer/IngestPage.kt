package io.github.martindavinci.lunaris.readaloud.importer

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * The unseen page that turns a book's documents into blocks, with MochiReader's extract.js. It is never
 * attached to a window and can reach nothing but its own files and the files of [archive].
 */
class IngestPage private constructor(private val context: Context, private val archive: SafeArchive) : IngestPort {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var protocol: IngestProtocol
    private var view: WebView? = null
    private var ready = false
    private val queued = mutableListOf<Pair<Int, SectionRequest>>()

    override fun send(id: Int, request: SectionRequest) {
        main.post { if (ready) call(id, request) else queued += id to request }
    }

    override fun restart() {
        main.post {
            destroy()
            create()
        }
    }

    override fun close() {
        main.post(::destroy)
    }

    private fun call(id: Int, request: SectionRequest) {
        val url = Uri.Builder().scheme(HTTPS).authority(HOST).appendPath(BOOK).apply {
            request.path.split('/').forEach(::appendPath)
        }.build().toString()
        val args = listOf(url, request.mediaType, request.lang.orEmpty()).joinToString(",") { JSONObject.quote(it) }
        view?.evaluateJavascript("ingest.extract($id,$args)", null)
    }

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    private fun create() {
        ready = false
        view = WebView(context).apply {
            settings.apply {
                javaScriptEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                domStorageEnabled = false
                cacheMode = WebSettings.LOAD_NO_CACHE
                blockNetworkLoads = true
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(false)
                setGeolocationEnabled(false)
            }
            webViewClient = Client()
            addJavascriptInterface(Bridge(), BRIDGE)
            loadUrl("$HTTPS://$HOST/$INDEX")
        }
    }

    private fun destroy() {
        ready = false
        view?.destroy()
        view = null
    }

    /** Called by the page only: the book's documents are parsed there, never run. */
    private inner class Bridge {
        @JavascriptInterface fun ready() {
            main.post {
                ready = true
                queued.forEach { (id, request) -> call(id, request) }
                queued.clear()
            }
        }

        @JavascriptInterface fun part(id: Int, index: Int, count: Int, chunk: String) = protocol.part(id, index, count, chunk)

        @JavascriptInterface fun failed(id: Int, error: String) = protocol.failed(id, error)
    }

    private inner class Client : WebViewClient() {
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
            val url = request.url
            if (url.scheme != HTTPS || url.host != HOST) return refused()
            val segments = url.pathSegments
            return when {
                segments.firstOrNull() == BOOK -> book(segments.drop(1).joinToString("/"))
                segments.size == 1 && segments[0] == INDEX -> asset(INDEX, HTML)
                ".." !in segments && segments.lastOrNull()?.endsWith(JS_SUFFIX) == true -> asset(segments.joinToString("/"), JAVASCRIPT)
                else -> refused()
            }
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true

        /** The page stops answering; the protocol restarts it. Returning true keeps the app alive. */
        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            if (view == this@IngestPage.view) destroy() else view.destroy()
            return true
        }
    }

    private fun asset(path: String, mime: String): WebResourceResponse = try {
        WebResourceResponse(mime, UTF_8, context.assets.open("$ASSETS/$path"))
    } catch (_: IOException) {
        refused()
    }

    private fun book(path: String): WebResourceResponse = try {
        archive.bytes(path)?.let { WebResourceResponse(BINARY, null, ByteArrayInputStream(it)) } ?: refused()
    } catch (_: ArchiveRefused) {
        refused()
    }

    private fun refused() = WebResourceResponse(BINARY, null, FORBIDDEN, FORBIDDEN_REASON, emptyMap(), ByteArrayInputStream(ByteArray(0)))

    companion object {
        private const val HTTPS = "https"
        private const val HOST = "ingest.lunaris"
        private const val BOOK = "book"
        private const val INDEX = "index.html"
        private const val ASSETS = "ingest"
        private const val BRIDGE = "LunarisIngest"
        private const val JS_SUFFIX = ".js"
        private const val HTML = "text/html"
        private const val JAVASCRIPT = "text/javascript"
        private const val BINARY = "application/octet-stream"
        private const val UTF_8 = "utf-8"
        private const val FORBIDDEN = 403
        private const val FORBIDDEN_REASON = "Forbidden"

        /** A reader for [archive] backed by a fresh page; WebViews are made on the main thread. */
        suspend fun open(context: Context, archive: SafeArchive): SectionReader = withContext(Dispatchers.Main) {
            val page = IngestPage(context.applicationContext, archive)
            IngestProtocol(page).also { protocol ->
                page.protocol = protocol
                page.create()
            }
        }
    }
}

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
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * The unseen page that turns a book's documents into blocks (MochiReader's extract.js) and a PDF into
 * chapters (pdf.js and MochiReader's pdf-layout.js). It is never attached to a window and can reach nothing
 * but its own files and those [files] gives, by path.
 */
class IngestPage private constructor(private val context: Context, private val files: (String) -> InputStream?) : IngestPort {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var protocol: IngestProtocol
    private var view: WebView? = null
    private var ready = false
    private val queued = mutableListOf<Pair<Int, IngestCall>>()

    override fun send(id: Int, call: IngestCall) {
        main.post { if (ready) call(id, call) else queued += id to call }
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

    private fun call(id: Int, call: IngestCall) {
        val script = when (call) {
            is IngestCall.Section -> "ingest.extract($id,${args(url(call.request.path), call.request.mediaType, call.request.lang.orEmpty())})"
            is IngestCall.Pdf -> "ingest.pdf($id,${args(url(PDF_NAME), call.password.orEmpty())})"
        }
        view?.evaluateJavascript(script, null)
    }

    private fun url(path: String) = Uri.Builder().scheme(HTTPS).authority(HOST).appendPath(BOOK).apply {
        path.split('/').forEach(::appendPath)
    }.build().toString()

    private fun args(vararg values: String) = values.joinToString(",") { JSONObject.quote(it) }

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
                queued.forEach { (id, queuedCall) -> call(id, queuedCall) }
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
                ".." in segments || segments.isEmpty() -> refused()
                segments.size == 1 || segments[0] in FOLDERS -> asset(segments.joinToString("/"), mimeOf(segments.last()))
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

    private fun mimeOf(name: String) = if (SCRIPT.containsMatchIn(name)) JAVASCRIPT else BINARY

    private fun asset(path: String, mime: String): WebResourceResponse = try {
        WebResourceResponse(mime, if (mime == BINARY) null else UTF_8, context.assets.open("$ASSETS/$path"))
    } catch (_: IOException) {
        refused()
    }

    private fun book(path: String): WebResourceResponse =
        files(path)?.let { WebResourceResponse(BINARY, null, it) } ?: refused()

    private fun refused() = WebResourceResponse(BINARY, null, FORBIDDEN, FORBIDDEN_REASON, emptyMap(), ByteArrayInputStream(ByteArray(0)))

    companion object {
        private const val HTTPS = "https"
        private const val HOST = "ingest.lunaris"
        private const val BOOK = "book"
        private const val INDEX = "index.html"
        private const val ASSETS = "ingest"
        private const val BRIDGE = "LunarisIngest"
        private val FOLDERS = setOf("speech", "pdf", "pdfjs")
        private val SCRIPT = Regex("""\.m?js$""")
        private const val HTML = "text/html"
        private const val JAVASCRIPT = "text/javascript"
        private const val BINARY = "application/octet-stream"
        private const val UTF_8 = "utf-8"
        private const val FORBIDDEN = 403
        private const val FORBIDDEN_REASON = "Forbidden"

        private const val PDF_NAME = "document.pdf"

        /** A reader for the documents of [archive], backed by a fresh page. */
        suspend fun open(context: Context, archive: SafeArchive): SectionReader = start(context) { path ->
            try {
                archive.bytes(path)?.let(::ByteArrayInputStream)
            } catch (_: ArchiveRefused) {
                null
            }
        }

        /** Reads the PDF [file] on a fresh page, closed when done; the password goes no further than the page. */
        suspend fun readPdf(context: Context, file: File, password: String?): PdfOutcome {
            val protocol = start(context) { path -> if (path == PDF_NAME) file.inputStream() else null }
            return try {
                protocol.pdf(password)
            } finally {
                protocol.close()
            }
        }

        /** WebViews are made on the main thread. */
        private suspend fun start(context: Context, files: (String) -> InputStream?): IngestProtocol = withContext(Dispatchers.Main) {
            val page = IngestPage(context.applicationContext, files)
            IngestProtocol(page).also { protocol ->
                page.protocol = protocol
                page.create()
            }
        }
    }
}

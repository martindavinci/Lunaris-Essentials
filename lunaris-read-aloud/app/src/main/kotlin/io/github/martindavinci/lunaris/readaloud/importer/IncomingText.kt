package io.github.martindavinci.lunaris.readaloud.importer

/** What another app handed over. */
sealed interface Incoming {
    data class Text(val text: String, val subject: String?) : Incoming
    data class OnlyLink(val url: String) : Incoming
    data class File(val uri: String, val mime: String?) : Incoming
    data object Empty : Incoming
}

/**
 * Sorts an intent into [Incoming], without Android types so that it can be tested. Any app can send
 * anything: only `content://` streams are taken, and a text that is just an address is said to be one,
 * because this app has no internet to fetch the page.
 */
object IncomingText {
    private const val SEND = "android.intent.action.SEND"
    private const val VIEW = "android.intent.action.VIEW"
    private const val PROCESS_TEXT = "android.intent.action.PROCESS_TEXT"
    private const val CONTENT = "content://"
    private val onlyAddress = Regex("""^https?://\S+$""", RegexOption.IGNORE_CASE)

    data class Request(
        val action: String?,
        val mime: String? = null,
        val text: CharSequence? = null,
        val subject: String? = null,
        val stream: String? = null,
        val data: String? = null,
    )

    fun classify(request: Request): Incoming = when (request.action) {
        SEND -> request.stream?.let { file(it, request.mime) } ?: text(request.text, request.subject)
        PROCESS_TEXT -> text(request.text, null)
        VIEW -> request.data?.let { file(it, request.mime) } ?: Incoming.Empty
        else -> Incoming.Empty
    }

    private fun file(uri: String, mime: String?): Incoming =
        if (uri.startsWith(CONTENT)) Incoming.File(uri, mime) else Incoming.Empty

    private fun text(raw: CharSequence?, subject: String?): Incoming {
        val text = raw?.toString()?.trim().orEmpty()
        return when {
            text.isEmpty() -> Incoming.Empty
            onlyAddress.matches(text) -> Incoming.OnlyLink(text)
            else -> Incoming.Text(text, subject)
        }
    }
}

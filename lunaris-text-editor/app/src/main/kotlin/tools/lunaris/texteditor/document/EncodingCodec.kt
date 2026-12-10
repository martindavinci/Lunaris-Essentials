package tools.lunaris.texteditor.document

import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import javax.inject.Inject

/** Result of decoding raw bytes into editor text (normalized to LF internally). */
data class DecodedText(
    val text: String,
    val charset: Charset,
    val lineEnding: LineEnding,
    /** True if the source began with a byte-order mark, so saving can re-emit it. */
    val hasBom: Boolean = false,
)

/**
 * Converts between raw file bytes and editor text.
 * Internally the editor always holds LF-only text; the original line ending is
 * remembered so saving can reproduce it.
 */
class EncodingCodec @Inject constructor() {

    /**
     * Decodes raw [bytes] into editor text normalized to LF.
     *
     * @param forced when non-null, this charset is used directly and a leading BOM is
     *   NOT stripped — the caller must ensure [bytes] has no BOM. When null, the charset
     *   is auto-detected: a BOM (UTF-8 / UTF-16) wins and is stripped; otherwise the bytes
     *   are decoded as strict UTF-8, falling back to windows-1252 or ISO-8859-1 if they aren't
     *   valid UTF-8 (so legacy single-byte files round-trip instead of gaining U+FFFD).
     * @param strict makes [forced] only a preference: a BOM still wins, and bytes that aren't
     *   valid in [forced] are auto-detected instead of being decoded with replacements, which
     *   the next save would write into the file.
     */
    fun decode(bytes: ByteArray, forced: Charset?, strict: Boolean = false): DecodedText {
        if (strict && forced != null) {
            val preferred = if (hasAnyBom(bytes)) null else strictDecode(bytes, forced)
            return if (preferred != null) normalized(preferred, forced, false) else decode(bytes, null)
        }
        val detected: Triple<Charset, Int, Boolean>? = when {
            forced != null -> Triple(forced, 0, false)
            hasUtf8Bom(bytes) -> Triple(StandardCharsets.UTF_8, 3, true)
            hasUtf16LeBom(bytes) -> Triple(StandardCharsets.UTF_16LE, 2, true)
            hasUtf16BeBom(bytes) -> Triple(StandardCharsets.UTF_16BE, 2, true)
            else -> null
        }
        val (charset, raw, hasBom) = if (detected != null) {
            val (cs, start, bom) = detected
            Triple(cs, String(bytes, start, bytes.size - start, cs), bom)
        } else autoDetectNoBom(bytes)
        return normalized(raw, charset, hasBom)
    }

    private fun normalized(raw: String, charset: Charset, hasBom: Boolean): DecodedText {
        // Most files are LF-only: skip the detect/replace passes over the whole text for them.
        if (raw.indexOf('\r') < 0) return DecodedText(raw, charset, LineEnding.LF, hasBom)
        val lineEnding = LineEnding.detect(raw)
        val normalized = raw.replace("\r\n", "\n").replace("\r", "\n")
        return DecodedText(normalized, charset, lineEnding, hasBom)
    }

    /** True when every character of [text] has a representation in [charset]. */
    fun canEncode(text: String, charset: Charset): Boolean = charset.newEncoder().canEncode(text)

    /**
     * Encodes editor text for writing. Throws [CharacterCodingException] rather than silently
     * substituting '?' for characters [charset] can't represent — check [canEncode] first.
     */
    fun encode(text: String, charset: Charset, lineEnding: LineEnding, hasBom: Boolean = false): ByteArray {
        // Pasted or shared text can still carry its own CR / CRLF: bring it to LF first.
        val lf = if (text.indexOf('\r') < 0) text else text.replace("\r\n", "\n").replace("\r", "\n")
        val withEndings = when (lineEnding) {
            LineEnding.LF -> lf
            LineEnding.CRLF -> lf.replace("\n", "\r\n")
            LineEnding.CR -> lf.replace("\n", "\r")
        }
        val encoded = charset.newEncoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .encode(CharBuffer.wrap(withEndings))
        val body = ByteArray(encoded.remaining()).also { encoded.get(it) }
        val bom = if (hasBom) bomFor(charset) else null
        return if (bom != null) bom + body else body
    }

    /**
     * No BOM and no forced charset: prefer strict UTF-8, fall back to Latin-1 (lossless).
     * Bytes 0x80–0x9F are control codes in Latin-1 but €, quotes and dashes in windows-1252,
     * the far more common source of such files: those decode as windows-1252 when they can.
     */
    private fun autoDetectNoBom(bytes: ByteArray): Triple<Charset, String, Boolean> {
        strictDecode(bytes, StandardCharsets.UTF_8)?.let { return Triple(StandardCharsets.UTF_8, it, false) }
        val cp1252 = WINDOWS_1252
        if (cp1252 != null && bytes.any { (it.toInt() and 0xFF) in C1_RANGE }) {
            strictDecode(bytes, cp1252)?.let { return Triple(cp1252, it, false) }
        }
        return Triple(StandardCharsets.ISO_8859_1, String(bytes, StandardCharsets.ISO_8859_1), false)
    }

    /** [bytes] decoded with [charset], or null when they aren't valid in it. */
    private fun strictDecode(bytes: ByteArray, charset: Charset): String? = try {
        charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: CharacterCodingException) {
        null
    }

    private fun hasAnyBom(b: ByteArray) = hasUtf8Bom(b) || hasUtf16LeBom(b) || hasUtf16BeBom(b)

    private fun bomFor(charset: Charset): ByteArray? = when (charset) {
        StandardCharsets.UTF_8 -> byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        StandardCharsets.UTF_16LE -> byteArrayOf(0xFF.toByte(), 0xFE.toByte())
        StandardCharsets.UTF_16BE -> byteArrayOf(0xFE.toByte(), 0xFF.toByte())
        else -> null
    }

    private fun hasUtf8Bom(b: ByteArray) =
        b.size >= 3 && b[0] == 0xEF.toByte() && b[1] == 0xBB.toByte() && b[2] == 0xBF.toByte()

    private fun hasUtf16LeBom(b: ByteArray) =
        b.size >= 2 && b[0] == 0xFF.toByte() && b[1] == 0xFE.toByte()

    private fun hasUtf16BeBom(b: ByteArray) =
        b.size >= 2 && b[0] == 0xFE.toByte() && b[1] == 0xFF.toByte()

    private companion object {
        val WINDOWS_1252: Charset? = runCatching { Charset.forName("windows-1252") }.getOrNull()
        val C1_RANGE = 0x80..0x9F
    }
}

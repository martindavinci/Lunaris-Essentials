package io.github.martindavinci.lunaris.readaloud.importer

import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** The page's answers, from JSON. Null for an answer that is not what the page sends. */
internal object IngestAnswers {
    private val KINDS = mapOf(
        "heading" to BlockKind.HEADING, "para" to BlockKind.PARAGRAPH, "paragraph" to BlockKind.PARAGRAPH,
        "item" to BlockKind.ITEM, "cell" to BlockKind.CELL, "code" to BlockKind.CODE, "formula" to BlockKind.FORMULA,
    )
    private const val PASSWORD = "password"
    private const val WRONG_PASSWORD = "wrong-password"
    private const val NO_TEXT = "no-text"

    fun section(json: String): SectionOutcome? = parse(json) { root ->
        val blocks = root.getJSONArray("blocks").objects().mapNotNull { block ->
            val kind = KINDS[block.optString("kind")] ?: return@mapNotNull null
            RawBlock(kind, block.optInt("level", 0), block.optString("text"))
        }
        SectionOutcome.Read(blocks, root.text("lang"), root.optBoolean("letters"), root.optBoolean("fellBack"))
    }

    fun pdf(json: String): PdfOutcome? = parse(json) { root ->
        when (root.text("error")) {
            PASSWORD -> return@parse PdfOutcome.Locked(wrong = false)
            WRONG_PASSWORD -> return@parse PdfOutcome.Locked(wrong = true)
            NO_TEXT -> return@parse PdfOutcome.Scan
        }
        val empty = root.optJSONArray("emptyPages") ?: JSONArray()
        val chapters = root.getJSONArray("chapters").objects().map { chapter ->
            val blocks = chapter.getJSONArray("blocks").objects().mapNotNull { block ->
                val kind = KINDS[block.optString("kind")] ?: return@mapNotNull null
                PdfBlock(kind, block.optInt("level", 0), block.optString("text"), if (block.has("page")) block.optInt("page") else null)
            }
            PdfChapter(chapter.text("title"), blocks)
        }
        PdfOutcome.Read(root.text("title"), root.text("lang"), root.optBoolean("columns"), (0 until empty.length()).map(empty::getInt), chapters)
    }

    private fun <T> parse(json: String, read: (JSONObject) -> T): T? = try {
        read(JSONObject(json))
    } catch (_: JSONException) {
        null
    }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map(::getJSONObject)

    /** A string field, null when missing, null or blank. */
    private fun JSONObject.text(name: String): String? = if (isNull(name)) null else optString(name).ifBlank { null }
}

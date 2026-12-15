package io.github.martindavinci.lunaris.readaloud.settings

/** A small map kept in one preference as "key|value;key|value". Voice names and language codes hold neither mark. */
internal object PairList {
    private const val ENTRIES = ';'
    private const val PAIR = '|'

    fun read(stored: String?): Map<String, String> = stored.orEmpty().split(ENTRIES).mapNotNull { entry ->
        val at = entry.indexOf(PAIR)
        if (at <= 0) null else entry.substring(0, at) to entry.substring(at + 1)
    }.toMap()

    fun write(map: Map<String, String>): String =
        map.entries.filter { (k, v) -> ENTRIES !in k + v && PAIR !in k }.joinToString(ENTRIES.toString()) { (k, v) -> "$k$PAIR$v" }
}

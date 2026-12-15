package io.github.martindavinci.lunaris.readaloud.text

/**
 * Text as a voice should get it: no web addresses, emoji or invisible characters, one space between words.
 * Words are never joined or lost: "bene.noi" is not an address, only a scheme or "www." makes one.
 */
object TextCleaner {
    private val webAddress = Regex(
        """(?<![\p{L}\p{N}])(?:[a-z][a-z0-9+-]{0,31}://|www\.|(?:mailto|tel|sms|magnet|urn):)""" +
            """[^\s<>]*[^\s<>.,;:!?)\]'"\u00BB]""",
        RegexOption.IGNORE_CASE,
    )
    private val keycap = Regex("""[0-9#*]\uFE0F?\u20E3""")
    private val emoji = Regex(
        """[\p{IsEmoji_Presentation}\p{IsExtended_Pictographic}\u200D\uFE0F\u20E3]""" +
            """|\uD83C[\uDFFB-\uDFFF]|\uD83C[\uDDE6-\uDDFF]""",
    )
    private val invisible = Regex("""[\u00AD\u200B\u2060\uFEFF]""")
    private val emptyBrackets = Regex("""\(\s*\)|\[\s*]""")
    private val spaces = Regex("""[\s\u00A0]+""")
    private val spaceBeforePunctuation = Regex("""\s+(?=[,;.:!?)\]](?:\s|$))""")

    fun clean(text: String): String = text
        .replace(invisible, "")
        .replace(webAddress, " ")
        .replace(keycap, "")
        .replace(emoji, "")
        .replace(emptyBrackets, " ")
        .replace(spaces, " ")
        .replace(spaceBeforePunctuation, "")
        .trim()
}

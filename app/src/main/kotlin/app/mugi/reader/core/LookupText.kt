package app.mugi.reader.core

/**
 * Builds the text sent to the dictionary from a tapped character (FR-05, D-10).
 * [index] is a UTF-16 offset as reported by Compose text layout. The result starts at the
 * code point containing that offset and runs to the end of the line, capped at [maxCodePoints].
 */
object LookupText {
    fun from(cue: String, index: Int, maxCodePoints: Int = 24): String? {
        if (index < 0 || index >= cue.length) return null
        var start = index
        if (start > 0 && Character.isLowSurrogate(cue[start]) && Character.isHighSurrogate(cue[start - 1])) start--
        if (!isScannable(cue.codePointAt(start))) return null
        val lineEnd = cue.indexOf('\n', start).let { if (it < 0) cue.length else it }
        val sb = StringBuilder()
        var i = start
        var n = 0
        while (i < lineEnd && n < maxCodePoints) {
            val cp = cue.codePointAt(i)
            sb.appendCodePoint(cp)
            i += Character.charCount(cp)
            n++
        }
        return sb.toString()
    }

    /** Whitespace and punctuation never start a lookup. */
    fun isScannable(cp: Int): Boolean {
        if (Character.isWhitespace(cp) || Character.isSpaceChar(cp)) return false
        return when (Character.getType(cp).toByte()) {
            Character.CONNECTOR_PUNCTUATION, Character.DASH_PUNCTUATION, Character.START_PUNCTUATION,
            Character.END_PUNCTUATION, Character.INITIAL_QUOTE_PUNCTUATION, Character.FINAL_QUOTE_PUNCTUATION,
            Character.OTHER_PUNCTUATION, Character.MATH_SYMBOL, Character.CONTROL -> false
            else -> true
        }
    }
}

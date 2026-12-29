package app.mugi.reader.core

/** Turns raw mpv `sub-text` into the plain text the overlay draws (FR-04). */
object CueText {
    private val assOverride = Regex("""\{[^}]*\}""")
    private val drawingTag = Regex("""\\p(\d+)""")
    private val htmlTag = Regex("""</?(i|b|u|s|font|span|ruby|rt|rp)(\s[^>]*)?>""", RegexOption.IGNORE_CASE)
    private val spaces = Regex("""[ \t\u3000]+""")

    fun clean(raw: String?): String {
        if (raw.isNullOrEmpty()) return ""
        var s = raw.replace("\r\n", "\n").replace("\\N", "\n").replace("\\n", "\n").replace("\\h", " ")
        s = withoutAssOverrides(s)
        s = htmlTag.replace(s, "")
        s = s.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")
        return s.split('\n')
            .map { spaces.replace(it, " ").trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    /** Drops `{...}` blocks and the vector drawings between `{\p1}` and `{\p0}`, as mpv does for `sub-text`. */
    private fun withoutAssOverrides(s: String): String {
        val out = StringBuilder()
        var drawing = false
        var from = 0
        for (block in assOverride.findAll(s)) {
            if (!drawing) out.append(s, from, block.range.first)
            drawingTag.findAll(block.value).lastOrNull()?.let { drawing = it.groupValues[1].any { d -> d != '0' } }
            from = block.range.last + 1
        }
        if (!drawing) out.append(s, from, s.length)
        return out.toString()
    }
}

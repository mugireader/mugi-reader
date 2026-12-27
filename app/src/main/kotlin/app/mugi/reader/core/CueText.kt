package app.mugi.reader.core

/** Turns raw mpv `sub-text` into the plain text the overlay draws (FR-04). */
object CueText {
    private val assOverride = Regex("""\{[^}]*\}""")
    private val htmlTag = Regex("""</?(i|b|u|s|font|span|ruby|rt|rp)(\s[^>]*)?>""", RegexOption.IGNORE_CASE)
    private val spaces = Regex("""[ \t\u3000]+""")

    fun clean(raw: String?): String {
        if (raw.isNullOrEmpty()) return ""
        var s = raw.replace("\r\n", "\n").replace("\\N", "\n").replace("\\n", "\n").replace("\\h", " ")
        s = assOverride.replace(s, "")
        s = htmlTag.replace(s, "")
        s = s.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")
        return s.split('\n')
            .map { spaces.replace(it, " ").trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }
}

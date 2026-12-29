package app.mugi.reader.core

/** Parses text subtitle files into cues (FR-03, ADR-0005). Unknown formats give an empty list. */
object SubtitleParser {
    private val srtTime = Regex("""(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})""")
    private val vttTime = Regex("""(?:(\d{1,2}):)?(\d{2}):(\d{2})\.(\d{3})\s*-->\s*(?:(\d{1,2}):)?(\d{2}):(\d{2})\.(\d{3})""")

    private val traditional = setOf("cht", "tc")

    /**
     * Text of a subtitle file: UTF-8, UTF-16 with a byte order mark, or the usual older encoding of its [language].
     * Without a language, a file that reads as Shift JIS with kana in it is Japanese, and anything else GB18030.
     */
    fun decode(bytes: ByteArray, language: String? = null): String {
        if (bytes.size >= 2) {
            if (bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            if (bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        val utf8 = bytes.decodeToString()
        if (mostlyValid(utf8)) return utf8
        val sjis = String(bytes, charset("Shift_JIS"))
        return when {
            LanguageResolver.profileFor(language) == Profile.Japanese -> sjis
            language in traditional -> String(bytes, charset("Big5"))
            language == null && mostlyValid(sjis) && sjis.any { it in '\u3040'..'\u30FF' } -> sjis
            else -> String(bytes, charset("GB18030"))
        }
    }

    /** A few damaged bytes do not make it another encoding. */
    private fun mostlyValid(s: String) = s.count { it == '\uFFFD' } * 50 <= s.length

    fun parse(content: String, format: String): List<Cue> {
        val text = content.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        return when (format.lowercase()) {
            "srt" -> parseSrt(text)
            "ass", "ssa" -> parseAss(text)
            "vtt" -> parseVtt(text)
            else -> emptyList()
        }
    }

    private fun ms(h: String?, m: String, s: String, frac: String): Long {
        val f = frac.padEnd(3, '0').take(3).toLong()
        return ((h?.toLongOrNull() ?: 0) * 3600 + m.toLong() * 60 + s.toLong()) * 1000 + f
    }

    /** A cue ends at the next time line, so files without blank lines between cues also work. */
    fun parseSrt(text: String): List<Cue> {
        val lines = text.lines()
        val times = lines.indices.filter { srtTime.containsMatchIn(lines[it]) }
        return times.mapIndexed { n, i ->
            val m = srtTime.find(lines[i])!!.groupValues
            var body = lines.subList(i + 1, times.getOrElse(n + 1) { lines.size })
            // The line right before the next time line is that cue's number.
            if (n + 1 < times.size && body.lastOrNull()?.trim()?.toIntOrNull() != null) body = body.dropLast(1)
            Cue(ms(m[1], m[2], m[3], m[4]), ms(m[5], m[6], m[7], m[8]), CueText.clean(body.joinToString("\n")))
        }
    }

    fun parseVtt(text: String): List<Cue> = text.split(Regex("\n\\s*\n")).mapNotNull { block ->
        val lines = block.lines().filter { it.isNotBlank() }
        val i = lines.indexOfFirst { vttTime.containsMatchIn(it) }
        if (i < 0) return@mapNotNull null
        val m = vttTime.find(lines[i])!!.groupValues
        val body = CueText.clean(lines.drop(i + 1).joinToString("\n"))
        Cue(ms(m[1].ifEmpty { null }, m[2], m[3], m[4]), ms(m[5].ifEmpty { null }, m[6], m[7], m[8]), body)
    }

    fun parseAss(text: String): List<Cue> {
        var format: List<String>? = null
        var inEvents = false
        val out = mutableListOf<Cue>()
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.startsWith("[")) { inEvents = line.equals("[Events]", ignoreCase = true); continue }
            if (!inEvents) continue
            if (line.startsWith("Format:", ignoreCase = true)) {
                format = line.substringAfter(':').split(',').map { it.trim().lowercase() }
                continue
            }
            if (!line.startsWith("Dialogue:", ignoreCase = true)) continue
            val fmt = format ?: listOf("layer", "start", "end", "style", "name", "marginl", "marginr", "marginv", "effect", "text")
            val fields = line.substringAfter(':').split(',', limit = fmt.size)
            if (fields.size < fmt.size) continue
            val start = assTime(fields[fmt.indexOf("start")].trim()) ?: continue
            val end = assTime(fields[fmt.indexOf("end")].trim()) ?: continue
            val body = CueText.clean(fields[fmt.indexOf("text")])
            if (body.isNotEmpty()) out.add(Cue(start, end, body))
        }
        return out
    }

    private val assT = Regex("""(\d+):(\d{2}):(\d{2})[.:](\d{1,3})""")
    private fun assTime(s: String): Long? = assT.matchEntire(s)?.groupValues?.let { g ->
        // ASS uses centiseconds: "0:00:02.50" is 2.5 s.
        val frac = if (g[4].length == 2) g[4].toLong() * 10 else g[4].padEnd(3, '0').toLong()
        (g[1].toLong() * 3600 + g[2].toLong() * 60 + g[3].toLong()) * 1000 + frac
    }

    /** Text of one Matroska ASS block: "ReadOrder,Layer,Style,Name,MarginL,MarginR,MarginV,Effect,Text". */
    fun assBlockText(payload: String): String = CueText.clean(payload.split(',', limit = 9).getOrElse(8) { payload })
}

package app.mugi.reader.core

/** A run of a pinyin reading: a syllable with its tone 1..5 (5 is neutral), or plain text with tone 0 (FR-02). */
data class PinyinPiece(val text: String, val tone: Int)

/**
 * Splits a pinyin reading into syllables and finds each one's tone (FR-02).
 * CC-CEDICT readings have no spaces (`xiángxì`, `shénme`, `huār`), so the string is segmented greedily:
 * optional initial, a valid vowel nucleus, optional `n`/`ng`, optional erhua `r`, optional tone digit.
 */
object Pinyin {
    private val marked = mapOf(
        'ā' to ('a' to 1), 'á' to ('a' to 2), 'ǎ' to ('a' to 3), 'à' to ('a' to 4),
        'ē' to ('e' to 1), 'é' to ('e' to 2), 'ě' to ('e' to 3), 'è' to ('e' to 4),
        'ī' to ('i' to 1), 'í' to ('i' to 2), 'ǐ' to ('i' to 3), 'ì' to ('i' to 4),
        'ō' to ('o' to 1), 'ó' to ('o' to 2), 'ǒ' to ('o' to 3), 'ò' to ('o' to 4),
        'ū' to ('u' to 1), 'ú' to ('u' to 2), 'ǔ' to ('u' to 3), 'ù' to ('u' to 4),
        'ǖ' to ('ü' to 1), 'ǘ' to ('ü' to 2), 'ǚ' to ('ü' to 3), 'ǜ' to ('ü' to 4),
    )
    private val nuclei = listOf("iao", "uai", "ai", "ei", "ui", "ao", "ou", "iu", "ie", "üe", "ue", "ia", "ua", "uo", "io", "a", "o", "e", "i", "u", "ü")
    private const val INITIALS = "bpmfdtnlgkhjqxzcsryw"

    private fun base(c: Char): Char {
        marked[c.lowercaseChar()]?.let { return it.first }
        val l = c.lowercaseChar()
        return if (l == 'v') 'ü' else l
    }

    private fun isVowel(c: Char) = base(c) in "aeiouü"

    fun parse(reading: String): List<PinyinPiece> {
        val out = ArrayList<PinyinPiece>()
        val plain = StringBuilder()
        fun flush() { if (plain.isNotEmpty()) { out.add(PinyinPiece(plain.toString(), 0)); plain.setLength(0) } }
        var i = 0
        while (i < reading.length) {
            val end = syllableEnd(reading, i)
            if (end > i) {
                flush()
                val text = reading.substring(i, end)
                out.add(PinyinPiece(text, toneOf(text)))
                i = end
            } else {
                // A vowel run no nucleus covers ("AA") is one plain word, not syllables.
                var k = i + 1
                if (isVowel(reading[i])) while (k < reading.length && isVowel(reading[k])) k++
                plain.append(reading, i, k); i = k
            }
        }
        flush()
        return out
    }

    private fun toneOf(syllable: String): Int {
        syllable.lastOrNull()?.takeIf { it in '1'..'5' }?.let { return it - '0' }
        for (c in syllable) marked[c.lowercaseChar()]?.let { return it.second }
        return 5
    }

    /** Index after the syllable starting at [start], or [start] when none starts there. */
    private fun syllableEnd(s: String, start: Int): Int {
        val n = s.length
        var j = start
        if (j + 1 < n && base(s[j]) in "zcs" && base(s[j + 1]) == 'h') j += 2
        else if (j < n && base(s[j]) in INITIALS) j++
        val nucleus = nuclei.firstOrNull { nu -> j + nu.length <= n && nu.indices.all { k -> base(s[j + k]) == nu[k] } }
        if (nucleus == null) {
            // A syllable may start with a vowel when no initial was taken.
            return start
        }
        j += nucleus.length
        if (j < n && base(s[j]) == 'n') {
            val ng = j + 1 < n && base(s[j + 1]) == 'g'
            if (ng && !(j + 2 < n && isVowel(s[j + 2]))) j += 2
            else if (!ng && !(j + 1 < n && isVowel(s[j + 1]))) j += 1
            else if (ng) j += 1
        }
        if (j < n && base(s[j]) == 'r' && !(j + 1 < n && isVowel(s[j + 1]))) j++
        if (j < n && s[j] in '1'..'5') j++
        // Two vowels in a row that no nucleus covers ("AA") are not a syllable.
        if (j < n && isVowel(s[j])) return start
        return j
    }

    /** Tone per hanzi of [expression] (FR-05), or null when syllables and characters do not line up. */
    fun charTones(expression: String, pieces: List<PinyinPiece>): List<Int>? {
        val syl = pieces.filter { it.tone > 0 }
        val chars = expression.codePoints().toArray()
        if (syl.size == chars.size) return syl.map { it.tone }
        val erhua = chars.isNotEmpty() && chars.last() == '儿'.code && syl.size == chars.size - 1 &&
            syl.lastOrNull()?.text?.trimEnd { it in '1'..'5' }?.lowercase()?.endsWith("r") == true
        return if (erhua) syl.map { it.tone } + syl.last().tone else null
    }
}

/** The five tone colors of a palette (FR-03). Index 1..5, 5 is neutral. */
enum class TonePalette(val label: String, private val colors: List<String>) {
    /** Zhongwen's Standard colors, as in the owner's screenshot. */
    Standard("Standard", listOf("#ee363e", "#f47c36", "#73bb4f", "#649cd3", "#a0a0a0")),
    /** Zhongwen's Pleco colors with tones 1, 3, 4 and 5 lightened to reach 4.5:1 on #141414 (design §4). */
    Pleco("Pleco", listOf("#ff4d4d", "#02b31c", "#7a8cff", "#c56cf0", "#8c8c8c"));

    fun color(tone: Int): String = colors[tone.coerceIn(1, 5) - 1]
}

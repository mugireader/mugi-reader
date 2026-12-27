package app.mugi.reader.core

/** Dictionary-engine-independent lookup results (FR-05). */
data class DictEntry(
    val matched: String,
    val expression: String,
    val reading: String,
    val glossaries: List<GlossaryBlock>,
    val frequencies: List<FrequencyBlock>,
    val pitches: List<PitchBlock>,
    val deinflection: List<String>,
)

data class GlossaryBlock(val dictName: String, val glossary: String, val definitionTags: String, val termTags: String)
data class FrequencyBlock(val dictName: String, val values: List<String>)
data class PitchBlock(val dictName: String, val positions: List<Int>)

interface LookupEngine {
    /** Longest-match lookup of [text] for [profile]. Must be safe to call off the main thread. */
    fun lookup(profile: Profile, text: String): List<DictEntry>
}

/** Groups engine results the way Yomitan does: one card per (expression, reading). */
object EntryGrouping {
    fun group(entries: List<DictEntry>, limit: Int = 12): List<DictEntry> {
        val out = LinkedHashMap<Pair<String, String>, DictEntry>()
        for (e in entries) {
            val key = e.expression to e.reading
            val prev = out[key]
            out[key] = if (prev == null) e else prev.copy(
                glossaries = (prev.glossaries + e.glossaries).distinct(),
                frequencies = (prev.frequencies + e.frequencies).distinctBy { it.dictName },
                pitches = (prev.pitches + e.pitches).distinctBy { it.dictName },
            )
            if (out.size >= limit && prev == null) break
        }
        return out.values.toList()
    }
}

/** Kana-to-mora helper for drawing pitch accent (heiban 0, atamadaka 1, ...). */
object Pitch {
    private val small = setOf('ゃ', 'ゅ', 'ょ', 'ぁ', 'ぃ', 'ぅ', 'ぇ', 'ぉ', 'ャ', 'ュ', 'ョ', 'ァ', 'ィ', 'ゥ', 'ェ', 'ォ', 'ゎ', 'ヮ')

    fun morae(reading: String): List<String> {
        val out = mutableListOf<String>()
        for (c in reading) {
            if (c in small && out.isNotEmpty()) out[out.size - 1] = out.last() + c else out.add(c.toString())
        }
        return out
    }

    /** High (true) or low (false) for each mora, plus the particle after the word. */
    fun pattern(moraCount: Int, downstep: Int): List<Boolean> = (0..moraCount).map { i ->
        when {
            downstep == 0 -> i != 0
            downstep == 1 -> i == 0
            else -> i in 1 until downstep
        }
    }

    fun name(downstep: Int, moraCount: Int): String = when {
        downstep == 0 -> "heiban"
        downstep == 1 -> "atamadaka"
        downstep == moraCount -> "odaka"
        else -> "nakadaka"
    }
}

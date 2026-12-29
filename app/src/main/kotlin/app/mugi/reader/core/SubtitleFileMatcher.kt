package app.mugi.reader.core

data class SubtitleCandidate(val name: String, val language: String?, val format: String)

/** Finds external subtitle files next to a video, like mpv's `sub-auto=fuzzy` (FR-03). */
object SubtitleFileMatcher {
    private val formats = setOf("srt", "ass", "ssa", "vtt")
    private val knownTags = Regex("^[a-z]{2,3}([-_][a-z]{2,4})?$", RegexOption.IGNORE_CASE)
    private const val QUALIFIER = "sdh|cc|hi|forced|default"
    /** "ja.sdh" and "jpn[cc]": what follows the language and is not one. */
    private val qualifiersAfterTag = Regex("(?<=.)([.]($QUALIFIER)|[\\[(]($QUALIFIER)[\\])])+$", RegexOption.IGNORE_CASE)
    private val notALanguage = setOf("sdh", "cc")

    fun match(videoName: String, siblings: List<String>): List<SubtitleCandidate> {
        val base = videoName.substringBeforeLast('.')
        return siblings.asSequence()
            .filter { it != videoName }
            .mapNotNull { name ->
                val ext = name.substringAfterLast('.', "").lowercase()
                if (ext !in formats) return@mapNotNull null
                val stem = name.substringBeforeLast('.')
                if (!stem.startsWith(base, ignoreCase = true)) return@mapNotNull null
                val suffix = stem.substring(base.length)
                // "Show 1" must not take "Show 10".
                if (suffix.firstOrNull()?.isLetterOrDigit() == true) return@mapNotNull null
                val rest = suffix.trimStart('.', ' ', '_', '-').replace(qualifiersAfterTag, "")
                val tag = rest.substringAfterLast('.').takeIf { knownTags.matches(it) && it.lowercase() !in notALanguage }
                SubtitleCandidate(name, tag?.let { LanguageResolver.normalize(it) }, ext)
            }
            .sortedWith(compareBy({ it.language == null }, { it.name }))
            .toList()
    }
}

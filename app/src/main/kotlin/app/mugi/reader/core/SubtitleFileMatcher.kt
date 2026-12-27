package app.mugi.reader.core

data class SubtitleCandidate(val name: String, val language: String?, val format: String)

/** Finds external subtitle files next to a video, like mpv's `sub-auto=fuzzy` (FR-03). */
object SubtitleFileMatcher {
    private val formats = setOf("srt", "ass", "ssa", "vtt")
    private val knownTags = Regex("^[a-z]{2,3}([-_][a-z]{2,4})?$", RegexOption.IGNORE_CASE)

    fun match(videoName: String, siblings: List<String>): List<SubtitleCandidate> {
        val base = videoName.substringBeforeLast('.')
        return siblings.asSequence()
            .filter { it != videoName }
            .mapNotNull { name ->
                val ext = name.substringAfterLast('.', "").lowercase()
                if (ext !in formats) return@mapNotNull null
                val stem = name.substringBeforeLast('.')
                if (!stem.startsWith(base, ignoreCase = true)) return@mapNotNull null
                val rest = stem.substring(base.length).trimStart('.', ' ', '_', '-')
                val tag = rest.substringAfterLast('.').takeIf { it.isNotEmpty() && knownTags.matches(it) }
                SubtitleCandidate(name, tag?.let { LanguageResolver.normalize(it) }, ext)
            }
            .sortedWith(compareBy({ it.language == null }, { it.name }))
            .toList()
    }
}

package app.mugi.reader.core

enum class Profile(val id: String, val label: String) {
    Japanese("ja", "日本語"),
    Chinese("zh", "中文");

    companion object {
        fun fromId(id: String?): Profile? = entries.firstOrNull { it.id == id }
    }
}

/** Maps a subtitle language tag to a dictionary profile (FR-08, D-11). */
object LanguageResolver {
    private val japanese = setOf("ja", "jp", "jpn", "japanese")
    private val chinese = setOf("zh", "chi", "zho", "cmn", "chs", "cht", "sc", "tc", "chinese", "yue")

    /** Lower-cases and keeps the primary subtag: `zh-CN` becomes `zh`, `jpn` stays `jpn`. */
    fun normalize(tag: String): String = tag.lowercase().replace('_', '-').substringBefore('-')

    fun profileFor(tag: String?): Profile? {
        if (tag.isNullOrBlank()) return null
        val t = normalize(tag)
        return when {
            t in japanese -> Profile.Japanese
            t in chinese -> Profile.Chinese
            else -> null
        }
    }

    /** The override to store for a choice: none when the track's language already gives that profile. */
    fun overrideFor(chosen: Profile, trackLanguage: String?): Profile? = chosen.takeIf { it != profileFor(trackLanguage) }

    /** Per-video override wins, then the track language, then the last used profile. */
    fun resolve(override: Profile?, trackLanguage: String?, lastUsed: Profile): Profile =
        override ?: profileFor(trackLanguage) ?: lastUsed
}

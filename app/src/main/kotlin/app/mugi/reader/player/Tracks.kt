package app.mugi.reader.player

import `is`.xyz.mpv.MPVNode

/** One mpv track, from `track-list`. */
data class Track(
    val id: Int,
    val type: String,
    val title: String?,
    val lang: String?,
    val codec: String?,
    val external: Boolean,
    val externalFile: String?,
    val srcId: Int?,
    val isImage: Boolean,
    val selected: Boolean,
) {
    val label: String get() = listOfNotNull(title?.takeIf { it.isNotBlank() }, lang?.uppercase()).joinToString(" · ").ifEmpty { "Track $id" }
    val detail: String get() = listOfNotNull(codec?.uppercase(), if (external) "External" else "Embedded", if (isImage) "Image, can't scan" else null).joinToString(" · ")

    companion object {
        val IMAGE_CODECS = setOf("hdmv_pgs_subtitle", "pgs", "dvd_subtitle", "dvdsub", "vobsub", "dvb_subtitle", "xsub")

        fun parse(node: MPVNode?): List<Track> = node?.asArray()?.mapNotNull { n ->
            val id = n["id"]?.asInt()?.toInt() ?: return@mapNotNull null
            Track(
                id = id,
                type = n["type"]?.asString() ?: return@mapNotNull null,
                title = n["title"]?.asString(),
                lang = n["lang"]?.asString(),
                codec = n["codec"]?.asString(),
                external = n["external"]?.asBoolean() ?: false,
                externalFile = n["external-filename"]?.asString(),
                srcId = n["src-id"]?.asInt()?.toInt(),
                isImage = n["codec"]?.asString()?.lowercase() in IMAGE_CODECS,
                selected = n["selected"]?.asBoolean() ?: false,
            )
        }.orEmpty()
    }
}

package app.mugi.reader.player

import android.content.Context
import android.util.AttributeSet
import `is`.xyz.mpv.BaseMPVView
import `is`.xyz.mpv.MPVLib
import `is`.xyz.mpv.MPVLib.MpvFormat

/**
 * The libmpv surface (ADR-0002). mpv never draws subtitles: the app reads `sub-text` and draws the cue
 * itself so it can be scanned (ADR-0003). Options follow mpvEx's defaults for Android.
 */
class MpvSurface(context: Context, attrs: AttributeSet? = null) : BaseMPVView(context, attrs ?: EmptyAttrs.get(context)) {
    var hwdec: String = "mediacodec,mediacodec-copy,no"

    /** Called if another surface takes over libmpv while this one is still on screen. */
    var onEvicted: (() -> Unit)? = null

    /** libmpv is one instance per process: stop the previous owner before starting (crash seen on 2026-12-27). */
    fun start(configDir: String, cacheDir: String) {
        owner?.takeIf { it !== this }?.let { old ->
            old.onEvicted?.invoke()
            old.stop()
        }
        owner = this
        initialize(configDir, cacheDir)
    }

    fun stop() {
        if (owner !== this) return
        destroy()
        owner = null
    }

    override fun initOptions() {
        setVo("gpu")
        MPVLib.setOptionString("gpu-context", "android")
        MPVLib.setOptionString("hwdec", hwdec)
        MPVLib.setOptionString("hwdec-codecs", "all")
        MPVLib.setOptionString("demuxer-max-bytes", "${64 * 1024 * 1024}")
        MPVLib.setOptionString("demuxer-max-back-bytes", "${32 * 1024 * 1024}")
        MPVLib.setOptionString("msg-level", "all=warn")
        MPVLib.setOptionString("keep-open", "yes")
        MPVLib.setOptionString("hr-seek", "yes")
        MPVLib.setOptionString("hr-seek-framedrop", "no")
        MPVLib.setOptionString("sub-visibility", "no")
        MPVLib.setOptionString("secondary-sub-visibility", "no")
        MPVLib.setOptionString("sub-auto", "no")
        MPVLib.setOptionString("audio-file-auto", "no")
        MPVLib.setOptionString("save-position-on-quit", "no")
        MPVLib.setOptionString("ytdl", "no")
        MPVLib.setOptionString("input-default-bindings", "no")
        MPVLib.setOptionString("vd-lavc-film-grain", "cpu")
    }

    override fun postInitOptions() = Unit

    override fun observeProperties() {
        for ((name, format) in OBSERVED) MPVLib.observeProperty(name, format)
    }

    companion object {
        private var owner: MpvSurface? = null
        val OBSERVED = listOf(
            "time-pos" to MpvFormat.MPV_FORMAT_DOUBLE,
            "duration" to MpvFormat.MPV_FORMAT_DOUBLE,
            "pause" to MpvFormat.MPV_FORMAT_FLAG,
            "paused-for-cache" to MpvFormat.MPV_FORMAT_FLAG,
            "eof-reached" to MpvFormat.MPV_FORMAT_FLAG,
            "sub-text" to MpvFormat.MPV_FORMAT_STRING,
            "secondary-sub-text" to MpvFormat.MPV_FORMAT_STRING,
            "sub-delay" to MpvFormat.MPV_FORMAT_DOUBLE,
            "speed" to MpvFormat.MPV_FORMAT_DOUBLE,
            "sid" to MpvFormat.MPV_FORMAT_STRING,
            "secondary-sid" to MpvFormat.MPV_FORMAT_STRING,
            "aid" to MpvFormat.MPV_FORMAT_STRING,
            "track-list" to MpvFormat.MPV_FORMAT_NODE,
            "media-title" to MpvFormat.MPV_FORMAT_STRING,
            "hwdec-current" to MpvFormat.MPV_FORMAT_STRING,
        )
    }
}

/** BaseMPVView requires an AttributeSet; inflate an empty one when created from code. */
private object EmptyAttrs {
    fun get(context: Context): AttributeSet {
        val parser = context.resources.getXml(app.mugi.reader.R.xml.empty_view)
        parser.next()
        parser.nextTag()
        return android.util.Xml.asAttributeSet(parser)
    }
}

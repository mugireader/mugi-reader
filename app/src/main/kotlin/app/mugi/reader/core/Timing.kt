package app.mugi.reader.core

/** Subtitle offset in milliseconds, applied to mpv as `sub-delay` (FR-09). */
@JvmInline
value class SubOffset(val ms: Long) {
    /** Align so a cue that starts at [cueStartSec] (in file time) shows at [nowSec]. */
    fun alignTo(cueStartSec: Double, nowSec: Double): SubOffset = SubOffset(Math.round((nowSec - cueStartSec) * 1000))
    fun nudge(deltaMs: Long): SubOffset = SubOffset(ms + deltaMs)
    val seconds: Double get() = ms / 1000.0

    fun label(): String {
        val sign = if (ms < 0) "−" else "+"
        val a = kotlin.math.abs(ms)
        return "$sign${a / 1000}.${(a % 1000).toString().padStart(3, '0')} s"
    }

    companion object { val Zero = SubOffset(0) }
}

/** When to offer resuming a video (FR-01). */
object ResumePolicy {
    fun shouldOffer(positionSec: Double, durationSec: Double): Boolean =
        durationSec > 0 && positionSec > 5.0 && positionSec < durationSec - 10.0

    /** How long a video must play from the start before it replaces a position the user did not go back to. */
    private const val KEEP_UNRESUMED_SEC = 60.0

    /**
     * The position to remember. [unresumedSec] is the saved position the user was offered and has not taken:
     * opening a video and leaving it at once must not lose it. Near the end, the video starts over next time.
     */
    fun positionToSave(positionSec: Double, durationSec: Double, unresumedSec: Double?, offerOpen: Boolean): Double {
        val keep = unresumedSec != null && positionSec < unresumedSec && (offerOpen || positionSec < KEEP_UNRESUMED_SEC)
        return if (keep) unresumedSec!! else if (positionSec >= durationSec - 10) 0.0 else positionSec
    }
}

object TimeFormat {
    fun clock(seconds: Double): String {
        val t = if (seconds.isFinite() && seconds > 0) seconds.toLong() else 0L
        val h = t / 3600
        val m = (t % 3600) / 60
        val s = t % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }
}

/** Restores the playback state that existed before a scan (BR-01, FR-05). */
class ScanPauseTracker {
    private var resumeAfterPopup = false

    /** Called when a scan opens the popup. Returns true if the player should pause now. */
    fun onScan(pauseOnScan: Boolean, isPaused: Boolean): Boolean {
        if (!pauseOnScan) return false
        if (!isPaused) resumeAfterPopup = true
        return !isPaused
    }

    /** The user changed play state while the popup was open: do not override their choice. */
    fun onUserPlayToggle() { resumeAfterPopup = false }

    /** Called when the popup closes. Returns true if the player should resume. */
    fun onDismiss(): Boolean = resumeAfterPopup.also { resumeAfterPopup = false }
}

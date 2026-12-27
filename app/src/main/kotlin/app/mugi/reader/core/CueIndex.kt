package app.mugi.reader.core

/** One timed subtitle line, times in milliseconds of file time (before `sub-delay`). */
data class Cue(val startMs: Long, val endMs: Long, val text: String)

/**
 * Sorted cues of one subtitle track (ADR-0005). Navigation follows mpv's `sub-seek` semantics,
 * measured in OQ-03: inside a cue, "previous" is the cue before it; between cues it is the last cue
 * that started. [t] is the playback time minus `sub-delay`, in ms.
 */
class CueIndex(cues: List<Cue>) {
    val cues: List<Cue> = cues
        .filter { it.endMs > it.startMs && it.text.isNotBlank() }
        .sortedWith(compareBy({ it.startMs }, { it.endMs }))
        .fold(mutableListOf<Cue>()) { acc, c ->
            // Merge cues that share a start time (ASS often splits one line into several events).
            val last = acc.lastOrNull()
            if (last != null && last.startMs == c.startMs) {
                acc[acc.size - 1] = last.copy(endMs = maxOf(last.endMs, c.endMs), text = last.text + "\n" + c.text)
            } else acc.add(c)
            acc
        }

    val size: Int get() = cues.size

    /** Index of the last cue with start <= [t], or -1. */
    fun lastStarted(t: Long): Int {
        var lo = 0
        var hi = cues.size - 1
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (cues[mid].startMs <= t) { ans = mid; lo = mid + 1 } else hi = mid - 1
        }
        return ans
    }

    fun current(t: Long): Cue? = lastStarted(t).takeIf { it >= 0 }?.let { cues[it] }?.takeIf { t < it.endMs }

    /** `sub-seek 1`: the first cue that starts after [t]. */
    fun next(t: Long): Cue? = cues.getOrNull(lastStarted(t) + 1)

    /** `sub-seek -1`. */
    fun previous(t: Long): Cue? {
        val k = lastStarted(t)
        if (k < 0) return null
        return if (t < cues[k].endMs) cues.getOrNull(k - 1) else cues[k]
    }

    /** `sub-seek 0`: start of the current cue, or of the last one that started. */
    fun restart(t: Long): Cue? = lastStarted(t).takeIf { it >= 0 }?.let { cues[it] }

    /** Left tap (FR-06): restart after [restartAfterMs] played, else `sub-seek -1`. */
    fun back(t: Long, restartAfterMs: Long = 1000): Cue? {
        val cur = current(t)
        return if (cur != null && t - cur.startMs > restartAfterMs) cur else previous(t)
    }

    companion object {
        val Empty = CueIndex(emptyList())
        /** Where to seek so the cue is showing: just after its start, like mpv (it lands about 40 ms in). */
        const val LAND_AFTER_START_MS = 20L
    }
}

package app.mugi.reader.core

enum class Zone { Left, Middle, Right, Dead }

/** Tap-zone geometry (FR-06). Fractions of the surface width. */
data class TapZoneConfig(
    val left: Float = 0.35f,
    val right: Float = 0.35f,
    val deadBand: Float = 0.03f,
) {
    init {
        require(left in 0.1f..0.45f && right in 0.1f..0.45f) { "zone width out of range" }
        require(deadBand in 0f..0.1f) { "dead band out of range" }
    }
}

object TapZones {
    fun classify(x: Float, width: Float, cfg: TapZoneConfig = TapZoneConfig()): Zone {
        if (width <= 0f) return Zone.Dead
        val f = (x / width).coerceIn(0f, 1f)
        val leftEdge = cfg.left
        val rightEdge = 1f - cfg.right
        return when {
            f < leftEdge - cfg.deadBand -> Zone.Left
            f <= leftEdge + cfg.deadBand -> Zone.Dead
            f < rightEdge - cfg.deadBand -> Zone.Middle
            f <= rightEdge + cfg.deadBand -> Zone.Dead
            else -> Zone.Right
        }
    }
}

sealed interface PlayerIntent {
    /** Left tap: restart the current cue, or go to the previous one (FR-06, OQ-03). */
    data object CueBack : PlayerIntent
    /** Swipe right: mpv `sub-seek -1` (FR-07). */
    data object PreviousCue : PlayerIntent
    data object NextCue : PlayerIntent
    data object ToggleControls : PlayerIntent
    data class Scan(val text: String) : PlayerIntent
    data object None : PlayerIntent
}

/** Pure mapping from touch input to player intents (FR-05, FR-06, FR-07). */
object GestureInterpreter {
    const val SWIPE_MIN_DP = 48f

    fun tap(x: Float, width: Float, cfg: TapZoneConfig = TapZoneConfig(), cueLookup: String? = null): PlayerIntent {
        if (cueLookup != null) return PlayerIntent.Scan(cueLookup)
        return when (TapZones.classify(x, width, cfg)) {
            Zone.Left -> PlayerIntent.CueBack
            Zone.Right -> PlayerIntent.NextCue
            Zone.Middle -> PlayerIntent.ToggleControls
            Zone.Dead -> PlayerIntent.None
        }
    }

    /** [dx], [dy] in dp. A swipe is horizontal when it is long enough and mostly sideways. */
    fun swipe(dx: Float, dy: Float): PlayerIntent {
        if (kotlin.math.abs(dx) < SWIPE_MIN_DP) return PlayerIntent.None
        if (kotlin.math.abs(dx) < 2f * kotlin.math.abs(dy)) return PlayerIntent.None
        return if (dx < 0) PlayerIntent.NextCue else PlayerIntent.PreviousCue
    }
}

/** Decides what the left tap does, from the current cue timing (FR-06). Returns the mpv `sub-seek` argument. */
object CueBackPolicy {
    const val RESTART_AFTER_SECONDS = 1.0

    fun subSeekArg(position: Double, cueStart: Double?, cueEnd: Double?): Int {
        if (cueStart == null || cueEnd == null) return -1
        val inside = position >= cueStart && position < cueEnd
        return if (inside && position - cueStart > RESTART_AFTER_SECONDS) 0 else -1
    }
}

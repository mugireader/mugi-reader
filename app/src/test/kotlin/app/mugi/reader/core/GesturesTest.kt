package app.mugi.reader.core

import org.junit.Assert.assertEquals
import org.junit.Test

class GesturesTest {
    private val w = 1000f

    @Test fun `FR-06 taps at 10, 50 and 90 percent map to back, controls and next`() {
        assertEquals(PlayerIntent.CueBack, GestureInterpreter.tap(100f, w))
        assertEquals(PlayerIntent.ToggleControls, GestureInterpreter.tap(500f, w))
        assertEquals(PlayerIntent.NextCue, GestureInterpreter.tap(900f, w))
    }

    @Test fun `FR-06 taps inside the dead band do nothing`() {
        assertEquals(PlayerIntent.None, GestureInterpreter.tap(350f, w))
        assertEquals(PlayerIntent.None, GestureInterpreter.tap(325f, w))
        assertEquals(PlayerIntent.None, GestureInterpreter.tap(675f, w))
        assertEquals(PlayerIntent.CueBack, GestureInterpreter.tap(319f, w))
        assertEquals(PlayerIntent.ToggleControls, GestureInterpreter.tap(381f, w))
        assertEquals(PlayerIntent.NextCue, GestureInterpreter.tap(681f, w))
    }

    @Test fun `FR-06 a tap on cue text scans instead of navigating`() {
        assertEquals(PlayerIntent.Scan("食べる"), GestureInterpreter.tap(50f, w, cueLookup = "食べる"))
    }

    @Test fun `FR-06 zone widths are configurable`() {
        val cfg = TapZoneConfig(left = 0.2f, right = 0.2f, deadBand = 0f)
        assertEquals(PlayerIntent.ToggleControls, GestureInterpreter.tap(250f, w, cfg))
        assertEquals(PlayerIntent.CueBack, GestureInterpreter.tap(199f, w, cfg))
    }

    @Test fun `FR-07 swipe left goes to next cue, swipe right to previous`() {
        assertEquals(PlayerIntent.NextCue, GestureInterpreter.swipe(-120f, 10f))
        assertEquals(PlayerIntent.PreviousCue, GestureInterpreter.swipe(120f, -10f))
    }

    @Test fun `FR-07 short or diagonal swipes are ignored`() {
        assertEquals(PlayerIntent.None, GestureInterpreter.swipe(40f, 0f))
        assertEquals(PlayerIntent.None, GestureInterpreter.swipe(100f, 60f))
    }

    @Test fun `FR-06 left tap restarts the cue after 1 s, else goes to the previous cue`() {
        assertEquals(0, CueBackPolicy.subSeekArg(position = 7.5, cueStart = 6.0, cueEnd = 8.0))
        assertEquals(-1, CueBackPolicy.subSeekArg(position = 6.5, cueStart = 6.0, cueEnd = 8.0))
        assertEquals(-1, CueBackPolicy.subSeekArg(position = 9.0, cueStart = 6.0, cueEnd = 8.0))
        assertEquals(-1, CueBackPolicy.subSeekArg(position = 9.0, cueStart = null, cueEnd = null))
    }
}

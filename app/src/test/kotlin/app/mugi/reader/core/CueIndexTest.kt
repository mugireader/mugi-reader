package app.mugi.reader.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Expected values are mpv's own `sub-seek` results from OQ-03 (cues at 2-4, 6-8, 10-12 s). */
class CueIndexTest {
    private val idx = CueIndex(listOf(Cue(6000, 8000, "two"), Cue(2000, 4000, "one"), Cue(10000, 12000, "three")))

    @Test fun `FR-07 next matches sub-seek 1`() {
        assertEquals(6000L, idx.next(3000)?.startMs)
        assertEquals(10000L, idx.next(6040)?.startMs)
        assertEquals(10000L, idx.next(7920)?.startMs)
        assertNull(idx.next(11000))
        assertEquals(2000L, idx.next(0)?.startMs)
    }

    @Test fun `FR-07 previous matches sub-seek -1`() {
        assertNull(idx.previous(3000))
        assertEquals(2000L, idx.previous(5000)?.startMs)
        assertEquals(2000L, idx.previous(7000)?.startMs)
        assertEquals(6000L, idx.previous(11000)?.startMs)
        assertNull(idx.previous(1000))
    }

    @Test fun `FR-06 restart matches sub-seek 0`() {
        assertEquals(2000L, idx.restart(3000)?.startMs)
        assertEquals(2000L, idx.restart(5000)?.startMs)
        assertEquals(6000L, idx.restart(7000)?.startMs)
    }

    @Test fun `FR-06 back restarts after 1 s, else previous`() {
        assertEquals(6000L, idx.back(7500)?.startMs)
        assertEquals(2000L, idx.back(6500)?.startMs)
        assertEquals(2000L, idx.back(5000)?.startMs)
        // Just after landing on a cue, a second tap goes further back, like a Kindle page-back.
        assertEquals(2000L, idx.back(6000 + CueIndex.LAND_AFTER_START_MS)?.startMs)
    }

    @Test fun `current cue lookup`() {
        assertEquals("two", idx.current(6500)?.text)
        assertNull(idx.current(9000))
    }

    @Test fun `cues sharing a start are merged and empty cues dropped`() {
        val i = CueIndex(listOf(Cue(1000, 2000, "a"), Cue(1000, 2500, "b"), Cue(3000, 3000, "x"), Cue(4000, 5000, " ")))
        assertEquals(listOf(Cue(1000, 2500, "a\nb")), i.cues)
    }
}

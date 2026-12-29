package app.mugi.reader.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimingTest {
    @Test fun `FR-09 aligning sets the offset so the cue starts now`() {
        assertEquals(1500L, SubOffset.Zero.alignTo(cueStartSec = 10.0, nowSec = 11.5).ms)
        assertEquals(-2250L, SubOffset(300).alignTo(cueStartSec = 12.25, nowSec = 10.0).ms)
    }

    @Test fun `FR-09 nudges add up and format`() {
        val o = SubOffset.Zero.nudge(100).nudge(100).nudge(-300)
        assertEquals(-100L, o.ms)
        assertEquals("−0.100 s", o.label())
        assertEquals("+1.250 s", SubOffset(1250).label())
        assertEquals(-0.1, o.seconds, 1e-9)
    }

    @Test fun `FR-01 resume is offered only away from the ends`() {
        assertFalse(ResumePolicy.shouldOffer(3.0, 1000.0))
        assertTrue(ResumePolicy.shouldOffer(6.0, 1000.0))
        assertFalse(ResumePolicy.shouldOffer(995.0, 1000.0))
        assertFalse(ResumePolicy.shouldOffer(50.0, 0.0))
    }

    @Test fun `clock format`() {
        assertEquals("0:00", TimeFormat.clock(Double.NaN))
        assertEquals("1:05", TimeFormat.clock(65.9))
        assertEquals("1:01:01", TimeFormat.clock(3661.0))
    }

    @Test fun `BR-01 pause on scan off never touches playback`() {
        val t = ScanPauseTracker()
        assertFalse(t.onScan(pauseOnScan = false, isPaused = false))
        assertFalse(t.onDismiss())
    }

    @Test fun `BR-01 pause on scan on pauses then resumes`() {
        val t = ScanPauseTracker()
        assertTrue(t.onScan(pauseOnScan = true, isPaused = false))
        assertTrue(t.onDismiss())
        assertFalse(t.onDismiss())
    }

    @Test fun `BR-01 already paused stays paused after dismiss`() {
        val t = ScanPauseTracker()
        assertFalse(t.onScan(pauseOnScan = true, isPaused = true))
        assertFalse(t.onDismiss())
    }

    @Test fun `BR-01 a user toggle during the popup wins`() {
        val t = ScanPauseTracker()
        t.onScan(pauseOnScan = true, isPaused = false)
        t.onUserPlayToggle()
        assertFalse(t.onDismiss())
    }

    @Test fun `FR-01 the saved position stays while the resume offer is open`() {
        assertEquals(1200.0, ResumePolicy.positionToSave(5.2, 2700.0, unresumedSec = 1200.0, offerOpen = true), 0.0)
    }

    @Test fun `FR-01 an ignored offer keeps the saved position until a minute has played`() {
        assertEquals(1200.0, ResumePolicy.positionToSave(9.0, 2700.0, unresumedSec = 1200.0, offerOpen = false), 0.0)
        assertEquals(61.0, ResumePolicy.positionToSave(61.0, 2700.0, unresumedSec = 1200.0, offerOpen = false), 0.0)
    }

    @Test fun `FR-01 playing past the saved position moves it`() {
        assertEquals(30.0, ResumePolicy.positionToSave(30.0, 2700.0, unresumedSec = 20.0, offerOpen = true), 0.0)
    }

    @Test fun `FR-01 without a saved position the current one is saved, and the end starts over`() {
        assertEquals(3.0, ResumePolicy.positionToSave(3.0, 2700.0, unresumedSec = null, offerOpen = false), 0.0)
        assertEquals(0.0, ResumePolicy.positionToSave(2695.0, 2700.0, unresumedSec = 1200.0, offerOpen = true), 0.0)
    }
}

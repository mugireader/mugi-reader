package app.mugi.reader

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.toSize
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.mugi.reader.core.Profile
import app.mugi.reader.data.LookupStyle
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * End-to-end on the emulator with real libmpv and hoshidicts. Fixture cues (tools/fixtures/build_fixtures.py):
 * embedded JA 2-4 今日は学校に行く, 6-8 ご飯を食べた, 10-12 いい天気ですね; external ZH and EN at the same times.
 */
@RunWith(AndroidJUnit4::class)
class PlayerFlowTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private val assets = InstrumentationRegistry.getInstrumentation().context.assets
    private val media = File(ctx.filesDir, "test-media")
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun setUp() {
        media.deleteRecursively(); media.mkdirs()
        listOf("cues.mkv", "cues.zh.srt", "cues.en.srt").forEach { n -> assets.open(n).use { i -> File(media, n).outputStream().use { i.copyTo(it) } } }
        val app = ctx.container
        Profile.entries.forEach { p -> app.dictionaries.list(p).forEach { app.dictionaries.delete(p, it.dir) } }
        listOf("ja-test-dict.zip", "ja-test-freq.zip", "ja-test-pitch.zip").forEach { app.dictionaries.import(Profile.Japanese, assets.open(it)) }
        app.dictionaries.import(Profile.Chinese, assets.open("zh-test-dict.zip"))
        app.library.update { it.copy(videos = emptyList()) }
        runBlocking { app.settingsStore.update { it.copy(pauseOnScan = false, lastProfile = Profile.Japanese, zoneLeft = 0.35f, zoneRight = 0.35f, secondaryOnTop = false, lookupStyle = LookupStyle.Popup) } }
    }

    @After fun tearDown() { scenario?.close(); media.deleteRecursively() }

    private fun launch(at: Double, paused: Boolean) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.fromFile(File(media, "cues.mkv")), ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_SKIP_SETUP, true)
            .putExtra(MainActivity.EXTRA_FOLDER, Uri.fromFile(media).toString())
            .putExtra(MainActivity.EXTRA_START_AT, at)
            .putExtra(MainActivity.EXTRA_START_PAUSED, paused)
        scenario = ActivityScenario.launch(intent)
    }

    private fun cue(text: String) = SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("cue:$text"))
    private fun secondary(text: String) = SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("secondary:$text"))
    private fun headword(text: String) = SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("headword:$text"))
    private fun paused(p: Boolean) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "paused=$p")

    private fun waitFor(m: SemanticsMatcher, timeoutMs: Long = 8000) = compose.waitUntil(timeoutMs) {
        compose.onAllNodes(m, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    /** Controls are visible at launch while paused; tap the middle zone only if they are hidden. */
    private fun showControls() {
        if (compose.onAllNodesWithTagSafe("tracks-button").isEmpty()) tapAt(0.5f)
        compose.waitUntil(2000) { compose.onAllNodesWithTagSafe("tracks-button").isNotEmpty() }
    }

    /** Taps the gesture layer at a fraction of its width, in the upper part of the screen (away from the cue). */
    private fun tapAt(fx: Float) = compose.onNodeWithTag("gesture-layer").performTouchInput { click(Offset(width * fx, height * 0.3f)) }

    private fun swipe(leftToRight: Boolean) = compose.onNodeWithTag("gesture-layer").performTouchInput {
        val y = height * 0.35f
        val a = Offset(width * 0.3f, y); val b = Offset(width * 0.7f, y)
        swipe(if (leftToRight) a else b, if (leftToRight) b else a, 200)
    }

    /** Taps character [index] of the [chars]-long centered cue line. CJK glyphs are equal width. */
    private fun tapCueChar(index: Int, chars: Int, lines: Int = 1) {
        val bounds = compose.onNodeWithTag("cue", useUnmergedTree = true).getBoundsInRoot()
        val w = (bounds.right - bounds.left).value
        val x = bounds.left.value + w * (index + 0.5f) / chars
        val y = bounds.top.value + (bounds.bottom.value - bounds.top.value) / lines / 2
        val density = ctx.resources.displayMetrics.density
        compose.onNodeWithTag("gesture-layer").performTouchInput { click(Offset(x * density, y * density)) }
    }

    /** multi.mkv: embedded ASS (chi, 简体) and SRT (jpn) tracks, cues at 2-4.5, 6-8.5, 10-12.5 s. */
    @Test fun fr03_fr08_switching_to_an_embedded_ass_track_while_paused_shows_its_line() {
        assets.open("multi.mkv").use { i -> File(media, "multi.mkv").outputStream().use { i.copyTo(it) } }
        val intent = Intent(Intent.ACTION_VIEW, Uri.fromFile(File(media, "multi.mkv")), ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_SKIP_SETUP, true)
            .putExtra(MainActivity.EXTRA_FOLDER, Uri.fromFile(media).toString())
            .putExtra(MainActivity.EXTRA_START_AT, 7.0).putExtra(MainActivity.EXTRA_START_PAUSED, true)
        scenario = ActivityScenario.launch(intent)
        waitFor(cue("ご飯を食べた"))
        showControls()
        compose.onNodeWithTag("tracks-button").performClick()
        compose.onAllNodesWithTextSafe("简体").first().performClick()
        tapAt(0.05f)
        waitFor(cue("我们吃饭\n第二行"))
        tapCueChar(0, 4, lines = 2)
        waitFor(headword("我们"))
    }

    @Test fun fr10_second_line_on_top_sits_above_the_scanned_line_at_the_top_of_the_screen() {
        runBlocking { ctx.container.settingsStore.update { it.copy(secondaryOnTop = true) } }
        launch(at = 7.0, paused = true)
        waitFor(cue("ご飯を食べた"))
        waitFor(secondary("We eat"))
        val top = compose.onNodeWithTag("secondary-cue", useUnmergedTree = true).getBoundsInRoot()
        val bottom = compose.onNodeWithTag("cue", useUnmergedTree = true).getBoundsInRoot()
        val screen = compose.onNodeWithTag("player").getBoundsInRoot()
        assertTrue("top line at ${top.top}", top.bottom.value < screen.bottom.value / 2)
        assertTrue("scanned line at ${bottom.top}", bottom.top.value > screen.bottom.value / 2)
    }

    @Test fun fr10_a_chinese_second_line_can_be_scanned_with_the_chinese_dictionary() {
        runBlocking { ctx.container.settingsStore.update { it.copy(secondaryOnTop = true) } }
        launch(at = 7.0, paused = true)
        waitFor(cue("ご飯を食べた"))
        showControls()
        compose.onNodeWithTag("tracks-button").performClick()
        val zh = androidx.compose.ui.test.hasTestTag("track-s-ZH · SRT · ZH")
        compose.onNodeWithTag("tracks-panel").performScrollToNode(zh)
        compose.onNode(zh).performClick()
        tapAt(0.05f)
        waitFor(secondary("我们吃饭"))
        Thread.sleep(400)
        val b = compose.onNodeWithTag("secondary-cue", useUnmergedTree = true).getBoundsInRoot()
        val density = ctx.resources.displayMetrics.density
        val x = b.left.value + (b.right.value - b.left.value) * 0.5f / 4
        val y = (b.top.value + b.bottom.value) / 2
        compose.onNodeWithTag("gesture-layer").performTouchInput { click(Offset(x * density, y * density)) }
        waitFor(headword("我们"))
        // The scanned (bottom) line keeps the Japanese profile.
        compose.onNode(cue("ご飯を食べた"), useUnmergedTree = true).assertExists()
    }

    @Test fun fr05_popup_sits_by_the_word_and_does_not_move_or_cover_the_line() {
        launch(at = 7.0, paused = true)
        waitFor(cue("ご飯を食べた"))
        Thread.sleep(500)
        val before = compose.onNodeWithTag("cue", useUnmergedTree = true).getBoundsInRoot()
        tapCueChar(3, 6)
        waitFor(headword("食べる"))
        compose.waitForIdle()
        val after = compose.onNodeWithTag("cue", useUnmergedTree = true).getBoundsInRoot()
        val popup = compose.onNodeWithTag("word-popup").getBoundsInRoot()
        assertEquals("the line must not move", before, after)
        assertTrue("popup ${popup} must not overlap the line ${after}", popup.bottom <= after.top || popup.top >= after.bottom)
        val charX = before.left + (before.right - before.left) * (3.5f / 6)
        assertTrue("popup is horizontally on the word", charX >= popup.left && charX <= popup.right)
        compose.onAllNodesWithTagSafe("lookup-panel").let { assertTrue(it.isEmpty()) }
    }

    @Test fun fr05_side_panel_style_is_still_available() {
        runBlocking { ctx.container.settingsStore.update { it.copy(lookupStyle = LookupStyle.Panel) } }
        launch(at = 7.0, paused = true)
        waitFor(cue("ご飯を食べた"))
        Thread.sleep(500)
        tapCueChar(3, 6)
        waitFor(headword("食べる"))
        compose.onNodeWithTag("lookup-panel").assertExists()
        assertTrue(compose.onAllNodesWithTagSafe("word-popup").isEmpty())
    }

    @Test fun fr03_fr09_picked_tracks_and_their_offsets_are_remembered_per_video() {
        launch(at = 7.0, paused = true)
        waitFor(cue("ご飯を食べた"))
        showControls()
        // Pick Chinese as the scanned line and Off as the second line.
        compose.onNodeWithTag("tracks-button").performClick()
        compose.onNode(androidx.compose.ui.test.hasTestTag("track-p-ZH · SRT · ZH")).performClick()
        val offSecond = androidx.compose.ui.test.hasTestTag("track-s-off")
        compose.onNodeWithTag("tracks-panel").performScrollToNode(offSecond)
        compose.onNode(offSecond).performClick()
        tapAt(0.05f)
        waitFor(cue("我们吃饭"))
        // +200 ms for the Chinese track.
        showControls()
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Subtitle timing"))).performClick()
        compose.onNodeWithTag("nudge-plus").performClick()
        compose.onNodeWithTag("nudge-plus").performClick()
        compose.waitUntil(2000) { compose.onAllNodesWithTextSafe("+0.200 s").isNotEmpty() }
        scenario?.close(); scenario = null

        // Reopen: Chinese is still the scanned line, no second line, and its offset is back.
        launch(at = 7.0, paused = true)
        waitFor(cue("我们吃饭"))
        Thread.sleep(800)
        assertTrue("second line should stay off", compose.onAllNodesWithTagSafe("secondary-cue").isEmpty())
        showControls()
        compose.waitUntil(3000) { compose.onAllNodesWithTextSafe("+0.200 s").isNotEmpty() }
        // Switching to the Japanese track uses that track's own offset (none).
        compose.onNodeWithTag("tracks-button").performClick()
        compose.onNodeWithTag("track-p-JPN").performClick()
        tapAt(0.05f)
        waitFor(cue("ご飯を食べた"))
        assertTrue(compose.onAllNodesWithTextSafe("+0.200 s").isNotEmpty().not())
    }

    @Test fun fr06_middle_tap_toggles_controls() {
        launch(at = 3.0, paused = true)
        waitFor(cue("今日は学校に行く"))
        compose.waitUntil(3000) { compose.onAllNodesWithTagSafe("play-pause").isNotEmpty() }
        tapAt(0.5f)
        compose.waitUntil(3000) { compose.onAllNodesWithTagSafe("play-pause").isEmpty() }
        tapAt(0.5f)
        compose.waitUntil(3000) { compose.onAllNodesWithTagSafe("play-pause").isNotEmpty() }
    }

    @Test fun fr01_closing_saves_the_position_and_reopening_offers_resume() {
        // The fixture is 20 s long; ResumePolicy only offers positions between 5 s and duration - 10 s.
        launch(at = 7.0, paused = true)
        waitFor(cue("ご飯を食べた"))
        Thread.sleep(800)
        scenario?.close(); scenario = null
        val rec = ctx.container.library.record(Uri.fromFile(File(media, "cues.mkv")).toString())
        assertEquals(7.0, rec!!.positionSec, 0.5)
        assertEquals(20.0, rec.durationSec, 0.5)
        val intent = Intent(Intent.ACTION_VIEW, Uri.fromFile(File(media, "cues.mkv")), ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_SKIP_SETUP, true)
            .putExtra(MainActivity.EXTRA_FOLDER, Uri.fromFile(media).toString())
            .putExtra(MainActivity.EXTRA_START_PAUSED, true)
        scenario = ActivityScenario.launch(intent)
        compose.waitUntil(8000) { compose.onAllNodesWithTagSafe("resume").isNotEmpty() }
        compose.onAllNodes(androidx.compose.ui.test.hasText("Resume"), true)[0].performClick()
        waitFor(cue("ご飯を食べた"))
    }

    @Test fun fr06_fr07_tap_zones_and_swipes_move_between_cues() {
        launch(at = 3.0, paused = true)
        waitFor(cue("今日は学校に行く"))
        // Embedded track index must be ready before navigation uses it (ADR-0005).
        compose.waitUntil(8000) { compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("cue:今日は学校に行く")), true).fetchSemanticsNodes().isNotEmpty() }
        Thread.sleep(500)
        tapAt(0.9f); waitFor(cue("ご飯を食べた"))
        tapAt(0.9f); waitFor(cue("いい天気ですね"))
        tapAt(0.1f); waitFor(cue("ご飯を食べた"))           // just landed: left tap goes back a line
        swipe(leftToRight = true); waitFor(cue("今日は学校に行く"))  // swipe right = previous (sub-seek -1)
        swipe(leftToRight = false); waitFor(cue("ご飯を食べた"))     // swipe left = next (sub-seek 1)
        tapAt(0.34f); Thread.sleep(600)                    // dead band: nothing happens
        compose.onNode(cue("ご飯を食べた"), useUnmergedTree = true).assertExists()
        compose.onNode(paused(true)).assertExists()
    }

    @Test fun fr03_fr10_external_english_is_the_second_line() {
        launch(at = 7.0, paused = true)
        waitFor(cue("ご飯を食べた"))
        waitFor(secondary("We eat"))
    }

    @Test fun fr05_tap_on_a_character_scans_from_it() {
        launch(at = 7.0, paused = true)
        waitFor(cue("ご飯を食べた"))
        Thread.sleep(500)
        tapCueChar(3, 6)                                   // 食
        waitFor(headword("食べる"))
        compose.onNodeWithTag("word-popup").assertExists()
        tapAt(0.1f)                                        // a tap outside closes the popup, it does not navigate
        compose.waitUntil(3000) { compose.onAllNodesWithTagSafe("word-popup").isEmpty() }
        compose.onNode(cue("ご飯を食べた"), useUnmergedTree = true).assertExists()
    }

    @Test fun br01_pause_on_scan_pauses_and_dismiss_resumes() {
        runBlocking { ctx.container.settingsStore.update { it.copy(pauseOnScan = true) } }
        launch(at = 6.2, paused = false)
        waitFor(cue("ご飯を食べた"))
        tapCueChar(3, 6)
        waitFor(paused(true), 3000)
        waitFor(headword("食べる"))
        compose.onNodeWithTag("gesture-layer").performTouchInput { click(Offset(width * 0.1f, height * 0.3f)) }
        waitFor(paused(false), 3000)
    }

    @Test fun br01_without_pause_on_scan_playback_continues() {
        launch(at = 6.2, paused = false)
        waitFor(cue("ご飯を食べた"))
        tapCueChar(3, 6)
        waitFor(headword("食べる"))
        compose.onNode(paused(false)).assertExists()
    }

    @Test fun fr08_switching_to_the_chinese_track_switches_the_dictionary() {
        launch(at = 7.0, paused = true)
        waitFor(cue("ご飯を食べた"))
        showControls()
        compose.onNodeWithTag("tracks-button").performClick()
        compose.onNodeWithTag("tracks-panel").assertExists()
        compose.onAllNodesWithTextSafe("ZH · SRT").first().performClick()
        compose.onNodeWithTag("tracks-panel").performTouchInput { } // keep panel; close with a tap on the scrim
        tapAt(0.05f)
        waitFor(cue("我们吃饭"))
        Thread.sleep(400)
        tapCueChar(0, 4)
        waitFor(headword("我们"))
        assertEquals(Profile.Chinese, ctx.container.settings.value.lastProfile)
    }

    @Test fun fr09_offset_nudges_and_persists() {
        launch(at = 7.0, paused = true)
        waitFor(cue("ご飯を食べた"))
        showControls()
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Subtitle timing"))).performClick()
        compose.onNodeWithTag("nudge-plus").performClick()
        compose.onNodeWithTag("nudge-plus").performClick()
        compose.onNodeWithTag("nudge-minus").performClick()
        compose.waitUntil(2000) { compose.onAllNodesWithTextSafe("+0.100 s").isNotEmpty() }
        val rec = ctx.container.library.record(Uri.fromFile(File(media, "cues.mkv")).toString())
        assertEquals(100L, rec?.offsetMs)
    }

    private fun androidx.compose.ui.test.junit4.ComposeTestRule.onAllNodesWithTagSafe(tag: String) =
        onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.TestTag, tag), true).fetchSemanticsNodes()

    private fun androidx.compose.ui.test.junit4.ComposeTestRule.onAllNodesWithTextSafe(text: String) =
        onAllNodes(androidx.compose.ui.test.hasText(text, substring = true), true).let { col ->
            object {
                fun isNotEmpty() = col.fetchSemanticsNodes().isNotEmpty()
                fun first() = col[0]
            }
        }
}

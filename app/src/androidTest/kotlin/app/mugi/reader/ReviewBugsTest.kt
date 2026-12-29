package app.mugi.reader

import android.app.Activity
import android.app.Instrumentation
import android.content.ClipData
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.system.Os
import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.mugi.reader.core.Profile
import app.mugi.reader.data.LookupStyle
import app.mugi.reader.data.VideoRecord
import `is`.xyz.mpv.MPVLib
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Bugs from docs/reviews/2026-12-29-senior-review.md that need a real device, libmpv or the system picker. */
@RunWith(AndroidJUnit4::class)
class ReviewBugsTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val ctx = instrumentation.targetContext
    private val assets = instrumentation.context.assets
    private val media = File(ctx.filesDir, "review-media")
    private var scenario: ActivityScenario<MainActivity>? = null
    private var monitor: Instrumentation.ActivityMonitor? = null
    private var inserted: Uri? = null

    @Before fun setUp() {
        media.deleteRecursively(); media.mkdirs()
        listOf("cues.mkv", "cues.zh.srt", "plain.mp4").forEach { copyAsset(it, File(media, it)) }
        clearDictionaries()
        ctx.container.library.update { it.copy(videos = emptyList()) }
        runBlocking { ctx.container.settingsStore.update { it.copy(pauseOnScan = false, lastProfile = Profile.Japanese, zoneLeft = 0.35f, zoneRight = 0.35f, lookupStyle = LookupStyle.Popup) } }
    }

    @After fun tearDown() {
        scenario?.close()
        monitor?.let(instrumentation::removeMonitor)
        inserted?.let { ctx.contentResolver.delete(it, null, null) }
        clearDictionaries()
        media.deleteRecursively()
    }

    private fun clearDictionaries() = ctx.container.dictionaries.let { d -> Profile.entries.forEach { p -> d.list(p).forEach { d.delete(p, it.dir) } } }

    private fun copyAsset(name: String, to: File) = assets.open(name).use { i -> to.outputStream().use { i.copyTo(it) } }

    private fun launch(uri: Uri, at: Double? = null, paused: Boolean = true) {
        val intent = Intent(Intent.ACTION_VIEW, uri, ctx, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_SKIP_SETUP, true)
            .putExtra(MainActivity.EXTRA_FOLDER, Uri.fromFile(media).toString())
            .putExtra(MainActivity.EXTRA_START_PAUSED, paused)
        if (at != null) intent.putExtra(MainActivity.EXTRA_START_AT, at)
        scenario = ActivityScenario.launch(intent)
    }

    private fun uriOf(name: String) = Uri.fromFile(File(media, name))
    private fun cue(text: String) = hasContentDescription("cue:$text")
    private fun shown(m: SemanticsMatcher) = compose.onAllNodes(m, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun waitFor(m: SemanticsMatcher, timeoutMs: Long = 8000) = compose.waitUntil(timeoutMs) { shown(m) }
    private fun tapAt(fx: Float) = compose.onNodeWithTag("gesture-layer").performTouchInput { click(Offset(width * fx, height * 0.3f)) }
    private fun position() = MPVLib.getPropertyDouble("time-pos") ?: -1.0

    /** Answers the next system picker with [result] instead of opening it. */
    private fun answerPicker(result: Intent) {
        monitor = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? =
                if (intent.action == Intent.ACTION_OPEN_DOCUMENT) Instrumentation.ActivityResult(Activity.RESULT_OK, result) else null
        }.also(instrumentation::addMonitor)
    }

    @Test fun b01_leaving_at_once_keeps_the_saved_position_and_the_offer() {
        val uri = uriOf("cues.mkv")
        ctx.container.library.upsert(uri.toString()) { it.copy(name = "cues.mkv", positionSec = 7.0, durationSec = 20.0) }
        launch(uri)
        waitFor(hasTestTag("resume"))
        scenario?.close(); scenario = null
        assertEquals(7.0, ctx.container.library.record(uri.toString())!!.positionSec, 0.01)
        launch(uri)
        waitFor(hasTestTag("resume"))
    }

    @Test fun b03_a_file_mpv_cannot_open_shows_the_error_and_goes_back() {
        File(media, "broken.mkv").writeText("this is not a video")
        launch(uriOf("broken.mkv"))
        waitFor(hasText("Can't play this file"), 5000)
        compose.onNodeWithText("Go back").performClick()
        compose.waitUntil(5000) { !shown(hasTestTag("player")) }
    }

    @Test fun b05_an_unreadable_subtitle_file_tells_the_user_and_keeps_playing() {
        launch(uriOf("cues.mkv"), at = 7.0)
        waitFor(cue("ご飯を食べた"))
        answerPicker(Intent().setData(Uri.parse("content://app.mugi.reader.missing/gone.srt")))
        if (!shown(hasTestTag("tracks-button"))) tapAt(0.5f)
        compose.onNodeWithTag("tracks-button").performClick()
        val add = hasText("Load subtitle file", substring = true)
        compose.onNodeWithTag("tracks-panel").performScrollToNode(add)
        compose.onNode(add).performClick()
        waitFor(hasText("Could not read that subtitle file"), 5000)
        assertTrue(shown(cue("ご飯を食べた")))
    }

    /** `fd://` leaves the descriptor open after mpv is done with it. */
    @Test fun b06_closing_a_content_uri_video_closes_its_descriptor() {
        val name = "mugi-fd-${System.nanoTime()}.mkv"
        val uri = ctx.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/x-matroska")
        })!!.also { inserted = it }
        ctx.contentResolver.openOutputStream(uri)!!.use { o -> assets.open("cues.mkv").use { it.copyTo(o) } }
        fun open() = File("/proc/self/fd").listFiles().orEmpty().count { f -> runCatching { Os.readlink(f.path) }.getOrDefault("").endsWith(name) }
        repeat(2) {
            launch(uri, at = 7.0)
            waitFor(cue("ご飯を食べた"))
            assertTrue("the test must see mpv's descriptor", open() > 0)
            scenario?.close(); scenario = null
            compose.waitUntil(5000) { open() == 0 }
        }
    }

    @Test fun b09_the_profile_chip_follows_the_track_again_after_going_back() {
        launch(uriOf("cues.mkv"), at = 7.0)
        waitFor(cue("ご飯を食べた"))
        if (!shown(hasTestTag("tracks-button"))) tapAt(0.5f)
        compose.onNodeWithTag("profile-chip").performClick()
        compose.waitUntil(3000) { ctx.container.settings.value.lastProfile == Profile.Chinese }
        compose.onNodeWithTag("profile-chip").performClick()
        compose.waitUntil(3000) { ctx.container.settings.value.lastProfile == Profile.Japanese }
        compose.onNodeWithTag("tracks-button").performClick()
        compose.onNode(hasTestTag("track-p-ZH · SRT · ZH")).performClick()
        compose.waitUntil(3000) { ctx.container.settings.value.lastProfile == Profile.Chinese }
    }

    /** The first file is a pipe, so the import waits until the test has switched the tab. */
    @Test fun b11_switching_the_tab_during_an_import_keeps_the_profile_and_the_failure() {
        val slow = File(media, "slow.zip"); Os.mkfifo(slow.path, 384) // 0600
        File(media, "bad.zip").writeText("not a zip")
        copyAsset("ja-test-freq.zip", File(media, "freq.zip"))
        val clip = ClipData.newRawUri("", Uri.fromFile(slow))
        listOf("bad.zip", "freq.zip").forEach { clip.addItem(ClipData.Item(uriOf(it))) }
        answerPicker(Intent().apply { clipData = clip })
        scenario = ActivityScenario.launch(Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_SKIP_SETUP, true))
        compose.onNode(hasContentDescription("Dictionaries")).performClick()
        waitFor(hasTestTag("import"))
        compose.onNodeWithTag("import").performClick()
        waitFor(hasText("Importing slow.zip"))
        compose.onNodeWithText(Profile.Chinese.label).performClick()
        copyAsset("ja-test-dict.zip", slow)
        waitFor(hasTestTag("import-message") and hasText("Imported", substring = true), 15000)
        assertEquals(listOf("MugiTest JA", "MugiTest Freq"), ctx.container.dictionaries.list(Profile.Japanese).map { it.title })
        assertEquals(emptyList<String>(), ctx.container.dictionaries.list(Profile.Chinese).map { it.title })
        assertTrue("the failed file stays in the message", shown(hasTestTag("import-message") and hasText("bad.zip", substring = true)))
    }

    /** MP4 text is never indexed, so the left tap depends on mpv's own cue times (FR-06). */
    @Test fun b13_left_tap_restarts_the_line_without_an_index() {
        launch(uriOf("plain.mp4"), at = 7.5)
        waitFor(cue("ご飯を食べた"))
        logCueTimes()
        tapAt(0.1f)
        compose.waitUntil(5000) { position() in 5.9..6.5 }
        waitFor(cue("ご飯を食べた"))
    }

    /** With the subtitles 0.5 s early the line shows from 5.5 s: 6.8 s is 1.3 s into it. */
    @Test fun b13_the_restart_rule_counts_the_subtitle_offset() {
        ctx.container.library.upsert(uriOf("plain.mp4").toString()) { r: VideoRecord -> r.copy(name = "plain.mp4", offsetMs = -500) }
        launch(uriOf("plain.mp4"), at = 6.8)
        waitFor(cue("ご飯を食べた"))
        logCueTimes()
        tapAt(0.1f)
        compose.waitUntil(5000) { position() in 5.4..6.0 }
        waitFor(cue("ご飯を食べた"))
    }

    private fun logCueTimes() {
        Log.i("MugiTest", "pos=${position()} delay=${MPVLib.getPropertyDouble("sub-delay")} start=${MPVLib.getPropertyDouble("sub-start")} end=${MPVLib.getPropertyDouble("sub-end")}")
    }
}

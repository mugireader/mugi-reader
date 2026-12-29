package app.mugi.reader

import android.content.Intent
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import `is`.xyz.mpv.MPVLib
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Spec 005 FR-01: what pauses playback, and what may resume it. */
@RunWith(AndroidJUnit4::class)
class InterruptionsTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val ctx = instrumentation.targetContext
    private val media = File(ctx.filesDir, "interruption-media")
    private val video = File(media, "cues.mkv")
    private val audio = ctx.getSystemService(AudioManager::class.java)
    private var other: AudioFocusRequest? = null
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before fun setUp() {
        media.deleteRecursively(); media.mkdirs()
        instrumentation.context.assets.open("cues.mkv").use { i -> video.outputStream().use { i.copyTo(it) } }
        ctx.container.library.update { it.copy(videos = emptyList()) }
        scenario = ActivityScenario.launch(Intent(Intent.ACTION_VIEW, Uri.fromFile(video), ctx, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_SKIP_SETUP, true).putExtra(MainActivity.EXTRA_START_AT, 2.0))
    }

    @After fun tearDown() { other?.let(audio::abandonAudioFocusRequest); scenario.close(); media.deleteRecursively() }

    private fun shown(paused: Boolean) = compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "paused=$paused")).fetchSemanticsNodes().isNotEmpty()
    private fun waitPaused(paused: Boolean) = compose.waitUntil(8000) { shown(paused) }
    private fun mpvPaused() = MPVLib.getPropertyBoolean("pause") == true

    private fun takeFocus(gain: Int) {
        other = AudioFocusRequest.Builder(gain).setOnAudioFocusChangeListener { }.build()
        assertEquals(AudioManager.AUDIOFOCUS_REQUEST_GRANTED, audio.requestAudioFocus(other!!))
    }

    @Test fun fr01_leaving_the_app_pauses_saves_and_does_not_resume() {
        waitPaused(false)
        Thread.sleep(1000)
        scenario.moveToState(Lifecycle.State.CREATED)
        assertTrue(mpvPaused())
        assertTrue(ctx.container.library.record(Uri.fromFile(video).toString())!!.positionSec > 2.0)
        scenario.moveToState(Lifecycle.State.RESUMED)
        Thread.sleep(700)
        assertTrue(mpvPaused())
    }

    @Test fun fr01_leaving_while_the_video_loads_keeps_it_paused() {
        scenario.moveToState(Lifecycle.State.CREATED)
        Thread.sleep(500)
        scenario.moveToState(Lifecycle.State.RESUMED)
        Thread.sleep(2500)
        assertTrue(mpvPaused())
    }

    @Test fun fr01_another_player_pauses_for_good() {
        waitPaused(false)
        takeFocus(AudioManager.AUDIOFOCUS_GAIN)
        waitPaused(true)
        audio.abandonAudioFocusRequest(other!!)
        Thread.sleep(700)
        assertTrue(mpvPaused())
    }

    @Test fun fr01_a_short_interruption_resumes_when_it_ends() {
        waitPaused(false)
        takeFocus(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        waitPaused(true)
        audio.abandonAudioFocusRequest(other!!)
        waitPaused(false)
    }

    /** Only the system may send this broadcast, so the test needs an emulator image with `su`. */
    @Test fun fr01_unplugging_headphones_pauses() {
        waitPaused(false)
        val out = instrumentation.uiAutomation.executeShellCommand("su root am broadcast -a android.media.AUDIO_BECOMING_NOISY")
            .let { ParcelFileDescriptor.AutoCloseInputStream(it).use { s -> s.readBytes().decodeToString() } }
        assumeTrue("no root on this device: $out", "Broadcast completed" in out)
        waitPaused(true)
    }
}

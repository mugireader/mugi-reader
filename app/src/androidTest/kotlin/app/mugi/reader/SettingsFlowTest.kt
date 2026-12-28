package app.mugi.reader

import android.content.Intent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.mugi.reader.core.DictStyle
import app.mugi.reader.core.TonePalette
import app.mugi.reader.data.Settings
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Spec 002 settings: dictionary style, tone palette, OLED black, hanzi tones. */
@RunWith(AndroidJUnit4::class)
class SettingsFlowTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun setUp() {
        runBlocking { ctx.container.settingsStore.update { Settings() } }
        scenario = ActivityScenario.launch(Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_SKIP_SETUP, true))
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("settings") > 0 }
    }

    @After fun tearDown() { scenario?.close(); runBlocking { ctx.container.settingsStore.update { Settings() } } }

    private fun androidx.compose.ui.test.junit4.ComposeTestRule.onAllNodesWithTagCount(tag: String) =
        onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().size

    private fun settings() = ctx.container.settings.value

    private fun waitFor(cond: () -> Boolean) = compose.waitUntil(5_000) { cond() }

    @Test fun fr01_defaults_are_compact_standard_and_not_oled() {
        val s = settings()
        assertEquals(DictStyle.Compact, s.dictStyle)
        assertEquals(TonePalette.Standard, s.tonePalette)
        assertFalse(s.oled); assertFalse(s.hanziTones)
        assertEquals("#141414", s.popupOptions.background)
    }

    @Test fun fr01_card_style_is_selectable_and_persists() {
        compose.onNodeWithTag("segment-Card").performScrollTo().performClick()
        waitFor { settings().dictStyle == DictStyle.Card }
        compose.onNodeWithTag("segment-Compact").performScrollTo().performClick()
        waitFor { settings().dictStyle == DictStyle.Compact }
    }

    @Test fun fr03_pleco_palette_is_selectable() {
        compose.onNodeWithTag("segment-Pleco").performScrollTo().performClick()
        waitFor { settings().tonePalette == TonePalette.Pleco }
        assertEquals("#7a8cff", settings().popupOptions.palette.color(3))
    }

    @Test fun fr08_oled_switch_turns_the_popup_background_black() {
        compose.onNodeWithTag("row-oled").performScrollTo().performClick()
        waitFor { settings().oled }
        assertEquals("#000000", settings().popupOptions.background)
        compose.onNodeWithTag("row-oled").performClick()
        waitFor { !settings().oled }
    }

    @Test fun fr05_hanzi_tone_switch() {
        compose.onNodeWithTag("row-hanzi-tones").performScrollTo().performClick()
        waitFor { settings().hanziTones }
        assertTrue(settings().popupOptions.hanziTones)
    }
}

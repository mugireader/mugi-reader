package app.mugi.reader

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.mugi.reader.core.EntryGrouping
import app.mugi.reader.core.Glossary
import app.mugi.reader.core.PopupHtml
import app.mugi.reader.core.PopupOptions
import app.mugi.reader.core.Profile
import app.mugi.reader.dict.DictionaryManager
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The real shipped dictionaries (tools/bundle/fetch_dictionaries.py, pinned by hash), imported with hoshidicts
 * on the device. Skipped in a clean clone without app/bundled/.
 */
@RunWith(AndroidJUnit4::class)
class BundledDictionaryTest {
    companion object {
        private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        private val root = File(ctx.cacheDir, "bundled-dict-test")
        private var dm: DictionaryManager? = null

        @BeforeClass @JvmStatic fun importOnce() {
            val bundled = ctx.container.bundled.dictionaryAssets()
            if (bundled.isEmpty()) return
            root.deleteRecursively()
            dm = DictionaryManager(root).also { m -> bundled.forEach { (p, path) -> ctx.assets.open(path).use { m.import(p, it) } } }
        }

        @AfterClass @JvmStatic fun cleanUp() { dm?.close(); root.deleteRecursively() }
    }

    private fun manager(): DictionaryManager { assumeTrue("no bundled dictionaries in this build", dm != null); return dm!! }

    @Test fun fr08_ships_jitendex_and_cc_cedict() {
        val m = manager()
        assertTrue(m.list(Profile.Japanese).map { it.title }.toString(), m.list(Profile.Japanese).any { it.title.startsWith("Jitendex") && it.terms > 100_000 })
        assertTrue(m.list(Profile.Chinese).map { it.title }.toString(), m.list(Profile.Chinese).any { it.title.startsWith("CC-CEDICT") && it.terms > 100_000 })
    }

    @Test fun fr05_jitendex_deinflects_a_line_from_the_japanese_sample() {
        // From the Brush Up Life sample: 「そろそろ行く？」 and 「めっちゃ進化してんじゃん」.
        val m = manager()
        val iku = m.lookup(Profile.Japanese, "行く？").first()
        assertEquals("行く", iku.expression)
        val shinka = m.lookup(Profile.Japanese, "進化してんじゃん").first()
        assertEquals("進化", shinka.expression)
        val html = PopupHtml.document(EntryGrouping.group(m.lookup(Profile.Japanese, "食べた")), m.styles(Profile.Japanese), Profile.Japanese)
        assertTrue(html.contains("食べる"))
        assertTrue("jitendex glossary should render its English", Regex("(?i)\\beat\\b").containsMatchIn(html))
        assertTrue(!html.contains("<script"))
    }

    @Test fun fr05_cc_cedict_reads_a_line_from_the_chinese_sample() {
        // From The Bad Kids sample: 「王老师」 and 「真的是不好意思」.
        val m = manager()
        val teacher = m.lookup(Profile.Chinese, "老师").first()
        assertEquals("老师", teacher.expression)
        assertTrue(teacher.reading, teacher.reading.contains("lǎo"))
        val sorry = m.lookup(Profile.Chinese, "不好意思").first()
        assertEquals("不好意思", sorry.expression)
        assertTrue(Glossary.toHtml(sorry.glossaries.first().glossary).isNotBlank())
    }

    private fun compact(profile: Profile, query: String, options: PopupOptions = PopupOptions()): String {
        val m = manager()
        return PopupHtml.document(EntryGrouping.group(m.lookup(profile, query)), m.styles(profile), profile, options = options)
    }

    @Test fun fr02_fr04_cc_cedict_xiangxi_has_tone_colors_and_traditional_form() {
        val html = compact(Profile.Chinese, "详细")
        assertTrue(html, html.contains("""<span class="t2">xiáng</span><span class="t4">xì</span>"""))
        assertTrue(html, html.contains("""<span class="hz">详细</span> <span class="hz trad">詳細</span>"""))
        assertTrue(html, html.contains("""<div class="gl">detailed ◆ in detail ◆ minute</div>"""))
    }

    @Test fun fr02_cc_cedict_shenme_has_a_neutral_syllable() {
        val html = compact(Profile.Chinese, "什么")
        assertTrue(html, html.contains("""<span class="t2">shén</span><span class="t5">me</span>"""))
    }

    @Test fun fr04_cc_cedict_women_shows_both_forms_and_chi_shows_one() {
        assertTrue(compact(Profile.Chinese, "我们").contains("""<span class="hz">我们</span> <span class="hz trad">我們</span>"""))
        val chi = compact(Profile.Chinese, "吃")
        assertTrue(chi, chi.contains("""<span class="hz">吃</span> <span class="py">"""))
        assertFalse(chi, chi.contains("hz trad"))
    }

    @Test fun fr05_hanzi_tone_colors_from_the_real_reading() {
        val html = compact(Profile.Chinese, "详细", PopupOptions(hanziTones = true))
        assertTrue(html, html.contains("""<span class="hz"><span class="t2">详</span><span class="t4">细</span></span>"""))
    }

    @Test fun fr06_fr07_jitendex_taberu_is_one_gloss_line_with_furigana_and_no_examples() {
        val html = compact(Profile.Japanese, "食べる")
        assertTrue(html, html.contains("<ruby>食べる<rt>たべる</rt></ruby>"))
        val gl = Regex("""<div class="gl">(.*?)</div>""").find(html)!!.groupValues[1]
        assertTrue(gl, gl.startsWith("to eat ◆ "))
        assertTrue(gl, gl.split(" ◆ ").size <= 7)
        assertFalse(html, html.contains("You should eat more fruit"))
        assertFalse(html, Regex("""class="t[1-5]"""").containsMatchIn(html))
    }
}

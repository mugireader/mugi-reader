package app.mugi.reader

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.mugi.reader.core.EntryGrouping
import app.mugi.reader.core.Glossary
import app.mugi.reader.core.PopupHtml
import app.mugi.reader.core.Profile
import app.mugi.reader.dict.DictionaryManager
import org.junit.AfterClass
import org.junit.Assert.assertEquals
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
}

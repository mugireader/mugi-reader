package app.mugi.reader

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.mugi.reader.core.Profile
import app.mugi.reader.dict.DictionaryImportException
import app.mugi.reader.dict.DictionaryManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Real hoshidicts on the device, with fixture dictionaries from tools/fixtures (FR-05, FR-08). */
@RunWith(AndroidJUnit4::class)
class DictionaryInstrumentedTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private val assets = InstrumentationRegistry.getInstrumentation().context.assets
    private lateinit var root: File
    private lateinit var dm: DictionaryManager

    @Before fun setUp() {
        root = File(ctx.cacheDir, "dict-test-${System.nanoTime()}")
        dm = DictionaryManager(root)
        listOf("ja-test-dict.zip", "ja-test-freq.zip", "ja-test-pitch.zip").forEach { dm.import(Profile.Japanese, assets.open(it)) }
        dm.import(Profile.Chinese, assets.open("zh-test-dict.zip"))
    }

    @After fun tearDown() { dm.close(); root.deleteRecursively() }

    @Test fun fr08_import_records_titles_and_kinds() {
        val ja = dm.list(Profile.Japanese)
        assertEquals(listOf("MugiTest JA", "MugiTest Freq", "MugiTest Pitch"), ja.map { it.title })
        assertEquals(6L, ja[0].terms)
        assertTrue(ja[1].freqs > 0)
        assertTrue(ja[2].pitches > 0)
        assertEquals(listOf("MugiTest ZH"), dm.list(Profile.Chinese).map { it.title })
    }

    @Test fun fr05_japanese_lookup_deinflects_with_frequency_and_pitch() {
        // "食べたい" would match the たい form; punctuation ends the match at the past tense.
        val r = dm.lookup(Profile.Japanese, "食べた。")
        val first = r.first()
        assertEquals("食べる", first.expression)
        assertEquals("たべる", first.reading)
        assertEquals("食べた", first.matched)
        assertTrue(first.glossaries.first().glossary, first.glossaries.first().glossary.contains("to eat"))
        assertEquals(listOf("1234"), first.frequencies.single().values)
        assertEquals(listOf(2), first.pitches.single().positions)
        assertTrue("trace: ${first.deinflection}", first.deinflection.isNotEmpty())
    }

    @Test fun fr05_desiderative_form_matches_the_longer_inflection() {
        val first = dm.lookup(Profile.Japanese, "食べたい天気").first()
        assertEquals("食べる", first.expression)
        assertEquals("食べたい", first.matched)
    }

    @Test fun fr05_longest_match_wins() {
        assertEquals("学校", dm.lookup(Profile.Japanese, "学校に行く").first().expression)
        assertEquals("行く", dm.lookup(Profile.Japanese, "行く").first().expression)
    }

    @Test fun fr05_fr08_chinese_profile_uses_chinese_dictionaries() {
        assertEquals("我们", dm.lookup(Profile.Chinese, "我们走吧").first().expression)
        assertEquals("吃饭", dm.lookup(Profile.Chinese, "吃饭了").first().expression)
        assertEquals("chī fàn", dm.lookup(Profile.Chinese, "吃饭了").first().reading)
        assertTrue(dm.lookup(Profile.Japanese, "我们").none { it.expression == "我们" })
    }

    @Test fun fr08_disabled_dictionary_is_not_queried() {
        dm.setEnabled(Profile.Japanese, dm.list(Profile.Japanese)[0].dir, false)
        assertTrue(dm.lookup(Profile.Japanese, "学校").isEmpty())
    }

    @Test fun fr08_reimport_replaces_and_invalid_zip_fails() {
        dm.import(Profile.Chinese, assets.open("zh-test-dict.zip"))
        assertEquals(1, dm.list(Profile.Chinese).size)
        val thrown = runCatching { dm.import(Profile.Chinese, "not a zip".byteInputStream()) }.exceptionOrNull()
        assertTrue("got $thrown", thrown is DictionaryImportException)
        assertEquals(1, dm.list(Profile.Chinese).size)
    }
}

package app.mugi.reader.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PopupHtmlTest {
    private val entry = DictEntry(
        matched = "食べた", expression = "食べる", reading = "たべる",
        glossaries = listOf(GlossaryBlock("JMdict", """["to eat"]""", "v1", "")),
        frequencies = listOf(FrequencyBlock("JPDB", listOf("1234"))),
        pitches = listOf(PitchBlock("NHK", listOf(2))),
        deinflection = listOf("past"),
    )

    @Test fun `FR-05 Japanese card has ruby headword, frequency, pitch and glossary`() {
        val html = PopupHtml.card(entry, Profile.Japanese)
        assertTrue(html, html.contains("<ruby>食べる<rt>たべる</rt></ruby>"))
        assertTrue(html, html.contains("<b>JPDB</b>1234"))
        assertTrue(html, html.contains("title=\"nakadaka\""))
        assertTrue(html, html.contains("<span class=\"chip infl\">past</span>"))
        assertTrue(html, html.contains("<span class=\"tag\">v1</span>"))
        assertTrue(html, html.contains(">to eat<"))
    }

    @Test fun `FR-05 Chinese card shows reading under the headword and no pitch`() {
        val zh = entry.copy(expression = "吃", reading = "chī", pitches = listOf(PitchBlock("X", listOf(1))))
        val html = PopupHtml.card(zh, Profile.Chinese)
        assertTrue(html, html.contains("<h1 class=\"term\">吃</h1><div class=\"reading\">chī</div>"))
        assertFalse(html, html.contains("chip pitch"))
    }

    @Test fun `FR-05 dictionary css cannot import or load urls`() {
        assertEquals(" .a{background:none}", PopupHtml.sanitizeCss("@import 'x.css'; .a{background:url(http://x)}"))
    }

    @Test fun `FR-05 empty result document`() {
        assertTrue(PopupHtml.document(emptyList(), "", Profile.Japanese).contains("No results"))
    }

    @Test fun `pitch morae merge small kana and draw downstep`() {
        assertEquals(listOf("きょ", "う"), Pitch.morae("きょう"))
        assertEquals(listOf(false, true, true, true), Pitch.pattern(3, 0))
        assertEquals(listOf(true, false, false, false), Pitch.pattern(3, 1))
        assertEquals(listOf(false, true, false, false), Pitch.pattern(3, 2))
        assertEquals(listOf(false, true, true, false), Pitch.pattern(3, 3))
        assertEquals("odaka", Pitch.name(3, 3))
    }

    @Test fun `grouping merges cards with the same expression and reading`() {
        val a = entry
        val b = entry.copy(glossaries = listOf(GlossaryBlock("Other", """["eat"]""", "", "")))
        val c = entry.copy(expression = "食う", reading = "くう")
        val g = EntryGrouping.group(listOf(a, b, c))
        assertEquals(2, g.size)
        assertEquals(listOf("JMdict", "Other"), g[0].glossaries.map { it.dictName })
    }
}

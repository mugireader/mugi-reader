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

class CompactPopupHtmlTest {
    private fun cedict(simp: String, trad: String?, vararg gloss: String): String {
        val head = if (trad == null) """{"tag":"span","content":"$simp","data":{"cccedict":"headword-simp"}}"""
        else """{"tag":"span","content":"$trad","data":{"cccedict":"headword-trad"}},"・",{"tag":"span","content":"$simp","data":{"cccedict":"headword-simp"}}"""
        val lis = gloss.joinToString(",") { """{"tag":"li","content":["$it"]}""" }
        return """[{"type":"structured-content","content":[{"tag":"div","content":[{"tag":"div","data":{"cccedict":"headword"},"content":["【",[$head],"】"]},{"tag":"ul","data":{"cccedict":"definition"},"content":[$lis]}]}]}]"""
    }

    private fun zh(expr: String, reading: String, trad: String?, vararg gloss: String) = DictEntry(
        matched = expr, expression = expr, reading = reading,
        glossaries = listOf(GlossaryBlock("CC-CEDICT", cedict(expr, trad, *gloss), "", "")),
        frequencies = emptyList(), pitches = emptyList(), deinflection = emptyList(),
    )

    private val compact = PopupOptions()

    @Test fun `FR-01 FR-07 glosses of one entry sit on one line joined by a diamond`() {
        val html = PopupHtml.compactCard(zh("详细", "xiángxì", "詳細", "detailed", "in detail", "minute"), Profile.Chinese, compact)
        assertTrue(html, html.contains("""<div class="gl">detailed ◆ in detail ◆ minute</div>"""))
    }

    @Test fun `FR-02 each syllable is a span with its tone class`() {
        val html = PopupHtml.compactCard(zh("详细", "xiángxì", "詳細", "detailed"), Profile.Chinese, compact)
        assertTrue(html, html.contains("""<span class="py"><span class="t2">xiáng</span><span class="t4">xì</span></span>"""))
    }

    @Test fun `FR-02 a neutral syllable gets tone 5`() {
        val html = PopupHtml.compactCard(zh("什么", "shénme", "什麼", "what?"), Profile.Chinese, compact)
        assertTrue(html, html.contains("""<span class="t2">shén</span><span class="t5">me</span>"""))
    }

    @Test fun `FR-04 traditional form shows next to the headword when it differs`() {
        val html = PopupHtml.compactCard(zh("我们", "wǒmen", "我們", "we"), Profile.Chinese, compact)
        assertTrue(html, html.contains("""<span class="hz">我们</span> <span class="hz trad">我們</span>"""))
    }

    @Test fun `FR-04 no traditional form when it is the same character`() {
        val html = PopupHtml.compactCard(zh("吃", "chī", null, "to eat"), Profile.Chinese, compact)
        assertFalse(html, html.contains("trad"))
    }

    @Test fun `FR-05 hanzi tone colors are off by default and on by option`() {
        val e = zh("详细", "xiángxì", "詳細", "detailed")
        assertFalse(PopupHtml.compactCard(e, Profile.Chinese, compact).contains("""<span class="hz"><span"""))
        val on = PopupHtml.compactCard(e, Profile.Chinese, compact.copy(hanziTones = true))
        assertTrue(on, on.contains("""<span class="hz"><span class="t2">详</span><span class="t4">细</span></span>"""))
    }

    @Test fun `FR-07 an entry with 9 glosses shows the first 6 and an ellipsis`() {
        val nine = (1..9).map { "g$it" }.toTypedArray()
        val html = PopupHtml.compactCard(zh("词", "cí", null, *nine), Profile.Chinese, compact)
        assertTrue(html, html.contains("""<div class="gl">g1 ◆ g2 ◆ g3 ◆ g4 ◆ g5 ◆ g6 ◆ …</div>"""))
        assertFalse(html, html.contains("g7"))
    }

    @Test fun `FR-07 exactly 6 glosses have no ellipsis`() {
        val six = (1..6).map { "g$it" }.toTypedArray()
        val html = PopupHtml.compactCard(zh("词", "cí", null, *six), Profile.Chinese, compact)
        assertTrue(html, html.contains("""g5 ◆ g6</div>"""))
    }

    @Test fun `FR-06 Japanese shows furigana, glosses on one line, chips and no tone classes`() {
        val e = DictEntry("食べた", "食べる", "たべる",
            listOf(GlossaryBlock("Jitendex", """["to eat","to live on"]""", "v1", "")),
            listOf(FrequencyBlock("JPDB", listOf("1234"))), listOf(PitchBlock("NHK", listOf(2))), listOf("past"))
        val html = PopupHtml.compactCard(e, Profile.Japanese, compact)
        assertTrue(html, html.contains("<ruby>食べる<rt>たべる</rt></ruby>"))
        assertTrue(html, html.contains("""<div class="gl">to eat ◆ to live on</div>"""))
        assertTrue(html, html.contains("<b>JPDB</b>1234"))
        assertTrue(html, html.contains("title=\"nakadaka\""))
        assertFalse(html, Regex("""class="t[1-5]"""").containsMatchIn(html))
    }

    @Test fun `FR-01 two dictionaries get one line each with the dictionary name`() {
        val e = zh("词", "cí", null, "word").let { it.copy(glossaries = it.glossaries + GlossaryBlock("Other", """["term"]""", "", "")) }
        val html = PopupHtml.compactCard(e, Profile.Chinese, compact)
        assertTrue(html, html.contains("""<div class="gl"><span class="dn">CC-CEDICT</span>word</div>"""))
        assertTrue(html, html.contains("""<div class="gl"><span class="dn">Other</span>term</div>"""))
    }

    @Test fun `FR-01 document uses Compact by default and Card on request`() {
        val e = listOf(zh("吃", "chī", null, "to eat"))
        val c = PopupHtml.document(e, "", Profile.Chinese, options = compact)
        assertTrue(c, c.contains("""class="entry c""""))
        val card = PopupHtml.document(e, "", Profile.Chinese, options = compact.copy(style = DictStyle.Card))
        assertFalse(card, card.contains("""class="entry c""""))
        assertTrue(card, card.contains("""<h1 class="term">吃</h1>"""))
    }

    @Test fun `FR-03 the palette colors are in the document css`() {
        val e = listOf(zh("吃", "chī", null, "to eat"))
        val std = PopupHtml.document(e, "", Profile.Chinese, options = compact)
        assertTrue(std, std.contains(".t2{color:#f47c36}") && std.contains(".t4{color:#649cd3}"))
        val pleco = PopupHtml.document(e, "", Profile.Chinese, options = compact.copy(palette = TonePalette.Pleco))
        assertTrue(pleco, pleco.contains(".t3{color:#7a8cff}") && pleco.contains(".t4{color:#c56cf0}"))
    }

    @Test fun `FR-08 OLED mode makes the background pure black, off keeps 141414`() {
        val e = listOf(zh("吃", "chī", null, "to eat"))
        assertTrue(PopupHtml.document(e, "", Profile.Chinese, options = compact).contains("--bg:#141414"))
        assertTrue(PopupHtml.document(e, "", Profile.Chinese, options = compact.copy(oled = true)).contains("--bg:#000000"))
    }

    @Test fun `FR-02 hanzi color is 7070e0 in the compact css`() {
        assertTrue(PopupHtml.document(listOf(zh("吃", "chī", null, "x")), "", Profile.Chinese, options = compact).contains(".hz{color:#7070e0"))
    }
}

package app.mugi.reader.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlossaryTest {
    @Test fun `FR-05 plain string glossary list`() {
        assertEquals("<ol class=\"gloss-list\"><li>to eat</li><li>to live on</li></ol>", Glossary.toHtml("""["to eat","to live on"]"""))
        assertEquals("to eat", Glossary.toHtml("""["to eat"]"""))
    }

    @Test fun `FR-05 structured content renders whitelisted tags and styles`() {
        val raw = """[{"type":"structured-content","content":[{"tag":"span","style":{"fontWeight":"bold","color":"red"},"content":"名"},{"tag":"br"},{"tag":"ruby","content":["漢",{"tag":"rt","content":"かん"}]}]}]"""
        assertEquals(
            "<span class=\"structured-content\"><span class=\"gloss-sc-span\" style=\"font-weight:bold;color:red\">名</span><br>" +
                "<ruby class=\"gloss-sc-ruby\">漢<rt class=\"gloss-sc-rt\">かん</rt></ruby></span>",
            Glossary.toHtml(raw),
        )
    }

    @Test fun `FR-05 unsafe tags, styles and text are neutralized`() {
        val raw = """[{"type":"structured-content","content":[{"tag":"script","content":"<img src=x onerror=alert(1)>"},{"tag":"div","style":{"background":"url(http://x)"},"content":"ok"},{"tag":"a","href":"https://evil","content":"link"}]}]"""
        val html = Glossary.toHtml(raw)
        assertFalse(html, html.contains("<script"))
        assertFalse(html, html.contains("<img"))
        assertFalse(html, html.contains("url("))
        assertFalse(html, html.contains("href"))
        assertTrue(html, html.contains("&lt;img src=x onerror=alert(1)&gt;"))
    }

    @Test fun `FR-05 images become placeholders and malformed json is escaped text`() {
        assertEquals("<span class=\"structured-content\"><span class=\"gloss-image\">[image]</span></span>", Glossary.toHtml("""[{"type":"structured-content","content":{"tag":"img","path":"a.png"}}]"""))
        assertEquals("<span>&lt;b&gt;x</span>", Glossary.toHtml("<b>x"))
    }

    @Test fun `FR-05 data attributes are kebab-cased`() {
        assertEquals(
            "<span class=\"structured-content\"><div class=\"gloss-sc-div\" data-sc-sense-number=\"1\">x</div></span>",
            Glossary.toHtml("""[{"type":"structured-content","content":{"tag":"div","data":{"senseNumber":"1"},"content":"x"}}]"""),
        )
    }
}

class GlossaryFlattenTest {
    // Shapes copied from the real dictionaries (term_bank JSON), shortened.
    private val jitendex = """[{"type":"structured-content","content":[{"tag":"ul","lang":"ja","data":{"content":"sense-groups"},"content":{"tag":"li","data":{"content":"sense-group"},"content":[
      {"tag":"span","title":"Ichidan verb","data":{"class":"tag","code":"v1","content":"part-of-speech-info"},"content":"1-dan"},
      {"tag":"ol","content":[
        {"tag":"li","data":{"content":"sense"},"content":[
          {"tag":"ul","data":{"content":"glossary"},"content":{"tag":"li","content":"to eat"}},
          {"tag":"div","data":{"content":"extra-info"},"content":{"tag":"div","content":{"tag":"div","data":{"class":"extra-box","content":"example-sentence"},"content":[{"tag":"span","lang":"en","content":"You should eat more fruit."}]}}}]},
        {"tag":"li","data":{"content":"sense"},"content":[
          {"tag":"ul","data":{"content":"glossary"},"content":[{"tag":"li","content":"to live on (e.g. a salary)"},{"tag":"li","content":"to live off"}]}]}]}]}}]}]"""

    private val cedict = """[{"type":"structured-content","content":[{"tag":"div","lang":"en","content":[
      {"tag":"div","data":{"cccedict":"headword"},"content":["【",[{"tag":"span","content":"詳細","lang":"zh-Hant","data":{"cccedict":"headword-trad"}},"・",{"tag":"span","content":"详细","lang":"zh-Hans","data":{"cccedict":"headword-simp"}}],"】"]},
      {"tag":"ul","data":{"cccedict":"definition"},"content":[{"tag":"li","content":["detailed"]},{"tag":"li","content":["in detail"]},{"tag":"li","content":[{"tag":"span","content":"(bound form)","data":{"cccedict":"usage-label"}}," ","minute"]}]}]}]}]"""

    @Test fun `FR-07 Jitendex flattens to gloss texts only, no tags and no examples`() {
        assertEquals(listOf("to eat", "to live on (e.g. a salary)", "to live off"), Glossary.flatten(jitendex))
    }

    @Test fun `FR-07 CC-CEDICT flattens its definition list and skips the headword`() {
        assertEquals(listOf("detailed", "in detail", "(bound form) minute"), Glossary.flatten(cedict))
    }

    @Test fun `FR-07 plain string glossaries give one gloss per string`() {
        assertEquals(listOf("to eat", "to consume"), Glossary.flatten("""["to eat","to consume"]"""))
        assertEquals(listOf("not json"), Glossary.flatten("not json"))
        assertEquals(emptyList<String>(), Glossary.flatten("[]"))
    }

    @Test fun `FR-04 traditional form comes from the headword-trad span`() {
        assertEquals("詳細", Glossary.traditionalForm(cedict))
        assertNull(Glossary.traditionalForm("""["to eat"]"""))
        assertNull(Glossary.traditionalForm(jitendex))
    }
}

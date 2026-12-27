package app.mugi.reader.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

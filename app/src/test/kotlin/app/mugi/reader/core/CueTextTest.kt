package app.mugi.reader.core

import org.junit.Assert.assertEquals
import org.junit.Test

class CueTextTest {
    @Test fun `FR-04 strips ASS override blocks and converts line breaks`() {
        assertEquals("我们走吧\n快点", CueText.clean("""{\an8\fs40}我们走吧\N{\i1}快点{\i0}"""))
    }

    @Test fun `FR-04 strips SRT html tags and decodes entities`() {
        assertEquals("<不是> & 是", CueText.clean("<i>&lt;不是&gt;</i> &amp; <font color=\"#fff\">是</font>"))
    }

    @Test fun `FR-04 collapses spaces and drops empty lines`() {
        assertEquals("今日は いい天気", CueText.clean("  今日は\u3000\u3000いい天気 \n\n  "))
    }

    @Test fun `FR-04 null and empty give empty`() {
        assertEquals("", CueText.clean(null))
        assertEquals("", CueText.clean(""))
    }
}

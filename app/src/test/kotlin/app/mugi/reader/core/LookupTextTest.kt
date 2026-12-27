package app.mugi.reader.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LookupTextTest {
    @Test fun `FR-05 lookup starts at the tapped character and runs to line end`() {
        assertEquals("食べたい", LookupText.from("私は食べたい\n次", 2))
    }

    @Test fun `FR-05 lookup is capped`() {
        assertEquals("一二三", LookupText.from("一二三四五", 0, maxCodePoints = 3))
    }

    @Test fun `FR-05 punctuation and spaces do not start a lookup`() {
        assertNull(LookupText.from("好，走", 1))
        assertNull(LookupText.from("a b", 1))
        assertNull(LookupText.from("「はい」", 0))
    }

    @Test fun `FR-05 out of range is null`() {
        assertNull(LookupText.from("abc", 3))
        assertNull(LookupText.from("abc", -1))
    }

    @Test fun `FR-05 surrogate pairs are kept whole`() {
        // U+20B9F is outside the BMP. Tapping its low surrogate still starts at the full character.
        val s = "\uD842\uDF9F家"
        assertEquals(s, LookupText.from(s, 1))
    }
}

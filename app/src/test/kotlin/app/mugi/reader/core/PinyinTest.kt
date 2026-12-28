package app.mugi.reader.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PinyinTest {
    private fun parse(s: String) = Pinyin.parse(s).map { it.text to it.tone }

    @Test fun `FR-02 diacritics give tones 1 to 4`() {
        assertEquals(listOf("mā" to 1), parse("mā"))
        assertEquals(listOf("má" to 2), parse("má"))
        assertEquals(listOf("mǎ" to 3), parse("mǎ"))
        assertEquals(listOf("mà" to 4), parse("mà"))
    }

    @Test fun `FR-02 a syllable without mark is the neutral tone 5`() {
        assertEquals(listOf("ma" to 5), parse("ma"))
    }

    @Test fun `FR-02 CC-CEDICT readings come without spaces and are segmented`() {
        assertEquals(listOf("xiáng" to 2, "xì" to 4), parse("xiángxì"))
        assertEquals(listOf("shén" to 2, "me" to 5), parse("shénme"))
        assertEquals(listOf("wǒ" to 3, "men" to 5), parse("wǒmen"))
        assertEquals(listOf("yāo" to 1, "yāo" to 1, "líng" to 2), parse("yāoyāolíng"))
        assertEquals(listOf("zhōng" to 1, "guó" to 2), parse("zhōngguó"))
    }

    @Test fun `FR-02 spaces and apostrophes separate syllables and are kept as plain text`() {
        assertEquals(listOf("xiáng" to 2, " " to 0, "xì" to 4), parse("xiáng xì"))
        assertEquals(listOf("shén" to 2, " " to 0, "me" to 5), parse("shén me"))
        assertEquals(listOf("nǚ" to 3, "'" to 0, "ér" to 2), parse("nǚ'ér"))
    }

    @Test fun `FR-02 an n before a vowel starts the next syllable`() {
        assertEquals(listOf("xī" to 1, "nàn" to 4), parse("xīnàn"))
        assertEquals(listOf("xīng" to 1, "qī" to 1), parse("xīngqī"))
    }

    @Test fun `FR-02 tone numbers after the syllable`() {
        assertEquals(listOf("xiang2" to 2, "xi4" to 4), parse("xiang2xi4"))
        assertEquals(listOf("ma5" to 5), parse("ma5"))
        assertEquals(listOf("ni3" to 3, " " to 0, "hao3" to 3), parse("ni3 hao3"))
    }

    @Test fun `FR-02 u-umlaut written as ü or v`() {
        assertEquals(listOf("nǚ" to 3), parse("nǚ"))
        assertEquals(listOf("lüè" to 4), parse("lüè"))
        assertEquals(listOf("nv3" to 3), parse("nv3"))
    }

    @Test fun `FR-02 erhua r belongs to the previous syllable`() {
        assertEquals(listOf("huār" to 1), parse("huār"))
        assertEquals(listOf("yī" to 1, "diǎnr" to 3), parse("yīdiǎnr"))
        assertEquals(listOf("wánr" to 2), parse("wánr"))
        assertEquals(listOf("ér" to 2), parse("ér"))
    }

    @Test fun `FR-02 an r before a vowel is an initial`() {
        assertEquals(listOf("dān" to 1, "rén" to 2), parse("dānrén"))
    }

    @Test fun `FR-02 capitals and non-pinyin text`() {
        assertEquals(listOf("Zhōng" to 1, "guó" to 2, "Xiǎo" to 3), parse("ZhōngguóXiǎo"))
        assertEquals(listOf("AA" to 0, "zhì" to 4), parse("AAzhì"))
        assertEquals(listOf("11" to 0, "Qū" to 1), parse("11Qū"))
    }

    @Test fun `FR-02 empty reading`() {
        assertEquals(emptyList<Pair<String, Int>>(), parse(""))
    }

    @Test fun `FR-05 hanzi get the tone of their syllable`() {
        assertEquals(listOf(2, 4), Pinyin.charTones("详细", Pinyin.parse("xiángxì")))
        assertEquals(listOf(1, 1), Pinyin.charTones("花儿", Pinyin.parse("huār")))
        assertNull(Pinyin.charTones("AA制", Pinyin.parse("AAzhì")))
        assertNull(Pinyin.charTones("你好吗", Pinyin.parse("nǐhǎo")))
    }

    @Test fun `FR-03 palettes have five colors and Pleco is lightened for dark backgrounds`() {
        assertEquals("#f47c36", TonePalette.Standard.color(2))
        assertEquals("#649cd3", TonePalette.Standard.color(4))
        assertEquals("#a0a0a0", TonePalette.Standard.color(5))
        assertEquals("#02b31c", TonePalette.Pleco.color(2))
        assertEquals("#7a8cff", TonePalette.Pleco.color(3))
        assertEquals("#c56cf0", TonePalette.Pleco.color(4))
    }
}

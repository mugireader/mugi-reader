package app.mugi.reader.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleFileMatcherTest {
    @Test fun `FR-03 finds tagged siblings like the owner's drama folder`() {
        val video = "The.Bad.Kids.2020.E09.2020.1080p.WEB-DL.x265.10bit.AC3-BitsTV.mkv"
        val siblings = listOf(
            video,
            "The.Bad.Kids.2020.E09.2020.1080p.WEB-DL.x265.10bit.AC3-BitsTV.en.srt",
            "The.Bad.Kids.2020.E09.2020.1080p.WEB-DL.x265.10bit.AC3-BitsTV.zh.srt",
            "The.Bad.Kids.2020.E10.2020.1080p.WEB-DL.x265.10bit.AC3-BitsTV.zh.srt",
            "cover.jpg",
        )
        val got = SubtitleFileMatcher.match(video, siblings)
        assertEquals(listOf("en", "zh"), got.map { it.language })
        assertEquals(listOf("srt", "srt"), got.map { it.format })
    }

    @Test fun `FR-03 untagged, region-tagged and ass files`() {
        val got = SubtitleFileMatcher.match("Ep01.mkv", listOf("Ep01.srt", "Ep01.ja.ass", "ep01.zh-CN.ssa", "Ep02.srt"))
        assertEquals(listOf("Ep01.ja.ass", "ep01.zh-CN.ssa", "Ep01.srt"), got.map { it.name })
        assertEquals(listOf("ja", "zh", null), got.map { it.language })
    }

    @Test fun `FR-03 non-language suffixes are not taken as tags`() {
        val got = SubtitleFileMatcher.match("Movie.mkv", listOf("Movie.forced.signs.srt"))
        assertEquals(listOf<String?>(null), got.map { it.language })
    }

    @Test fun `FR-03 capitalized three-letter tags like Netflix rips`() {
        val v = "Brush.Up.Life.EP01.1080p.NF.WEB-DL.DDP2.0.H.264-MagicStar.mkv"
        val stem = v.removeSuffix(".mkv")
        val got = SubtitleFileMatcher.match(v, listOf("$stem.Chs.srt", "$stem.Eng.srt", "$stem.Jpn.srt"))
        assertEquals(listOf("chs", "eng", "jpn"), got.map { it.language })
        assertEquals(listOf(Profile.Chinese, null, Profile.Japanese), got.map { LanguageResolver.profileFor(it.language) })
    }
}

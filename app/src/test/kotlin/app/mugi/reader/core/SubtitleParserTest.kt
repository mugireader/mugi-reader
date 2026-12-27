package app.mugi.reader.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleParserTest {
    @Test fun `FR-03 parses srt with bom, crlf and tags`() {
        val srt = "\uFEFF1\r\n00:00:02,000 --> 00:00:04,500\r\n<i>我们</i>走吧\r\n\r\n2\r\n00:01:06,07 --> 00:01:08,000\r\n第二\r\n行\r\n"
        assertEquals(listOf(Cue(2000, 4500, "我们走吧"), Cue(66070, 68000, "第二\n行")), SubtitleParser.parse(srt, "srt"))
    }

    @Test fun `FR-03 parses ass dialogue with commas in text and centiseconds`() {
        val ass = """
[Script Info]
Title: x

[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
Comment: 0,0:00:00.00,0:00:01.00,Default,,0,0,0,,ignored
Dialogue: 0,0:00:02.50,0:00:04.05,Default,,0,0,0,,{\an8}はい、そうです\Nええ
Dialogue: 0,1:02:03.00,1:02:04.00,Default,,0,0,0,,{\p1}m 0 0 l 1 1{\p0}
""".trimIndent()
        assertEquals(listOf(Cue(2500, 4050, "はい、そうです\nええ"), Cue(3723000, 3724000, "m 0 0 l 1 1")), SubtitleParser.parse(ass, "ass"))
    }

    @Test fun `FR-03 parses vtt with and without hours`() {
        val vtt = "WEBVTT\n\n00:02.000 --> 00:04.000 align:start\n一\n\n01:00:05.250 --> 01:00:06.000\n<c.yellow>二</c>\n"
        assertEquals(listOf(Cue(2000, 4000, "一"), Cue(3605250, 3606000, "<c.yellow>二</c>")), SubtitleParser.parse(vtt, "vtt"))
    }

    @Test fun `FR-03 matroska ass block text skips the 8 leading fields`() {
        assertEquals("我们走吧\n第二行", SubtitleParser.assBlockText("0,0,Default,,0,0,0,,{\\an8}我们走吧\\N第二行"))
    }
}

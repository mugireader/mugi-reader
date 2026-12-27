package app.mugi.reader.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Fixtures come from tools/fixtures/build_fixtures.py (deterministic, generated with ffmpeg). */
class MatroskaTest {
    private fun fixture(name: String): ByteSource {
        val f = javaClass.classLoader!!.getResource(name)?.let { File(it.toURI()) }
            ?: error("missing fixture $name: run tools/fixtures/build_fixtures.py")
        return ByteArraySource(f.readBytes())
    }

    // ffprobe reports disposition default=0 for this track, so FlagDefault is 0.
    @Test fun `FR-03 lists the embedded srt track with its language`() {
        val tracks = MatroskaSubtitleReader(fixture("cues.mkv")).textTracks()
        assertEquals(listOf(MkvTextTrack(3, "S_TEXT/UTF8", "jpn", null, false)), tracks)
    }

    @Test fun `FR-07 ADR-0005 reads every embedded cue with exact times`() {
        val cues = MatroskaSubtitleReader(fixture("cues.mkv")).readCues()
        assertEquals(
            listOf(Cue(2000, 4000, "今日は学校に行く"), Cue(6000, 8000, "ご飯を食べた"), Cue(10000, 12000, "いい天気ですね")),
            cues[3L],
        )
    }

    @Test fun `FR-03 reads ass and srt tracks of one file`() {
        val r = MatroskaSubtitleReader(fixture("multi.mkv"))
        val tracks = r.textTracks()
        assertEquals(listOf("S_TEXT/ASS" to "chi", "S_TEXT/UTF8" to "jpn"), tracks.map { it.codec to it.language })
        assertEquals("简体", tracks[0].name)
        val cues = r.readCues()
        assertEquals(
            listOf(Cue(2000, 4500, "我们走吧\n第二行"), Cue(6000, 8500, "我们吃饭\n第二行"), Cue(10000, 12500, "学校很大\n第二行")),
            cues[tracks[0].number],
        )
        assertEquals(3, cues[tracks[1].number]?.size)
    }
}

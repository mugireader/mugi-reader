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

    @Test fun `ADR-0005 skips video data instead of reading it`() {
        fun el(id: Long, data: ByteArray): ByteArray {
            val idBytes = generateSequence(id) { it shr 8 }.takeWhile { it > 0 }.map { it.toByte() }.toList().reversed().toByteArray()
            val size = java.nio.ByteBuffer.allocate(8).putLong((1L shl 56) or data.size.toLong()).array()
            return idBytes + size + data
        }
        val text = el(0xAEL, el(0xD7L, byteArrayOf(2)) + el(0x83L, byteArrayOf(0x11)) + el(0x86L, "S_TEXT/UTF8".toByteArray()))
        val frame = el(0xA3L, byteArrayOf(0x81.toByte(), 0, 0, 0) + ByteArray(30_000))
        val line = el(0xA0L, el(0xA1L, byteArrayOf(0x82.toByte(), 0, 0, 0) + "一".toByteArray()) + el(0x9BL, byteArrayOf(100)))
        val cluster = el(0x1F43B675L, el(0xE7L, byteArrayOf(5)) + (1..50).fold(ByteArray(0)) { a, _ -> a + frame } + line)
        val file = el(0x1A45DFA3L, ByteArray(4)) + el(0x18538067L, el(0x1654AE6BL, text) + cluster + cluster)
        var read = 0L
        val source = ByteArraySource(file)
        val counting = object : ByteSource by source {
            override fun read(pos: Long, buf: ByteArray, off: Int, len: Int) = source.read(pos, buf, off, len).also { if (it > 0) read += it }
        }
        assertEquals(mapOf(2L to listOf(Cue(5, 105, "一"), Cue(5, 105, "一"))), MatroskaSubtitleReader(counting).readCues())
        org.junit.Assert.assertTrue("read $read of ${file.size} bytes", read < file.size / 20)
    }
}

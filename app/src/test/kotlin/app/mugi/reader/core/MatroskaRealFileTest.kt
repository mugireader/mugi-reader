package app.mugi.reader.core

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile

/**
 * Manual cross-check against ffmpeg on a real episode. Skipped unless MUGI_REAL_MKV points at a file and
 * MUGI_REAL_EXPECT points at a file of "trackNumber count firstStartMs lastStartMs" lines made with ffmpeg
 * (tools/fixtures/expect_from_ffmpeg.py).
 */
class MatroskaRealFileTest {
    @Test fun `ADR-0005 real file matches ffmpeg`() {
        val path = System.getenv("MUGI_REAL_MKV")
        val expectPath = System.getenv("MUGI_REAL_EXPECT")
        assumeTrue(path != null && expectPath != null)
        val expected = File(expectPath!!).readLines().filter { it.isNotBlank() }.map { it.split(' ').map(String::toLong) }
        RandomAccessFile(path!!, "r").use { raf ->
            val t0 = System.nanoTime()
            val reader = MatroskaSubtitleReader(ChannelSource(raf.channel))
            val cues = reader.readCues()
            val ms = (System.nanoTime() - t0) / 1_000_000
            println("read ${cues.values.sumOf { it.size }} cues from ${reader.textTracks().size} tracks in $ms ms")
            for ((track, count, first, last) in expected) {
                val got = cues[track].orEmpty()
                check(got.size.toLong() == count) { "track $track: ${got.size} cues, ffmpeg has $count" }
                check(got.first().startMs == first && got.last().startMs == last) {
                    "track $track: first/last ${got.first().startMs}/${got.last().startMs}, ffmpeg $first/$last"
                }
            }
        }
    }
}

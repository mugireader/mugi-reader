package app.mugi.reader.core

import java.io.ByteArrayOutputStream
import java.util.zip.Inflater

/** Random-access bytes, so the Matroska reader can skip video and audio data without reading it. */
interface ByteSource {
    val size: Long
    /** Reads up to [len] bytes at [pos]; returns the count read, or -1 at the end. */
    fun read(pos: Long, buf: ByteArray, off: Int, len: Int): Int
}

class ByteArraySource(private val data: ByteArray) : ByteSource {
    override val size: Long get() = data.size.toLong()
    override fun read(pos: Long, buf: ByteArray, off: Int, len: Int): Int {
        if (pos >= data.size) return -1
        val n = minOf(len.toLong(), data.size - pos).toInt()
        System.arraycopy(data, pos.toInt(), buf, off, n)
        return n
    }
}

data class MkvTextTrack(val number: Long, val codec: String, val language: String?, val name: String?, val isDefault: Boolean)

/**
 * Reads the text subtitle tracks of a Matroska/WebM file (ADR-0005): track list and every block of
 * S_TEXT/UTF8, S_TEXT/ASS, S_TEXT/SSA and S_TEXT/WEBVTT tracks, with zlib and header-stripping
 * content compression. Everything else is skipped by seeking past it.
 */
class MatroskaSubtitleReader(private val src: ByteSource) {
    private class Track(var number: Long = 0, var type: Long = 0, var codec: String = "", var lang: String? = null,
                        var langBcp: String? = null, var name: String? = null, var isDefault: Boolean = true,
                        var compAlgo: Long = -1, var compSettings: ByteArray? = null)

    // Element headers only: every jump over a frame refills this, so a large buffer reads the video it skips.
    private val buf = ByteArray(512)
    private var bufStart = -1L
    private var bufLen = 0

    private fun byteAt(pos: Long): Int {
        if (bufStart < 0 || pos < bufStart || pos >= bufStart + bufLen) {
            bufStart = pos
            bufLen = src.read(pos, buf, 0, buf.size).coerceAtLeast(0)
            if (bufLen == 0) throw MatroskaException("unexpected end at $pos")
        }
        return buf[(pos - bufStart).toInt()].toInt() and 0xFF
    }

    private fun bytes(pos: Long, len: Int): ByteArray {
        val out = ByteArray(len)
        var done = 0
        while (done < len) {
            val n = src.read(pos + done, out, done, len - done)
            if (n <= 0) throw MatroskaException("unexpected end at ${pos + done}")
            done += n
        }
        return out
    }

    private class VInt(val value: Long, val length: Int, val unknown: Boolean)

    private fun readId(pos: Long): VInt {
        val first = byteAt(pos)
        val len = Integer.numberOfLeadingZeros(first) - 23
        if (len !in 1..4) throw MatroskaException("bad element id at $pos")
        var v = first.toLong()
        for (i in 1 until len) v = (v shl 8) or byteAt(pos + i).toLong()
        return VInt(v, len, false)
    }

    private fun readSize(pos: Long): VInt {
        val first = byteAt(pos)
        if (first == 0) throw MatroskaException("bad size at $pos")
        val len = Integer.numberOfLeadingZeros(first) - 23
        var v = (first and (0xFF ushr len)).toLong()
        var allOnes = v == (0xFF ushr len).toLong()
        for (i in 1 until len) {
            val b = byteAt(pos + i)
            allOnes = allOnes && b == 0xFF
            v = (v shl 8) or b.toLong()
        }
        return VInt(v, len, allOnes)
    }

    private class Element(val id: Long, val dataStart: Long, val size: Long, val unknownSize: Boolean) {
        val end: Long get() = dataStart + size
    }

    private fun element(pos: Long, parentEnd: Long): Element {
        val id = readId(pos)
        val size = readSize(pos + id.length)
        val start = pos + id.length + size.length
        return if (size.unknown) Element(id.value, start, parentEnd - start, true) else Element(id.value, start, size.value, false)
    }

    private fun uint(e: Element): Long {
        var v = 0L
        for (i in 0 until e.size.toInt()) v = (v shl 8) or byteAt(e.dataStart + i).toLong()
        return v
    }

    private fun str(e: Element): String = String(bytes(e.dataStart, e.size.toInt()), Charsets.UTF_8).trimEnd('\u0000')

    private var timestampScale = 1_000_000L
    private val tracks = mutableListOf<Track>()

    fun textTracks(): List<MkvTextTrack> {
        if (!scannedHeader) scan(collectBlocks = false)
        return tracks.filter { it.type == 0x11L && it.codec in TEXT_CODECS }
            .map { MkvTextTrack(it.number, it.codec, it.langBcp ?: it.lang, it.name, it.isDefault) }
    }

    /** All cues of the text tracks, keyed by track number. Reads the whole cluster structure once. */
    fun readCues(): Map<Long, List<Cue>> {
        val out = HashMap<Long, MutableList<Cue>>()
        scan(collectBlocks = true, out = out)
        return out
    }

    private var scannedHeader = false

    private fun scan(collectBlocks: Boolean, out: MutableMap<Long, MutableList<Cue>>? = null) {
        tracks.clear()
        var pos = 0L
        val total = src.size
        while (pos < total) {
            val e = element(pos, total)
            if (e.id == ID_SEGMENT) { scanSegment(e, collectBlocks, out); break }
            pos = e.end
        }
        scannedHeader = true
    }

    private fun scanSegment(seg: Element, collectBlocks: Boolean, out: MutableMap<Long, MutableList<Cue>>?) {
        var pos = seg.dataStart
        val end = minOf(seg.end, src.size)
        var textNumbers: Set<Long> = emptySet()
        while (pos < end) {
            val e = runCatching { element(pos, end) }.getOrNull() ?: break
            when (e.id) {
                ID_INFO -> children(e) { c -> if (c.id == ID_TIMESTAMP_SCALE) timestampScale = uint(c) }
                ID_TRACKS -> {
                    children(e) { te -> if (te.id == ID_TRACK_ENTRY) tracks.add(parseTrack(te)) }
                    textNumbers = tracks.filter { it.type == 0x11L && it.codec in TEXT_CODECS }.map { it.number }.toSet()
                    if (!collectBlocks) return
                    if (textNumbers.isEmpty()) return
                }
                ID_CLUSTER -> if (collectBlocks && textNumbers.isNotEmpty()) {
                    val next = scanCluster(e, end, textNumbers, out!!)
                    pos = next
                    continue
                }
            }
            if (e.unknownSize) break
            pos = e.end
        }
    }

    private inline fun children(parent: Element, f: (Element) -> Unit) {
        var p = parent.dataStart
        while (p < parent.end) {
            val c = element(p, parent.end)
            f(c)
            p = c.end
        }
    }

    private fun parseTrack(te: Element): Track {
        val t = Track()
        children(te) { c ->
            when (c.id) {
                ID_TRACK_NUMBER -> t.number = uint(c)
                ID_TRACK_TYPE -> t.type = uint(c)
                ID_CODEC_ID -> t.codec = str(c)
                ID_LANGUAGE -> t.lang = str(c)
                ID_LANGUAGE_BCP47 -> t.langBcp = str(c)
                ID_NAME -> t.name = str(c)
                ID_FLAG_DEFAULT -> t.isDefault = uint(c) != 0L
                ID_CONTENT_ENCODINGS -> children(c) { enc ->
                    if (enc.id == ID_CONTENT_ENCODING) children(enc) { comp ->
                        if (comp.id == ID_CONTENT_COMPRESSION) {
                            t.compAlgo = 0
                            children(comp) { s ->
                                if (s.id == ID_COMP_ALGO) t.compAlgo = uint(s)
                                if (s.id == ID_COMP_SETTINGS) t.compSettings = bytes(s.dataStart, s.size.toInt())
                            }
                        }
                    }
                }
            }
        }
        return t
    }

    /** Returns the position after the cluster. Handles unknown-size clusters by stopping at the next top-level element. */
    private fun scanCluster(cl: Element, segEnd: Long, text: Set<Long>, out: MutableMap<Long, MutableList<Cue>>): Long {
        var clusterTs = 0L
        var p = cl.dataStart
        val end = if (cl.unknownSize) segEnd else minOf(cl.end, segEnd)
        while (p < end) {
            val c = runCatching { element(p, end) }.getOrNull() ?: return end
            if (cl.unknownSize && c.id in TOP_LEVEL) return p
            when (c.id) {
                ID_CLUSTER_TIMESTAMP -> clusterTs = uint(c)
                ID_SIMPLE_BLOCK -> block(c, clusterTs, null, text, out)
                ID_BLOCK_GROUP -> {
                    var blockEl: Element? = null
                    var duration: Long? = null
                    children(c) { g ->
                        if (g.id == ID_BLOCK) blockEl = g
                        if (g.id == ID_BLOCK_DURATION) duration = uint(g)
                    }
                    blockEl?.let { block(it, clusterTs, duration, text, out) }
                }
            }
            p = c.end
        }
        return end
    }

    private fun block(b: Element, clusterTs: Long, duration: Long?, text: Set<Long>, out: MutableMap<Long, MutableList<Cue>>) {
        val tn = readSize(b.dataStart)
        if (tn.value !in text) return
        val hdr = b.dataStart + tn.length
        val rel = ((byteAt(hdr) shl 8) or byteAt(hdr + 1)).toShort().toLong()
        val flags = byteAt(hdr + 2)
        if (flags and 0x06 != 0) return // laced blocks do not occur for text subtitles
        val payloadStart = hdr + 3
        val payloadLen = (b.end - payloadStart).toInt()
        if (payloadLen <= 0) return
        val track = tracks.first { it.number == tn.value }
        val raw = decode(bytes(payloadStart, payloadLen), track)
        val startMs = (clusterTs + rel) * timestampScale / 1_000_000
        val durMs = (duration ?: 0L) * timestampScale / 1_000_000
        val s = String(raw, Charsets.UTF_8)
        val body = if (track.codec == "S_TEXT/ASS" || track.codec == "S_TEXT/SSA") SubtitleParser.assBlockText(s) else CueText.clean(s)
        out.getOrPut(tn.value) { mutableListOf() }.add(Cue(startMs, startMs + durMs, body))
    }

    private fun decode(data: ByteArray, t: Track): ByteArray = when (t.compAlgo) {
        0L -> inflate(data)
        3L -> (t.compSettings ?: ByteArray(0)) + data
        else -> data
    }

    private fun inflate(data: ByteArray): ByteArray {
        val inf = Inflater()
        inf.setInput(data)
        val bos = ByteArrayOutputStream(data.size * 2)
        val tmp = ByteArray(4096)
        while (!inf.finished()) {
            val n = inf.inflate(tmp)
            if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break
            bos.write(tmp, 0, n)
        }
        inf.end()
        return bos.toByteArray()
    }

    companion object {
        val TEXT_CODECS = setOf("S_TEXT/UTF8", "S_TEXT/ASS", "S_TEXT/SSA", "S_TEXT/WEBVTT", "S_ASS", "S_SSA")
        const val ID_SEGMENT = 0x18538067L
        const val ID_INFO = 0x1549A966L
        const val ID_TIMESTAMP_SCALE = 0x2AD7B1L
        const val ID_TRACKS = 0x1654AE6BL
        const val ID_TRACK_ENTRY = 0xAEL
        const val ID_TRACK_NUMBER = 0xD7L
        const val ID_TRACK_TYPE = 0x83L
        const val ID_CODEC_ID = 0x86L
        const val ID_LANGUAGE = 0x22B59CL
        const val ID_LANGUAGE_BCP47 = 0x22B59DL
        const val ID_NAME = 0x536EL
        const val ID_FLAG_DEFAULT = 0x88L
        const val ID_CONTENT_ENCODINGS = 0x6D80L
        const val ID_CONTENT_ENCODING = 0x6240L
        const val ID_CONTENT_COMPRESSION = 0x5034L
        const val ID_COMP_ALGO = 0x4254L
        const val ID_COMP_SETTINGS = 0x4255L
        const val ID_CLUSTER = 0x1F43B675L
        const val ID_CLUSTER_TIMESTAMP = 0xE7L
        const val ID_SIMPLE_BLOCK = 0xA3L
        const val ID_BLOCK_GROUP = 0xA0L
        const val ID_BLOCK = 0xA1L
        const val ID_BLOCK_DURATION = 0x9BL
        val TOP_LEVEL = setOf(ID_CLUSTER, 0x1C53BB6BL, 0x1043A770L, 0x1254C367L, 0x1941A469L, ID_TRACKS, ID_INFO, 0x114D9B74L)
    }
}

class MatroskaException(message: String) : Exception(message)

/** File-backed source for the Matroska reader (works for content URIs through their file descriptor). */
class ChannelSource(private val channel: java.nio.channels.FileChannel) : ByteSource {
    override val size: Long get() = channel.size()
    override fun read(pos: Long, buf: ByteArray, off: Int, len: Int): Int = channel.read(java.nio.ByteBuffer.wrap(buf, off, len), pos)
}

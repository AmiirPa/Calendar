package ir.nojum.calendar.places

import java.io.DataInputStream
import java.io.InputStream

/**
 * v12.4 size: lossless "NJPZ" container for NJPL place files (tools/places/pack_njpz.py). Each section is stored byte-shuffled
 * by its element width (offset tables delta-coded first), which the APK's deflate compresses ~1.2 MB better for ir.bin.
 * [read] returns the exact original NJPL bytes; a plain NJPL file is returned unchanged. Streams section by section, so the
 * peak memory is the output array plus the largest section.
 */
object NjPack {
    fun read(input: InputStream): ByteArray {
        val inp = DataInputStream(input.buffered(1 shl 16))
        val magic = ByteArray(4); inp.readFully(magic)
        if (String(magic, Charsets.US_ASCII) != "NJPZ") return magic + inp.readBytes()
        fun le(): Int = Integer.reverseBytes(inp.readInt())
        le() /* version */; val total = le(); val n = le()
        val out = ByteArray(total); var pos = 0
        repeat(n) {
            val codec = inp.readUnsignedByte(); val w = inp.readUnsignedByte(); val len = le(); val encLen = le()
            val d = ByteArray(encLen); inp.readFully(d)
            when (codec) {
                0 -> System.arraycopy(d, 0, out, pos, len)
                1 -> unshuffle(d, w, len, out, pos)
                2 -> { unshuffle(d, 4, len, out, pos); undelta(out, pos, len) }
                else -> error("NJPZ codec $codec")
            }
            pos += len
        }
        require(pos == total) { "NJPZ length" }
        return out
    }
    private fun unshuffle(d: ByteArray, w: Int, len: Int, out: ByteArray, at: Int) {
        val n = len / w
        for (j in 0 until w) { val src = j * n; var o = at + j; for (i in 0 until n) { out[o] = d[src + i]; o += w } }
        val tail = len - n * w; if (tail > 0) System.arraycopy(d, n * w, out, at + n * w, tail)
    }
    /** little-endian int32 prefix sum in place */
    private fun undelta(b: ByteArray, at: Int, len: Int) {
        var p = 0; var i = at; val end = at + len / 4 * 4
        while (i < end) {
            val v = (b[i].toInt() and 0xFF) or ((b[i + 1].toInt() and 0xFF) shl 8) or ((b[i + 2].toInt() and 0xFF) shl 16) or (b[i + 3].toInt() shl 24)
            p += v
            b[i] = p.toByte(); b[i + 1] = (p ushr 8).toByte(); b[i + 2] = (p ushr 16).toByte(); b[i + 3] = (p ushr 24).toByte(); i += 4
        }
    }
}

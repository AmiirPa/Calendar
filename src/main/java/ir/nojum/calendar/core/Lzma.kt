package ir.nojum.calendar.core

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.zip.CRC32

/**
 * v13.2 size: lossless asset container «NJLZ» = a raw LZMA1 stream (the same coder as .lzma / .7z) with a tiny header:
 *
 *   "NJLZ" · u8 version (1) · u8 props (lc + 9·(lp + 5·pb)) · u32 LE dictSize · u64 LE outSize · u32 LE CRC-32 of the output · LZMA data
 *
 * Written at build time by tools/size/njlz.py (Python's liblzma, preset 9e) from the unchanged asset in the repo; the APK
 * ships «name.lz» instead of «name», and [Res.open] decodes it transparently. [decode] returns the exact original bytes —
 * the CRC-32 is checked on every decode and a mismatch throws (never silently wrong data); test/size/njlz_gate.sh proves
 * byte identity (SHA-256) for every packed asset with this very decoder.
 * The decoder follows the public-domain LZMA specification (Igor Pavlov, LzmaSpec.cpp); it decodes straight into the
 * output array, which doubles as the dictionary, so peak memory is the packed input + the output.
 */
object Lzma {
    const val MAGIC = "NJLZ"
    fun isNjlz(b: ByteArray): Boolean = b.size >= 22 && b[0] == 'N'.code.toByte() && b[1] == 'J'.code.toByte() && b[2] == 'L'.code.toByte() && b[3] == 'Z'.code.toByte()
    fun stream(input: InputStream): InputStream = ByteArrayInputStream(decode(input.use { it.readBytes() }))

    fun decode(src: ByteArray): ByteArray {
        require(isNjlz(src)) { "not an NJLZ stream" }
        require(src[4].toInt() == 1) { "NJLZ version ${src[4]}" }
        val props = src[5].toInt() and 0xFF
        require(props < 9 * 5 * 5) { "NJLZ props" }
        fun u32(p: Int) = (src[p].toLong() and 0xFF) or ((src[p + 1].toLong() and 0xFF) shl 8) or ((src[p + 2].toLong() and 0xFF) shl 16) or ((src[p + 3].toLong() and 0xFF) shl 24)
        val dictSize = u32(6)
        val outSize = u32(10) or (u32(14) shl 32)
        require(outSize in 0..Int.MAX_VALUE - 16) { "NJLZ size" }
        val crc = u32(18)
        val out = ByteArray(outSize.toInt())
        Dec(src, 22, out, props % 9, props / 9 % 5, props / 45, dictSize).run()
        val c = CRC32(); c.update(out, 0, out.size)
        require(c.value == crc) { "NJLZ CRC mismatch" }
        return out
    }

    private class Dec(val inp: ByteArray, var ip: Int, val out: ByteArray, val lc: Int, val lp: Int, val pb: Int, dictSize: Long) {
        // ---- range decoder ----
        private var range = -1   // 0xFFFFFFFF
        private var code = 0
        private fun next(): Int { if (ip >= inp.size) throw IllegalStateException("NJLZ truncated"); return inp[ip++].toInt() and 0xFF }
        private val dictLimit: Long = dictSize.coerceAtLeast(4096L)

        // ---- probability model, one array (offsets below) ----
        private val nPosStates = 1 shl pb
        private val IS_MATCH = 0                         // 12 << 4
        private val IS_REP = IS_MATCH + (12 shl 4)       // 12
        private val IS_REP_G0 = IS_REP + 12
        private val IS_REP_G1 = IS_REP_G0 + 12
        private val IS_REP_G2 = IS_REP_G1 + 12
        private val IS_REP0_LONG = IS_REP_G2 + 12        // 12 << 4
        private val POS_SLOT = IS_REP0_LONG + (12 shl 4) // 4 × 64
        private val POS_SPEC = POS_SLOT + 4 * 64         // 1 + 128 - 14 = 115
        private val ALIGN = POS_SPEC + 115               // 16
        private val LEN = ALIGN + 16                     // len coder: 2 + 16·8 + 16·8 + 256 = 514
        private val REP_LEN = LEN + 514
        private val LIT = REP_LEN + 514                  // 0x300 << (lc + lp)
        private val p = IntArray(LIT + (0x300 shl (lc + lp))).also { it.fill(1024) }

        private fun bit(i: Int): Int {
            val pr = p[i]
            val bound = (range ushr 11) * pr
            val r: Int
            if ((code xor Int.MIN_VALUE) < (bound xor Int.MIN_VALUE)) { range = bound; p[i] = pr + ((2048 - pr) ushr 5); r = 0 }
            else { range -= bound; code -= bound; p[i] = pr - (pr ushr 5); r = 1 }
            if ((range ushr 24) == 0) { range = range shl 8; code = (code shl 8) or next() }
            return r
        }
        private fun direct(n: Int): Int {
            var res = 0
            for (k in 0 until n) {
                range = range ushr 1
                code -= range
                val t = 0 - (code ushr 31)
                code += range and t
                if (code == range) throw IllegalStateException("NJLZ corrupt")
                if ((range ushr 24) == 0) { range = range shl 8; code = (code shl 8) or next() }
                res = (res shl 1) + (t + 1)
            }
            return res
        }
        private fun tree(base: Int, bits: Int): Int { var m = 1; for (k in 0 until bits) m = (m shl 1) + bit(base + m); return m - (1 shl bits) }
        private fun reverse(base: Int, bits: Int): Int { var m = 1; var s = 0; for (k in 0 until bits) { val b = bit(base + m); m = (m shl 1) + b; s = s or (b shl k) }; return s }
        private fun len(base: Int, posState: Int): Int = when {
            bit(base) == 0 -> tree(base + 2 + posState * 8, 3)
            bit(base + 1) == 0 -> 8 + tree(base + 2 + 128 + posState * 8, 3)
            else -> 16 + tree(base + 2 + 256, 8)
        }

        fun run() {
            if (next() != 0) throw IllegalStateException("NJLZ corrupt")
            repeat(4) { code = (code shl 8) or next() }
            if (code == range) throw IllegalStateException("NJLZ corrupt")
            val size = out.size; var pos = 0
            var state = 0; var rep0 = 0; var rep1 = 0; var rep2 = 0; var rep3 = 0
            val pbMask = nPosStates - 1; val lpMask = (1 shl lp) - 1
            while (pos < size) {
                val posState = pos and pbMask
                if (bit(IS_MATCH + (state shl 4) + posState) == 0) {
                    val prev = if (pos > 0) out[pos - 1].toInt() and 0xFF else 0
                    val base = LIT + 0x300 * (((pos and lpMask) shl lc) + (prev ushr (8 - lc)))
                    var sym = 1
                    if (state >= 7) {
                        if (rep0 >= pos) throw IllegalStateException("NJLZ corrupt")
                        var mb = out[pos - rep0 - 1].toInt() and 0xFF
                        while (sym < 0x100) {
                            val mbit = (mb ushr 7) and 1; mb = mb shl 1
                            val b = bit(base + ((1 + mbit) shl 8) + sym); sym = (sym shl 1) or b
                            if (mbit != b) break
                        }
                    }
                    while (sym < 0x100) sym = (sym shl 1) or bit(base + sym)
                    out[pos++] = sym.toByte()
                    state = if (state < 4) 0 else if (state < 10) state - 3 else state - 6
                    continue
                }
                var l: Int
                if (bit(IS_REP + state) != 0) {
                    if (pos == 0) throw IllegalStateException("NJLZ corrupt")
                    if (bit(IS_REP_G0 + state) == 0) {
                        if (bit(IS_REP0_LONG + (state shl 4) + posState) == 0) {
                            state = if (state < 7) 9 else 11
                            out[pos] = out[pos - rep0 - 1]; pos++
                            continue
                        }
                    } else {
                        val dist: Int
                        if (bit(IS_REP_G1 + state) == 0) dist = rep1
                        else {
                            if (bit(IS_REP_G2 + state) == 0) dist = rep2 else { dist = rep3; rep3 = rep2 }
                            rep2 = rep1
                        }
                        rep1 = rep0; rep0 = dist
                    }
                    l = len(REP_LEN, posState)
                    state = if (state < 7) 8 else 11
                } else {
                    rep3 = rep2; rep2 = rep1; rep1 = rep0
                    l = len(LEN, posState)
                    state = if (state < 7) 7 else 10
                    // distance
                    val lenState = if (l < 3) l else 3
                    val slot = tree(POS_SLOT + lenState * 64, 6)
                    rep0 = if (slot < 4) slot else {
                        val nd = (slot ushr 1) - 1
                        var d = (2 or (slot and 1)) shl nd
                        if (slot < 14) d += reverse(POS_SPEC + d - slot, nd)
                        else { d += direct(nd - 4) shl 4; d += reverse(ALIGN, 4) }
                        d
                    }
                    if (rep0 == -1) break   // end marker (only legal at the end; checked below)
                    if (rep0 < 0 || rep0 >= pos || rep0.toLong() >= dictLimit) throw IllegalStateException("NJLZ corrupt")
                }
                l += 2
                if (l > size - pos) throw IllegalStateException("NJLZ corrupt")
                var s = pos - rep0 - 1
                val end = pos + l
                while (pos < end) out[pos++] = out[s++]
            }
            if (pos != size) throw IllegalStateException("NJLZ ended early")
        }
    }
}

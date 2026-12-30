package ir.nojum.calendar.core

/**
 * v13.1.7 size: a small pure-Kotlin LZMA (LZMA1, ".lzma"/"LZMA alone" container) decoder, written from the public-domain
 * LZMA SDK algorithm description (Igor Pavlov). Used for the largest offline assets (places/ir.bin, v12/ne_geo.bin, the Quran
 * texts, …), which are stored in the APK as `<name>.lzma` (tools/size/lzma_assets.py) and decoded ONCE on first use into the
 * app's files dir by [Res] — everything still works offline, nothing is downloaded.
 *
 * Container: props byte (lc + 9·lp + 45·pb), dictionary size (4 bytes LE), uncompressed size (8 bytes LE, must be known),
 * then the range-coded stream. The whole output is one array, which also serves as the dictionary window.
 */
object Lzma {
    private const val TOP = 1 shl 24
    private const val MIN = Int.MIN_VALUE

    fun size(header: ByteArray): Long { var n = 0L; for (i in 0 until 8) n = n or ((header[5 + i].toLong() and 0xFF) shl (8 * i)); return n }

    /**
     * M7: fails EARLY and always with an [java.io.IOException] (callers that only catch IOException handle it): a read past the end of
     * [src] (truncated file) throws at once instead of feeding zeros, and malformed headers / distances are wrapped too.
     * (Measured on the shipped assets: a valid stream never reads past its end — the encoder's flush leaves ≥ 5 spare bytes.)
     */
    @Throws(java.io.IOException::class)
    fun decode(src: ByteArray): ByteArray = try { decodeRaw(src) } catch (e: java.io.IOException) { throw e } catch (e: RuntimeException) {
        throw java.io.IOException(e.message ?: "lzma: corrupt data", e)
    }

    private fun decodeRaw(src: ByteArray): ByteArray {
        require(src.size >= 13) { "lzma: short header" }
        var p = src[0].toInt() and 0xFF
        require(p < 9 * 5 * 5) { "lzma: bad properties" }
        val lc = p % 9; p /= 9; val lp = p % 5; val pb = p / 5
        val outSize = size(src)
        require(outSize in 0..Int.MAX_VALUE.toLong() - 16) { "lzma: unknown or too large size $outSize" }
        val out = ByteArray(outSize.toInt())
        D(src, 13, out, lc, lp, pb).run()
        return out
    }

    private class D(val src: ByteArray, var ip: Int, val out: ByteArray, val lc: Int, val lp: Int, val pb: Int) {
        var range = -1; var code = 0
        fun next(): Int = if (ip < src.size) src[ip++].toInt() and 0xFF else throw java.io.EOFException("lzma: truncated input (${src.size} B)")

        fun bit(pr: ShortArray, i: Int): Int {
            val v = pr[i].toInt(); val bound = (range ushr 11) * v
            val r: Int
            if ((code xor MIN) < (bound xor MIN)) { range = bound; pr[i] = (v + ((2048 - v) ushr 5)).toShort(); r = 0 }
            else { range -= bound; code -= bound; pr[i] = (v - (v ushr 5)).toShort(); r = 1 }
            if ((range xor MIN) < (TOP xor MIN)) { range = range shl 8; code = (code shl 8) or next() }
            return r
        }
        fun direct(n: Int): Int {
            var res = 0
            for (k in 0 until n) {
                range = range ushr 1
                val t = (code - range) ushr 31
                code -= range and (t - 1)
                res = (res shl 1) or (1 - t)
                if ((range xor MIN) < (TOP xor MIN)) { range = range shl 8; code = (code shl 8) or next() }
            }
            return res
        }
        fun tree(pr: ShortArray, off: Int, bits: Int): Int { var m = 1; for (k in 0 until bits) m = (m shl 1) + bit(pr, off + m); return m - (1 shl bits) }
        fun rtree(pr: ShortArray, off: Int, bits: Int): Int { var m = 1; var s = 0; for (k in 0 until bits) { val b = bit(pr, off + m); m = (m shl 1) + b; s = s or (b shl k) }; return s }

        // probability models
        val isMatch = probs(12 shl 4); val isRep = probs(12); val isRepG0 = probs(12); val isRepG1 = probs(12); val isRepG2 = probs(12)
        val isRep0Long = probs(12 shl 4); val posSlot = probs(4 shl 6); val posDec = probs(1 + 114); val align = probs(16)
        val lit = probs(0x300 shl (lc + lp))
        inner class Len { val choice = probs(2); val low = probs(16 shl 3); val mid = probs(16 shl 3); val high = probs(256)
            fun dec(ps: Int): Int = if (bit(choice, 0) == 0) tree(low, ps shl 3, 3) else if (bit(choice, 1) == 0) 8 + tree(mid, ps shl 3, 3) else 16 + tree(high, 0, 8) }
        val len = Len(); val repLen = Len()
        fun probs(n: Int) = ShortArray(n) { 1024 }

        fun run() {
            require(next() == 0) { "lzma: corrupt stream start" }
            for (k in 0 until 4) code = (code shl 8) or next()
            val n = out.size; val psMask = (1 shl pb) - 1; val lpMask = (1 shl lp) - 1
            var state = 0; var rep0 = 0; var rep1 = 0; var rep2 = 0; var rep3 = 0; var pos = 0; var prev = 0
            while (pos < n) {
                val ps = pos and psMask
                if (bit(isMatch, (state shl 4) + ps) == 0) {
                    val base = 0x300 * (((pos and lpMask) shl lc) + (prev ushr (8 - lc)))
                    var sym = 1
                    if (state >= 7) {
                        var mb = out[pos - rep0 - 1].toInt() and 0xFF
                        while (sym < 0x100) {
                            val m = (mb ushr 7) and 1; mb = mb shl 1
                            val b = bit(lit, base + ((1 + m) shl 8) + sym); sym = (sym shl 1) or b
                            if (m != b) { while (sym < 0x100) sym = (sym shl 1) or bit(lit, base + sym); break }
                        }
                    } else while (sym < 0x100) sym = (sym shl 1) or bit(lit, base + sym)
                    out[pos++] = sym.toByte(); prev = sym and 0xFF
                    state = if (state < 4) 0 else if (state < 10) state - 3 else state - 6
                    continue
                }
                var l: Int
                if (bit(isRep, state) == 1) {
                    l = 0
                    if (bit(isRepG0, state) == 0) {
                        if (bit(isRep0Long, (state shl 4) + ps) == 0) { state = if (state < 7) 9 else 11; l = 1 }
                    } else {
                        val dist: Int
                        if (bit(isRepG1, state) == 0) dist = rep1
                        else { if (bit(isRepG2, state) == 0) dist = rep2 else { dist = rep3; rep3 = rep2 }; rep2 = rep1 }
                        rep1 = rep0; rep0 = dist
                    }
                    if (l == 0) { l = 2 + repLen.dec(ps); state = if (state < 7) 8 else 11 }
                } else {
                    rep3 = rep2; rep2 = rep1; rep1 = rep0
                    l = 2 + len.dec(ps); state = if (state < 7) 7 else 10
                    val slot = tree(posSlot, (if (l - 2 < 4) l - 2 else 3) shl 6, 6)
                    if (slot >= 4) {
                        val nd = (slot ushr 1) - 1
                        rep0 = (2 or (slot and 1)) shl nd
                        if (slot < 14) rep0 += rtree(posDec, rep0 - slot, nd)
                        else { rep0 += direct(nd - 4) shl 4; rep0 += rtree(align, 0, 4) }
                        if (rep0 == -1) break   // end-of-stream marker
                    } else rep0 = slot
                }
                if (rep0 < 0 || rep0 >= pos) throw IllegalStateException("lzma: corrupt distance")
                var from = pos - rep0 - 1; val end = minOf(n, pos + l)
                while (pos < end) out[pos++] = out[from++]
                prev = out[pos - 1].toInt() and 0xFF
            }
            if (pos != n) throw IllegalStateException("lzma: stream ended at $pos of $n")
        }
    }
}

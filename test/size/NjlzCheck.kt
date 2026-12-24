import ir.nojum.calendar.core.Lzma
import java.io.File
import java.security.MessageDigest

/** v13.2 size gate: for each (original, packed) pair, the app's own decoder (core/Lzma.kt) must return the original bytes
 *  exactly (SHA-256), and a corrupted stream must be rejected. Args: <orig1> <packed1> [<orig2> <packed2> ...] [--bench] */
fun main(args: Array<String>) {
    val bench = args.contains("--bench"); val a = args.filter { it != "--bench" }
    fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
    var fail = 0
    for (i in a.indices step 2) {
        val o = File(a[i]).readBytes(); val pk = File(a[i + 1]).readBytes()
        val t0 = System.nanoTime(); val d = Lzma.decode(pk); val ms = (System.nanoTime() - t0) / 1e6
        val ok = sha(d) == sha(o)
        var bms = ""
        if (bench) {
            repeat(3) { Lzma.decode(pk) }
            val t1 = System.nanoTime(); repeat(3) { Lzma.decode(pk) }; val lz = (System.nanoTime() - t1) / 3e6
            val def = java.io.ByteArrayOutputStream().also { bo -> java.util.zip.DeflaterOutputStream(bo, java.util.zip.Deflater(9)).use { it.write(o) } }.toByteArray()
            repeat(3) { java.util.zip.InflaterInputStream(def.inputStream()).readBytes() }
            val t2 = System.nanoTime(); repeat(3) { java.util.zip.InflaterInputStream(def.inputStream()).readBytes() }; val inf = (System.nanoTime() - t2) / 3e6
            bms = " warm: lzma %.1f ms, inflate %.1f ms".format(lz, inf)
        }
        println("${if (ok) "OK  " else "FAIL"} ${a[i]} ${o.size} -> ${pk.size} (first decode %.1f ms)$bms".format(ms))
        if (!ok) fail++
        // corruption must be detected (CRC or structure), never returned as data
        val bad = pk.copyOf(); bad[22 + (bad.size - 22) / 2] = (bad[22 + (bad.size - 22) / 2].toInt() xor 0x5A).toByte()
        val caught = try { Lzma.decode(bad); false } catch (_: Throwable) { true }
        if (!caught) { println("FAIL corruption not detected: ${a[i + 1]}"); fail++ }
    }
    println(if (fail == 0) "NJLZ PASS (${a.size / 2} files)" else "NJLZ FAIL ($fail)")
    if (fail != 0) System.exit(1)
}

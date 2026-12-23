package ir.nojum.calendar.core

import java.io.File
import java.io.InputStream

/** Asset access shared by pure modules. JVM default reads ./assets (or -Dnj.assets); Android sets [provider]. */
object Res {
    @JvmStatic
    var provider: (String) -> InputStream = { p -> File(System.getProperty("nj.assets") ?: "assets", p).inputStream() }
    /** v13.2 size: decoder for assets the APK ships packed as «name.lz» (NJLZ, core/Lzma.kt; list in tools/size/njlz_list.txt).
     *  Set by the app next to [provider]; null on the JVM, where the repo's unpacked assets are read. A packed asset is opened
     *  under its ORIGINAL name: when «path» is missing, «path.lz» is decoded (exact original bytes, CRC-checked). */
    @JvmStatic
    var unpack: ((InputStream) -> InputStream)? = null
    fun open(path: String): InputStream {
        IoWatch.io("asset:" + path)
        val u = unpack ?: return provider(path)
        return try { provider(path) } catch (e: java.io.FileNotFoundException) {
            val packed = try { provider("$path.lz") } catch (_: java.io.FileNotFoundException) { throw e }
            u(packed)
        }
    }
    fun bytes(path: String): ByteArray = open(path).use { it.readBytes() }
    fun text(path: String): String = String(bytes(path), Charsets.UTF_8)
}

/** #100: records disk IO performed on the UI thread (set [main]); used by the JVM open-perf gate and the on-device crash/diag log. */
object IoWatch {
    @JvmStatic @Volatile var main: Thread? = null
    @JvmField val hits: MutableList<String> = java.util.Collections.synchronizedList(ArrayList())
    @JvmStatic fun io(what: String) { if (main != null && Thread.currentThread() === main) { if (hits.size < 200) hits.add(what) } }
}

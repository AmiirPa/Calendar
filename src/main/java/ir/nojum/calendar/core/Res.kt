package ir.nojum.calendar.core

import java.io.File
import java.io.InputStream

/** Asset access shared by pure modules. JVM default reads /workspace/work/nj/assets; Android sets [provider]. */
object Res {
    @JvmStatic
    var provider: (String) -> InputStream = { p -> File(System.getProperty("nj.assets") ?: "/workspace/work/nj/assets", p).inputStream() }
    fun open(path: String): InputStream { IoWatch.io("asset:" + path); return provider(path) }
    fun bytes(path: String): ByteArray = open(path).use { it.readBytes() }
    fun text(path: String): String = String(bytes(path), Charsets.UTF_8)
}

/** #100: records disk IO performed on the UI thread (set [main]); used by the JVM open-perf gate and the on-device crash/diag log. */
object IoWatch {
    @JvmStatic @Volatile var main: Thread? = null
    @JvmField val hits: MutableList<String> = java.util.Collections.synchronizedList(ArrayList())
    @JvmStatic fun io(what: String) { if (main != null && Thread.currentThread() === main) { if (hits.size < 200) hits.add(what) } }
}

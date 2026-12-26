package ir.nojum.calendar.core

import java.io.File
import java.io.InputStream

/** Asset access shared by pure modules. JVM default reads ./assets (or -Dnj.assets); Android sets [provider]. */
object Res {
    @JvmStatic
    var provider: (String) -> InputStream = { p -> File(System.getProperty("nj.assets") ?: "assets", p).inputStream() }
    fun open(path: String): InputStream {
        IoWatch.io("asset:" + path)
        if (path in LZ) {   // a plain asset of the same name wins (a regenerated data file is never shadowed by a stale .lzma)
            try { return provider(path) } catch (e: java.io.IOException) { return lzOpen(path) ?: throw e }
        }
        return provider(path)
    }

    /** v13.1.7 size: assets stored LZMA-compressed as `<path>.lzma` (tools/size/lzma_assets.py). The two big ones ([LZ_DISK]:
     *  ir.bin ≈ 0.3 s and ne_geo.bin ≈ 0.16 s to decode on a desktop JVM) are decoded once on first use into [lzDir] (the app's
     *  files dir, per versionCode) and read from there afterwards; the rest (Quran texts, extra occasions, ephemeris tables, …: ≤ ~0.2 s) are
     *  decoded in memory on each first read, so they cost no disk space. Without a dir (JVM tests) everything decodes in memory. */
    @JvmField val LZ: Set<String> = hashSetOf("places/ir.bin", "v12/ne_geo.bin", "geo/world50.bin", "feat/coast.bin",
        "quran/ar.txt", "quran/quran-uthmani.txt", "quran/fa_ansarian.txt", "quran/fa_fooladvand.txt", "quran/fa_ghomshei.txt", "quran/fa_makarem.txt",
        "v121/occ_extra.tsv", "v12/tzdb.bin", "astro/elpmpp02.bin", "astro/vsop87d.bin", "v121/hip_ext.tsv", "feat/world_holidays.txt",
        "feat/world_holidays_fa.tsv", "astro/stars.bin", "v12/shrines.bin")
    @JvmField val LZ_DISK: Set<String> = hashSetOf("places/ir.bin", "v12/ne_geo.bin")
    @JvmStatic @Volatile var lzDir: File? = null
    /** first-use decode times (ms) for the diagnostics page / size report */
    @JvmField val lzLog: MutableList<String> = java.util.Collections.synchronizedList(ArrayList())
    private val lzLock = Any()
    private fun lzOpen(path: String): InputStream? {
        val dir = if (path in LZ_DISK) lzDir else null
        val f = dir?.let { File(it, path.replace('/', '_')) }
        if (f != null && f.isFile && f.length() > 0) return f.inputStream()
        val packed = try { provider("$path.lzma").use { it.readBytes() } } catch (_: Throwable) { return null }
        synchronized(lzLock) {
            if (f != null && f.isFile && f.length() == Lzma.size(packed)) return f.inputStream()
            val t0 = System.nanoTime(); val raw = Lzma.decode(packed)
            lzLog.add("$path ${packed.size}→${raw.size} B ${(System.nanoTime() - t0) / 1_000_000} ms")
            if (f != null) try {
                f.parentFile?.mkdirs(); val tmp = File(f.path + ".tmp"); tmp.writeBytes(raw)
                if (!tmp.renameTo(f)) tmp.delete()
            } catch (_: Throwable) {}
            return java.io.ByteArrayInputStream(raw)
        }
    }
    /** Points the decode cache at [base]/lz/[tag] and removes caches of other app versions. */
    @JvmStatic fun lzCache(base: File, tag: String) {
        val root = File(base, "lz"); lzDir = File(root, tag)
        try { root.listFiles()?.forEach { if (it.name != tag) it.deleteRecursively() } } catch (_: Throwable) {}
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

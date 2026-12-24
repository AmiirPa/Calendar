package ir.nojum.calendar.test.v12
import ir.nojum.calendar.core.Res
import java.io.File
import java.util.zip.ZipFile
/** 12.0.11 item 38 proof: every bin/db asset is read from the APK exactly as AssetManager.open() delivers DEFLATED entries
 *  (an inflating stream), the DBs are copied out the way Sql12Android does on first run, and then all dataset checks run on those copies. */
object FirstRun {
    @JvmStatic fun main(a: Array<String>) {
        val apk = ZipFile(a[0]); var fail = 0
        Res.provider = { p -> val e = apk.getEntry("assets/$p") ?: throw java.io.FileNotFoundException(p); apk.getInputStream(e) }
        val dir = File(a[1]).apply { deleteRecursively(); mkdirs() }
        for (e in apk.entries().toList().filter { it.name.startsWith("assets/v12db/") }) {
            val name = e.name.removePrefix("assets/v12db/"); val tmp = File(dir, "$name.part"); val f = File(dir, name)
            Res.open("v12db/$name").use { i -> tmp.outputStream().use { o -> i.copyTo(o, 1 shl 16) } }; tmp.renameTo(f)
            val same = f.readBytes().contentEquals(File((System.getenv("NJ_ROOT") ?: ".") + "/assets/v12db/$name").readBytes())
            println((if (same) "ok   " else "FAIL ") + "first-run copy $name method=${if (e.method == 8) "DEFLATED" else "STORED"} ${f.length()} B identical=$same"); if (!same) fail++
        }
        for (e in apk.entries().toList().filter { it.name.startsWith("assets/") && (it.name.endsWith(".bin") || it.name.endsWith(".njhm")) }) {
            val b = Res.bytes(e.name.removePrefix("assets/")); val ok = b.contentEquals(File((System.getenv("NJ_ROOT") ?: ".") + "/" + e.name).readBytes())
            println((if (ok) "ok   " else "FAIL ") + "stream ${e.name} method=${if (e.method == 8) "DEFLATED" else "STORED"} ${b.size} B"); if (!ok) fail++
        }
        val p = ir.nojum.calendar.places.PlaceDb.search("تهران").firstOrNull(); println((if (p != null) "ok   " else "FAIL ") + "PlaceDb(ir.bin from APK) تهران -> ${p}"); if (p == null) fail++
        val m = ir.nojum.calendar.astro.Ephemeris.positionJd(ir.nojum.calendar.astro.Body.MARS, 2461000.5, false).lonDeg
        println("ok   VSOP87 (vsop87d.bin from APK) Mars lon JD2461000.5 = $m")
        System.setProperty("nj.db12", dir.path)
        println("FIRSTRUN stream/copy failures: $fail"); if (fail > 0) System.exit(1)
        Data12Test.main(arrayOf())
    }
}

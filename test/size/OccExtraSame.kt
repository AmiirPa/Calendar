import ir.nojum.calendar.core.Lzma
import ir.nojum.calendar.core.Res
import ir.nojum.calendar.gfx.ui.feat9.ExtraOccData
import ir.nojum.calendar.gfx.ui.feat.QuranData
import java.security.MessageDigest
import java.util.zip.ZipFile

/** v13.2 size: the changed readers give the same data from the APK (NJLZ) as from the repo. Args: repo | apk <path>.
 *  Prints a SHA-256 over every parsed supplementary-occasion row (ExtraOccData.load, now reading occ_extra.tsv(.lz)) and over the
 *  Quran display text, search text and all four translations; run once per mode and compare. */
fun main(a: Array<String>) {
    if (a[0] == "apk") { val z = ZipFile(a[1]); Res.provider = { p -> z.getEntry("assets/$p")?.let { z.getInputStream(it) } ?: throw java.io.FileNotFoundException(p) }; Res.unpack = { Lzma.stream(it) } }
    val md = MessageDigest.getInstance("SHA-256")
    val rows = ExtraOccData.load()
    for (e in rows) md.update(listOf(e.id, e.ty, e.year, e.month, e.day, e.tekrar, e.tartib, e.paths.joinToString("¦"), e.event, e.dsc, e.manba, e.flag).joinToString("\t").plus("\n").toByteArray())
    val occ = md.digest().joinToString("") { "%02x".format(it) }
    val q = MessageDigest.getInstance("SHA-256")
    (QuranData.uthmani() + QuranData.arabic() + QuranData.TRANS.mapNotNull { QuranData.trans(it.second) }.flatten()).forEach { q.update(it.toByteArray()); q.update(10) }
    println("rows=${rows.size} occ=$occ quran=${q.digest().joinToString("") { "%02x".format(it) }}")
}

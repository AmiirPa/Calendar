import ir.nojum.calendar.core.Lzma
import ir.nojum.calendar.core.Res
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

/** v13.2 size gate: reads EVERY repo asset through the app's own asset layer (Res.open + Res.unpack = Lzma.stream, exactly as
 *  NjApp.wire sets them) from the built APK, and requires the bytes to equal the repo file (SHA-256). Packed «.lz» entries are
 *  therefore decoded by the shipped decoder. Args: <apk> <repo assets dir> [path=alias ...] (alias: occ_extra.tsv.gz=occ_extra.tsv,
 *  compared with the gunzipped repo file). Files deliberately not shipped are listed in tools/size/not_shipped.txt. */
fun main(args: Array<String>) {
    val apk = ZipFile(args[0]); val repo = File(args[1])
    val alias = args.drop(2).associate { it.substringBefore('=') to it.substringAfter('=') }
    val notShipped = File(repo.parentFile, "tools/size/not_shipped.txt").takeIf { it.exists() }?.readLines()?.map { it.substringBefore('#').trim() }?.filter { it.isNotEmpty() }?.toSet() ?: emptySet()
    Res.provider = { p -> val e = apk.getEntry("assets/$p") ?: throw java.io.FileNotFoundException(p); apk.getInputStream(e) }
    Res.unpack = { s -> Lzma.stream(s) }
    fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
    var ok = 0; var fail = 0; var packed = 0
    repo.walkTopDown().filter { it.isFile }.sortedBy { it.path }.forEach { f ->
        val rel = f.relativeTo(repo).path
        if (rel in notShipped) { if (apk.getEntry("assets/$rel") != null || apk.getEntry("assets/$rel.lz") != null) { println("FAIL $rel should not ship"); fail++ }; return@forEach }
        val name = alias[rel] ?: rel
        val want = if (name != rel) java.util.zip.GZIPInputStream(f.inputStream()).use { it.readBytes() } else f.readBytes()
        val got = try { Res.bytes(name) } catch (t: Throwable) { println("FAIL $rel: ${t.message}"); fail++; return@forEach }
        if (apk.getEntry("assets/$name") == null) packed++
        if (sha(got) == sha(want)) ok++ else { println("FAIL $rel: bytes differ"); fail++ }
    }
    println("Res/APK identity: $ok identical (${packed} through NJLZ), $fail failed")
    if (fail != 0) System.exit(1)
}

package fanamestest

import ir.nojum.calendar.places.PlaceDb
import ir.nojum.calendar.places.PlaceRelPos
import ir.nojum.calendar.places.PlaceText
import java.io.File

// v12.0.13 #55/#61/#62 golden tests. Run: tools12/fa_names/test_kt.sh  (uses tools12/fa_names/out/* as assets)
var fails = 0
fun check(ok: Boolean, msg: String) { if (!ok) { println("FAIL $msg"); fails++ } }
fun main() {
    val T = (System.getenv("NJ_ROOT") ?: ".") + "/test/places/"
    // 1. sourced Persian names + old spelling still finds the place
    var n = 0
    File(T + "golden_fa_names.tsv").forEachLine { l ->
        if (l.startsWith("#")) return@forEachLine
        val c = l.split('\t'); val p = PlaceDb.byId(c[0].toLong())
        check(p != null && p.nameFa == c[1], "name ${c[0]} expected «${c[1]}» got «${p?.nameFa}»")
        if (p != null && c[2].isNotEmpty()) check(PlaceDb.search(c[2], 50, scope = PlaceDb.Scope.IRAN).any { it.id == p.id }, "old spelling «${c[2]}» no longer finds ${c[0]}")
        n++
    }
    println("fa names checked: $n")
    check(PlaceDb.countries().first { it.code == "PL" }.nameFa == "لهستان", "Poland must be «لهستان» (was «اتریش»)")
    // 2. relative position: Kotlin port == Python reference
    var m = 0
    File(T + "golden_relpos.tsv").forEachLine { l ->
        if (l.startsWith("#")) return@forEachLine
        val c = l.split('\t'); val p = PlaceDb.byId(c[0].toLong())!!
        val r = PlaceRelPos.describe(p)!!
        check(r.decimal == c[2], "decimal ${c[0]}: ${r.decimal} != ${c[2]}")
        check(r.dms == c[3], "dms ${c[0]}: ${r.dms} != ${c[3]}")
        check(r.position == c[4], "position ${c[0]}:\n  kt ${r.position}\n  py ${c[4]}")
        check(r.neighboursText == c[5], "neighbours ${c[0]}:\n  kt ${r.neighboursText}\n  py ${c[5]}")
        m++
    }
    println("relpos checked: $m")
    val t0 = System.nanoTime(); repeat(50) { PlaceRelPos.describe(PlaceDb.byId(112931)!!) }
    println("describe(Tehran) avg %.1f ms".format((System.nanoTime() - t0) / 50 / 1e6))
    println(if (fails == 0) "ALL PASS" else "FAILURES: $fails")
    if (fails > 0) System.exit(1)
}

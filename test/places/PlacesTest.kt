package placestest

import ir.nojum.calendar.places.PlaceDb
import ir.nojum.calendar.places.PlaceKind
import ir.nojum.calendar.places.PlaceText
import java.io.File

var fails = 0
fun check(ok: Boolean, msg: String) { println((if (ok) "PASS " else "FAIL ") + msg); if (!ok) fails++ }

fun main() {
    // ---------- 1. load time ----------
    val t0 = System.nanoTime()
    val ir = PlaceDb.iran
    val t1 = System.nanoTime()
    val w = PlaceDb.world
    val t2 = System.nanoTime()
    println("load ir.bin: %.0f ms (%d places), world.bin: %.0f ms (%d places)".format((t1 - t0) / 1e6, ir.count, (t2 - t1) / 1e6, w.count))

    // ---------- 2. normalization parity with builder (norm.py) ----------
    var nOk = 0; var nAll = 0
    File((System.getenv("NJ_ROOT") ?: ".") + "/test/places/golden_norm.tsv").forEachLine { l ->
        val f = l.split('\t'); if (f.size < 5) return@forEachLine
        nAll++
        val got = listOf(PlaceText.faKey(f[0]), PlaceText.latKey(f[0]), PlaceText.skelLat(f[0]), PlaceText.skelFa(f[0]))
        if (got == f.subList(1, 5)) nOk++ else if (nAll - nOk <= 5) println("  norm mismatch '${f[0]}': py=${f.subList(1, 5)} kt=$got")
    }
    check(nOk == nAll, "normalization parity Kotlin vs builder: $nOk/$nAll")

    // ---------- 3. search correctness ----------
    fun top(q: String, prov: String? = null) = PlaceDb.search(q, 5, province = prov?.let { PlaceDb.province(it) })
    fun expectTop(q: String, name: String, prov: String? = null) {
        val r = top(q, prov)
        val ok = r.isNotEmpty() && (r[0].nameFa == name || r[0].nameEn == name)
        check(ok, "search '$q'${prov?.let { " in $it" } ?: ""} -> ${r.take(3).map { "${it.displayName}/${it.kind}/${it.province}/${it.country}" }}")
    }
    expectTop("تهران", "تهران")
    expectTop("تهر", "تهران")
    expectTop("شيراز", "شیراز")              // Arabic yeh
    expectTop("كرمانشاه", "کرمانشاه")         // Arabic kaf
    expectTop("مشهد", "مشهد")
    expectTop("اصفهان", "اصفهان")
    expectTop("قم", "قم")
    expectTop("tehran", "تهران")
    expectTop("isfahan", "اصفهان")
    expectTop("esfahan", "اصفهان")
    expectTop("mashad", "مشهد")              // Finglish misspelling via skeleton
    expectTop("ابیانه", "ابیانه")
    expectTop("abyaneh", "ابیانه")
    expectTop("ماسوله", "ماسوله")
    expectTop("کندوان", "کندوان", "آذربایجان شرقی")
    expectTop("london", "London")
    expectTop("لندن", "لندن")
    expectTop("istanbul", "Istanbul")
    expectTop("نجف", "نجف")
    run {
        val a = PlaceDb.search("حسین‌آباد", 50); val b = PlaceDb.search("حسين اباد", 50); val c = PlaceDb.search("hoseinabad", 50)
        check(a.map { it.id } == b.map { it.id } && a.size == 50, "ZWNJ/space/Arabic-yeh variants give identical results (${a.size})")
        check(c.count { it.nameFa.startsWith("حسین") } >= 25, "Finglish 'hoseinabad' finds حسین‌آباد villages (${c.count { it.nameFa.startsWith("حسین") }}/50)")
    }
    run {
        val p = PlaceDb.province("فارس")!!
        val r = PlaceDb.search("آباد", 100, province = p)
        check(r.isNotEmpty() && r.all { it.province == "فارس" }, "province filter: 'آباد' in فارس -> ${r.size} hits, all in فارس")
    }

    // ---------- 4. admin browsing ----------
    val provs = PlaceDb.provinces()
    check(provs.size == 31, "provinces() = ${provs.size}: ${provs.take(6).map { it.nameFa }}…")
    val nCounties = provs.sumOf { PlaceDb.counties(it).size }
    check(nCounties == 484, "counties total = $nCounties")
    val teh = PlaceDb.province("Tehran")!!
    val shem = PlaceDb.counties(teh).first { it.nameFa == "شمیرانات" }
    val inShem = PlaceDb.placesIn(shem)
    check(inShem.any { it.nameFa == "تجریش" } && inShem.any { it.nameFa == "فشم" }, "placesIn(شمیرانات) = ${inShem.size} places, has تجریش & فشم")

    // ---------- 5. reference coordinates (Wikidata P625) ----------
    data class Ref(val q: String, val prov: String, val lat: Double, val lon: Double, val src: String)
    val refs = listOf(
        Ref("ابیانه", "اصفهان", 33.585278, 51.592222, "Q336409"),
        Ref("ماسوله", "گیلان", 37.155, 48.989722, "Q862310"),
        Ref("کندوان", "آذربایجان شرقی", 37.795, 46.248611, "Q1818028"),
        Ref("ماخونیک", "خراسان جنوبی", 32.456667, 60.408333, "Q6739444"),
        Ref("پالنگان", "کردستان", 35.0675, 46.603889, "Q5858551"),
        Ref("اصفهک", "خراسان جنوبی", 33.388056, 57.191944, "Q5726158"),
        Ref("خرانق", "یزد", 32.346111, 54.665833, "Q2626865"),
        Ref("فیلبند", "مازندران", 36.153333, 52.528611, "Q5720718"),
        Ref("ورکانه", "همدان", 34.6769, 48.6192, "Q3663520"),
        Ref("نیاسر", "اصفهان", 33.972778, 51.148889, "Q4359629"),
        Ref("سرآقاسید", "چهارمحال و بختیاری", 32.659167, 49.864444, "Q5363556"),
        Ref("انجدان", "مرکزی", 33.978611, 50.032222, "Q551374"),
        Ref("تهران", "تهران", 35.689167, 51.388889, "Q3616"),
        Ref("مشهد", "خراسان رضوی", 36.31, 59.599722, "Q121157"),
    )
    // note: Wikidata Q1013465 / UNESCO 1423 give 30.168,55.376 for Maymand = centroid of the 4954-ha cultural landscape,
    // not the village; OSM and GeoNames both put the village 6.8 km N (30.2295,55.3756). Printed for info only.
    PlaceDb.search("میمند", 5, province = PlaceDb.province("کرمان")).firstOrNull { it.county == "شهربابک" }?.let {
        println("INFO Maymand village: %.4f,%.4f (%.1f km from landscape centroid)".format(it.lat, it.lon, it.distanceKm(30.168056, 55.375556))) }
    for (r in refs) {
        val hits = PlaceDb.search(r.q, 10, province = PlaceDb.province(r.prov))   // name or alternate name match
        val best = hits.minByOrNull { it.distanceKm(r.lat, r.lon) }
        val d = best?.distanceKm(r.lat, r.lon) ?: -1.0
        check(best != null && d < 3.0, "ref ${r.q} (${r.prov}, Wikidata ${r.src}): %.2f km off, elev=%s pop=%s county=%s approx=%s".format(d, best?.elevation, best?.population, best?.county, best?.approximate))
    }

    // ---------- 6. nearest ----------
    val n1 = PlaceDb.nearest(35.6997, 51.3380, 3)   // Azadi tower, Tehran
    check(n1.isNotEmpty() && n1[0].distanceKm < 5, "nearest(Azadi tower) = ${n1.map { "${it.place.displayName} %.1fkm".format(it.distanceKm) }}")
    val nc = PlaceDb.nearestCity(35.6997, 51.3380)
    check(nc?.place?.nameFa == "تهران", "nearestCity(Azadi tower) = ${nc?.place?.displayName}")
    val n2 = PlaceDb.nearest(41.0082, 28.9784, 1)   // Istanbul
    check(n2.isNotEmpty() && n2[0].place.countryCode == "TR", "nearest(Istanbul) = ${n2.map { "${it.place.displayName}/${it.place.tz} %.1fkm".format(it.distanceKm) }}")
    val n3 = PlaceDb.nearest(37.1550, 48.9897, 1)  // Masuleh
    check(n3.isNotEmpty() && n3[0].place.nameFa == "ماسوله", "nearest(Masuleh coords) = ${n3.map { "${it.place.displayName} %.2fkm".format(it.distanceKm) }}")
    val n4 = PlaceDb.nearest(-33.8688, 151.2093, 1)  // Sydney
    check(n4.isNotEmpty() && n4[0].place.countryCode == "AU", "nearest(Sydney) = ${n4.map { "${it.place.displayName}/${it.place.tz}" }}")
    val n5 = PlaceDb.nearest(64.85, -147.7, 1) // Fairbanks (high latitude)
    check(n5.isNotEmpty() && n5[0].place.countryCode == "US", "nearest(Fairbanks) = ${n5.map { "${it.place.nameEn} %.1fkm".format(it.distanceKm) }}")

    // ---------- 7. byId ----------
    val th = PlaceDb.search("تهران", 1)[0]
    check(PlaceDb.byId(th.id) == th, "byId(${th.id}) round-trip")
    val lon = PlaceDb.search("london", 1)[0]
    check(PlaceDb.byId(lon.id) == lon, "byId(world ${lon.id}) round-trip")

    // ---------- 8. speed ----------
    val qs = listOf("ت", "تهر", "حسین", "آباد", "علی آباد", "قلعه", "ده", "kar", "abad", "hosein", "shah", "new york", "سر", "کوه",
        "مشهد", "z", "ب", "گل", "m", "rud", "اسلام", "چشمه", "Lond", "paris", "بندر", "deh", "qal", "شهرک")
    repeat(3) { for (q in qs) PlaceDb.search(q, 20) }   // warm-up
    val times = qs.map { q -> val s = System.nanoTime(); repeat(5) { PlaceDb.search(q, 20) }; (System.nanoTime() - s) / 5e6 }
    println("search latency over ${qs.size} queries (ir+world, limit 20): avg %.1f ms, max %.1f ms (%s)".format(times.average(), times.max(), qs[times.indexOf(times.max())]))
    check(times.max() < 150, "search max latency < 150 ms on JVM")
    val ns = System.nanoTime(); var cnt = 0
    for (i in 0 until 2000) { val lat = 25.5 + (i * 7919 % 1400) / 100.0; val lon = 44.5 + (i * 104729 % 1900) / 100.0; cnt += PlaceDb.nearest(lat, lon, 1).size }
    println("nearest(): %.3f ms/query (2000 random points in Iran, %d found)".format((System.nanoTime() - ns) / 2000e6, cnt))

    // ---------- 9. counts ----------
    var fa = 0; var approx = 0; var ele = 0; var pop = 0; val kinds = IntArray(7)
    for (r in 0 until ir.count) { if (ir.nameFa(r).isNotEmpty()) fa++; if (ir.approx(r)) approx++; if (ir.pop(r) >= 0) pop++; kinds[ir.kindOrd(r)]++ }
    println("ir.bin: ${ir.count} places, Persian names $fa, approx $approx, with population $pop, kinds ${PlaceKind.values().zip(kinds.toList())}")
    var wfa = 0; for (r in 0 until w.count) if (w.nameFa(r).isNotEmpty()) wfa++
    println("world.bin: ${w.count} places, Persian names $wfa, countries ${PlaceDb.countries().size}")
    check(wfa == w.count, "v11: every foreign place has a Persian name ($wfa/${w.count})")

    // ---------- 10. v11 bilingual names + both-script search ----------
    val lf = PlaceDb.search("لندن", 3).firstOrNull()
    check(lf != null && lf.nameEn == "London" && lf.countryCode == "GB", "search 'لندن' -> ${lf?.displayName}/${lf?.countryCode}")
    val ll = PlaceDb.search("London", 3).firstOrNull()
    check(ll != null && ll.nameFa == "لندن" && ll.countryCode == "GB", "search 'London' -> ${ll?.nameFa}/${ll?.countryCode}")
    check(ll?.displayName == "\u2068لندن\u2069 | \u2068London\u2069", "displayName isolates «لندن | London»")
    for ((q, en) in listOf("پاریس" to "Paris", "Paris" to "Paris", "استانبول" to "Istanbul", "توکیو" to "Tokyo", "نیویورک" to "New York City")) {
        val r = PlaceDb.search(q, 5, scope = PlaceDb.Scope.WORLD).firstOrNull()
        check(r != null && r.nameEn == en, "world search '$q' -> ${r?.nameFa} | ${r?.nameEn}")
    }
    // transliterated sample: Persian query finds it, Latin query finds it, flag + subtitle set
    var tOk = 0; var tAll = 0
    File((System.getenv("NJ_ROOT") ?: ".") + "/docs/places_translit.tsv").readLines().drop(1).filterIndexed { i, _ -> i % 4000 == 0 }.forEach { l ->
        val f = l.split('\t'); val id = f[0].toLong(); tAll++
        val byFa = PlaceDb.search(f[3], 20, scope = PlaceDb.Scope.WORLD).any { it.id == id }
        val byEn = PlaceDb.search(f[2], 20, scope = PlaceDb.Scope.WORLD).any { it.id == id }
        val p = PlaceDb.byId(id)
        if (byFa && byEn && p != null && p.transliterated && p.subtitleFa.endsWith("آوانگاری")) tOk++ else if (tAll - tOk <= 5) println("   translit miss: $l fa=$byFa en=$byEn")
    }
    println("transliterated sample found in both scripts: $tOk/$tAll")
    check(tOk >= tAll * 9 / 10, "transliterated names searchable in both scripts (>=90 % of sample; common names can rank below 20 namesakes)")
    println(if (fails == 0) "ALL PASS" else "FAILURES: $fails")
}

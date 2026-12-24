package ir.nojum.calendar.test.v12

import ir.nojum.calendar.places.*
import java.io.File

/** v12 data integration test: normalizer vectors (assets_v12/validation/norm_vectors.tsv) + every shipped dataset. */
object Data12Test {
    @JvmStatic fun main(a: Array<String>) {
        var fail = 0
        fun check(c: Boolean, m: String) { if (!c) { fail++; println("FAIL $m") } else println("ok   $m") }
        // 1. normalizer: every vector
        var n = 0; var bad = 0
        File((System.getenv("NJ_ROOT") ?: ".") + "/assets_v12/validation/norm_vectors.tsv").forEachLine { l -> val p = l.split('\t'); if (p.size >= 2) { n++; if (NjNorm.norm(p[0]) != p[1]) { bad++; if (bad < 5) println("  norm mismatch: ${p[0]} -> ${NjNorm.norm(p[0])} want ${p[1]}") } } }
        check(bad == 0 && n > 29000, "NjNorm: $n vectors, $bad mismatches")
        check(NjNorm.norm("خرم\u200cآباد") == "خرم اباد" && NjNorm.norm("كرمانشاه") == "کرمانشاه", "NjNorm samples")
        Sql12.backend = SqlJvm(System.getProperty("nj.db12") ?: (System.getenv("NJ_ROOT") ?: ".") + "/assets/v12db")
        // 2. places
        fun top(q: String) = Places12.search(q).firstOrNull()
        check(top("تهران")?.cc == "IR", "places: تهران -> ${top("تهران")?.display}")
        check(top("مشه")?.name?.contains("Mashhad") == true, "places: مشه -> ${top("مشه")?.name}")
        check(top("kerbala")?.cc == "IQ", "places: kerbala -> ${top("kerbala")?.name}")
        check(top("constantinople")?.name == "Istanbul", "places: constantinople -> ${top("constantinople")?.name}")
        check(Places12.count() == 279701L, "places_lite count ${Places12.count()}")
        // 3. binaries
        check(Data12.shrines.size == 343, "shrines ${Data12.shrines.size}")
        check(Data12.constellations.second.size == 88, "const88 ${Data12.constellations.second.size}")
        check(Data12.geo["sea"]?.size == 8, "ne_geo seas ${Data12.geo["sea"]?.size}")
        val cas = Data12.geo["sea"]!!.minByOrNull { Data12.nearest(35.6892, 51.389, it).km }!!
        check(cas.nameFa.contains("خزر") || cas.nameEn.contains("Caspian"), "Tehran nearest sea ${cas.nameFa} ${"%.0f".format(Data12.nearest(35.6892, 51.389, cas).km)} km")
        check(Data12.countryAt(32.616, 44.024)?.code == "IQ", "Karbala in IQ")
        val d = Data12.declination(35.6892, 51.389, 2026.9)
        check(d != null && Math.abs(d - 4.97) < 0.1, "WMM Tehran D=${d}")
        val tz = Data12.tz!!.zone("Asia/Tehran")!!
        check(tz.offsetAt(1795000000L) == 12600, "tzdb Tehran 2026 offset ${tz.offsetAt(1795000000L)}")
        val h = Data12.hist!!
        fun at(y: Int) = h.recordsAt(y).filter { r -> r.type == 0 && 51.39 >= r.minLon && 51.39 <= r.maxLon && 35.69 >= r.minLat && 35.69 <= r.maxLat }
            .firstOrNull { r -> Data12.nearest(35.69, 51.39, GeoFeature(r.minLon, r.minLat, r.maxLon, r.maxLat, "", "", "", h.geometry(r))).inside }?.let { Data12.histNameFa(h.names[it.nameIdx]) }
        for (y in listOf(-500, 1000, 1600, 1900)) println("     hist $y: ${at(y)}")
        val buy = h.names.filter { it.nameEn.lowercase().contains("buyid") }
        check(buy.isNotEmpty() && buy.all { Data12.histNameFa(it) == "آل بویه" }, "Buyid override (${buy.size} names)")
        // 4. texts
        val gh = Sql12.q("quran.sqlite", "SELECT COUNT(*) FROM fa_ghomshei")[0][0] as Number
        check(gh.toInt() == 6236, "Ghomshei ayas $gh")
        val ms = Sql12.q("mafatih.sqlite", "SELECT COUNT(*) FROM section")[0][0] as Number
        check(ms.toInt() == 81, "mafatih sections $ms")
        val wk = Sql12.q("occasions_wiki.sqlite", "SELECT a.title FROM event_article e JOIN article a ON a.id=e.article WHERE e.event_id=269")
        check(wk.any { it[0] == "محیط\u200cبان" }, "wiki: event 269 -> محیط‌بان")
        println(if (fail == 0) "DATA12 PASS" else "DATA12 FAIL $fail")
    }
}

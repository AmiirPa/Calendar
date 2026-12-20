package ir.nojum.calendar.saad

import kotlin.math.*

/* ======================================= self-check ======================================= */

/**
 * آزمون خودکار: سه بررسی اصلی + بررسی‌های تقویم؛ با مسیر ref.json (ساخته‌ی pyephem) دقت را هم می‌سنجد.
 * Run: kotlinc SaadCalendar.kt -include-runtime -d saad.jar && java -cp saad.jar ir.saad.calendar.SaadSelfCheck [ref.json]
 */
object SaadSelfCheck {
    /** test fixture only (not part of the API, no book source) */
    private val LEGACY_V51 = MomentFilter(setOf(Sky.JUPITER, Sky.VENUS), false, 2.0, true, true, true, setOf(7))
    private var fails = 0
    private fun check(name: String, ok: Boolean, detail: String) { if (!ok) fails++; println((if (ok) "PASS " else "FAIL ") + name + " — " + detail) }

    @JvmStatic fun main(args: Array<String>) {
        val pl = SaadCalendar.PLACES[0]; val L = java.util.Locale.US
        // 1) 30 Azar 1405, Jupiter hour, best moment
        val j1 = Cal.jalaliToJdn(1405, 9, 30); val d1 = SaadCalendar.day(j1, pl)
        val ms = d1.moments(LEGACY_V51)
        val m1 = ms.firstOrNull { it.hour.planet == Sky.JUPITER && SaadCalendar.hm(it.hour.start) == "14:41" }
        check("1 · 1405/09/30 Jupiter-hour moment", m1 != null && SaadCalendar.hmR(m1.jd) == "14:45" && SaadCalendar.hm(m1.from) == "14:41" && SaadCalendar.hm(m1.to) == "14:50",
            Cal.jdnToGregorian(j1).joinToString("-") + " hijri " + d1.hijri.d + "/" + (d1.hijri.m + 1) + "/" + d1.hijri.y + "; " + ms.joinToString { SaadCalendar.hmR(it.jd) + " (" + SaadCalendar.hm(it.from) + "–" + SaadCalendar.hm(it.to) + ") " + SaadCalendar.PLANETS[it.hour.planet] + " " + SaadCalendar.hm(it.hour.start) + "–" + SaadCalendar.hm(it.hour.end) + String.format(L, " dist %.2f", it.ascMoonDist) })
        println("     makarim day " + d1.makarim.day + " " + d1.makarim.verdict + " «" + d1.makarim.keyword + "», combined " + d1.combinedVerdict)
        // 2) tonight 2026-12-19 void moon
        val j19 = Cal.gregorianToJdn(2026, 12, 19); val d19 = SaadCalendar.day(j19, pl)
        val v = d19.voids.joinToString { SaadCalendar.hm(it.from) + "→" + SaadCalendar.hm(it.to) + " (" + Cal.jdnToGregorian(SaadCalendar.jdnOf(it.to)).joinToString("-") + ")" }
        check("2 · 2026-12-19 void moon 20:09–23:59", d19.voids.any { SaadCalendar.hm(it.from) == "20:09" && SaadCalendar.hm(it.to) == "23:59" && SaadCalendar.jdnOf(it.from) == j19 && SaadCalendar.jdnOf(it.to) == j19 }, v)
        // 3) finder ordering, for every purpose
        val start = Cal.jalaliToJdn(1405, 9, 29); val f = LEGACY_V51.copy(dayHoursOnly = true)
        for (p in Purpose.values()) {
            val t0 = System.nanoTime(); val hits = SaadCalendar.find(p, start, 182, pl, f, 50, if (p == Purpose.TRAVEL || p == Purpose.MARRIAGE) 72.0 else null)
            val ms3 = (System.nanoTime() - t0) / 1e6
            var ok = hits.isNotEmpty(); val why = ArrayList<String>()
            for (k in 1 until hits.size) { val a = hits[k - 1]; val b = hits[k]
                val ka = a.namedForPurpose.isNotEmpty(); val kb = b.namedForPurpose.isNotEmpty()
                if (!ka && kb || (ka == kb && a.moment.jd > b.moment.jd)) { ok = false; why.add("order@" + k) } }
            if (hits.map { SaadCalendar.jdnOf(it.moment.jd) }.toSet().size != hits.size) { ok = false; why.add("two per day") }
            for (h in hits) { val t = h.moment.jd; val jd = SaadCalendar.jdnOf(h.moment.hour.start)
                val hd = SaadCalendar.hijri(jd, pl)
                val bad = SaadCalendar.isYearlyNahs(hd) || SaadCalendar.purposeNotes(p, hd.d).any { it.against } || !h.moment.hour.day ||
                    (h.moment.hour.planet != Sky.JUPITER && h.moment.hour.planet != Sky.VENUS) || h.moment.ascMoonDist > 2.0 || Sky.elong(t) >= 180 ||
                    SaadCalendar.isVoid(t) || Sky.mercuryRetro((h.moment.hour.start + h.moment.hour.end) / 2) || Sky.moonSign(t) == 7 ||
                    ((p == Purpose.TRAVEL || p == Purpose.MARRIAGE) && (Sky.nextPhase(t, 0.0) - t) * 24 < 72)
                if (bad) { ok = false; why.add("rule@" + SaadCalendar.hmR(t)) } }
            check("3 · finder " + p + " ordering & rules", ok, hits.size.toString() + " hits in " + String.format(L, "%.0f", ms3) + " ms " + why.joinToString())
            hits.take(5).forEachIndexed { i, h -> val jd = SaadCalendar.jdnOf(h.moment.jd)
                println("     #" + (i + 1) + " " + Cal.jdnToJalali(jd).joinToString("/") + " (" + Cal.jdnToGregorian(jd).joinToString("-") + ") " + SaadCalendar.hmR(h.moment.jd) + " " + SaadCalendar.PLANETS[h.moment.hour.planet] +
                    " moon " + SaadCalendar.SIGNS[h.moment.moonSign] + " ld " + h.hijri.d + (if (h.namedForPurpose.isNotEmpty()) " [named: " + h.namedForPurpose.joinToString { it.arQuote } + "]" else "")) }
        }
        // calendar checks
        val starts = listOf(intArrayOf(2026, 12, 11, 6, 1448), intArrayOf(2027, 1, 10, 7, 1448), intArrayOf(2027, 2, 8, 8, 1448), intArrayOf(2027, 3, 10, 9, 1448), intArrayOf(2027, 4, 9, 10, 1448), intArrayOf(2027, 5, 8, 11, 1448), intArrayOf(2027, 6, 6, 0, 1449))
        check("hijri estimate month starts (as v5.1)", starts.all { g -> val h = SaadCalendar.hijriEstimate(Cal.gregorianToJdn(g[0], g[1], g[2]), pl); h.d == 1 && h.m == g[3] && h.y == g[4] }, starts.joinToString { g -> val h = SaadCalendar.hijri(Cal.gregorianToJdn(g[0], g[1], g[2]), pl); g[0].toString() + "-" + g[1] + "-" + g[2] + "=" + h.d + " " + h.monthName })
        SaadCalendar.officialHijri = { jdn -> if (jdn == Cal.gregorianToJdn(2026, 12, 21)) intArrayOf(1448, 7, 12) else null }
        val ov = SaadCalendar.hijri(Cal.gregorianToJdn(2026, 12, 21), pl); SaadCalendar.officialHijri = null
        check("official Hijri override", ov.d == 12 && ov.m == 6 && !ov.estimated, "" + ov.d + " " + ov.monthName + " estimated=" + ov.estimated)
        var rt = true; for (j in Cal.gregorianToJdn(1990, 1, 1)..Cal.gregorianToJdn(2060, 12, 31)) { val a = Cal.jdnToJalali(j); val g = Cal.jdnToGregorian(j); if (Cal.jalaliToJdn(a[0], a[1], a[2]) != j || Cal.gregorianToJdn(g[0], g[1], g[2]) != j) { rt = false; break } }
        check("Shamsi/Gregorian round trip 1990–2060", rt && Cal.jdnToJalali(Cal.gregorianToJdn(2026, 12, 21)).contentEquals(intArrayOf(1405, 9, 30)) && Cal.jdnToJalali(Cal.gregorianToJdn(2027, 3, 21)).contentEquals(intArrayOf(1406, 1, 1)), "1405/09/30 = 2026-12-21")
        check("sourced data counts", Sources.MAKARIM_DAYS.size == 30 && Sources.MAKARIM_DAYS.withIndex().all { it.value.day == it.index + 1 } && Sources.YEARLY_NAHS.size == 12 &&
            Sources.YEARLY_NAHS == mapOf(0 to 22, 1 to 10, 2 to 4, 3 to 28, 4 to 28, 5 to 12, 6 to 12, 7 to 26, 8 to 24, 9 to 2, 10 to 28, 11 to 8), "30 Makarim days, 12 yearly nahs")
        // sweep robustness
        var n = 0; var bad = 0; val t1 = System.nanoTime()
        for (p in listOf(pl, SaadCalendar.PLACES[5], Place("دلخواه", 60.0, 25.0))) for (r in listOf(false, true)) { SaadCalendar.refraction = r
            for (j in Cal.gregorianToJdn(2026, 12, 1) until Cal.gregorianToJdn(2027, 12, 31) step 3) { try { val d = SaadCalendar.day(j, p); d.moments(LEGACY_V51); n++
                if (d.hours.size != 24 || d.hijri.d !in 1..30) bad++ } catch (e: Throwable) { bad++; println("ERR $j $e") } } }
        SaadCalendar.refraction = false
        check("sweep (3 places × 2 sunrise modes)", bad == 0, "$n days, $bad problems, " + String.format(L, "%.0f", (System.nanoTime() - t1) / 1e6) + " ms")
        if (args.isNotEmpty()) accuracy(args[0])
        println(if (fails == 0) "ALL PASS" else "$fails FAILED")
        if (fails > 0) kotlin.system.exitProcess(1)
    }

    /* accuracy against pyephem ref.json (made by ref.py); tiny JSON reader so no library is needed */
    private class J(val s: String) { var i = 0
        fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }
        fun v(): Any? { ws(); return when (s[i]) { '{' -> obj(); '[' -> arr(); '"' -> str(); 't' -> { i += 4; true }; 'f' -> { i += 5; false }; 'n' -> { i += 4; null }; else -> num() } }
        fun obj(): Map<String, Any?> { val m = HashMap<String, Any?>(); i++; ws(); if (s[i] == '}') { i++; return m }
            while (true) { ws(); val k = str(); ws(); i++; m[k] = v(); ws(); if (s[i++] == '}') return m } }
        fun arr(): List<Any?> { val l = ArrayList<Any?>(); i++; ws(); if (s[i] == ']') { i++; return l }
            while (true) { l.add(v()); ws(); if (s[i++] == ']') return l } }
        fun str(): String { i++; val b = StringBuilder(); while (s[i] != '"') { if (s[i] == '\\') { i++; b.append(s[i]) } else b.append(s[i]); i++ }; i++; return b.toString() }
        fun num(): Double { val a = i; while (i < s.length && (s[i].isDigit() || s[i] in "+-.eE")) i++; return s.substring(a, i).toDouble() } }
    @Suppress("UNCHECKED_CAST")
    private fun accuracy(path: String) {
        val L = java.util.Locale.US; val pl = SaadCalendar.PLACES[0]
        val ref = J(java.io.File(path).readText()).v() as Map<String, Any?>
        fun d(a: Double, b: Double) = abs(Sky.w180(a - b))
        val names = listOf("sun", "moon", "mercury", "venus", "mars", "jupiter", "saturn", "asc")
        val idx = listOf(Sky.SUN, Sky.MOON, Sky.MERCURY, Sky.VENUS, Sky.MARS, Sky.JUPITER, Sky.SATURN)
        val mx = DoubleArray(8); val sm = DoubleArray(8); var ph = 0.0
        val samples = ref["samples"] as List<Map<String, Any?>>
        for (o in samples) { val jd = o["jd"] as Double
            for (k in 0..7) { val v = if (k < 7) Sky.planetLon(idx[k], jd) else Sky.ascendant(jd, pl.lat, pl.lon); val e = d(v, o[names[k]] as Double); mx[k] = max(mx[k], e); sm[k] += e }
            ph = max(ph, abs(Sky.illum(jd) * 100 - (o["phase"] as Double))) }
        println("accuracy vs pyephem, samples=" + samples.size)
        for (k in 0..7) println(String.format(L, "     %-8s max %.4f°  mean %.4f°", names[k], mx[k], sm[k] / samples.size))
        println(String.format(L, "     illum    max %.2f %%", ph))
        val ing = ref["ingress"] as List<Map<String, Any?>>; var mi = 0.0; var bs = 0
        for (o in ing) { val t = o["jd"] as Double; mi = max(mi, abs(Sky.moonSignSpan(t + 0.01)[0] - t) * 1440); if (Sky.moonSign(t + 0.01) != (o["sign"] as Double).toInt()) bs++ }
        println(String.format(L, "     ingress  n=%d max %.2f min, sign mismatches %d", ing.size, mi, bs))
        for (k in listOf("new", "full")) { var m = 0.0; val a = ref[k] as List<Double>; for (t in a) m = max(m, abs(Sky.nextPhase(t - 2, if (k == "new") 0.0 else 180.0) - t) * 1440)
            println(String.format(L, "     %-4s moon n=%d max %.2f min", k, a.size, m)) }
        val su = ref["sun"] as List<Map<String, Any?>>; var r1 = 0.0; var r2 = 0.0
        for (o in su) { val rs = SaadCalendar.riseSet(Cal.gregorianToJdn((o["y"] as Double).toInt(), (o["m"] as Double).toInt(), (o["d"] as Double).toInt()), pl)
            r1 = max(r1, abs(rs[0] - (o["rise"] as Double)) * 1440); r2 = max(r2, abs(rs[1] - (o["set"] as Double)) * 1440) }
        println(String.format(L, "     sunrise max %.2f min, sunset max %.2f min (n=%d)", r1, r2, su.size))
        check("accuracy within limits", mx[1] < 0.01 && mx.maxOrNull()!! < 0.05 && mi < 1.0 && bs == 0 && r1 < 0.5 && r2 < 0.5, "moon max " + String.format(L, "%.4f", mx[1]) + "°")
    }
}

package ir.nojum.calendar.astro

import kotlin.math.*

/**
 * v12.1 lunar mansions (G081–G092) and the traditional Qamar-dar-Aqrab definition (G066, G067, A19).
 *
 * Determinant stars (نجوم منازل) follow the classical Arabic list as given by al-Bīrūnī, «التفهیم لأوائل صناعة التنجیم» (1029 CE),
 * and P. Kunitzsch, «al-Manāzil», Encyclopaedia of Islam, 2nd ed., vol. VI. Only the leading (brightest/first) star is used as the
 * anchor; al-Balda is a starless region — anchored at π Sgr, as Kunitzsch notes for the eastern edge of al-Naʿāʾim (labelled).
 *
 * Boundary methods:
 *  EQUAL_TROPICAL – 28 equal parts of 12°51′26″ from the vernal equinox (the Persian almanac convention used by Nojum since v1).
 *  EQUAL_SIDEREAL – 28 equal parts from the sidereal origin of the Lahiri ayanamsa.
 *  STAR_BASED     – each mansion begins at the ecliptic longitude (of date) of its determinant star (unequal mansions).
 */
object Mansions121 {
    enum class Method(val fa: String, val note: String) {
        EQUAL_TROPICAL("برابر، از اعتدال بهاری", "۲۸ بخش برابر ۱۲°۵۱′۲۶″ از نقطه‌ی اعتدال (روش تقویم‌های نجومی ایرانی)"),
        EQUAL_SIDEREAL("برابر، نجومی (لاهیری)", "۲۸ بخش برابر از مبدأ ستاره‌ای لاهیری"),
        STAR_BASED("بر پایه‌ی ستاره‌ی شاخص", "آغاز هر منزل = طول دایرةالبروجی ستاره‌ی شاخص آن (منازل نابرابر)"),
    }
    /** (designation of the anchor star, Persian description of the asterism). */
    val STARS = listOf(
        "β Ari" to "شرطین: بتا و گامای حمل (دو شاخ قوچ)", "ε Ari" to "بطین: سه ستاره‌ی کم‌نور شکم حمل (اپسیلون، دلتا، رو)",
        "η Tau" to "ثریا: خوشه‌ی پروین (M45)، ستاره‌ی درخشان آن الکیونه", "α Tau" to "دبران: چشم گاو (آلفای ثور)",
        "λ Ori" to "هقعه: سه ستاره‌ی سر جبار (لاندا، فی۱، فی۲)", "γ Gem" to "هنعه: گاما و کسی جوزا",
        "α Gem" to "ذراع: آلفا و بتای جوزا (کاستور و پولوکس)", "γ Cnc" to "نثره: خوشه‌ی کندو (M44) میان گاما و دلتای سرطان",
        "κ Cnc" to "طرف: کاپای سرطان و لاندای اسد", "ζ Leo" to "جبهه: پیشانی شیر (زتا، گاما، اتا، آلفای اسد)",
        "δ Leo" to "زبره: دلتا و تتای اسد (یال شیر)", "β Leo" to "صرفه: بتای اسد (ذنب‌الاسد)",
        "β Vir" to "عوا: بتا، اتا، گاما، دلتا، اپسیلون سنبله", "α Vir" to "سماک: سماک اعزل (آلفای سنبله)",
        "ι Vir" to "غفر: یوتا، کاپا، لاندای سنبله", "α Lib" to "زبانا: آلفا و بتای میزان (دو چنگال عقرب)",
        "β Sco" to "اکلیل: بتا، دلتا، پی عقرب (تاج عقرب)", "α Sco" to "قلب: قلب‌العقرب (آنتارس)",
        "λ Sco" to "شوله: لاندا و اوپسیلون عقرب (نیش)", "γ Sgr" to "نعائم: هشت ستاره‌ی قوس (گاما، دلتا، اپسیلون، اتا و…)",
        "π Sgr" to "بلده: ناحیه‌ی بی‌ستاره پس از نعائم (مرز با پی قوس سنجیده شده)", "α Cap" to "سعد ذابح: آلفا و بتای جدی",
        "μ Aqr" to "سعد بلع: مو و اپسیلون دلو", "β Aqr" to "سعد سعود: بتا و کسی دلو",
        "γ Aqr" to "سعد اخبیه: گاما، پی، زتا، اتای دلو (خیمه)", "α Peg" to "فرغ مقدم: آلفا و بتای فرس اعظم",
        "γ Peg" to "فرغ مؤخر: گامای فرس اعظم و آلفای امرأةالمسلسله", "β And" to "رشا: بتای امرأةالمسلسله (بطن‌الحوت)")
    const val SRC = "ابوریحان بیرونی، التفهیم لأوائل صناعة التنجیم (۴۲۰ ق)؛ P. Kunitzsch، «al-Manāzil»، دانشنامه‌ی اسلام (ویرایش دوم)، ج ۶"

    fun star(i: Int): Star? = StarCatalog.stars.firstOrNull { it.designation == STARS[i].first }
    /** Ecliptic longitude (deg, mean of date) of mansion [i]'s anchor star at [jde] (incl. proper motion). */
    fun starLon(i: Int, jde: Double): Double {
        val s = star(i) ?: return i * 360.0 / 28
        val (ra, dec) = s.meanRaDecAt(jde)
        val (l, _) = EarthFrame.eqToEcl(Math.toRadians(ra), Math.toRadians(dec), EarthFrame.meanObliquity(jde))
        return AMath.norm360(Math.toDegrees(l))
    }
    /** The 28 starting longitudes (tropical, of date, deg) for [method] at [jde]. */
    fun bounds(method: Method, jde: Double): DoubleArray = when (method) {
        Method.EQUAL_TROPICAL -> DoubleArray(28) { it * 360.0 / 28 }
        Method.EQUAL_SIDEREAL -> { val a = Ayanamsa.LAHIRI.degrees(jde); DoubleArray(28) { AMath.norm360(it * 360.0 / 28 + a) } }
        Method.STAR_BASED -> DoubleArray(28) { starLon(it, jde) }
    }
    fun indexAt(lonDeg: Double, b: DoubleArray): Int {
        // mansion i spans [b[i], b[i+1]) measured forward
        for (i in 0 until 28) { val a = b[i]; val e = b[(i + 1) % 28]; val span = AMath.norm360(e - a); if (AMath.norm360(lonDeg - a) < span) return i }
        return 0
    }
    fun mansionAt(ms: Long, method: Method): Int { val p = Ephemeris.position(Body.MOON, ms, false); return indexAt(p.lonDeg, bounds(method, p.jde)) }

    class Stay(val index: Int, val enterMs: Long, val exitMs: Long, val enterLon: Double, val exitLon: Double)
    /** Mansion stays overlapping [fromMs, toMs) (Moon apparent geocentric longitude; boundaries frozen at the mid-epoch — they move
     *  ≤ 0.002° per month by precession/proper motion). Edges by bisection < 1 s. */
    fun stays(fromMs: Long, toMs: Long, method: Method): List<Stay> {
        val jde = AstroTime.jdeFromJd(AstroTime.jdFromMillis((fromMs + toMs) / 2))
        val b = bounds(method, jde)
        fun lon(t: Double) = Ephemeris.positionJd(Body.MOON, AstroTime.jdFromMillis(t), false).lonDeg
        fun idx(t: Double) = indexAt(lon(t), b)
        val edges = ArrayList<Pair<Long, Int>>()
        val step = 2 * 3_600_000.0
        var t = fromMs - 3 * 86_400_000.0; var i0 = idx(t)
        while (t < toMs + 3 * 86_400_000.0) {
            val t1 = t + step; val i1 = idx(t1)
            if (i1 != i0) { var a = t; var c = t1; while (c - a > 500) { val m = (a + c) / 2; if (idx(m) == i0) a = m else c = m }; edges += ((a + c) / 2).toLong() to i1 }
            t = t1; i0 = i1
        }
        val out = ArrayList<Stay>()
        for (k in 0 until edges.size - 1) {
            val (s, i) = edges[k]; val e = edges[k + 1].first
            if (e > fromMs && s < toMs) out += Stay(i, s, e, b[i], b[(i + 1) % 28])
        }
        return out
    }

    // ---------- Qamar dar Aqrab, traditional (mansion) definition ----------
    /** Traditional reading: the Moon is «in Scorpio» while it passes the three Scorpio mansions al-Iklīl, al-Qalb and al-Shawla
     *  (indices 16–18), whose stars are the stars of the Scorpion in al-Bīrūnī's list. Boundaries by [method]. */
    fun scorpioByMansions(fromMs: Long, toMs: Long, method: Method = Method.STAR_BASED): List<TimeInterval> {
        val st = stays(fromMs - 20 * 86_400_000L, toMs + 20 * 86_400_000L, method).filter { it.index in 16..18 }
        val out = ArrayList<TimeInterval>(); var cur: TimeInterval? = null
        for (s in st) { val c = cur; if (c != null && abs(c.endMs - s.enterMs) < 1000) cur = TimeInterval(c.startMs, s.exitMs) else { if (c != null) out += c; cur = TimeInterval(s.enterMs, s.exitMs) } }
        cur?.let { out += it }
        return out.filter { it.endMs > fromMs && it.startMs < toMs }
    }
    const val SCORPIO_TRAD_SRC = "تعریف سنتی بر پایه‌ی منازل اکلیل، قلب و شوله (ستارگان عقرب در فهرست منازل بیرونی، التفهیم)؛ تفسیر سنتی — نه پیش‌بینی علمی"
}

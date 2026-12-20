package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.cal.MoonCalc
import ir.nojum.calendar.cal.SolarCalc
import kotlin.math.floor

/**
 * World calendar systems from a civil Julian Day Number (pure Kotlin, offline). Verified by test/feat/WorldCalTest.kt.
 * Arithmetic: Julian, Hebrew (Hillel II rules), Ethiopian, Coptic, Indian national (Saka), Thai/Buddhist, Japanese era,
 * Armenian (ancient vague year), Kurdish/Afghan solar names. Astronomical: Chinese & Korean lunisolar (true new moons and
 * principal solar terms at UTC+8 / +9), Bahá'í (Naw-Rúz from the Tehran vernal equinox), Hindu lunisolar (amanta, Lahiri; approximate).
 */
object WorldCal {
    data class YMD(val y: Int, val m: Int, val d: Int, val leap: Boolean = false)

    // ---------------- Julian
    fun julianFromJdn(j: Int): YMD {
        val c = j + 32082; val d = (4 * c + 3) / 1461; val e = c - 1461 * d / 4; val m = (5 * e + 2) / 153
        return YMD(d - 4800 + m / 10, m + 3 - 12 * (m / 10), e - (153 * m + 2) / 5 + 1)
    }
    fun julianToJdn(y: Int, m: Int, d: Int): Int { val a = (14 - m) / 12; val yy = y + 4800 - a; val mm = m + 12 * a - 3; return d + (153 * mm + 2) / 5 + 365 * yy + yy / 4 - 32083 }

    // ---------------- Hebrew (Reingold & Dershowitz)
    private const val HEB_EPOCH = 347998 // JDN of 1 Tishrei AM 1 (R.D. -1373427 → JDN 347997.5 civil day 347998)
    fun hebLeap(y: Int) = Math.floorMod(7 * y + 1, 19) < 7
    private fun monthsElapsed(y: Int): Long = (235L * (y - 1) + 1) / 19
    private fun calElapsed(y: Int): Long {
        val me = monthsElapsed(y); val parts = 12084 + 13753 * me; val day = 29 * me + parts / 25920
        return if (Math.floorMod(3 * (day + 1), 7L) < 3) day + 1 else day
    }
    private fun yearDelay(y: Int): Int {
        val ny0 = calElapsed(y - 1); val ny1 = calElapsed(y); val ny2 = calElapsed(y + 1)
        return when { ny2 - ny1 == 356L -> 2; ny1 - ny0 == 382L -> 1; else -> 0 }
    }
    fun hebNewYear(y: Int): Int = (HEB_EPOCH + calElapsed(y) + yearDelay(y)).toInt()
    fun hebYearLen(y: Int) = hebNewYear(y + 1) - hebNewYear(y)
    fun hebMonths(y: Int) = if (hebLeap(y)) 13 else 12
    /** Month numbering: 1 = Nisan … 7 = Tishrei … 12 = Adar (I), 13 = Adar II. */
    fun hebMonthLen(y: Int, m: Int): Int = when {
        m == 2 || m == 4 || m == 6 || m == 10 || m == 13 -> 29
        m == 12 && !hebLeap(y) -> 29
        m == 8 && hebYearLen(y) % 10 != 5 -> 29
        m == 9 && hebYearLen(y) % 10 == 3 -> 29
        else -> 30
    }
    fun hebToJdn(y: Int, m: Int, d: Int): Int {
        var j = hebNewYear(y) + d - 1
        if (m < 7) { for (mm in 7..hebMonths(y)) j += hebMonthLen(y, mm); for (mm in 1 until m) j += hebMonthLen(y, mm) }
        else for (mm in 7 until m) j += hebMonthLen(y, mm)
        return j
    }
    fun hebFromJdn(j: Int): YMD {
        var y = julianFromJdn(j).y + 3760
        while (hebNewYear(y + 1) <= j) y++
        while (hebNewYear(y) > j) y--
        val start = if (j < hebToJdn(y, 1, 1)) 7 else 1
        var m = start
        while (j > hebToJdn(y, m, hebMonthLen(y, m))) m++
        return YMD(y, m, j - hebToJdn(y, m, 1) + 1, hebLeap(y))
    }
    fun hebMonthName(y: Int, m: Int) = when {
        m == 12 && hebLeap(y) -> "آدار اول"; m == 13 -> "آدار دوم"
        else -> listOf("نیسان", "ایّار", "سیوان", "تموز", "آو", "اِلول", "تیشری", "حِشوان", "کیسلِو", "طِوِت", "شواط", "آدار")[m - 1]
    }

    // ---------------- Ethiopian / Coptic
    private fun alex(j: Int, epoch: Int): YMD { val y = Math.floorDiv(4 * (j - epoch) + 1463, 1461); val m = (j - (epoch + 365 * (y - 1) + Math.floorDiv(y, 4))) / 30 + 1; val d = j + 1 - (epoch + 365 * (y - 1) + Math.floorDiv(y, 4) + 30 * (m - 1)); return YMD(y, m, d) }
    fun ethiopian(j: Int) = alex(j, 1724221)
    fun coptic(j: Int) = alex(j, 1825030)
    val ETH_M = listOf("مسکرم", "تقمت", "هدار", "تاخسس", "طر", "یکاتیت", "مگابیت", "میازیا", "گنبوت", "سنه", "هملی", "نهاسه", "پاگومه")
    val COP_M = listOf("توت", "بابه", "هاتور", "کیهک", "طوبه", "امشیر", "برمهات", "برموده", "بشنس", "بئونه", "ابیب", "مسری", "نسی")

    // ---------------- Indian national (Saka)
    val SAKA_M = listOf("چیترا", "ویشاکها", "جیایشتا", "آشادها", "شراوانا", "بهادرا", "آشوینا", "کارتیکا", "آگراهایانا", "پاوشا", "ماگها", "پهالگونا")
    fun saka(j: Int): YMD {
        val g = CalMath.jdnToGregorian(j); var y = g[0] - 78
        fun start(yy: Int) = CalMath.gregorianToJdn(yy + 78, 3, if (CalMath.isGregorianLeap(yy + 78)) 21 else 22)
        if (j < start(y)) y--
        var off = j - start(y); val leap = CalMath.isGregorianLeap(y + 78)
        val lens = intArrayOf(if (leap) 31 else 30, 31, 31, 31, 31, 31, 30, 30, 30, 30, 30, 30)
        var m = 0; while (off >= lens[m]) { off -= lens[m]; m++ }
        return YMD(y, m + 1, off + 1)
    }

    // ---------------- Armenian (ancient vague year, epoch 11 July 552 Julian)
    private val ARM_EPOCH = julianToJdn(552, 7, 11)
    val ARM_M = listOf("نواسارد", "هوری", "ساهمی", "تره", "کاغوتس", "آراتس", "مهکان", "آرگ", "آهکان", "ماریری", "مارگاتس", "هروتس", "آولیاتس")
    fun armenian(j: Int): YMD { val n = j - ARM_EPOCH; val y = Math.floorDiv(n, 365) + 1; val doy = Math.floorMod(n, 365); return YMD(y, doy / 30 + 1, doy % 30 + 1) }

    // ---------------- Japanese era
    private val ERAS = listOf(Triple("ریوا (令和)", CalMath.gregorianToJdn(2019, 5, 1), 2019), Triple("هیسی (平成)", CalMath.gregorianToJdn(1989, 1, 8), 1989),
        Triple("شووا (昭和)", CalMath.gregorianToJdn(1926, 12, 25), 1926), Triple("تایشو (大正)", CalMath.gregorianToJdn(1912, 7, 30), 1912), Triple("میجی (明治)", CalMath.gregorianToJdn(1873, 1, 1), 1868))
    fun japaneseEra(j: Int): Pair<String, Int>? { val g = CalMath.jdnToGregorian(j); val e = ERAS.firstOrNull { j >= it.second } ?: return null; return e.first to (g[0] - e.third + 1) }

    // ---------------- Bahá'í (Badí')
    val BAHAI_M = listOf("بهاء", "جلال", "جمال", "عظمت", "نور", "رحمت", "کلمات", "کمال", "اسماء", "عزّت", "مشیّت", "علم", "قدرت", "قول", "مسائل", "شرف", "سلطان", "مُلک", "علاء")
    /** Naw-Rúz: civil day (in Tehran) beginning at the sunset before which the March equinox occurs. */
    fun nawRuz(gy: Int): Int {
        val eq = SolarCalc.seasonJdUT(gy, 0); val local = eq + 3.5 / 24 + 0.5; var day = floor(local).toInt()
        // Tehran sunset ≈ 18:10 local around the equinox; equinox after sunset → next day
        if (local - day > (18.0 + 10.0 / 60) / 24) day++
        return day
    }
    /** month 1..19, 0 = Ayyám-i-Há. */
    fun bahai(j: Int): YMD {
        var gy = CalMath.jdnToGregorian(j)[0]; if (j < nawRuz(gy)) gy--
        val n0 = nawRuz(gy); val n1 = nawRuz(gy + 1); val y = gy - 1843; val doy = j - n0
        return when {
            doy < 18 * 19 -> YMD(y, doy / 19 + 1, doy % 19 + 1)
            j >= n1 - 19 -> YMD(y, 19, j - (n1 - 19) + 1)
            else -> YMD(y, 0, doy - 18 * 19 + 1)
        }
    }

    // ---------------- Chinese / Korean lunisolar
    data class Lunar(val cycleYear: Int, val month: Int, val leap: Boolean, val day: Int, val newYearJdn: Int)
    private fun localDay(jdUT: Double, tzH: Double) = floor(jdUT + 0.5 + tzH / 24).toInt()
    private fun newMoonOnOrBefore(jdn: Int, tzH: Double): Double {
        var nm = MoonCalc.newMoonNear(jdn.toDouble())
        while (localDay(nm, tzH) > jdn) nm = MoonCalc.newMoonNear(nm - 29.0)
        while (true) { val nx = MoonCalc.newMoonNear(nm + 29.6); if (localDay(nx, tzH) <= jdn) nm = nx else break }
        return nm
    }
    private fun solsticeDay(gy: Int, tzH: Double) = localDay(SolarCalc.seasonJdUT(gy, 3), tzH)
    private fun hasMajorTerm(startDay: Int, endDay: Int, tzH: Double): Boolean {
        val a = SolarCalc.position(startDay - 0.5 - tzH / 24).lambda; val b = SolarCalc.position(endDay - 0.5 - tzH / 24).lambda
        return floor(a / 30) != floor(b / 30) || (b < a)
    }
    private val luCache = HashMap<String, Lunar>()
    fun lunisolar(j: Int, tzH: Double = 8.0): Lunar {
        val key = "$j|$tzH"; synchronized(luCache) { luCache[key]?.let { return it } }
        val gy = CalMath.jdnToGregorian(j)[0]
        var s1 = solsticeDay(gy - 1, tzH); var s2 = solsticeDay(gy, tzH)
        if (j >= s2) { s1 = s2; s2 = solsticeDay(gy + 1, tzH) }
        val m11a = localDay(newMoonOnOrBefore(s1, tzH), tzH); val m11b = localDay(newMoonOnOrBefore(s2, tzH), tzH)
        // list month starts from m11a to m11b
        val starts = ArrayList<Int>(); var nm = newMoonOnOrBefore(s1, tzH)
        while (localDay(nm, tzH) <= m11b) { starts += localDay(nm, tzH); nm = MoonCalc.newMoonNear(nm + 29.53) }
        val leapYear = starts.size - 1 == 13
        var leapIdx = -1
        if (leapYear) for (i in 1 until starts.size - 1) if (!hasMajorTerm(starts[i], starts[i + 1], tzH)) { leapIdx = i; break }
        // label months: index0 = month 11
        val labels = ArrayList<Pair<Int, Boolean>>(); var mm = 11
        for (i in starts.indices) { if (i == 0) { labels += 11 to false; continue }
            if (i == leapIdx) labels += mm to true else { mm = if (mm == 12) 1 else mm + 1; labels += mm to false } }
        val idx = starts.indexOfLast { it <= j }
        val (month, leap) = labels[idx]
        // Chinese new year = start of month 1 at or before j (may be in previous sui)
        var ny = -1
        for (i in idx downTo 0) if (labels[i].first == 1 && !labels[i].second) { ny = starts[i]; break }
        val cyYear = if (ny >= 0 && j >= ny) CalMath.jdnToGregorian(ny)[0] else gy - (if (month >= 11 && CalMath.jdnToGregorian(j)[1] >= 11) 0 else 1)
        val r = Lunar(cyYear, month, leap, j - starts[idx] + 1, ny)
        synchronized(luCache) { if (luCache.size > 2000) luCache.clear(); luCache[key] = r }
        return r
    }
    val ANIMALS = listOf("موش", "گاو", "ببر", "خرگوش", "اژدها", "مار", "اسب", "بز", "میمون", "خروس", "سگ", "خوک")
    val STEMS = listOf("جیا 甲", "یی 乙", "بینگ 丙", "دینگ 丁", "وو 戊", "جی 己", "گنگ 庚", "شین 辛", "رن 壬", "گوی 癸")
    val BRANCH = listOf("子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥")
    val ELEM = listOf("چوب", "آتش", "خاک", "فلز", "آب")
    fun animal(y: Int) = ANIMALS[Math.floorMod(y - 4, 12)]
    fun ganzhi(y: Int) = STEMS[Math.floorMod(y - 4, 10)].substringAfter(' ') + BRANCH[Math.floorMod(y - 4, 12)]
    fun element(y: Int) = ELEM[Math.floorMod(y - 4, 10) / 2]

    // ---------------- Hindu lunisolar (amanta, approximate)
    val HINDU_M = listOf("چَیتره", "وَیشاکهه", "جیشتهه", "آشادهه", "شراوَنه", "بهادرَپَده", "آشوینه", "کارتیکه", "مارگَشیرشه", "پاوشه", "ماگهه", "پهالگونه")
    data class Hindu(val month: Int, val adhika: Boolean, val tithi: Int, val shukla: Boolean, val vikram: Int)
    fun hindu(j: Int): Hindu {
        val t = j - 0.5 + (6.0 - 5.5) / 24  // sunrise ≈ 06:00 IST
        val elong = CalMath.norm360(MoonCalc.position(t).lambda - SolarCalc.position(t).lambda)
        val tithi = (elong / 12).toInt() + 1
        val nm = MoonCalc.newMoonNear(t - elong / 12.19)
        val nm2 = MoonCalc.newMoonNear(nm + 29.53)
        fun sid(jd: Double) = CalMath.norm360(SolarCalc.position(jd).lambda - ir.nojum.calendar.astro.Ayanamsa.LAHIRI.degrees(jd))
        val r1 = (sid(nm) / 30).toInt(); val r2 = (sid(nm2) / 30).toInt()
        val month = (r1 + 1) % 12   // amanta month named after the rashi the sun enters
        val sakaY = saka(j).y
        return Hindu(month, r1 == r2, if (tithi > 15) tithi - 15 else tithi, tithi <= 15, sakaY + 135 + if (month == 0 && saka(j).m == 12) 1 else 0)
    }

    // ---------------- Persian-script regional solar month names
    val KURDISH_M = listOf("خاکەلێوە", "گوڵان", "جۆزەردان", "پووشپەڕ", "گەلاوێژ", "خەرمانان", "ڕەزبەر", "گەڵاڕێزان", "سەرماوەز", "بەفرانبار", "ڕێبەندان", "ڕەشەمێ")
    val AFGHAN_M = listOf("حمل", "ثور", "جوزا", "سرطان", "اسد", "سنبله", "میزان", "عقرب", "قوس", "جدی", "دلو", "حوت")
    fun kurdishYear(j: Int) = Jalali.fromJdn(j).year + 1321
}

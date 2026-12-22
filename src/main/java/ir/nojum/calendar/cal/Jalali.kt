package ir.nojum.calendar.cal

/**
 * Solar Hijri (Jalali / هجری شمسی) calendar exactly as Iran's official calendar.
 *
 * Rule (Iranian calendar law 1304 SH, as applied by the Calendar Center of the Institute of Geophysics,
 * University of Tehran): 1 Farvardin is the day on which the March equinox occurs before true (apparent) noon
 * on the 52.5°E meridian (Iran Standard Time); otherwise the following day.
 *
 * Implementation:
 *  - 1206–1498 SH: the official leap-year table published by the Calendar Center
 *    (KabiseShamsi1206-1498-new.pdf) is embedded verbatim (authoritative).
 *  - 379–2379 SH (1000–3000 CE) outside that range: astronomical rule above, with equinoxes from Meeus ch. 27
 *    (error < 1 min). Verified: reproduces all 293 official Nowruz dates 1206–1498 exactly.
 *  - Outside 379–2379: 33-year arithmetic fallback.
 * Known borderline years 1499–1600 (equinox within ±10 min of noon): 1503 (+4.6 min after mean noon, 2.7 min before
 * true noon → Nowruz on equinox day by the true-noon rule), 1536 (+0.7 min after true noon: flagged uncertain).
 */
object Jalali {
    const val MIN_ASTRO = 379
    const val MAX_ASTRO = 2379

    private const val OFFICIAL_FIRST = 1206
    private const val OFFICIAL_LAST = 1498
    /** JDN of 1 Farvardin 1206 = 22 March 1827 (official table). */
    private val OFFICIAL_NOWRUZ_1206 = CalMath.gregorianToJdn(1827, 3, 22)
    /** Official leap years 1206–1498 (Calendar Center, Institute of Geophysics, University of Tehran). */
    val OFFICIAL_LEAPS = intArrayOf(1210, 1214, 1218, 1222, 1226, 1230, 1234, 1238, 1243, 1247, 1251, 1255, 1259, 1263,
        1267, 1271, 1276, 1280, 1284, 1288, 1292, 1296, 1300, 1304, 1309, 1313, 1317, 1321, 1325, 1329, 1333, 1337, 1342,
        1346, 1350, 1354, 1358, 1362, 1366, 1370, 1375, 1379, 1383, 1387, 1391, 1395, 1399, 1403, 1408, 1412, 1416, 1420,
        1424, 1428, 1432, 1436, 1441, 1445, 1449, 1453, 1457, 1461, 1465, 1469, 1474, 1478, 1482, 1486, 1490, 1494, 1498)

    private val officialNowruz: IntArray by lazy {
        val a = IntArray(OFFICIAL_LAST - OFFICIAL_FIRST + 2)
        var j = OFFICIAL_NOWRUZ_1206
        val leaps = OFFICIAL_LEAPS.toHashSet()
        for (y in OFFICIAL_FIRST..OFFICIAL_LAST + 1) {
            a[y - OFFICIAL_FIRST] = j
            j += if (y in leaps) 366 else 365
        }
        a
    }
    private val cache = IntArray(MAX_ASTRO - MIN_ASTRO + 1)

    /** JDN of 1 Farvardin of Jalali year [y] using only the astronomical rule (for verification). */
    fun astronomicalNowruz(y: Int): Int {
        val jd = SolarCalc.seasonJdUT(y + 621, 0)
        val local = jd + 3.5 / 24 + 0.5          // Iran Standard Time (UTC+3:30 = 52.5°E mean time), day starts at local midnight
        val jdn = Math.floor(local).toInt()
        val frac = local - jdn
        val eot = SolarCalc.position(jd).eqTimeMin
        val trueNoon = 0.5 - eot / 1440.0        // apparent noon on the 52.5°E meridian
        return if (frac < trueNoon) jdn else jdn + 1
    }

    /** Minutes between the equinox and true noon (52.5°E) on its day; small |value| = borderline year. */
    fun equinoxNoonMarginMinutes(y: Int): Double {
        val jd = SolarCalc.seasonJdUT(y + 621, 0)
        val local = jd + 3.5 / 24 + 0.5
        val frac = local - Math.floor(local)
        val eot = SolarCalc.position(jd).eqTimeMin
        return (frac - (0.5 - eot / 1440.0)) * 1440.0
    }

    private fun arithmeticNowruz(y: Int): Int {
        // 33-year arithmetic, anchored to 1 Farvardin 1206 for continuity
        fun leap(x: Int) = Math.floorMod(25 * x + 11, 33) < 8
        var j = OFFICIAL_NOWRUZ_1206
        if (y >= OFFICIAL_FIRST) { for (x in OFFICIAL_FIRST until y) j += if (leap(x)) 366 else 365 }
        else { for (x in y until OFFICIAL_FIRST) j -= if (leap(x)) 366 else 365 }
        return j
    }

    /** JDN of 1 Farvardin of year [y]. */
    fun nowruzJdn(y: Int): Int {
        if (y in OFFICIAL_FIRST..OFFICIAL_LAST + 1) return officialNowruz[y - OFFICIAL_FIRST]
        if (y in MIN_ASTRO..MAX_ASTRO) {
            val i = y - MIN_ASTRO
            var v = cache[i]
            if (v == 0) { v = astronomicalNowruz(y); cache[i] = v }
            return v
        }
        return arithmeticNowruz(y)
    }

    fun yearLength(y: Int) = nowruzJdn(y + 1) - nowruzJdn(y)
    fun isLeap(y: Int) = yearLength(y) == 366

    fun monthLength(y: Int, m: Int): Int = when {
        m <= 6 -> 31
        m <= 11 -> 30
        else -> if (isLeap(y)) 30 else 29
    }

    /** day-of-year (1-based) of month start offset */
    fun monthOffset(m: Int) = if (m <= 7) (m - 1) * 31 else 186 + (m - 7) * 30

    /** JDN of y/m/d. review 4-L6: the day is NOT range-checked — an overflowing day rolls into the next month (1405/12/30 in a
     *  common year = 1406/01/01), kept for existing callers. Check user input with [isValid] first. */
    fun toJdn(y: Int, m: Int, d: Int): Int {
        require(m in 1..12) { "month $m" }
        return nowruzJdn(y) + monthOffset(m) + d - 1
    }

    fun fromJdn(jdn: Int): JalaliDate {
        val g = CalMath.jdnToGregorian(jdn)
        var y = g[0] - 621
        if (jdn < nowruzJdn(y)) y--
        else if (jdn >= nowruzJdn(y + 1)) y++
        val doy = jdn - nowruzJdn(y)   // 0-based
        val m: Int; val d: Int
        if (doy < 186) { m = doy / 31 + 1; d = doy % 31 + 1 } else { val r = doy - 186; m = r / 30 + 7; d = r % 30 + 1 }
        return JalaliDate(y, m, d)
    }

    fun isValid(y: Int, m: Int, d: Int) = m in 1..12 && d in 1..monthLength(y, m)
}

data class JalaliDate(val year: Int, val month: Int, val day: Int) : Comparable<JalaliDate> {
    val jdn: Int get() = Jalali.toJdn(year, month, day)
    /** 0 = Saturday (شنبه) … 6 = Friday (جمعه) */
    val weekday: Int get() = CalMath.weekdaySat0(jdn)
    val dayOfYear: Int get() = Jalali.monthOffset(month) + day
    val isLeapYear: Boolean get() = Jalali.isLeap(year)
    fun plusDays(n: Int) = Jalali.fromJdn(jdn + n)
    fun toGregorian(): GregorianDate = GregorianDate.fromJdn(jdn)
    fun toHijri(mode: HijriMode = HijriMode.IRAN): HijriDate = Hijri.fromJdn(jdn, mode)
    override fun compareTo(other: JalaliDate) = jdn.compareTo(other.jdn)
    override fun toString() = "%04d/%02d/%02d".format(year, month, day)

    companion object {
        fun of(y: Int, m: Int, d: Int): JalaliDate { require(Jalali.isValid(y, m, d)) { "invalid Jalali $y/$m/$d" }; return JalaliDate(y, m, d) }
        fun fromJdn(jdn: Int) = Jalali.fromJdn(jdn)
        fun fromGregorian(y: Int, m: Int, d: Int) = Jalali.fromJdn(CalMath.gregorianToJdn(y, m, d))
    }
}

data class GregorianDate(val year: Int, val month: Int, val day: Int) : Comparable<GregorianDate> {
    val jdn: Int get() = CalMath.gregorianToJdn(year, month, day)
    val weekday: Int get() = CalMath.weekdaySat0(jdn)
    fun toJalali() = Jalali.fromJdn(jdn)
    override fun compareTo(other: GregorianDate) = jdn.compareTo(other.jdn)
    override fun toString() = "%04d-%02d-%02d".format(year, month, day)
    companion object {
        fun fromJdn(jdn: Int): GregorianDate { val g = CalMath.jdnToGregorian(jdn); return GregorianDate(g[0], g[1], g[2]) }
    }
}

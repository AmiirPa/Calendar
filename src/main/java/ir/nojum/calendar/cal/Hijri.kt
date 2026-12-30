package ir.nojum.calendar.cal


/** Which lunar Hijri reckoning to use. */
enum class HijriMode {
    /** Arithmetic 30-year cycle (leap years 2,5,7,10,13,16,18,21,24,26,29), civil (Friday) epoch 16 July 622 */
    TABULAR,
    /** Same cycle, astronomical (Thursday) epoch 15 July 622 */
    TABULAR_ASTRONOMICAL,
    /** Saudi Umm al-Qura (official table 1318–1500 AH; tabular outside) */
    UMM_AL_QURA,
    /** Iran official: published Iranian calendars 1442/08–1449/10, astronomical crescent prediction beyond, + user adjustment */
    IRAN,
    /** Pure astronomical prediction (crescent visibility at the reference place, Odeh criterion) */
    ASTRONOMICAL,
}

data class HijriDate(val year: Int, val month: Int, val day: Int, val mode: HijriMode = HijriMode.IRAN) {
    val jdn: Int get() = Hijri.toJdn(year, month, day, mode)
    val monthLength: Int get() = Hijri.monthLength(year, month, mode)
    override fun toString() = String.format(java.util.Locale.ROOT, "%04d/%02d/%02d", year, month, day)   // L6: never locale digits
}

/**
 * Lunar Hijri (هجری قمری) calendars.
 * Iran mode: month starts follow the official Iranian calendar (Calendar Center, Institute of Geophysics, Univ. of Tehran /
 * Supreme Leader's office announcements, as printed in the official calendar and published on time.ir) for 1442/08–1449/10.
 * 1448/11–1449/10 come from «تقویم رسمی کشور سال ۱۴۰۶ هجری شمسی — نسخه نهایی» (شورای مرکز تقویم مؤسسه ژئوفیزیک دانشگاه تهران,
 * published 1405/08/20; https://calendar.ut.ac.ir/documents/2139738/7092644/Calendar-1406-Edited.pdf, mirror
 * https://media.hamshahrionline.ir/d/2026/11/12/0/5433555.pdf): 1 Dhu al-Qa'dah 1448 = 19 Farvardin 1406 = 2027-04-08, …,
 * 1 Shawwal 1449 = 8 Esfand 1406 = 2028-02-27. Printed-calendar months not yet confirmed by a moon-sighting announcement can still
 * move by one day: [iranMonthSource] tells OFFICIAL_CALENDAR (printed) apart from ANNOUNCED (an injected [setMonthStart]).
 * Outside that range months are predicted astronomically: a month begins on the day after the first evening
 * (from the 29th) on which the crescent is visible from at least one of [refPlaces] (default: six sites spread over
 * Iran — sighting anywhere in the country counts) by the Odeh (2004) criterion V ≥ [ruleMinOdehV] (default 1.0).
 * Calibrated on the 74 official month transitions 1442/09–1448/10: 70/74 (94.6 %) reproduced, the rest ±1 day (not re-run on
 * the 12 months added from the 1406 calendar); months are kept to 29/30 days. Predicted months are always labelled
 * «پیش‌بینی» by the UI ([isIranMonthOfficial] false). They start from the last official month, so the error does not accumulate
 * over the printed range. [userAdjustDays] (±1/±2) shifts IRAN/ASTRONOMICAL dates computed from the table or the prediction, but
 * NOT an announced start injected with [setMonthStart] (an announcement is already the local truth — L3: no double shift).
 * Predictions are cached per month and survive changes of [userAdjustDays] (they are computed without it); [prewarm] fills
 * the cache off the UI thread.
 */
object Hijri {
    /** Source of an IRAN-mode month start. */
    enum class IranSource { ANNOUNCED, OFFICIAL_CALENDAR, PREDICTED }

    @JvmStatic @Volatile var userAdjustDays: Int = 0
    /** reference places (lat, lon) for crescent prediction; visibility at any one of them counts. */
    @JvmStatic @Volatile var refPlaces: List<DoubleArray> = listOf(
        doubleArrayOf(35.6892, 51.3890),  // Tehran
        doubleArrayOf(30.3400, 48.3000),  // Abadan
        doubleArrayOf(28.9700, 50.8400),  // Bushehr
        doubleArrayOf(27.1800, 56.2700),  // Bandar Abbas
        doubleArrayOf(25.2900, 60.6400),  // Chabahar
        doubleArrayOf(29.4960, 60.8620),  // Zahedan
    )
    /** Odeh V threshold: 5.65 naked-eye certain (A), 2.0 naked-eye possible (B), −0.96 optical aid (C). Calibrated 1.0. */
    @JvmStatic @Volatile var ruleMinOdehV = 1.0

    const val CIVIL_EPOCH = 1948440
    const val ASTRO_EPOCH = 1948439

    // ---------------- tabular ----------------
    fun isTabularLeap(y: Int) = Math.floorMod(14 + 11 * y, 30) < 11

    fun tabularToJdn(y: Int, m: Int, d: Int, epoch: Int = CIVIL_EPOCH): Int =
        d + Math.ceil(29.5 * (m - 1)).toInt() + (y - 1) * 354 + Math.floorDiv(3 + 11 * y, 30) + epoch - 1

    fun tabularFromJdn(jdn: Int, epoch: Int = CIVIL_EPOCH): IntArray {
        val y = Math.floorDiv(30 * (jdn - epoch) + 10646, 10631)
        var m = Math.ceil((jdn - (29 + tabularToJdn(y, 1, 1, epoch))) / 29.5).toInt() + 1
        m = m.coerceIn(1, 12)
        val d = jdn - tabularToJdn(y, m, 1, epoch) + 1
        return intArrayOf(y, m, d)
    }

    // ---------------- Umm al-Qura ----------------
    private const val UQ_FIRST_YEAR = 1318
    private const val UQ_FIRST_JDN = 2415140
    private val UQ_FLAGS = intArrayOf(0x2EA, 0x6E9, 0xED2, 0xEA4, 0xD4A, 0xA96, 0x536, 0xAB5, 0xDAA, 0xBA4, 0xB49, 0xA93, 0x52B, 0xA57, 0x4B6, 0xAB5, 0x5AA, 0xD55, 0xD2A, 0xA56, 0x4AE, 0x95D, 0x2EC, 0x6D5, 0x6AA, 0x555, 0x4AB, 0x95B, 0x2BA, 0x575, 0xBB2, 0x764, 0x749, 0x655, 0x2AB, 0x55B, 0xADA, 0x6D4, 0xEC9, 0xD92, 0xD25, 0xA4D, 0x2AD, 0x56D, 0xB6A, 0xB52, 0xAA5, 0xA4B, 0x497, 0x937, 0x2B6, 0x575, 0xD6A, 0xD52, 0xA96, 0x92D, 0x25D, 0x4DD, 0xADA, 0x5D4, 0xDA9, 0xD52, 0xAAA, 0x4D6, 0x9B6, 0x374, 0x769, 0x752, 0x6A5, 0x54B, 0xAAB, 0x55A, 0xAD5, 0xDD2, 0xDA4, 0xD49, 0xA95, 0x52D, 0xA5D, 0x55A, 0xAD5, 0x6AA, 0x695, 0x52B, 0xA57, 0x4AE, 0x976, 0x56C, 0xB55, 0xAAA, 0xA55, 0x4AD, 0x95D, 0x2DA, 0x5D9, 0xDB2, 0xBA4, 0xB4A, 0xA55, 0x2B5, 0x575, 0xB6A, 0xBD2, 0xBC4, 0xB89, 0xA95, 0x52D, 0x5AD, 0xB6A, 0x6D4, 0xDC9, 0xD92, 0xAA6, 0x956, 0x2AE, 0x56D, 0x36A, 0xB55, 0xAAA, 0x94D, 0x49D, 0x95D, 0x2BA, 0x5B5, 0x5AA, 0xD55, 0xA9A, 0x92E, 0x26E, 0x55D, 0xADA, 0x6D4, 0x6A5, 0x54B, 0xA97, 0x54E, 0xAAE, 0x5AC, 0xBA9, 0xD92, 0xB25, 0x64B, 0xCAB, 0x55A, 0xB55, 0x6D2, 0xEA5, 0xE4A, 0xA95, 0x52D, 0xAAD, 0x36C, 0x759, 0x6D2, 0x695, 0x52D, 0xA5B, 0x4BA, 0x9BA, 0x3B4, 0xB69, 0xB52, 0xAA6, 0x4B6, 0x96D, 0x2EC, 0x6D9, 0xEB2, 0xD54, 0xD2A, 0xA56, 0x4AE, 0x96D, 0xD6A, 0xB54, 0xB29, 0xA93, 0x52B, 0xA57, 0x536, 0xAB5, 0x6AA, 0xE93)
    private val uqYearStart: IntArray by lazy {
        val a = IntArray(UQ_FLAGS.size + 1); var j = UQ_FIRST_JDN
        for (i in UQ_FLAGS.indices) { a[i] = j; for (k in 0 until 12) j += 29 + ((UQ_FLAGS[i] shr k) and 1) }
        a[UQ_FLAGS.size] = j; a
    }
    val UQ_LAST_YEAR get() = UQ_FIRST_YEAR + UQ_FLAGS.size - 1

    /** L2: outside 1318–1500 the tabular calendar is anchored to the table's first / last year start, so there is no jump
     *  of several days at the edges (month lengths stay 29/30 across the seam). */
    private fun uqStart(y: Int, m: Int): Int = when {
        y > UQ_LAST_YEAR -> tabularToJdn(y, m, 1) - tabularToJdn(UQ_LAST_YEAR + 1, 1, 1) + uqYearStart[UQ_FLAGS.size]
        y < UQ_FIRST_YEAR -> tabularToJdn(y, m, 1) - tabularToJdn(UQ_FIRST_YEAR, 1, 1) + UQ_FIRST_JDN
        else -> uqMonthStart(y, m)
    }

    private fun uqMonthStart(y: Int, m: Int): Int {
        var j = uqYearStart[y - UQ_FIRST_YEAR]; val f = UQ_FLAGS[y - UQ_FIRST_YEAR]
        for (k in 0 until m - 1) j += 29 + ((f shr k) and 1)
        return j
    }

    // ---------------- Iran official table ----------------
    private const val IR_FIRST_Y = 1442
    private const val IR_FIRST_M = 8
    /** month starts (JDN) 1442-08 … 1449-10, from the official Iranian calendars (time.ir; 1448-11…1449-10: official 1406 calendar, see class doc) */
    private val IR_STARTS = intArrayOf(2459289, 2459319, 2459348, 2459378, 2459408, 2459437, 2459466, 2459496, 2459526, 2459555, 2459584, 2459614, 2459643, 2459673, 2459703, 2459732, 2459762, 2459791, 2459821, 2459851, 2459880, 2459910, 2459939, 2459968, 2459998, 2460027, 2460057, 2460086, 2460116, 2460145, 2460175, 2460205, 2460235, 2460264, 2460294, 2460323, 2460352, 2460382, 2460411, 2460441, 2460470, 2460499, 2460529, 2460559, 2460589, 2460618, 2460648, 2460678, 2460707, 2460737, 2460766, 2460795, 2460824, 2460854, 2460883, 2460913, 2460943, 2460972, 2461002, 2461032, 2461062, 2461091, 2461121, 2461150, 2461179, 2461208, 2461238, 2461267, 2461297, 2461326, 2461356, 2461386, 2461416, 2461445, 2461475,
        // 1448-11 … 1449-10 — تقویم رسمی ۱۴۰۶ (نسخه نهایی): 2027-04-08, 05-08, 06-06, 07-06, 08-04, 09-02, 10-02, 10-31, 11-30, 12-30, 2028-01-28, 02-27
        2461504, 2461534, 2461563, 2461593, 2461622, 2461651, 2461681, 2461710, 2461740, 2461770, 2461799, 2461829)
    /** index of month (y,m) in a linear month count */
    fun monthIndex(y: Int, m: Int) = y * 12 + (m - 1)
    private val IR_FIRST_IDX get() = monthIndex(IR_FIRST_Y, IR_FIRST_M)
    val IRAN_TABLE_FIRST get() = IntArray(2).also { it[0] = IR_FIRST_Y; it[1] = IR_FIRST_M }
    val IRAN_TABLE_LAST_INDEX get() = IR_FIRST_IDX + IR_STARTS.size - 1
    /** First JDN after which IRAN-mode dates may need a crescent prediction (start of the last official month + 29). */
    val iranTableEndJdn: Int get() = IR_STARTS[IR_STARTS.size - 1] + 29

    private val lk = Any()                                // guards the three maps and [gen]
    private var gen = 0                                   // bumped whenever cached predictions are invalidated
    private val overrides = HashMap<Int, Int>()          // monthIndex -> start jdn (user / announced)
    private val predicted = HashMap<Int, Int>()          // cache for IRAN mode beyond table
    private val astroCache = HashMap<Int, Int>()         // cache for ASTRONOMICAL mode

    /** Inject an officially announced month start (e.g. 1 Shawwal) — overrides the table / prediction. */
    fun setMonthStart(y: Int, m: Int, jdn: Int) = synchronized(lk) { val i = monthIndex(y, m); if (overrides.put(i, jdn) != jdn) dropPredictionsAfter(i) }
    fun clearOverrides() = synchronized(lk) { if (overrides.isNotEmpty()) { overrides.clear(); predicted.clear(); gen++ } }
    /** Replaces all injected starts at once; predictions are only recomputed when the set actually changed (M4). */
    fun setOverrides(starts: Map<Int, Int>) = synchronized(lk) { if (starts != overrides) { overrides.clear(); overrides.putAll(starts); predicted.clear(); gen++ } }
    /** Drops every cached prediction (only needed when [refPlaces] / [ruleMinOdehV] change — NOT for [userAdjustDays]). */
    fun clearCaches() { synchronized(lk) { predicted.clear(); astroCache.clear(); gen++ } }
    private fun dropPredictionsAfter(i: Int) { predicted.keys.removeAll { it >= i || it < IR_FIRST_IDX }; gen++ }

    /** M4: computes the predicted IRAN month starts up to the end of Hijri year [untilYear] (blocking — call off the UI thread). */
    fun prewarm(untilYear: Int) { try { iranMonthStartRaw(monthIndex(untilYear, 12)) } catch (_: Throwable) {} }

    /** Is the crescent of the month that should begin on [jdn] (i.e. seen on the evening of jdn−1) visible? */
    fun crescentSeenEveningOf(eveJdn: Int): Boolean = maxOdehV(eveJdn) >= ruleMinOdehV

    /** Best Odeh V over [refPlaces] on the evening of local day [eveJdn] (−99 if moon sets first / before conjunction). */
    fun maxOdehV(eveJdn: Int): Double {
        // quick reject: geocentric elongation at ~14:00 UT (≈ sunset in Iran) below 5° ⇒ invisible everywhere (Danjon limit)
        val t = eveJdn - 0.5 + 14.0 / 24
        val mp = MoonCalc.position(t)
        val dl = (mp.lambda - SolarCalc.position(t).lambda) * CalMath.DEG
        val elong = Math.toDegrees(Math.acos(Math.cos(mp.beta * CalMath.DEG) * Math.cos(dl)))
        if (elong < 5.0 || CalMath.norm180(Math.toDegrees(dl)) < 0) return -99.0   // too close, or moon still west of sun (before conjunction)
        var best = -99.0
        for (p in refPlaces) {
            val c = MoonCalc.crescent(eveJdn, p[0], p[1]) ?: continue
            if (c.ageHours > 0 && c.lagMin > 0 && c.odehV > best) best = c.odehV
            if (best >= ruleMinOdehV) break   // decision reached (value is then "first place reaching the threshold")
        }
        return best
    }

    /** Pure astronomical start of the month whose conjunction is nearest to the tabular month start. */
    fun astronomicalMonthStart(y: Int, m: Int): Int {
        val idx = monthIndex(y, m)
        val g: Int
        synchronized(lk) { astroCache[idx]?.let { return it }; g = gen }
        // M4/L4: the crescent scan runs OUTSIDE the lock, so table look-ups on the UI thread never wait for a background prediction
        val approx = tabularToJdn(y, m, 1)
        val conj = MoonCalc.newMoonNear(approx - 1.0)
        // local (IRST) civil day of the conjunction
        val eve = CalMath.jdnOfMillis(CalMath.jdToMillis(conj), 210)
        var start = -1
        for (k in 0..3) { if (crescentSeenEveningOf(eve + k)) { start = eve + k + 1; break } }
        if (start < 0) start = eve + 3
        synchronized(lk) { if (g == gen) astroCache[idx] = start }
        return start
    }

    private fun iranMonthStartRaw(idx: Int): Int {
        val first = IR_FIRST_IDX; val last = IRAN_TABLE_LAST_INDEX
        val g: Int; val k: Int; var anchor: Int
        synchronized(lk) {
            overrides[idx]?.let { return it }
            if (idx in first..last) return IR_STARTS[idx - first]
            predicted[idx]?.let { return it }
            g = gen
            var kk = idx
            if (idx > last) {
                kk = idx - 1
                while (kk > last && !overrides.containsKey(kk) && !predicted.containsKey(kk)) kk--
            } else {
                kk = idx + 1
                while (kk < first && !overrides.containsKey(kk) && !predicted.containsKey(kk)) kk++
            }
            k = kk; anchor = overrides[kk] ?: predicted[kk] ?: IR_STARTS[kk - first]
        }
        // walk from the nearest known month; crescent computations outside the lock, results published if nothing changed meanwhile
        val range = if (idx > last) (k + 1..idx) else (k - 1 downTo idx)
        for (i in range) {
            val o = synchronized(lk) { overrides[i] }
            val v = o ?: if (idx > last) (if (crescentSeenEveningOf(anchor + 28)) anchor + 29 else anchor + 30)
                         else astronomicalMonthStart(Math.floorDiv(i, 12), Math.floorMod(i, 12) + 1).coerceIn(anchor - 30, anchor - 29)
            if (o == null) synchronized(lk) { if (g == gen) predicted[i] = v }
            anchor = v
        }
        return anchor
    }

    /** True when (y,m) in IRAN mode comes from the published official table or an injected override (false ⇒ «پیش‌بینی»). */
    fun isIranMonthOfficial(y: Int, m: Int): Boolean = iranMonthSource(y, m) != IranSource.PREDICTED

    /** Where the IRAN-mode start of (y,m) comes from (L4: read under the lock). */
    fun iranMonthSource(y: Int, m: Int): IranSource = synchronized(lk) {
        val idx = monthIndex(y, m)
        when {
            overrides.containsKey(idx) -> IranSource.ANNOUNCED
            idx in IR_FIRST_IDX..IRAN_TABLE_LAST_INDEX -> IranSource.OFFICIAL_CALENDAR   // review 4-L1: the last table month is official too
            else -> IranSource.PREDICTED
        }
    }
    private fun isOverride(idx: Int) = synchronized(lk) { overrides.containsKey(idx) }

    // ---------------- generic API ----------------
    fun monthStart(y: Int, m: Int, mode: HijriMode): Int = when (mode) {
        HijriMode.TABULAR -> tabularToJdn(y, m, 1, CIVIL_EPOCH)
        HijriMode.TABULAR_ASTRONOMICAL -> tabularToJdn(y, m, 1, ASTRO_EPOCH)
        HijriMode.UMM_AL_QURA -> uqStart(y, m)
        HijriMode.IRAN -> monthIndex(y, m).let { i -> iranMonthStartRaw(i) + (if (isOverride(i)) 0 else userAdjustDays) }
        HijriMode.ASTRONOMICAL -> astronomicalMonthStart(y, m) + userAdjustDays
    }

    fun monthLength(y: Int, m: Int, mode: HijriMode): Int {
        val ny = if (m == 12) y + 1 else y; val nm = if (m == 12) 1 else m + 1
        return monthStart(ny, nm, mode) - monthStart(y, m, mode)
    }

    fun yearLength(y: Int, mode: HijriMode) = monthStart(y + 1, 1, mode) - monthStart(y, 1, mode)

    fun toJdn(y: Int, m: Int, d: Int, mode: HijriMode = HijriMode.IRAN): Int = monthStart(y, m, mode) + d - 1

    fun fromJdn(jdn: Int, mode: HijriMode = HijriMode.IRAN): HijriDate {
        val t = tabularFromJdn(jdn)
        var y = t[0]; var m = t[1]
        if (mode == HijriMode.TABULAR) return HijriDate(t[0], t[1], t[2], mode)
        // walk from the tabular guess (real calendars differ by at most ±2 days)
        var guard = 0
        while (true) {
            val s = monthStart(y, m, mode)
            if (jdn < s) { if (m == 1) { y--; m = 12 } else m-- }
            else {
                val ny = if (m == 12) y + 1 else y; val nm = if (m == 12) 1 else m + 1
                if (jdn >= monthStart(ny, nm, mode)) { y = ny; m = nm } else return HijriDate(y, m, jdn - s + 1, mode)
            }
            if (++guard > 6) error("Hijri conversion did not converge for $jdn")
        }
    }
}

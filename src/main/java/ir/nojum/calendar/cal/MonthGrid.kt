package ir.nojum.calendar.cal

import ir.nojum.calendar.core.AppTime

/** One cell of a Jalali month grid. */
class DayCell(
    val jdn: Int,
    val jalali: JalaliDate,
    val gregorian: GregorianDate,
    val hijri: HijriDate,
    /** 0 = Saturday … 6 = Friday */
    val weekday: Int,
    /** cell belongs to the displayed month (false for leading/trailing filler days) */
    val inMonth: Boolean,
    val isToday: Boolean,
    val isFriday: Boolean,
    /** official public holiday (not counting ordinary Fridays) */
    val isOfficialHoliday: Boolean,
    val occasions: List<Occasion>,
) {
    /** draw in red: Friday or official holiday */
    val isRed get() = isFriday || isOfficialHoliday
    val hasEvents get() = occasions.isNotEmpty()
    /** Hijri day is the 1st of its month (UI may show the month name) */
    val isHijriMonthStart get() = hijri.day == 1
    val isGregorianMonthStart get() = gregorian.day == 1
}

class MonthGrid(
    val year: Int, val month: Int,
    val titleFa: String,
    /** e.g. «اکتبر – نوامبر ۲۰۲۶» */
    val gregorianSpanFa: String,
    /** e.g. «جمادی‌الاول – جمادی‌الثانی ۱۴۴۸» */
    val hijriSpanFa: String,
    /** rows of 7 cells (Saturday first); 5 or 6 rows */
    val weeks: List<List<DayCell>>,
    val holidaysCount: Int,
    /** occasions of the days inside the month, in day order */
    val occasionList: List<Occasion>,
) {
    val days get() = weeks.flatten().filter { it.inMonth }
}

/** Data generators for the calendar UI (no Android dependency). */
object CalendarData {

    /**
     * Jalali month grid, weeks start on Saturday.
     * @param todayJdn JDN of "today" in the user's zone (for highlighting); pass -1 to disable.
     * @param fillAdjacent include filler days from previous/next month (with their data) instead of omitting them.
     */
    fun monthGrid(year: Int, month: Int, todayJdn: Int = -1, hijriMode: HijriMode = HijriMode.IRAN,
                  includeAstronomical: Boolean = true, fillAdjacent: Boolean = true): MonthGrid {
        val first = Jalali.toJdn(year, month, 1)
        val len = Jalali.monthLength(year, month)
        val lead = CalMath.weekdaySat0(first)
        val totalCells = ((lead + len + 6) / 7) * 7
        val cells = ArrayList<DayCell>(totalCells)
        val occ = ArrayList<Occasion>()
        var holidays = 0
        for (k in 0 until totalCells) {
            val jdn = first - lead + k
            val inMonth = jdn >= first && jdn < first + len
            val wd = CalMath.weekdaySat0(jdn)
            val hd = Hijri.fromJdn(jdn, hijriMode)   // M3: computed once, shared with Events
            val events = if (inMonth || fillAdjacent) Events.forJdn(jdn, hijriMode, includeAstronomical, hijri = hd) else emptyList()
            val off = events.any { it.holiday }
            if (inMonth) { occ.addAll(events); if (off || wd == 6) holidays++ }
            cells.add(DayCell(jdn, Jalali.fromJdn(jdn), GregorianDate.fromJdn(jdn), hd,
                wd, inMonth, jdn == todayJdn, wd == 6, off, events))
        }
        val g1 = GregorianDate.fromJdn(first); val g2 = GregorianDate.fromJdn(first + len - 1)
        val h1 = Hijri.fromJdn(first, hijriMode); val h2 = Hijri.fromJdn(first + len - 1, hijriMode)
        val gSpan = if (g1.year == g2.year) "${CalText.gregorianMonth(g1.month)} – ${CalText.gregorianMonth(g2.month)} ${g2.year}"
                    else "${CalText.gregorianMonth(g1.month)} ${g1.year} – ${CalText.gregorianMonth(g2.month)} ${g2.year}"
        val hSpan = if (h1.year == h2.year) "${CalText.hijriMonth(h1.month)} – ${CalText.hijriMonth(h2.month)} ${h2.year}"
                    else "${CalText.hijriMonth(h1.month)} ${h1.year} – ${CalText.hijriMonth(h2.month)} ${h2.year}"
        return MonthGrid(year, month, "${CalText.jalaliMonth(month)} ${year}".let(CalText::toPersianDigits),
            CalText.toPersianDigits(gSpan), CalText.toPersianDigits(hSpan), cells.chunked(7), holidays, occ)
    }

    /** All 12 grids of a Jalali year. */
    fun yearGrids(year: Int, todayJdn: Int = -1, hijriMode: HijriMode = HijriMode.IRAN, includeAstronomical: Boolean = false) =
        (1..12).map { monthGrid(year, it, todayJdn, hijriMode, includeAstronomical, fillAdjacent = false) }

    /** Gregorian month grid (weeks start on [firstWeekday], 0 = Saturday; use 2 for Monday-first). */
    fun gregorianMonthGrid(year: Int, month: Int, firstWeekday: Int = 0, todayJdn: Int = -1, hijriMode: HijriMode = HijriMode.IRAN): List<List<DayCell>> {
        val first = CalMath.gregorianToJdn(year, month, 1)
        val len = CalMath.gregorianMonthLength(year, month)
        val lead = Math.floorMod(CalMath.weekdaySat0(first) - firstWeekday, 7)
        val total = ((lead + len + 6) / 7) * 7
        return (0 until total).map { k ->
            val jdn = first - lead + k; val wd = CalMath.weekdaySat0(jdn)
            val hd = Hijri.fromJdn(jdn, hijriMode); val ev = Events.forJdn(jdn, hijriMode, hijri = hd)
            DayCell(jdn, Jalali.fromJdn(jdn), GregorianDate.fromJdn(jdn), hd, wd,
                jdn >= first && jdn < first + len, jdn == todayJdn, wd == 6, ev.any { it.holiday }, ev)
        }.chunked(7)
    }

    /** Hijri month grid in the given mode (weeks start Saturday). */
    fun hijriMonthGrid(year: Int, month: Int, mode: HijriMode = HijriMode.IRAN, todayJdn: Int = -1): List<List<DayCell>> {
        val first = Hijri.monthStart(year, month, mode)
        val len = Hijri.monthLength(year, month, mode)
        val lead = CalMath.weekdaySat0(first)
        val total = ((lead + len + 6) / 7) * 7
        return (0 until total).map { k ->
            val jdn = first - lead + k; val wd = CalMath.weekdaySat0(jdn)
            val hd = Hijri.fromJdn(jdn, mode); val ev = Events.forJdn(jdn, mode, hijri = hd)
            DayCell(jdn, Jalali.fromJdn(jdn), GregorianDate.fromJdn(jdn), hd, wd,
                jdn >= first && jdn < first + len, jdn == todayJdn, wd == 6, ev.any { it.holiday }, ev)
        }.chunked(7)
    }

    /** Monthly prayer timetable (one PrayerDay per Jalali day). */
    fun monthPrayerTable(year: Int, month: Int, lat: Double, lon: Double, elevM: Double = 0.0,
                         zone: java.time.ZoneId = java.time.ZoneId.of("Asia/Tehran"), s: PrayerSettings = PrayerSettings()) =
        (1..Jalali.monthLength(year, month)).map { PrayerCalc.compute(Jalali.toJdn(year, month, it), lat, lon, elevM, zone, s) }

    /** JDN of today in [zone]. */
    fun todayJdn(zone: java.time.ZoneId = java.time.ZoneId.of("Asia/Tehran"), nowMillis: Long = System.currentTimeMillis()): Int {
        return AppTime.localJdn(nowMillis, zone)   // H3: Iran pinned to +03:30 whatever the device tzdata
    }
}

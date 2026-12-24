package ir.nojum.calendar.cal

import ir.nojum.calendar.core.Res
import java.time.ZoneId

enum class EventType { RELIGIOUS, NATIONAL, INTERNATIONAL, ASTRONOMICAL }
enum class EventCalendar { SOLAR, HIJRI, GREGORIAN, ASTRONOMICAL }

/** One occasion definition from assets/cal/events.json. */
class EventDef(
    val id: Int, val calendar: EventCalendar, val rule: String,
    val month: Int, val day: Int, val nth: Int, val weekday: Int, val offset: Int, val year: Int, val kind: Int,
    val title: String, val holiday: Boolean, val type: EventType, val tags: List<String>,
    val note: String?, val wiki: String?, val sources: List<String>,
) {
    val isAncient get() = "ancient" in tags
    val isSunni get() = "sunni" in tags
}

/** An occasion resolved onto a civil day. [instantMillis] is set for astronomical moments. */
class Occasion(val def: EventDef, val jdn: Int, val instantMillis: Long? = null) {
    val title get() = def.title
    val holiday get() = def.holiday
    val type get() = def.type
    override fun toString() = (if (holiday) "[تعطیل] " else "") + title
}

/**
 * Official Iranian occasions & holidays (solar, lunar, Gregorian) + computed astronomical events.
 * Data: assets/cal/events.json (657 entries; sources in its "meta").
 */
object Events {
    @Volatile private var defs: List<EventDef>? = null
    private val bySolar = HashMap<Int, MutableList<EventDef>>()
    private val byHijri = HashMap<Int, MutableList<EventDef>>()
    private val byGreg = HashMap<Int, MutableList<EventDef>>()
    private val ruled = ArrayList<EventDef>()
    private val astro = ArrayList<EventDef>()
    /** zone used to place astronomical instants onto civil days (set from the UI thread, read by workers: review 4-L2) */
    @Volatile @JvmStatic var zone: ZoneId = ZoneId.of("Asia/Tehran")

    @Suppress("UNCHECKED_CAST")
    @Synchronized fun load(path: String = "cal/events.json"): List<EventDef> {
        defs?.let { return it }
        @Suppress("UNCHECKED_CAST")
        val root = MiniJson.parse(Res.text(path)) as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val list = (root["events"] as List<Map<String, Any?>>).map { m ->
            fun i(k: String, d: Int = 0) = (m[k] as? Number)?.toInt() ?: d
            EventDef(
                id = i("id"),
                calendar = when (m["calendar"]) { "solar" -> EventCalendar.SOLAR; "hijri" -> EventCalendar.HIJRI; "gregorian" -> EventCalendar.GREGORIAN; else -> EventCalendar.ASTRONOMICAL },
                rule = m["rule"] as String, month = i("month"), day = i("day"), nth = i("nth"), weekday = i("weekday", -1),
                offset = i("offset"), year = i("year"), kind = i("kind"),
                title = m["title"] as String, holiday = m["holiday"] == true,
                type = when (m["type"]) { "religious" -> EventType.RELIGIOUS; "international" -> EventType.INTERNATIONAL; "astronomical" -> EventType.ASTRONOMICAL; else -> EventType.NATIONAL },
                tags = (m["tags"] as? List<String>) ?: emptyList(),
                note = m["note"] as? String, wiki = m["wiki"] as? String,
                sources = (m["src"] as? List<String>) ?: emptyList(),
            )
        }.toMutableList()
        list.addAll(loadAdded())
        for (e in list) {
            when {
                e.calendar == EventCalendar.ASTRONOMICAL -> astro.add(e)
                e.rule == "fixed" -> when (e.calendar) {
                    EventCalendar.SOLAR -> bySolar.getOrPut(e.month * 32 + e.day) { ArrayList() }.add(e)
                    EventCalendar.HIJRI -> byHijri.getOrPut(e.month * 32 + e.day) { ArrayList() }.add(e)
                    else -> byGreg.getOrPut(e.month * 32 + e.day) { ArrayList() }.add(e)
                }
                else -> ruled.add(e)
            }
        }
        defs = list
        return list
    }

    fun all(): List<EventDef> = load()

    /** v13.1.2: supplementary «تکمیلی» occasions (assets/cal/occ_added.tsv, built by tools/occ/build_added.py). Every row carries its
     *  issuing body, its reference (e.g. a UN General Assembly resolution) and its source page. Missing/malformed file → no rows. */
    fun loadAdded(path: String = "cal/occ_added.tsv"): List<EventDef> = try {
        Res.text(path).lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.mapNotNull { l ->
            val p = l.split('\t'); if (p.size < 10 || p[1] != "gregorian") return@mapNotNull null
            val id = p[0].toIntOrNull() ?: return@mapNotNull null; val m = p[2].toIntOrNull() ?: return@mapNotNull null; val d = p[3].toIntOrNull() ?: return@mapNotNull null
            EventDef(id, EventCalendar.GREGORIAN, "fixed", m, d, 0, -1, 0, 0, 0, p[4], false, EventType.INTERNATIONAL, listOf("supplementary"),
                "تکمیلی · ${p[6]} · ${p[7]}", null, listOf(p[9]))
        }.toList()
    } catch (_: Throwable) { emptyList() }

    /**
     * Occasions on civil day [jdn].
     * @param hijriMode lunar reckoning used for lunar-dated occasions (default Iran official)
     * @param includeAstronomical add equinoxes/solstices, moon phases, sun-over-Kaaba (computed)
     */
    fun forJdn(jdn: Int, hijriMode: HijriMode = HijriMode.IRAN, includeAstronomical: Boolean = true,
               types: Set<EventType> = EventType.values().toSet()): List<Occasion> {
        load()
        val out = ArrayList<Occasion>()
        val j = Jalali.fromJdn(jdn)
        val g = CalMath.jdnToGregorian(jdn)
        val h = Hijri.fromJdn(jdn, hijriMode)
        bySolar[j.month * 32 + j.day]?.forEach { out.add(Occasion(it, jdn)) }
        byHijri[h.month * 32 + h.day]?.forEach { out.add(Occasion(it, jdn)) }
        byGreg[g[1] * 32 + g[2]]?.forEach { out.add(Occasion(it, jdn)) }
        for (e in ruled) if (matchesRule(e, jdn, j, g, h, hijriMode)) out.add(Occasion(e, jdn))
        if (includeAstronomical) out.addAll(astronomical(jdn))
        // v13.1.4: one row per occasion — same-key titles (OccNorm) from the fixed table and the rules are listed once, holiday row first
        return OccNorm.dedupe(out.filter { it.type in types }.sortedWith(compareBy({ !it.holiday }, { it.type.ordinal }))) { it.title }
    }

    /** Official public holiday (excludes ordinary Fridays). */
    fun isOfficialHoliday(jdn: Int, hijriMode: HijriMode = HijriMode.IRAN) =
        forJdn(jdn, hijriMode, includeAstronomical = false).any { it.holiday }

    /** Red day in the Iranian calendar: Friday or official holiday. */
    fun isHoliday(jdn: Int, hijriMode: HijriMode = HijriMode.IRAN) =
        CalMath.weekdaySat0(jdn) == 6 || isOfficialHoliday(jdn, hijriMode)

    /** All official holidays of Jalali year [y] (JDN → occasions). */
    fun holidaysOfYear(y: Int, hijriMode: HijriMode = HijriMode.IRAN): List<Pair<JalaliDate, List<Occasion>>> {
        val a = Jalali.nowruzJdn(y); val b = Jalali.nowruzJdn(y + 1)
        val r = ArrayList<Pair<JalaliDate, List<Occasion>>>()
        for (jdn in a until b) {
            val o = forJdn(jdn, hijriMode, false).filter { it.holiday }
            if (o.isNotEmpty()) r.add(Pair(Jalali.fromJdn(jdn), o))
        }
        return r
    }

    private fun nthWeekdayOfMonth(firstJdn: Int, len: Int, weekday: Int, nth: Int): Int {
        if (nth > 0) {
            val first = firstJdn + Math.floorMod(weekday - CalMath.weekdaySat0(firstJdn), 7)
            return first + 7 * (nth - 1)
        }
        val last = firstJdn + len - 1
        return last - Math.floorMod(CalMath.weekdaySat0(last) - weekday, 7)
    }

    private fun matchesRule(e: EventDef, jdn: Int, j: JalaliDate, g: IntArray, h: HijriDate, mode: HijriMode): Boolean {
        when (e.rule) {
            "end_of_month" -> {
                if (e.calendar != EventCalendar.HIJRI || h.month != e.month) return false
                return h.day == Hijri.monthLength(h.year, h.month, mode).coerceAtMost(e.day)
            }
            "nth_weekday", "last_weekday" -> {
                val target = jdn - e.offset
                val nth = if (e.rule == "last_weekday") -1 else e.nth
                val (first, len) = when (e.calendar) {
                    EventCalendar.SOLAR -> { val t = Jalali.fromJdn(target); if (t.month != e.month) return false
                        Pair(Jalali.toJdn(t.year, t.month, 1), Jalali.monthLength(t.year, t.month)) }
                    EventCalendar.GREGORIAN -> { val t = CalMath.jdnToGregorian(target); if (t[1] != e.month) return false
                        Pair(CalMath.gregorianToJdn(t[0], t[1], 1), CalMath.gregorianMonthLength(t[0], t[1])) }
                    EventCalendar.HIJRI -> { val t = Hijri.fromJdn(target, mode); if (t.month != e.month) return false
                        Pair(Hijri.monthStart(t.year, t.month, mode), Hijri.monthLength(t.year, t.month, mode)) }
                    else -> return false
                }
                return nthWeekdayOfMonth(first, len, e.weekday, nth) == target
            }
            "nth_day_of_year" -> {
                if (e.calendar != EventCalendar.GREGORIAN) return false
                return jdn - CalMath.gregorianToJdn(g[0], 1, 1) + 1 == e.nth
            }
            "single" -> return e.calendar == EventCalendar.SOLAR && j.year == e.year && j.month == e.month && j.day == e.day
        }
        return false
    }

    private fun localJdn(jdUT: Double): Int {
        val ms = CalMath.jdToMillis(jdUT)
        val off = PrayerCalc.utcOffsetSec(zone, java.time.Instant.ofEpochMilli(ms)) / 60   // review 4-M4: Iran pinned to +03:30 (no DST) on old tzdata
        return CalMath.jdnOfMillis(ms, off)
    }

    // review 4-M6: the month grid asks for every day cell; the per-year instants are computed once per Gregorian year
    private val seasonMemo = HashMap<Int, DoubleArray>()
    private val kaabaMemo = HashMap<Int, List<Double>>()
    /** review 4-M1: the same true-apparent-longitude equinox/solstice as astro/Seasons (was the Meeus mean series, up to 40 s off). */
    private fun seasonJd(gy: Int, kind: Int): Double =
        synchronized(seasonMemo) { seasonMemo.getOrPut(gy) { DoubleArray(4) { SunPrecise.seasonJdUT(gy, it) } } }[kind and 3]
    private fun kaabaJd(gy: Int): List<Double> = synchronized(kaabaMemo) { kaabaMemo.getOrPut(gy) { Qibla.sunOverKaabaJdUT(gy) } }
    private val phaseMemo = HashMap<Int, Array<DoubleArray>>()
    /** Every principal Moon phase instant (JD UT) of Gregorian year [gy] ± 3 days, per kind (0 new … 3 last quarter). */
    private fun phasesOf(gy: Int): Array<DoubleArray> = synchronized(phaseMemo) { phaseMemo.getOrPut(gy) {
        val a = CalMath.gregorianToJdn(gy, 1, 1) - 3.0; val b = CalMath.gregorianToJdn(gy + 1, 1, 1) + 3.0
        Array(4) { k -> val l = ArrayList<Double>(); var t = MoonCalc.phaseNear(a, k * 90.0); if (t < a - 1) t = MoonCalc.phaseNear(t + 29.53, k * 90.0)
            while (t < b) { l.add(t); t = MoonCalc.phaseNear(t + 29.53, k * 90.0) }; l.toDoubleArray() } } }

    /** Computed astronomical occasions falling on civil day [jdn] (in [zone]). */
    fun astronomical(jdn: Int): List<Occasion> {
        load()
        val out = ArrayList<Occasion>()
        val gy = CalMath.jdnToGregorian(jdn)[0]
        for (e in astro) {
            when (e.rule) {
                "season" -> {
                    val t = seasonJd(gy, e.kind)
                    if (localJdn(t) == jdn) out.add(Occasion(e, jdn, CalMath.jdToMillis(t)))
                }
                "moon_phase" -> {
                    for (t in phasesOf(gy)[e.kind and 3]) if (Math.abs(t - jdn) < 1.5 && localJdn(t) == jdn) out.add(Occasion(e, jdn, CalMath.jdToMillis(t)))
                }
                "qibla_sun" -> for (t in kaabaJd(gy)) if (localJdn(t) == jdn) out.add(Occasion(e, jdn, CalMath.jdToMillis(t)))
            }
        }
        return out
    }
}

package ir.nojum.calendar.cal

import ir.nojum.calendar.core.AppTime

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
    // L4: built locally in [load] and published together (a failed load leaves nothing half-filled, no duplicates on retry)
    @Volatile private var bySolar: Map<Int, List<EventDef>> = emptyMap()
    @Volatile private var byHijri: Map<Int, List<EventDef>> = emptyMap()
    @Volatile private var byGreg: Map<Int, List<EventDef>> = emptyMap()
    @Volatile private var ruled: List<EventDef> = emptyList()
    @Volatile private var astro: List<EventDef> = emptyList()
    /** zone used to place astronomical instants onto civil days */
    @JvmStatic @Volatile var zone: ZoneId = ZoneId.of("Asia/Tehran")
        set(v) { if (v != field) { field = v; synchronized(astroYears) { astroYears.clear() } } }
    /** L8: the user's lunar reckoning; the default of every API below (Real.configure sets it), so callers that pass nothing
     *  follow the user's setting instead of silently using IRAN. */
    @JvmStatic @Volatile var defaultHijriMode: HijriMode = HijriMode.IRAN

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
        val bs = HashMap<Int, MutableList<EventDef>>(); val bh = HashMap<Int, MutableList<EventDef>>(); val bg = HashMap<Int, MutableList<EventDef>>()
        val ru = ArrayList<EventDef>(); val ast = ArrayList<EventDef>()
        for (e in list) {
            when {
                e.calendar == EventCalendar.ASTRONOMICAL -> ast.add(e)
                e.rule == "fixed" -> when (e.calendar) {
                    EventCalendar.SOLAR -> bs.getOrPut(e.month * 32 + e.day) { ArrayList() }.add(e)
                    EventCalendar.HIJRI -> bh.getOrPut(e.month * 32 + e.day) { ArrayList() }.add(e)
                    else -> bg.getOrPut(e.month * 32 + e.day) { ArrayList() }.add(e)
                }
                else -> ru.add(e)
            }
        }
        bySolar = bs; byHijri = bh; byGreg = bg; ruled = ru; astro = ast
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

    val ALL_TYPES: Set<EventType> = EventType.values().toSet()

    /**
     * Occasions on civil day [jdn].
     * @param hijriMode lunar reckoning used for the NON-holiday lunar occasions (default: [defaultHijriMode], the user's setting).
     *   M1: lunar occasions that are official public holidays («تعطیل رسمی», by definition Iran's) are always placed by the
     *   official Iranian calendar ([HijriMode.IRAN]), so choosing Umm al-Qura / tabular / astronomical never moves Iran's red days.
     * @param includeAstronomical add equinoxes/solstices, moon phases, sun-over-Kaaba (computed; cached per Gregorian year — M3)
     * @param hijri the already computed Hijri date of [jdn] in [hijriMode] (M3: saves a conversion per cell); null = compute
     */
    @JvmOverloads
    fun forJdn(jdn: Int, hijriMode: HijriMode = defaultHijriMode, includeAstronomical: Boolean = true,
               types: Set<EventType> = ALL_TYPES, hijri: HijriDate? = null): List<Occasion> {
        load()
        val out = ArrayList<Occasion>()
        val j = Jalali.fromJdn(jdn)
        val g = CalMath.jdnToGregorian(jdn)
        val h = hijri?.takeIf { it.mode == hijriMode } ?: Hijri.fromJdn(jdn, hijriMode)
        val hIr = if (hijriMode == HijriMode.IRAN) h else Hijri.fromJdn(jdn, HijriMode.IRAN)
        bySolar[j.month * 32 + j.day]?.forEach { out.add(Occasion(it, jdn)) }
        // M1: holidays by the official calendar, the rest by the user's reckoning
        byHijri[hIr.month * 32 + hIr.day]?.forEach { if (it.holiday) out.add(Occasion(it, jdn)) }
        byHijri[h.month * 32 + h.day]?.forEach { if (!it.holiday) out.add(Occasion(it, jdn)) }
        byGreg[g[1] * 32 + g[2]]?.forEach { out.add(Occasion(it, jdn)) }
        for (e in ruled) {
            val lunarHoliday = e.calendar == EventCalendar.HIJRI && e.holiday && hijriMode != HijriMode.IRAN
            if (if (lunarHoliday) matchesRule(e, jdn, j, g, hIr, HijriMode.IRAN) else matchesRule(e, jdn, j, g, h, hijriMode)) out.add(Occasion(e, jdn))
        }
        if (includeAstronomical) out.addAll(astronomical(jdn))
        return out.filter { it.type in types }.sortedWith(compareBy({ !it.holiday }, { it.type.ordinal }))
    }

    /** Official public holiday (excludes ordinary Fridays). Holidays are always Iran-official (M1), whatever [hijriMode]. */
    fun isOfficialHoliday(jdn: Int, hijriMode: HijriMode = HijriMode.IRAN) =
        forJdn(jdn, HijriMode.IRAN, includeAstronomical = false).any { it.holiday }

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
        return AppTime.localJdn(ms, zone)   // H3
    }

    /** M3: astronomical occasions of one Gregorian year (civil JDN in [zone] → occasions), computed once per year. */
    private val astroYears = object : LinkedHashMap<Int, Map<Int, List<Occasion>>>(8, .75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<Int, Map<Int, List<Occasion>>>?) = size > 6
    }

    private fun astroYear(gy: Int): Map<Int, List<Occasion>> {
        synchronized(astroYears) { astroYears[gy]?.let { return it } }
        val first = CalMath.gregorianToJdn(gy, 1, 1); val last = CalMath.gregorianToJdn(gy + 1, 1, 1) - 1
        val m = HashMap<Int, MutableList<Occasion>>()
        fun put(e: EventDef, t: Double) { val d = localJdn(t); if (d in first..last) m.getOrPut(d) { ArrayList() }.add(Occasion(e, d, CalMath.jdToMillis(t))) }
        for (e in astro) {
            when (e.rule) {
                "season" -> put(e, SolarCalc.seasonJdUT(gy, e.kind))
                "moon_phase" -> {
                    // every phase of this kind from mid-December to mid-January of the next year; each found once (dedup by civil day)
                    val seen = HashSet<Int>(); var t = first - 20.0
                    while (t < last + 20.0) {
                        val p = MoonCalc.phaseNear(t, e.kind * 90.0)
                        val d = localJdn(p); if (d in first..last && seen.add(d)) m.getOrPut(d) { ArrayList() }.add(Occasion(e, d, CalMath.jdToMillis(p)))
                        t = p + 29.530588   // |p − t| < 15 d, so this always advances and never skips a lunation
                    }
                }
                "qibla_sun" -> for (t in Qibla.sunOverKaabaJdUT(gy)) put(e, t)
            }
        }
        val r: Map<Int, List<Occasion>> = m
        synchronized(astroYears) { astroYears[gy] = r }
        return r
    }

    /** Computed astronomical occasions falling on civil day [jdn] (in [zone]). */
    fun astronomical(jdn: Int): List<Occasion> {
        load()
        return astroYear(CalMath.jdnToGregorian(jdn)[0])[jdn] ?: emptyList()
    }
}

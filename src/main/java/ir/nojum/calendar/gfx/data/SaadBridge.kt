package ir.nojum.calendar.gfx.data

import ir.nojum.calendar.cal.Hijri
import ir.nojum.calendar.cal.HijriMode
import ir.nojum.calendar.saad.Fact
import ir.nojum.calendar.saad.Place
import ir.nojum.calendar.saad.SaadCalendar
import ir.nojum.calendar.saad.Sources
import ir.nojum.calendar.saad.Verdict

/**
 * v12.2 — host bridge for the sourced Saad/Nahs engine (astro/saad/SaadCalendar.kt).
 *  - The app's own Hijri date (official Iranian table / the method chosen in Settings) is handed to the engine through
 *    [SaadCalendar.officialHijri], so the Makarim day always matches the Hijri date the calendar shows.
 *  - Only texts with book/volume/page and computed astronomy leave this bridge; no score, weight or colour is added.
 *  - Every string here is labelled «تفسیر سنتی — نه پیش‌بینی علمی» by the caller.
 */
object SaadBridge {
    const val LABEL = "تفسیر سنتی — نه پیش‌بینی علمی"
    @Volatile var mode: HijriMode = HijriMode.IRAN
    private val lock = Any()

    init { install() }
    fun install() {
        SaadCalendar.officialHijri = { jdn -> try { val h = Hijri.fromJdn(jdn, mode); intArrayOf(h.year, h.month, h.day) } catch (_: Throwable) { null } }
    }
    /** true when the app's Hijri month comes from the published official Iranian table (otherwise it is the app's prediction). */
    fun official(jdn: Int): Boolean = try { val h = Hijri.fromJdn(jdn, mode); mode == HijriMode.IRAN && Hijri.isIranMonthOfficial(h.year, h.month) } catch (_: Throwable) { false }

    fun place(name: String, lat: Double, lon: Double) = Place(name, lat, lon)

    /** Runs [f] with the engine's clock offset set for [tzHours] (the engine keeps one global offset). */
    fun <T> at(tzHours: Double, f: () -> T): T = synchronized(lock) { install(); SaadCalendar.tzHours = tzHours; f() }

    /** Short day line for cards / notifications: the Makarim keyword in the book's own words, plus the yearly nahs day.
     *  v12.4 (review N-H3 / core N2/N3): lock-free table lookup on the Hijri date the card SHOWS (so it follows «روز قمری از
     *  مغرب» too); it no longer waits for a running sa'd finder search. */
    fun dayShortFor(hm: Int, hd: Int): String = ir.nojum.calendar.saad.SaadRules.classify(hm, hd).short   // hm: 1-based Hijri month (the app's convention)
    /** 13.2.1: the sourced سعد/نحس/عادی label of civil day [jdn] on the app's Hijri date (official Iranian table or the chosen method,
     *  with the user's ± correction from Settings › تقویم, the same date the calendar shows). */
    fun verdict(jdn: Int): ir.nojum.calendar.saad.DayVerdict? = try { val h = Hijri.fromJdn(jdn, mode); ir.nojum.calendar.saad.SaadRules.classify(h.month, h.day) } catch (_: Throwable) { null }
    private val monthCache = java.util.concurrent.ConcurrentHashMap<String, List<ir.nojum.calendar.saad.DayVerdict?>>()
    /** Verdicts for [len] civil days from [startJdn], cached per mode and user correction. */
    fun month(startJdn: Int, len: Int): List<ir.nojum.calendar.saad.DayVerdict?> {
        val k = "$startJdn|$len|$mode|${Hijri.userAdjustDays}"
        monthCache[k]?.let { return it }
        val r = (0 until len).map { verdict(startJdn + it) }
        if (monthCache.size > 24) monthCache.clear(); monthCache[k] = r; return r
    }
    fun dayShort(jdn: Int, pl: Place, tzHours: Double): String = try { val h = Hijri.fromJdn(jdn, mode); dayShortFor(h.month, h.day) }
        catch (_: Throwable) { at(tzHours) { val h = SaadCalendar.hijri(jdn, pl); dayShortFor(h.m + 1, h.d) } }
    fun verdictFa(v: Verdict) = when (v) {
        Verdict.GOOD -> "متن، روز را نیک شمرده"
        Verdict.GOOD_WITH_EXCEPTION -> "نیک، با استثنایی که متن نام برده"
        Verdict.MIXED -> "متن آن را «ممزوج» خوانده"
        Verdict.BAD -> "متن آن را ناپسند/نحس شمرده"
    }
    class DayLines(val hijriText: String, val official: Boolean, val makarimAr: String, val makarimFa: String, val keyword: String, val verdict: String,
                   val yearlyNahs: Boolean, val facts: List<Fact>)
    fun day(jdn: Int, pl: Place, tzHours: Double): DayLines = at(tzHours) {
        val d = SaadCalendar.day(jdn, pl)
        DayLines(ir.nojum.calendar.saad.Cal.fa(d.hijri.d) + " " + d.hijri.monthName + " " + ir.nojum.calendar.saad.Cal.fa(d.hijri.y), official(jdn),
            d.makarim.ar, d.makarim.fa, d.makarim.keyword, verdictFa(d.makarim.verdict), d.yearlyNahs, d.facts.toList())
    }
    val MAKARIM_REF get() = Sources.MAKARIM_REF
    val BIHAR_REF get() = Sources.BIHAR_NAHS.book + "، " + Sources.BIHAR_NAHS.ref
    val BIHAR_URL get() = Sources.BIHAR_NAHS.url
}

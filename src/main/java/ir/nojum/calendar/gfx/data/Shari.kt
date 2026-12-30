package ir.nojum.calendar.gfx.data

import ir.nojum.calendar.astro.Body
import ir.nojum.calendar.astro.Eclipses
import ir.nojum.calendar.astro.LunarEclipseType
import ir.nojum.calendar.astro.Observer
import ir.nojum.calendar.astro.RiseSet
import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.PrayerCalc
import ir.nojum.calendar.cal.PrayerSettings
import ir.nojum.calendar.cal.PrayerTime
import ir.nojum.calendar.cal.Qibla
import java.time.Instant
import java.time.ZoneId

/**
 * v12.0.5 exact shar'i times (NEXT_BATCH item 2). Everything is computed from the same verified solar engine as the prayer times
 * (cal.PrayerCalc, un-rounded `exactMillis`) and astro.Eclipses — no tables, no fixed offsets.
 * Definitions and their sources (shown in the page next to each value):
 *  - midnight, Sistani / Khamenei: middle of sunset → true dawn (fajr)  — sistani.org/persian/qa/0826 ; leader.ir/fa/content/24852
 *  - midnight, Imam Khomeini: middle of sunset → sunrise                 — fa.wikishia.net «نیمه‌شب شرعی» (citing Tahrir al-Wasila)
 *  - last third of the night: last third of sunset → fajr               — sistani.org/arabic/qa/0268
 *  - zawal (ظهر شرعی): Sun's meridian transit; Sistani also defines it as the middle of sunrise → sunset (sistani.org/persian/qa/0826) — both shown
 *  - fasting: true dawn (fajr) → maghrib of the selected method
 *  - Sun over the Kaaba: day of the year when the Sun's declination at Makkah's transit is closest to the Kaaba's latitude (Qibla.sunOverKaabaJdUT)
 *  - Salat al-Ayat: obligatory for a solar or lunar eclipse, even partial (Sistani, توضیح المسائل م. ۱۴۷۰ — sistani.org/persian/book/50/64);
 *    its time runs from the start of the eclipse until it ends (م. ۲۰۲۶ — sistani.org/persian/book/26575/7316). Penumbral lunar eclipses are
 *    listed separately: the Moon is not visibly darkened, so no ruling is claimed for them.
 */
object Shari {
    class Day(val sunset: Long, val maghrib: Long, val fajrNext: Long, val sunriseNext: Long, val fajr: Long, val sunrise: Long, val transit: Long,
              val midnightJafari: Long, val midnightKhomeini: Long, val lastThird: Long, val zawalMid: Long, val fastMs: Long)

    /** M6: [elevM] defaults to the current place's elevation ([Real.elevM]) so this page matches the prayer times shown elsewhere. */
    fun day(jdn: Int, lat: Double, lon: Double, zone: ZoneId, s: PrayerSettings = Real.prayerSettings, elevM: Double = Real.elevM): Day? {
        val a = PrayerCalc.compute(jdn, lat, lon, elevM, zone, s); val b = PrayerCalc.compute(jdn + 1, lat, lon, elevM, zone, s)
        fun g(p: ir.nojum.calendar.cal.PrayerDay, t: PrayerTime) = p.exactMillis[t]?.takeIf { it != Long.MIN_VALUE }
        val ss = g(a, PrayerTime.SUNSET) ?: return null; val fn = g(b, PrayerTime.FAJR) ?: return null; val rn = g(b, PrayerTime.SUNRISE) ?: return null
        val sr = g(a, PrayerTime.SUNRISE) ?: return null; val fj = g(a, PrayerTime.FAJR) ?: return null; val tr = g(a, PrayerTime.DHUHR) ?: return null
        val mg = g(a, PrayerTime.MAGHRIB) ?: ss
        return Day(ss, mg, fn, rn, fj, sr, tr, (ss + fn) / 2, (ss + rn) / 2, ss + (fn - ss) * 2 / 3, (sr + ss) / 2, mg - fj)
    }

    /** Instants (epoch ms) when the Sun stands over the Kaaba in Gregorian [year]. */
    fun kaaba(year: Int): List<Long> = Qibla.sunOverKaabaJdUT(year).map { CalMath.jdToMillis(it) }

    class Ecl(val solar: Boolean, val title: String, val startMs: Long, val maxMs: Long, val endMs: Long, val magnitude: Double,
              val altAtMax: Double, val ayat: Boolean, val obscuration: Double = Double.NaN)

    /** Eclipses visible from [obs] from [fromMs] on (scans [years] Gregorian years). [ayat] = solar, or lunar with umbral phase while the Moon is up. */
    fun eclipses(fromMs: Long, obs: Observer, years: Int = 3): List<Ecl> {
        val y0 = Instant.ofEpochMilli(fromMs).atZone(ZoneId.of("UTC")).year
        val out = ArrayList<Ecl>()
        for (y in y0 until y0 + years) {
            for (e in try { Eclipses.solarEclipses(y) } catch (_: Throwable) { emptyList() }) {
                val l = Eclipses.solarLocal(e, obs); val s = l.startMs; val m = l.maxMs; val en = l.endMs
                if (!l.visible || s == null || m == null || en == null || en < fromMs) continue
                out += Ecl(true, if (l.magnitude < .999) "خورشیدگرفتگی جزئی (در افق شما)" else e.type.fa, s, m, en, l.magnitude, l.altitudeAtMaxDeg, true, l.obscuration)
            }
            for (e in try { Eclipses.lunarEclipses(y) } catch (_: Throwable) { emptyList() }) {
                if ((e.p4 ?: e.maxMs) < fromMs) continue
                if (e.type == LunarEclipseType.PENUMBRAL) {
                    val l = Eclipses.lunarLocal(e, obs)
                    if (l.visible) out += Ecl(false, e.type.fa, l.startMs ?: e.maxMs, e.maxMs, l.endMs ?: e.maxMs, e.penumbralMagnitude, l.altitudeAtMaxDeg, false)
                    continue
                }
                // umbral phase U1..U4 while the Moon is above the horizon
                val u1 = e.u1 ?: continue; val u4 = e.u4 ?: continue
                var vs: Long? = null; var ve: Long? = null; var t = u1
                while (t <= u4) { if (RiseSet.horizontal(Body.MOON, t, obs, true).altitudeDeg > 0) { if (vs == null) vs = t; ve = t }; t += 60_000L }
                if (vs == null || ve == null) continue
                out += Ecl(false, e.type.fa, vs, e.maxMs, ve, e.umbralMagnitude, RiseSet.horizontal(Body.MOON, e.maxMs, obs, true).altitudeDeg, true)
            }
        }
        return out.sortedBy { it.startMs }
    }

    const val SRC_MID_SISTANI = "sistani.org/persian/qa/0826"
    const val SRC_MID_LEADER = "leader.ir/fa/content/24852"
    const val SRC_MID_KHOMEINI = "fa.wikishia.net «نیمه‌شب شرعی»"
    const val SRC_THIRD = "sistani.org/arabic/qa/0268"
    const val SRC_AYAT = "توضیح المسائل آیت‌الله سیستانی، مسأله‌ی ۱۴۷۰ (sistani.org/persian/book/50/64)"
    const val SRC_AYAT_TIME = "توضیح المسائل جامع، مسأله‌ی ۲۰۲۶ (sistani.org/persian/book/26575/7316)"
}

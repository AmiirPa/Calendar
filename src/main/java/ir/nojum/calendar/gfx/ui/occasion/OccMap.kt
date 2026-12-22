package ir.nojum.calendar.gfx.ui.occasion

import ir.nojum.calendar.cal.*
import kotlin.math.*

/**
 * v12.0.12 items #64 / #66 — which scene a civil day gets.
 *
 * Every day of the year has a scene: occasion days get their dedicated hand-made scene ([Occ] ≠ DAILY); every other day gets a
 * DAILY scene composed from the real context of that day ([DayCtx]: Jalali month & season, real moon phase, real sun altitude
 * for the user's place and time, and a curated per-day motif chosen deterministically from the day of the Jalali year, so a
 * date looks the same every year and consecutive days never repeat).
 *
 * Event ids are the ids of assets/cal/events.json (cal/Events.kt). Days are resolved from Jalali / Hijri (IRAN reckoning by
 * default) directly, so the module needs no Res/asset access and works in widgets / the JVM harness.
 *
 *  | Scene              | Calendar · day(s)                          | events.json ids            | tone      |
 *  |--------------------|--------------------------------------------|----------------------------|-----------|
 *  | NOWRUZ             | Jalali 1/1 – 1/12                          | 1, 2, 4, 6, 7, 11, 15      | festive   |
 *  | SIZDAH             | Jalali 1/13                                | 16                         | festive   |
 *  | CHAHARSHANBE_SURI  | eve of last Wednesday of Esfand (Tuesday)  | 400 (399)                  | festive   |
 *  | YALDA              | Jalali 9/30 (+ 10/1 morning)               | 325, 327, 652              | festive   |
 *  | MEHREGAN           | Jalali 7/10, 7/16                          | 238, 243                   | festive   |
 *  | SEPANDARMAZGAN     | Jalali 11/29                               | 395                        | festive   |
 *  | BAHMAN22           | Jalali 11/22 (11/12 – 11/22 dahe-ye fajr)  | 392 (387, 391)             | national  |
 *  | OIL                | Jalali 12/29                               | 428                        | national  |
 *  | NATIONAL_MOURNING  | Jalali 3/14 – 3/15                         | 85                         | mourning  |
 *  | MUHARRAM           | Hijri 1/1 – 1/8, 1/11 – 1/30               | 429, 430, 433–436          | mourning  |
 *  | TASUA              | Hijri 1/9                                  | 431                        | mourning  |
 *  | ASHURA             | Hijri 1/10                                 | 432                        | mourning  |
 *  | SAFAR              | Hijri 2/1 – 2/19, 2/21 – 2/27              | 437–439                    | mourning  |
 *  | ARBAEEN            | Hijri 2/20 (2/13 – 2/20 walk)              | 440                        | mourning  |
 *  | MOURNING           | Hijri 2/28, 2/30, 3/8, 7/25, 10/25, 9/21… | 441, 442, 444, 470, 493    | mourning  |
 *  | FATEMIYEH          | Hijri 5/13 – 5/15, 6/1 – 6/3               | 456, 457                   | mourning  |
 *  | RAMADAN            | Hijri 9/1–30 (not Qadr)                  | 480, 482                   | spiritual |
 *  | QADR               | Hijri 9/18 – 9/23                          | 483, 485, 486, 488         | spiritual |
 *  | EID_FITR           | Hijri 10/1 – 10/2                          | 489, 490                   | festive   |
 *  | ARAFA_ADHA         | Hijri 12/9 – 12/10                         | 504, 506                   | festive   |
 *  | GHADIR             | Hijri 12/18                                | 508                        | festive   |
 *  | MABATH             | Hijri 7/27                                 | 471                        | festive   |
 *  | NIMEH_SHABAN       | Hijri 8/15 (8/3 – 8/5 sha'baniyeh lights)  | 478, 479, 472, 473, 475    | festive   |
 *  | MAWLID             | Hijri 3/12 – 3/17, 7/13, 6/20, 11/11, 8/3–5,| 446, 449–451, 466, 461, 499| festive   |
 *  |                    | 7/10, 11/1, 9/15, 7/1, 12/15, 5/5, 12/24   | (v13.1.6 shrine per birth) |           |
 *  | REPUBLIC           | Jalali 1/12                                | —                          | national  |
 *  | KHORRAMSHAHR · PERSIAN_GULF · SADEH · TIRGAN · POET (1/2, 25/2, 20/7) | Jalali 3/3, 2/10, 11/10, 4/13 | — | v13.1.6 |
 *  | DAILY              | every other day                            | —                          | calm      |
 *
 * Priority when two overlap (e.g. Nowruz inside Ramadan 1405–1407): mourning day > dedicated festive day > month-long theme.
 */
enum class Occ(val tone: Int /*0 calm 1 festive 2 mourning 3 spiritual 4 national*/, val fa: String) {
    NOWRUZ(1, "نوروز"), SIZDAH(1, "سیزده‌بدر"), CHAHARSHANBE_SURI(1, "چهارشنبه‌سوری"), YALDA(1, "شب یلدا"), MEHREGAN(1, "مهرگان"),
    SEPANDARMAZGAN(1, "سپندارمذگان"), BAHMAN22(4, "۲۲ بهمن"), OIL(4, "ملی شدن صنعت نفت"), NATIONAL_MOURNING(2, "سوگ ملی"),
    MUHARRAM(2, "محرم"), TASUA(2, "تاسوعا"), ASHURA(2, "عاشورا"), SAFAR(2, "صفر"), ARBAEEN(2, "اربعین"), MOURNING(2, "سوگواری"),
    FATEMIYEH(2, "فاطمیه"), RAMADAN(3, "رمضان"), QADR(3, "شب‌های قدر"), EID_FITR(1, "عید فطر"), ARAFA_ADHA(1, "عید قربان"),
    GHADIR(1, "عید غدیر"), MABATH(1, "مبعث"), NIMEH_SHABAN(1, "نیمهٔ شعبان"), MAWLID(1, "میلاد"),
    // v13.1.6: national / cultural days that used to fall back to another scene
    REPUBLIC(4, "روز جمهوری اسلامی"), KHORRAMSHAHR(4, "آزادسازی خرمشهر"), PERSIAN_GULF(4, "روز خلیج فارس"), SADEH(1, "جشن سده"),
    TIRGAN(1, "جشن تیرگان"), POET(1, "بزرگداشت شاعران"), DAILY(0, "روزانه");
    val mourning get() = tone == 2
}

/** Everything a scene needs about "today", computed once per minute (never in the draw loop). Mutable + reused. */
class DayCtx {
    @JvmField var jdn = 0; @JvmField var jy = 0; @JvmField var jm = 1; @JvmField var jd = 1; @JvmField var doy = 1
    @JvmField var hm = 1; @JvmField var hd = 1
    /** v12.4 (review N-M2): Hijri method and UTC offset the day fields were computed with; a change recomputes them. */
    @JvmField var mode: HijriMode? = null; @JvmField var off = Int.MIN_VALUE
    @JvmField var occ = Occ.DAILY; @JvmField var variant = 0
    /** real sun altitude (deg) at the user's place now; 0..1 night→day light level derived from it. */
    @JvmField var sunAlt = 30f; @JvmField var light = 1f
    /** 0 night, 1 dawn, 2 day, 3 dusk */
    @JvmField var tod = 2
    /** sun azimuth progress across the sky 0 (east) .. 1 (west) for placing the sun / moon. */
    @JvmField var sunU = .5f
    @JvmField var moonIllum = .5f; @JvmField var waxing = true; @JvmField var moonAlt = 20f; @JvmField var moonU = .3f
    @JvmField var season = 0; @JvmField var motif = 0; @JvmField var biome = 0; @JvmField var seed = 0; @JvmField var weather = 0
    @JvmField var dark = true
    override fun toString() = "jy=$jy $jm/$jd hijri $hm/$hd occ=$occ v=$variant tod=$tod sun=${"%.1f".format(sunAlt)} moon=${"%.2f".format(moonIllum)}${if (waxing) "+" else "-"} biome=$biome motif=$motif w=$weather"
}

object OccMap {
    /** user place for sun / moon (host sets it from the saved city; default Tehran). */
    @JvmStatic var lat = 35.6892; @JvmStatic var lon = 51.3890
    /** v12.2: last real weather (WMO code mapped by [weatherOf]) and when it was read (epoch ms; 0 = never). Set by the host. */
    @JvmStatic @Volatile var realWeather = -1; @JvmStatic @Volatile var realWeatherAt = 0L
    /** WMO weather code → 0 clear, 1 clouds/fog, 2 rain/drizzle/thunder, 3 snow; −1 unknown. */
    @JvmStatic fun weatherOf(code: Int): Int = when (code) { 0, 1 -> 0; 2, 3, 45, 48 -> 1; in 51..67, in 80..82, in 95..99 -> 2; in 71..77, 85, 86 -> 3; else -> -1 }
    @JvmStatic var hijriMode = HijriMode.IRAN

    /** Scene for a civil day (pure, cheap; no assets). Returns the scene and writes the variant into [out] if given. */
    fun occasionOf(jdn: Int, out: DayCtx? = null): Occ {
        val j = Jalali.fromJdn(jdn); val h = try { Hijri.fromJdn(jdn, hijriMode) } catch (_: Throwable) { Hijri.fromJdn(jdn, HijriMode.TABULAR) }
        var v = 0
        fun r(o: Occ, vv: Int = 0): Occ { v = vv; out?.variant = vv; return o }
        val m = h.month; val d = h.day; val jm = j.month; val jd = j.day
        // 1) mourning days (highest priority)
        if (m == 1 && d == 10) return r(Occ.ASHURA)
        if (m == 1 && d == 9) return r(Occ.TASUA)
        if (m == 2 && d == 20) return r(Occ.ARBAEEN)
        if (m == 2 && (d == 28 || d >= 29 && d == h.monthLength)) return r(Occ.MOURNING, if (d == 28) 1 else 2)   // 441 Prophet & Imam Hassan, 442 Imam Reza
        if ((m == 6 && d in 1..3) || (m == 5 && d in 13..15)) return r(Occ.FATEMIYEH, if (m == 6 && d == 3) 1 else 0)
        if (m == 9 && d in 19..21) return r(Occ.QADR, d - 19 + 1)   // 485 (19: strike), 21: martyrdom of Imam Ali — Qadr nights carry it
        // v13.1.6: each martyrdom has its own variant (3 Imam Askari, 4 Imam Kazim, 5 Imam Sadiq, 6 Imam Sajjad, 7 Imam Hadi)
        if (m == 3 && d == 8) return r(Occ.MOURNING, 3)
        if (m == 7 && d == 25) return r(Occ.MOURNING, 4)
        if (m == 10 && d == 25) return r(Occ.MOURNING, 5)
        if (m == 1 && d == 25) return r(Occ.MOURNING, 6)
        if (m == 7 && d == 3) return r(Occ.MOURNING, 7)
        if (m == 11 && d == 29) return r(Occ.MOURNING, 8)                 // v13.1.6: Imam Jawad (Kadhimiya)
        if (m == 7 && d == 15) return r(Occ.MOURNING, 9)                  // v13.1.6: Hazrat Zaynab (Damascus)
        if (m == 12 && d == 7) return r(Occ.MOURNING, 10)                 // v13.1.6: Imam Baqir (al-Baqi)
        if (jm == 3 && (jd == 14 || jd == 15)) return r(Occ.NATIONAL_MOURNING)
        if (m == 1) return r(Occ.MUHARRAM, if (d < 9) 0 else 1)          // 0: first decade (before Ashura), 1: after Ashura
        if (m == 2 && d in 13..19) return r(Occ.ARBAEEN, 1)               // the walk (variant 1: pilgrims on the road)
        if (m == 2) return r(Occ.SAFAR)
        // 2) dedicated festive / national days
        if (jm == 1 && jd == 13) return r(Occ.SIZDAH)
        if (jm == 1 && jd == 12) return r(Occ.REPUBLIC)                   // v13.1.6: Islamic Republic day (was the Nowruz scene)
        if (jm == 1 && jd <= 12) return r(Occ.NOWRUZ, if (jd <= 4) 0 else 1)
        if (jm == 12 && isChaharshanbeSuriEve(jdn, j)) return r(Occ.CHAHARSHANBE_SURI)
        if (jm == 9 && jd == 30) return r(Occ.YALDA)
        if (m == 10 && (d == 1 || d == 2)) return r(Occ.EID_FITR)
        if (m == 12 && (d == 9 || d == 10)) return r(Occ.ARAFA_ADHA, if (d == 9) 1 else 0)
        if (m == 12 && d == 18) return r(Occ.GHADIR)
        if (m == 7 && d == 27) return r(Occ.MABATH)
        if (m == 8 && d == 15) return r(Occ.NIMEH_SHABAN)
        // v13.1.6: each Sha'baniyeh birth its own shrine (3 Imam Husayn, 4 Abbas, 5 Imam Sajjad) — they shared the 15 Sha'ban lights
        if (m == 8 && d == 3) return r(Occ.MAWLID, 7)
        if (m == 8 && d == 4) return r(Occ.MAWLID, 8)
        if (m == 8 && d == 5) return r(Occ.MAWLID, 9)
        if (m == 7 && d == 10) return r(Occ.MAWLID, 4)                    // Imam Jawad (Kadhimiya)
        if (m == 11 && d == 1) return r(Occ.MAWLID, 5)                    // Hazrat Masumeh, Girls' day (Qom)
        if (m == 9 && d == 15) return r(Occ.MAWLID, 6)                    // Imam Hasan (Medina)
        if (m == 7 && d == 1) return r(Occ.MAWLID, 10)                    // Imam Baqir (Medina)
        if (m == 12 && d == 15) return r(Occ.MAWLID, 11)                  // Imam Hadi (Samarra)
        if (m == 5 && d == 5) return r(Occ.MAWLID, 12)                    // Hazrat Zaynab, Nurses' day (Damascus)
        if (m == 12 && d == 24) return r(Occ.MAWLID, 13)                  // Mubahala
        if (m == 4 && d == 8) return r(Occ.MAWLID, 14)                    // v13.1.6: Imam Hasan Askari (Samarra)
        if (m == 8 && d == 11) return r(Occ.MAWLID, 15)                   // v13.1.6: Ali Akbar, Youth day (Karbala)
        if (m == 3 && d in 12..17) return r(Occ.MAWLID, 0)                // week of unity → Prophet's birthday (17)
        if ((m == 7 && d == 13)) return r(Occ.MAWLID, 1)                  // 466 Imam Ali
        if ((m == 6 && d == 20)) return r(Occ.MAWLID, 2)                  // 461 Hazrat Fatemeh, Mother's day
        if ((m == 11 && d == 11)) return r(Occ.MAWLID, 3)                 // 499 Imam Reza
        if (jm == 11 && jd == 22) return r(Occ.BAHMAN22)
        if (jm == 11 && jd in 12..21) return r(Occ.BAHMAN22, 1)            // v13.1.6: Dahe-ye Fajr keeps the drawn national scene
        if (jm == 12 && jd == 29) return r(Occ.OIL)
        if (jm == 7 && (jd == 10 || jd == 16)) return r(Occ.MEHREGAN)
        if (jm == 11 && jd == 29) return r(Occ.SEPANDARMAZGAN)
        if (jm == 10 && jd == 1) return r(Occ.YALDA, 1)
        // v13.1.6: national and cultural days with their own scene
        if (jm == 3 && jd == 3) return r(Occ.KHORRAMSHAHR)
        if (jm == 2 && jd == 10) return r(Occ.PERSIAN_GULF)
        if (jm == 11 && jd == 10) return r(Occ.SADEH)
        if (jm == 4 && jd == 13) return r(Occ.TIRGAN)
        if (jm == 2 && jd == 1) return r(Occ.POET, 0)                      // Saadi
        if (jm == 2 && jd == 25) return r(Occ.POET, 1)                     // Ferdowsi, Persian language day
        if (jm == 7 && jd == 20) return r(Occ.POET, 2)                     // Hafez
        if (m == 9 && d == 23) return r(Occ.QADR, 4)                       // v13.1.6: the 23rd night of Qadr (was the Ramadan scene)
        // 3) month-long themes
        if (m == 9) return r(Occ.RAMADAN, if (d >= 18 && d <= 23) 1 else 0)
        return r(Occ.DAILY, 0)
    }

    /** 400: the evening of the last Tuesday of the Jalali year (rule last_weekday). */
    fun isChaharshanbeSuriEve(jdn: Int, j: JalaliDate = Jalali.fromJdn(jdn)): Boolean {
        if (j.month != 12 || CalMath.weekdaySat0(jdn) != 3) return false
        return Jalali.fromJdn(jdn + 7).month != 12
    }

    // ---------- daily composition tables (#66) ----------
    /** biome per Jalali month (three per month, rotated day by day so neighbours always differ). 0 orchard 1 meadow-mountain 2 wheat 3 desert 4 gulf coast
     *  5 caspian/paddy 6 vineyard 7 autumn hills 8 hyrcanian forest 9 alborz snow 10 snowy village 11 thaw. */
    val BIOMES = arrayOf(intArrayOf(0, 1, 5), intArrayOf(1, 0, 6), intArrayOf(2, 1, 6), intArrayOf(3, 2, 4), intArrayOf(5, 4, 3), intArrayOf(6, 2, 4),
        intArrayOf(7, 6, 1), intArrayOf(8, 7, 5), intArrayOf(7, 8, 9), intArrayOf(9, 10, 8), intArrayOf(10, 9, 11), intArrayOf(11, 1, 0))
    /** motif ids per month (see DailyScene.MOTIF_NAMES), curated Iranian flora / fauna / landscape per month. */
    val MOTIFS = arrayOf(
        intArrayOf(0, 1, 2, 3, 4, 5),        // Farvardin: almond blossom, tulips, swallows, cypress, hyacinth, butterflies
        intArrayOf(6, 7, 8, 1, 5, 3),        // Ordibehesht: damask rose, poppies, hoopoe-less songbirds (flock), tulips, butterflies, cypress
        intArrayOf(9, 7, 5, 10, 8, 3),       // Khordad: wheat, poppies, butterflies, mulberry/cherry branch, birds, cypress
        intArrayOf(11, 12, 13, 14, 9, 15),   // Tir: camel caravan, date palms, fireflies, badgir (windcatchers), wheat, stars
        intArrayOf(16, 12, 13, 17, 14, 15),  // Mordad: lenj (dhow), palms, fireflies, sunflowers, badgir, stars
        intArrayOf(18, 17, 19, 16, 13, 10),  // Shahrivar: grapes, sunflowers, figs/pistachio branch, lenj, fireflies, cherry
        intArrayOf(20, 21, 22, 18, 3, 19),   // Mehr: pomegranate tree, cranes, quince, grapes, cypress, pistachio
        intArrayOf(23, 24, 21, 25, 20, 26),  // Aban: chinar leaves, saffron crocus, cranes, persimmon, pomegranate, deer (maral)
        intArrayOf(27, 25, 23, 26, 28, 3),   // Azar: persian cat, persimmon, chinar leaves, maral, mouflon, cypress
        intArrayOf(28, 29, 27, 26, 3, 30),   // Dey: mouflon, damavand alpenglow, persian cat, maral, cypress, snow birch
        intArrayOf(30, 27, 29, 28, 31, 26),  // Bahman: snow birch, cat, damavand, mouflon, frozen lake, maral
        intArrayOf(32, 33, 0, 4, 2, 34),     // Esfand: sabzeh sprouts, goldfish, almond buds, hyacinth, swallows, snowmelt stream
    )

    /** Fills [c] for the instant [ms] at UTC offset [offMin] (call once a minute). */
    fun fill(c: DayCtx, ms: Long, offMin: Int) {
        val jdn = CalMath.jdnOfMillis(ms, offMin)
        val jd0 = CalMath.millisToJd(ms)
        if (jdn != c.jdn || c.mode != hijriMode || c.off != offMin) {
            c.jdn = jdn; c.mode = hijriMode; c.off = offMin; val j = Jalali.fromJdn(jdn); c.jy = j.year; c.jm = j.month; c.jd = j.day
            c.doy = (if (j.month <= 6) (j.month - 1) * 31 else 186 + (j.month - 7) * 30) + j.day
            val h = try { Hijri.fromJdn(jdn, hijriMode) } catch (_: Throwable) { Hijri.fromJdn(jdn, HijriMode.TABULAR) }; c.hm = h.month; c.hd = h.day
            c.variant = 0; c.occ = occasionOf(jdn, c)
            c.season = (j.month - 1) / 3
            // deterministic per date (same every year): biome rotates through the month's three, motif permutes; neighbours always differ
            val b = BIOMES[j.month - 1]; c.biome = b[c.doy % 3]
            val mo = MOTIFS[j.month - 1]; c.motif = mo[(j.day * 5) % mo.size]   // 5 is coprime with 6 → consecutive days never share a motif
            c.seed = c.doy * 97 + 11
            // v12.2 (#134): no invented weather. −1 = unknown (no particles, no clouds); otherwise the last real reading (≤ 3 h old)
            // fetched by the weather page: 0 clear, 1 clouds, 2 rain, 3 snow (WMO code mapping in [weatherOf]).
            try { val jdNoon = CalMath.jdAtMidnight(jdn) + .5 - offMin / 1440.0
                c.moonIllum = MoonCalc.illumination(jdNoon).toFloat(); c.waxing = MoonCalc.lonDiff(jdNoon) > 0 } catch (_: Throwable) {}
        }
        c.weather = if (realWeatherAt > 0L && ms - realWeatherAt in 0L..3 * 3_600_000L) realWeather else -1
        try {
            c.sunAlt = SolarCalc.altitude(jd0, lat, lon).toFloat()
            val later = SolarCalc.altitude(jd0 + 1.0 / 96, lat, lon).toFloat(); val rising = later > c.sunAlt
            c.light = OA.sm(-12f, 8f, c.sunAlt)
            c.tod = when { c.sunAlt < -8f -> 0; c.sunAlt < 7f -> if (rising) 1 else 3; else -> 2 }
            val minute = Math.floorMod((ms / 60000L + offMin), 1440L).toInt()
            c.sunU = ((minute - 360) / 720f).coerceIn(-.2f, 1.2f)
            // moon: rises ~50 min later each day; position from elongation (age) — good enough for placing it in the sky
            val ageFrac = if (c.waxing) acos((1 - 2 * c.moonIllum).coerceIn(-1f, 1f)) / (2 * PI.toFloat()) else 1f - acos((1 - 2 * c.moonIllum).coerceIn(-1f, 1f)) / (2 * PI.toFloat())
            val transitMin = (720 + ageFrac * 1440f) % 1440f
            var dm = minute - transitMin; if (dm > 720) dm -= 1440; if (dm < -720) dm += 1440
            c.moonU = .5f + dm / 720f; c.moonAlt = 60f * cos(dm / 720f * PI.toFloat())
        } catch (_: Throwable) {}
    }
}

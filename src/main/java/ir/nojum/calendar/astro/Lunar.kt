package ir.nojum.calendar.astro

import ir.nojum.calendar.astro.AMath.DEG
import ir.nojum.calendar.astro.AMath.RAD
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

enum class PhaseType(val targetDeg: Double, val fa: String, val en: String) {
    NEW(0.0, "مقارنه (ماه نو)", "New Moon"),
    FIRST_QUARTER(90.0, "تربیع اول", "First Quarter"),
    FULL(180.0, "استقبال (بدر)", "Full Moon"),
    LAST_QUARTER(270.0, "تربیع دوم", "Last Quarter"),
}

/** An exact principal phase. [isSupermoon]: geocentric distance < [Lunar.SUPERMOON_KM] at a new or full moon. */
data class MoonPhaseEvent(val type: PhaseType, val epochMs: Long, val distanceKm: Double, val isSupermoon: Boolean, val isMicromoon: Boolean)

/** Moon state at an instant (geocentric). */
data class MoonInfo(
    val epochMs: Long,
    /** illuminated fraction 0..1 */
    val illumination: Double,
    /** phase angle Sun–Moon–Earth, degrees */
    val phaseAngleDeg: Double,
    /** elongation in longitude Moon − Sun, 0..360 (0 new, 180 full) */
    val elongationLonDeg: Double,
    /** true angular elongation from the Sun, 0..180 */
    val elongationDeg: Double,
    val waxing: Boolean,
    /** days since the previous new moon */
    val ageDays: Double,
    /** position angle of the bright limb's midpoint, from celestial North through East, degrees (Meeus 48.5) */
    val brightLimbAngleDeg: Double,
    /** total (optical+physical) libration in longitude / latitude, degrees (Meeus ch.53) */
    val librationLonDeg: Double,
    val librationLatDeg: Double,
    val distanceKm: Double,
    /** geocentric apparent diameter, arcseconds */
    val diameterArcsec: Double,
    /** 0..7 descriptive phase: 0 new(محاق), 1 waxing crescent, 2 first quarter, 3 waxing gibbous, 4 full, 5 waning gibbous, 6 last quarter, 7 waning crescent */
    val phaseIndex: Int,
) {
    val phaseNameFa get() = Lunar.PHASE_NAMES_FA[phaseIndex]
    val phaseNameEn get() = Lunar.PHASE_NAMES_EN[phaseIndex]
}

/** One of the 28 lunar mansions (منازل قمر). */
data class LunarMansion(val index: Int, val fa: String, val ar: String, val translit: String, val startDeg: Double, val endDeg: Double)

/** Proximity of a body to the Sun in traditional terms. */
enum class SunProximity(val fa: String) {
    NONE("آزاد از شعاع"),
    /** تحت‌الشعاع: within 15° (planets) / 12° (Moon) of the Sun. */
    UNDER_BEAMS("تحت‌الشعاع"),
    /** احتراق: within 8°30' (planets) / 6° (Moon). */
    COMBUST("محترق"),
    /** صمیم / قلب الشمس: within 17' (cazimi). */
    CAZIMI("در صمیم شمس"),
}

object Lunar {
    const val SYNODIC_MONTH = 29.530588861
    /** Supermoon threshold (km): full/new moon closer than this (timeanddate/NASA-style popular definition). */
    var SUPERMOON_KM = 360000.0
    var MICROMOON_KM = 405000.0

    val PHASE_NAMES_FA = arrayOf("محاق / ماه نو", "هلال افزاینده", "تربیع اول", "احدب افزاینده", "بدر", "احدب کاهنده", "تربیع دوم", "هلال کاهنده")
    val PHASE_NAMES_EN = arrayOf("New Moon", "Waxing Crescent", "First Quarter", "Waxing Gibbous", "Full Moon", "Waning Gibbous", "Last Quarter", "Waning Crescent")

    // ---------------- phases ----------------
    private fun elong(jde: Double): Double {
        val nut = EarthFrame.nutation(jde)
        val m = Ephemeris.apparentEcliptic(Body.MOON, jde, nut); val s = Ephemeris.apparentEcliptic(Body.SUN, jde, nut)
        return AMath.norm360((m.lon - s.lon) * RAD)
    }

    /** Exact time (jde) of the phase nearest to the Meeus lunation number k (k=0 → 2000-01-06 new moon). */
    private fun phaseJde(k: Double, type: PhaseType): Double {
        // v12.4 perf (astro review #3): phase instants never change; memoise them by quarter-lunation index (each costs up to
        // 8 × (Moon + Sun + nutation) evaluations and is asked for again by every calendar cell / list refresh).
        val key = Math.round(k * 4.0)
        synchronized(phaseMemo) { phaseMemo[key]?.let { return it } }
        val v = phaseJde0(k, type)
        synchronized(phaseMemo) { phaseMemo[key] = v }
        return v
    }
    private val phaseMemo = object : java.util.LinkedHashMap<Long, Double>(256, .75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<Long, Double>?) = size > 1024 }
    private fun phaseJde0(k: Double, type: PhaseType): Double {
        val t = k / 1236.85
        var jde = 2451550.09766 + SYNODIC_MONTH * k + 0.00015437 * t * t
        repeat(8) {
            val d = AMath.norm180(elong(jde) - type.targetDeg)
            val dt = -d / 12.190749
            jde += dt
            if (abs(dt) < 1e-7) return jde
        }
        return jde
    }

    /** All principal phases with fromMs ≤ t < toMs, sorted. */
    fun phases(fromMs: Long, toMs: Long): List<MoonPhaseEvent> {
        val jd0 = AstroTime.jdFromMillis(fromMs)
        val k0 = floor((AstroTime.decimalYear(jd0) - 2000.0) * 12.3685) - 1
        val out = ArrayList<MoonPhaseEvent>()
        var k = k0
        while (true) {
            var past = false
            for (type in PhaseType.values()) {
                val jde = phaseJde(k + type.targetDeg / 360.0, type)
                val ms = AstroTime.millisFromJd(AstroTime.jdFromJde(jde))
                if (ms >= toMs) { past = true; continue }
                if (ms >= fromMs) out.add(event(type, jde, ms))
            }
            if (past) break
            k += 1.0
        }
        return out.sortedBy { it.epochMs }
    }

    private fun event(type: PhaseType, jde: Double, ms: Long): MoonPhaseEvent {
        val d = ElpMpp02.position(jde).r
        val syz = type == PhaseType.NEW || type == PhaseType.FULL
        return MoonPhaseEvent(type, ms, d, syz && d < SUPERMOON_KM, syz && d > MICROMOON_KM)
    }

    /** Next phase of [type] after [epochMs]. */
    fun nextPhase(epochMs: Long, type: PhaseType): MoonPhaseEvent =
        phases(epochMs, epochMs + 32L * 86400000).first { it.type == type }

    /** Previous phase of [type] before [epochMs]. */
    fun previousPhase(epochMs: Long, type: PhaseType): MoonPhaseEvent =
        phases(epochMs - 32L * 86400000, epochMs).last { it.type == type }

    // ---------------- info ----------------
    fun info(epochMs: Long): MoonInfo {
        val jd = AstroTime.jdFromMillis(epochMs)
        val m = Ephemeris.positionJd(Body.MOON, jd, false)
        val s = Ephemeris.positionJd(Body.SUN, jd, false)
        val psi = AMath.separationDeg(m.lonDeg, m.latDeg, s.lonDeg, s.latDeg)
        val rKm = s.distanceAU * AMath.AU_KM; val dKm = m.distanceKm
        val i = atan2(rKm * sin(psi * DEG), dKm - rKm * cos(psi * DEG)) * RAD
        val k = (1 + cos(i * DEG)) / 2
        val el = AMath.norm360(m.lonDeg - s.lonDeg)
        val chi = AMath.norm360(atan2(cos(s.decDeg * DEG) * sin((s.raDeg - m.raDeg) * DEG),
            sin(s.decDeg * DEG) * cos(m.decDeg * DEG) - cos(s.decDeg * DEG) * sin(m.decDeg * DEG) * cos((s.raDeg - m.raDeg) * DEG)) * RAD)
        // v12.4 perf (astro review #3): only the previous new moon is needed — estimate its lunation number from the elongation
        // and solve that one phase (memoised), instead of a full 32-day four-phase search on every call.
        val age = (epochMs - previousNewMoonMs(epochMs, m.jde, el)) / 86400000.0
        val (ll, lb) = libration(m.jde, m.lonDeg, m.latDeg)
        val idx = when {
            el < 6.0 || el >= 354.0 -> 0
            el < 84.0 -> 1
            el < 96.0 -> 2
            el < 174.0 -> 3
            el < 186.0 -> 4
            el < 264.0 -> 5
            el < 276.0 -> 6
            else -> 7
        }
        return MoonInfo(epochMs, k, i, el, psi, el < 180.0, age, chi, ll, lb, dKm,
            2 * asin(AMath.MOON_RADIUS_KM / dKm) * RAD * 3600, idx)
    }

    private fun nmMs(k: Double) = AstroTime.millisFromJd(AstroTime.jdFromJde(phaseJde(k, PhaseType.NEW)))
    /** Epoch ms of the last new moon at or before [epochMs] (same result as previousPhase(epochMs + 1, NEW)). */
    fun previousNewMoonMs(epochMs: Long, jde: Double, elongDeg: Double): Long {
        var k = Math.round((jde - 2451550.09766) / SYNODIC_MONTH - elongDeg / 360.0).toDouble()
        var t = nmMs(k)
        var guard = 0
        while (t > epochMs && guard++ < 3) { k -= 1.0; t = nmMs(k) }
        while (guard++ < 6) { val n = nmMs(k + 1.0); if (n <= epochMs) { k += 1.0; t = n } else break }
        return t
    }

    /** Meeus ch.53: total libration (l, b) in degrees for apparent λ, β (deg) at TT jde. */
    fun libration(jde: Double, lonDeg: Double, latDeg: Double): Pair<Double, Double> {
        val t = AstroTime.centuries(jde)
        val d = AMath.horner(t, 297.8501921, 445267.1114034, -0.0018819, 1.0 / 545868, -1.0 / 113065000) * DEG
        val mm = AMath.horner(t, 357.5291092, 35999.0502909, -0.0001536, 1.0 / 24490000) * DEG
        val mp = AMath.horner(t, 134.9633964, 477198.8675055, 0.0087414, 1.0 / 69699, -1.0 / 14712000) * DEG
        val f = AMath.horner(t, 93.2720950, 483202.0175233, -0.0036539, -1.0 / 3526000, 1.0 / 863310000) * DEG
        val om = AMath.horner(t, 125.0445479, -1934.1362891, 0.0020754, 1.0 / 467441, -1.0 / 60616000) * DEG
        val e = 1 - 0.002516 * t - 0.0000074 * t * t
        val nut = EarthFrame.nutation(jde)
        val inc = 1.54242 * DEG
        val lam = lonDeg * DEG; val bet = latDeg * DEG
        val w = lam - nut.dPsi - om
        val a = atan2(sin(w) * cos(bet) * cos(inc) - sin(bet) * sin(inc), cos(w) * cos(bet))
        val l1 = AMath.normPi(a - f) * RAD
        val b1 = asin(-sin(w) * cos(bet) * sin(inc) - sin(bet) * cos(inc)) * RAD
        val k1 = (119.75 + 131.849 * t) * DEG; val k2 = (72.56 + 20.186 * t) * DEG
        val rho = -0.02752 * cos(mp) - 0.02245 * sin(f) + 0.00684 * cos(mp - 2 * f) - 0.00293 * cos(2 * f) -
            0.00085 * cos(2 * f - 2 * d) - 0.00054 * cos(mp - 2 * d) - 0.00020 * sin(mp + f) - 0.00020 * cos(mp + 2 * f) -
            0.00020 * cos(mp - f) + 0.00014 * cos(mp + 2 * f - 2 * d)
        val sig = -0.02816 * sin(mp) + 0.02244 * cos(f) - 0.00682 * sin(mp - 2 * f) - 0.00279 * sin(2 * f) -
            0.00083 * sin(2 * f - 2 * d) + 0.00069 * sin(mp - 2 * d) + 0.00040 * cos(mp + f) - 0.00025 * sin(2 * mp) -
            0.00023 * sin(mp + 2 * f) + 0.00020 * cos(mp - f) + 0.00019 * sin(mp - f) + 0.00013 * sin(mp + 2 * f - 2 * d) -
            0.00010 * cos(mp - 3 * f)
        val tau = 0.02520 * e * sin(mm) + 0.00473 * sin(2 * mp - 2 * f) - 0.00467 * sin(mp) + 0.00396 * sin(k1) +
            0.00276 * sin(2 * mp - 2 * d) + 0.00196 * sin(om) - 0.00183 * cos(mp - f) + 0.00115 * sin(mp - 2 * d) -
            0.00096 * sin(mp - d) + 0.00046 * sin(2 * f - 2 * d) - 0.00039 * sin(mp - f) - 0.00032 * sin(mp - mm - d) +
            0.00027 * sin(2 * mp - mm - 2 * d) + 0.00023 * sin(k2) - 0.00014 * sin(2 * d) + 0.00014 * cos(2 * mp - 2 * f) -
            0.00012 * sin(mp - 2 * f) - 0.00012 * sin(2 * mp) + 0.00011 * sin(2 * mp - 2 * mm - 2 * d)
        val l2 = -tau + (rho * cos(a) + sig * sin(a)) * tan(b1 * DEG)
        val b2 = sig * cos(a) - rho * sin(a)
        return Pair(l1 + l2, b1 + b2)
    }

    // ---------------- mansions ----------------
    private val MANSION_FA = arrayOf("شرطین", "بطین", "ثریا", "دبران", "هقعه", "هنعه", "ذراع", "نثره", "طرف", "جبهه",
        "زبره", "صرفه", "عوا", "سماک", "غفر", "زبانا", "اکلیل", "قلب", "شوله", "نعائم", "بلده", "سعد ذابح", "سعد بلع",
        "سعد سعود", "سعد اخبیه", "فرغ مقدم", "فرغ مؤخر", "رشا (بطن‌الحوت)")
    private val MANSION_AR = arrayOf("الشرطان", "البطين", "الثريا", "الدبران", "الهقعة", "الهنعة", "الذراع", "النثرة", "الطرف",
        "الجبهة", "الزبرة", "الصرفة", "العواء", "السماك", "الغفر", "الزبانى", "الإكليل", "القلب", "الشولة", "النعائم", "البلدة",
        "سعد الذابح", "سعد بلع", "سعد السعود", "سعد الأخبية", "الفرغ المقدم", "الفرغ المؤخر", "الرشاء (بطن الحوت)")
    private val MANSION_TR = arrayOf("al-Sharatain", "al-Butain", "al-Thurayya", "al-Dabaran", "al-Haq'a", "al-Han'a", "al-Dhira'",
        "al-Nathra", "al-Tarf", "al-Jabha", "al-Zubra", "al-Sarfa", "al-'Awwa", "al-Simak", "al-Ghafr", "al-Zubana", "al-Iklil",
        "al-Qalb", "al-Shawla", "al-Na'a'im", "al-Balda", "Sa'd al-Dhabih", "Sa'd Bula'", "Sa'd al-Su'ud", "Sa'd al-Akhbiya",
        "al-Fargh al-Muqaddam", "al-Fargh al-Mu'akhkhar", "al-Risha' (Batn al-Hut)")

    /** The 28 mansions, equal 12°51'26" divisions starting at 0° Aries of the chosen zodiac. */
    val MANSIONS: List<LunarMansion> = List(28) { LunarMansion(it, MANSION_FA[it], MANSION_AR[it], MANSION_TR[it], it * 360.0 / 28, (it + 1) * 360.0 / 28) }

    /**
     * Mansion of the Moon. Convention: equal mansions measured from the vernal point of the zodiac given by
     * [ayanamsa] — NONE (tropical, as in Persian zij/almanac tradition, Sharatain = 0° Aries) by default.
     */
    fun mansion(epochMs: Long, ayanamsa: Ayanamsa = Ayanamsa.NONE): LunarMansion {
        val p = Ephemeris.position(Body.MOON, epochMs, false)
        val l = AMath.norm360(p.lonDeg - ayanamsa.degrees(p.jde))
        return MANSIONS[floor(l / (360.0 / 28)).toInt().coerceIn(0, 27)]
    }

    /** Times the Moon enters each mansion in [fromMs, toMs). */
    fun mansionIngresses(fromMs: Long, toMs: Long, ayanamsa: Ayanamsa = Ayanamsa.NONE): List<Pair<Long, LunarMansion>> {
        val step = 360.0 / 28
        return Transits.longitudeIngresses(Body.MOON, fromMs, toMs, step, ayanamsa).map { (t, idx) -> Pair(t, MANSIONS[idx]) }
    }

    // ---------------- Sun proximity ----------------
    /**
     * Traditional proximity to the Sun (geocentric angular separation, ecliptic longitude difference used by the
     * classical texts). Conventions documented in api/A.md: cazimi ≤ 0°17′; combust ≤ 8°30′ (Moon ≤ 6°);
     * under the beams ≤ 15° (Moon ≤ 12°, the usual Iranian-almanac convention for «قمر تحت‌الشعاع»).
     */
    fun sunProximity(body: Body, epochMs: Long, underBeamsDeg: Double = if (body == Body.MOON) 12.0 else 15.0,
                     combustDeg: Double = if (body == Body.MOON) 6.0 else 8.5, cazimiDeg: Double = 17.0 / 60): SunProximity {
        if (body == Body.SUN || body.isPoint) return SunProximity.NONE
        val s = Ephemeris.position(Body.SUN, epochMs, false); val b = Ephemeris.position(body, epochMs, false)
        val d = abs(AMath.norm180(b.lonDeg - s.lonDeg))
        return when {
            d <= cazimiDeg -> SunProximity.CAZIMI
            d <= combustDeg -> SunProximity.COMBUST
            d <= underBeamsDeg -> SunProximity.UNDER_BEAMS
            else -> SunProximity.NONE
        }
    }

    /** Intervals in which the Moon is under the Sun's beams (|λ☽−λ☉| ≤ [limitDeg]) — «قمر تحت‌الشعاع». */
    fun moonUnderBeamsIntervals(fromMs: Long, toMs: Long, limitDeg: Double = 12.0): List<TimeInterval> =
        EventSearch.intervals(fromMs, toMs, 3 * 3600000L) { t ->
            val jde = AstroTime.jdeFromJd(AstroTime.jdFromMillis(t))
            abs(AMath.norm180(elong(jde))) <= limitDeg
        }
}

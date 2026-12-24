package ir.nojum.calendar.cal

import ir.nojum.calendar.cal.CalMath.DEG
import ir.nojum.calendar.cal.CalMath.RAD
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.*

/** Prayer-time calculation methods. Angles are sun-center depressions below the horizon (degrees). */
enum class PrayerMethod(
    val titleFa: String, val fajrAngle: Double,
    /** Isha angle (NaN when Isha is a fixed interval after Maghrib) */
    val ishaAngle: Double,
    /** Maghrib depression (NaN = Maghrib at sunset) */
    val maghribAngle: Double,
    val ishaMinutesAfterMaghrib: Int = 0,
    val midnight: MidnightRule = MidnightRule.STANDARD,
) {
    /** Institute of Geophysics, University of Tehran — Iran official (اوقات شرعی رسمی) */
    TEHRAN("مؤسسه ژئوفیزیک دانشگاه تهران", 17.7, 14.0, 4.5, midnight = MidnightRule.JAFARI),
    /** Shia Ithna-Ashari, Leva Institute, Qum */
    JAFARI("لوا، قم (شیعه اثنی‌عشری)", 16.0, 14.0, 4.0, midnight = MidnightRule.JAFARI),
    MWL("رابطة العالم الاسلامی", 18.0, 17.0, Double.NaN),
    ISNA("ISNA آمریکای شمالی", 15.0, 15.0, Double.NaN),
    EGYPT("سازمان نقشه‌برداری مصر", 19.5, 17.5, Double.NaN),
    MAKKAH("ام‌القری، مکه", 18.5, Double.NaN, Double.NaN, ishaMinutesAfterMaghrib = 90),
    KARACHI("دانشگاه علوم اسلامی کراچی", 18.0, 18.0, Double.NaN),
}

enum class MidnightRule { /** sunset→sunrise middle */ STANDARD, /** Shia: sunset→Fajr middle (نیمه‌شب شرعی) */ JAFARI, /** v9 option: Maghrib→Fajr middle */ MAGHRIB_FAJR }
/** v9: NEAREST (official tables) or SAFE (precautionary: starts rounded up, ends/limits rounded down). */
enum class PrayerRounding { NEAREST, SAFE }
enum class AsrRule(val shadow: Int) { /** Shafi'i, Maliki, Hanbali, Ja'fari: shadow = 1 × length */ STANDARD(1), /** Hanafi: 2 × */ HANAFI(2) }
enum class HighLatRule { NONE, MIDDLE_OF_NIGHT, ONE_SEVENTH, ANGLE_BASED }

enum class PrayerTime(val titleFa: String, val titleEn: String) {
    IMSAK("امساک", "Imsak"), FAJR("اذان صبح", "Fajr"), SUNRISE("طلوع آفتاب", "Sunrise"), DHUHR("اذان ظهر", "Dhuhr"),
    ASR("عصر", "Asr"), SUNSET("غروب آفتاب", "Sunset"), MAGHRIB("اذان مغرب", "Maghrib"), ISHA("عشاء", "Isha"),
    MIDNIGHT("نیمه‌شب شرعی", "Midnight"),
}

/**
 * Settings. Defaults reproduce the official Iranian tables (Institute of Geophysics, University of Tehran):
 * Fajr 17.7°, Maghrib 4.5°, sunrise/sunset at −0.8333° (refraction 34′ + semi-diameter), midnight = middle of
 * sunset→next Fajr, times rounded to the nearest minute.
 */
data class PrayerSettings(
    val method: PrayerMethod = PrayerMethod.TEHRAN,
    val asr: AsrRule = AsrRule.STANDARD,
    val highLat: HighLatRule = HighLatRule.ANGLE_BASED,
    /** Imsak = Fajr − imsakMinutes (Iranian custom: 10) */
    val imsakMinutes: Int = 10,
    /** apply horizon dip for observer elevation to sunrise/sunset (official tables: off) */
    val useElevation: Boolean = false,
    /** per-time manual offsets, minutes */
    val offsets: Map<PrayerTime, Int> = emptyMap(),
    /** override angles (NaN = method default) */
    val fajrAngle: Double = Double.NaN,
    val ishaAngle: Double = Double.NaN,
    val maghribAngle: Double = Double.NaN,
    /** true: round to nearest minute in [PrayerDay.minutes]; exact seconds always in [PrayerDay.epochMillis] */
    val roundToMinute: Boolean = true,
    /** v9: rounding direction for [PrayerDay.minutes] and [PrayerDay.epochMillis] (exact values stay in [PrayerDay.exactMillis]). */
    val rounding: PrayerRounding = PrayerRounding.NEAREST,
    /** v9: override the method's midnight rule (null = method default). */
    val midnightRule: MidnightRule? = null,
    /**
     * v12.12 (#63) Official Institute of Geophysics rule for «شب‌های سفید» (sky never fully dark, Fajr angle never
     * reached; calendar.ut.ac.ir «اذان صبح در شب‌های سفید»): Imsak = Dhuhr + 12 h, Fajr = Imsak + 30 min.
     * Applies to [PrayerMethod.TEHRAN] only; for that method a Fajr that IS astronomically defined is never altered
     * by [highLat] (the official tables use the plain 17.7° time). Isha still follows [highLat].
     */
    val utWhiteNights: Boolean = true,
)

class PrayerDay(
    val jdn: Int, val zone: ZoneId,
    /** epoch millis (UTC) per time; Long.MIN_VALUE when undefined (polar) */
    val epochMillis: Map<PrayerTime, Long>,
    /** local minutes after local midnight of that date (rounded per settings); may be ≥ 1440 for midnight */
    val minutes: Map<PrayerTime, Int>,
    /** v9: un-rounded instants (seconds display). */
    val exactMillis: Map<PrayerTime, Long> = epochMillis,
    /**
     * v12.12 (#63): times that are NOT the plain astronomical definition because the Sun never reaches the angle
     * (high latitude, [HighLatRule] substitute used). The UI must label them (e.g. «تقریبی — عرض جغرافیایی بالا»).
     */
    val highLatAdjusted: Set<PrayerTime> = emptySet(),
    /** v12.12 (#63): true when the Sun does not rise or does not set on this date (polar day/night): sunrise/sunset/
     *  maghrib (and dependent midnight) are undefined (Long.MIN_VALUE) and must be shown as «خارج از محدوده اعتبار». */
    val polar: Boolean = false,
) {
    /** v12.12: true when every time is the plain astronomical definition (official-table method fully valid here). */
    val fullyValid get() = !polar && highLatAdjusted.isEmpty()
    fun hm(t: PrayerTime, lang: Lang = Lang.FA): String = minutes[t]?.let { CalText.hm(it, lang) } ?: "—"
    override fun toString() = PrayerTime.values().joinToString(" ") { "${it.titleEn}=${hm(it, Lang.EN)}" }
}

object PrayerCalc {

    /** Prayer times for local civil date [jdn] at (lat, lon, elevation m) in [zone]. */
    fun compute(jdn: Int, lat: Double, lon: Double, elevM: Double = 0.0,
                zone: ZoneId = ZoneId.of("Asia/Tehran"), s: PrayerSettings = PrayerSettings()): PrayerDay {
        // v13.1.5 (no default city): no place chosen (NaN coordinates) → no time at all (never a value for a place the user did not pick)
        if (lat.isNaN() || lon.isNaN()) return PrayerDay(jdn, zone, PrayerTime.values().associateWith { Long.MIN_VALUE }, emptyMap())
        val g = CalMath.jdnToGregorian(jdn)
        val ld = LocalDate.of(g[0], g[1], g[2])
        val offsetSec = utcOffsetSec(zone, ld.atStartOfDay(zone).toInstant().plusSeconds(43200))
        val jd0 = jdn - 0.5 - offsetSec / 86400.0          // JD (UT) of local midnight (at the day's noon offset)
        val m = s.method
        val fajrA = if (s.fajrAngle.isNaN()) m.fajrAngle else s.fajrAngle
        val ishaA = if (s.ishaAngle.isNaN()) m.ishaAngle else s.ishaAngle
        val maghA = if (s.maghribAngle.isNaN()) m.maghribAngle else s.maghribAngle
        val dip = if (s.useElevation && elevM > 0) 0.0347 * sqrt(elevM) else 0.0
        val riseAlt = -(0.8333 + dip)

        val transit = transitLocal(jd0, lon)   // review 4-H1: the root is kept inside THIS local civil day (UTC+13/+14, Chatham)
        val sunrise = eventJd(transit, lat, lon, riseAlt, morning = true)
        val sunset = eventJd(transit, lat, lon, riseAlt, morning = false)
        var fajr = eventJd(transit, lat, lon, -fajrA, true)
        // review 4-M3: polar night (the Sun never rises): no Asr and no Maghrib (both are defined from a day with a sunset);
        // Fajr / Isha stay (twilight angles) and the high-latitude rule labels what it substitutes.
        val polarNight = sunrise.isNaN() && sunset.isNaN() && SunPrecise.position(transit).dec.let { d -> 90.0 - abs(lat - d) < riseAlt }
        val maghrib = if (polarNight) Double.NaN else if (maghA.isNaN()) sunset else eventJd(transit, lat, lon, -maghA, false)
        var isha = when {
            !ishaA.isNaN() -> eventJd(transit, lat, lon, -ishaA, false)
            else -> maghrib + m.ishaMinutesAfterMaghrib / 1440.0
        }
        val asr = if (polarNight) Double.NaN else asrJd(transit, lat, lon, s.asr.shadow)

        val fajr0 = fajr; val isha0 = isha
        val utRule = s.utWhiteNights && m == PrayerMethod.TEHRAN && s.fajrAngle.isNaN()
        var imsakUt = Double.NaN
        if (utRule && fajr.isNaN() && !sunrise.isNaN()) {
            imsakUt = transitLocal(jd0 - 1.0, lon) + 0.5; fajr = imsakUt + 30.0 / 1440.0
        }
        val adjusted = HashSet<PrayerTime>()
        // high-latitude adjustment for Fajr / Isha
        if (s.highLat != HighLatRule.NONE && !sunrise.isNaN() && !sunset.isNaN()) {
            val night = sunrise + 1.0 - sunset
            fun portion(angle: Double) = when (s.highLat) {
                HighLatRule.MIDDLE_OF_NIGHT -> 0.5
                HighLatRule.ONE_SEVENTH -> 1.0 / 7
                else -> angle / 60.0
            } * night
            val fp = portion(fajrA)
            if (!utRule && (fajr.isNaN() || sunrise - fajr > fp)) fajr = sunrise - fp
            if (!ishaA.isNaN()) { val ip = portion(ishaA); if (isha.isNaN() || isha - sunset > ip) isha = sunset + ip }
        }
        // next day's Fajr for Jafari midnight
        val nextTransit = transitLocal(jd0 + 1.0, lon)
        var nextFajr = eventJd(nextTransit, lat, lon, -fajrA, true)
        val nextFajr0 = nextFajr
        val nextSunrise = eventJd(nextTransit, lat, lon, riseAlt, true)
        if (s.highLat != HighLatRule.NONE && !nextSunrise.isNaN() && !sunset.isNaN()) {
            val night = nextSunrise - sunset
            val fp = when (s.highLat) { HighLatRule.MIDDLE_OF_NIGHT -> 0.5; HighLatRule.ONE_SEVENTH -> 1.0 / 7; else -> fajrA / 60.0 } * night
            if (!utRule && (nextFajr.isNaN() || nextSunrise - nextFajr > fp)) nextFajr = nextSunrise - fp
        }
        if (utRule && nextFajr.isNaN() && !nextSunrise.isNaN()) nextFajr = transit + 0.5 + 30.0 / 1440.0
        val nextFajrAdjusted = nextFajr != nextFajr0 && !(nextFajr.isNaN() && nextFajr0.isNaN())
        val midnight = when (s.midnightRule ?: m.midnight) {
            MidnightRule.JAFARI -> (sunset + nextFajr) / 2
            MidnightRule.STANDARD -> (sunset + nextSunrise) / 2
            MidnightRule.MAGHRIB_FAJR -> (maghrib + nextFajr) / 2
        }
        val imsak = if (!imsakUt.isNaN()) imsakUt else fajr - s.imsakMinutes / 1440.0
        if (fajr != fajr0 && !(fajr.isNaN() && fajr0.isNaN())) { adjusted += PrayerTime.FAJR; adjusted += PrayerTime.IMSAK }
        if (isha != isha0 && !(isha.isNaN() && isha0.isNaN())) adjusted += PrayerTime.ISHA
        if (adjusted.contains(PrayerTime.FAJR) || nextFajrAdjusted) adjusted += PrayerTime.MIDNIGHT
        val polar = sunrise.isNaN() || sunset.isNaN()

        val raw = linkedMapOf(
            PrayerTime.IMSAK to imsak, PrayerTime.FAJR to fajr, PrayerTime.SUNRISE to sunrise, PrayerTime.DHUHR to transit,
            PrayerTime.ASR to asr, PrayerTime.SUNSET to sunset, PrayerTime.MAGHRIB to maghrib, PrayerTime.ISHA to isha,
            PrayerTime.MIDNIGHT to midnight,
        )
        val ms = LinkedHashMap<PrayerTime, Long>(); val mins = LinkedHashMap<PrayerTime, Int>(); val ex = LinkedHashMap<PrayerTime, Long>()
        for ((k, v) in raw) {
            if (v.isNaN()) { ms[k] = Long.MIN_VALUE; ex[k] = Long.MIN_VALUE; continue }
            val off = (s.offsets[k] ?: 0) / 1440.0
            val jd = v + off
            ex[k] = CalMath.jdToMillis(jd)
            // local clock minutes after local midnight, using the zone offset in force at that instant (DST-change days)
            val evOff = utcOffsetSec(zone, java.time.Instant.ofEpochMilli(ex[k]!!))
            val localMin = (jd - jd0) * 1440.0 + (evOff - offsetSec) / 60.0
            if (s.rounding == PrayerRounding.SAFE) {
                // start of a prayer's time → never early (round UP); end/limit (imsak, sunrise, sunset, midnight) → never late (round DOWN)
                val isEnd = k == PrayerTime.IMSAK || k == PrayerTime.SUNRISE || k == PrayerTime.SUNSET || k == PrayerTime.MIDNIGHT
                val m0 = if (isEnd) floor(localMin + 1e-9).toInt() else kotlin.math.ceil(localMin - 1e-9).toInt()
                mins[k] = m0; ms[k] = CalMath.jdToMillis(jd0 + (m0 - (evOff - offsetSec) / 60.0) / 1440.0)
            } else {
                ms[k] = ex[k]!!
                mins[k] = if (s.roundToMinute) Math.round(localMin).toInt() else floor(localMin).toInt()
            }
        }
        return PrayerDay(jdn, zone, ms, mins, ex, adjusted, polar)
    }

    /**
     * UTC offset of [zone] at [at]. Iran abolished DST from 1401/06/30 (2022-09-22) (law of 1401/01/16); devices with
     * tzdata older than 2022b still apply +04:30 in summer, which would shift every displayed time by one hour.
     * Iran is therefore pinned to +03:30 after that date regardless of the device's tz database.
     */
    fun utcOffsetSec(zone: ZoneId, at: java.time.Instant): Int {
        val id = zone.id
        if ((id == "Asia/Tehran" || id == "Iran") && at.epochSecond >= IRAN_NO_DST_FROM) return 12600
        return zone.rules.getOffset(at).totalSeconds
    }
    /** 2022-09-21T20:30:00Z = 1401/06/31 00:00 IRST; Iran's last DST period ended 2022-09-21 24:00 IRDT (19:30Z). */
    private const val IRAN_NO_DST_FROM = 1663792200L

    /**
     * Solar transit (apparent noon) JD UT on civil date [jdn] at longitude [lon] (east +).
     * v12.12 (#63): iterates the apparent hour angle of [SunPrecise] to 0 (was: low-precision equation of time).
     */
    fun transitJd(jdn: Int, lon: Double): Double {
        var t = jdn - lon / 360.0 - SolarCalc.position(jdn - lon / 360.0).eqTimeMin / 1440.0
        repeat(3) { t -= SunPrecise.hourAngle(SunPrecise.position(t), lon) / 360.98564736629 }
        return t
    }

    /**
     * review 4-H1 (v13.1.1): transit inside the local civil day that starts at [jd0] (JD UT of local midnight). The seed is LOCAL
     * noon, not «UT noon − lon/360», which for zones far from their solar time (Kiritimati UTC+14 at −157°, Samoa, Tonga,
     * Chatham) landed a day late. Same hour-angle iteration as [transitJd]; the root is folded into [jd0, jd0 + 1).
     */
    fun transitLocal(jd0: Double, lon: Double): Double {
        // mean solar noon at [lon]: a JD whose fraction is −lon/360 (JD .0 = 12:00 UT); take the one inside the civil day
        var t = Math.floor(jd0) - lon / 360.0
        while (t < jd0) t += 1.0; while (t >= jd0 + 1.0) t -= 1.0
        t -= SolarCalc.position(t).eqTimeMin / 1440.0
        repeat(3) { t -= SunPrecise.hourAngle(SunPrecise.position(t), lon) / 360.98564736629 }
        while (t < jd0) t += 1.0; while (t >= jd0 + 1.0) t -= 1.0
        return t
    }

    private fun hourAngle(lat: Double, dec: Double, alt: Double): Double {
        val c = (sin(alt * DEG) - sin(lat * DEG) * sin(dec * DEG)) / (cos(lat * DEG) * cos(dec * DEG))
        return if (c < -1 || c > 1) Double.NaN else acos(c) * RAD
    }

    /**
     * Time when the geocentric apparent Sun centre reaches altitude [alt] before (morning) / after transit.
     * Geocentric (no diurnal parallax), as the official Institute of Geophysics tables (verified: REPORT.md).
     */
    fun eventJd(transit: Double, lat: Double, lon: Double, alt: Double, morning: Boolean): Double {
        var t = transit
        val h0 = hourAngle(lat, SunPrecise.position(t).dec, alt)
        if (h0.isNaN()) return Double.NaN
        t = transit + (if (morning) -h0 else h0) / 360.0
        repeat(5) {
            val p = SunPrecise.position(t)
            val h = hourAngle(lat, p.dec, alt)
            if (h.isNaN()) return Double.NaN
            val target = if (morning) -h else h
            val dt = CalMath.norm180(target - SunPrecise.hourAngle(p, lon)) / 360.98564736629
            t += dt
            if (abs(dt) < 1e-8) return t
        }
        return t
    }

    /** Asr: shadow length = factor + tan(|lat − dec|) at transit. */
    fun asrJd(transit: Double, lat: Double, lon: Double, factor: Int): Double {
        var t = transit + 0.15
        repeat(5) {
            val p = SunPrecise.position(t)
            if (abs(lat - p.dec) >= 90.0) return Double.NaN   // review 4-M3: the Sun is below the horizon at noon — no Asr
            val alt = atan(1.0 / (factor + tan(abs(lat - p.dec) * DEG))) * RAD
            val h = hourAngle(lat, p.dec, alt)
            if (h.isNaN()) return Double.NaN
            t += CalMath.norm180(h - SunPrecise.hourAngle(p, lon)) / 360.98564736629
        }
        return t
    }
}

/** Qibla direction (true north, clockwise) and distance to the Kaaba. */
object Qibla {
    const val KAABA_LAT = 21.422487
    const val KAABA_LON = 39.826206

    /** Initial bearing from (lat, lon) to the Kaaba, degrees 0–360 from true north: WGS-84 geodesic (Vincenty forward azimuth α1,
     *  review 4-L4 — the sphere was up to ~0.15° off), the great circle as a fallback (antipodal / not converged). */
    fun bearing(lat: Double, lon: Double): Double = vincentyAzimuth(lat, lon, KAABA_LAT, KAABA_LON) ?: sphericalBearing(lat, lon)

    /** Great-circle initial bearing (sphere). */
    fun sphericalBearing(lat: Double, lon: Double): Double {
        val f1 = lat * DEG; val f2 = KAABA_LAT * DEG; val dl = (KAABA_LON - lon) * DEG
        return CalMath.norm360(atan2(sin(dl) * cos(f2), cos(f1) * sin(f2) - sin(f1) * cos(f2) * cos(dl)) * RAD)
    }

    /** Vincenty inverse forward azimuth (degrees 0–360) from point 1 to point 2 on WGS-84, or null when it does not converge. */
    fun vincentyAzimuth(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double? {
        val f = 1 / 298.257223563
        val l = (lon2 - lon1) * DEG
        val u1 = atan((1 - f) * tan(lat1 * DEG)); val u2 = atan((1 - f) * tan(lat2 * DEG))
        val su1 = sin(u1); val cu1 = cos(u1); val su2 = sin(u2); val cu2 = cos(u2)
        var lam = l
        repeat(200) {
            val sl = sin(lam); val cl = cos(lam)
            val ss = sqrt((cu2 * sl).pow(2) + (cu1 * su2 - su1 * cu2 * cl).pow(2))
            if (ss == 0.0) return null
            val cs = su1 * su2 + cu1 * cu2 * cl
            val sig = atan2(ss, cs)
            val sa = cu1 * cu2 * sl / ss
            val c2a = 1 - sa * sa
            val c2sm = if (c2a != 0.0) cs - 2 * su1 * su2 / c2a else 0.0
            val c = f / 16 * c2a * (4 + f * (4 - 3 * c2a))
            val lp = lam
            lam = l + (1 - c) * f * sa * (sig + c * ss * (c2sm + c * cs * (-1 + 2 * c2sm * c2sm)))
            if (abs(lam - lp) < 1e-12)
                return CalMath.norm360(atan2(cu2 * sin(lam), cu1 * su2 - su1 * cu2 * cos(lam)) * RAD)
        }
        return null
    }

    /** Geodesic distance in km on WGS-84 (Vincenty inverse; falls back to haversine if not converged). */
    fun distanceKm(lat: Double, lon: Double): Double = vincentyKm(lat, lon, KAABA_LAT, KAABA_LON)

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dphi = (lat2 - lat1) * DEG; val dl = (lon2 - lon1) * DEG
        val a = sin(dphi / 2).pow(2) + cos(lat1 * DEG) * cos(lat2 * DEG) * sin(dl / 2).pow(2)
        return 2 * 6371.0088 * asin(sqrt(a))
    }

    fun vincentyKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val a = 6378137.0; val f = 1 / 298.257223563; val b = a * (1 - f)
        val l = (lon2 - lon1) * DEG
        val u1 = atan((1 - f) * tan(lat1 * DEG)); val u2 = atan((1 - f) * tan(lat2 * DEG))
        val su1 = sin(u1); val cu1 = cos(u1); val su2 = sin(u2); val cu2 = cos(u2)
        var lam = l
        repeat(200) {
            val sl = sin(lam); val cl = cos(lam)
            val ss = sqrt((cu2 * sl).pow(2) + (cu1 * su2 - su1 * cu2 * cl).pow(2))
            if (ss == 0.0) return 0.0
            val cs = su1 * su2 + cu1 * cu2 * cl
            val sig = atan2(ss, cs)
            val sa = cu1 * cu2 * sl / ss
            val c2a = 1 - sa * sa
            val c2sm = if (c2a != 0.0) cs - 2 * su1 * su2 / c2a else 0.0
            val c = f / 16 * c2a * (4 + f * (4 - 3 * c2a))
            val lp = lam
            lam = l + (1 - c) * f * sa * (sig + c * ss * (c2sm + c * cs * (-1 + 2 * c2sm * c2sm)))
            if (abs(lam - lp) < 1e-12) {
                val u2s = c2a * (a * a - b * b) / (b * b)
                val aa = 1 + u2s / 16384 * (4096 + u2s * (-768 + u2s * (320 - 175 * u2s)))
                val bb = u2s / 1024 * (256 + u2s * (-128 + u2s * (74 - 47 * u2s)))
                val ds = bb * ss * (c2sm + bb / 4 * (cs * (-1 + 2 * c2sm * c2sm) - bb / 6 * c2sm * (-3 + 4 * ss * ss) * (-3 + 4 * c2sm * c2sm)))
                return b * aa * (sig - ds) / 1000.0
            }
        }
        return haversineKm(lat1, lon1, lat2, lon2)
    }

    /** Days of the year when the sun is directly over the Kaaba (رصد قبله): ~ 28 May 12:18 & 16 July 12:27 (Makkah). */
    fun sunOverKaabaJdUT(year: Int): List<Double> {
        val out = ArrayList<Double>()
        for (mo in intArrayOf(5, 7)) {
            var best = Double.NaN; var bestD = 1e9
            val j0 = CalMath.gregorianToJdn(year, mo, if (mo == 5) 20 else 8)
            for (k in 0..16) {
                val tr = PrayerCalc.transitJd(j0 + k, KAABA_LON)
                val d = abs(SolarCalc.position(tr).dec - KAABA_LAT)
                if (d < bestD) { bestD = d; best = tr }
            }
            out.add(best)
        }
        return out
    }
}

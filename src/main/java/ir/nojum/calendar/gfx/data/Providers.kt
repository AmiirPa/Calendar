package ir.nojum.calendar.gfx.data

/**
 * Small interfaces the UI / 3D engine consume. Modules A (astro), B (cal), C (places), D (ikh) implement them later;
 * until then [Providers] holds the placeholder implementations from Placeholder.kt.
 * Pure Kotlin — no android.* — so they can be implemented & tested on the JVM.
 */

data class V3(val x: Double, val y: Double, val z: Double) {
    operator fun minus(o: V3) = V3(x - o.x, y - o.y, z - o.z)
    operator fun plus(o: V3) = V3(x + o.x, y + o.y, z + o.z)
    operator fun times(k: Double) = V3(x * k, y * k, z * k)
    fun len() = Math.sqrt(x * x + y * y + z * z)
    fun norm() = len().let { if (it == 0.0) this else V3(x / it, y / it, z / it) }
    fun dot(o: V3) = x * o.x + y * o.y + z * o.z
}

enum class Body(val fa: String, val tex: String, val radiusKm: Double, val periodDays: Double) {
    MERCURY("عطارد", "tex/mercury.webp", 2439.7, 87.969),
    VENUS("زهره", "tex/venus.webp", 6051.8, 224.701),
    EARTH("زمین", "tex/earth_day.webp", 6371.0, 365.256),
    MARS("مریخ", "tex/mars.webp", 3389.5, 686.98),
    JUPITER("مشتری", "tex/jupiter.webp", 69911.0, 4332.59),
    SATURN("زحل", "tex/saturn.webp", 58232.0, 10759.22),
    URANUS("اورانوس", "tex/uranus.webp", 25362.0, 30688.5),
    NEPTUNE("نپتون", "tex/neptune.webp", 24622.0, 60182.0);
}

/** (a) Solar-system scene: heliocentric ecliptic J2000 rectangular coordinates, AU. */
interface PlanetPositions {
    fun helio(body: Body, utcMillis: Long): V3
}

/** (b) Moon scene. Vectors geocentric, ecliptic of date, km. Librations & axis position angle in degrees (the axis angle in the
 *  Moon scene's frame: from projected ecliptic north towards the scene's +X; within about ±1.6°). */
data class MoonState(
    val moonGeoKm: V3, val sunGeoKm: V3,
    val librationLonDeg: Double, val librationLatDeg: Double, val axisPositionAngleDeg: Double,
    /** 0..1 illuminated fraction. */ val illumination: Double,
    /** Moon age since new moon, days. */ val ageDays: Double,
    /** Elongation-based phase angle 0 = new .. 180 = full .. 360. */ val phaseDeg: Double,
)
interface MoonEphemeris { fun moon(utcMillis: Long): MoonState }

/** (c) Earth globe: sub-solar point (where the Sun is at zenith), degrees, east-positive longitude. */
interface EarthSun { fun subsolar(utcMillis: Long): DoubleArray /* [lat, lon] */ }

/** (d) Sky dome. */
interface SkyCatalog {
    /** Flat array of stars: [raRad, decRad, vmag, bv] per star (J2000). */
    val stars: FloatArray
    /** Pairs of indices into [stars] (constellation stick figures). */
    val lines: IntArray
    /** Constellation labels: Persian name + J2000 ra/dec (radians) of label anchor. */
    val labels: List<Triple<String, Float, Float>>
}
data class SkyBody(val nameFa: String, val raRad: Double, val decRad: Double, val mag: Double, val kind: Int /*0 sun 1 moon 2 planet*/, val tex: String? = null)
interface SkyBodies {
    fun bodies(utcMillis: Long): List<SkyBody>
    /** Local apparent sidereal time, radians, for east longitude [lonDeg]. */
    fun lst(utcMillis: Long, lonDeg: Double): Double
}

/** Today dashboard / notification / widget data. */
data class DateParts(val y: Int, val m: Int, val d: Int)
data class Occasion(val title: String, val holiday: Boolean, val kind: Int = 0 /*0 solar 1 lunar 2 gregorian 3 astro 4 extra*/, val eventId: Int = -1,
    /** v12.3 (#135), extra-occasion rows only: source calendar (0 solar, 1 lunar, 2 gregorian), category path, source, description, year. */
    val cal: Int = -1, val cat: String = "", val src: String = "", val dsc: String = "", val year: Int = 0,
    /** v13.1.2: days the entry repeats (30 = the whole month, e.g. Rajab devotions) — month-long items are grouped in day lists. */
    val span: Int = 1)
/** v12.3 (#135): occasions of the extra-occasions dataset merged into the main calendar (month grid, day details, occasions list).
 *  Filled by feat9 (ExtraOccMain) with the user's category filters applied; empty until the data has loaded off the UI thread. */
object ExtraOccasions {
    @JvmStatic @Volatile var source: ((Int) -> List<Occasion>)? = null
    fun of(jdn: Int): List<Occasion> = try { source?.invoke(jdn) } catch (_: Throwable) { null } ?: emptyList()
}
data class TimeRow(val name: String, val minutesOfDay: Int, val icon: String = "clock", /** #63: «تقریبی» (high-latitude rule) or «خارج از محدوده اعتبار» (polar) */ val note: String = "")
data class TodayInfo(
    val jalali: DateParts, val weekday: Int /*0 = شنبه*/, val gregorian: DateParts, val hijri: DateParts,
    val occasions: List<Occasion>,
    val sunrise: Int, val noon: Int, val sunset: Int,          // minutes of local day
    val prayer: List<TimeRow>,
    val moonIllum: Double, val moonAgeDays: Double, val moonWaxing: Boolean, val moonPhaseName: String,
    val moonSignFa: String, val qamarDarAqrab: Boolean,
    val planetaryHourFa: String, val saadNahsFa: String,
    val visiblePlanets: List<String>,
    val isHolidayToday: Boolean,
    /** v12.2 (#136): Isha (minutes of local day, −1 = none) for the home prayer card; kept out of [prayer] so its 6-row order stays. */
    val isha: Int = -1,
)
interface TodayProvider {
    fun today(utcMillis: Long, lat: Double, lon: Double, zone: String): TodayInfo   // v12.4: no default zone — every caller passes the app zone
    /** Month grid info: days in Jalali month, weekday (0=Sat) of day 1, and holiday flags per day (1-based index). */
    fun month(jy: Int, jm: Int): MonthInfo
}
data class MonthInfo(val jy: Int, val jm: Int, val days: Int, val firstWeekday: Int, val holidays: BooleanArray, val gregorianStart: DateParts, val events: Map<Int, List<Occasion>>) {
    /** v12.3: JDN of day 1 (Jalali). */
    val jdn1: Int get() = ir.nojum.calendar.cal.Jalali.toJdn(jy, jm, 1)
}

/** Registry the app wires real modules into (e.g. in NjApp.onCreate). */
object Providers {
    @JvmStatic var planets: PlanetPositions = Placeholder
    @JvmStatic var moon: MoonEphemeris = Placeholder
    @JvmStatic var earthSun: EarthSun = Placeholder
    @JvmStatic var sky: SkyCatalog = Placeholder
    @JvmStatic var skyBodies: SkyBodies = Placeholder
    @JvmStatic var today: TodayProvider = Placeholder
}

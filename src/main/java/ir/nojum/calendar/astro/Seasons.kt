package ir.nojum.calendar.astro

import java.time.ZoneId
import kotlin.math.sin

enum class Season(val targetDeg: Double, val fa: String, val en: String) {
    MARCH_EQUINOX(0.0, "اعتدال بهاری (تحویل سال)", "March equinox"),
    JUNE_SOLSTICE(90.0, "انقلاب تابستانی", "June solstice"),
    SEPTEMBER_EQUINOX(180.0, "اعتدال پاییزی", "September equinox"),
    DECEMBER_SOLSTICE(270.0, "انقلاب زمستانی (شب یلدا)", "December solstice"),
}

/**
 * Equinoxes and solstices: instant when the Sun's apparent geocentric longitude (VSOP87D + FK5 + nutation +
 * aberration) equals 0/90/180/270°. Newton iteration (Meeus 27 correction step) to 1e-7 d (≈0.01 s); overall accuracy
 * limited by ΔT (≈0.1 s for past years) and ephemeris (≈0.3" ≈ 7 s worst case; typical 1–2 s).
 */
object Seasons {
    val TEHRAN: ZoneId = ZoneId.of("Asia/Tehran")

    /** Julian Ephemeris Day of the season start in Gregorian [year]. */
    fun jde(year: Int, season: Season): Double {
        var jde = AstroTime.jdFromCalendar(year, 3 + 3 * season.ordinal, 21.0)
        repeat(12) {
            val l = Ephemeris.apparentEcliptic(Body.SUN, jde, null).lon * AMath.RAD
            val dt = 58.13 * sin((season.targetDeg - l) * AMath.DEG)
            jde += dt
            if (kotlin.math.abs(dt) < 1e-7) return jde
        }
        return jde
    }

    /** Epoch ms UTC of the season start. */
    fun instant(year: Int, season: Season): Long = AstroTime.millisFromJd(AstroTime.jdFromJde(jde(year, season)))

    /**
     * «لحظهٔ تحویل سال» for Iranian (Solar Hijri) year [persianYear]: the March equinox of Gregorian year
     * persianYear + 621. E.g. 1404 → 2025-03-20 12:31:30 Asia/Tehran.
     */
    fun nowruz(persianYear: Int): Long = instant(persianYear + 621, Season.MARCH_EQUINOX)

    /** All four season starts of a Gregorian year. */
    fun year(year: Int): List<Pair<Season, Long>> = Season.values().map { Pair(it, instant(year, it)) }
}

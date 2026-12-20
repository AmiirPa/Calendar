package ir.nojum.calendar.ikh

import java.time.DayOfWeek

/** Sun times defining one "planetary day": sunrise → sunset → next sunrise. Epoch millis UTC. */
data class SunDay(val sunrise: Long, val sunset: Long, val nextSunrise: Long, val dayOfWeek: DayOfWeek)

data class PlanetaryHour(
    /** 1..12 day hours, 13..24 night hours. */
    val index: Int, val isDay: Boolean, val start: Long, val end: Long,
    val planet: Body, val quality: Quality,
    /** e.g. «نحس اکبر», «سعد اصغر», «ممتزج». */
    val qualityFa: String, val symbol: String,
    val good: List<Activity>, val avoid: List<Activity>, val text: String,
) { val lengthMinutes: Double get() = (end - start) / 60000.0 }

/**
 * ساعات کواکب (planetary hours): unequal hours. Day = sunrise..sunset / 12, night = sunset..next sunrise / 12.
 * First day hour ruled by the weekday ruler (Sun=Sunday ... Saturn=Saturday); following hours in Chaldean order
 * Saturn → Jupiter → Mars → Sun → Venus → Mercury → Moon.
 * v12.4 (core review N4): no sa'd/nahs labels; hours carry only their planet.
 */
object PlanetaryHours {
    val CHALDEAN = Body.CLASSICAL
    fun dayRuler(d: DayOfWeek): Body = when (d) {
        DayOfWeek.SUNDAY -> Body.SUN; DayOfWeek.MONDAY -> Body.MOON; DayOfWeek.TUESDAY -> Body.MARS
        DayOfWeek.WEDNESDAY -> Body.MERCURY; DayOfWeek.THURSDAY -> Body.JUPITER; DayOfWeek.FRIDAY -> Body.VENUS
        DayOfWeek.SATURDAY -> Body.SATURN
    }
    /** Neutral description of how the hours are counted (the old verdict paragraph from moon.json was unsourced). */
    const val convention: String = "ساعات نامساوی: روز از طلوع تا غروب و شب از غروب تا طلوع بعد، هر کدام دوازده بخش. ساعت نخست روز از آنِ حاکم روز هفته است و ساعات بعدی به ترتیب کلدانی می‌آیند: زحل، مشتری، مریخ، خورشید، زهره، عطارد، قمر."

    private fun info(p: Body): Map<String, Any?> = J.m(J.m(IkhData.moon["planets7"])[p.name])

    fun hours(day: SunDay): List<PlanetaryHour> {
        require(day.sunset > day.sunrise && day.nextSunrise > day.sunset) { "sun times out of order" }
        val out = ArrayList<PlanetaryHour>(24)
        var pi = CHALDEAN.indexOf(dayRuler(day.dayOfWeek))
        val dl = (day.sunset - day.sunrise) / 12.0; val nl = (day.nextSunrise - day.sunset) / 12.0
        for (h in 0 until 24) {
            val isDay = h < 12
            val st = if (isDay) day.sunrise + Math.round(h * dl) else day.sunset + Math.round((h - 12) * nl)
            val en = if (isDay) (if (h == 11) day.sunset else day.sunrise + Math.round((h + 1) * dl))
                     else (if (h == 23) day.nextSunrise else day.sunset + Math.round((h - 11) * nl))
            val p = CHALDEAN[pi % 7]; val o = info(p)
            // v12.2 (remove unsourced labels): hours carry only their planet; the «سعد/نحس» label, activity lists and texts
            // had no verbatim book source (see SaadCalendar.kt header item 9) and are no longer attached.
            out += PlanetaryHour(h + 1, isDay, st, en, p, Quality.VASAT, "", J.s(o["sym"]), emptyList(), emptyList(), "")
            pi++
        }
        return out
    }

    /** Hour containing [t]. If t is before today's sunrise, [yesterday] is used (its night hours). */
    fun at(t: Long, today: SunDay, yesterday: SunDay? = null): PlanetaryHour? {
        val d = if (t < today.sunrise) yesterday ?: return null else today
        return hours(d).firstOrNull { t >= it.start && t < it.end }
    }

}

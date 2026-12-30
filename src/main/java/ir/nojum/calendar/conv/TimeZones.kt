package ir.nojum.calendar.conv

import ir.nojum.calendar.core.Res
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.zone.ZoneRulesException

/** Time-zone converter over java.time (all IANA zones) with Persian names for major cities (assets/conv/tz_fa.json). */
object TimeZones {
    val persianNames: Map<String, String> by lazy {
        val n = Json.node(Res.text("conv/tz_fa.json")); n.keys().associateWith { n[it].str() }
    }
    data class ZoneEntry(val id: String, val fa: String?, val offsetSeconds: Int) {
        val offsetText get() = offsetString(offsetSeconds, false)
        fun label(persian: Boolean): String = if (persian && fa != null) fa else id.substringAfterLast('/').replace('_', ' ')
    }
    fun offsetString(sec: Int, persian: Boolean): String {
        val sign = if (sec < 0) "-" else "+"; val a = Math.abs(sec)
        val s = "UTC$sign${a / 3600}:${"%02d".format(java.util.Locale.ROOT, a % 3600 / 60)}"
        return if (persian) Fa.toPersianDigits(s) else s
    }
    /** All available zones sorted by current offset; [majorOnly] limits to zones with Persian names. */
    fun zones(at: Instant = Instant.now(), majorOnly: Boolean = false): List<ZoneEntry> =
        ZoneId.getAvailableZoneIds().asSequence()
            .filter { !majorOnly || persianNames.containsKey(it) }
            .filter { it.contains('/') || it == "UTC" }
            .mapNotNull { id -> try { ZoneEntry(id, persianNames[id], ir.nojum.calendar.core.AppTime.offsetSec(ZoneId.of(id), at)) } catch (e: ZoneRulesException) { null } }
            .sortedWith(compareBy({ it.offsetSeconds }, { it.id })).toList()

    /** Convert a wall-clock time in [fromZone] to [toZone]. */
    fun convert(local: LocalDateTime, fromZone: String, toZone: String): ZonedDateTime {
        // H3: offsets come from AppTime (Iran +03:30 since 2022-09 even on old tzdata); the result carries a fixed offset if the device disagrees
        val fz = ZoneId.of(fromZone); val wall = local.toEpochSecond(java.time.ZoneOffset.UTC) * 1000L
        var t = wall - ir.nojum.calendar.core.AppTime.offsetSec(fz, wall) * 1000L
        t = wall - ir.nojum.calendar.core.AppTime.offsetSec(fz, t) * 1000L
        return at(Instant.ofEpochMilli(t), toZone)
    }
    fun at(instant: Instant, zone: String): ZonedDateTime {
        val z = ZoneId.of(zone); val off = java.time.ZoneOffset.ofTotalSeconds(ir.nojum.calendar.core.AppTime.offsetSec(z, instant))
        return if (z.rules.getOffset(instant) == off) instant.atZone(z) else instant.atZone(off)   // device rules agree → keep the region id
    }
    /** Difference toZone − fromZone in seconds at [at]. */
    fun differenceSeconds(fromZone: String, toZone: String, at: Instant = Instant.now()): Int =
        ir.nojum.calendar.core.AppTime.offsetSec(ZoneId.of(toZone), at) - ir.nojum.calendar.core.AppTime.offsetSec(ZoneId.of(fromZone), at)
    /** Search zones by Persian or English name. */
    fun search(q: String): List<ZoneEntry> {
        val t = Fa.normalizeLetters(q.trim()).lowercase()
        return zones().filter { (it.fa?.contains(t) == true) || it.id.lowercase().replace('_', ' ').contains(t) }
    }
    fun isDst(zone: String, at: Instant = Instant.now()) =
        if (ir.nojum.calendar.core.AppTime.isIran(zone) && at.epochSecond >= ir.nojum.calendar.core.AppTime.IRAN_NO_DST_FROM) false else ZoneId.of(zone).rules.isDaylightSavings(at)
}

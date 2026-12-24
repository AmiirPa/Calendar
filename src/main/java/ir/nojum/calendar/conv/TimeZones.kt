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
        val s = "UTC$sign${a / 3600}:${String.format(java.util.Locale.US, "%02d", a % 3600 / 60)}"
        return if (persian) Fa.toPersianDigits(s) else s
    }
    /** All available zones sorted by current offset; [majorOnly] limits to zones with Persian names. */
    fun zones(at: Instant = Instant.now(), majorOnly: Boolean = false): List<ZoneEntry> =
        ZoneId.getAvailableZoneIds().asSequence()
            .filter { !majorOnly || persianNames.containsKey(it) }
            .filter { it.contains('/') || it == "UTC" }
            .mapNotNull { id -> try { ZoneEntry(id, persianNames[id], ZoneId.of(id).rules.getOffset(at).totalSeconds) } catch (e: ZoneRulesException) { null } }
            .sortedWith(compareBy({ it.offsetSeconds }, { it.id })).toList()

    /** Convert a wall-clock time in [fromZone] to [toZone]. */
    fun convert(local: LocalDateTime, fromZone: String, toZone: String): ZonedDateTime =
        local.atZone(ZoneId.of(fromZone)).withZoneSameInstant(ZoneId.of(toZone))
    fun at(instant: Instant, zone: String): ZonedDateTime = instant.atZone(ZoneId.of(zone))
    /** Difference toZone − fromZone in seconds at [at]. */
    fun differenceSeconds(fromZone: String, toZone: String, at: Instant = Instant.now()): Int =
        ZoneId.of(toZone).rules.getOffset(at).totalSeconds - ZoneId.of(fromZone).rules.getOffset(at).totalSeconds
    /** Search zones by Persian or English name. */
    fun search(q: String): List<ZoneEntry> {
        val t = Fa.normalizeLetters(q.trim()).lowercase()
        return zones().filter { (it.fa?.contains(t) == true) || it.id.lowercase().replace('_', ' ').contains(t) }
    }
    fun isDst(zone: String, at: Instant = Instant.now()) = ZoneId.of(zone).rules.isDaylightSavings(at)
}

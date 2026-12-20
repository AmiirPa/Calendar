package ir.nojum.calendar.gfx.ui

import java.time.Instant
import java.time.ZoneId

/** Pure day-boundary maths (unit-tested on the JVM across DST gaps/overlaps and zone changes). */
object DayMath {
    fun zone(id: String): ZoneId = try { if (id.isEmpty()) ZoneId.systemDefault() else ZoneId.of(id) } catch (_: Exception) { ZoneId.systemDefault() }
    /** Epoch ms of the next local start-of-day strictly after [now]. When midnight does not exist (DST gap at 00:00,
     *  e.g. old America/Sao_Paulo) java.time returns the first valid instant of that day (01:00). */
    fun nextMidnight(now: Long, zoneId: String): Long {
        val z = zone(zoneId); val d = Instant.ofEpochMilli(now).atZone(z).toLocalDate()
        return d.plusDays(1).atStartOfDay(z).toInstant().toEpochMilli()
    }
    /** Local calendar day as an epoch-day number (changes exactly at local midnight). */
    fun dayKey(now: Long, zoneId: String): Long = Instant.ofEpochMilli(now).atZone(zone(zoneId)).toLocalDate().toEpochDay()
}

package ir.nojum.calendar.core

import java.time.Instant
import java.time.ZoneId

/**
 * H3: the ONE place that turns a zone + instant into a UTC offset, a local civil day (JDN) or a minute of the day.
 *
 * Iran abolished DST from 1401/06/31 (2022-09-22, law of 1401/01/16). Phones with tzdata older than 2022b (Android ≤ 9, or no
 * Play system updates — common in Iran) still apply +04:30 from Farvardin to Shahrivar. Every date/time decision in the app must
 * therefore go through here instead of `zone.rules.getOffset(...)`:
 *  - Asia/Tehran (and its alias «Iran») is pinned to +03:30 from 2022-09-22 00:00 IRST, whatever the device says;
 *  - any other zone uses the device rules, and when the device does not know the zone id at all, the app's bundled tz database
 *    (assets/v12/tzdb.bin, IANA 2026f) through [bundled], so a new/renamed zone never crashes or silently becomes UTC.
 *
 * [IranZone] is the Iran-specific view of the same rule.
 */
object AppTime {
    /** Thu 2022-09-22 00:00 IRST (= 2022-09-21 20:30Z): first instant of permanent +03:30. */
    const val IRAN_NO_DST_FROM = 1663792200L
    const val IRAN_OFFSET_SEC = 12600

    /** Bundled-tzdb lookup (zone id, UTC epoch second) → offset seconds or null. The cal module cannot see places/, so the host
     *  wires it to places.Data12.tz (gfx/data/Real.install does). Null → unknown zone ids fall back to UTC. */
    @JvmStatic @Volatile var bundled: ((String, Long) -> Int?)? = null

    fun isIran(id: String) = id == "Asia/Tehran" || id == "Iran"

    /** UTC offset (seconds) of [zone] at [at]. */
    @JvmStatic fun offsetSec(zone: ZoneId, at: Instant): Int {
        if (isIran(zone.id) && at.epochSecond >= IRAN_NO_DST_FROM) return IRAN_OFFSET_SEC
        return zone.rules.getOffset(at).totalSeconds
    }
    @JvmStatic fun offsetSec(zone: ZoneId, utcMillis: Long): Int = offsetSec(zone, Instant.ofEpochMilli(utcMillis))

    /** UTC offset (seconds) of zone id [zoneId] at [utcMillis]; unknown ids fall back to the bundled tzdb, then to 0 (UTC). */
    @JvmStatic fun offsetSec(zoneId: String, utcMillis: Long): Int {
        val sec = Math.floorDiv(utcMillis, 1000L)
        if (isIran(zoneId) && sec >= IRAN_NO_DST_FROM) return IRAN_OFFSET_SEC
        val z = zoneOrNull(zoneId)
        if (z != null) return z.rules.getOffset(Instant.ofEpochMilli(utcMillis)).totalSeconds
        return try { bundled?.invoke(zoneId, sec) } catch (_: Throwable) { null } ?: 0
    }

    @JvmStatic fun offsetMin(zone: ZoneId, utcMillis: Long): Int = offsetSec(zone, utcMillis) / 60
    @JvmStatic fun offsetMin(zoneId: String, utcMillis: Long): Int = offsetSec(zoneId, utcMillis) / 60

    /** Local civil day (JDN) of [utcMillis] in [zone]. */
    @JvmStatic fun localJdn(utcMillis: Long, zone: ZoneId): Int = jdnOf(utcMillis, offsetMin(zone, utcMillis))
    @JvmStatic fun localJdn(utcMillis: Long, zoneId: String): Int = jdnOf(utcMillis, offsetMin(zoneId, utcMillis))
    /** Today's local civil day (JDN) in [zone]. */
    @JvmStatic fun todayJdn(zone: ZoneId = ZoneId.systemDefault(), nowMillis: Long = System.currentTimeMillis()): Int = localJdn(nowMillis, zone)
    /** Minutes after local midnight (0‥1439) of [utcMillis] in [zone]. */
    @JvmStatic fun minuteOfDay(utcMillis: Long, zone: ZoneId): Int = Math.floorMod(Math.floorDiv(utcMillis, 60000L) + offsetMin(zone, utcMillis), 1440L).toInt()

    /** Local wall-clock fields (year, month, day, hour, minute, second) of [utcMillis] in [zone], with the pinned offset. */
    @JvmStatic fun localDateTime(utcMillis: Long, zone: ZoneId): java.time.LocalDateTime =
        java.time.LocalDateTime.ofEpochSecond(Math.floorDiv(utcMillis, 1000L), (Math.floorMod(utcMillis, 1000L) * 1_000_000L).toInt(),
            java.time.ZoneOffset.ofTotalSeconds(offsetSec(zone, utcMillis)))

    /**
     * Drop-in for UI code that uses `instant.atZone(zone)` / `zone.rules`: the zone to use for wall-clock fields at [atMillis].
     * Returns [zone] itself unless the device rules disagree with [offsetSec] at that instant (Iran on pre-2022b tzdata), in which
     * case a fixed [java.time.ZoneOffset] with the correct offset is returned. Pass the instant you are about to format.
     */
    @JvmStatic fun effectiveZone(zone: ZoneId, atMillis: Long = System.currentTimeMillis()): ZoneId {
        if (!isIran(zone.id)) return zone
        val at = Instant.ofEpochMilli(atMillis); val want = offsetSec(zone, at)
        return if (zone.rules.getOffset(at).totalSeconds == want) zone else java.time.ZoneOffset.ofTotalSeconds(want)
    }
    /** `Instant.ofEpochMilli(ms).atZone(zone)` with the pinned offset (fields are correct even on stale tzdata). */
    @JvmStatic fun zoned(utcMillis: Long, zone: ZoneId): java.time.ZonedDateTime = Instant.ofEpochMilli(utcMillis).atZone(effectiveZone(zone, utcMillis))
    /** True when this device's tz database still applies Iranian DST after 2022 (diagnostics). */
    @JvmStatic val deviceIranTzdataStale: Boolean by lazy {
        try { ZoneId.of("Asia/Tehran").rules.getOffset(Instant.ofEpochSecond(1688169600L)).totalSeconds != IRAN_OFFSET_SEC } catch (_: Throwable) { false }   // 2023-07-01
    }

    /** UTC millis of local wall time [secOfDay] seconds after midnight of civil day [jdn] in [zone] (pinned offsets). */
    @JvmStatic fun localToUtcMillis(jdn: Int, secOfDay: Long, zone: ZoneId): Long {
        val wall = (jdn - 2440588L) * 86_400_000L + secOfDay * 1000L
        var t = wall - offsetSec(zone, wall) * 1000L
        t = wall - offsetSec(zone, t) * 1000L   // second pass settles DST-change days
        return t
    }

    /** Offset as «+03:30» (ASCII digits). */
    @JvmStatic fun formatOffset(sec: Int): String {
        val s = if (sec < 0) '-' else '+'; val a = Math.abs(sec)
        return String.format(java.util.Locale.ROOT, "%c%02d:%02d", s, a / 3600, a / 60 % 60)
    }

    /** JDN of the civil date containing [ms] at a fixed offset (= cal's jdnOfMillis; core cannot depend on cal). */
    private fun jdnOf(ms: Long, offMin: Int): Int = (Math.floorDiv(ms + offMin * 60000L, 86400000L) + 2440588L).toInt()

    private fun zoneOrNull(id: String): ZoneId? = try { ZoneId.of(id) } catch (_: Throwable) { null }
}

/** H3: Iran's official time (Asia/Tehran, permanently +03:30 since 2022-09-22), independent of the phone's tz database. */
object IranZone {
    const val ID = "Asia/Tehran"
    @JvmField val ZONE: ZoneId = ZoneId.of(ID)
    @JvmStatic fun offsetSec(at: Instant): Int = AppTime.offsetSec(ZONE, at)
    @JvmStatic fun offsetMin(utcMillis: Long): Int = AppTime.offsetMin(ZONE, utcMillis)
    @JvmStatic fun todayJdn(nowMillis: Long = System.currentTimeMillis()): Int = AppTime.localJdn(nowMillis, ZONE)
    @JvmStatic fun localJdn(utcMillis: Long): Int = AppTime.localJdn(utcMillis, ZONE)
}

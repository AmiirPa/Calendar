package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.PrayerCalc
import ir.nojum.calendar.cal.PrayerTime
import ir.nojum.calendar.gfx.data.Real
import java.time.Instant
import java.time.ZoneId

/**
 * v12: the pure (platform-free) parts of the legacy widget artwork — background, tint, detail level, primary calendar, the app's
 * zone and the corrected prayer plan — so the very same painters draw on Android and in the JVM preview renderer (launcher
 * preview images for every widget are rendered from this code, not mocked).
 */
object WLegacy {
    val TINTS = intArrayOf(0, 0xFFFFD27A.toInt(), 0xFF4FD8C4.toInt(), 0xFFFF7EB3.toInt(), 0xFFFFFFFF.toInt())
    /** The one accent (the old gold / turquoise / pink widget tints were removed with the colour presets). */
    @Suppress("UNUSED_PARAMETER") fun tint(s: Settings) = Theme.accent
    fun detail(s: Settings) = s.kv.int("widget.detail", 1)
    fun cal(s: Settings) = s.kv.int("widget.cal", s.calPrimary)
    fun bg(g: G2, w: Float, h: Float, s: Settings) { if (s.kv.int("widget.glass", 1) == 3) return; baseBg(g, w, h, s) }
    /** v12: one background system for every widget (colour mode, opacity, shape, glass) — see [WStyle]. The content colours
     *  follow the same light/dark choice (ArtWidget.draw paints inside WStyle.themed), so text is never dark-on-dark. */
    fun baseBg(g: G2, w: Float, h: Float, s: Settings) = WStyle.frame(g, w, h, s)
    /** v12.4 (review N-C1): the app's zone = manual override → the place's zone → the DEVICE zone (never a hard-coded Tehran). */
    fun zone(s: Settings): ZoneId = zoneOf(s.kv.str("tz.override", "").ifEmpty { s.kv.str("place.tz", "") })
    fun zoneOf(id: String?): ZoneId = try { if (id.isNullOrEmpty()) ZoneId.systemDefault() else ZoneId.of(id) } catch (_: Exception) { ZoneId.systemDefault() }
    val PRAYERS = listOf(PrayerTime.IMSAK, PrayerTime.FAJR, PrayerTime.SUNRISE, PrayerTime.DHUHR, PrayerTime.ASR, PrayerTime.SUNSET, PrayerTime.MAGHRIB, PrayerTime.ISHA, PrayerTime.MIDNIGHT)
    fun adj(s: Settings, p: PrayerTime) = s.kv.int("adhan.adj.${p.name}", 0)
    /** (prayer, epoch ms incl. the user's per-prayer correction) for today and tomorrow, sorted. */
    fun prayerTimes(s: Settings, now: Long): List<Pair<PrayerTime, Long>> {
        val z = zone(s); val off = z.rules.getOffset(Instant.ofEpochMilli(now)).totalSeconds / 60; val jdn = CalMath.jdnOfMillis(now, off)
        val out = ArrayList<Pair<PrayerTime, Long>>()
        for (k in 0..1) {
            val pd = PrayerCalc.compute(jdn + k, s.lat.toDouble(), s.lon.toDouble(), s.kv.float("place.elev", 0f).toDouble(), z, Real.prayerSettings)
            for (p in PRAYERS) { val t = pd.epochMillis[p] ?: continue; if (t != Long.MIN_VALUE) out += p to (t + adj(s, p) * 60_000L) }
        }
        return out.sortedBy { it.second }
    }
}

package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.astro.MoonInScorpio
import ir.nojum.calendar.astro.ScorpioMode
import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.gfx.data.TodayInfo
import ir.nojum.calendar.saad.SaadCalendar
import ir.nojum.calendar.saad.Sources as SaadSources
import java.util.concurrent.ConcurrentHashMap

/**
 * v13.1.5 (restore) — the day's traditional sa'd / nahs verdict and «قمر در عقرب», shown prominently again on the home and in the
 * day page (earlier versions had a coloured verdict line and a «قمر در عقرب» banner on the Today screen; the M3 home kept only a
 * faint «مکارم:» line and no Scorpio warning at all).
 *
 *  - Verdict: the Makarim al-Akhlaq day table (1/474–475) on the Hijri date the calendar shows (same engine as the «سعد و نحس» page),
 *    plus Bihar's yearly nahs day. Colour: سعد green, «با استثنا» / ممزوج amber, نحس red. Labelled «تفسیر سنتی».
 *  - Qamar dar aqrab: exact geocentric intervals of the Moon in Scorpio (sign 210°–240°, or the IAU constellation — the user's
 *    Settings › قمر در عقرب choice, same as the alerts) overlapping the civil day, with start / end times in the app's zone.
 */
object AstroDay {
    class Verd(val label: String, val color: Int, val keyword: String, val yearly: Boolean)
    class Scorp(val start: Long, val end: Long)

    fun verdict(t: TodayInfo): Verd = verdict(t.hijri.m, t.hijri.d)
    fun verdict(hm: Int, hd: Int): Verd {
        // 13.2.1: the same sourced rules as the «سعد و نحس» page, widgets and notifications (astro/saad/SaadRules.kt)
        val v = ir.nojum.calendar.saad.SaadRules.classify(hm, hd)
        val c = when (v.cls) { ir.nojum.calendar.saad.DayClass.SAAD -> GREEN; ir.nojum.calendar.saad.DayClass.NAHS -> RED; ir.nojum.calendar.saad.DayClass.NORMAL -> AMBER }
        return Verd(v.cls.fa, c, v.keyword, v.yearlyNahs)
    }
    fun colorOf(c: ir.nojum.calendar.saad.DayClass) = when (c) { ir.nojum.calendar.saad.DayClass.SAAD -> GREEN; ir.nojum.calendar.saad.DayClass.NAHS -> RED; ir.nojum.calendar.saad.DayClass.NORMAL -> AMBER }
    /** Moon-in-Scorpio intervals overlapping civil day [jdn] for an explicit [m] (sign or constellation; shipped table, cached). */
    fun scorpioFor(s: Settings, jdn: Int, m: ScorpioMode): List<Scorp> {
        val z = DayCache.zone(s); val k = "$jdn|$m|${z.id}"
        cache[k]?.let { return it }
        val g = CalMath.jdnToGregorian(jdn)
        val d0 = java.time.LocalDate.of(g[0], g[1], g[2]).atStartOfDay(z).toInstant().toEpochMilli()
        val d1 = java.time.LocalDate.of(g[0], g[1], g[2]).plusDays(1).atStartOfDay(z).toInstant().toEpochMilli()
        val r = try { MoonInScorpio.intervals(d0 - 3 * 86_400_000L, d1 + 3 * 86_400_000L, m).filter { it.endMs > d0 && it.startMs < d1 }.map { Scorp(it.startMs, it.endMs) } } catch (_: Throwable) { emptyList() }
        if (cache.size > 64) cache.clear()
        cache[k] = r; return r
    }
    val GREEN get() = if (Theme.isLight) 0xFF1B7F3B.toInt() else 0xFF5BD68A.toInt()
    val AMBER get() = if (Theme.isLight) 0xFFA15C00.toInt() else 0xFFFFC46B.toInt()
    val RED get() = if (Theme.isLight) 0xFFC62828.toInt() else 0xFFFF7A7A.toInt()

    fun mode(s: Settings) = if (s.scorpioMode == 1) ScorpioMode.CONSTELLATION else ScorpioMode.SIGN
    private val cache = ConcurrentHashMap<String, List<Scorp>>()
    /** Moon-in-Scorpio intervals overlapping civil day [jdn] (local zone). Exact roots, cached per day / mode / zone. */
    fun scorpio(s: Settings, jdn: Int): List<Scorp> {
        val z = DayCache.zone(s); val m = mode(s); val k = "$jdn|$m|${z.id}"
        cache[k]?.let { return it }
        val g = CalMath.jdnToGregorian(jdn)
        val d0 = java.time.LocalDate.of(g[0], g[1], g[2]).atStartOfDay(z).toInstant().toEpochMilli()
        val d1 = java.time.LocalDate.of(g[0], g[1], g[2]).plusDays(1).atStartOfDay(z).toInstant().toEpochMilli()
        val r = try {
            // search a wider window so an interval that started yesterday / ends tomorrow keeps its true start / end
            MoonInScorpio.intervals(d0 - 3 * 86_400_000L, d1 + 3 * 86_400_000L, m).filter { it.endMs > d0 && it.startMs < d1 }.map { Scorp(it.startMs, it.endMs) }
        } catch (_: Throwable) { emptyList() }
        if (cache.size > 64) cache.clear()
        cache[k] = r; return r
    }
    /** «۱۴:۳۵» or «دیروز ۱۴:۳۵» / «فردا ۰۸:۱۰» when the instant is on another civil day than [jdn]. */
    fun hm(s: Settings, ms: Long, jdn: Int): String {
        val z = DayCache.zone(s); val t = java.time.Instant.ofEpochMilli(ms).atZone(z)
        val dj = CalMath.jdnOfMillis(ms, t.offset.totalSeconds / 60)
        val pre = when (dj - jdn) { 0 -> ""; -1 -> "دیروز "; 1 -> "فردا "; else -> Fa.weekdays[CalMath.weekdaySat0(dj)] + " " }
        return pre + DateFmt.time(t.hour, t.minute)
    }
    fun scorpioLine(s: Settings, jdn: Int, iv: Scorp): String = "از ${hm(s, iv.start, jdn)} تا ${hm(s, iv.end, jdn)}"

    /** Full-width card: verdict pill + keyword (left/right) and the Scorpio badge with its times. Used by the home and the day page. */
    fun card(app: NojumApp, jdn: Int, t: TodayInfo, onTap: () -> Unit): Node {
        val s = app.s
        val showTrad = s.kv.bool("trad.show", true)
        val sc = scorpio(s, jdn)
        val h = (if (showTrad) 96f else 0f) + (if (sc.isEmpty()) 64f else 50f + 26f * sc.size) + 20f
        return Tile(h, null, onTap) { g, w, _ ->
            val m = M3.c
            g.exact { e ->
                var y = 16f
                if (showTrad) {
                    val v = verdict(t)
                    e.textFit(if (jdn == DayCache.todayJdn(s, app.nowMs())) "سعد و نحس امروز" else "سعد و نحس این روز", w - 16f, y + 12f, w * .55f, M3.T.LABEL_L, m.onSurfaceVariant, 1, 3, .7f)
                    // verdict pill (left)
                    val pw = minOf(w * .42f, e.textWidth(v.label, M3.T.TITLE_M, 2) + 28f)
                    e.rrect(16f, y, pw, 34f, 17f, C.a(v.color, if (Theme.isLight) .14f else .22f)); e.strokeRRect(16f, y, pw, 34f, 17f, 1.2f, C.a(v.color, .9f))
                    e.textFit(v.label, 16f + pw / 2, y + 17f, pw - 16f, M3.T.TITLE_M, v.color, 0, 2, .7f)
                    e.textFit("مکارم: «${v.keyword}»", w - 16f, y + 44f, w - 32f, M3.T.BODY_M, m.onSurface, 1, 1, .66f)
                    val note = (if (v.yearly) "روز نحس سال (بحار) · " else "") + "تفسیر سنتی، نه پیش‌بینی علمی"
                    e.textFit(note, w - 16f, y + 68f, w - 32f, M3.T.LABEL_S, m.onSurfaceVariant, 1, 0, .7f)
                    y += 92f
                    e.rect(16f, y - 6f, w - 32f, 1f, C.a(m.onSurfaceVariant, .18f))
                }
                if (sc.isEmpty()) {
                    e.textFit("قمر در عقرب نیست", w - 16f, y + 14f, w - 32f, M3.T.TITLE_S, m.onSurface, 1, 2, .7f)
                    e.textFit("ماه در ${t.moonSignFa}", w - 16f, y + 42f, w - 32f, M3.T.BODY_M, m.onSurfaceVariant, 1, 1, .7f)
                } else {
                    val red = RED; val lb = "⚠ قمر در عقرب"
                    val bw = minOf(w - 32f, e.textWidth(lb, M3.T.TITLE_S, 2) + 28f)
                    e.rrect(w - 16f - bw, y, bw, 32f, 16f, C.a(red, if (Theme.isLight) .14f else .24f)); e.strokeRRect(w - 16f - bw, y, bw, 32f, 16f, 1.2f, C.a(red, .9f))
                    e.textFit(lb, w - 16f - bw / 2, y + 16f, bw - 16f, M3.T.TITLE_S, red, 0, 2, .7f)
                    e.textFit(if (mode(s) == ScorpioMode.SIGN) "برج عقرب" else "صورت فلکی", 16f, y + 16f, w - bw - 44f, M3.T.LABEL_M, m.onSurfaceVariant, -1, 1, .7f)
                    var yy = y + 50f
                    for (iv in sc) { e.textFit(scorpioLine(s, jdn, iv), w - 16f, yy, w - 32f, M3.T.BODY_M, m.onSurface, 1, 1, .66f); yy += 26f }
                }
            }
        }
    }
}

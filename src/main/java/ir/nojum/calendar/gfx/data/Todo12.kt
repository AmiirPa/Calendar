package ir.nojum.calendar.gfx.data

import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.Hijri
import ir.nojum.calendar.cal.HijriMode
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.cal.PrayerCalc
import ir.nojum.calendar.cal.PrayerTime
import java.time.Instant
import java.time.ZoneId

/**
 * v12.0.5 advanced to-do / reminders (NEXT_BATCH item 7). Stored in KV "todo.items", one line per task, backward compatible with
 * the v12 format «text|done|dueMs»:
 *   text|done|dueMs|prio|category|repeat|subtasks|note|created
 *   prio 0 none 1 low 2 medium 3 high · subtasks «title~0;title~1» · fields escape '|', '\n', ';', '~'
 * Repeat rules (computed with the app's own calendars, never by adding a fixed 30/365 days):
 *   d            every day at the same clock time          w        every week
 *   jm           Jalali month, same day (clamped to the month length: 31 Shahrivar → 30 Mehr)
 *   jy           Jalali year, same month/day (30 Esfand → 29 Esfand in common years)
 *   hm / hy      Hijri (Iran calendar) month / year, same day, clamped to 29/30
 *   p:FAJR:+10   prayer-relative: every day, N minutes after (or −N before) the prayer at the user's place
 */
object Todo12 {
    class Task(val text: String, val done: Boolean, val due: Long, val prio: Int = 0, val cat: String = "", val repeat: String = "",
               val subs: List<Pair<String, Boolean>> = emptyList(), val note: String = "", val created: Long = 0L) {
        fun copy(text: String = this.text, done: Boolean = this.done, due: Long = this.due, prio: Int = this.prio, cat: String = this.cat, repeat: String = this.repeat,
                 subs: List<Pair<String, Boolean>> = this.subs, note: String = this.note) = Task(text, done, due, prio, cat, repeat, subs, note, created)
    }
    private fun esc(s: String) = s.replace("%", "%25").replace("|", "%7C").replace("\n", "%0A").replace(";", "%3B").replace("~", "%7E")
    private fun une(s: String) = s.replace("%7E", "~").replace("%3B", ";").replace("%0A", "\n").replace("%7C", "|").replace("%25", "%")

    fun parse(raw: String): List<Task> = raw.split('\n').filter { it.isNotBlank() }.map { l -> val p = l.split('|')
        Task(une(p[0]), p.getOrNull(1) == "1", p.getOrNull(2)?.toLongOrNull() ?: 0L, p.getOrNull(3)?.toIntOrNull() ?: 0, une(p.getOrNull(4) ?: ""), p.getOrNull(5) ?: "",
            (p.getOrNull(6) ?: "").split(';').filter { it.isNotEmpty() }.map { s -> une(s.substringBeforeLast('~')) to s.endsWith("~1") }, une(p.getOrNull(7) ?: ""), p.getOrNull(8)?.toLongOrNull() ?: 0L) }

    fun format(l: List<Task>): String = l.joinToString("\n") { t ->
        listOf(esc(t.text), if (t.done) "1" else "0", t.due.toString(), t.prio.toString(), esc(t.cat), t.repeat,
            t.subs.joinToString(";") { esc(it.first) + "~" + (if (it.second) "1" else "0") }, esc(t.note), t.created.toString()).joinToString("|") }

    /** Next occurrence strictly after [after] for a repeating task whose current due time is [due]. 0 when the rule is unknown. */
    fun next(rule: String, due: Long, after: Long, zone: ZoneId, lat: Double, lon: Double): Long {
        if (rule.isEmpty() || due <= 0) return 0L
        val z0 = Instant.ofEpochMilli(due).atZone(zone); val tod = z0.toLocalTime()
        fun atJdn(jdn: Int): Long { val g = CalMath.jdnToGregorian(jdn); return java.time.LocalDate.of(g[0], g[1], g[2]).atTime(tod).atZone(zone).toInstant().toEpochMilli() }
        val off = zone.rules.getOffset(Instant.ofEpochMilli(due)).totalSeconds / 60
        val j0 = CalMath.jdnOfMillis(due, off)
        var k = 1; var guard = 0
        while (guard++ < 4000) {
            val t: Long = when {
                rule == "d" -> atJdn(j0 + k)
                rule == "w" -> atJdn(j0 + 7 * k)
                rule == "jm" || rule == "jy" -> { val j = Jalali.fromJdn(j0); var y = j.year; var m = j.month
                    if (rule == "jm") { m += k; while (m > 12) { m -= 12; y++ } } else y += k
                    atJdn(Jalali.toJdn(y, m, minOf(j.day, Jalali.monthLength(y, m)))) }
                rule == "hm" || rule == "hy" -> { val h = Hijri.fromJdn(j0, HijriMode.IRAN); var y = h.year; var m = h.month
                    if (rule == "hm") { m += k; while (m > 12) { m -= 12; y++ } } else y += k
                    atJdn(Hijri.monthStart(y, m, HijriMode.IRAN) + minOf(h.day, Hijri.monthLength(y, m, HijriMode.IRAN)) - 1) }
                rule.startsWith("p:") -> { val p = rule.split(':'); val pt = try { PrayerTime.valueOf(p[1]) } catch (_: Exception) { return 0L }
                    val mins = p.getOrNull(2)?.toIntOrNull() ?: 0
                    val pd = PrayerCalc.compute(j0 + k - 1, lat, lon, 0.0, zone, Real.prayerSettings)
                    val ms = pd.epochMillis[pt] ?: Long.MIN_VALUE; if (ms == Long.MIN_VALUE) { k++; continue }; ms + mins * 60_000L }
                else -> return 0L
            }
            if (t > after) return t
            k++
        }
        return 0L
    }

    /** First due time of a prayer-relative rule from [from] on. */
    fun firstPrayerRelative(rule: String, from: Long, zone: ZoneId, lat: Double, lon: Double): Long {
        val off = zone.rules.getOffset(Instant.ofEpochMilli(from)).totalSeconds / 60; val j = CalMath.jdnOfMillis(from, off)
        val p = rule.split(':'); val pt = try { PrayerTime.valueOf(p[1]) } catch (_: Exception) { return 0L }; val mins = p.getOrNull(2)?.toIntOrNull() ?: 0
        for (d in 0..2) { val ms = PrayerCalc.compute(j + d, lat, lon, 0.0, zone, Real.prayerSettings).epochMillis[pt] ?: continue
            if (ms != Long.MIN_VALUE && ms + mins * 60_000L > from) return ms + mins * 60_000L }
        return 0L
    }

    /** After an alert fired at [at]: repeating tasks due then move to their next occurrence (and are un-done); others unchanged. */
    fun advance(l: List<Task>, at: Long, zone: ZoneId, lat: Double, lon: Double): List<Task> = l.map { t ->
        if (t.repeat.isNotEmpty() && t.due in 1..(at + 60_000L)) { val n = next(t.repeat, t.due, maxOf(at, t.due), zone, lat, lon); if (n > 0) t.copy(due = n, done = false, subs = t.subs.map { it.first to false }) else t } else t }

    fun ruleName(r: String): String = when {
        r.isEmpty() -> "بدون تکرار"; r == "d" -> "هر روز"; r == "w" -> "هر هفته"; r == "jm" -> "ماهانه (شمسی)"; r == "jy" -> "سالانه (شمسی)"
        r == "hm" -> "ماهانه (قمری)"; r == "hy" -> "سالانه (قمری)"
        r.startsWith("p:") -> { val p = r.split(':'); val n = try { PrayerTime.valueOf(p[1]).titleFa } catch (_: Exception) { p[1] }; val m = p.getOrNull(2)?.toIntOrNull() ?: 0
            if (m >= 0) "هر روز ${ir.nojum.calendar.cal.CalText.toPersianDigits(m.toString())} دقیقه پس از $n" else "هر روز ${ir.nojum.calendar.cal.CalText.toPersianDigits((-m).toString())} دقیقه پیش از $n" }
        else -> r }
}

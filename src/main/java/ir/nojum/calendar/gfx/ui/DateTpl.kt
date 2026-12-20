package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.gfx.data.TodayInfo

/**
 * v12.0.4 date/time format TEMPLATES for the date notification title, the extra status-bar items and the widgets' date line
 * (user item 6). Keys: tpl.notif, tpl.status, tpl.widget (index; 0 = the built-in layout of that place, unchanged).
 * Tokens: {wd} weekday · {wds} weekday letter · {jd} {jm} {jy} {jmn} Jalali · {hd} {hm} {hy} {hmn} Hijri · {gd} {gm} {gy} {gmn} Gregorian.
 * Status templates use {d} {m} {y} {mn} of the item's own calendar plus {wd}.
 */
object DateTpl {
    val FULL = listOf("",
        "{wd} {jd} {jmn} {jy}", "{wd} · {jmn} {jy}", "{jy}/{jm}/{jd}", "{wd} {jy}/{jm}/{jd}", "{jd} {jmn} · {hd} {hmn} · {gd} {gmn}",
        "{wd} {jd} {jmn} | {hd} {hmn} {hy}", "{jd} {jmn} {jy} — {gd} {gmn} {gy}", "{wds} {jd}/{jm}", "{jmn} {jd}، {jy}", "{wd}، {jd} {jmn}",
        "{hd} {hmn} {hy}", "{gd} {gmn} {gy}")
    val STATUS = listOf("{d} {mn} {y}", "{d} {mn}", "{y}/{m}/{d}", "{wd} {d} {mn}", "{mn} {d}")
    private fun two(n: Int) = Fa.two(n)
    fun full(tpl: String, t: TodayInfo): String = tpl
        .replace("{wds}", DateFmt.WD_SHORT[t.weekday]).replace("{wd}", Fa.weekdays[t.weekday])
        .replace("{jd}", Fa.d(t.jalali.d)).replace("{jm}", two(t.jalali.m)).replace("{jy}", Fa.d(t.jalali.y)).replace("{jmn}", Fa.months[t.jalali.m - 1])
        .replace("{hd}", Fa.d(t.hijri.d)).replace("{hm}", two(t.hijri.m)).replace("{hy}", Fa.d(t.hijri.y)).replace("{hmn}", Fa.hMonths[t.hijri.m - 1])
        .replace("{gd}", Fa.d(t.gregorian.d)).replace("{gm}", two(t.gregorian.m)).replace("{gy}", Fa.d(t.gregorian.y)).replace("{gmn}", Fa.gMonths[t.gregorian.m - 1])
    /** [cal] 0 Jalali, 1 Hijri, 2 Gregorian. */
    fun status(tpl: String, cal: Int, t: TodayInfo): String {
        val p = when (cal) { 1 -> t.hijri; 2 -> t.gregorian; else -> t.jalali }
        val mn = when (cal) { 1 -> Fa.hMonths; 2 -> Fa.gMonths; else -> Fa.months }[p.m - 1]
        return tpl.replace("{wd}", Fa.weekdays[t.weekday]).replace("{d}", Fa.d(p.d)).replace("{m}", two(p.m)).replace("{y}", Fa.d(p.y)).replace("{mn}", mn)
    }
    /** null = keep that place's built-in text. */
    fun notif(kv: KV, t: TodayInfo): String? = kv.int("tpl.notif", 0).let { if (it <= 0 || it >= FULL.size) null else DateFmt.digits(full(FULL[it], t)) }
    fun widget(kv: KV, t: TodayInfo): String? = kv.int("tpl.widget", 0).let { if (it <= 0 || it >= FULL.size) null else DateFmt.digits(full(FULL[it], t)) }
    fun statusLine(kv: KV, cal: Int, t: TodayInfo): String = DateFmt.digits(status(STATUS[kv.int("tpl.status", 0).coerceIn(0, STATUS.size - 1)], cal, t))
}

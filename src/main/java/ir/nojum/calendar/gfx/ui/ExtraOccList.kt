package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.gfx.data.Occasion

/**
 * v12.3 (#135): extra occasions in the main calendar's day details — title, category path, source and «n years ago»;
 * a tap shows the entry's own description and source (nothing is generated). Long days end with a link to the extra-occasions page.
 */
object ExtraOccList {
    private val CAL = listOf("شمسی", "قمری", "میلادی", "هفتگی")
    fun sub(o: Occasion): String = listOfNotNull(o.cat.ifEmpty { null }, if (o.year != 0) "سال ${Fa.d(o.year)} ${listOf("ش", "ق", "م", "")[o.cal.coerceIn(0, 3)]}".trim() else null,
        if (o.src.isNotEmpty()) "منبع: ${o.src}" else "منبع: ذکر نشده").joinToString(" · ")

    fun of(app: NojumApp, list: List<Occasion>, max: Int): Node {
        val rows = ArrayList<Node>()
        rows += SectionTitle("مناسبت‌های تکمیلی", "${Fa.d(list.size)} مورد · دسته‌ها در تنظیمات قابل خاموش‌کردن")
        val single = list.filter { !isMonthLong(it) }; val grp = list.filter { isMonthLong(it) }
        for (o in single.take(max)) rows += ListItem(o.title, sub(o), "calendar", 0xFF2F9E62.toInt(), chevron = true) { detail(app, o) }.also { it.tag = OccTag.of(o) }
        if (grp.isNotEmpty()) { val t = groupTitle(grp); rows += ListItem("$t (${Fa.d(grp.size)})", "دعاها، ذکرها، نمازها و روزه‌های همه‌ی ماه · برای دیدن بزنید", "book", 0xFF2F9E62.toInt(), chevron = true) { openGroup(app, t, grp) } }
        val more = single.size - max
        rows += ListItem(if (more > 0) "${Fa.d(more)} مورد دیگر در صفحه‌ی مناسبت‌های تکمیلی" else "صفحه‌ی مناسبت‌های تکمیلی", "جست‌وجو، روزی در تاریخ، دسته‌ها", "book", chevron = true) {
            if (app.hasFeature("v121-occextra")) app.openFeature("v121-occextra") }
        return Column(rows, gap = 4f)
    }

    /** v13.1.2: ONE label per occasion, the same in every list and on the detail page (was «تکمیلی» in lists but «قمری · رسمی» on
     *  the page): holiday → «تعطیل رسمی», extra → «تکمیلی · <top category>», others → the calendar kind. */
    fun label(o: Occasion): String = when { o.holiday -> "تعطیل رسمی"
        o.kind == 4 -> "تکمیلی" + (o.cat.substringBefore('›').substringBefore('>').trim().takeIf { it.isNotEmpty() }?.let { " · $it" } ?: "")
        else -> Tri.kindName[o.kind.coerceIn(0, 4)] }
    /** Supporting text next to an occasion's category tag: only what the tag does not already say (the extra dataset's
     *  top category), else none. */
    fun detail(o: Occasion): String? = if (o.kind == 4) o.cat.substringBefore('›').substringBefore('>').trim().takeIf { it.isNotEmpty() } else null
    /** Display order: official holidays, then official solar/lunar/Gregorian occasions, astronomical, then extra entries. */
    fun rank(o: Occasion) = when { o.holiday -> 0; o.kind in 0..2 -> 1; o.kind == 3 -> 2; else -> 3 }
    /** Month-long devotional entries (repeat ≥ 7 days) are collapsed into one row per day list. */
    fun isMonthLong(o: Occasion) = o.span >= 7
    /** «اعمال ماه رجب» from the entries' own titles («… در ماه رجب»), else a neutral heading. */
    fun groupTitle(g: List<Occasion>): String { val m = g.mapNotNull { Regex("ماه\\s+([\\u0600-\\u06FF]+)").find(it.title)?.groupValues?.get(1) }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
        return if (m != null) "اعمال ماه $m" else "اعمال و ادعیه‌ی این ایام" }
    /** Rows for a day list: up to [max] ordered single-day occasions, then ONE row for the month-long devotions (opens their list on
     *  top), then a «n more» row via [more] when single-day ones were cut. [mk] builds a row for one occasion. */
    fun dayRows(app: NojumApp, ev: List<Occasion>, max: Int, mk: (Occasion) -> Node, more: ((Int) -> Node)?): List<Node> {
        val single = ev.filter { !isMonthLong(it) }.sortedBy { rank(it) }; val grp = ev.filter { isMonthLong(it) }
        val out = ArrayList<Node>()
        for (o in single.take(max)) out += mk(o)
        if (grp.isNotEmpty()) { val t = groupTitle(grp)
            out += ListItem("$t (${Fa.d(grp.size)})", "دعاها، ذکرها، نمازها و روزه‌های همه‌ی ماه · برای دیدن بزنید", "book", 0xFF2F9E62.toInt(), chevron = true) { openGroup(app, t, grp) } }
        if (single.size > max && more != null) out += more(single.size - max)
        return out
    }
    fun openGroup(app: NojumApp, title: String, g: List<Occasion>) {
        app.openPage("xgrp${title.hashCode()}${g.size}", title, "${Fa.d(g.size)} مورد · مناسبت‌های تکمیلی") { a ->
            val l = ArrayList<Node>()
            for ((cat, items) in g.groupBy { it.cat.ifEmpty { "سایر" } }) { l += SectionTitle(cat, "${Fa.d(items.size)} مورد")
                for (o in items) l += ListItem(ir.nojum.calendar.gfx.data.Terms.plain(o.title), if (o.src.isNotEmpty()) "منبع: ${o.src}" else "منبع: ذکر نشده", "calendar", 0xFF2F9E62.toInt(), chevron = true) { detail(a, o) }.also { it.tag = OccTag.of(o) } }
            l } }

    /** v13.1: opens ANY occasion row (was: day-card rows in the calendar tab had no tap target → «زیارت / دعا / غسل …» did nothing).
     *  Extra occasions open their full text page, official ones their description page, astronomical ones the events page. */
    fun open(app: NojumApp, o: Occasion) {
        when {
            o.kind == 4 || o.dsc.isNotEmpty() -> detail(app, o)
            o.kind == 3 -> openOr(app, "events", "رویدادهای نجومی")
            else -> { OccDescReq.id = o.eventId; OccDescReq.title = o.title; openOr(app, "occdesc", "توضیحی در منابع یافت نشد") }
        }
    }

    /** Full entry as a page (title, category / source, the whole description text — no 900-character cut, scrollable). */
    fun detail(app: NojumApp, o: Occasion) {
        app.openPage("xocc${o.title.hashCode()}", o.title, "${label(o)} · ${CAL[o.cal.coerceIn(0, 3)]}" + (if (o.year != 0) " · سال ${Fa.d(o.year)}" else "") + " · " + (if (o.src.isNotEmpty()) "منبع: ${o.src}" else "منبع: ذکر نشده")) { _ ->
            val body = ArrayList<Node>()
            if (o.dsc.isNotEmpty()) body += GlassCard(Label(o.dsc, M3.T.BODY_L, Theme.TEXT, 0, 1, M3.T.LH_BODY + .1f), pad = 16f)
            else body += GlassCard(Label("متنی برای این مورد در داده‌ها ثبت نشده است؛ عنوان و منبع بالا آمده است.", M3.T.BODY_M, Theme.TEXT2, 0, 1, M3.T.LH_BODY), pad = 16f)
            body += Label("داده: مجموعه‌ی مناسبت‌های تکمیلی (با اصلاحات املایی ثبت‌شده).", M3.T.BODY_S, Theme.TEXT3, 0, 1, 1.5f)
            body += Button("صفحه‌ی مناسبت‌های تکمیلی", "book", filled = false) { if (app.hasFeature("v121-occextra")) app.openFeature("v121-occextra") }
            body }
    }
}

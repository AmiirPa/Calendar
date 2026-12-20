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
        for (o in list.take(max)) rows += ListItem(o.title, sub(o), "calendar", 0xFF2F9E62.toInt(), chevron = true) { detail(app, o) }
        val more = list.size - max
        rows += ListItem(if (more > 0) "${Fa.d(more)} مورد دیگر در صفحه‌ی مناسبت‌های تکمیلی" else "صفحه‌ی مناسبت‌های تکمیلی", "جست‌وجو، روزی در تاریخ، دسته‌ها", "book", chevron = true) {
            if (app.hasFeature("v121-occextra")) app.openFeature("v121-occextra") }
        return Column(rows, gap = 4f)
    }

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
        app.openPage("xocc${o.title.hashCode()}", o.title, "${CAL[o.cal.coerceIn(0, 3)]} · ${sub(o)}") { _ ->
            val body = ArrayList<Node>()
            if (o.dsc.isNotEmpty()) body += GlassCard(Label(o.dsc, M3.T.BODY_L, Theme.TEXT, 0, 1, M3.T.LH_BODY + .1f), pad = 16f)
            else body += GlassCard(Label("متنی برای این مورد در داده‌ها ثبت نشده است؛ عنوان و منبع بالا آمده است.", M3.T.BODY_M, Theme.TEXT2, 0, 1, M3.T.LH_BODY), pad = 16f)
            body += Label("داده: مجموعه‌ی مناسبت‌های تکمیلی (با اصلاحات املایی ثبت‌شده).", M3.T.BODY_S, Theme.TEXT3, 0, 1, 1.5f)
            body += Button("صفحه‌ی مناسبت‌های تکمیلی", "book", filled = false) { if (app.hasFeature("v121-occextra")) app.openFeature("v121-occextra") }
            body }
    }
}

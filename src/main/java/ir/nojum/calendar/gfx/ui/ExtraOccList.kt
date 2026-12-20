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

    fun detail(app: NojumApp, o: Occasion) {
        val body = ArrayList<Node>()
        body += Label("${CAL[o.cal.coerceIn(0, 3)]} · ${sub(o)}", 12f, Theme.TEXT3, 0, 1, 1.5f)
        if (o.dsc.isNotEmpty()) body += Label(if (o.dsc.length > 900) o.dsc.take(900) + "…" else o.dsc, 13.5f, Theme.TEXT2, 0, 1, 1.7f)
        body += Label("داده: مجموعه‌ی مناسبت‌های تکمیلی (با اصلاحات املایی ثبت‌شده).", 10.5f, Theme.TEXT3, 0, 1, 1.4f)
        app.showDialog(Dialog(o.title, Column(body, gap = 8f), listOf("بستن" to {}, "صفحه‌ی مناسبت‌های تکمیلی" to { if (app.hasFeature("v121-occextra")) app.openFeature("v121-occextra") })))
    }
}

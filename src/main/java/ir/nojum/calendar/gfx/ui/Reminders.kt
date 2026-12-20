package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.Jalali

/** v9 «یادآوری» section: personal countdowns, to-dos, alarms and alert settings in one place. */
object RemindersScreen {
    fun build(app: NojumApp): MutableList<Node> {
        val s = app.s; val out = ArrayList<Node>()
        val today = DayCache.todayJdn(s, app.nowMs())
        out += Header("یادآوری", "روزشمار، کارها، هشدار و اعلان‌ها")
        // upcoming personal dates
        val items = Personal.items(s.kv).sortedBy { Personal.daysLeft(it, today).let { d -> if (d < 0) 100000 else d } }.take(5)
        val rows = ArrayList<Node>()
        if (items.isEmpty()) rows += Label("هنوز روزشماری نساخته‌اید. تولد، سالگرد یا هر رویدادی را اضافه کنید تا اینجا و در اعلان یادآوری شود.", 12.5f, Theme.TEXT3, 0, 1)
        for (it in items) { val d = Personal.daysLeft(it, today); val j = if (it.kind == 1) Personal.nextYearly(it.targetJdn, today) else it.targetJdn; val jd = Jalali.fromJdn(j)
            rows += ListItem(it.title, "${Fa.weekdays[CalMath.weekdaySat0(j)]} ${Fa.d(jd.day)} ${Fa.months[jd.month - 1]} ${Fa.d(jd.year)}", if (it.kind == 1) "heart" else "calendar", it.color,
                value = when { d == 0 -> "امروز"; d < 0 -> "گذشته"; else -> "${Fa.d(d)} روز" }) { openOr(app, "countdown", "روزشمار") } }
        out += GlassCard(Column(ArrayList<Node>().also { l -> l += SectionTitle("پیش رو"); l.addAll(rows); l += Button("روزشمار تازه", "plus", filled = false, fh = 44f) { openOr(app, "countdown", "روزشمار") } }, gap = 8f), pad = 14f)
        // to-do summary
        val todo = s.kv.str("todo.items", "").split('\n').filter { it.isNotBlank() }
        val open = todo.count { it.split('|').getOrNull(1) == "0" }
        out += GlassCard(Custom(64f, { openOr(app, "todo", "کارها") }) { g, w, h ->
            g.rrect(w - 46f, h / 2 - 22f, 44f, 44f, 14f, C.a(Theme.accent, .10f)); Icons.draw(g, "list", w - 24f, h / 2, 22f, Theme.accent, 2f)
            g.text("کارها و چک‌لیست", w - 60f, h / 2 - 11f, 15f, Theme.TEXT, 1, 2)
            g.text(if (todo.isEmpty()) "فهرست کارها با سررسید و یادآور" else "${Fa.d(open)} کار باز از ${Fa.d(todo.size)}", w - 60f, h / 2 + 13f, 12f, Theme.TEXT3, 1, 0)
            Icons.draw(g, "chevron", 12f, h / 2, 18f, Theme.TEXT3, 1.8f)
        }, pad = 12f)
        out += ListCard(listOf(
            ListItem("هشدار و زنگ ساعت گوشی", "ساخت زنگ در برنامه‌ی ساعت گوشی (سیستمی)", "alarm", chevron = true) { if (!app.host.action("alarm")) openOr(app, "todo", "هشدار") },
            ListItem("اذان‌گو و پیش از اذان", "صدای اذان، یادآور پیش از وقت", "bell", chevron = true) { openOr(app, "adhan", "اذان") },
            ListItem("یادآور قمر در عقرب و ساعات کواکب", "زمان هشدار پیش از شروع و پایان (تفسیر سنتی)", "moon", chevron = true) { openOr(app, "notif6", "اعلان‌ها") },
            ListItem("اقساط و سررسیدها", "یادآور پرداخت", "calendar", chevron = true) { openOr(app, "installments", "اقساط") },
            ListItem("شیفت کاری", "چرخه‌ی صبح، عصر، شب", "clock", chevron = true) { openOr(app, "shifts", "شیفت") },
            ListItem("یادداشت‌ها", "نوت‌برداری با رنگ و سنجاق", "edit", chevron = true) { openOr(app, "notes", "یادداشت") },
            ListItem("مانده‌ی زمان و شمارش معکوس", "ثانیه تا سال، ده‌ها سبک متحرک", "clock", chevron = true) { openOr(app, "remaining", "مانده‌ی زمان") }), "یادآورها")
        return out
    }
}

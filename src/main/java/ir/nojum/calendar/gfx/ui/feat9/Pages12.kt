package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.gfx.data.Todo12

import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*

/** v12 pages: alert diagnostics + test, to-do with real reminders, 3D observatory hub; registers orphaned real pages. */
object Pages12 {
    fun install() {
        Index9.reg(Index9.F("diagnostics", "عیب‌یابی هشدارها", "مجوزها، کانال‌ها و آزمایش اذان", "battery") { DiagPage.page(it) })
        Index9.reg(Index9.F("todo", "کارها و چک‌لیست", "با سررسید و یادآور", "list") { TodoPage.page(it) })
        Index9.reg(Index9.F("astrohub", "رصدخانه‌ی سه‌بعدی", "منظومه، ماه، زمین و آسمان", "planet") { AstroHubPage.page(it) })
    }
}

object DiagPage : FPage() {
    override fun onOpen(app: NojumApp) { app.host.action("diag") }
    override fun content(app: NojumApp): List<Node> {
        val kv = app.s.kv; val out = ArrayList<Node>()
        out += FW.hero("عیب‌یابی هشدارها", "وضعیت واقعی هر مجوز، همین حالا از خود اندروید خوانده شده", "battery", Theme.accent)
        fun st(k: String) = kv.int("dg.$k", -2)
        fun row(title: String, k: String, okText: String, badText: String, fix: String?, fixArg: String = ""): Node {
            val v = st(k)
            val (txt, col) = when (v) { 1 -> okText to Theme.GREEN; 0 -> badText to Theme.RED; -1 -> "در این نسخه‌ی اندروید لازم نیست" to Theme.TEXT3; else -> "نامعلوم — «بررسی دوباره» را بزنید" to Theme.TEXT3 }
            val items = arrayListOf<Node>(ListItem(title, txt, if (v == 1) "check" else "bell", col))
            if (v == 0 && fix != null) items += Button("درست کردن", "chevron", filled = false, fh = 42f) { app.host.action(fix, fixArg) }
            return Column(items, gap = 4f)
        }
        out += FW.card(FW.title("مجوزها"),
            row("اجازه‌ی اعلان", "notif", "داده شده", "داده نشده — هیچ اعلانی نمایش داده نمی‌شود", "notifSettings"),
            row("هشدار دقیق (Exact alarm)", "exact", "مجاز", "غیرمجاز — اذان ممکن است با تأخیر بیاید", "exactAlarm"),
            row("اعلان تمام‌صفحه (اندروید ۱۴+)", "fsi", "مجاز", "غیرمجاز — صفحه‌ی اذان روی قفل باز نمی‌شود", "fullScreenPerm"),
            row("بهینه‌سازی باتری", "battery", "برنامه مستثناست", "فعال — سامسونگ ممکن است برنامه را بخواباند", "battery"),
            row("محدودیت پس‌زمینه", "bgr", "بدون محدودیت", "محدود شده — هشدارها نمی‌رسند", "appDetails"))
        // review L7: cards whose painter failed (shown as «این بخش نمایش داده نشد»)
        if (PaintError.count > 0) out += FW.card(FW.title("خطاهای نمایش"), ListItem("${Fa.d(PaintError.count)} بار یک کارت نمایش داده نشد", PaintError.last, "close", Theme.RED))
        out += FW.card(FW.title("کانال‌های اعلان"),
            row("اذان و اوقات شرعی", "chPrayer", "فعال (با صدا)", "خاموش یا بی‌صدا", "channel", "prayer"),
            row("تاریخ امروز (دائمی)", "chDate", "فعال", "خاموش", "channel", "date_v1203"),
            row("ساعات کواکب", "chHours", "فعال", "خاموش", "channel", "hours"),
            row("قمر در عقرب", "chQamar", "فعال", "خاموش", "channel", "qamar"),
            row("یادآورها و روزشمار", "chEvents", "فعال", "خاموش", "channel", "events"))
        val fmt = { ms: Long -> if (ms <= 0L) "—" else FT.hm(ms, FT.zone()) + " · " + FT.jShort(jdnOf(ms)) }
        out += FW.card(FW.title("آخرین وضعیت"), FW.kv(listOf(
            "هشدار بعدی اذان (برنامه)" to fmt(kv.long0("diag.alarm.prayer").coerceAtLeast(kv.long0("diag.alarm.prayer_pre"))),
            "آخرین اذانی که رسید" to fmt(kv.long0("diag.fired.prayer")),
            "آخرین آزمایش رسیده" to fmt(kv.long0("diag.fired.test")),
            "نزدیک‌ترین زنگ ثبت‌شده در گوشی" to fmt(kv.long0("dg.nextClock")))))
        out += FW.card(FW.title("آزمایش واقعی", "از همان مسیر اذان: هشدار ساعت ← گیرنده ← اعلان/صدا/صفحه‌ی اذان"),
            Button("آزمایش تا ۳۰ ثانیه دیگر", "bell") { app.host.action("testAlarm", "30"); app.toast("هشدار آزمایشی برای ۳۰ ثانیه‌ی دیگر تنظیم شد — گوشی را قفل کنید") },
            Button("آزمایش تا ۲ دقیقه دیگر", "clock", filled = false) { app.host.action("testAlarm", "120"); app.toast("هشدار آزمایشی برای ۲ دقیقه‌ی دیگر تنظیم شد") },
            Button("بررسی دوباره", "check", filled = false) { app.host.action("diag"); refresh() },
            FW.note("اگر آزمایش نرسید: در تنظیمات سامسونگ ← باتری ← محدودیت‌های پس‌زمینه، «تقویم نجومی» را از «برنامه‌های در خواب» و «در خواب عمیق» خارج کنید.", 1))
        return out
    }
}

private fun jdnOf(ms: Long): Int { val z = FT.zone(); return ir.nojum.calendar.cal.CalMath.jdnOfMillis(ms, ir.nojum.calendar.core.AppTime.offsetSec(z, ms) / 60) }
private fun KV.long0(k: String): Long = (raw(k) as? Number)?.toLong() ?: 0L

object TodoPage : FPage() {
    // v12.0.5 (NEXT_BATCH item 7): priorities, categories, subtasks, notes, Jalali/Hijri/weekly/daily and prayer-relative repeats,
    // snooze, search + filters, plain-text export and backup/restore. Model + repeat maths: gfx/data/Todo12.kt.
    private var text = ""; private var cat = ""; private var prio = 0; private var dueH = -1; private var rep = 0
    private var pIdx = 3; private var pOff = 2; private var q = ""; private var filter = 0; private var catF = ""; private var open = -1; private var sub = ""; private var restore = ""
    class T(val text: String, val done: Boolean, val due: Long)
    private val REP = listOf("", "d", "w", "jm", "jy", "hm", "hy", "p")
    private val REPN = listOf("بدون تکرار", "روزانه", "هفتگی", "ماهانه شمسی", "سالانه شمسی", "ماهانه قمری", "سالانه قمری", "نسبت به نماز")
    private val PR = listOf(ir.nojum.calendar.cal.PrayerTime.FAJR, ir.nojum.calendar.cal.PrayerTime.DHUHR, ir.nojum.calendar.cal.PrayerTime.ASR, ir.nojum.calendar.cal.PrayerTime.MAGHRIB, ir.nojum.calendar.cal.PrayerTime.ISHA)
    private val OFF = listOf(-10, 0, 10, 30, 60)
    private val PRIO = listOf("بدون اولویت", "کم", "متوسط", "زیاد"); private val PCOL = intArrayOf(Theme.TEXT3, 0xFF4FA3E0.toInt(), 0xFFE0A030.toInt(), 0xFFE0524F.toInt())
    fun items(kv: KV) = Todo12.parse(kv.str("todo.items", "")).map { T(it.text, it.done, it.due) }
    private fun all(app: NojumApp) = Todo12.parse(app.s.kv.str("todo.items", ""))
    private fun save(app: NojumApp, l: List<Todo12.Task>) { app.s.kv.put("todo.items", Todo12.format(l)); app.host.rescheduleAlerts() }
    private fun loc() = PlaceStore.current
    override fun onOpen(app: NojumApp) { PlaceStore.init(app.s) }
    private fun dueText(t: Todo12.Task) = if (t.due > 0) "${FT.hm(t.due, FT.zone())} · ${FT.jShort(jdnOf(t.due))}" else "بدون یادآور"
    private fun exportText(l: List<Todo12.Task>) = l.joinToString("\n") { t -> (if (t.done) "☑ " else "☐ ") + t.text +
        listOfNotNull(t.cat.ifEmpty { null }, if (t.prio > 0) "اولویت " + PRIO[t.prio] else null, if (t.due > 0) dueText(t) else null, if (t.repeat.isNotEmpty()) Todo12.ruleName(t.repeat) else null).joinToString(" · ", " (", ")").takeIf { it.length > 3 }.orEmpty() +
        t.subs.joinToString("") { "\n    " + (if (it.second) "☑ " else "☐ ") + it.first } + (if (t.note.isNotEmpty()) "\n    " + t.note else "") }

    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val l = all(app); val z = FT.zone(); val c = loc()
        // ---- new task
        val newCard = arrayListOf<Node>(FW.title("کار یا یادآور تازه"), FField("عنوان", text, FInput.FA, "list", app) { text = it; refresh() },
            FField("دسته (مثلاً خانه، کار، خرید)", cat, FInput.FA, "list", app) { cat = it; refresh() })
        val cats = l.map { it.cat }.filter { it.isNotEmpty() }.distinct()
        if (cats.isNotEmpty()) newCard += SelChips(cats, cats.indexOf(cat)) { cat = cats[it]; refresh() }
        newCard += FW.title("اولویت"); newCard += SelChips(PRIO, prio) { prio = it; refresh() }
        newCard += FW.title("تکرار"); newCard += SelChips(REPN, rep) { rep = it; refresh() }
        if (REP[rep] == "p") { newCard += SelChips(PR.map { it.titleFa }, pIdx) { pIdx = it; refresh() }
            newCard += SelChips(OFF.map { if (it < 0) "${Fa.d(-it)} دقیقه پیش از آن" else if (it == 0) "سر وقت" else "${Fa.d(it)} دقیقه پس از آن" }, pOff) { pOff = it; refresh() } }
        else { newCard += FW.title("یادآور"); newCard += SelChips(listOf("بدون یادآور", "۱ ساعت دیگر", "۳ ساعت دیگر", "فردا ۹ صبح"), dueH + 1) { dueH = it - 1; refresh() } }
        newCard += Button("افزودن", "plus") { if (text.isNotBlank()) { val now = Feat.now
            val rule = if (REP[rep] == "p") "p:${PR[pIdx].name}:${OFF[pOff]}" else REP[rep]
            var due = when (dueH) { 0 -> now + 3_600_000L; 1 -> now + 3 * 3_600_000L; 2 -> ir.nojum.calendar.core.AppTime.localDateTime(System.currentTimeMillis(), z).toLocalDate().plusDays(1).atTime(9, 0).atZone(z).toInstant().toEpochMilli(); else -> 0L }
            if (rule.startsWith("p:")) due = Todo12.firstPrayerRelative(rule, now, z, c.lat, c.lon)
            if (rule.isNotEmpty() && due == 0L) due = ir.nojum.calendar.core.AppTime.localDateTime(System.currentTimeMillis(), z).toLocalDate().plusDays(1).atTime(9, 0).atZone(z).toInstant().toEpochMilli()
            save(app, l + Todo12.Task(text.trim(), false, due, prio, cat.trim(), rule, emptyList(), "", now)); text = ""; dueH = -1; rep = 0; prio = 0; refresh() } }
        out += FW.card(newCard)
        // ---- search + filters
        out += FW.card(FField("جست‌وجو در کارها", q, FInput.FA, "search", app) { q = it; refresh() },
            SelChips(listOf("همه", "باز", "انجام‌شده", "اولویت زیاد", "تکرارشونده"), filter) { filter = it; refresh() },
            *(if (cats.isNotEmpty()) arrayOf<Node>(SelChips(listOf("همه‌ی دسته‌ها") + cats, if (catF.isEmpty()) 0 else cats.indexOf(catF) + 1) { catF = if (it == 0) "" else cats[it - 1]; refresh() }) else emptyArray()))
        val shown = l.withIndex().filter { (_, t) -> (q.isBlank() || t.text.contains(q.trim()) || t.note.contains(q.trim()) || t.subs.any { it.first.contains(q.trim()) }) &&
            when (filter) { 1 -> !t.done; 2 -> t.done; 3 -> t.prio == 3; 4 -> t.repeat.isNotEmpty(); else -> true } && (catF.isEmpty() || t.cat == catF) }
            .sortedWith(compareBy({ it.value.done }, { -it.value.prio }, { if (it.value.due > 0) it.value.due else Long.MAX_VALUE }))
        if (l.isEmpty()) out += FW.note("هنوز کاری ثبت نشده است.", 0) else if (shown.isEmpty()) out += FW.note("کاری با این جست‌وجو یا فیلتر پیدا نشد.", 0)
        for ((i, t) in shown) {
            val subDone = t.subs.count { it.second }
            val meta = listOfNotNull(dueText(t), if (t.repeat.isNotEmpty()) Todo12.ruleName(t.repeat) else null, t.cat.ifEmpty { null }, if (t.prio > 0) "اولویت " + PRIO[t.prio] else null,
                if (t.subs.isNotEmpty()) "زیرکار ${Fa.d(subDone)} از ${Fa.d(t.subs.size)}" else null).joinToString(" · ")
            val nodes = arrayListOf<Node>(Row(listOf(
                ListItem(t.text, meta, if (t.done) "check" else "list", if (t.done) Theme.GREEN else PCOL[t.prio],
                    trailing = Switch(t.done) { v -> save(app, l.mapIndexed { k, x -> if (k != i) x else if (v && x.repeat.isNotEmpty()) {
                        val n = Todo12.next(x.repeat, x.due, maxOf(Feat.now, x.due), z, c.lat, c.lon); if (n > 0) { app.toast("نوبت بعد: " + FT.jShort(jdnOf(n)) + " " + FT.hm(n, z)); x.copy(due = n, done = false, subs = x.subs.map { it.first to false }) } else x.copy(done = true) } else x.copy(done = v) }); refresh() }),
                Button(if (open == i) "بستن" else "جزئیات", null, filled = false, fh = 40f) { open = if (open == i) -1 else i; sub = ""; refresh() }), floatArrayOf(1f, .32f), gap = 6f))
            if (open == i) {
                for ((si, s) in t.subs.withIndex()) nodes += ListItem(s.first, null, if (s.second) "check" else "list", if (s.second) Theme.GREEN else Theme.TEXT3,
                    trailing = Switch(s.second) { v -> save(app, l.mapIndexed { k, x -> if (k == i) x.copy(subs = x.subs.mapIndexed { m, y -> if (m == si) y.first to v else y }) else x }); refresh() })
                nodes += FField("زیرکار تازه", sub, FInput.FA, "plus", app) { sub = it; refresh() }
                nodes += Row(listOf(Button("افزودن زیرکار", "plus", filled = false, fh = 40f) { if (sub.isNotBlank()) { save(app, l.mapIndexed { k, x -> if (k == i) x.copy(subs = x.subs + (sub.trim() to false)) else x }); sub = ""; refresh() } },
                    Button("حذف کار", null, filled = false, fh = 40f) { save(app, l.filterIndexed { k, _ -> k != i }); open = -1; refresh() }), gap = 6f)
                nodes += SelChips(PRIO, t.prio) { p -> save(app, l.mapIndexed { k, x -> if (k == i) x.copy(prio = p) else x }); refresh() }
                if (t.due > 0 && !t.done) nodes += Row(listOf(
                    Button("تعویق ۱۰ دقیقه", "clock", filled = false, fh = 40f) { save(app, l.mapIndexed { k, x -> if (k == i) x.copy(due = Feat.now + 600_000L) else x }); app.toast("۱۰ دقیقه‌ی دیگر یادآوری می‌شود"); refresh() },
                    Button("تعویق ۱ ساعت", "clock", filled = false, fh = 40f) { save(app, l.mapIndexed { k, x -> if (k == i) x.copy(due = Feat.now + 3_600_000L) else x }); app.toast("۱ ساعت دیگر یادآوری می‌شود"); refresh() }), gap = 6f)
            }
            out += GlassCard(Column(nodes, gap = 6f), pad = 10f)
        }
        // ---- export / backup
        out += FW.card(FW.title("خروجی و پشتیبان"), Row(listOf(
            Button("خروجی متنی", "list", filled = false, fh = 44f) { if (!app.host.action("share", exportText(l))) app.toast("اشتراک‌گذاری در این محیط ممکن نیست") },
            Button("پشتیبان خام", "list", filled = false, fh = 44f) { if (!app.host.action("share", "NOJUM-TODO-1\n" + Todo12.format(l))) app.toast("اشتراک‌گذاری در این محیط ممکن نیست") }), gap = 8f),
            FField("متن پشتیبان را این‌جا بچسبانید", restore, FInput.FA, "list", app) { restore = it; refresh() },
            Button("بازیابی از پشتیبان", "check", filled = false, fh = 44f) { val r = restore.trim()
                if (r.startsWith("NOJUM-TODO-1")) { val n = Todo12.parse(r.substringAfter('\n')); save(app, l + n.filter { a -> l.none { it.text == a.text && it.due == a.due } }); restore = ""; app.toast("${Fa.d(n.size)} کار بازیابی شد") } else app.toast("متن پشتیبان نجوم نیست"); refresh() },
            FW.note("یادآورهای «نسبت به نماز» با اوقات شرعی همان روز به افق ${c.name} محاسبه می‌شوند؛ تکرار ماهانه و سالانه با تقویم شمسی و قمری رسمی (ماه ۲۹/۳۰ روزه درست رعایت می‌شود)."))
        return out
    }
}

object AstroHubPage : FPage() {
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.hero("رصدخانه‌ی سه‌بعدی", "صحنه‌های OpenGL با موقعیت واقعی همین لحظه", "planet", Theme.accent)
        for ((id, t, sub) in listOf(Triple("solar", "منظومه‌ی شمسی", "مدار و جای واقعی سیارات"), Triple("moon", "ماه", "فاز و رخ واقعی ماه"), Triple("earth", "زمین", "روز و شب همین لحظه"), Triple("sky", "آسمان سه‌بعدی", "ستاره‌ها و صورت‌های فلکی")))
            out += GlassCard(ListItem(t, sub, "planet", Theme.accent, chevron = true) { app.host.openScene(id) }, pad = 8f)
        return out
    }
}

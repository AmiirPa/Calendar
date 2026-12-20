package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*

/**
 * v12.0.3 settings pages:
 *  «اعلان‌ها» (notifs) — one hub, one sub-page per notification type (nt-<type>) with on/off, what it shows, top-row fields + order,
 *  separator, font, size, alignment, timing, sound, lock screen and a LIVE preview (light + dark) drawn by NotifTypes.paint;
 *  «نوار وضعیت» (statusbar) — the four status-bar items + preview; «نمایش ثانیه» (seconds) — global + per-area switches;
 *  «صلوات خاصه امام رضا (ع)» (salawat).
 */
object Pages1203 {
    fun install() {
        Index9.reg(Index9.F("notifs", "اعلان‌ها", "هر نوع اعلان: نمایش، قلم، اندازه، چینش، زمان و صدا", "bell") { NotifsHub.page(it) })
        for (t in NotifTypes.TYPES) Index9.reg(Index9.F("nt-${t.id}", t.title, t.sub, t.glyph) { app -> if (t.id == "date") ir.nojum.calendar.gfx.ui.feat.Notif6Page.page(app) else { NtPage.type = t.id; NtPage.page(app) } })   // v12.0.11: one date-notification page
        Index9.reg(Index9.F("statusbar", "نوار وضعیت", "عدد روز شمسی، قمری، میلادی و روز هفته", "bell") { StatusBarPage.page(it) })
        Index9.reg(Index9.F("seconds", "نمایش ثانیه", "ساعت‌ها و شمارش‌های معکوس با ثانیه", "clock") { SecondsPage.page(it) })
        Index9.reg(Index9.F("datetpl", "قالب تاریخ و ساعت", "قالب اعلان تاریخ، نوار وضعیت و ویجت‌ها با پیش‌نمایش", "calendar") { DateTplPage.page(it) })
        Index9.reg(Index9.F("salawat", "صلوات خاصه امام رضا (ع)", "یادآور روزانه با متن مفاتیح و صوت انتخابی", "star") { SalawatPage.page(it) })
    }
}

object NotifsHub : FPage() {
    override fun content(app: NojumApp): List<Node> {
        val kv = app.s.kv; val out = ArrayList<Node>()
        out += FW.hero("اعلان‌ها", "برای هر نوع اعلان یک صفحه‌ی جدا با پیش‌نمایش زنده", "bell", Theme.accent)
        out += ListCard(NotifTypes.TYPES.map { t -> ListItem(t.title, (if (NotifTypes.on(kv, t.id)) "روشن · " else "خاموش · ") + t.sub, t.glyph, t.accent, chevron = true) { app.openFeature("nt-${t.id}") } }, "نوع اعلان")
        out += ListCard(listOf(
            ListItem("نوار وضعیت", "کدام عددها در نوار بالای گوشی دیده شوند", "bell", chevron = true) { app.openFeature("statusbar") },
            ListItem("نمایش ثانیه", "ثانیه در ساعت‌ها، شمارش معکوس اذان و ساعت سیاره‌ای", "clock", chevron = true) { app.openFeature("seconds") },
            ListItem("قالب تاریخ و ساعت", "اعلان تاریخ، نوار وضعیت و ویجت‌ها", "calendar", chevron = true) { app.openFeature("datetpl") },
            ListItem("اعلان تاریخ (دائمی)", "پیش‌نمایش زنده، رنگ، قلم، محتوا، کرنومتر و ماندگاری", "palette", chevron = true) { openOr(app, "notif6", "اعلان تاریخ") },
            ListItem("عیب‌یابی هشدارها", "مجوزها، کانال‌ها و آزمایش اذان", "battery", chevron = true) { openOr(app, "diagnostics", "عیب‌یابی") }), "بیشتر")
        return out
    }
}

/** Live preview of one type: light + dark, exactly the layout model the app posts. */
class NtPreview(val app: NojumApp, val type: String) : Node() {
    private fun out() = NotifTypes.compose(app.s, NotifTypes.sample(app.s, type, Feat.now))
    override fun measure(width: Float): Float { w = width; val g = Measure.g; val o = out()
        h = if (g == null) 420f else NotifTypes.paint(g, width, false, app.s.kv, type, o, false) + NotifTypes.paint(g, width, true, app.s.kv, type, o, false) + 12f; return h }
    override fun draw(g: G2) { val o = out(); g.exact { e -> val h1 = NotifTypes.paint(e, w, false, app.s.kv, type, o); e.save(); e.translate(0f, h1 + 12f); NotifTypes.paint(e, w, true, app.s.kv, type, o); e.restore() } }
}

object NtPage : FPage() {
    @Volatile var type = "hour"
    override fun content(app: NojumApp): List<Node> {
        val kv = app.s.kv; val t = NotifTypes.type(type); val id = t.id; val out = ArrayList<Node>()
        fun k(n: String) = NotifTypes.k(id, n)
        fun changed() { app.host.rescheduleAlerts(); app.host.refreshNotification(); refresh() }
        out += ListCard(listOf(ListItem(t.title, t.sub, t.glyph, t.accent, trailing = Switch(NotifTypes.on(kv, id)) { kv.put(t.onKey, it); if (it) app.host.requestNotificationPermission(); changed() })), null)
        if (id == "hour") out += FW.card(FW.title("کدام ساعت‌ها اعلان شوند"),
            ListItem("آغاز ساعت زهره و مشتری", "هشدار", "star", trailing = Switch(app.s.hourAlertSaad) { app.s.hourAlertSaad = it; changed() }),
            ListItem("آغاز ساعت زحل و مریخ", "هشدار", "moon", trailing = Switch(app.s.hourAlertNahs) { app.s.hourAlertNahs = it; changed() }),
            ListItem("ساعت‌های ممتزج (هم خوب هم بد)", "خورشید، عطارد، ماه", "sun", trailing = Switch(app.s.hourAlertMixed) { app.s.hourAlertMixed = it; changed() }))
        if (id == "date") { out += FW.card(FW.title("اعلان تاریخ"), FW.note("قلم، اندازه و چینش این اعلان در همین صفحه؛ ستون‌های اوقات و طرح گرافیکی در «طراحی پیشرفته».", 1),
            Button("طراحی پیشرفته‌ی کارت تاریخ", "palette", filled = false) { openOr(app, "notif6", "اعلان تاریخ") }) }
        if (id != "date") {
            out += FW.title("پیش‌نمایش زنده", "روشن و تیره · همان چیدمانی که در اعلان‌بار ساخته می‌شود")
            out += NtPreview(app, id)
            out += FW.card(FW.title("چه چیزهایی نمایش داده شود"),
                ListItem("عنوان", null, "font", trailing = Switch(NotifTypes.showTitle(kv, id)) { kv.put(k("title"), it); refresh() }),
                ListItem("ردیف بالا (ساعت و تاریخ‌ها)", null, "calendar", trailing = Switch(NotifTypes.showFields(kv, id)) { kv.put(k("fieldsOn"), it); refresh() }),
                ListItem("بازه‌ی زمانی", "مثلاً «از ۱۰:۲۰ تا ۱۲:۴۵»", "clock", trailing = Switch(NotifTypes.showRange(kv, id)) { kv.put(k("range"), it); refresh() }),
                ListItem("برچسب منبع", "مثل «تفسیر سنتی · التفهیم»", "book", trailing = Switch(NotifTypes.showSrc(kv, id)) { kv.put(k("src"), it); refresh() }),
                FW.title("متن «تفسیر سنتی»"), SelChips(NotifTypes.TRAD_NAMES, NotifTypes.trad(kv, id)) { kv.put(k("trad"), it); refresh() })
            // top-row fields: on/off + order
            val cur = NotifTypes.fields(kv, id); val all = cur + NotifTypes.FIELDS.map { it.first }.filter { it !in cur }
            out += FW.card(listOf<Node>(FW.title("ردیف بالا", "روشن/خاموش و ترتیب؛ اگر جا نشود، تمیز به سطر دوم می‌رود")) + all.mapIndexed { i, f ->
                val name = NotifTypes.FIELDS.first { it.first == f }.second; val on = f in cur
                Row(listOf(ListItem(name, null, "list", trailing = Switch(on) { v -> val l = cur.toMutableList(); if (v) l += f else l -= f; kv.put(k("fields"), l.joinToString(",")); refresh() }),
                    Button("بالا", "chevron", filled = false) { if (on) { val l = cur.toMutableList(); val j = l.indexOf(f); if (j > 0) { l.add(j - 1, l.removeAt(j)); kv.put(k("fields"), l.joinToString(",")); refresh() } } }),
                    floatArrayOf(1f, .32f), gap = 6f) as Node } + listOf<Node>(FW.title("جداکننده"), SelChips(NotifTypes.SEPS.map { "  $it  " }, NotifTypes.SEPS.indexOf(NotifTypes.sep(kv, id))) { kv.put(k("sep"), it); refresh() }))
        }
        if (id != "date") out += FW.card(FW.title("رنگ این اعلان", "نوار کناری، نماد، برچسب منبع و رنگ سربرگ اعلان"),
            SelChips(NotifTypes.ACCENT_NAMES, NotifTypes.accentIdx(kv, id)) { kv.put(k("accent"), it); refresh() },
            Custom(30f) { g, w, _ -> val c = NotifTypes.accent(kv, id); g.rrect(w - 120f, 4f, 120f, 22f, 11f, c); g.text("نمونه‌ی رنگ", w - 132f, 15f, 12f, Theme.TEXT2, 1, 0) })
        // font / size / alignment (own value, or «مثل بقیه» = the global n12.* value)
        val sizes = floatArrayOf(.9f, 1f, 1.15f, 1.3f)
        out += FW.card(FW.title("قلم"), SelChips(NText0.FONT_NAMES, NotifTypes.font(kv, id)) { kv.put(if (id == "date") "n12.font" else k("font"), it); changed() },
            FW.title("اندازه‌ی متن", "بر پایه‌ی اندازه‌ی قلم گوشی"), SelChips(NText0.SIZE_NAMES, sizes.indexOfFirst { kotlin.math.abs(it - NotifTypes.size(kv, id)) < .01f }.coerceAtLeast(0)) { kv.put(if (id == "date") "n12.size" else k("size"), sizes[it]); changed() },
            FW.title("چینش همه‌ی سطرها"), SelChips(listOf("راست", "وسط", "چپ"), NotifTypes.align(kv, id)) { kv.put(if (id == "date") "n12.align" else k("align"), it); changed() })
        // timing
        when (t.lead) {
            1 -> out += FW.card(FW.title("زمان هشدار پیش از شروع"), Slider(app.s.scorpioLeadMin.toFloat(), 0f, 720f, 15f, format = { v -> val m = v.toInt(); if (m == 0) "هم‌زمان" else if (m % 60 == 0) "${Fa.d(m / 60)} ساعت پیش" else "${Fa.d(m / 60)}:${Fa.two(m % 60)} پیش" }) { app.s.scorpioLeadMin = it.toInt(); app.host.rescheduleAlerts() },
                ListItem("هشدار پایان", "هنگام خروج ماه از عقرب", "moon", trailing = Switch(app.s.scorpioEndAlert) { app.s.scorpioEndAlert = it; changed() }))
            2 -> if (id != "salawat") { val m = NotifTypes.at(kv, id)
                out += FW.card(FW.title("ساعت اعلان روزانه"), FW.stepper(Fa.time(m / 60, m % 60), "هر بار ۱۵ دقیقه", { kv.put(k("at"), Math.floorMod(m - 15, 1440)); changed() }, { kv.put(k("at"), (m + 15) % 1440); changed() })) }
                else out += FW.card(Button("تنظیم زمان‌ها و صوت صلوات", "clock") { app.openFeature("salawat") })
            3 -> out += FW.card(FW.title("وقت‌ها، دقیقه‌های پیش از اذان و صدای اذان"), Button("تنظیمات اذان‌گو", "bell") { openOr(app, "adhan", "اذان") })
            else -> {}
        }
        if (t.hasSound) out += FW.card(FW.title("صدا و لرزش", "«بی‌صدا، بدون نماد» هیچ نمادی به نوار وضعیت اضافه نمی‌کند (نمادهای دیگر جابه‌جا نمی‌شوند)"),
            SelChips(NotifTypes.SOUND_NAMES, NotifTypes.sound(kv, id)) { kv.put(k("sound"), it); changed() })
        out += ListCard(listOf(ListItem("نمایش روی صفحه‌ی قفل", null, "eye", trailing = Switch(NotifTypes.lock(kv, id)) { kv.put(k("lock"), it); changed() })), null)
        return out
    }
}

/** Names shared with the app's NText (which is in the app module). */
object NText0 { val FONT_NAMES = listOf("فونت برنامه", "نسخ (شهرزاد)", "قلم گوشی"); val SIZE_NAMES = listOf("کوچک", "معمولی", "بزرگ", "خیلی بزرگ") }

/** One status-bar icon as the system draws it (white glyph, tinted by the bar) — preview only. */
fun statusGlyph(g: G2, cx: Float, cy: Float, box: Float, txt: String, col: Int) {
    var sz = box; while (sz > 4f && (g.textWidth(txt, sz, 2) > box * .98f || sz * .74f > box * .94f)) sz -= .25f
    g.text(txt, cx, cy, sz, col, 0, 2)
}

object StatusBarPage : FPage() {
    override fun content(app: NojumApp): List<Node> {
        val kv = app.s.kv; val out = ArrayList<Node>(); val t = app.today
        out += FW.hero("نوار وضعیت", "هر مورد یک نماد ثابت؛ فقط نیمه‌شب عوض می‌شود و هیچ‌وقت ظاهر و ناپدید نمی‌شود", "bell", Theme.accent)
        val en = StatusBar.enabled(kv)
        val glyphs = listOf(Fa.d(t.jalali.d), Fa.d(t.hijri.d), Fa.d(t.gregorian.d), StatusBar.weekdayShort(t.weekday))
        out += FW.title("پیش‌نمایش", "نوار بالای گوشی در حالت تیره و روشن (هر نماد در کادر ۲۴dp)")
        out += Custom(96f) { g, w, _ ->
            for ((row, dark) in listOf(false, true).withIndex()) { val y = row * 48f; val bg = if (dark) 0xFF101014.toInt() else 0xFFF2F2F5.toInt(); val fg = if (dark) -1 else 0xFF1A1A1A.toInt()
                g.exact { e -> e.rrect(0f, y, w, 42f, 14f, bg)
                    e.text("۲۳:۲۰", w - 14f, y + 21f, 13f, fg, 1, 1)
                    var x = w - 70f
                    for (k in en) { statusGlyph(e, x, y + 21f, 22f, glyphs[k], fg); x -= 30f }
                    e.text("VPN · 5G · ۶۹٪", 14f, y + 21f, 11f, fg, -1, 0) } } }
        out += FW.card(listOf<Node>(FW.title("نمادها", "به همین ترتیب از راست چیده می‌شوند")) + (0..3).map { k ->
            ListItem(StatusBar.NAMES[k], when (k) { 0 -> "عدد روز شمسی (پیش‌فرض)"; 1 -> "عدد روز قمری"; 2 -> "عدد روز میلادی"; else -> "حرف اول روز: ش، ی، د، س، چ، پ، ج" }, "calendar",
                trailing = Switch(kv.bool(StatusBar.KEYS[k], k == 0)) { kv.put(StatusBar.KEYS[k], it); app.host.refreshNotification(); refresh() }) as Node } + listOf<Node>(
            FW.title("ضخامت عدد"), SelChips(listOf("خیلی ضخیم (پیش‌فرض)", "ضخیم"), if (kv.int("notif.iconStyle", 1) == 2) 1 else 0) { kv.put("notif.iconStyle", if (it == 1) 2 else 1); app.host.refreshNotification(); refresh() },
            FW.title("شکل ارقام"), SelChips(listOf("مطابق برنامه", "فارسی ۱۲", "انگلیسی 12"), kv.int("notif.iconDigits", 0).coerceIn(0, 2)) { kv.put("notif.iconDigits", it); app.host.refreshNotification(); refresh() }))
        out += FW.card(FW.title("چرا گاهی چند اعلان کوچک؟"), FW.note("اندروید برای هر نماد نوار وضعیت یک اعلان می‌خواهد. هر نماد اضافه یک اعلان یک‌خطی و بی‌صدا است (مثلاً «۱۰ جمادی‌الثانی ۱۴۴۸») که فقط نیمه‌شب به‌روز می‌شود. این‌ها عمداً گروه نمی‌شوند، چون اندروید نماد اعلان‌های داخل گروه را در نوار وضعیت نشان نمی‌دهد.", 1),
            FW.note("ثانیه در نوار وضعیت ممکن نیست: باید هر ثانیه دوباره فرستاده شود و همین باعث جابه‌جا شدن نمادهای دیگر می‌شود.", 1, Theme.RED))
        return out
    }
}

object SecondsPage : FPage() {
    val AREAS = listOf("sec.app" to "ساعت‌ها و شمارش معکوس درون برنامه", "sec.notif" to "شمارش معکوس اذان در اعلان (کرونومتر خود اندروید، بدون ارسال دوباره)", "sec.widget" to "ویجت‌ها (TextClock خود اندروید، بدون به‌روزرسانی هر ثانیه)")
    override fun content(app: NojumApp): List<Node> {
        val kv = app.s.kv; val out = ArrayList<Node>()
        val g = kv.bool("sec.all", false)
        out += ListCard(listOf(ListItem("نمایش ثانیه", "پیش‌فرض خاموش؛ هر بخش جدا هم قابل تنظیم است", "clock", trailing = Switch(g) { kv.put("sec.all", it); for (a in AREAS) kv.put(a.first, it); DateFmt.load(kv); app.host.refreshNotification(); app.host.action("widgetsUpdate"); refresh() })), null)
        out += FW.card(listOf<Node>(FW.title("هر بخش")) + AREAS.map { (k, n) -> ListItem(n, null, "clock", trailing = Switch(kv.bool(k, false)) { kv.put(k, it); DateFmt.load(kv); app.host.refreshNotification(); app.host.action("widgetsUpdate"); refresh() }) as Node } +
            listOf<Node>(FW.note("نوار وضعیت: ممکن نیست. نماد نوار وضعیت باید هر ثانیه دوباره فرستاده شود که باتری را می‌خورد و نمادهای دیگر (مثل کلید VPN) را جابه‌جا می‌کند.", 1, Theme.RED),
                FW.note("درون برنامه: عقربه‌ی ثانیه‌شمار و «:ثانیه» در ساعت‌ها و شمارش معکوس اذان. ویجت‌ها: ساعت با TextClock خود اندروید کشیده می‌شود، پس ثانیه بدون بیدار کردن برنامه جلو می‌رود.", 1)))
        return out
    }
}

object SalawatPage : FPage() {
    override fun content(app: NojumApp): List<Node> {
        val kv = app.s.kv; val out = ArrayList<Node>()
        fun ch() { app.host.rescheduleAlerts(); refresh() }
        out += ListCard(listOf(ListItem("یادآور صلوات خاصه", "روزانه در زمان‌های انتخابی", "star", trailing = Switch(kv.bool("sal.on", false)) { kv.put("sal.on", it); if (it) app.host.requestNotificationPermission(); ch() })), null)
        for (slot in 0..1) { val m = kv.int("sal.t$slot", if (slot == 0) 480 else 1200)
            out += FW.card(ListItem(if (slot == 0) "نوبت اول" else "نوبت دوم", null, "clock", trailing = Switch(kv.bool("sal.on$slot", true)) { kv.put("sal.on$slot", it); ch() }),
                FW.stepper(Fa.time(m / 60, m % 60), "هر بار ۵ دقیقه", { kv.put("sal.t$slot", Math.floorMod(m - 5, 1440)); ch() }, { kv.put("sal.t$slot", (m + 5) % 1440); ch() })) }
        out += FW.card(FW.title("صوت", "فایل صوتی خودتان با هر کیفیتی (MP3 یا OGG) — همان‌طور که هست پخش می‌شود"),
            ListItem("فایل انتخاب‌شده", kv.str("sal.fileName", "").ifEmpty { "هنوز انتخاب نشده" }, "bell"),
            Button("انتخاب فایل صوتی از گوشی", "plus") { app.host.action("pickSalawat") },
            Row(listOf(Button("پخش آزمایشی", "bell", filled = false) { app.host.action("testSalawat") }, Button("توقف", filled = false) { app.host.action("stopSalawat") }), gap = 10f),
            ListItem("پخش صوت در زمان یادآور", "از جریان صدای زنگ هشدار", "bell", trailing = Switch(kv.bool("sal.play", true)) { kv.put("sal.play", it) }),
            FW.note("نسخه‌ی صوتی دارای مجوز با کیفیت ۳۲۰ کیلوبیت در برنامه نیست و فایل ساختگی یا بزرگ‌نمایی‌شده هم قرار داده نشده است.", 1))
        out += FW.card(FW.title(SalawatText.TITLE), FW.note(SalawatText.INTRO, 1, Theme.TEXT2, 12f),
            Label(SalawatText.ARABIC, 17f, Theme.TEXT, 10, 1, 2.0f), FW.note(SalawatText.PERSIAN, 1, Theme.TEXT2, 12.5f), FW.note("منبع: " + SalawatText.SOURCE, 1))
        out += FW.card(Button("تنظیمات ظاهر این اعلان", "palette", filled = false) { app.openFeature("nt-salawat") })
        return out
    }
}

/** v12.0.4 «قالب تاریخ و ساعت»: one template per place, every choice shown already rendered with TODAY's real date (the preview). */
object DateTplPage : FPage() {
    override fun content(app: NojumApp): List<Node> {
        val kv = app.s.kv; val t = app.today; val out = ArrayList<Node>()
        out += FW.hero("قالب تاریخ و ساعت", "هر گزینه با تاریخ امروز نشان داده شده است", "calendar", Theme.accent)
        fun ch() { app.host.refreshNotification(); app.host.action("widgetsUpdate"); refresh() }
        val full = DateTpl.FULL.mapIndexed { i, tp -> if (i == 0) "پیش‌فرض" else DateFmt.digits(DateTpl.full(tp, t)) }
        out += FW.card(FW.title("عنوان اعلان تاریخ"), SelChips(full, kv.int("tpl.notif", 0).coerceIn(0, full.size - 1)) { kv.put("tpl.notif", it); ch() },
            FW.title("پیش‌نمایش"), Custom(64f) { g, w, _ -> val bg = if (Theme.isLight) 0xFFF5F3FA.toInt() else 0xFF2B2A33.toInt(); val fg = if (Theme.isLight) 0xFF1C1B22.toInt() else 0xFFEDEBF5.toInt()
                g.rrect(0f, 0f, w, 60f, 18f, bg); g.text("تقویم نجومی", w - 34f, 14f, 10.5f, C.a(fg, .6f), 1, 0); g.circle(w - 18f, 14f, 7f, Theme.accent)
                g.textFit(DateTpl.notif(kv, t) ?: (Fa.weekdays[t.weekday] + " · " + Fa.months[t.jalali.m - 1] + " " + Fa.d(t.jalali.y)), w - 14f, 40f, w - 28f, 15f, fg, 1, 2, .7f) })
        val st = DateTpl.STATUS.map { DateFmt.digits(DateTpl.status(it, 1, t)) }
        out += FW.card(FW.title("متن موارد نوار وضعیت", "متن یک‌خطی اعلان کوچک هر عدد اضافه (قمری، میلادی)؛ خود نماد همیشه عدد روز است"),
            SelChips(st, kv.int("tpl.status", 0).coerceIn(0, st.size - 1)) { kv.put("tpl.status", it); ch() },
            FW.note("میلادی با همین قالب: " + DateTpl.statusLine(kv, 2, t), 1))
        out += FW.card(FW.title("سطر تاریخ ویجت ساعت"), SelChips(full, kv.int("tpl.widget", 0).coerceIn(0, full.size - 1)) { kv.put("tpl.widget", it); ch() },
            FW.title("پیش‌نمایش"), Custom(96f) { g, w, _ -> g.rrect(0f, 0f, w, 92f, 22f, 0xFF1B1830.toInt())
                g.text(DateFmt.time(23, 20) + if (DateFmt.sec) ":۴۵" else "", w / 2, 30f, 30f, 0xFFF4F1FA.toInt(), 0, 0)
                g.textFit(DateTpl.widget(kv, t) ?: (Fa.weekdays[t.weekday] + " " + Fa.d(t.jalali.d) + " " + Fa.months[t.jalali.m - 1] + " " + Fa.d(t.jalali.y)), w / 2, 70f, w - 24f, 15f, 0xFFF4F1FA.toInt(), 0, 2, .7f) })
        out += FW.card(FW.title("ساعت"), SelChips(listOf("۲۴ ساعته (۱۷:۳۰)", "۱۲ ساعته (۵:۳۰ ب‌ظ)"), if (kv.bool("fmt.h12", false)) 1 else 0) { kv.put("fmt.h12", it == 1); DateFmt.load(kv); app.restyle(); ch() },
            ListItem("نمایش ثانیه", "ساعت‌های برنامه و ویجت", "clock", chevron = true) { app.openFeature("seconds") })
        out += FW.note("قالب ویجت در این نسخه روی ویجت «ساعت» اعمال می‌شود؛ بقیه‌ی ویجت‌ها چیدمان تاریخ خودشان را دارند.", 1)
        return out
    }
}

package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.cal.PrayerCalc
import ir.nojum.calendar.cal.PrayerTime
import ir.nojum.calendar.gfx.ui.*

/** Adhan & pre-adhan alerts: per-time switch, pre-alert minutes, manual correction, sound source. */
object AdhanPage : FPage() {
    private var app: NojumApp? by Weak()   // review M6: weak (no Activity leak)
    private val ALL = listOf(PrayerTime.IMSAK, PrayerTime.FAJR, PrayerTime.SUNRISE, PrayerTime.DHUHR, PrayerTime.ASR, PrayerTime.SUNSET, PrayerTime.MAGHRIB, PrayerTime.ISHA, PrayerTime.MIDNIGHT)
    private val kv get() = app!!.s.kv
    private var open = -1
    private fun on(p: PrayerTime) = kv.bool("adhan.on.${p.name}", p == PrayerTime.FAJR || p == PrayerTime.DHUHR || p == PrayerTime.MAGHRIB)
    private fun changed() { app?.host?.rescheduleAlerts(); refresh() }
    override fun onOpen(app: NojumApp) { this.app = app; PlaceStore.init(app.s) }
    override fun content(app: NojumApp): List<Node> {
        this.app = app
        val out = ArrayList<Node>()
        val c = PlaceStore.current; val day = PrayerCalc.compute(FT.todayJdn(), c.lat, c.lon, c.elev, FT.zone(), PrayerPage.settings())
        out += FW.hero("اذان‌گو", "هشدار اذان و پیش از اذان به افق ${c.name}", "bell", 0xFF5CF29A.toInt())
        out += FW.card(ListItem("فعال‌سازی اذان‌گو", if (app.s.prayerAlerts) "روشن" else "خاموش", "bell", trailing = Switch(app.s.prayerAlerts) { app.s.prayerAlerts = it; if (it) NotifHint.turnedOn(app); changed() }),
            ListItem("نمایش اذان بعدی در اعلان‌بار", "مثلاً «ظهر ۱۲:۰۵» کنار تاریخ", "eye", trailing = Switch(kv.bool("notif.prayerLine", true)) { kv.put("notif.prayerLine", it); changed() }),
            ListItem("پیش‌اذان مستقل", "هشدار قبل از اذان حتی وقتی اذان خاموش است", "clock", trailing = Switch(kv.bool("adhan.preAlone", false)) { kv.put("adhan.preAlone", it); changed() }))
        for ((i, p) in ALL.withIndex()) {
            val mm = day.minutes[p]; val adj = kv.int("adhan.adj.${p.name}", 0); val pre = kv.int("adhan.pre.${p.name}", 0)
            val t = if (mm == null) "—" else (mm + adj).let { Fa.time((it / 60 + 24) % 24, (it % 60 + 60) % 60) }
            val items = ArrayList<Node>()
            items += ListItem(p.titleFa, "$t" + (if (pre > 0) " · هشدار ${Fa.d(pre)} دقیقه قبل" else "") + (if (adj != 0) " · تصحیح ${if (adj > 0) "+" else "−"}${Fa.d(kotlin.math.abs(adj))}" else ""), "clock",
                trailing = Switch(on(p)) { kv.put("adhan.on.${p.name}", it); changed() }, onTap = { open = if (open == i) -1 else i; refresh() })
            if (open == i) {
                items += FW.title("هشدار پیش از ${p.titleFa}")
                items += SelChips(listOf("خاموش", "۵", "۱۰", "۱۵", "۲۰", "۳۰", "۴۵", "۶۰"), listOf(0, 5, 10, 15, 20, 30, 45, 60).indexOf(pre).coerceAtLeast(0)) { kv.put("adhan.pre.${p.name}", listOf(0, 5, 10, 15, 20, 30, 45, 60)[it]); changed() }
                items += FW.title("تصحیح دستی (دقیقه)", "برای هماهنگی با اذان مسجد محل")
                items += Slider(adj.toFloat(), -10f, 10f, 1f, format = { (if (it > 0) "+" else "") + Fa.d(it.toInt()) }) { kv.put("adhan.adj.${p.name}", it.toInt()) }
                items += FW.pills(listOf("اعمال تصحیح" to { changed() }))
            }
            out += FW.card(items, gap = 6f)
        }
        val snd = kv.int("adhan.sound", 0)
        out += FW.card(FW.title("صدای اذان"),
            SelChips(listOf("صدای اعلان", "زنگ هشدار گوشی", "فایل اذان دلخواه", "فقط لرزش"), snd) { kv.put("adhan.sound", it); if (it == 2 && kv.str("adhan.file", "").isEmpty()) app.host.action("pickAdhan"); changed() },
            FW.note(when (snd) { 2 -> if (kv.str("adhan.file", "").isNotEmpty()) "اذان انتخاب شده و کامل پخش می‌شود؛ از اعلان «قطع اذان» می‌توانید متوقفش کنید." else "یک فایل صوتی اذان (MP3) از گوشی انتخاب کنید."
                1 -> "زنگ هشدار گوشی تا ۲۰ ثانیه پخش می‌شود."; 3 -> "فقط لرزش، بدون صدا."; else -> "صدای پیش‌فرض اعلان؛ از «مدیریت اعلان‌ها» قابل تغییر است." }, 1),
            FW.title("صدای اذانِ داخل برنامه", "با «فایل اذان» پخش می‌شود · تأیید شنیداری نشده"),
            SelChips(listOf("فایل خودم", "استاد حسین صبحدل", "سعید حاتم‌زاده (ماهور)"), when (kv.str("adhan.file", "")) { "asset:adhan12/sobhdel.opus" -> 1; "asset:adhan12/hatamzadeh_mahur.ogg" -> 2; else -> 0 }) {
                when (it) { 1 -> { kv.put("adhan.sound", 2); kv.put("adhan.file", "asset:adhan12/sobhdel.opus") }; 2 -> { kv.put("adhan.sound", 2); kv.put("adhan.file", "asset:adhan12/hatamzadeh_mahur.ogg") }
                    else -> { if (kv.str("adhan.file", "").startsWith("asset:")) kv.put("adhan.file", ""); app.host.action("pickAdhan") } }; changed() },
            FW.note("دو اذانِ دارای مجوز آزاد از ویکی‌انبار (CC BY-SA 4.0): اذان استاد حسین صبحدل (حدود ۷ دقیقه، از نسخه‌ی آرشیوی؛ کیفیت ضبط قدیمی) و اذان سعید حاتم‌زاده‌ی ورمزیار در دستگاه ماهور (حدود ۳ دقیقه). اذان‌های مشهور دیگر (مؤذن‌زاده، تاج و…) نسخه‌ی با مجوز انتشار نداشتند و در برنامه نیستند؛ می‌توانید فایل خودتان را انتخاب کنید.", 1),
            FW.title("بلندی صدا"), Slider(kv.int("adhan.volume", 100).toFloat(), 10f, 100f, 5f) { kv.put("adhan.volume", it.toInt()) },
            FW.pills(listOf("انتخاب فایل اذان" to { app.host.action("pickAdhan") }, "پخش آزمایشی" to { app.host.action("testAdhan") }, "قطع" to { app.host.action("stopAdhan") })))
        val disp = kv.int("adhan.display", 0)
        out += FW.card(FW.title("نمایش هنگام اذان"),
            SelChips(listOf("فقط اعلان", "تمام‌صفحه‌ی خیره‌کننده (روی قفل صفحه هم)"), disp) { kv.put("adhan.display", it); changed() },
            FW.title("طرح صفحه‌ی اذان", "متن بالا، تصویر وسط، نوار «برای قطع بکشید» پایین؛ کشیدن صفحه به بالا هم اذان را قطع می‌کند"),
            SelChips(AdhanArt.STYLES, kv.int("adhan.style", 0)) { kv.put("adhan.style", it); changed() },
            ListItem("زمان‌بندی با «هشدار ساعت» اندروید", "مطمئن‌ترین روش در سامسونگ؛ نماد زنگ در نوار وضعیت دیده می‌شود", "alarm", trailing = Switch(kv.bool("adhan.alarmClock", true)) { kv.put("adhan.alarmClock", it); changed() }),
            FW.note("نمایش تمام‌صفحه: آسمانِ متناسب با وقت (سپیده، روز، غروب، شب)، شمسه‌ی چرخان، مناره و گنبد، و دکمه‌ی قطع. در اندروید ۱۴ به بعد باید اجازه‌ی «اعلان تمام‌صفحه» را بدهید.", 1),
            FW.pills(listOf("پیش‌نمایش صبح" to { app.host.action("adhanPreview", "0") }, "پیش‌نمایش ظهر" to { app.host.action("adhanPreview", "1") }, "پیش‌نمایش مغرب" to { app.host.action("adhanPreview", "3") },
                "پیش‌نمایش شب" to { app.host.action("adhanPreview", "4") }, "اجازه‌ی تمام‌صفحه" to { app.host.action("fullScreenPerm") })))
        out += FW.card(FW.title("اطمینان از رسیدن اذان"), FW.note("برخی گوشی‌ها (از جمله سامسونگ) برنامه‌ها را برای صرفه‌جویی باتری می‌خوابانند. برای اذان دقیق، بهینه‌سازی باتری را برای این برنامه بردارید.", 1),
            FW.pills(listOf("عیب‌یابی و آزمایش اذان" to { Feat.openFeature(app, "diagnostics") }, "بهینه‌سازی باتری" to { app.host.action("battery") }, "اجازه‌ی هشدار دقیق" to { app.host.requestExactAlarm() }, "روش محاسبه" to { Feat.openFeature(app, "prayer") })))
        return out
    }
}

/** Notification & status-bar manager. */
object NotifCenterPage : FPage() {
    private var app: NojumApp? by Weak()   // review M6: weak (no Activity leak)
    private fun sw(t: String, sub: String?, icon: String, k: String, def: Boolean) = ListItem(t, sub, icon, trailing = Switch(app!!.s.kv.bool(k, def)) { app!!.s.kv.put(k, it); app!!.host.rescheduleAlerts() })
    override fun onOpen(app: NojumApp) { this.app = app }
    override fun content(app: NojumApp): List<Node> {
        this.app = app; val s = app.s
        val out = ArrayList<Node>()
        val kv = s.kv
        // v13.1.6 settings gate: these rows set the current renderer — the newer per-renderer value is cleared so this choice applies
        val newer = mapOf("notif.align" to "n12.align", "notif.size" to "n12.size", "notif.mode2" to "notif.render", "notif.bg" to "nt.bg")
        fun ch(k: String, items: List<String>, def: Int) = SelChips(items, kv.int(k, def), Theme.accent, 12.5f) { kv.put(k, it); newer[k]?.let { n -> kv.put(n, null) }; app.host.rescheduleAlerts(); refresh() }
        out += FW.card(FW.title("اعلان‌بار (اعلان دائمی تاریخ)"),
            ListItem("نمایش در نوار اعلان و صفحه‌ی قفل", null, "bell", trailing = Switch(s.ongoingNotification) { s.ongoingNotification = it; if (it) NotifHint.turnedOn(app); app.host.rescheduleAlerts() }),
            FW.title("تقویم‌های نمایش‌داده‌شده"),
            sw("شمسی", null, "calendar", "notif.cal.j", true), sw("قمری", null, "moon", "notif.cal.h", true), sw("میلادی", null, "globe", "notif.cal.g", true),
            FW.title("تقویم اصلی (عنوان اعلان)"), ch("notif.primary", listOf("شمسی", "قمری", "میلادی"), s.calPrimary),
            FW.title("عدد نوار وضعیت (آیکون بالای صفحه)"), ch("notif.iconCal", listOf("روز شمسی", "روز قمری", "روز میلادی"), s.calPrimary),
            FW.title("چینش متن"), ch("notif.align", listOf("راست‌چین", "وسط‌چین", "چپ‌چین"), 0),
            FW.title("سبک اعلان"), ch("notif.mode2", listOf("ساده‌ی سیستم", "متن واضح با چینش", "طرح گرافیکی با قلم برنامه"), 1),
            FW.title("اندازه‌ی متن"), ch("notif.size", listOf("کوچک", "معمولی", "بزرگ", "خیلی بزرگ"), 1),
            FW.title("پس‌زمینه (فقط سبک گرافیکی)"), ch("notif.bg", listOf("هم‌رنگ سیستم", "تیره", "رنگ تم", "آسمان پرستاره"), 1),
            FW.title("محتوای اعلان"),
            sw("نام روز هفته", null, "calendar", "notif.weekday", true), sw("ماه و قمر در عقرب", null, "moon", "notif.moon", true),
            sw("اذان بعدی", null, "clock", "notif.prayerLine", true), sw("ردیف اوقات شرعی امروز (حالت باز)", null, "clock", "notif.prayerRow", true),
            sw("طلوع، ظهر و غروب", null, "sun", "notif.sun", true), sw("مناسبت امروز", null, "star", "notif.occasion", true),
            sw("نزدیک‌ترین روزشمار", null, "calendar", "notif.countdown", true), sw("ساعت سیاره‌ای و سعد و نحس", null, "clock", "notif.showHour", true),
            sw("نوشته‌ی کوچک کنار نام برنامه", null, "moon", "notif.subText", false), sw("عنوان رنگی (رنگ تم)", null, "palette", "notif.titleAccent", false),
            sw("قرمز در روزهای تعطیل", null, "calendar", "notif.holidayRed", true),
            FW.pills(listOf("رنگ و قلم" to { Feat.openFeature(app, "appearance") }, "شکل عدد نوار وضعیت" to { Feat.openFeature(app, "statusicon") }, "اذان‌گو" to { Feat.openFeature(app, "adhan") })))
        out += FW.card(FW.title("هشدارها"),
            ListItem("قمر در عقرب", "پیش‌آگاهی، آغاز و پایان", "moon", trailing = Switch(s.qamarAlerts) { s.qamarAlerts = it; app.host.rescheduleAlerts() }),
            sw("پایان قمر در عقرب", null, "moon", "notif.scorpioEnd", true),
            FW.title("پیش‌آگاهی قمر در عقرب"), SelChips(listOf("خاموش", "۱۵ دقیقه", "۱ ساعت", "۳ ساعت", "۶ ساعت", "۱۲ ساعت", "۱ روز"), listOf(0, 15, 60, 180, 360, 720, 1440).indexOf(s.scorpioLeadMin).coerceAtLeast(0)) { s.scorpioLeadMin = listOf(0, 15, 60, 180, 360, 720, 1440)[it]; app.host.rescheduleAlerts(); refresh() },
            sw("آغاز ساعت زهره و مشتری", null, "star", "notif.hourSaad", false), sw("آغاز ساعت زحل و مریخ", null, "star", "notif.hourNahs", false), sw("آغاز ساعت ممتزج", null, "star", "notif.hourMixed", false))
        out += FW.card(FW.title("کانال‌های اعلان اندروید", "صدا، لرزش، اولویت و نمایش روی صفحه‌ی قفل هر کدام را جدا تنظیم کنید"),
            RowList(listOf(RowList.Row4("تاریخ امروز", "today"), RowList.Row4("اذان و اوقات شرعی", "prayer"), RowList.Row4("اذان بی‌صدا / صدای اختصاصی", "prayer_silent"), RowList.Row4("قمر در عقرب", "qamar"), RowList.Row4("ساعات سعد و نحس", "hours"), RowList.Row4("رویدادها و روزشمار", "events")), 54f) { i ->
                app.host.action("channel", listOf("today", "prayer", "prayer_silent", "qamar", "hours", "events")[i]) },
            FW.pills(listOf("همه‌ی اعلان‌های برنامه" to { app.host.action("notifSettings") }, "بهینه‌سازی باتری" to { app.host.action("battery") })))
        out += FW.card(FW.title("مصرف باتری"), FW.note("برنامه هیچ سرویس همیشه‌روشنی ندارد: اعلان و ویجت‌ها فقط در لحظه‌های لازم (نیمه‌شب، آغاز ساعت سیاره‌ای، اذان) با هشدار سیستمی به‌روز می‌شوند. برای کمترین مصرف، ساعات سعد و نحس را از اعلان بردارید و کیفیت سه‌بعدی را «متوسط» بگذارید.", 1))
        return out
    }
}

/** Appearance extras: date badge shape, glass/blur strength, earth labels, launcher icon, widget look. */
object AppearancePage : FPage() {
    private var app: NojumApp? by Weak()   // review M6: weak (no Activity leak)
    private var lastPush = 0L
    val SHAPES = listOf("دایره‌ی توپر", "دایره‌ی توخالی", "مربع", "مربع گرد", "شش‌ضلعی", "ستاره‌ی هشت‌پر (شمسه)", "قطره", "بدون قاب")
    override fun onOpen(app: NojumApp) { this.app = app }
    override fun content(app: NojumApp): List<Node> {
        this.app = app; val kv = app.s.kv
        val out = ArrayList<Node>()
        val shape = kv.int("ui.badge", 7)
        out += FW.card(FW.title("شکل عدد تاریخ", "در بالای صفحه‌ی امروز و تقویم"),
            Custom(86f) { g, w, h -> for (i in SHAPES.indices) { val cx = w - 26f - i * ((w - 52f) / 7f); DateBadge.draw(g, cx, 34f, 22f, i, Theme.accent, "۲۵"); if (i == shape) g.circle(cx, 72f, 3f, Theme.accent) } }.also { n -> n.onTapAt = { x, _ -> val i = ((n.w - 26f - x) / ((n.w - 52f) / 7f) + .5f).toInt().coerceIn(0, 7); kv.put("ui.badge", i); app.rebuild(); refresh() } },
            SelChips(SHAPES, shape) { kv.put("ui.badge", it); app.rebuild(); refresh() })
        out += FW.card(FW.title("شیشه‌ای و مات (Liquid Glass)"),
            FW.title("شدت شیشه‌ای کارت‌ها"), Slider(kv.float("ui.glass", 1f), 0f, 2f, .1f, format = { FT.num(it.toDouble(), 1) }) { kv.put("ui.glass", it); GlassCard.strength = it; Ui.frame() },
            FW.title("مات‌شدگی پس‌زمینه"), Slider(kv.float("ui.blur", .2f), 0f, 1f, .05f) { kv.put("ui.blur", it); GlassCard.frost = it; Ui.frame() },
            FW.note("نمای شیشه‌ای با لایه‌های نور، لبه‌ی درخشان و مات‌شدگی شبیه‌سازی می‌شود و روی همه‌ی گوشی‌ها (حتی بدون تاری سیستمی) کار می‌کند.", 1))
        // v6 fix: a per-widget override (saved by the widget's own config screen) used to win over these global values, so
        // changes here seemed to do nothing. Changing a value here now clears that key's overrides on every widget.
        fun glob(k: String, v: Any) { kv.put(k, v); val suf = "." + k.removePrefix("widget."); for (key in kv.keys()) if (key.startsWith("wcfg.") && key.endsWith(suf)) kv.put(key, null) }
        fun push() { val n = System.currentTimeMillis(); if (n - lastPush > 350) { lastPush = n; app.host.action("widgets") } }
        fun wch(k: String, items: List<String>, def: Int) = SelChips(items, kv.int(k, def), Theme.accent, 12.5f) { glob(k, it); app.host.action("widgets"); refresh() }
        fun wsw(t: String, k: String, def: Boolean) = ListItem(t, null, "calendar", trailing = Switch(kv.bool(k, def)) { glob(k, it); app.host.action("widgets") })
        out += FW.card(FW.title("ویجت‌ها", "روی همه‌ی ویجت‌ها اعمال می‌شود"),
            FW.title("چینش متن"), wch("widget.align", listOf("راست‌چین", "وسط‌چین", "چپ‌چین"), 0),
            FW.title("اندازه‌ی متن"), wch("widget.tsize", listOf("کوچک", "معمولی", "بزرگ", "خیلی بزرگ"), 1),
            FW.title("تقویم اصلی (عدد بزرگ)"), wch("widget.cal", listOf("شمسی", "قمری", "میلادی"), app.s.calPrimary),
            wsw("نمایش شمسی", "widget.cal.j", true), wsw("نمایش قمری", "widget.cal.h", true), wsw("نمایش میلادی", "widget.cal.g", true), wsw("تصویر ماه در ویجت تاریخ", "widget.moon", true),
            FW.title("جزئیات"), wch("widget.detail", listOf("کم", "معمولی", "زیاد"), 1),
            FW.title("رنگ تأکید"), wch("widget.tint", listOf("رنگ تم", "طلایی", "فیروزه‌ای", "صورتی", "سفید"), 0),
            FW.title("شفافیت پس‌زمینه"), Slider(kv.int("widget.alpha", 92).toFloat(), 0f, 100f, 5f, format = { Fa.d(it.toInt()) + "٪" }) { glob("widget.alpha", it.toInt()); push() },
            FW.title("گردی گوشه‌ها"), Slider(kv.int("widget.radius", 28).toFloat(), 0f, 40f, 2f, format = { Fa.d(it.toInt()) }) { glob("widget.radius", it.toInt()); push() },
            FW.title("سبک"), wch("widget.glass", listOf("ساده", "شیشه‌ای", "شیشه‌ای درخشان", "بدون پس‌زمینه"), 1),
            FW.note("ویجت‌ها در اندازه‌ی واقعی صفحه رسم می‌شوند تا متن تیز بماند. برای تنظیم جدا برای هر ویجت، ویجت را نگه دارید و «تنظیمات ویجت» را بزنید.", 1),
            FW.pills(listOf("اعمال روی ویجت‌ها" to { app.host.action("widgets"); app.toast("ویجت‌ها به‌روز شدند") }, "حذف تنظیمات جداگانه‌ی ویجت‌ها" to { for (key in kv.keys()) if (key.startsWith("wcfg.")) kv.put(key, null); app.host.action("widgets"); app.toast("همه‌ی ویجت‌ها از این تنظیمات پیروی می‌کنند") })))
        fun hsw(t: String, k: String, def: Boolean) = ListItem(t, null, "eye", trailing = Switch(kv.bool(k, def)) { kv.put(k, it); Ui.frame() })
        out += FW.card(FW.title("صفحه‌ی اول", "آسمان زنده و انیمیشن‌ها"),
            hsw("خطوط و نام صورت‌های فلکی در آسمان زنده", "home.sky.lines", true), hsw("ابرهای متحرک", "home.sky.clouds", true), hsw("شهاب‌ها", "home.sky.meteor", true),
            FW.title("شدت انیمیشن‌ها"), Slider(app.s.animIntensity, 0f, 2f, .1f, format = { FT.num(it.toDouble(), 1) }) { app.s.animIntensity = it; Theme.animIntensity = it; Ui.frame() },
            FW.note("ترتیب و نمایش کارت‌های صفحه‌ی اول از «تنظیمات › صفحه‌ی امروز» تغییر می‌کند.", 1))
        out += FW.card(FW.title("آیکون برنامه"), SelChips(listOf("هماهنگ با حالت روشن/تیره‌ی گوشی", "پویا: روز و شب", "همیشه روشن", "عدد روز امروز (پویا)"), kv.int("icon.mode", 0)) { kv.put("icon.mode", it); app.host.action("iconMode"); app.host.rescheduleAlerts(); refresh() },
            SelChips(listOf("روز شمسی", "روز قمری", "روز میلادی"), kv.int("icon.dayCal", 0), Theme.accent2) { kv.put("icon.dayCal", it); app.host.action("iconMode") },
            SelChips(listOf("کلاسیک", "اسطرلاب شب، ارقام فارسی", "اسطرلاب روز، ارقام فارسی", "اسطرلاب شب، ارقام لاتین"), kv.int("icon.dayStyle", 0), Theme.accent2) { kv.put("icon.dayStyle", it); app.host.action("iconMode"); refresh() },
            FW.note("سبک آیکون عدد روز. در اندروید ۱۳ به بالا با روشن کردن «آیکون‌های تم‌دار» در تنظیمات صفحه‌ی اصلی، رنگ آیکون از رنگ‌های والپیپر (رنگ پویا) گرفته می‌شود."),
            FW.note("حالت «عدد روز» آیکون برنامه را هر نیمه‌شب با عدد امروز (۱ تا ۳۱) عوض می‌کند. در حالت پویا آیکون هنگام طلوع و غروب خورشید عوض می‌شود. برخی لانچرها چند ثانیه طول می‌کشد تا آیکون تازه را نشان دهند.", 1))
        out += FW.card(ListItem("نام کشورها روی کره‌ی زمین", "نقشه‌ی فارسی روی زمین سه‌بعدی", "globe", trailing = Switch(kv.bool("earth.labels", true)) { kv.put("earth.labels", it); ir.nojum.calendar.gfx.data.EarthTex.labels = it }))
        return out
    }
}

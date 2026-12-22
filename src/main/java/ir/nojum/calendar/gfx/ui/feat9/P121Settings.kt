package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.astro.*
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*

/**
 * v12.1 global settings (G120 G029 G140 G141 G214 G278 G279 G287 G288 G261–G274 #110 #122 #124 #126 #131 #132).
 * Keys are read by: V121 (trad.show, refr.*, sky.bortle), MainActivity (ui.nightRed, ui.hiContrast, ui.startPage),
 * app/AstroAlerts + Alerts (astro.n.*), Theme (ui.hiContrast, ui.density, ui.align), MonthGrid Holi (kw.*), FInput (input.system),
 * Notif13A (notif.tmrw). review 1-H1: every row here is read by the app.
 */
object Settings121 : P121() {
    val START = listOf("" to "پیش‌فرض (خانه)", "v121-today" to "امروز نجومی", "v121-events" to "تقویم رویدادهای نجومی", "planetarium" to "افلاک‌نما", "prayer" to "اوقات شرعی", "v121-occextra" to "مناسبت‌های تکمیلی")
    val ALERTS = listOf("phase" to "ماه نو، بدر و تغییر فاز", "apsis" to "حضیض و اوج ماه", "node" to "عبور ماه از گره‌ها", "mansion" to "تغییر منزل ماه (سنتی)", "conj" to "مقارنه‌ی ماه با زهره و مشتری و مقارنه‌ی سیارات",
        "season" to "اعتدال و انقلاب", "meteor" to "اوج بارش‌های شهابی", "eclipse" to "گرفت‌ها", "sun" to "طلوع و غروب خورشید", "elong" to "بیشترین کشیدگی عطارد و زهره", "rare" to "رویدادهای نادر (رصدبان)")
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val kv = V121.s()
        fun sw(key: String, def: Boolean, t: String, sub: String, icon: String = "sensor", after: () -> Unit = {}) = GlassCard(ListItem(t, sub, icon, Theme.accent, trailing = Switch(kv.bool(key, def)) { kv.put(key, it); after(); app.liveApply(); refresh() }), pad = 6f)   // v13.1.2: every switch applies at once (theme tokens, all screens)
        out += FW.hero("تنظیمات ۱۲.۱", "احکام سنتی، نمایش، محاسبه، اعلان‌های نجومی", "sensor", Theme.accent)
        out += FW.title("محتوا")
        out += sw("trad.show", true, "نمایش احکام سنتی", "خاموش: سعد و نحس، احکام منازل، قمر در عقرب سنتی و برچسب‌های اختیارات در صفحه‌های ۱۲.۱، تقویم رویدادها و فیلتر تقویم پنهان می‌شوند", "star") { app.host.action("settingsChanged") }
        out += FW.title("نمایش")
        out += sw("ui.nightRed", false, "حالت شب قرمز (رصد)", "همه‌ی برنامه با فیلتر قرمز تا چشم به تاریکی عادت کرده بماند", "eye") { app.host.action("nightFilter") }
        out += sw("ui.hiContrast", false, "کنتراست بالا", "متن‌های کم‌رنگ هم‌رنگ متن اصلی و خط‌های جداکننده پررنگ‌تر", "eye") { app.host.action("settingsChanged") }
        out += FW.card(FW.title("صفحه‌ی شروع", "هنگام باز کردن برنامه"), SelChips(START.map { it.second }, START.indexOfFirst { it.first == kv.str("ui.startPage", "") }.coerceAtLeast(0)) { kv.put("ui.startPage", START[it].first); refresh() })
        out += FW.card(FW.title("فشردگی (#۱۲۲)", "اندازه‌ی فاصله‌ها، گوشه‌ها و کارت‌ها"), SelChips(listOf("فشرده", "معمولی", "بزرگ"), kv.int("ui.density", 1)) { kv.put("ui.density", it); app.host.action("settingsChanged"); refresh() })
        out += FW.card(FW.title("حرکت و انیمیشن (#۱۲۴)", "در حالت صرفه‌جویی باتری و «حذف انیمیشن» سیستم همیشه کم/خاموش"), SelChips(listOf("کامل", "کم", "خاموش"), kv.int("ui.motion", 0)) { kv.put("ui.motion", it); kv.put("theme.anim", listOf(1f, .4f, 0f)[it]); app.host.action("settingsChanged"); refresh() })
        out += FW.card(FW.title("کیبورد جست‌وجو (#۱۳۱)", ""), SelChips(listOf("کیبورد گوشی", "کیبورد داخلی برنامه"), if (kv.bool("input.system", true)) 0 else 1) { kv.put("input.system", it == 0); refresh() })   // review 1-H1: the key FInput reads
        out += FW.title("محاسبه")
        out += FW.card(FW.title("شکست نور جو", "در ارتفاع‌ها، طلوع و غروب صفحه‌های ۱۲.۱"), SelChips(listOf("بدون شکست (هندسی)", "استاندارد ۱۰۱۰ هکتوپاسکال و ۱۰ درجه", "سفارشی"), kv.int("refr.model", 1)) { kv.put("refr.model", it); refresh() },
            *(if (kv.int("refr.model", 1) == 2) arrayOf<Node>(Slider(kv.float("refr.p", 1010f), 600f, 1050f, 5f, format = { Fa.d(it.toInt()) + " هکتوپاسکال" }) { kv.put("refr.p", it) },
                Slider(kv.float("refr.t", 10f), -30f, 45f, 1f, format = { Fa.d(it.toInt()) + "°C" }) { kv.put("refr.t", it) }) else emptyArray()),
            V121.tag(V121.Kind.COMPUTED, "Saemundsson/Bennett با ضریب (P/1010)(283/(273+T))", "Meeus فصل ۱۶"))
        out += FW.card(FW.title("اعلان‌های نجومی", "هر دسته جدا؛ زمان پیش از رویداد"),
            *ALERTS.map { (k, t) -> ListItem(t, null, "bell", Theme.accent, trailing = Switch(kv.bool("astro.n.$k", k == "phase" || k == "eclipse" || k == "rare")) { kv.put("astro.n.$k", it); app.host.action("astroAlerts"); refresh() }) as Node }.toTypedArray(),
            SelChips(listOf("همان لحظه", "۱۰ دقیقه پیش", "۱ ساعت پیش", "۱ روز پیش"), listOf(0, 10, 60, 1440).indexOf(kv.int("astro.n.lead", 10)).coerceAtLeast(0)) { kv.put("astro.n.lead", listOf(0, 10, 60, 1440)[it]); app.host.action("astroAlerts"); refresh() },
            FW.note("رویدادهای ۳۰ روز آینده برای افق شما محاسبه می‌شود و نزدیک‌ترینِ روشن، بدون بیدار کردن گوشی برای کارهای دیگر، اعلان می‌شود؛ پس از هر اعلان و راه‌اندازی دوباره‌ی گوشی برنامه‌ریزی تازه می‌شود.", 1))
        out += FW.title("اوقات شرعی")
        // review 1-H1: these rows drive the real notification switch-over (notif.tmrw: 0 off · 1 shar'i midnight · 2 after Isha · 3 after Maghrib)
        out += GlassCard(ListItem("نمایش اوقات فردا در اعلان (#۱۳۲)", "ردیف اوقات در اعلان با برچسب «اوقات شرعیِ فردا»", "clock", Theme.accent, trailing = Switch(kv.int("notif.tmrw", 1) != 0) { kv.put("notif.tmrw", if (it) 1 else 0); app.host.action("settingsChanged"); refresh() }), pad = 6f)
        if (kv.int("notif.tmrw", 1) != 0) out += FW.card(FW.title("زمان جابه‌جایی به فردا", ""), SelChips(listOf("نیمه‌شب شرعی", "پس از عشا", "پس از مغرب"), when (kv.int("notif.tmrw", 1)) { 2 -> 1; 3 -> 2; else -> 0 }) { kv.put("notif.tmrw", listOf(1, 2, 3)[it]); app.host.action("settingsChanged"); refresh() })
        out += FW.title("رنگ واژه‌ها در مناسبت‌ها (#۱۱۰)")
        out += sw("kw.on", true, "رنگ‌گذاری واژه‌های کلیدی", "مثلاً «شهادت» و «وفات» قرمز، «ولادت» و «عید» سبز", "palette") { app.host.action("settingsChanged") }
        out += FW.card(FW.note("فهرست: " + KwColors.list(kv).joinToString("، ") { "${it.first} → ${if (it.second == 0) "قرمز" else if (it.second == 1) "سبز" else "آبی"}" }, 1),
            Button("افزودن واژه (قرمز)", "plus", false) { FInput.edit(app, "واژه (قرمز)", "", FInput.FA) { w -> if (w.isNotBlank()) { KwColors.add(kv, w.trim(), 0); refresh() } } },
            Button("افزودن واژه (سبز)", "plus", false) { FInput.edit(app, "واژه (سبز)", "", FInput.FA) { w -> if (w.isNotBlank()) { KwColors.add(kv, w.trim(), 1); refresh() } } },
            Button("بازگرداندن فهرست پیش‌فرض", "back", false) { kv.put("kw.list", null); refresh() })
        out += FW.title("جهت متن (#۱۲۶)")
        out += FW.card(SelChips(listOf("خودکار (فارسی راست، لاتین چپ)", "راست‌چین", "وسط‌چین", "چپ‌چین"), kv.int("ui.align", 0)) { kv.put("ui.align", it); app.host.action("settingsChanged"); refresh() },
            FW.note("اعداد، تاریخ‌ها و ساعت‌ها همیشه با جداسازی جهت (LRI…PDI) نمایش داده می‌شوند."))
        out += FW.title("حریم خصوصی (R28)")
        // review 1-M5: the statement matches what the app sends (weather 2 decimals, observing 2–3 decimals) and the hourly background
        // weather job (app/Jobs, «wx.bg») can be switched off right here
        out += sw("wx.bg", true, "به‌روزرسانی آب‌وهوا در پس‌زمینه", "پس از نخستین باز کردن آب‌وهوا، هر حدود یک ساعت (فقط با اینترنت و باتری کافی) برای ویجت و صفحه‌ی خانه", "cloud") { app.host.action("settingsChanged") }
        out += FW.textCard("داده‌های شما", listOf("مکان فقط روی گوشی برای محاسبه‌ی طلوع، اوقات و آسمان به کار می‌رود. وقتی صفحه‌ی آنلاین (آب‌وهوا، کیفیت رصد، TLE، NOAA) را باز می‌کنید، مختصات گردشده (۲ تا ۳ رقم اعشار، حدود ۱ کیلومتر) برای آن سرویس فرستاده می‌شود؛ اگر «به‌روزرسانی آب‌وهوا در پس‌زمینه» روشن باشد، همین مختصات گردشده حدود هر ساعت یک بار به Open-Meteo هم فرستاده می‌شود. همه‌ی منابع آنلاین HTTPS هستند. دفترچه‌ی رصد، گزارش هلال و تنظیمات فقط روی همین گوشی است و از «پشتیبان» قابل حذف و خروجی است."), badge = false)
        return out
    }
}

/** #110 keyword → colour list used by calendar occasion texts and notifications. 0 = red, 1 = green, 2 = blue. */
object KwColors {
    val DEF = listOf("شهادت" to 0, "وفات" to 0, "رحلت" to 0, "عاشورا" to 0, "تاسوعا" to 0, "درگذشت" to 0, "ولادت" to 1, "میلاد" to 1, "عید" to 1, "جشن" to 1, "مبعث" to 1, "غدیر" to 1)
    fun list(kv: KV): List<Pair<String, Int>> { val s = kv.str("kw.list", ""); if (s.isEmpty()) return DEF
        return s.split('\n').mapNotNull { l -> val i = l.lastIndexOf('|'); if (i <= 0) null else l.substring(0, i) to (l.substring(i + 1).toIntOrNull() ?: 0) } }
    fun add(kv: KV, w: String, c: Int) { val l = list(kv).filter { it.first != w } + (w to c); kv.put("kw.list", l.joinToString("\n") { "${it.first}|${it.second}" }) }
    /** Colour for [text] or null (first keyword found wins; red keywords are checked first). */
    fun colorFor(kv: KV, text: String): Int? { if (!kv.bool("kw.on", true)) return null
        val l = list(kv).sortedBy { it.second }; val hit = l.firstOrNull { text.contains(it.first) } ?: return null
        return when (hit.second) { 0 -> Theme.RED; 1 -> Theme.GREEN; else -> if (Theme.isLight) 0xFF1E6FD9.toInt() else 0xFF7FB2FF.toInt() } }
}

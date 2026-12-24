package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.gfx.data.Body
import ir.nojum.calendar.gfx.data.Providers
import ir.nojum.calendar.gfx.data.TodayInfo
import kotlin.math.*

/** Big screen title with subtitle (RTL). */
class Header(val title: String, val sub: String, val trailingIcon: String? = null, private val trailingText0: String? = null, val liveTrailing: (() -> String)? = null, val onTrailing: (() -> Unit)? = null) : Node(), FullSpan {
    // responsive pass: measured from the type scale; the subtitle sits on the title's row when both fit (owner: no stacking),
    // else it wraps under it — never runs off screen
    private var one = false; private var sl: List<String> = emptyList()
    private fun tlh() = Theme.ts(M3.T.HEADLINE_M) * 1.3f
    private fun slh() = Theme.ts(M3.T.BODY_M) * 1.45f
    override fun measure(width: Float): Float { w = width; val g = Measure.g
        val tw = g?.textWidth(title, M3.T.HEADLINE_M, 3) ?: 120f
        one = trailingText0 == null && g != null && sub.isNotEmpty() && tw + 16f + g.textWidth(sub, M3.T.BODY_M, 0) <= w - 4f
        sl = if (one || sub.isEmpty()) emptyList() else g?.wrap(sub, w - 4f, M3.T.BODY_M, 0) ?: listOf(sub)
        h = Rs.sp(10f) + maxOf(tlh(), if (trailingText0 != null) 40f else 0f) + sl.size * slh() + Rs.sp(10f); return h }
    override fun draw(g: G2) {
        val trailingText = if (trailingText0 != null) (liveTrailing?.invoke() ?: trailingText0) else null
        val m = M3.c; val ty = Rs.sp(10f) + maxOf(tlh(), if (trailingText != null) 40f else 0f) / 2
        g.exact { e -> e.textFit(title, w, ty, w * .64f, M3.T.HEADLINE_M, m.onSurface, 1, 3)
            if (one) e.text(sub, w - e.textWidth(title, M3.T.HEADLINE_M, 3) - 16f, ty + 2f, M3.T.BODY_M, Theme.TEXT3, 1, 0)
            if (trailingText != null) { val tw = minOf(w * .36f, e.textWidth(trailingText, M3.T.LABEL_L, 3) + 44f)
                e.rrect(0f, ty - 20f, tw, 40f, 20f, m.surfaceContainerHigh); Icons.draw(e, trailingIcon ?: "pin", tw - 20f, ty, 18f, m.onSurfaceVariant, 1.6f)
                e.textFit(trailingText, tw - 34f, ty, tw - 42f, M3.T.LABEL_L, m.onSurface, 1, 3) }
            var y = ty + tlh() / 2 + slh() / 2; for (l in sl) { e.text(l, w, y, M3.T.BODY_M, Theme.TEXT3, 1, 0); y += slh() } }
    }
    override fun onTouch(e: TouchEvent): Boolean { if (onTrailing != null && e.x < 160f) { if (e.type == Ev.UP) onTrailing.invoke(); return true }; return false }
}

/** Opens feature [id] when the feature agent has registered it, else shows [fallback] as a toast. */
/** #65: the occasion whose description page («توضیحات») is opened next (read by feat9.OccDescPage). */
object OccDescReq { @JvmField var id = -1; @JvmField var title = "" }

fun openOr(app: NojumApp, id: String, fallback: String) { if (app.hasFeature(id)) app.openFeature(id) else app.toast(fallback) }

fun minToFa(m: Int) = if (m < 0) "—" else Fa.time((m / 60) % 24, m % 60)

// minimal pass: the old astral home (TodayScreen), the old calendar tab (CalendarScreen) and the old astronomy tab (AstroScreen)
// were unreachable since v13 (the M3 tabs replaced them) and are deleted with the old styles.

object ToolsScreen {
    class Tool(val id: String, val icon: String, val title: String, val sub: String)
    val groups = listOf(
        "تقویم‌ها" to listOf(Tool("hub-calendars", "globe", "تقویم‌های جهان و کهن", "۱۷ گاه‌شماری · جهان · کهن"), Tool("occasions6", "star", "تقویم‌های مناسبت", "۲۳ دسته · شخصی · گوگل"),
            Tool("convert-date", "convert", "تبدیل تاریخ", "شمسی · قمری · میلادی"), Tool("events", "bell", "مناسبت‌ها", "با روزشمار"), Tool("nowruz", "sun", "تحویل سال و فصل‌ها", "هر سال، هر کشور"),
            Tool("world-events", "globe", "تعطیلات جهان", "۲۴۸ کشور"), Tool("iran-history", "book", "تقویم تاریخ ایران", "دفاع مقدس، سلسله‌ها"), Tool("histmap", "globe", "نقشه‌ی تاریخی", "مرزها از ۳۴۰۰ پ.م تا امروز"), Tool("hub-datefmt", "font", "قالب تاریخ و ساعت", "تقویم‌ها، اعلان، ویجت")),
        "زمان و شمارش" to listOf(Tool("countdown", "calendar", "روزشمار و تولد", "با یادآور"), Tool("hub-datecalc", "calendar", "سن و فاصله‌ی تاریخ", "سن دقیق، سه تاریخ، سن قانونی"),
            Tool("remaining", "clock", "مانده‌ی زمان", "حلقه، باتری، ساعت شنی"), Tool("worldclock", "globe", "ساعت جهانی", "اختلاف ساعت"),
            Tool("clocks6", "clock", "گالری ساعت‌ها", "۲۴ مدل عقربه‌ای و دیجیتال"), Tool("aod", "eye", "همیشه‌روشن (AOD)", "ساعت و تاریخ روی قفل")),
        "سعد و نحس (تقویم سنتی، با منبع)" to listOf(Tool("hourwheel", "clock", "چرخ ۲۴ ساعت کواکب", "هر تاریخ، حتی گذشته"), Tool("qamar6", "moon", "قمر در عقرب (گرافیکی)", "استوایی، نجومی، صورت فلکی"), Tool("hours", "clock", "ساعات کواکب", "امروز"),
            Tool("scorpio", "moon", "قمر در عقرب (فهرست)", "۱۲ ماه آینده"), Tool("mansions6", "moon", "منازل ماه", "۲۸ منزل با زمان ورود"),
            Tool("dignities", "star", "شرف، وبال و حدود", "جدول‌های بطلمیوس"), Tool("natal6", "planet", "زایچه (محاسبه)", "طالع، خانه‌ها، نظرها")),
        "آسمان و نجوم" to listOf(Tool("hub-121", "planet", "نجوم علمی و ابزارهای ۱۲.۱", "۲۶ صفحه‌ی تازه · روش و منبع هر عدد"), Tool("saad122", "book", "سعد و نحس (با منبع)", "مکارم، بحار، کافی، المیزان"), Tool("planetarium", "eye", "افلاک‌نما", "آسمان واقعی همین لحظه"), Tool("skyday", "sun", "گرگ‌ومیش و نور روز", "ساعت طلایی و آبی، گرفت"), Tool("sunscene", "sun", "طلوع و غروب زنده", "افق متحرک"), Tool("sunmoon-charts", "sun", "نمودارهای خورشید و ماه", "مسیر فصلی، سایه، ارتفاع ماه"), Tool("telescope-calc", "eye", "ماشین‌حساب تلسکوپ", "بزرگ‌نمایی، تفکیک، قرص ایری"), Tool("planet-compare", "planet", "مقایسه‌ی سیارات", "اندازه، سرعت، حلقه‌ی رجعی"), Tool("sun-earth-year", "sun", "خورشید و زمین در یک سال", "ورود به برج‌ها، طول روز، آنالما، حضیض زمین"), Tool("moon-planets-year", "planet", "ماه و سیارات در یک سال", "حضیض و اوج ماه، کشیدگی، قدر و قطر سیارات"), Tool("moon-occult", "moon", "اختفا و اجتماع ماه", "پوشاندن ستاره و سیاره، بیشترین ارتفاع ماه"), Tool("transits-mv", "sun", "گذر عطارد و زهره", "عبور از روی قرص خورشید"), Tool("planet-motion", "planet", "سرعت و مقابله‌ی سیارات", "رجعت، مقابله با خورشید"), Tool("night-altaz", "star", "اجرام در شب", "ارتفاع و سمت از غروب تا طلوع"), Tool("year-compare", "calendar", "مقایسه‌ی دو سال", "تحویل، طول فصل‌ها، ماه‌های قمری"),
            Tool("moonring", "moon", "ماه و منازل", "حلقه‌ی ۲۸ منزل"), Tool("sky", "eye", "آسمان شب", "سیارات و رجعت"), Tool("stars", "star", "ستارگان", "۸۸ صورت فلکی"), Tool("eclipses", "sun", "گرفتگی‌ها", "۱۹۰۰ تا ۲۱۰۰"),
            Tool("astrolabe", "compass", "اسطرلاب", "ساعت نجومی"), Tool("aurora", "star", "دنباله‌دار و شهاب", "بارش‌های سالانه"), Tool("glossary", "abjad", "واژه‌نامه", "معنی اصطلاحات")),
        "مذهبی" to listOf(Tool("prayer", "clock", "اوقات شرعی", "هر شهر و روستا"), Tool("prayer2", "clock", "اوقات دو شهر", "کنار هم"), Tool("shari-exact", "moon", "اوقات شرعی دقیق", "نیمه‌شب، زوال، روزه، نماز آیات"), Tool("prayerset", "clock", "روش اوقات", "عصر، عشاء، مختصات"),
            Tool("adhan", "bell", "اذان‌گو", "اذان و پیش از اذان"), Tool("quran", "book", "قرآن کریم", "اعراب رنگی و ترجمه"), Tool("qibla", "qibla", "قبله‌نما", "با قطب‌نمای گوشی"), Tool("tasbih", "star", "ذکر شمار", "صلوات خاصه"),
            Tool("shia", "moon", "تقویم شیعه", "مناسبت‌های مذهبی"), Tool("muharram", "moon", "روزشمار محرم و صفر", "روز به روز"), Tool("hijri-months", "moon", "ورود ماه‌های قمری", "رمضان، قدر، عیدها"),
            Tool("islamcalc", "abjad", "محاسبات شرعی", "تکلیف، مهریه، خمس"), Tool("mafatih", "book", "مفاتیح الجنان", "باب اول، متن کامل"), Tool("shrines", "compass", "حرم‌ها و زیارتگاه‌ها", "جهت و فاصله"), Tool("occwiki", "book", "دانشنامه‌ی مناسبت‌ها", "ویکی‌پدیای فارسی")),
        "زندگی و کار" to listOf(Tool("accounting", "convert", "حسابداری", "درآمد، هزینه، گزارش"), Tool("installments", "calendar", "اقساط", "سررسید و یادآور"), Tool("shifts", "clock", "شیفت کاری", "چرخه‌ی صبح، عصر، شب"),
            Tool("timetable", "book", "برنامه‌ی کلاسی", "جدول هفتگی"), Tool("notes", "book", "یادداشت‌ها", "نوت‌برداری"), Tool("bmi", "sensor", "شاخص توده‌ی بدن", "قد، وزن و محدوده‌ی سالم")),
        "ابزار و آنلاین" to listOf(Tool("compass6", "compass", "قطب‌نما و تراز", "پیشرفته با حباب"), Tool("weather", "sun", "آب‌وهوا", "انیمیشنی"), Tool("online", "globe", "اخبار و ارز", "RSS و ریال/تومان"),
            Tool("units", "convert", "تبدیل واحد و بازار", "طلا، سکه، ۶۳ مبدل"), Tool("distance", "pin", "فاصله‌ها", "شهرها، ماه، سیارات"), Tool("sea", "globe", "فاصله تا دریا و رود", "دریا، دریاچه، رود، مرز"), Tool("places", "pin", "مکان‌ها", "شهرها و روستاها")))
    val tools get() = groups.flatMap { it.second }
    /** v9 groups prepended in the clean layout (astrology suite, calendars hub, classic sections). */
    /** v9/v12 groups prepended in the minimal layout. v12: every tile opens a real page (audited by the JVM «audit» check);
     *  the v9 astrology tiles that had no page behind them were removed, the real ones re-pointed. */
    val v9Groups = listOf(
        "مرکز" to listOf(Tool("astrohub", "planet", "رصدخانه‌ی سه‌بعدی", "منظومه، ماه، زمین"), Tool("todo", "list", "کارها و چک‌لیست", "با سررسید و یادآور"),
            Tool("diagnostics", "battery", "عیب‌یابی هشدارها", "مجوزها و آزمایش اذان"), Tool("notifs", "bell", "اعلان‌ها", "هر نوع جدا، پیش‌نمایش زنده"), Tool("statusbar", "bell", "نوار وضعیت", "عدد روزها در نوار بالا"), Tool("salawat", "star", "صلوات خاصه امام رضا", "یادآور روزانه"),
            Tool("datetpl", "calendar", "قالب تاریخ و ساعت", "اعلان، نوار وضعیت، ویجت"), Tool("seconds", "clock", "نمایش ثانیه", "برنامه، اعلان، ویجت"), Tool("countries", "globe", "کشورها", "پرچم، پایتخت، ارز، زبان"),
            Tool("glossary", "abjad", "اصطلاحات ساده", "حوت ← برج ماهی"), Tool("appearance", "palette", "ظاهر و ویجت‌ها", "رنگ، ویجت، نماد"), Tool("credits", "book", "منابع و مجوزها", "داده‌های آفلاین"), Tool("share-studio", "share", "اشتراک و خروجی", "تصویر روز، PDF، عکس‌نوشته، تقویم گوشی")))
    fun build(app: NojumApp): MutableList<Node> {
        val out = ArrayList<Node>()
        return buildClean(app)
    }
    // ---------------------------------------------------------------- v13.1 information architecture (real-phone review)
    /** One Tools entry: a single page, or a MERGED page whose related pages become tabs. Every original page id still opens
     *  directly (deep links, widgets, search); only the duplicate entry points are gone. */
    class Entry(val id: String, val icon: String, val title: String, val sub: String, val tabs: List<String> = emptyList())
    val TOOLS13: List<Pair<String, List<Entry>>> = listOf(
        "تقویم و تاریخ" to listOf(
            Entry("m-calendars", "globe", "تقویم‌های جهان و کهن", "همه‌ی تقویم‌ها، کنار هم، جهان، کهن", listOf("calviews", "sidebyside", "world-cal", "ancient")),
            Entry("m-dates", "convert", "تبدیل و محاسبه‌ی تاریخ", "تبدیل، سن دقیق، اختلاف سه تاریخ، سن‌های قانونی، بارداری", listOf("convert-date", "callab", "diff3", "agecalc", "v121-conception")),
            Entry("m-occasions", "star", "مناسبت‌ها", "روزشمار مناسبت‌ها، تکمیلی، دانشنامه، تعطیلات جهان", listOf("events", "v121-occextra", "occwiki", "world-events")),
            Entry("m-time", "clock", "روزشمار و زمان", "روزشمار و تولد، مانده‌ی زمان، ساعت جهانی، مقیاس‌های زمان", listOf("countdown", "remaining", "worldclock", "v121-time")),
            Entry("m-year", "sun", "سال و فصل‌ها", "تحویل سال، خورشید و زمین، ماه و سیارات، مقایسه‌ی دو سال", listOf("nowruz", "sun-earth-year", "moon-planets-year", "year-compare")),
            Entry("m-history", "book", "تاریخ و کشورها", "تقویم تاریخ ایران، نقشه‌ی تاریخی، کشورها", listOf("iran-history", "histmap", "countries"))),
        "اوقات شرعی و مذهبی" to listOf(
            Entry("m-prayer", "mosque", "اوقات شرعی", "امروز، دو شهر، اوقات دقیق", listOf("prayer", "prayer2", "shari-exact")),
            Entry("m-qibla", "compass", "قبله و جهت‌ها", "قبله‌نما، قطب‌نما و تراز، حرم‌ها", listOf("qibla", "compass6", "shrines")),
            Entry("m-quran", "book", "قرآن، دعا و ذکر", "قرآن کریم، مفاتیح، ذکر شمار، صلوات خاصه", listOf("quran", "mafatih", "tasbih", "salawat")),
            Entry("m-religcal", "moon", "تقویم مذهبی", "تقویم شیعه، محرم و صفر، ماه‌های قمری، محاسبات شرعی", listOf("shia", "muharram", "hijri-months", "islamcalc"))),
        "سعد و نحس (تقویم سنتی، با منبع)" to listOf(
            Entry("m-saad", "star", "سعد و نحس و ساعات", "با منبع، ساعات کواکب، چرخ ۲۴ ساعت", listOf("saad122", "hours", "hourwheel")),
            Entry("m-moonscorp", "moon", "ماه، عقرب و منازل", "قمر در عقرب (گرافیکی و فهرست)، منازل، حلقه‌ی ماه", listOf("qamar6", "scorpio", "mansions6", "moonring")),
            Entry("m-natal", "planet", "زایچه و احکام", "زایچه، شرف و وبال و حدود", listOf("natal6", "dignities"))),
        "زندگی و کار" to listOf(
            Entry("m-plans", "list", "کارها و برنامه‌ها", "کارها، شیفت کاری، برنامه‌ی کلاسی، یادداشت‌ها", listOf("todo", "shifts", "timetable", "notes")),
            Entry("m-money", "chart", "حساب و اقساط", "حسابداری شخصی، اقساط", listOf("accounting", "installments")),
            Entry("bmi", "user", "شاخص توده‌ی بدن", "قد، وزن و محدوده‌ی سالم")),
        "ابزار و آنلاین" to listOf(
            Entry("weather", "cloud", "آب‌وهوا", "امروز و روزهای آینده"),
            Entry("m-online", "globe", "اخبار، ارز و واحدها", "اخبار، نرخ ارز، طلا و ۶۳ مبدل", listOf("online", "units")),
            Entry("m-distance", "pin", "فاصله‌ها", "شهرها، ماه و سیارات، دریا و رود و مرز", listOf("distance", "sea")),
            Entry("share-studio", "share", "اشتراک و خروجی", "تصویر روز، PDF، عکس‌نوشته، تقویم گوشی")))
    /** Astronomy lives in the Sky tab (one place), grouped the same way. */
    val SKY13: List<Entry> = listOf(
        Entry("astrohub", "orbit", "رصدخانه‌ی سه‌بعدی", "منظومه، ماه و زمین"),
        Entry("m-skynight", "star", "آسمان شب", "افلاک‌نما، سیارات، اجرام در شب، ستارگان، دنباله‌دار و شهاب", listOf("planetarium", "sky", "night-altaz", "stars", "aurora")),
        Entry("m-sun", "sun", "خورشید و روز", "گرگ‌ومیش، طلوع و غروب زنده، نمودارها، گذر عطارد و زهره", listOf("skyday", "sunscene", "sunmoon-charts", "transits-mv")),
        Entry("m-planets", "planet", "سیارات و ماه", "مقایسه، سرعت و مقابله، اختفا و اجتماع، فاصله‌ها", listOf("planet-compare", "planet-motion", "moon-occult", "distance")),
        Entry("m-eclipse", "sun", "گرفت‌ها", "تاریخچه‌ی گرفتگی‌ها و مسیر سایه‌ی کسوف", listOf("eclipses", "v121-eclipse-map")),
        Entry("m-instruments", "compass", "ابزارهای نجومی", "اسطرلاب، ماشین‌حساب تلسکوپ", listOf("astrolabe", "telescope-calc")),
        Entry("hub-121", "planet", "نجوم علمی (۱۲.۱)", "رؤیت هلال، ماهواره‌ها، کیفیت رصد، مختصات و …"),
        Entry("glossary", "abjad", "واژه‌نامه", "معنی ساده‌ی اصطلاحات"))
    /** Ids that appear inside a merged page or the Sky list → the 12.1 hub skips them (nothing in two places). */
    val placed: Set<String> by lazy { (TOOLS13.flatMap { it.second } + SKY13).flatMap { e -> if (e.tabs.isEmpty()) listOf(e.id) else e.tabs }.toSet() }

    fun open(app: NojumApp, e: Entry) { if (e.tabs.isEmpty()) openOr(app, e.id, e.title) else Merged.open(app, e.id, e.title, e.sub, e.tabs) }
    fun rows(app: NojumApp, list: List<Entry>): List<Node> = list.map { e -> ListItem(e.title, e.sub, e.icon, chevron = true) { open(app, e) } }

    private fun buildClean(app: NojumApp): MutableList<Node> {
        val out = ArrayList<Node>()
        out += Header("ابزارها", "${Fa.d(TOOLS13.sumOf { it.second.size })} ابزار در ${Fa.d(TOOLS13.size)} دسته · نجوم در زبانه‌ی آسمان، تنظیمات در زبانه‌ی تنظیمات")
        // v13: reminders (the former «یادآوری» tab) live at the top of Tools
        out += Tile(76f, { M3.c.secondaryContainer }, { app.openPage("reminders", "یادآوری", "روزشمار، کارها، هشدار و اعلان‌ها") { a -> RemindersScreen.build(a).drop(1).toMutableList() } }) { g, w, h ->
            val m = M3.c; Paint13.badge(g, w - 38f, h / 2, 22f, "bell", 1, m.primary, m.onPrimary)
            g.exact { e -> e.textFit("یادآوری‌ها", w - 74f, h / 2 - 11f, w - 110f, M3.T.TITLE_M, m.onSecondaryContainer, 1, 1)
                e.textFit("روزشمار، کارها، اذان‌گو، اقساط و شیفت", w - 74f, h / 2 + 13f, w - 110f, M3.T.BODY_S, m.onSecondaryContainer, 1, 0)
                Icons.draw(e, "chevron", 24f, h / 2, 24f, m.onSecondaryContainer) } }.also { it.radius = 24f }
        for ((title, list) in TOOLS13) out += ListCard(rows(app, list), title)
        return out
    }
}

object SettingsScreen {
    private fun seg(title: String, tabs: List<String>, sel: Int, on: (Int) -> Unit): List<Node> = listOf(SectionTitle(title), TabBar(tabs, sel.coerceIn(0, tabs.size - 1), on))
    private fun sw(title: String, sub: String?, icon: String, on: Boolean, f: (Boolean) -> Unit) = ListItem(title, sub, icon, trailing = Switch(on, f))
    private fun card(title: String, sub: String?, items: List<Node>) = GlassCard(Column(ArrayList<Node>().also { it += SectionTitle(title, sub); it.addAll(items) }, gap = 10f), pad = 14f)

    fun build(app: NojumApp): MutableList<Node> {
        val s = app.s; val h = app.host
        val out = ArrayList<Node>()
        out += Header("تنظیمات", "ظاهر، قلم، تقویم، اعلان‌ها و مکان")
        // v13.1.1 «حالت ساده»: first row of Settings
        out += GlassCard(Column(arrayListOf(ListItem("حالت ساده (درشت و آسان)", "تاریخ، مناسبت و اوقات اذان با نوشته‌ی خیلی درشت؛ برای سالمندان و کم‌سوها", "eye", Theme.accent,
            trailing = Switch(Simple.on) { Simple.setOn(app, it) }),
            Button("روشن کردن حالت ساده", "eye", filled = true) { Simple.setOn(app, true) }), gap = 10f), pad = 14f)
        LaunchPolicy.placeCard(app)?.let { out += it }   // v13.1.2: quiet place confirmation (was a launch dialog)
        NoCity.firstRunCard(app)?.let { out += it }   // v13.1.5: no default city — a quiet, skippable offer (never a dialog)
        // minimal pass: one look; only light / dark / follow the phone (the old style, palette, ornament, seasonal-effect and scene
        // switches were removed with the designs they chose between)
        out += card("ظاهر برنامه", "روشن، تیره یا مطابق گوشی", listOf(
            Seg(listOf("مطابق گوشی", "روشن", "تیره"), s.kv.int("ui.mode", 0)) { s.kv.put("ui.mode", it); app.restyle(); h.refreshNotification() },
            sw("کنتراست بالا", "متن‌های کم‌رنگ هم‌رنگ متن اصلی و خط‌ها پررنگ‌تر", "eye", s.kv.bool("ui.hiContrast", false)) { s.kv.put("ui.hiContrast", it); Theme.load(s); app.restyle(); h.refreshNotification() }))
        // #105: on-device jank/freeze recorder (main-thread blocks > 100 ms with stack samples, per-screen frame stats); share as text
        out += ListCard(listOf(ListItem("گزارش کندی", "۲۰ رویداد آخرِ کندی و یخ‌زدگی · ارسال به‌صورت متن (بدون اینترنت)", "clock", chevron = true) { h.action("perfReport") }))
        // ---- v6: every settings area in its own category
        out += ListCard(listOf(
            ListItem("اعلان‌ها", "هر نوع اعلان جدا: نمایش، قلم، اندازه، چینش، زمان، صدا · نوار وضعیت", "bell", chevron = true) { openOr(app, "notifs", "اعلان‌ها") },
            ListItem("نمایش و کارایی", "حالت سبک، کش رندر، ۱۲۰ هرتز، تمام‌صفحه، آسمان زنده", "palette", chevron = true) { openOr(app, "graphics", "نمایش و کارایی") },
            ListItem("قالب تاریخ و ساعت", "۱۴۰۵/۰۸/۲۵ یا ۲۵ آبان · ۱۲/۲۴ ساعته · جولای یا ژوئیه", "font", chevron = true) { openOr(app, "calfmt", "قالب تاریخ") },
            ListItem("اوقات شرعی", "روش، عصر جعفری/حنفی، شفق عشاء، مختصات دستی", "clock", chevron = true) { openOr(app, "prayerset", "اوقات شرعی") },
            ListItem("تقویم‌های مناسبت", "۲۳ دسته، تقویم شخصی، تقویم گوشی", "star", chevron = true) { openOr(app, "occasions6", "مناسبت‌ها") },
            ListItem("مناسبت‌های تکمیلی در تقویم", "نمایش در جدول ماه و جزئیات روز · هر دسته جدا روشن/خاموش", "calendar", chevron = true) { openOr(app, "occextra-filter", "مناسبت‌های تکمیلی") },
            ListItem("صفحه‌کلید جست‌وجو", if (s.kv.bool("input.system", true)) "کیبورد گوشی (پیش‌فرض)" else "کیبورد داخلی برنامه", "font",
                trailing = Switch(s.kv.bool("input.system", true)) { s.kv.put("input.system", it); app.rebuild() }),
            ListItem("ساعت‌ها و همیشه‌روشن", "۲۴ مدل ساعت و AOD غنی", "clock", chevron = true) { openOr(app, "clocks6", "ساعت‌ها") },
            ListItem("ظاهر، ویجت و آیکون پویا", "عدد روز روی آیکون برنامه", "palette", chevron = true) { openOr(app, "appearance", "ظاهر") },
            ListItem("ظاهر و خوانایی", "روشن و تیره، کنتراست، تراکم، اندازه و وزن قلم", "palette", chevron = true) { openOr(app, "theme", "ظاهر و خوانایی") },
            ListItem("نوار وضعیت", "عدد روز شمسی، قمری، میلادی و روز هفته", "bell", chevron = true) { openOr(app, "statusbar", "نوار وضعیت") },
            ListItem("باتری و صفحه‌ی قفل", "اجرای مطمئن اذان و اعلان", "sensor", chevron = true) { openOr(app, "battery", "باتری") },
            ListItem("پشتیبان، بازیابی و بازنشانی", "فایل JSON", "convert", chevron = true) { openOr(app, "backup", "پشتیبان") }), "دسته‌های تنظیمات")
        // v13.1 IA: settings-type pages that used to sit in Tools (each now lives only here)
        out += ListCard(listOf(
            ListItem("قالب اعلان، نوار وضعیت و ویجت", "تاریخ و ساعت در اعلان و ویجت‌ها با پیش‌نمایش", "font", chevron = true) { openOr(app, "datetpl", "قالب تاریخ") },
            ListItem("نمایش ثانیه", "برنامه، اعلان، ویجت", "clock", chevron = true) { openOr(app, "seconds", "نمایش ثانیه") },
            ListItem("اذان‌گو", "اذان و پیش از اذان، صدا و زمان", "alarm", chevron = true) { openOr(app, "adhan", "اذان‌گو") },
            ListItem("همیشه‌روشن (AOD)", "ساعت و تاریخ روی صفحه‌ی قفل", "eye", chevron = true) { openOr(app, "aod", "همیشه‌روشن") },
            ListItem("عیب‌یابی هشدارها", "مجوزها و آزمایش اذان", "battery", chevron = true) { openOr(app, "diagnostics", "عیب‌یابی") },
            ListItem("تنظیمات نجوم علمی", "احکام سنتی، شب قرمز، کنتراست، شکست نور", "planet", chevron = true) { openOr(app, "v121-settings", "تنظیمات") },
            ListItem("منابع داده و مجوزها", "داده‌های آفلاین و مجوزها", "info", chevron = true) { openOr(app, "credits", "منابع") }), "اعلان، اذان و نجوم")
        out += ListCard(listOf(ListItem("متن عربی و ترجمه", "قلم (امیری قرآن، شهرزاد، وزیرمتن)، اندازه، رنگ و «رنگی کردن اعراب» با پیش‌نمایش", "book", chevron = true) { openOr(app, "arabic-text", "متن عربی و ترجمه") }), "قرآن و دعا")   // v13.1.2
        // v13.1: source / attribution lines — one global switch + per area (display only; the data stays)
        out += ListCard(listOf(sw("نمایش منبع‌ها", "خط منبع و «تفسیر سنتی» زیر متن‌ها", "book", s.kv.bool("src.show", true)) { s.kv.put("src.show", it); app.liveApply(); h.refreshNotification() }) +
            Sources.AREAS.map { (k, n) -> sw(n, null, "info", s.kv.bool("src.$k", Sources.def(k))) { s.kv.put("src.$k", it); app.liveApply(); h.refreshNotification() } }, "منبع‌ها")
        // v13.1.2 «پویانمایی»: master switch + level (خاموش / ملایم / کامل) + one switch per area (see Motion)
        run { val st = if (Ui.systemReduceMotion) "«حذف انیمیشن» گوشی روشن است: همه‌ی پویانمایی‌ها خاموش" else if (Ui.saver) "صرفه‌جویی باتری فعال است: پویانمایی‌ها متوقف" else "حرکت‌ها حداکثر ۳۰ فریم، فقط وقتی دیده می‌شوند، و ۲۰ ثانیه پس از آخرین لمس می‌ایستند"
            val lv = Motion.level
            out += ListCard(listOf<Node>(sw("پویانمایی", st, "wave", s.kv.bool("motion.master", true)) { s.kv.put("motion.master", it); Theme.load(s); app.restyle() },
                Seg(listOf("خاموش", "ملایم", "کامل"), when (lv) { Motion.OFF -> 0; Motion.SOFT -> 1; else -> 2 }) { s.kv.put("ui.motion", when (it) { 0 -> Motion.OFF; 1 -> Motion.SOFT; else -> Motion.FULL }); Theme.load(s); app.liveApply() }) +
                Motion.AREAS.map { (id, n, sub) -> sw(n, sub, "eye", s.kv.bool(Motion.areaKey(id), true)) { s.kv.put(Motion.areaKey(id), it); Theme.load(s); app.liveApply() } as Node }, "پویانمایی") }
        // v13.1 battery: static scenes / no animations — automatic (follows the phone's battery saver), always, or never
        out += ListCard(listOf<Node>(SectionTitle("حالت صرفه‌جویی باتری", "صحنه‌ها ثابت، بدون پویانمایی"),
            Seg(listOf("خودکار (کم‌مصرف)", "همیشه", "هرگز"), s.kv.int("ui.saver", 0)) { s.kv.put("ui.saver", it); Theme.load(s); app.liveApply() }))
        // ---- performance / lite + digits (v3)
        out += card("حالت سبک و اعداد", "برای سرعت بیشتر و مصرف باتری کمتر", listOf(
            sw("کاهش حرکت", if (Ui.systemReduceMotion) "روشن (حذف انیمیشن در تنظیمات گوشی)" else "بدون انیمیشن ورود، فنر و حرکت پس‌زمینه", "eye", s.kv.bool("ui.reduceMotion", false) || Ui.systemReduceMotion) { s.kv.put("ui.reduceMotion", it); Theme.load(s); app.restyle() },
            sw("حالت سبک (Lite)", if (Ui.lite) "فعال: بدون درخشش، سایه و پویانمایی پس‌زمینه" else "غیرفعال: گرافیک کامل", "sensor", Ui.lite) { s.kv.put("ui.lite", it); Theme.load(s); app.restyle(); h.applyFont() },
            SectionTitle("شکل اعداد در کل برنامه"),
            TabBar(listOf("فارسی ۱۲۳", "English \u2060123"), if (s.persianDigits) 0 else 1) { s.persianDigits = it == 0; Theme.load(s); app.restyle(); h.refreshNotification() }))   // v12.0.11: duplicate «نوار وضعیت» row removed (it is in the notifications card)
        // ---- fonts
        val fonts = h.listFonts()
        val fontName = if (s.customFont.isNotEmpty()) s.customFontName.ifEmpty { "قلم دلخواه" } else "وزیرمتن (پیش‌فرض)"
        val fontRows = ArrayList<Node>()
        fontRows += ListItem("قلم فعلی", fontName, "font")
        for ((file, name) in fonts) fontRows += ListItem(name, if (file == s.customFont) "فعال · برای حذف بزنید" else "برای انتخاب بزنید", "font",
            if (file == s.customFont) Theme.accent else 0, chevron = true) {
            if (file == s.customFont) app.showDialog(Dialog("حذف قلم «$name»؟", Label("فایل این قلم از حافظه‌ی برنامه پاک می‌شود.", 13f, Theme.TEXT2), listOf("حذف" to { h.deleteFont(file) }, "انصراف" to {})))
            else h.selectFont(file) }
        out += card("قلم", "فایل TTF یا OTF را از حافظه یا درایو انتخاب کنید", fontRows + listOf(
            Row(listOf(Button("افزودن قلم", "plus") { h.pickFont() }, Button("وزیرمتن", filled = false) { h.resetFont() }), gap = 10f),
            SectionTitle("اندازه‌ی نوشته"),
            Slider(s.fontScale, 0.8f, 1.5f, 0.05f, format = { Fa.d((it * 100).roundToInt()) + "٪" }) { s.fontScale = it; Theme.fontScale = it },
            SectionTitle("ضخامت"),
            TabBar(listOf("نازک", "معمولی", "ضخیم"), s.fontWeightShift + 1) { s.fontWeightShift = it - 1; Theme.weightShift = it - 1 },
            Custom(70f) { g, w, _ -> g.rrect(0f, 0f, w, 70f, 16f, 0x10FFFFFF); g.text("آسمان شب، پر از ستاره‌های درخشان است", w / 2, 24f, 15f, Theme.TEXT, 0, 0)
                g.text(Fa.d("1234567890") + " · نمونه‌ی متن", w / 2, 50f, 13f, Theme.accent, 0, 1) },
            Button("اعمال در کل برنامه", "check", filled = false) { app.restyle(); h.refreshNotification() }))
        // ---- calendar
        out += card("تقویم", null, seg("تقویم اصلی", listOf("شمسی", "قمری", "میلادی"), s.calPrimary) { s.calPrimary = it; app.restyle(); h.refreshNotification() } + listOf(
            sw("نمایش تاریخ شمسی", null, "calendar", s.showJalali) { s.showJalali = it; app.restyle() },
            sw("نمایش تاریخ قمری", null, "moon", s.showHijri) { s.showHijri = it; app.restyle() },
            sw("نمایش تاریخ میلادی", null, "globe", s.showGregorian) { s.showGregorian = it; app.restyle() }) +
            seg("شروع هفته", listOf("شنبه", "یک‌شنبه", "دوشنبه"), s.weekStart) { s.weekStart = it; app.restyle() } +
            // v12.0.3: weekend of each calendar's own culture (month grid red days, weekday header, «آخر هفته» ribbon)
            (0..2).flatMap { c -> val ch = Tri.WK_CHOICES[c]; val cur = s.kv.int("cal.wk.$c", Tri.WK_DEF[c])
                seg("آخر هفته در تقویم ${Tri.calName[c]}", ch.map { it.first }, ch.indexOfFirst { it.second == cur }.coerceAtLeast(0)) { i -> s.kv.put("cal.wk.$c", ch[i].second); Tri.loadWeekend(s); app.restyle() } } +
            seg("روش تقویم قمری", listOf("رسمی ایران", "ام‌القری", "جدولی", "نجومی"), s.hijriMethod) { s.hijriMethod = it; app.restyle(); h.rescheduleAlerts() } +
            // review 4-H3: the official Iranian table ends at 1449/10 (official 1406 calendar); later months are predicted (crescent visibility). A ± correction
            // lets the user match an announced start (applies to «رسمی ایران» and «نجومی»).
            (if (s.hijriMethod == 0 || s.hijriMethod == 3) seg("تصحیح تاریخ قمری", listOf("۲- روز", "۱- روز", "بدون تصحیح", "۱+ روز", "۲+ روز"), s.kv.int("cal.hijriAdj", 0).coerceIn(-2, 2) + 2) {
                s.kv.put("cal.hijriAdj", it - 2); ir.nojum.calendar.gfx.data.Real.setHijriAdjust(it - 2, s.kv.str("cal.hijriStarts", "")); Ui.cacheGen++; app.restyle(); h.rescheduleAlerts() } else emptyList()) + listOf(
            sw("روزهای جهانی", "مناسبت‌های بین‌المللی", "globe", s.showIntlDays) { s.showIntlDays = it; app.restyle() },
            sw("رویدادهای نجومی", "اعتدال‌ها، انقلاب‌ها، فازهای ماه", "star", s.showAstroEvents) { s.showAstroEvents = it; app.restyle() },
            ListItem("روش اوقات شرعی", prayerMethods.getOrElse(s.prayerMethod) { prayerMethods[0] }, "clock", chevron = true) { prayerPicker(app) }))
        // ---- v13.1 holiday / weekend / dot colours (live)
        run {
            val pal = Holi.PALETTE; fun nm(c: Int) = Holi.PALETTE_NAMES[pal.indexOf(c).coerceAtLeast(0)]
            val curH = s.kv.int("hol.color", 0); val curW = s.kv.int("hol.wkColor", 0)
            val DOTS = intArrayOf(0, 0xFFD32F2F.toInt(), 0xFF1565C0.toInt(), 0xFF2E7D32.toInt(), 0xFF6A1B9A.toInt(), 0xFFEF6C00.toInt(), 0xFF00838F.toInt(), 0xFFAD1457.toInt())
            out += ListCard(listOf<Node>(
                SectionTitle("رنگ تعطیلات", "عدد روزهای تعطیل رسمی در تقویم"),
                Chips(pal.mapIndexed { i, c -> (if (c == curH) "✓ " else "") + Holi.PALETTE_NAMES[i] to (if (c == 0) M3.c.holiday else c) }) { i -> s.kv.put("hol.color", pal[i]); app.liveApply() },
                SectionTitle("رنگ آخر هفته", "جمعه (یا آخر هفته‌ی هر تقویم)"),
                Chips(listOf((if (curW == 0) "✓ " else "") + "مثل تعطیلات" to Holi.holiday()) + pal.drop(1).map { c -> (if (c == curW) "✓ " else "") + nm(c) to c }) { i -> s.kv.put("hol.wkColor", if (i == 0) 0 else pal[i]); app.liveApply() },
                sw("زمینه‌ی رنگی خانه‌ی تعطیل", "دایره‌ی کم‌رنگ پشت عدد روز تعطیل (خاموش = فقط رنگ عدد)", "palette", s.kv.bool("hol.tint", true)) { s.kv.put("hol.tint", it); app.liveApply() },
                SectionTitle("رنگ نقطه‌ی مناسبت‌ها", "برای تغییر رنگ هر نوع، روی آن بزنید"),
                Chips(Holi.TYPES.mapIndexed { t, n -> n to Holi.dot(t) }) { t -> val cur = s.kv.int("dot.k$t", 0); val i = DOTS.indexOf(cur).coerceAtLeast(0); s.kv.put("dot.k$t", DOTS[(i + 1) % DOTS.size]); app.liveApply() },
                Button("رنگ‌های پیش‌فرض تقویم", "refresh", filled = false) { for (k in listOf("hol.color", "hol.wkColor", "hol.tint") + (0..6).map { "dot.k$it" }) s.kv.put(k, null); app.liveApply() }), "تعطیلات و نقطه‌ها")
        }
        // ---- v13.1 home order (the M3 home's sections, reorderable)
        run { val order = Home13.order(s); val hidden = Home13.hidden(s); val names = Home13.SECTIONS.toMap()
            out += ListCard(order.mapIndexed { i, id -> ListItem(names[id] ?: id, if (i == 0) "اول صفحه" else "برای بالا بردن بزنید", "list",
                trailing = Switch(id !in hidden) { on -> s.kv.put("home13.hidden", (if (on) hidden - id else hidden + id).joinToString(",")); app.liveApply() }) {
                if (i > 0) { val l = order.toMutableList(); l.removeAt(i); l.add(i - 1, id); s.kv.put("home13.order", l.joinToString(",")); app.liveApply() } } }, "چیدمان صفحه‌ی امروز") }
        // ---- moon in scorpio
        out += card("قمر در عقرب", "زمان‌ها از موتور نجومی برنامه (ELP/MPP02) تا دقیقه", seg("مبنای محاسبه", listOf("برج عقرب (منطقة‌البروج)", "صورت فلکی عقرب"), s.scorpioMode) { s.scorpioMode = it; app.restyle(); h.rescheduleAlerts() } + listOf(
            sw("هشدار شروع", "پیش از ورود ماه به عقرب", "bell", s.qamarAlerts) { s.qamarAlerts = it; h.requestNotificationPermission(); h.rescheduleAlerts() },
            SectionTitle("زمان هشدار پیش از شروع"),
            Slider(s.scorpioLeadMin.toFloat(), 0f, 720f, 15f, format = { v -> val m = v.roundToInt(); if (m == 0) "هم‌زمان" else if (m % 60 == 0) "${Fa.d(m / 60)} ساعت" else "${Fa.d(m / 60)}:${Fa.two(m % 60)}" }) { s.scorpioLeadMin = it.roundToInt(); h.rescheduleAlerts() },
            sw("هشدار پایان", "هنگام خروج ماه از عقرب", "moon", s.scorpioEndAlert) { s.scorpioEndAlert = it; h.rescheduleAlerts() }))
        // ---- notifications
        out += ListCard(listOf(
            sw("اعلان دائمی تاریخ", "تاریخ امروز با عدد روز در نوار وضعیت", "bell", s.ongoingNotification) { s.ongoingNotification = it; h.requestNotificationPermission(); h.refreshNotification() },
            sw("اعلان ثابت (غیرقابل حذف)", "سرویس پیش‌زمینه‌ی سبک؛ اگر کنار زده شود بی‌درنگ برمی‌گردد · بدون کار در پس‌زمینه", "battery", s.kv.bool("nt.fgs", false)) { s.kv.put("nt.fgs", it); h.refreshNotification() },
            sw("ساعت سیاره‌ای در اعلان", "سیاره‌ی ساعت جاری و متن مکارم امروز", "clock", s.notifShowHour) { s.notifShowHour = it; h.rescheduleAlerts() },
            sw("اعلان با قلم برنامه", "متن اعلان با قلم انتخابی شما", "font", s.notifCustomFont) { s.notifCustomFont = it; h.refreshNotification() },
            sw("آغاز ساعت زهره و مشتری", "هشدار", "star", s.hourAlertSaad) { s.hourAlertSaad = it; h.requestNotificationPermission(); h.rescheduleAlerts() },
            sw("آغاز ساعت زحل و مریخ", "هشدار", "moon", s.hourAlertNahs) { s.hourAlertNahs = it; h.requestNotificationPermission(); h.rescheduleAlerts() },
            sw("آغاز ساعات ممتزج", "خورشید، عطارد، ماه", "sun", s.hourAlertMixed) { s.hourAlertMixed = it; h.requestNotificationPermission(); h.rescheduleAlerts() },
            sw("یادآور اذان", "اعلان در اوقات شرعی", "clock", s.prayerAlerts) { s.prayerAlerts = it; h.requestNotificationPermission(); h.rescheduleAlerts() },
            ListItem("هشدارهای دقیق", if (h.exactAlarmAllowed()) "مجاز است" else "نیاز به اجازه — بزنید", "check", if (h.exactAlarmAllowed()) Theme.GREEN else Theme.RED, chevron = true) { h.requestExactAlarm() }), "اعلان‌ها")
        // ---- widget + 3D
        out += card("ابزارک و سه‌بعدی", null, seg("سبک ابزارک صفحه‌ی اصلی", listOf("ماه و تاریخ", "فشرده", "شفاف"), s.widgetStyle) { s.widgetStyle = it; h.refreshNotification() } +
            seg("کیفیت نمای سه‌بعدی", listOf("کم", "متوسط", "زیاد", "فوق‌العاده"), s.quality3d) { s.quality3d = it })
        // ---- display & place
        out += ListCard(listOf(
            sw("نرخ تازه‌سازی ۱۲۰ هرتز", "روان‌تر، ولی مصرف باتری بیشتر", "eye", s.highRefresh) { s.highRefresh = it; h.applyFont() },
            sw("تمام‌صفحه", "پنهان کردن نوار وضعیت و ناوبری؛ با کشیدن از لبه موقتاً دیده می‌شوند", "eye", s.fullscreen) { s.fullscreen = it; h.applyFont() },
            sw("ارقام فارسی", "۱۲۳ به‌جای 123", "abjad", s.persianDigits) { s.persianDigits = it; Theme.load(s); app.restyle(); h.refreshNotification() },
            sw("لرزش لمسی", null, "sensor", s.haptics) { s.haptics = it },
            ListItem("مکان", if (!s.hasPlace) NoCity.TITLE else s.placeName + " · " + Fa.d(String.format("%.2f", s.lat)) + "، " + Fa.d(String.format("%.2f", s.lon)), "pin", chevron = true) { openOr(app, "places", "انتخاب مکان") }), "نمایش و مکان")
        out += ListCard(listOf(ListItem("تقویم نجومی", "نسخه‌ی ۱٫۰ · کاملاً آفلاین به‌جز آب‌وهوا و نرخ ارز", "star"),
            ListItem("بافت‌های سیارات", "Solar System Scope · CC BY 4.0", "planet"), ListItem("قلم وزیرمتن", "صابر راستی‌کردار · OFL", "font"),
            ListItem("تفسیرها", "تفسیر سنتی — نه ادعای علمی", "book")), "درباره")
        return out
    }

    val prayerMethods = listOf("ژئوفیزیک تهران (رسمی)", "لوا، قم", "رابطة العالم الاسلامی", "ISNA آمریکای شمالی", "مصر", "ام‌القری، مکه", "کراچی")
    private fun prayerPicker(app: NojumApp) {
        var sel = app.s.prayerMethod.coerceIn(0, prayerMethods.size - 1)
        app.showDialog(Dialog("روش اوقات شرعی", WheelPicker(prayerMethods, sel) { sel = it }, listOf("تأیید" to { app.s.prayerMethod = sel; app.restyle(); app.host.rescheduleAlerts() }, "انصراف" to {})))
    }


}

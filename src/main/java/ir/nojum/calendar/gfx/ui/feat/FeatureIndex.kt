package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.gfx.ui.NojumApp
import ir.nojum.calendar.gfx.ui.Node
import ir.nojum.calendar.gfx.ui.*

/**
 * Contract between the app shell (owner: shell agent, App.kt) and feature pages (owner: feature agent, this folder).
 * The shell opens a feature full-screen with a back header: app.openFeature(id). Tools tiles map by id.
 * build(app) returns the page's column content, same as the section screens.
 *
 * Every page returns a single [PageRoot] node that rebuilds its own content in place when its state changes and
 * then calls [Feat.relayoutNow] (set [Feat.relayout] to re-measure the feature screen while keeping its scroll).
 */
class Feature(val id: String, val title: String, val sub: String, val icon: String, val build: (NojumApp) -> MutableList<Node>)

object FeatureIndex {
    init { HomeHooks.liveSky = { a -> LiveSkyCard.node(a) { Feat.openFeature(a, "planetarium") } }
        HomeHooks.weatherRefresh = { s -> WeatherPage.refreshBlocking(s) }
        try { HomeCards6.install(); HomeHooks.aod = { g, w, h, kv -> Aod6.paint(g, w, h, kv) }
            V6Hooks.events = { kv, jdn -> V6Events.forJdn(kv, jdn).map { it.title to it.color } }
            V6Hooks.qamar = { kv -> Notif6Page.qamarRows0(kv) }
            V6Hooks.prayers = { kv -> Notif6Page.prayerCols(kv) }
            V6Hooks.prepare = { s -> PlaceStore.init(s); DateFmt.load(s.kv) }
            V6Hooks.nextChange = { kv -> val now = Feat.now; val c = PlaceStore.current
                val pd = ir.nojum.calendar.cal.PrayerCalc.compute(FT.todayJdn(), c.lat, c.lon, c.elev, FT.zone(), PrayerPrefs.settings(kv))
                val np = pd.epochMillis.values.filter { it > now }.minOrNull() ?: (now + 3_600_000L)
                val nh = hoursAt(now).firstOrNull { now >= it.start && now < it.end }?.end ?: (now + 3_600_000L)
                minOf(np, nh, now + 3_600_000L) }
        } catch (_: Throwable) {} }
    val all: List<Feature> = listOf(
        Feature("planetarium", "افلاک‌نما", "آسمان واقعی همین لحظه · ستاره‌ها، سیارات و صورت‌های فلکی", "eye") { Planetarium.page(it) },
        Feature("convert-date", "تبدیل تاریخ", "شمسی · قمری · میلادی · سن", "convert") { DatePage.page(it) },
        Feature("qibla", "قبله‌نما", "جهت‌نما، نقشه‌ی دایره‌ی عظیمه، کالیبره", "qibla") { Qibla9.page(it) },
        // review 3-L3: «قبله‌نمای کلاسیک» removed — its sensor was never switched on (always «حسگر خاموش») and it drew a magnetic heading; «قبله‌نما» replaces it
        Feature("hours", "ساعات کواکب", "ترتیب کلدانی از طلوع تا طلوع", "clock") { HoursPage.page(it) },
        Feature("scorpio", "قمر در عقرب", "زمان‌های دقیق ۱۲ ماه آینده", "moon") { ScorpioPage.page(it) },
        Feature("prayer", "اوقات شرعی", "هر شهر و روستا · چند روش", "clock") { PrayerPage.page(it) },
        Feature("weather", "آب‌وهوا", "پیش‌بینی ۷ روز و کیفیت هوا", "sun") { WeatherPage.page(it) },
        Feature("events", "مناسبت‌ها", "تعطیلات و مناسبت‌های سال", "star") { EventsPage.page(it) },
        Feature("units", "تبدیل واحد و بازار", "۶۳ مبدل · ارز، طلا و سکه", "convert") { UnitsPage.page(it) },
        Feature("theme", "ظاهر و خوانایی", "روشن و تیره، کنتراست، تراکم، اندازه و وزن قلم", "palette") { ThemePage.page(it) },
        Feature("world-cal", "تقویم‌های جهان", "عبری، چینی، هندی، اتیوپیایی و…", "globe") { WorldCalPage.page(it) },
        Feature("world-events", "تعطیلات جهان", "تعطیلات رسمی همه‌ی کشورها", "globe") { WorldEventsPage.page(it) },
        Feature("sky", "آسمان شب", "سیارات، رجعت، گرفتگی و بارش شهابی", "eye") { SkyPage.page(it) },
        Feature("quran", "قرآن کریم", "متن کامل با اعراب رنگی و ۳ ترجمه", "book") { QuranPage.page(it) },
        Feature("arabic-text", "متن عربی و ترجمه", "قلم، اندازه، رنگ و رنگی کردن اعراب", "book") { QuranPage.settingsPage(it) },
        Feature("tasbih", "ذکر شمار", "تسبیح گرافیکی با اذکار و تسبیحات حضرت زهرا", "star") { TasbihPro.page(it) },
        Feature("shia", "تقویم شیعه", "ولادت‌ها، شهادت‌ها، اعیاد و اعمال", "moon") { ShiaCalPage.page(it) },
        Feature("adhan", "اذان‌گو", "اذان و هشدار پیش از اذان", "bell") { AdhanPage.page(it) },
        Feature("worldclock", "ساعت جهانی", "فصل، اختلاف ساعت و منطقه‌ی زمانی", "globe") { WorldClockPage.page(it) },
        Feature("clocks", "ساعت‌ها", "۸ مدل عقربه‌ای، ۶ مدل دیجیتال و AOD", "clock") { ClockStudioPage.page(it) },
        Feature("astrolabe", "اسطرلاب و ساعت نجومی", "اسطرلاب زنده برای عرض شما", "compass") { AstrolabePage.page(it) },
        Feature("distance", "فاصله‌ها", "شهر تا شهر، تا ماه، خورشید و سیارات", "pin") { DistancePage.page(it) },
        Feature("countdown", "روزشمار و تولد", "کنکور، سربازی، تولد با یادآور", "calendar") { CountdownPage.page(it) },
        Feature("notes", "یادداشت‌ها", "یادداشت با رنگ، سنجاق و جست‌وجو", "book") { NotesPage.page(it) },
        Feature("glossary", "واژه‌نامه‌ی نجوم", "معنی فارسی اصطلاحات", "abjad") { GlossaryPage.page(it) },
        Feature("stars", "ستارگان و صورت‌های فلکی", "نام فارسی ستاره‌ها، ۸۸ صورت فلکی", "star") { StarsPage.page(it) },
        Feature("eclipses", "تاریخچه‌ی گرفتگی‌ها", "خورشید و ماه‌گرفتگی ۱۹۰۰ تا ۲۱۰۰", "sun") { SolarEclipsePage.page(it) },
        Feature("ancient", "تقویم‌های کهن", "زرتشتی، شاهنشاهی، ملکی، یزدگردی", "calendar") { AncientCalPage.page(it) },
        Feature("online", "اخبار و ارز", "خبرخوان RSS و مبدل ارز ریال/تومان", "globe") { OnlinePage.page(it) },
        Feature("notifs", "مدیریت اعلان‌ها", "اعلان‌بار، هشدارها و باتری", "bell") { NotifCenterPage.page(it) },
        Feature("appearance", "ظاهر و ویجت‌ها", "شکل تاریخ، شیشه‌ای، آیکون و ویجت", "palette") { AppearancePage.page(it) },
        Feature("sunscene", "طلوع و غروب زنده", "افق متحرک، گرگ‌ومیش، ساعت طلایی و آبی", "sun") { SunScenePage.page(it) },
        Feature("moonring", "ماه و منازل", "حلقه‌ی ۲۸ منزل و ۱۲ برج، فازها", "moon") { MoonRingPage.page(it) },
        Feature("prayer2", "اوقات دو شهر", "مقایسه‌ی هم‌زمان با شمارش معکوس", "clock") { Prayer2Page.page(it) },
        Feature("muharram", "روزشمار محرم و صفر", "روز به روز تا عاشورا و اربعین", "moon") { MuharramPage.page(it) },
        Feature("hijri-months", "ورود ماه‌های قمری", "رمضان، شب‌های قدر، عیدها و رؤیت هلال", "moon") { HijriMonthsPage.page(it) },
        Feature("islamcalc", "محاسبات شرعی", "سن تکلیف، مهریه، خمس، فطریه و کفاره", "abjad") { IslamCalcPage.page(it) },
        Feature("nowruz", "تحویل سال و فصل‌ها", "لحظه‌ی دقیق تحویل هر سال در هر کشور", "sun") { NowruzPage.page(it) },
        Feature("sidebyside", "تقویم‌ها در کنار هم", "شمسی، قمری و میلادی هم‌زمان", "calendar") { SideBySidePage.page(it) },
        Feature("callab", "سن دقیق، اختلاف تاریخ و کبیسه", "تا ثانیه · حیوان سال · نام ماه‌ها", "calendar") { CalLabPage.page(it) },
        Feature("iran-history", "تقویم تاریخ ایران", "معاصر، سلسله‌ها و نبردها", "book") { IranHistoryPage.page(it) },
        Feature("statusicon", "نماد نوار وضعیت و AOD", "شکل عدد تاریخ در نوار بالا", "bell") { StatusIconPage.page(it) },
        Feature("aurora", "دنباله‌دارها و بارش‌های شهابی", "دنباله‌دارهای تناوبی و اوج بارش‌های سالانه", "star") { AuroraPage.page(it) },
        Feature("sea", "فاصله تا دریا", "نزدیک‌ترین ساحل و دریاهای ایران", "globe") { SeaPage.page(it) },
        // ---- v6
        Feature("calviews", "همه‌ی تقویم‌ها", "روز، هفته، ماه، سال، دهه و سده در ۱۷ گاه‌شماری", "calendar") { CalViewsPage.page(it) },
        Feature("occasions6", "تقویم‌های مناسبت", "۲۳ دسته با روشن و خاموش، تقویم شخصی و تقویم گوشی", "star") { Occasions6Page.page(it) },
        Feature("calfmt", "قالب تاریخ و ساعت", "قالب هر تقویم، نام روزها و ماه‌ها، ۱۲/۲۴ ساعته", "font") { CalFormatPage.page(it) },
        Feature("qamar6", "قمر در عقرب", "گرافیکی · استوایی، نجومی و صورت فلکی با شمارش معکوس", "moon") { Qamar6Page.page(it) },
        Feature("hourwheel", "چرخ ۲۴ ساعت کواکب", "هر تاریخ و ساعتی، حتی سال‌ها پیش", "clock") { HourWheelPage.page(it) },
        Feature("mansions6", "منازل ماه", "۲۸ منزل و زمان ورود ماه", "moon") { Mansions6Page.page(it) },
        Feature("dignities", "شرف، وبال، حدود و وجوه", "حظوظ ذاتی سیارات همین لحظه", "star") { DignityPage.page(it) },
        Feature("natal6", "زایچه، ساعت و هم‌سنجی", "چرخ زایچه با خانه‌ها و تقویم استوایی/نجومی", "planet") { Natal6Page.page(it) },
        Feature("skyday", "گرگ‌ومیش و نور روز", "فجر و شفق، ساعت طلایی و آبی، ماه، گرفت و شهاب", "sun") { SkyDayPage.page(it) },
        Feature("shifts", "شیفت کاری", "چرخه‌ی صبح، عصر، شب و استراحت", "clock") { ShiftsPage.page(it) },
        Feature("installments", "اقساط", "سررسید، پیشرفت و مانده", "calendar") { InstallmentsPage.page(it) },
        Feature("accounting", "حسابداری شخصی", "درآمد، هزینه، دسته‌ها و گزارش", "convert") { AccountingPage.page(it) },
        Feature("timetable", "برنامه‌ی کلاسی", "جدول هفتگی درس‌ها", "book") { TimetablePage.page(it) },
        Feature("compass6", "قطب‌نما و تراز", "جهت، قبله، خورشید و ماه با تراز حبابی", "compass") { Compass6Page.page(it) },
        Feature("bmi", "شاخص توده‌ی بدن", "BMI، وزن ایده‌آل، کالری پایه", "sensor") { BmiPage.page(it) },
        Feature("agecalc", "سن‌های قانونی", "پیش‌دبستانی تا دوازدهم، سربازی، گواهینامه", "calendar") { AgeCalcPage.page(it) },
        Feature("diff3", "اختلاف سه تاریخ", "فاصله‌ها با خط زمان", "calendar") { Diff3Page.page(it) },
        Feature("remaining", "مانده‌ی زمان", "روز، هفته، ماه، فصل و سال به شکل‌های مختلف", "clock") { RemainingPage.page(it) },
        Feature("clocks6", "گالری ساعت‌ها", "۱۲ عقربه‌ای و ۱۲ دیجیتال", "clock") { Clocks6Page.page(it) },
        Feature("aod", "همیشه‌روشن (AOD)", "ساعت، سه تاریخ، ماه، اذان و مناسبت", "eye") { AodPage.page(it) },
        Feature("graphics", "نمایش و کارایی", "حالت سبک، کش رندر، ۱۲۰ هرتز، تمام‌صفحه، آسمان زنده", "palette") { GraphicsPage.page(it) },
        Feature("backup", "پشتیبان و چیدمان", "پشتیبان JSON، بازنشانی، ترتیب کارت‌ها", "convert") { BackupPage.page(it) },
        Feature("battery", "باتری و صفحه‌ی قفل", "اجرای مطمئن در پس‌زمینه", "sensor") { BatteryPage.page(it) },
        Feature("notif6", "اعلان‌ها", "طراحی تازه با پیش‌نمایش زنده", "bell") { Notif6Page.page(it) },
        Feature("prayerset", "روش اوقات شرعی", "عصر، عشاء و شفق، فجر، مختصات دستی", "clock") { PrayerSetPage.page(it) },
        Feature("places", "انتخاب مکان", "شهرها و روستاهای ایران و جهان", "pin") { PlacesPage.page(it) },
    )
    fun byId(id: String) = all.firstOrNull { it.id == id }
}

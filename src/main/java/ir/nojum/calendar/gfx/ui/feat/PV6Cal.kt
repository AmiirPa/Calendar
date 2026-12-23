package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.astro.Season
import ir.nojum.calendar.astro.Seasons
import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.Events
import ir.nojum.calendar.cal.Hijri
import ir.nojum.calendar.cal.HijriMode
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.core.Res
import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

// =====================================================================================================================
//  v6 calendars: every calendar system in day / week / month / year / decade / century views, unlimited range,
//  month-conversion lines, exact equinox moments, categorized occasions, personal and device calendars.
// =====================================================================================================================

/** A calendar system reduced to what the views need: jdn → (y, m, d) plus names. Everything else is derived. */
abstract class CalSys(val id: String, val fa: String, val en: String, val native: String, val meanYear: Double) {
    abstract fun from(jdn: Int): IntArray
    /** Month name triple: native script, English, Persian transliteration/translation. */
    abstract fun month(y: Int, m: Int): Triple<String, String, String>
    open fun yearLabel(y: Int): String = Fa.d(y)
    open fun note(): String = ""
    /** Fast exact start of a year when the system has a closed form (null = generic search). */
    open fun yearStart(y: Int): Int? = null
    private val ysCache = HashMap<Int, Int>()
    fun monthStart(jdn: Int) = jdn - from(jdn)[2] + 1
    fun monthLen(start: Int): Int { for (k in 27..34) if (from(start + k)[2] == 1) return k; return 30 }
    fun startOfYear(y: Int): Int = synchronized(ysCache) { ysCache[y] } ?: (yearStart(y) ?: search(y)).also { synchronized(ysCache) { if (ysCache.size > 4000) ysCache.clear(); ysCache[y] = it } }
    private fun search(y: Int): Int {
        val today = FT.todayJdn(); val y0 = from(today)[0]
        var j = (today + (y - y0) * meanYear).toInt().coerceAtLeast(MIN_JDN)
        var guard = 0
        while (from(j)[0] < y && guard++ < 400) j += max(1, ((y - from(j)[0]) * meanYear * .9).toInt().coerceAtMost(4000).coerceAtLeast(1))
        guard = 0
        while (from(j)[0] >= y && guard++ < 400) j -= max(1, ((from(j)[0] - y + 1) * meanYear * .9).toInt().coerceAtMost(4000).coerceAtLeast(1))
        // now j is in year y-1 (or earlier): walk forward to the first day of y, month by month then day by day
        guard = 0
        while (guard++ < 30) { val s = monthStart(j) ; val nx = s + monthLen(s); if (from(nx)[0] >= y) { j = nx; break }; j = nx }
        return j
    }
    fun months(y: Int): List<Int> { val out = ArrayList<Int>(); var j = startOfYear(y); while (from(j)[0] == y && out.size < 14) { out += j; j += monthLen(j) }; return out }
    companion object { const val MIN_JDN = 1721426 /* 1 Jan 1 CE */ }
}

object CalSystems {
    private val J_EN = listOf("Farvardin", "Ordibehesht", "Khordad", "Tir", "Mordad", "Shahrivar", "Mehr", "Aban", "Azar", "Dey", "Bahman", "Esfand")
    private val G_EN = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    private val H_AR = listOf("مُحَرَّم", "صَفَر", "رَبيع الأوّل", "رَبيع الآخِر", "جُمادى الأولى", "جُمادى الآخِرة", "رَجَب", "شَعْبان", "رَمَضان", "شَوّال", "ذو القَعْدة", "ذو الحِجّة")
    private val H_EN = listOf("Muharram", "Safar", "Rabi' al-Awwal", "Rabi' al-Thani", "Jumada al-Ula", "Jumada al-Akhira", "Rajab", "Sha'ban", "Ramadan", "Shawwal", "Dhu al-Qa'da", "Dhu al-Hijja")
    private val HEB_NAT = listOf("נִיסָן", "אִיָּיר", "סִיוָן", "תַּמּוּז", "אָב", "אֱלוּל", "תִּשְׁרֵי", "חֶשְׁוָן", "כִּסְלֵו", "טֵבֵת", "שְׁבָט", "אֲדָר", "אֲדָר ב׳")
    private val HEB_EN = listOf("Nisan", "Iyar", "Sivan", "Tammuz", "Av", "Elul", "Tishrei", "Cheshvan", "Kislev", "Tevet", "Shevat", "Adar", "Adar II")
    private val CN_NAT = listOf("正月", "二月", "三月", "四月", "五月", "六月", "七月", "八月", "九月", "十月", "冬月", "腊月")
    private val CN_FA = listOf("ماه نخست", "ماه دوم", "ماه سوم", "ماه چهارم", "ماه پنجم", "ماه ششم", "ماه هفتم", "ماه هشتم", "ماه نهم", "ماه دهم", "ماه زمستان", "ماه لا (آخر)")
    private val JP_NAT = listOf("睦月", "如月", "弥生", "卯月", "皐月", "水無月", "文月", "葉月", "長月", "神無月", "霜月", "師走")
    private val JP_EN = listOf("Mutsuki", "Kisaragi", "Yayoi", "Uzuki", "Satsuki", "Minazuki", "Fumizuki", "Hazuki", "Nagatsuki", "Kannazuki", "Shimotsuki", "Shiwasu")
    private val JP_FA = listOf("موتسوکی (ماه هماهنگی)", "کیساراگی", "یایویی (رویش)", "اوزوکی", "ساتسوکی", "مینازوکی (ماه آب)", "فومیزوکی", "هازوکی (ماه برگ)", "ناگاتسوکی (شب‌های بلند)", "کانّازوکی", "شیموتسوکی (ماه شبنم یخ)", "شیواسو")
    private val SAKA_NAT = listOf("चैत्र", "वैशाख", "ज्येष्ठ", "आषाढ़", "श्रावण", "भाद्रपद", "आश्विन", "कार्तिक", "अग्रहायण", "पौष", "माघ", "फाल्गुन")
    private val SAKA_EN = listOf("Chaitra", "Vaishakha", "Jyeshtha", "Ashadha", "Shravana", "Bhadra", "Ashvin", "Kartika", "Agrahayana", "Pausha", "Magha", "Phalguna")
    private val ETH_NAT = listOf("መስከረም", "ጥቅምት", "ኅዳር", "ታኅሣሥ", "ጥር", "የካቲት", "መጋቢት", "ሚያዝያ", "ግንቦት", "ሰኔ", "ሐምሌ", "ነሐሴ", "ጳጉሜን")
    private val ETH_EN = listOf("Meskerem", "Tikimt", "Hidar", "Tahsas", "Tir", "Yekatit", "Megabit", "Miyazya", "Ginbot", "Sene", "Hamle", "Nehase", "Pagume")
    private val COP_NAT = listOf("Ⲑⲱⲟⲩⲧ", "Ⲡⲁⲟⲡⲉ", "Ⲁⲑⲱⲣ", "Ⲭⲟⲓⲁⲕ", "Ⲧⲱⲃⲉ", "Ⲙⲉϣⲓⲣ", "Ⲡⲁⲣⲉⲙϩⲁⲧ", "Ⲫⲁⲣⲙⲟⲩⲑⲓ", "Ⲡⲁϣⲟⲛⲥ", "Ⲡⲁⲱⲛⲓ", "Ⲉⲡⲏⲡ", "Ⲙⲉⲥⲱⲣⲏ", "Ⲡⲓⲕⲟⲩϫⲓ")
    private val COP_EN = listOf("Thout", "Paopi", "Hathor", "Koiak", "Tobi", "Meshir", "Paremhat", "Parmouti", "Pashons", "Paoni", "Epip", "Mesori", "Pi Kogi Enavot")
    private val ARM_NAT = listOf("Նավասարդ", "Հոռի", "Սահմի", "Տրե", "Քաղոց", "Արաց", "Մեհեկան", "Արեգ", "Ահեկան", "Մարերի", "Մարգաց", "Հրոտից", "Ավելյաց")
    private val ARM_EN = listOf("Navasard", "Hori", "Sahmi", "Tre", "Kaghots", "Arats", "Mehekan", "Areg", "Ahekan", "Mareri", "Margats", "Hrotits", "Aveliats")
    private val TH_NAT = listOf("มกราคม", "กุมภาพันธ์", "มีนาคม", "เมษายน", "พฤษภาคม", "มิถุนายน", "กรกฎาคม", "สิงหาคม", "กันยายน", "ตุลาคม", "พฤศจิกายน", "ธันวาคม")
    private val YZ_FA = listOf("فروردین", "اردیبهشت", "خرداد", "تیر", "امرداد", "شهریور", "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند", "پنجه (اندرگاه)")
    private val YZ_EN = listOf("Frawardin", "Ardwahisht", "Hordad", "Tir", "Amurdad", "Shahrewar", "Mihr", "Aban", "Adar", "Dey", "Wahman", "Spandarmad", "Panjeh (epagomenal)")
    private val YZ_PH = listOf("𐭯𐭥𐭫𐭥𐭠𐭲𐭩𐭭", "𐭠𐭫𐭲𐭥𐭧𐭱𐭲", "𐭧𐭥𐭫𐭣𐭲", "𐭲𐭩𐭫", "𐭠𐭬𐭥𐭫𐭣𐭲", "𐭱𐭲𐭥𐭩𐭥𐭫", "𐭬𐭲𐭥𐭩", "𐭠𐭯𐭠𐭭", "𐭠𐭲𐭥𐭥", "𐭣𐭩", "𐭥𐭥𐭬𐭭", "𐭮𐭯𐭭𐭣𐭫𐭬𐭲", "𐭯𐭭𐭰")
    private val YZ_EPOCH = WorldCal.julianToJdn(632, 6, 16)

    val JALALI = object : CalSys("jalali", "هجری شمسی", "Solar Hijri (Jalali)", "خورشیدی", 365.2422) {
        override fun from(jdn: Int): IntArray { val j = Jalali.fromJdn(jdn); return intArrayOf(j.year, j.month, j.day) }
        override fun month(y: Int, m: Int) = Triple(Fa.months[m - 1], J_EN[m - 1], Fa.months[m - 1])
        override fun yearStart(y: Int) = Jalali.nowruzJdn(y)
        override fun note() = "سال‌ها از ۱ هجری خورشیدی (۶۲۲ م) به بعد؛ کبیسه‌ها از ۱۲۰۶ تا ۱۴۹۸ نجومی و رسمی، بیرون از آن حسابی ۳۳ساله."
    }
    val GREG = object : CalSys("greg", "میلادی (گریگوری)", "Gregorian", "Gregorian", 365.2425) {
        override fun from(jdn: Int) = CalMath.jdnToGregorian(jdn)
        override fun month(y: Int, m: Int) = Triple(G_EN[m - 1], G_EN[m - 1], Fa.gMonths[m - 1])
        override fun yearStart(y: Int) = CalMath.gregorianToJdn(y, 1, 1)
        override fun note() = "گاه‌شماری گریگوری پیش‌انگاشته (proleptic) پیش از ۱۵۸۲؛ برای تاریخ‌های کهن اروپایی گاه‌شماری ژولینی را ببینید."
    }
    val HIJRI = object : CalSys("hijri", "هجری قمری (رسمی ایران)", "Islamic (Iran official)", "الهجري", 354.367) {
        override fun from(jdn: Int): IntArray { val today = FT.todayJdn()
            return if (abs(jdn - today) < 365 * 60) HijriCache.of(jdn).let { intArrayOf(it.year, it.month, it.day) } else Hijri.tabularFromJdn(jdn) }
        override fun month(y: Int, m: Int) = Triple(H_AR[m - 1], H_EN[m - 1], Fa.hMonths[m - 1])
        override fun note() = "۶۰ سال پیرامون امروز طبق تقویم رسمی/رؤیت؛ دورتر از آن با تقویم جدولی (اختلاف احتمالی ۱ تا ۲ روز)."
    }
    val UMMQ = object : CalSys("ummq", "هجری قمری (ام‌القری)", "Umm al-Qura", "أم القرى", 354.367) {
        override fun from(jdn: Int): IntArray { val today = FT.todayJdn()
            return if (abs(jdn - today) < 365 * 60) HijriCache.of(jdn, HijriMode.UMM_AL_QURA).let { intArrayOf(it.year, it.month, it.day) } else Hijri.tabularFromJdn(jdn) }
        override fun month(y: Int, m: Int) = Triple(H_AR[m - 1], H_EN[m - 1], Fa.hMonths[m - 1])
    }
    val TABULAR = object : CalSys("tabular", "هجری قمری (جدولی/حسابی)", "Tabular Islamic", "الحسابي", 354.367) {
        override fun from(jdn: Int) = Hijri.tabularFromJdn(jdn)
        override fun month(y: Int, m: Int) = Triple(H_AR[m - 1], H_EN[m - 1], Fa.hMonths[m - 1])
        override fun yearStart(y: Int) = Hijri.tabularToJdn(y, 1, 1)
    }
    val JULIAN = object : CalSys("julian", "ژولینی (یولیانی)", "Julian", "Iulianus", 365.25) {
        override fun from(jdn: Int) = WorldCal.julianFromJdn(jdn).let { intArrayOf(it.y, it.m, it.d) }
        override fun month(y: Int, m: Int) = Triple(listOf("Ianuarius", "Februarius", "Martius", "Aprilis", "Maius", "Iunius", "Iulius", "Augustus", "September", "October", "November", "December")[m - 1], G_EN[m - 1], Fa.gMonths[m - 1])
        override fun yearStart(y: Int) = WorldCal.julianToJdn(y, 1, 1)
        override fun note() = "تقویم کلیساهای ارتدکس؛ اکنون ۱۳ روز عقب‌تر از گریگوری."
    }
    val HEBREW = object : CalSys("hebrew", "عبری (یهودی)", "Hebrew", "עִבְרִי", 365.2468) {
        override fun from(jdn: Int) = WorldCal.hebFromJdn(jdn).let { intArrayOf(it.y, if (it.m >= 7) it.m - 6 else it.m + WorldCal.hebMonths(it.y) - 6, it.d) }
        override fun month(y: Int, m: Int): Triple<String, String, String> {
            val n = WorldCal.hebMonths(y); val orig = if (m <= n - 6) m + 6 else m - (n - 6)
            val idx = orig - 1; return Triple(HEB_NAT[idx], HEB_EN[idx], WorldCal.hebMonthName(y, orig)) }
        override fun yearStart(y: Int) = WorldCal.hebNewYear(y)
        override fun note() = "شماره‌ی ماه‌ها از تیشری (آغاز سال مدنی)؛ سال‌های کبیسه ماه سیزدهم «آدار دوم» دارند."
    }
    val CHINESE = object : CalSys("chinese", "چینی (قمری-خورشیدی)", "Chinese", "农历", 365.2422) {
        override fun from(jdn: Int): IntArray { val l = WorldCal.lunisolar(jdn); return intArrayOf(l.cycleYear, l.month + (if (l.leap) 100 else 0), l.day) }
        override fun month(y: Int, m: Int): Triple<String, String, String> { val leap = m > 100; val mm = (m % 100).coerceIn(1, 12)
            return Triple((if (leap) "闰" else "") + CN_NAT[mm - 1], (if (leap) "Leap " else "") + "Month $mm", (if (leap) "کبیسه‌ی " else "") + CN_FA[mm - 1]) }
        override fun yearLabel(y: Int) = "${Fa.d(y)} · ${WorldCal.ganzhi(y)} · سال ${WorldCal.animal(y)}ِ ${WorldCal.element(y)}"
        override fun note() = "ماه‌ها با ماه نو به وقت پکن و قاعده‌ی ۲۴ گره‌ی خورشیدی؛ «闰» ماه کبیسه است."
    }
    val JAPANESE = object : CalSys("japanese", "ژاپنی (دوره‌های امپراتوری)", "Japanese era", "和暦", 365.2425) {
        override fun from(jdn: Int) = CalMath.jdnToGregorian(jdn)
        override fun month(y: Int, m: Int) = Triple(JP_NAT[m - 1], JP_EN[m - 1], JP_FA[m - 1])
        override fun yearStart(y: Int) = CalMath.gregorianToJdn(y, 1, 1)
        override fun yearLabel(y: Int): String { val e = WorldCal.japaneseEra(CalMath.gregorianToJdn(y, 12, 31)); return if (e != null) "${e.first} سال ${Fa.d(e.second)} · ${Fa.d(y)}" else Fa.d(y) }
        override fun note() = "از ۱۸۷۳ ژاپن ماه‌های گریگوری را به‌کار می‌برد؛ نام‌های سنتی ماه‌ها (和風月名) هم نشان داده می‌شوند."
    }
    val SAKA = object : CalSys("saka", "ملی هند (شَکَه)", "Indian national (Saka)", "शक संवत", 365.2425) {
        override fun from(jdn: Int) = WorldCal.saka(jdn).let { intArrayOf(it.y, it.m, it.d) }
        override fun month(y: Int, m: Int) = Triple(SAKA_NAT[m - 1], SAKA_EN[m - 1], WorldCal.SAKA_M.getOrElse(m - 1) { SAKA_EN[m - 1] })
    }
    val ETHIOPIAN = object : CalSys("ethiopian", "اتیوپیایی", "Ethiopian", "ዓመተ ምሕረት", 365.25) {
        override fun from(jdn: Int) = WorldCal.ethiopian(jdn).let { intArrayOf(it.y, it.m, it.d) }
        override fun month(y: Int, m: Int) = Triple(ETH_NAT[m - 1], ETH_EN[m - 1], WorldCal.ETH_M[m - 1])
    }
    val COPTIC = object : CalSys("coptic", "قبطی", "Coptic", "ⲡⲓⲥⲁⲃⲃⲁⲧⲟⲛ", 365.25) {
        override fun from(jdn: Int) = WorldCal.coptic(jdn).let { intArrayOf(it.y, it.m, it.d) }
        override fun month(y: Int, m: Int) = Triple(COP_NAT[m - 1], COP_EN[m - 1], WorldCal.COP_M[m - 1])
    }
    val ARMENIAN = object : CalSys("armenian", "ارمنی کهن", "Old Armenian", "Հայկական", 365.0) {
        override fun from(jdn: Int) = WorldCal.armenian(jdn).let { intArrayOf(it.y, it.m, it.d) }
        override fun month(y: Int, m: Int) = Triple(ARM_NAT[m - 1], ARM_EN[m - 1], WorldCal.ARM_M[m - 1])
    }
    val BUDDHIST = object : CalSys("buddhist", "بودایی (تایلندی)", "Thai Buddhist", "พุทธศักราช", 365.2425) {
        override fun from(jdn: Int) = CalMath.jdnToGregorian(jdn).let { intArrayOf(it[0] + 543, it[1], it[2]) }
        override fun month(y: Int, m: Int) = Triple(TH_NAT[m - 1], G_EN[m - 1], Fa.gMonths[m - 1])
        override fun yearStart(y: Int) = CalMath.gregorianToJdn(y - 543, 1, 1)
    }
    val YAZDGERDI = object : CalSys("yazdgerdi", "یزدگردی (زرتشتی قدیم)", "Yazdgerdi (Zoroastrian)", "𐭩𐭦𐭣𐭪𐭫𐭲𐭩", 365.0) {
        override fun from(jdn: Int): IntArray { val n = jdn - YZ_EPOCH; val y = Math.floorDiv(n, 365) + 1; val doy = Math.floorMod(n, 365)
            return if (doy < 360) intArrayOf(y, doy / 30 + 1, doy % 30 + 1) else intArrayOf(y, 13, doy - 359) }
        override fun month(y: Int, m: Int) = Triple(YZ_PH[m - 1], YZ_EN[m - 1], YZ_FA[m - 1])
        override fun yearStart(y: Int) = YZ_EPOCH + (y - 1) * 365
        override fun note() = "سال ۳۶۵ روزه بدون کبیسه، آغاز از ۱۶ ژوئن ۶۳۲ م (تاج‌گذاری یزدگرد سوم)؛ ماه‌ها ۳۰ روزه و ۵ روز پنجه در پایان سال."
    }
    val SHAHANSHAHI = object : CalSys("imperial", "شاهنشاهی", "Iranian Imperial", "شاهنشاهی", 365.2422) {
        override fun from(jdn: Int): IntArray { val j = Jalali.fromJdn(jdn); return intArrayOf(j.year + 1180, j.month, j.day) }
        override fun month(y: Int, m: Int) = Triple(Fa.months[m - 1], J_EN[m - 1], Fa.months[m - 1])
        override fun yearStart(y: Int) = Jalali.nowruzJdn(y - 1180)
        override fun note() = "همان هجری خورشیدی با مبدأ شاهنشاهی کورش (+۱۱۸۰ سال)."
    }
    val BAHAI = object : CalSys("bahai", "بدیع", "Badíʿ", "بدیع", 365.2422) {
        override fun from(jdn: Int) = WorldCal.bahai(jdn).let { intArrayOf(it.y, it.m, it.d) }
        override fun month(y: Int, m: Int) = WorldCal.BAHAI_M.getOrElse(m - 1) { "ایام‌ها" }.let { Triple(it, it, it) }
    }
    val all = listOf(JALALI, HIJRI, GREG, JULIAN, HEBREW, CHINESE, JAPANESE, SAKA, ETHIOPIAN, COPTIC, ARMENIAN, BUDDHIST, YAZDGERDI, SHAHANSHAHI, UMMQ, TABULAR, BAHAI)

    /** «۲۵ آبان ۱۴۰۵» in system [s]. */
    fun label(s: CalSys, jdn: Int, withYear: Boolean = true): String { val d = s.from(jdn); return "${Fa.d(d[2])} ${s.month(d[0], d[1]).third}" + (if (withYear) " ${Fa.d(d[0])}" else "") }

    /** Conversion line of the month starting at [start]: «آبان │ ۲۳ اکتبر تا ۲۱ نوامبر ۲۰۲۶ │ ۲ جمادی‌الاول تا …». */
    fun conversion(s: CalSys, start: Int, len: Int, others: List<CalSys>): String {
        val d = s.from(start); val end = start + len - 1
        val parts = ArrayList<String>(); parts += s.month(d[0], d[1]).third
        for (o in others) if (o !== s) parts += "${label(o, start, false)} تا ${label(o, end, true)}"
        return parts.joinToString("  │  ")
    }
}

/** Categorized occasions (assets/feat/v6events.tsv) with per-category toggles + the user's personal calendar. */
object V6Events {
    class Ev(val cat: String, val cal: Char, val m: Int, val d: Int, val title: String)
    val CATS = listOf("ancient" to "جشن‌های ایران باستان", "lit" to "مشاهیر ادب پارسی", "persons" to "دانشمندان و شخصیت‌های ایرانی", "defense" to "دفاع مقدس",
        "revolution" to "انقلاب اسلامی", "history" to "تاریخ ایران", "local" to "رویدادهای محلی (دلخواه)", "isl_prophets" to "پیامبران (پیش از اسلام)", "isl_early" to "صدر اسلام",
        "isl_imams" to "ائمه و اهل‌بیت (ع)", "isl_caliphs" to "خلفا و حکومت‌ها", "isl_new" to "رویدادهای معاصر جهان اسلام", "un" to "روزهای سازمان ملل", "unesco" to "یونسکو",
        "who" to "روزهای سلامت (WHO)", "orgs" to "سازمان‌های بین‌المللی", "shared" to "رویدادهای مشترک کشورها", "national" to "روزهای ملی و استقلال کشورها",
        "world" to "رویدادهای مشهور جهان", "football" to "فوتبال", "esteghlal" to "باشگاه استقلال", "personal" to "تقویم شخصی من", "device" to "تقویم گوشی / گوگل")
    val COLORS = mapOf("ancient" to 0xFFFFB74D.toInt(), "lit" to 0xFFE1A6FF.toInt(), "persons" to 0xFF80D8FF.toInt(), "defense" to 0xFFFF8A65.toInt(), "revolution" to 0xFF66BB6A.toInt(),
        "history" to 0xFFBCAAA4.toInt(), "isl_imams" to 0xFF4DD0E1.toInt(), "un" to 0xFF64B5F6.toInt(), "who" to 0xFFEF5350.toInt(), "football" to 0xFF9CCC65.toInt(), "esteghlal" to 0xFF2979FF.toInt(),
        "personal" to 0xFFFFD54F.toInt(), "device" to 0xFF7986CB.toInt())
    fun color(c: String) = COLORS[c] ?: 0xFFB0BEC5.toInt()
    val list: List<Ev> by lazy {
        try { Res.text("feat/v6events.tsv").lines().filter { it.isNotBlank() && !it.startsWith("#") }.mapNotNull { l -> val p = l.split('\t'); if (p.size < 5) null else Ev(p[0], p[1][0], p[2].toInt(), p[3].toInt(), p[4]) } }
        catch (t: Throwable) { emptyList() }
    }
    fun on(kv: KV, cat: String) = kv.bool("ev6.$cat", cat !in setOf("isl_caliphs", "football", "esteghlal", "national", "local"))
    class Hit(val title: String, val cat: String, val color: Int, val holiday: Boolean = false)
    /** Personal events: "id|title|cal|y|m|d|yearly|color" lines. */
    class Personal(val id: Long, val title: String, val cal: Int, val y: Int, val m: Int, val d: Int, val yearly: Boolean, val color: Int)
    fun personal(kv: KV): List<Personal> = kv.str("pcal.items", "").split('\n').filter { it.isNotBlank() }.mapNotNull { l -> val p = l.split('|'); try { Personal(p[0].toLong(), p[1], p[2].toInt(), p[3].toInt(), p[4].toInt(), p[5].toInt(), p[6] == "1", p[7].toInt()) } catch (_: Exception) { null } }
    fun savePersonal(kv: KV, l: List<Personal>) = kv.put("pcal.items", l.joinToString("\n") { "${it.id}|${it.title.replace('|', ' ').replace('\n', ' ')}|${it.cal}|${it.y}|${it.m}|${it.d}|${if (it.yearly) 1 else 0}|${it.color}" })
    fun forJdn(kv: KV, jdn: Int, includeIran: Boolean = true, includeDevice: Boolean = true): List<Hit> {
        val out = ArrayList<Hit>()
        val today = FT.todayJdn()
        if (includeIran && abs(jdn - today) < 365 * 40) try { for (o in Events.forJdn(jdn, includeAstronomical = false)) out += Hit(o.title, "iran", if (o.holiday) Theme.RED else Theme.accent, o.holiday) } catch (_: Throwable) {}
        val j = Jalali.fromJdn(jdn); val g = CalMath.jdnToGregorian(jdn)
        val h = if (abs(jdn - today) < 365 * 60) HijriCache.of(jdn).let { intArrayOf(it.year, it.month, it.day) } else Hijri.tabularFromJdn(jdn)
        for (e in list) { if (!on(kv, e.cat)) continue
            val hit = when (e.cal) { 'J' -> j.month == e.m && j.day == e.d; 'H' -> h[1] == e.m && h[2] == e.d; else -> g[1] == e.m && g[2] == e.d }
            if (hit && out.none { it.title == e.title }) out += Hit(e.title, e.cat, color(e.cat)) }
        if (on(kv, "personal")) for (p in personal(kv)) {
            val dd = when (p.cal) { 1 -> h; 2 -> g; else -> intArrayOf(j.year, j.month, j.day) }
            if (dd[1] == p.m && dd[2] == p.d && (p.yearly || dd[0] == p.y)) out += Hit(p.title + (if (p.yearly && dd[0] > p.y) " (${Fa.d(dd[0] - p.y)} سال)" else ""), "personal", p.color) }
        if (includeDevice && on(kv, "device")) V6Hooks.deviceEvents?.let { _ -> try { val z = FT.zone(); val a = FT.midnight(jdn, z); for (e in V6Hooks.deviceEventsCached(a, a + 86_400_000L)) out += Hit((if (e.allDay) "" else FT.hm(e.start) + " ") + e.title, "device", if (e.color != 0) e.color or 0xFF000000.toInt() else color("device")) } catch (_: Throwable) {} }
        return out
    }
}

/** calviews: every calendar system × day/week/month/year/decade/century, unlimited range. */
object CalViewsPage : FPage() {
    private var app: NojumApp? = null
    var sys = 0; var view = 2; var anchor = 0; var second = 2
    val VIEWS = listOf("روز", "هفته", "ماه", "سال", "دهه", "سده")
    private val cache = HashMap<String, Any>()
    override fun onOpen(app: NojumApp) { this.app = app; if (anchor == 0) anchor = FT.todayJdn(); sys = app.s.kv.int("v6.cal.sys", 0).coerceIn(0, CalSystems.all.size - 1); view = app.s.kv.int("v6.cal.view", 2); second = app.s.kv.int("v6.cal.second", 2) }
    private fun s() = CalSystems.all[sys]
    private fun sec() = CalSystems.all[second.coerceIn(0, CalSystems.all.size - 1)]
    private fun go(j: Int) { anchor = j.coerceAtLeast(CalSys.MIN_JDN); refresh() }

    override fun content(app: NojumApp): List<Node> {
        this.app = app; if (anchor == 0) anchor = FT.todayJdn()
        val kv = app.s.kv; val s = s()
        val out = ArrayList<Node>()
        out += SelChips(CalSystems.all.map { it.fa }, sys, Theme.accent, 11.5f) { sys = it; kv.put("v6.cal.sys", it); refresh() }
        out += SelChips(VIEWS, view, Theme.accent2) { view = it; kv.put("v6.cal.view", it); refresh() }
        val d = s.from(anchor)
        val (title, sub) = when (view) {
            0 -> CalSystems.label(s, anchor) to Fa.weekdays[CalMath.weekdaySat0(anchor)]
            1 -> "هفته‌ی ${Fa.d(weekNo(s, anchor))} سال ${Fa.d(d[0])}" to "${CalSystems.label(s, weekStart(anchor), false)} تا ${CalSystems.label(s, weekStart(anchor) + 6)}"
            2 -> "${s.month(d[0], d[1]).third} ${Fa.d(d[0])}" to "${s.month(d[0], d[1]).first} · ${s.month(d[0], d[1]).second}"
            3 -> s.yearLabel(d[0]) to s.fa
            4 -> "دهه‌ی ${Fa.d(d[0] / 10 * 10)} تا ${Fa.d(d[0] / 10 * 10 + 9)}" to s.fa
            else -> "سده‌ی ${Fa.d(d[0] / 100 + 1)} (${Fa.d(d[0] / 100 * 100)} تا ${Fa.d(d[0] / 100 * 100 + 99)})" to s.fa
        }
        out += FW.stepper(title, sub, { step(-1) }, { step(1) })
        out += FW.pills(listOf("امروز" to { go(FT.todayJdn()) }, "رفتن به سال…" to { FInput.edit(app, "سال در ${s.fa}", Fa.d(d[0]), FInput.NUM) { v -> FInput.parse(v)?.toInt()?.let { y -> go(s.startOfYear(y.coerceAtLeast(1))) } } },
            "تقویم دوم: ${sec().fa}" to { second = (second + 1) % CalSystems.all.size; if (second == sys) second = (second + 1) % CalSystems.all.size; kv.put("v6.cal.second", second); refresh() }))
        when (view) { 0 -> dayView(app, out); 1 -> weekView(app, out); 2 -> monthView(app, out); 3 -> yearView(app, out); 4 -> decadeView(app, out); else -> centuryView(app, out) }
        if (s.note().isNotEmpty()) out += FW.note(s.note(), 1)
        return out
    }

    private fun step(dir: Int) { val s = s(); val d = s.from(anchor)
        when (view) { 0 -> go(anchor + dir); 1 -> go(anchor + 7 * dir)
            2 -> { val st = s.monthStart(anchor); go(if (dir > 0) st + s.monthLen(st) else s.monthStart(st - 1)) }
            3 -> go(s.startOfYear(max(1, d[0] + dir))); 4 -> go(s.startOfYear(max(1, d[0] + 10 * dir))); else -> go(s.startOfYear(max(1, d[0] + 100 * dir))) } }

    fun weekStart(jdn: Int): Int { val ws = app?.s?.weekStart ?: 0; val wd = CalMath.weekdaySat0(jdn); val off = Math.floorMod(wd - when (ws) { 1 -> 1; 2 -> 2; else -> 0 }, 7); return jdn - off }
    /** Week number counted from the first day of the year (week 1 contains day 1). */
    fun weekNo(s: CalSys, jdn: Int): Int { val ys = s.startOfYear(s.from(jdn)[0]); return (jdn - weekStart(ys)) / 7 + 1 }

    private fun dayInfo(app: NojumApp, jdn: Int) {
        val today = FT.todayJdn(); val diff = jdn - today
        val rows = ArrayList<Pair<String, String>>()
        rows += "فاصله تا امروز" to when { diff == 0 -> "امروز"; diff > 0 -> "${Fa.d(diff)} روز مانده (${FT.num(diff / 7.0, 1)} هفته)"; else -> "${Fa.d(-diff)} روز گذشته" }
        for (c in listOf(CalSystems.JALALI, CalSystems.HIJRI, CalSystems.GREG, CalSystems.JULIAN, CalSystems.HEBREW, CalSystems.CHINESE)) rows += c.fa to CalSystems.label(c, jdn)
        rows += "روز ژولینی" to Fa.d(jdn)
        val ev = V6Events.forJdn(app.s.kv, jdn)
        val body = Column(arrayListOf<Node>(FW.kv(rows, rowH = 32f)).also { l -> if (ev.isNotEmpty()) l += RowList(ev.map { RowList.Row4(it.title, V6Events.CATS.firstOrNull { c -> c.first == it.cat }?.second ?: "تقویم رسمی", null, it.color) }, 50f) }, gap = 8f)
        Feat.showDialog(app, Dialog(FT.jLong(jdn), body, listOf("نمای روز" to { anchor = jdn; view = 0; refresh() }, "بستن" to {})))
    }

    private fun dayView(app: NojumApp, out: ArrayList<Node>) {
        val s = s(); val jdn = anchor; val d = s.from(jdn); val mn = s.month(d[0], d[1])
        out += GlassCard(Custom(210f) { g, w, h ->
            g.radial(w / 2, 70f, 120f, intArrayOf(C.a(Theme.accent, .3f), C.a(Theme.accent, 0f)))
            g.glowText(Fa.d(d[2]), w / 2, 66f, 64f, Theme.accent, C.a(Theme.accent, .6f), 16f, 0, 2)
            g.text("${mn.third} ${Fa.d(d[0])}", w / 2, 122f, 19f, Theme.TEXT, 0, 2)
            g.text("${mn.first}  ·  ${mn.second}", w / 2, 150f, 13f, Theme.TEXT2, 0, 0)
            g.text(Fa.weekdays[CalMath.weekdaySat0(jdn)] + " · هفته‌ی ${Fa.d(weekNo(s, jdn))} · روز ${Fa.d(jdn - s.startOfYear(d[0]) + 1)} از سال", w / 2, 180f, 12f, Theme.TEXT3, 0, 0)
        }, pad = 12f, glow = Theme.accent)
        val rows = CalSystems.all.filter { it !== s }.map { c -> c.fa to try { CalSystems.label(c, jdn) } catch (_: Throwable) { "—" } }
        out += FW.card(FW.title("همین روز در همه‌ی تقویم‌ها"), FW.kv(rows, rowH = 34f))
        val today = FT.todayJdn(); val diff = jdn - today
        out += FW.tiles(listOf(Triple("تا امروز", if (diff == 0) "امروز" else Fa.d(abs(diff)) + (if (diff > 0) " روز مانده" else " روز پیش"), Theme.accent),
            Triple("روز ژولینی", Fa.d(jdn), FW.BLUE), Triple("روز هفته", Fa.weekdays[CalMath.weekdaySat0(jdn)], FW.VIOLET)), 3, 64f, 14f)
        val ev = V6Events.forJdn(app.s.kv, jdn)
        if (ev.isNotEmpty()) out += FW.card(FW.title("مناسبت‌ها"), RowList(ev.map { RowList.Row4(it.title, V6Events.CATS.firstOrNull { c -> c.first == it.cat }?.second ?: "تقویم رسمی ایران", null, it.color, strong = it.holiday) }, 54f))
    }

    private fun weekView(app: NojumApp, out: ArrayList<Node>) {
        val s = s(); val ws = weekStart(anchor); val today = FT.todayJdn(); val o = sec()
        val rows = (0 until 7).map { k -> val j = ws + k; val ev = V6Events.forJdn(app.s.kv, j)
            RowList.Row4("${Fa.weekdays[CalMath.weekdaySat0(j)]} ${CalSystems.label(s, j, false)}", (listOf(CalSystems.label(o, j)) + ev.take(2).map { it.title }).joinToString(" · "),
                if (j == today) "امروز" else null, if (ev.any { it.holiday } || CalMath.weekdaySat0(j) == 6) Theme.RED else if (j == today) Theme.accent else Theme.accent2, strong = j == today) }
        out += FW.card(FW.title("هفته‌ی ${Fa.d(weekNo(s, anchor))}", "روی هر روز بزنید"), RowList(rows, 62f) { i -> dayInfo(app, ws + i) })
    }

    /** review 3-M8: the month's events are computed once per month / settings / day (not on every tap), and device-calendar events
     *  come from ONE range query per month on a worker (was one new thread per uncached day, ~30 at once). */
    private var mKey = ""; private var mAt = 0L; private var mEvs: List<List<V6Events.Hit>> = emptyList()
    private val devMonth = Async<Map<Int, List<V6Events.Hit>>>()
    private fun monthEvents(app: NojumApp, st: Int, len: Int): List<List<V6Events.Hit>> {
        val kv = app.s.kv; val now = System.currentTimeMillis()
        val sig = kv.keys().filter { it.startsWith("ev6.") || it.startsWith("occ") || it.startsWith("hijri") || it.startsWith("lunar") }.sorted().joinToString(",") { "$it=${kv.raw(it)}" }
        val key = "$st|$len|${FT.todayJdn()}|${FT.zone().id}|${sig.hashCode()}|${kv.str("pcal.items", "").hashCode()}"
        if (key != mKey || now - mAt > 120_000L || mEvs.size != len) { mEvs = (0 until len).map { V6Events.forJdn(kv, st + it, includeDevice = false) }; mKey = key; mAt = now }
        val f = V6Hooks.deviceEvents
        if (f == null || !V6Events.on(kv, "device")) return mEvs
        val z = FT.zone()
        val dk = "$st|$len|${z.id}"
        devMonth.load(dk, force = devMonth.key == dk && !devMonth.loading && devMonth.data != null && now - devMonth.at > 300_000L, root = { root }) {
            val a = FT.midnight(st, z); val b = FT.midnight(st + len, z); val m = HashMap<Int, ArrayList<V6Events.Hit>>()
            for (e in f(a, b)) { val h = V6Events.Hit((if (e.allDay) "" else FT.hm(e.start) + " ") + e.title, "device", if (e.color != 0) e.color or 0xFF000000.toInt() else V6Events.color("device"))
                val j0 = maxOf(st, FT.jdnOf(maxOf(e.start, a), z)); val j1 = minOf(st + len - 1, FT.jdnOf(maxOf(e.start, minOf(e.end, b) - 1), z))
                for (j in j0..j1) m.getOrPut(j) { ArrayList() } += h }
            m
        }
        val d = devMonth.data ?: return mEvs
        return mEvs.mapIndexed { i, l -> d[st + i]?.let { l + it } ?: l }
    }

    private fun monthView(app: NojumApp, out: ArrayList<Node>) {
        val s = s(); val st = s.monthStart(anchor); val len = s.monthLen(st); val o = sec(); val today = FT.todayJdn()
        val ws = app.s.weekStart; val first = weekStart(st); val rows = ((st + len - first) + 6) / 7
        val evs = monthEvents(app, st, len)
        val heads = (0 until 7).map { DateFmt.WD_SHORT[(it + when (ws) { 1 -> 1; 2 -> 2; else -> 0 }) % 7] }
        val grid = Custom(34f + rows * 62f) { g, w, _ ->
            val cw = w / 7
            for (c in 0 until 7) g.text(heads[c], w - cw * c - cw / 2, 14f, 12f, if (c == (6 - when (ws) { 1 -> 1; 2 -> 2; else -> 0 } + 7) % 7) Theme.RED else Theme.TEXT3, 0, 1)
            for (k in 0 until rows * 7) { val j = first + k; if (j < st || j >= st + len) continue
                val c = k % 7; val r = k / 7; val x = w - cw * (c + 1); val y = 32f + r * 62f
                val e = evs[j - st]; val hol = e.any { it.holiday } || CalMath.weekdaySat0(j) == 6
                if (j == today) { g.shadowRRect(x + 3f, y + 2f, cw - 6f, 56f, 14f, 10f, C.a(Theme.accent, .5f)); g.rrect(x + 3f, y + 2f, cw - 6f, 56f, 14f, C.a(Theme.accent, .9f)) }
                else g.rrect(x + 3f, y + 2f, cw - 6f, 56f, 14f, if (hol) C.a(Theme.RED, .12f) else 0x0FFFFFFF)
                val dd = s.from(j)[2]
                g.text(Fa.d(dd), x + cw / 2, y + 22f, 17f, if (j == today) Theme.ON_ACCENT else if (hol) Theme.RED else Theme.TEXT, 0, 2)
                val od = o.from(j)
                g.text(Fa.d(od[2]) + (if (od[2] == 1) " " + o.month(od[0], od[1]).third.take(6) else ""), x + cw / 2, y + 42f, 9.5f, if (j == today) 0xCC0A0710.toInt() else Theme.TEXT3, 0, 0)
                if (e.isNotEmpty()) { var dx = x + cw / 2 - (min(e.size, 4) - 1) * 4f; for (q in e.take(4)) { g.circle(dx, y + 52f, 2.2f, q.color); dx += 8f } }
            }
        }.also { n -> n.onTapAt = { tx, ty -> val cw = n.w / 7; val c = ((n.w - tx) / cw).toInt().coerceIn(0, 6); val r = ((ty - 32f) / 62f).toInt(); val j = first + r * 7 + c; if (ty > 32f && j in st until st + len) dayInfo(app, j) } }
        out += GlassCard(grid, pad = 10f, glow = Theme.accent)
        val conv = listOf(CalSystems.JALALI, CalSystems.GREG, CalSystems.HIJRI).filter { it !== s }
        out += FW.card(FW.title("تبدیل این ماه"), Label(rtl(CalSystems.conversion(s, st, len, conv + (if (o !in conv && o !== s) listOf(o) else emptyList()))), 13f, Theme.TEXT2, 0, 1, 1.8f),
            FW.note("${Fa.d(len)} روز · هفته‌های ${Fa.d(weekNo(s, st))} تا ${Fa.d(weekNo(s, st + len - 1))} سال · نیمه‌ی ${if (s.from(st)[1] <= 6) "نخست" else "دوم"} سال", 1))
        val allEv = evs.withIndex().flatMap { (i, l) -> l.map { st + i to it } }
        if (allEv.isNotEmpty()) out += FW.card(FW.title("مناسبت‌های ماه", "${Fa.d(allEv.size)} مورد"), RowList(allEv.take(80).map { (j, e) -> RowList.Row4(e.title, CalSystems.label(s, j, false) + " · " + (if (j >= today) "${Fa.d(j - today)} روز مانده" else "${Fa.d(today - j)} روز گذشته"), null, e.color, strong = e.holiday) }, 56f) { i -> dayInfo(app, allEv[i].first) })
    }

    private fun yearView(app: NojumApp, out: ArrayList<Node>) {
        val s = s(); val y = s.from(anchor)[0]; val ms = s.months(y); val today = FT.todayJdn()
        val ylen = s.startOfYear(y + 1) - s.startOfYear(y)
        out += FW.tiles(listOf(Triple("طول سال", "${Fa.d(ylen)} روز", Theme.accent), Triple("ماه‌ها", Fa.d(ms.size), FW.BLUE), Triple("آغاز سال", CalSystems.label(CalSystems.GREG, s.startOfYear(y)), FW.VIOLET)), 3, 64f, 13f)
        // 12-13 mini months
        val cols = 3; val mh = 150f; val rowsN = (ms.size + cols - 1) / cols
        out += GlassCard(Custom(rowsN * (mh + 8f)) { g, w, _ ->
            val cw = (w - (cols - 1) * 8f) / cols
            for ((i, st) in ms.withIndex()) { val c = i % cols; val r = i / cols; val x = w - (c + 1) * cw - c * 8f; val y0 = r * (mh + 8f)
                val len = s.monthLen(st); val d = s.from(st)
                g.rrect(x, y0, cw, mh, 14f, 0x10FFFFFF); g.text(g.ellip(s.month(d[0], d[1]).third, cw - 8f, 12f, 2), x + cw / 2, y0 + 14f, 12f, Theme.accent, 0, 2)
                val sw = (cw - 6f) / 7; val fwd = Math.floorMod(st - weekStart(st), 7)
                for (k in 0 until len) { val p = k + fwd; val cc = p % 7; val rr = p / 7; val j = st + k
                    val cx = x + cw - 3f - sw * cc - sw / 2; val cy = y0 + 34f + rr * 18f
                    if (j == today) g.circle(cx, cy, 8f, Theme.accent)
                    g.text(Fa.d(k + 1), cx, cy, 9f, if (j == today) Theme.ON_ACCENT else if (CalMath.weekdaySat0(j) == 6) Theme.RED else Theme.TEXT2, 0, 0) }
            }
        }.also { n -> n.onTapAt = { tx, ty -> val cw = (n.w - (cols - 1) * 8f) / cols; val c = ((n.w - tx) / (cw + 8f)).toInt(); val r = (ty / (mh + 8f)).toInt(); val i = r * cols + c
            if (i in ms.indices) { anchor = ms[i]; view = 2; refresh() } } }, pad = 10f)
        // conversion lines per month
        val conv = listOf(CalSystems.JALALI, CalSystems.GREG, CalSystems.HIJRI).filter { it !== s }
        out += FW.card(listOf(FW.title("تبدیل ماه‌ها در این سال")) + ms.map { st -> Label(rtl(CalSystems.conversion(s, st, s.monthLen(st), conv)), 12f, Theme.TEXT2, 0, 1, 1.7f) as Node }, gap = 6f)
        // exact season moments for the Gregorian year(s) this year overlaps
        val gy = CalMath.jdnToGregorian(s.startOfYear(y) + 100)[0]
        out += seasonsCard(gy)
    }

    fun seasonsCard(gy: Int): Node {
        val z = FT.zone()
        val rows = Seasons.year(gy).map { (se, ms) -> val t = FT.zdt(ms, z); val jd = FT.jdnOf(ms, z)
            RowList.Row4(when (se) { Season.MARCH_EQUINOX -> "اعتدال بهاری · تحویل سال"; Season.JUNE_SOLSTICE -> "انقلاب تابستانی"; Season.SEPTEMBER_EQUINOX -> "اعتدال پاییزی"; else -> "انقلاب زمستانی · یلدا" },
                "${FT.jLong(jd)} · ${FT.gLong(jd)}", FT.hms(ms, z), when (se) { Season.MARCH_EQUINOX -> Theme.GREEN; Season.JUNE_SOLSTICE -> FW.AMBER; Season.SEPTEMBER_EQUINOX -> 0xFFFF8A3D.toInt(); else -> FW.BLUE }) }
        return FW.card(FW.title("لحظه‌ی دقیق فصل‌ها در ${Fa.d(gy)} میلادی", "به وقت ${z.id} · الگوریتم میوس با ΔT"), RowList(rows, 58f))
    }

    private fun decadeView(app: NojumApp, out: ArrayList<Node>) {
        val s = s(); val y0 = s.from(anchor)[0] / 10 * 10
        val rows = (0 until 10).map { k -> val y = max(1, y0 + k); val st = s.startOfYear(y); val len = s.startOfYear(y + 1) - st
            RowList.Row4("${s.yearLabel(y)}", "آغاز: ${CalSystems.label(CalSystems.GREG, st)} · ${CalSystems.label(CalSystems.JALALI, st)}", "${Fa.d(len)} روز",
                if (len == 366 || len == 355 || len == 385 || len == 384 || len == 383) FW.AMBER else Theme.accent2, valueColor = if (len % 365 == 1 || len == 355) FW.AMBER else Theme.TEXT2) }
        out += FW.card(FW.title("ده سال", "سال‌های کبیسه به رنگ کهربایی"), RowList(rows, 60f) { i -> anchor = s.startOfYear(max(1, y0 + i)); view = 3; refresh() })
    }

    private fun centuryView(app: NojumApp, out: ArrayList<Node>) {
        val s = s(); val c0 = s.from(anchor)[0] / 100 * 100
        val key = "${s.id}|$c0"
        @Suppress("UNCHECKED_CAST")
        val lens = cache.getOrPut(key) { (0 until 101).map { s.startOfYear(max(1, c0 + it)) } } as List<Int>
        out += GlassCard(Custom(10 * 40f + 20f) { g, w, _ ->
            val cw = w / 10; val ty = s.from(FT.todayJdn())[0]
            for (k in 0 until 100) { val y = c0 + k; if (y < 1) continue; val c = k % 10; val r = k / 10; val x = w - (c + 1) * cw; val yy = r * 40f
                val len = lens[k + 1] - lens[k]; val leap = len == 366 || len == 355 || len >= 383
                g.rrect(x + 2f, yy + 2f, cw - 4f, 36f, 9f, if (y == ty) C.a(Theme.accent, .9f) else if (leap) C.a(FW.AMBER, .18f) else 0x10FFFFFF)
                g.text(Fa.d(y % 100), x + cw / 2, yy + 20f, 12f, if (y == ty) Theme.ON_ACCENT else if (leap) FW.AMBER else Theme.TEXT2, 0, 1) }
            g.text("سده‌ی ${Fa.d(c0 / 100 + 1)} — رقم‌ها دو رقم آخر سال‌اند", w / 2, 410f, 11f, Theme.TEXT3, 0, 0)
        }.also { n -> n.onTapAt = { tx, ty -> val cw = n.w / 10; val c = ((n.w - tx) / cw).toInt(); val r = (ty / 40f).toInt(); val k = r * 10 + c
            if (k in 0..99 && c0 + k >= 1) { anchor = s.startOfYear(c0 + k); view = 3; refresh() } } }, pad = 10f)
        val leapN = (0 until 100).count { val l = lens[it + 1] - lens[it]; c0 + it >= 1 && (l == 366 || l == 355 || l >= 383) }
        out += FW.note("${Fa.d(leapN)} سال کبیسه (یا پُر) در این سده. روی هر سال بزنید تا نمای سال باز شود.", 1)
    }
}

/** occasions6: category toggles + browse by category + personal calendar editor + device calendar link. */
object Occasions6Page : FPage() {
    private var app: NojumApp? = null
    var cat = -1; var nTitle = ""; var nCal = 0; var nY = 0; var nM = 1; var nD = 1; var nYearly = true
    override fun onOpen(app: NojumApp) { this.app = app }
    override fun content(app: NojumApp): List<Node> {
        this.app = app; val kv = app.s.kv
        val out = ArrayList<Node>()
        out += FW.hero("تقویم‌های مناسبت", "${Fa.d(V6Events.list.size)} مناسبت در ${Fa.d(V6Events.CATS.size)} دسته — هر دسته را روشن یا خاموش کنید", "star", FW.AMBER)
        out += FW.card(listOf(FW.title("دسته‌ها", "نمایش در ماه، روز، اعلان و ویجت")) + V6Events.CATS.map { (id, nm) ->
            val n = V6Events.list.count { it.cat == id }
            ListItem(nm, if (id == "personal") "${Fa.d(V6Events.personal(kv).size)} رویداد" else if (id == "device") (if (V6Hooks.calendarAllowed?.invoke() == true) "دسترسی داده شده" else "نیاز به اجازه‌ی تقویم") else "${Fa.d(n)} مناسبت", "calendar", V6Events.color(id),
                trailing = Switch(V6Events.on(kv, id)) { on -> kv.put("ev6.$id", on); if (id == "device" && on) app.host.action("calendarPerm"); app.host.refreshNotification() }) { cat = V6Events.CATS.indexOfFirst { it.first == id }; refresh() } as Node }, gap = 2f)
        if (cat >= 0) { val id = V6Events.CATS[cat].first; val today = FT.todayJdn()
            val items = V6Events.list.filter { it.cat == id }.map { e -> val j = nextJdn(e, today); e to j }.sortedBy { it.second }
            if (items.isNotEmpty()) out += FW.card(FW.title(V6Events.CATS[cat].second, "به ترتیب نزدیک‌ترین"), RowList(items.map { (e, j) -> RowList.Row4(e.title, FT.jLong(j), if (j == today) "امروز" else "${Fa.d(j - today)} روز", V6Events.color(id)) }, 58f))
        }
        // personal calendar
        val pl = V6Events.personal(kv)
        out += FW.card(FW.title("تقویم شخصی", "تولدها، سالگردها و رویدادهای خودتان"),
            FField("عنوان رویداد", nTitle, FInput.FA, "star", app) { nTitle = it },
            SelChips(listOf("شمسی", "قمری", "میلادی"), nCal) { nCal = it; refresh() },
            FW.field("تاریخ", if (nY == 0) "انتخاب کنید" else "${Fa.d(nD)} ${(when (nCal) { 1 -> Fa.hMonths; 2 -> Fa.gMonths; else -> Fa.months })[nM - 1]} ${Fa.d(nY)}") {
                val t = FT.todayJdn(); val cur = when (nCal) { 1 -> HijriCache.of(t).let { intArrayOf(it.year, it.month, it.day) }; 2 -> CalMath.jdnToGregorian(t); else -> Jalali.fromJdn(t).let { intArrayOf(it.year, it.month, it.day) } }
                FPick.date(app, "تاریخ رویداد", when (nCal) { 1 -> 2; 2 -> 1; else -> 0 }, if (nY == 0) cur[0] else nY, nM, nD) { y, m, d -> nY = y; nM = m; nD = d; refresh() } },
            ListItem("تکرار هر سال", null, "convert", trailing = Switch(nYearly) { nYearly = it }),
            Button("افزودن به تقویم", "plus") { if (nTitle.isBlank() || nY == 0) { app.toast("عنوان و تاریخ را وارد کنید"); return@Button }
                V6Events.savePersonal(kv, pl + V6Events.Personal(System.currentTimeMillis(), nTitle.trim(), nCal, nY, nM, nD, nYearly, Theme.presets[pl.size % Theme.presets.size].accent)); nTitle = ""; nY = 0; app.toast("افزوده شد"); refresh() })
        if (pl.isNotEmpty()) out += FW.card(FW.title("رویدادهای من", "برای حذف بزنید"), RowList(pl.map { RowList.Row4(it.title, "${Fa.d(it.d)} ${(when (it.cal) { 1 -> Fa.hMonths; 2 -> Fa.gMonths; else -> Fa.months })[it.m - 1]} ${Fa.d(it.y)}" + if (it.yearly) " · هر سال" else "", null, it.color) }, 56f) { i ->
            Feat.showDialog(app, Dialog("حذف «${pl[i].title}»؟", Label("این رویداد از تقویم شخصی حذف می‌شود.", 13f, Theme.TEXT2), listOf("حذف" to { V6Events.savePersonal(kv, pl.filterIndexed { k, _ -> k != i }); refresh() }, "انصراف" to {}))) })
        out += FW.card(FW.title("تقویم گوشی و گوگل"), FW.note("رویدادهای همه‌ی حساب‌های تقویم گوشی (گوگل، سامسونگ، Outlook…) با اجازه‌ی «خواندن تقویم» در نمای روز، هفته و ماه کنار مناسبت‌ها دیده می‌شوند. برنامه چیزی در تقویم شما نمی‌نویسد.", 1),
            Button("اجازه‌ی خواندن تقویم", "calendar", filled = false) { app.host.action("calendarPerm") })
        return out
    }
    fun nextJdn(e: V6Events.Ev, today: Int): Int {
        for (k in 0 until 400) { val j = today + k
            val hit = when (e.cal) { 'J' -> Jalali.fromJdn(j).let { it.month == e.m && it.day == e.d }; 'H' -> HijriCache.of(j).let { it.month == e.m && it.day == e.d }; else -> CalMath.jdnToGregorian(j).let { it[1] == e.m && it[2] == e.d } }
            if (hit) return j }
        return today + 400
    }
}

/** calfmt: date formats, weekday style, Gregorian month names, 12/24 h, digits, week start, half-year, school year. */
object CalFormatPage : FPage() {
    override fun content(app: NojumApp): List<Node> {
        val kv = app.s.kv; val t = FT.todayJdn(); val j = Jalali.fromJdn(t); val g = CalMath.jdnToGregorian(t); val h = HijriCache.of(t)
        fun ch(k: String, items: List<String>, def: Int = 0) = SelChips(items, kv.int(k, def), Theme.accent, 12f) { kv.put(k, it); DateFmt.load(kv); app.restyle(); app.host.refreshNotification(); refresh() }
        fun ex(st: Int, y: Int, m: Int, d: Int, names: Array<String>) = (0 until DateFmt.FORMATS.size).map { DateFmt.fmt(it, y, m, d, names) }
        val out = ArrayList<Node>()
        out += FW.card(FW.title("قالب تاریخ شمسی"), ch("fmt.j", ex(0, j.year, j.month, j.day, Fa.months)))
        out += FW.card(FW.title("قالب تاریخ میلادی"), ch("fmt.g", ex(0, g[0], g[1], g[2], Fa.gMonths)))
        out += FW.card(FW.title("قالب تاریخ قمری"), ch("fmt.h", ex(0, h.year, h.month, h.day, Fa.hMonths)))
        out += FW.card(FW.title("نام روزهای هفته"), ch("fmt.wd", DateFmt.WD_STYLES))
        out += FW.card(FW.title("نام ماه‌های میلادی به فارسی"), ch("fmt.gnames", DateFmt.G_NAMES))
        out += FW.card(FW.title("ساعت"), SelChips(listOf("۲۴ ساعته (۱۷:۳۰)", "۱۲ ساعته (۵:۳۰ ب‌ظ)"), if (kv.bool("fmt.h12", false)) 1 else 0) { kv.put("fmt.h12", it == 1); DateFmt.load(kv); app.restyle(); app.host.refreshNotification(); refresh() })
        out += FW.card(FW.title("ارقام در ویجت و اعلان"), ch("fmt.wdigits", listOf("مانند برنامه", "همیشه فارسی ۱۲۳", "همیشه انگلیسی 123")))
        out += FW.card(FW.title("نیمه‌ی سال و سال تحصیلی"),
            FW.kv(listOf("امروز" to FT.jLong(t), "نیمه‌ی سال" to (if (j.month <= 6) "نیمه‌ی نخست (فروردین تا شهریور)" else "نیمه‌ی دوم (مهر تا اسفند)"),
                "هفته‌ی سال (از نوروز)" to Fa.d(CalViewsPage.weekNo(CalSystems.JALALI, t)), "روز سال" to "${Fa.d(t - Jalali.nowruzJdn(j.year) + 1)} از ${Fa.d(Jalali.yearLength(j.year))}",
                "سال تحصیلی" to schoolYear(j.year, j.month), "نیم‌سال دانشگاه" to (if (j.month in 7..10) "نیم‌سال اول" else if (j.month in 11..12 || j.month in 1..3) "نیم‌سال دوم" else "تابستان")   /* review 3-L15 */), rowH = 36f),
            ListItem("نمایش سال تحصیلی در صفحه‌ی امروز", null, "book", trailing = Switch(kv.bool("fmt.school", false)) { kv.put("fmt.school", it); app.rebuild() }))
        return out
    }
    fun schoolYear(y: Int, m: Int): String { val s = if (m >= 7) y else y - 1; return "${Fa.d(s)}–${Fa.d(s + 1)}" }
}

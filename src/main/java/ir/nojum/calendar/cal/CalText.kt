package ir.nojum.calendar.cal

/** Languages for names / formatting. */
enum class Lang { FA, AR, EN }

/** Month / weekday names, digit conversion and date formatting. Persian strings use ی / ک (U+06CC / U+06A9). */
object CalText {
    val JALALI_MONTHS_FA = arrayOf("فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور", "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند")
    val JALALI_MONTHS_EN = arrayOf("Farvardin", "Ordibehesht", "Khordad", "Tir", "Mordad", "Shahrivar", "Mehr", "Aban", "Azar", "Dey", "Bahman", "Esfand")
    /** Arabic-script transliteration used in Arabic texts for the Iranian solar months */
    val JALALI_MONTHS_AR = arrayOf("فروردين", "أرديبهشت", "خرداد", "تير", "مرداد", "شهريور", "مهر", "آبان", "آذر", "دي", "بهمن", "إسفند")
    /** Zodiacal (برجی) month names: حمل … حوت (used in Afghanistan / traditional almanacs) */
    val ZODIAC_MONTHS_FA = arrayOf("حمل", "ثور", "جوزا", "سرطان", "اسد", "سنبله", "میزان", "عقرب", "قوس", "جدی", "دلو", "حوت")
    /** Old Iranian season names */
    val SEASONS_FA = arrayOf("بهار", "تابستان", "پاییز", "زمستان")

    val HIJRI_MONTHS_FA = arrayOf("محرم", "صفر", "ربیع‌الاول", "ربیع‌الثانی", "جمادی‌الاول", "جمادی‌الثانی", "رجب", "شعبان", "رمضان", "شوال", "ذی‌القعده", "ذی‌الحجه")
    /** v13.1.7: full (honorific) Persian names of the Hijri months, as on the official calendar of the Institute of Geophysics. */
    val HIJRI_MONTHS_FULL_FA = arrayOf("محرّم الحرام", "صفر المظفّر", "ربیع‌الاوّل", "ربیع‌الثانی", "جمادی‌الاولی", "جمادی‌الثانیه", "رجب المرجّب", "شعبان المعظّم", "رمضان المبارک", "شوّال المکرّم", "ذی‌القعدة الحرام", "ذی‌الحجّة الحرام")
    val HIJRI_MONTHS_AR = arrayOf("محرّم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوّال", "ذو القعدة", "ذو الحجة")
    val HIJRI_MONTHS_EN = arrayOf("Muharram", "Safar", "Rabi' al-Awwal", "Rabi' al-Thani", "Jumada al-Ula", "Jumada al-Akhirah", "Rajab", "Sha'ban", "Ramadan", "Shawwal", "Dhu al-Qa'dah", "Dhu al-Hijjah")

    val GREG_MONTHS_FA = arrayOf("ژانویه", "فوریه", "مارس", "آوریل", "مه", "ژوئن", "ژوئیه", "اوت", "سپتامبر", "اکتبر", "نوامبر", "دسامبر")
    val GREG_MONTHS_AR = arrayOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")
    val GREG_MONTHS_EN = arrayOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")

    /** index 0 = Saturday … 6 = Friday */
    val WEEKDAYS_FA = arrayOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه")
    val WEEKDAYS_FA_SHORT = arrayOf("ش", "ی", "د", "س", "چ", "پ", "ج")
    val WEEKDAYS_AR = arrayOf("السبت", "الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة")
    val WEEKDAYS_EN = arrayOf("Saturday", "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday")
    val WEEKDAYS_EN_SHORT = arrayOf("Sa", "Su", "Mo", "Tu", "We", "Th", "Fr")

    fun jalaliMonth(m: Int, lang: Lang = Lang.FA) = when (lang) { Lang.FA -> JALALI_MONTHS_FA; Lang.AR -> JALALI_MONTHS_AR; Lang.EN -> JALALI_MONTHS_EN }[m - 1]
    fun hijriMonth(m: Int, lang: Lang = Lang.FA) = when (lang) { Lang.FA -> HIJRI_MONTHS_FA; Lang.AR -> HIJRI_MONTHS_AR; Lang.EN -> HIJRI_MONTHS_EN }[m - 1]
    fun gregorianMonth(m: Int, lang: Lang = Lang.FA) = when (lang) { Lang.FA -> GREG_MONTHS_FA; Lang.AR -> GREG_MONTHS_AR; Lang.EN -> GREG_MONTHS_EN }[m - 1]
    fun weekday(sat0: Int, lang: Lang = Lang.FA) = when (lang) { Lang.FA -> WEEKDAYS_FA; Lang.AR -> WEEKDAYS_AR; Lang.EN -> WEEKDAYS_EN }[sat0]

    // ---------------- digits ----------------
    private const val FA_DIGITS = "۰۱۲۳۴۵۶۷۸۹"
    private const val AR_DIGITS = "٠١٢٣٤٥٦٧٨٩"

    /** Latin → Persian digits (also converts Arabic-Indic digits to Persian). */
    fun toPersianDigits(s: CharSequence): String {
        val sb = StringBuilder(s.length)
        for (c in s) sb.append(when (c) { in '0'..'9' -> FA_DIGITS[c - '0']; in '٠'..'٩' -> FA_DIGITS[c - '٠']; else -> c })
        return sb.toString()
    }
    fun toArabicDigits(s: CharSequence): String {
        val sb = StringBuilder(s.length)
        for (c in s) sb.append(when (c) { in '0'..'9' -> AR_DIGITS[c - '0']; in '۰'..'۹' -> AR_DIGITS[c - '۰']; else -> c })
        return sb.toString()
    }
    /** Persian/Arabic-Indic → Latin digits; also maps Persian decimal separator '٫' to '.'. */
    fun toLatinDigits(s: CharSequence): String {
        val sb = StringBuilder(s.length)
        for (c in s) sb.append(when (c) { in '۰'..'۹' -> '0' + (c - '۰'); in '٠'..'٩' -> '0' + (c - '٠'); '٫' -> '.'; else -> c })
        return sb.toString()
    }
    fun digits(s: CharSequence, lang: Lang) = when (lang) { Lang.FA -> toPersianDigits(s); Lang.AR -> toArabicDigits(s); Lang.EN -> toLatinDigits(s) }
    fun num(n: Int, lang: Lang = Lang.FA) = digits(n.toString(), lang)
    /** Normalize Arabic letters ي / ك to Persian ی / ک. */
    fun normalizePersian(s: String) = s.replace('ي', 'ی').replace('ك', 'ک').replace('ى', 'ی')

    private val ORD_FA = arrayOf("", "یکم", "دوم", "سوم", "چهارم", "پنجم", "ششم", "هفتم", "هشتم", "نهم", "دهم",
        "یازدهم", "دوازدهم", "سیزدهم", "چهاردهم", "پانزدهم", "شانزدهم", "هفدهم", "هجدهم", "نوزدهم", "بیستم",
        "بیست و یکم", "بیست و دوم", "بیست و سوم", "بیست و چهارم", "بیست و پنجم", "بیست و ششم", "بیست و هفتم",
        "بیست و هشتم", "بیست و نهم", "سی‌ام", "سی و یکم")
    /** Persian ordinal word for 1…31 (e.g. day of month: «یکم»). */
    fun ordinalFa(n: Int) = if (n in 1..31) ORD_FA[n] else toPersianDigits("${n}م")

    // ---------------- formatting ----------------
    /**
     * Pattern tokens: yyyy / yy year, MMMM month name, MM 2-digit month, M month, dd / d day, EEEE weekday name,
     * E short weekday (FA/EN), DO Persian ordinal day. Everything else is literal. Digits rendered per [lang].
     * Example: format(JalaliDate(1405,8,22), "EEEE d MMMM yyyy") → «جمعه ۲۲ آبان ۱۴۰۵».
     */
    fun format(y: Int, m: Int, d: Int, weekdaySat0: Int, pattern: String, lang: Lang, monthName: (Int) -> String): String {
        val out = StringBuilder()
        var i = 0
        fun run(ch: Char): Int { var k = i; while (k < pattern.length && pattern[k] == ch) k++; return k - i }
        while (i < pattern.length) {
            val c = pattern[i]
            if (c == 'D' && pattern.startsWith("DO", i)) { out.append(ordinalFa(d)); i += 2; continue }
            val n = if (c in "yMdE") run(c) else 0
            when {
                c == 'y' -> { out.append(if (n == 2) "%02d".format(java.util.Locale.ROOT, Math.floorMod(y, 100)) else y.toString()); i += n }
                c == 'M' && n >= 3 -> { out.append(monthName(m)); i += n }
                c == 'M' -> { out.append(if (n == 2) "%02d".format(java.util.Locale.ROOT, m) else m.toString()); i += n }
                c == 'd' -> { out.append(if (n == 2) "%02d".format(java.util.Locale.ROOT, d) else d.toString()); i += n }
                c == 'E' && n >= 4 -> { out.append(weekday(weekdaySat0, lang)); i += n }
                c == 'E' -> { out.append(if (lang == Lang.EN) WEEKDAYS_EN_SHORT[weekdaySat0] else WEEKDAYS_FA_SHORT[weekdaySat0]); i += n }
                c == '\'' -> { val e = pattern.indexOf('\'', i + 1).let { if (it < 0) pattern.length else it }; out.append(pattern, i + 1, e); i = e + 1 }
                else -> { out.append(c); i++ }
            }
        }
        return digits(out, lang)
    }

    fun format(j: JalaliDate, pattern: String = "EEEE d MMMM yyyy", lang: Lang = Lang.FA) =
        format(j.year, j.month, j.day, j.weekday, pattern, lang) { jalaliMonth(it, lang) }
    fun format(h: HijriDate, pattern: String = "d MMMM yyyy", lang: Lang = Lang.FA) =
        format(h.year, h.month, h.day, CalMath.weekdaySat0(h.jdn), pattern, lang) { hijriMonth(it, lang) }
    fun format(g: GregorianDate, pattern: String = "d MMMM yyyy", lang: Lang = Lang.FA) =
        format(g.year, g.month, g.day, g.weekday, pattern, lang) { gregorianMonth(it, lang) }

    /** «۱۴:۰۵» style h:m for minutes-of-day (may exceed 24h; wraps). */
    fun hm(minutesOfDay: Int, lang: Lang = Lang.FA): String {
        val m = Math.floorMod(minutesOfDay, 1440)
        return digits("%02d:%02d".format(m / 60, m % 60), lang)
    }
}

/** Day differences and age. */
object DateDiff {
    fun daysBetween(a: JalaliDate, b: JalaliDate) = b.jdn - a.jdn
    fun daysBetween(aJdn: Int, bJdn: Int) = bJdn - aJdn

    class Age(
        val years: Int, val months: Int, val days: Int,
        val totalDays: Int, val totalWeeks: Int, val totalMonths: Int,
        /** days until next birthday (0 = today) */
        val daysToNextBirthday: Int,
        /** weekday (0=Sat) on which the person was born */
        val bornWeekday: Int,
        val hijriYears: Int,
    )

    /** Age in the Jalali calendar between [birth] and [on] (inclusive start, y/m/d borrow like the official converters). */
    fun age(birth: JalaliDate, on: JalaliDate): Age {
        require(on.jdn >= birth.jdn) { "date before birth" }
        var y = on.year - birth.year
        var m = on.month - birth.month
        var d = on.day - birth.day
        if (d < 0) {
            m--
            val pm = if (on.month == 1) 12 else on.month - 1
            val py = if (on.month == 1) on.year - 1 else on.year
            // L1: the monthly anniversary of day 31/30 in a shorter borrowed month is its last day (born 1380/06/31, on 1405/01/01 → 1 d, not −1)
            val pl = Jalali.monthLength(py, pm)
            d = on.day + (pl - minOf(birth.day, pl))
        }
        if (m < 0) { y--; m += 12 }
        val total = on.jdn - birth.jdn
        // next birthday (29/30 Esfand in non-leap years → 29 Esfand / 1 Farvardin handled by clamping)
        fun bd(year: Int) = Jalali.toJdn(year, birth.month, minOf(birth.day, Jalali.monthLength(year, birth.month)))
        var nb = bd(on.year); if (nb < on.jdn) nb = bd(on.year + 1)
        val hb = Hijri.fromJdn(birth.jdn, HijriMode.TABULAR); val ho = Hijri.fromJdn(on.jdn, HijriMode.TABULAR)
        var hy = ho.year - hb.year; if (ho.month < hb.month || (ho.month == hb.month && ho.day < hb.day)) hy--
        return Age(y, m, d, total, total / 7, y * 12 + m, nb - on.jdn, birth.weekday, hy)
    }
}

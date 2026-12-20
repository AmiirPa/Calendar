package ir.nojum.calendar.gfx.data

/**
 * v12: «اصطلاحات ساده» — traditional / astronomical terms ↔ plain Persian. Off by default (the original terms are kept);
 * when [on] the data layer (Real), the date notification and widgets use the plain wording. Every pair is also listed on the
 * glossary page with a one-line explanation. Replacement is whole-word only (never inside another word).
 */
object Terms {
    @JvmStatic @Volatile var on = true   // v12.0.3: plain Persian is the default (also migrated on upgrade)
    /** term, plain wording, explanation. */
    class T(val term: String, val plain: String, val why: String, val auto: Boolean = true)
    val SIGNS = listOf("حمل", "ثور", "جوزا", "سرطان", "اسد", "سنبله", "میزان", "عقرب", "قوس", "جدی", "دلو", "حوت")
    /** v12.0.3 (user): signs are named by today's month names + the animal: «حمل» → «برج فروردین (قوچ)». */
    val SIGN_ANIMAL = listOf("قوچ", "گاو", "دوپیکر", "خرچنگ", "شیر", "خوشه", "ترازو", "کژدم", "کمان", "بز", "آب‌ریز", "ماهی")
    val SIGN_MONTH = listOf("فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور", "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند")
    val SIGNS_PLAIN = SIGN_MONTH.indices.map { "${SIGN_MONTH[it]} (${SIGN_ANIMAL[it]})" }
    private val ORD = listOf("یکم", "دوم", "سوم", "چهارم", "پنجم", "ششم", "هفتم", "هشتم", "نهم", "دهم", "یازدهم", "دوازدهم")
    val ALL: List<T> = SIGNS.indices.map { T("برج " + SIGNS[it], "برج " + SIGNS_PLAIN[it], "برج ${ORD[it]} منطقةالبروج (۳۰ درجه از دایرةالبروج)") } +
        // a bare sign name is replaced only right after «در» (e.g. «ماه در حمل») — «حمل»، «میزان»، «جدی»، «سرطان» are also everyday words
        SIGNS.indices.map { T(SIGNS[it], "برج " + SIGNS_PLAIN[it], "برج ${ORD[it]} منطقةالبروج") } + listOf(
        T("تابع حال قمر", "بسته به وضع ماه", "در نجوم سنتی: خوب یا بد بودنش به وضع ماه بستگی دارد"),
        T("تحت‌الشعاع", "نزدیک خورشید (پنهان در نور آن)", ""),
        T("قمر در عقرب", "ماه در برج آبان (کژدم)", "وقتی طول دایرةالبروجی ماه بین ۲۱۰ و ۲۴۰ درجه است (تفسیر سنتی)"),
        T("محاق", "ماه پنهان", "روزهای پایان ماه قمری که ماه دیده نمی‌شود"),
        T("هلال افزاینده", "هلال رو به بزرگ شدن", "باریکه‌ی روشن پس از ماه نو"),
        T("هلال کاهنده", "هلال رو به کوچک شدن", "باریکه‌ی روشن پیش از ماه نو"),
        T("تربیع اول", "نیمه‌ماه (رو به کامل شدن)", "نیمی از قرص روشن، رو به کامل شدن"),
        T("تربیع دوم", "نیمه‌ماه (رو به کاستن)", "نیمی از قرص روشن، رو به کاستن"),
        T("تربیع آخر", "نیمه‌ماه (رو به کاستن)", "نیمی از قرص روشن، رو به کاستن"),
        T("احدب افزاینده", "ماه رو به کامل شدن (بیش از نیمه روشن)", "بیش از نیمه روشن و رو به ماه کامل"),
        T("احدب کاهنده", "ماه رو به کاستن (بیش از نیمه روشن)", "بیش از نیمه روشن، پس از ماه کامل"),
        T("کوژ افزاینده", "ماه رو به کامل شدن (بیش از نیمه روشن)", "بیش از نیمه روشن و رو به ماه کامل"),
        T("کوژ کاهنده", "ماه رو به کاستن (بیش از نیمه روشن)", "بیش از نیمه روشن، پس از ماه کامل"),
        T("احدب", "ماه برآمده (بیش از نیمه روشن)", "قرص ماه بیش از نیمه روشن است"),
        T("بدر کامل", "ماه کامل", "قرص کاملاً روشن (شب چهاردهم)"),
        T("بدر", "ماه کامل", "قرص کاملاً روشن (شب چهاردهم)"),
        T("ممتزج", "خنثی (هم خوب هم بد)", "اصطلاح احکام نجوم سنتی"),
        T("سعد اکبر", "سعد بزرگ (بسیار خوش‌یمن)", "در نجوم سنتی: مشتری"),
        T("سعد اصغر", "سعد کوچک (خوش‌یمن)", "در نجوم سنتی: زهره"),
        T("نحس اکبر", "نحس بزرگ (بسیار بدیمن)", "در نجوم سنتی: زحل"),
        T("نحس اصغر", "نحس کوچک (بدیمن)", "در نجوم سنتی: مریخ"),
        T("سعد", "سعد (خوش‌یمن)", "در تقویم سنتی، روز یا ساعت مناسب"),
        T("نحس", "نحس (بدیمن)", "در تقویم سنتی، روز یا ساعت نامناسب"),
        T("قمر", "ماه", "ماه آسمان", auto = false),
        T("شمس", "خورشید", "", auto = false),
        T("زحل", "کیوان (زحل)", "ششمین سیاره"),
        T("مشتری", "مشتری (برجیس)", "پنجمین سیاره", auto = false),
        T("مریخ", "بهرام (مریخ)", "چهارمین سیاره"),
        T("زهره", "ناهید (زهره)", "دومین سیاره", auto = false),
        T("عطارد", "تیر (عطارد)", "نزدیک‌ترین سیاره به خورشید"),
        T("کسوف", "خورشیدگرفتگی", ""), T("خسوف", "ماه‌گرفتگی", ""),
        T("اقتران", "هم‌نشینی دو جرم در آسمان", "دو جرم با طول دایرةالبروجی برابر"),
        T("مقابله", "روبه‌روی هم", "اختلاف طول ۱۸۰ درجه", auto = false),
        T("تثلیث", "زاویه‌ی ۱۲۰ درجه", "از جنبه‌های نجومی"),
        T("تسدیس", "زاویه‌ی ۶۰ درجه", "از جنبه‌های نجومی"),
        T("رجعت", "حرکت ظاهری رو به عقب", "سیاره از دید زمین چند هفته عقب‌گرد به نظر می‌رسد"),
        T("راجع", "در حرکت رو به عقب", "", auto = false),
        T("طالع", "برج در حال طلوع", "نقطه‌ای از دایرةالبروج که در افق شرقی است", auto = false),
        T("منزل", "منزل ماه (یکی از ۲۸ بخش مسیر ماه)", "", auto = false),
        T("اعتدال بهاری", "برابری شب و روز در بهار", "آغاز فروردین"),
        T("اعتدال پاییزی", "برابری شب و روز در پاییز", "آغاز مهر"),
        T("انقلاب تابستانی", "بلندترین روز سال", "آغاز تیر"),
        T("انقلاب زمستانی", "بلندترین شب سال (یلدا)", "آغاز دی"),
        T("زوال", "نیمروز (ظهر شرعی)", "عبور خورشید از نصف‌النهار"),
        T("فجر", "سپیده‌دم", "", auto = false), T("شفق", "سرخی پس از غروب", "", auto = false),
        T("اوج", "دورترین نقطه‌ی مدار", "", auto = false), T("حضیض", "نزدیک‌ترین نقطه‌ی مدار", "", auto = false),
        T("شرف", "بهترین جایگاه سیاره (سنتی)", "", auto = false), T("وبال", "جایگاه ضعیف سیاره (سنتی)", "", auto = false), T("هبوط", "پایین‌ترین جایگاه سیاره (سنتی)", "", auto = false),
        T("خالی‌السیر", "ماه بی‌اتصال (سنتی)", "ماه تا خروج از برج، جنبه‌ی اصلی دیگری نمی‌سازد"),
        T("تحویل سال", "لحظه‌ی آغاز سال نو", "عبور خورشید از نقطه‌ی اعتدال بهاری"),
    )
    /** v12.0.11: already-plain phrases are copied as they are → plain() is idempotent (no «سعد (خوش‌یمن) (خوش‌یمن)»). */
    private val plainSorted by lazy { ALL.filter { it.auto && it.plain != it.term && it.plain.length > 3 }.sortedByDescending { it.plain.length } }
    private val sorted by lazy { ALL.filter { it.auto }.sortedByDescending { it.term.length } }
    private val bare = SIGNS.toHashSet()
    private fun isLetter(c: Char) = c.isLetter() || c == '\u200C'
    /** Whole-word replacement of every known term (longest first). Returns [s] unchanged when [on] is false. */
    fun plain(s: String): String {
        if (!on || s.isEmpty()) return s
        val sb = StringBuilder(); var i = 0
        outer@ while (i < s.length) {
            if (i == 0 || !isLetter(s[i - 1])) for (t in plainSorted) if (s.startsWith(t.plain, i)) { sb.append(t.plain); i += t.plain.length; continue@outer }
            if (i == 0 || !isLetter(s[i - 1])) for (t in sorted) {
                // v12.0.11: idempotent — text that already carries the plain wording («سعد (خوش‌یمن)») is kept, never wrapped twice
                if (s.startsWith(t.term, i)) { val e = i + t.term.length; if (e == s.length || !isLetter(s[e])) {
                    if (t.term in bare && t.plain.startsWith("برج") && !(i == 0 && e == s.length) && !sb.endsWith("در ")) continue
                    sb.append(t.plain); i = e; continue@outer } }
            }
            sb.append(s[i]); i++
        }
        return DUP.replace(sb.toString(), "$1")   // #97: «نحس (بدیمن) (بدیمن)» → «نحس (بدیمن)»
    }
    private val DUP = Regex("(\\([^()]+\\))(?:[\\s\u200c]*\\1)+")
    /** Zodiac sign name for display: «حوت» or, plain, «ماهی». */
    fun sign(i: Int): String = if (on) "برج " + SIGNS_PLAIN[i.coerceIn(0, 11)] else SIGNS[i.coerceIn(0, 11)]
    /** Short plain sign name for tight places (chips, widgets): «فروردین». */
    fun signShort(i: Int): String = if (on) SIGN_MONTH[i.coerceIn(0, 11)] else SIGNS[i.coerceIn(0, 11)]
}


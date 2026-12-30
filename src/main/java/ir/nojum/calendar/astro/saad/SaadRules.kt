package ir.nojum.calendar.saad

/**
 * 13.2.1 — one place that turns the sourced day texts into the three labels the UI shows (سعد / نحس / عادی), with the rule and its
 * source for every label. Pure (kotlin-stdlib only) so it is tested on the JVM (test/saad/SaadRulesTest.kt).
 *
 * Rules (only texts already quoted in [Sources], each named with book/volume/page):
 *  1. Bihar al-Anwar 59/54 — the twelve yearly nahs days ([Sources.YEARLY_NAHS]) → نحس.
 *  2. Makarim al-Akhlaq 1/474–475 — the 30 days of the lunar month ([Sources.MAKARIM_DAYS]):
 *       the text calls the day good → سعد; good with a named exception → سعد (the exception is shown); «ممزوج» → عادی;
 *       bad/nahs → نحس.
 *  A nahs rule wins over a sa'd rule (the same order as [SaadCalendar.Day.combinedVerdict]).
 *  No weekday rule: the repo quotes no sourced weekday text, so none is applied (nothing is invented).
 *  Qamar dar aqrab (al-Kafi 8/275) concerns travel and marriage only; it is shown beside the verdict, never folded into it.
 *
 * Day boundary: a lunar (Hijri) day begins at sunset. The label of a civil date is the lunar day of that date's daylight
 * (from the previous evening's sunset to this evening's sunset); from this evening's sunset the next lunar day is in force.
 */
enum class DayClass(val fa: String) { SAAD("سعد"), NAHS("نحس"), NORMAL("عادی") }

class SaadRule(val code: String, val effect: DayClass, val textFa: String, val source: String)

class DayVerdict(val hijriMonth: Int, val hijriDay: Int, val cls: DayClass, val rules: List<SaadRule>, val keyword: String, val yearlyNahs: Boolean) {
    /** the rule that decided the label */
    val decisive: SaadRule get() = rules.firstOrNull { it.effect == cls } ?: rules.first()
    val reasonFa: String get() = decisive.textFa
    val sourceFa: String get() = decisive.source
    /** One line for cards, widgets and notifications: «نحس · روز نحس سال (بحار) · مکارم: «…»». Keeps the «مکارم: » suffix older callers split on. */
    val short: String get() = cls.fa + " · " + (if (yearlyNahs) "روز نحس سال (بحار) · " else "") + "مکارم: «" + keyword + "»"
}

object SaadRules {
    const val BOUNDARY_FA = "مرز روز: در تقویم قمری روز از غروب آفتاب آغاز می‌شود. برچسب هر تاریخ برای روز قمریِ روشنایی همان تاریخ است " +
        "(از غروب شب قبل تا غروب همان روز)؛ از غروب امروز، روز قمری بعد آغاز می‌شود."
    const val NO_WEEKDAY_FA = "قاعده‌ی روز هفته اعمال نشده، چون متن منبع‌داری برای آن در برنامه نیست."
    val BIHAR_SRC: String get() = Sources.BIHAR_NAHS.book + "، " + Sources.BIHAR_NAHS.ref
    fun makarimSrc(day: Int) = Sources.MAKARIM_REF + "، روز " + Cal.fa(day)

    /** [hm] 1-based Hijri month (1 = محرم), [hd] day 1…30. */
    fun classify(hm: Int, hd: Int): DayVerdict {
        val m = hm.coerceIn(1, 12); val d = hd.coerceIn(1, 30)
        val md = SaadCalendar.makarim(d)
        val rules = ArrayList<SaadRule>(2)
        val yearly = Sources.YEARLY_NAHS[m - 1] == d
        if (yearly) rules += SaadRule("bihar_yearly", DayClass.NAHS, "از دوازده روز نحس سال (" + Cal.fa(d) + " " + Cal.HIJRI_MONTHS[m - 1] + ")", BIHAR_SRC)
        val (eff, txt) = when (md.verdict) {
            Verdict.GOOD -> DayClass.SAAD to "مکارم این روز ماه را نیک شمرده: «" + md.keyword + "»"
            Verdict.GOOD_WITH_EXCEPTION -> DayClass.SAAD to "مکارم این روز را نیک شمرده، با استثنایی که نام برده: «" + md.keyword + "»"
            Verdict.MIXED -> DayClass.NORMAL to "مکارم این روز را «ممزوج» (نه نیک و نه نحس) خوانده: «" + md.keyword + "»"
            Verdict.BAD -> DayClass.NAHS to "مکارم این روز را ناپسند/نحس شمرده: «" + md.keyword + "»"
        }
        rules += SaadRule("makarim_" + d, eff, txt, makarimSrc(d))
        val cls = if (rules.any { it.effect == DayClass.NAHS }) DayClass.NAHS else eff
        return DayVerdict(m, d, cls, rules, md.keyword, yearly)
    }

    /** How many lunar days after the civil date's own lunar day is in force at [nowMs]: 1 from sunset on, else 0 (see [BOUNDARY_FA]). */
    fun lunarShiftAt(nowMs: Long, sunsetMs: Long): Int = if (sunsetMs > 0 && nowMs >= sunsetMs) 1 else 0
}

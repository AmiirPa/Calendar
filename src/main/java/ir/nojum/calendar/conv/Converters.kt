package ir.nojum.calendar.conv

/** Index of every converter/calculator screen for the UI (Module F builds its menu from this). */
object Converters {
    enum class Kind { UNIT, TRADITIONAL, COOKING, SIZES, NUMBER_BASE, ROMAN, ABJAD, DIGITS, WORDS, TIMEZONE, CURRENCY, IRAN_MARKET,
        GOLD, PERCENT, DISCOUNT, BMI, LOAN, TIP, VAT }
    data class Entry(val id: String, val fa: String, val en: String, val icon: String, val kind: Kind, val group: String)

    val groups = linkedMapOf("units" to "یکاها", "money" to "پول و بازار", "numbers" to "اعداد", "daily" to "محاسبات روزمره", "life" to "زندگی")

    val all: List<Entry> by lazy {
        UnitCatalog.categories.map { Entry("unit:${it.id}", it.fa, it.en, it.icon, Kind.UNIT, "units") } + listOf(
            Entry("traditional", "یکاهای سنتی ایرانی", "Traditional Iranian units", "scroll", Kind.TRADITIONAL, "units"),
            Entry("cooking", "آشپزی (پیمانه و قاشق)", "Cooking", "chef", Kind.COOKING, "life"),
            Entry("sizes", "سایز کفش و لباس و انگشتر", "Shoe, clothing & ring sizes", "shirt", Kind.SIZES, "life"),
            Entry("bases", "مبناهای عددی (۲ تا ۳۶)", "Number bases", "binary", Kind.NUMBER_BASE, "numbers"),
            Entry("roman", "اعداد رومی", "Roman numerals", "roman", Kind.ROMAN, "numbers"),
            Entry("abjad", "اعداد ابجد", "Abjad numerals", "abjad", Kind.ABJAD, "numbers"),
            Entry("digits", "ارقام فارسی/عربی/لاتین", "Digit scripts", "digits", Kind.DIGITS, "numbers"),
            Entry("words", "عدد به حروف و برعکس", "Number ⇄ words", "words", Kind.WORDS, "numbers"),
            Entry("timezone", "منطقه زمانی و ساعت جهانی", "Time zones", "globe", Kind.TIMEZONE, "daily"),
            Entry("currency", "ارز (نرخ جهانی)", "Currency (international)", "currency", Kind.CURRENCY, "money"),
            Entry("market", "بازار آزاد ارز، طلا و سکه", "Iran free market, gold & coin", "coins", Kind.IRAN_MARKET, "money"),
            Entry("gold", "محاسبه طلا (عیار، مثقال، فاکتور)", "Gold calculator", "gold", Kind.GOLD, "money"),
            Entry("percent", "درصد", "Percentage", "percent", Kind.PERCENT, "daily"),
            Entry("discount", "تخفیف", "Discount", "tag", Kind.DISCOUNT, "daily"),
            Entry("vat", "ارزش افزوده", "VAT", "receipt", Kind.VAT, "money"),
            Entry("tip", "انعام و تقسیم صورت‌حساب", "Tip & split", "tip", Kind.TIP, "daily"),
            Entry("loan", "وام و اقساط", "Loan installments", "bank", Kind.LOAN, "money"),
            Entry("bmi", "شاخص توده بدنی (BMI)", "BMI", "heart", Kind.BMI, "life"),
        )
    }
}

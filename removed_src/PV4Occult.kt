package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.ikh.Abjad
import ir.nojum.calendar.ikh.Body
import ir.nojum.calendar.ikh.PlanetaryHours
import java.security.SecureRandom
import kotlin.math.*

/** Letter & number sciences that actually compute something (traditional methods, labelled as such). */
object Huruf {
    // traditional elemental arrangement of the 28 letters (ابجد order cycled through آتش، باد، آب، خاک)
    val FIRE = "اهطمفشذ"; val AIR = "بوینصتض"; val WATER = "جزکسقثظ"; val EARTH = "دحلعرخغ"
    val ELEM = listOf("آتش" to FIRE, "باد" to AIR, "آب" to WATER, "خاک" to EARTH)
    val ELEM_NATURE = mapOf("آتش" to "گرم و خشک (صفراوی)", "خاک" to "سرد و خشک (سوداوی)", "باد" to "گرم و تر (دموی)", "آب" to "سرد و تر (بلغمی)")
    private val SPELL = mapOf('ا' to "الف", 'ب' to "با", 'ج' to "جیم", 'د' to "دال", 'ه' to "ها", 'و' to "واو", 'ز' to "زا", 'ح' to "حا", 'ط' to "طا", 'ی' to "یا",
        'ک' to "کاف", 'ل' to "لام", 'م' to "میم", 'ن' to "نون", 'س' to "سین", 'ع' to "عین", 'ف' to "فا", 'ص' to "صاد", 'ق' to "قاف", 'ر' to "را", 'ش' to "شین",
        'ت' to "تا", 'ث' to "ثا", 'خ' to "خا", 'ذ' to "ذال", 'ض' to "ضاد", 'ظ' to "ظا", 'غ' to "غین")
    fun base(c: Char): Char = when (c) { 'پ' -> 'ب'; 'چ' -> 'ج'; 'ژ' -> 'ز'; 'گ', 'ك' -> 'ک'; 'ي', 'ى', 'ئ' -> 'ی'; 'آ', 'أ', 'إ', 'ء' -> 'ا'; 'ة' -> 'ه'; 'ؤ' -> 'و'; else -> c }
    fun letters(s: String) = Abjad.normalize(s).map { base(it) }
    fun elementOf(c: Char) = ELEM.firstOrNull { it.second.contains(base(c)) }?.first
    /** بسط حروف: each letter written out by its name. */
    fun bast(s: String) = letters(s).joinToString(" ") { SPELL[it] ?: it.toString() }
    val PLANETS7 = listOf(Body.SATURN, Body.JUPITER, Body.MARS, Body.SUN, Body.VENUS, Body.MERCURY, Body.MOON)
    /** Pythagorean letter values (Latin). */
    fun pyth(s: String): Int = s.uppercase().filter { it in 'A'..'Z' }.sumOf { ((it - 'A') % 9) + 1 }
    fun reduce(n0: Int, keepMaster: Boolean = true): Int { var n = abs(n0); while (n > 9 && !(keepMaster && (n == 11 || n == 22 || n == 33))) n = n.toString().sumOf { it - '0' }; return n }
    val NUM_MEANING = mapOf(1 to "رهبری، استقلال، آغازگری؛ خطر: خودرأیی.", 2 to "همکاری، دیپلماسی، حساسیت؛ خطر: تردید و وابستگی.", 3 to "بیان، هنر، شادابی؛ خطر: پراکندگی.",
        4 to "نظم، کار سخت، بنیان‌گذاری؛ خطر: خشکی و سخت‌گیری.", 5 to "آزادی، سفر، تغییر؛ خطر: بی‌قراری.", 6 to "خانواده، مسئولیت، مهر؛ خطر: کمال‌گرایی و دخالت.",
        7 to "پژوهش، معنویت، تنهایی اندیشمند؛ خطر: انزوا.", 8 to "قدرت، مال، مدیریت؛ خطر: مادی‌گرایی.", 9 to "بخشندگی، آرمان‌گرایی، پایان‌بخشی؛ خطر: فداکاری افراطی.",
        11 to "عدد استاد: الهام و شهود بالا؛ عصبی‌بودن.", 22 to "عدد استاد: سازنده‌ی بزرگ، تحقق رؤیاهای بزرگ.", 33 to "عدد استاد: معلم مهربانی و خدمت.")
}

/** Magic squares (اوفاق) of any order 3..10 for a target sum, traditional planet associations. */
object Wafq {
    val PLANET_OF = mapOf(3 to Body.SATURN, 4 to Body.JUPITER, 5 to Body.MARS, 6 to Body.SUN, 7 to Body.VENUS, 8 to Body.MERCURY, 9 to Body.MOON)
    fun base(n: Int): Array<IntArray> {
        val m = Array(n) { IntArray(n) }
        when {
            n % 2 == 1 -> { var i = 0; var j = n / 2
                for (k in 1..n * n) { m[i][j] = k; val ni = (i - 1 + n) % n; val nj = (j + 1) % n; if (m[ni][nj] != 0) i = (i + 1) % n else { i = ni; j = nj } } }
            n % 4 == 0 -> for (i in 0 until n) for (j in 0 until n) { val v = i * n + j + 1; val keep = ((i % 4 == j % 4) || ((i % 4) + (j % 4) == 3)); m[i][j] = if (keep) n * n + 1 - v else v }
            else -> { // LUX (singly even)
                val h = n / 2; val sub = base(h); val k = (n - 2) / 4
                for (i in 0 until h) for (j in 0 until h) { val v = sub[i][j]
                    m[i][j] = v; m[i + h][j + h] = v + h * h; m[i][j + h] = v + 2 * h * h; m[i + h][j] = v + 3 * h * h }
                for (i in 0 until h) {
                    val cols = ArrayList<Int>(); for (j in 0 until k) cols += j; for (j in n - k + 1 until n) cols += j
                    val cs = if (i == h / 2) cols.map { if (it < k) it + 1 else it } else cols
                    for (j in cs) { val t = m[i][j]; m[i][j] = m[i + h][j]; m[i + h][j] = t }
                }
            }
        }
        return m
    }
    class Result(val sq: Array<IntArray>?, val sum: Int, val note: String)
    fun make(n: Int, target: Int): Result {
        val m = base(n); val c = n * (n * n + 1) / 2
        if (n == 3) {
            if (target % 3 != 0) return Result(null, target, "وفق ۳×۳ فقط برای اعدادی ساخته می‌شود که بر ۳ بخش‌پذیرند (خانه‌ی میانی = یک‌سوم عدد). عدد ${Fa.d(target)} بر ۳ بخش‌پذیر نیست؛ وفق ۴×۴ را بسازید.")
            val k = (target - 15) / 3; val r = Array(3) { i -> IntArray(3) { j -> m[i][j] + k } }
            return Result(r, target, if (target < 15) "عدد کمتر از ۱۵ است؛ خانه‌ها صفر یا منفی شده‌اند." else "روش سنتی: عدد منهای ۱۲، تقسیم بر ۳، و شروع از خارج‌قسمت به‌علاوه‌ی یک.")
        }
        val diff = target - c; val k = Math.floorDiv(diff, n); val r = diff - k * n
        val sq = Array(n) { i -> IntArray(n) { j -> m[i][j] + k } }
        if (r == 0) return Result(sq, target, "خانه‌ها پیاپی‌اند (از ${Fa.d(sq.minOf { it.min() })}).")
        // add r on a transversal that also meets each main diagonal exactly once
        val perm = IntArray(n) { -1 }; val used = BooleanArray(n)
        fun ok(): Boolean { var d = 0; var a = 0; for (i in 0 until n) { if (perm[i] == i) d++; if (perm[i] == n - 1 - i) a++ }; return d == 1 && a == 1 }
        fun distinct(): Boolean { val s = HashSet<Int>(); for (i in 0 until n) for (j in 0 until n) if (!s.add(sq[i][j] + if (perm[i] == j) r else 0)) return false; return true }
        var found = false; var tries = 0
        fun bt(i: Int) { if (found || tries > 200_000) return; if (i == n) { tries++; if (ok() && distinct()) found = true; return }
            for (j in 0 until n) if (!used[j]) { used[j] = true; perm[i] = j; bt(i + 1); if (found) return; used[j] = false } }
        bt(0)
        if (!found) return Result(null, target, "برای این عدد و این اندازه، وفق با خانه‌های یکتا پیدا نشد؛ اندازه‌ی دیگری را امتحان کنید.")
        for (i in 0 until n) sq[i][perm[i]] += r
        return Result(sq, target, "باقی‌مانده‌ی ${Fa.d(r)} روی یک قطر شکسته افزوده شد تا جمع همه‌ی سطرها، ستون‌ها و دو قطر برابر شود.")
    }
    fun check(sq: Array<IntArray>): Boolean { val n = sq.size; val s = sq[0].sum()
        return (0 until n).all { i -> sq[i].sum() == s && (0 until n).sumOf { sq[it][i] } == s } && (0 until n).sumOf { sq[it][it] } == s && (0 until n).sumOf { sq[it][n - 1 - it] } == s }
}

/** Geomancy (علم رمل): 16 figures, shield chart, 16 houses. */
object Raml {
    class Fig(val key: String, val ar: String, val en: String, val rows: IntArray, val good: Int, val sense: String)
    // rows top→bottom: 1 = single (odd), 2 = double (even)
    val FIGS = listOf(
        Fig("tariq", "طریق", "Via", intArrayOf(1, 1, 1, 1), 0, "راه، سفر، تغییر و جابه‌جایی؛ برای سفر و آغاز نیک، برای ماندگاری سست."),
        Fig("jamaat", "جماعت", "Populus", intArrayOf(2, 2, 2, 2), 0, "جمع مردم، انبوهی؛ تابع شکل‌های همراه؛ کار به دست دیگران."),
        Fig("bayaz", "بیاض", "Albus", intArrayOf(2, 2, 1, 2), 1, "سفیدی، آرامش، دانش و سخن نیک؛ برای داد و ستد و آشتی خوب."),
        Fig("humra", "حمره", "Rubeus", intArrayOf(2, 1, 2, 2), -1, "سرخی، خشم، خون و درگیری؛ پرهیز از نزاع و جراحی."),
        Fig("nusrat_d", "نصرة الداخل", "Fortuna Major", intArrayOf(2, 2, 1, 1), 2, "پیروزی درونی و بخت بزرگ؛ کارها با پایداری به ثمر می‌رسد."),
        Fig("nusrat_k", "نصرة الخارج", "Fortuna Minor", intArrayOf(1, 1, 2, 2), 1, "پیروزی شتابان ولی کوتاه؛ کار را زود تمام کنید."),
        Fig("qabz_d", "قبض الداخل", "Acquisitio", intArrayOf(2, 1, 2, 1), 2, "به دست آوردن، سود و دریافت؛ برای مال و خواسته بسیار نیک."),
        Fig("qabz_k", "قبض الخارج", "Amissio", intArrayOf(1, 2, 1, 2), -1, "از دست دادن، خرج و فقدان؛ برای مال بد، برای رهایی از بیماری نیک."),
        Fig("lihyan", "لحیان", "Laetitia", intArrayOf(1, 2, 2, 2), 2, "شادی و گشایش، خبر خوش؛ بیشتر امور نیک."),
        Fig("inkis", "انکیس", "Tristitia", intArrayOf(2, 2, 2, 1), -2, "اندوه و فروافتادن؛ برای بنا و زمین نیک، برای بیشتر کارها بد."),
        Fig("naqi", "نقی الخد", "Puella", intArrayOf(1, 2, 1, 1), 1, "پاکی و زیبایی، کار زنان؛ برای ازدواج و دوستی نیک."),
        Fig("jawdala", "جودله", "Puer", intArrayOf(1, 1, 2, 1), -1, "جوانی و شتاب و ستیز؛ برای جنگ و رقابت نیک، برای صلح بد."),
        Fig("ijtima", "اجتماع", "Conjunctio", intArrayOf(2, 1, 1, 2), 0, "گردآمدن و پیوند؛ دیدار، شراکت و یافتن گمشده."),
        Fig("uqla", "عقله", "Carcer", intArrayOf(1, 2, 2, 1), -2, "بند و حبس و تأخیر؛ کار گره دارد، صبر لازم است."),
        Fig("ataba_d", "عتبة الداخل", "Caput Draconis", intArrayOf(2, 1, 1, 1), 1, "آستانه‌ی درون، آغاز نیک؛ ورود به کار تازه."),
        Fig("ataba_k", "عتبة الخارج", "Cauda Draconis", intArrayOf(1, 1, 1, 2), -2, "آستانه‌ی بیرون، پایان و خروج؛ برای آغاز بد، برای ترک کار نیک."))
    fun find(r: IntArray) = FIGS.first { it.rows.contentEquals(r) }
    fun add(a: IntArray, b: IntArray) = IntArray(4) { if ((a[it] + b[it]) % 2 == 0) 2 else 1 }
    val HOUSES = listOf("خود پرسنده، جان و تن", "مال و دارایی", "برادران، خویشان، سفر کوتاه", "پدر، خانه، زمین و پایان کار", "فرزند، شادی، خبر",
        "بیماری، زیردستان، دام", "همسر، شریک، دشمن آشکار", "مرگ و میراث، ترس", "سفر دور، دین، دانش، خواب", "شغل، جاه، حکومت",
        "دوستان، امید، روزی", "دشمن پنهان، زندان، اندوه", "شاهد راست", "شاهد چپ", "قاضی (حکم نهایی)", "نتیجه‌ی نتیجه (عاقبت)")
    val TOPICS = listOf("کلی" to 1, "مال و سود" to 2, "سفر" to 9, "ازدواج و شراکت" to 7, "بیماری و درمان" to 6, "شغل و جاه" to 10, "خانه و ملک" to 4, "فرزند و خبر" to 5, "دشمن و دعوا" to 7, "گمشده" to 2)
    class Chart(val figs: List<Fig>)
    fun cast(rnd: SecureRandom): Chart {
        val mothers = (0 until 4).map { IntArray(4) { rnd.nextInt(2) + 1 } }
        val daughters = (0 until 4).map { k -> IntArray(4) { mothers[it][k] } }
        val n9 = add(mothers[0], mothers[1]); val n10 = add(mothers[2], mothers[3]); val n11 = add(daughters[0], daughters[1]); val n12 = add(daughters[2], daughters[3])
        val w13 = add(n9, n10); val w14 = add(n11, n12); val j15 = add(w13, w14); val r16 = add(j15, mothers[0])
        return Chart((mothers + daughters + listOf(n9, n10, n11, n12, w13, w14, j15, r16)).map { find(it) })
    }
}

/** I Ching: three-coin method, King Wen numbering. */
object IChing {
    // trigram index by lines bottom→top (1 yang): Qian 111, Zhen 100, Kan 010, Gen 001, Kun 000, Xun 011, Li 101, Dui 110
    private val TRI = listOf(intArrayOf(1, 1, 1), intArrayOf(1, 0, 0), intArrayOf(0, 1, 0), intArrayOf(0, 0, 1), intArrayOf(0, 0, 0), intArrayOf(0, 1, 1), intArrayOf(1, 0, 1), intArrayOf(1, 1, 0))
    val TRI_FA = listOf("آسمان", "تندر", "آب", "کوه", "زمین", "باد", "آتش", "دریاچه")
    private val KW = arrayOf(intArrayOf(1, 34, 5, 26, 11, 9, 14, 43), intArrayOf(25, 51, 3, 27, 24, 42, 21, 17), intArrayOf(6, 40, 29, 4, 7, 59, 64, 47), intArrayOf(33, 62, 39, 52, 15, 53, 56, 31),
        intArrayOf(12, 16, 8, 23, 2, 20, 35, 45), intArrayOf(44, 32, 48, 18, 46, 57, 50, 28), intArrayOf(13, 55, 63, 22, 36, 37, 30, 49), intArrayOf(10, 54, 60, 41, 19, 61, 38, 58))
    fun tri(l: IntArray) = TRI.indexOfFirst { it.contentEquals(l) }
    fun number(lines: IntArray): Int { val lo = tri(lines.copyOfRange(0, 3)); val up = tri(lines.copyOfRange(3, 6)); return KW[lo][up] }
    val NAMES = listOf("آفرینندگی", "پذیرندگی", "دشواری آغاز", "نابخردی جوانی", "انتظار", "کشمکش", "سپاه", "همبستگی", "نیروی رام‌کننده‌ی کوچک", "گام نهادن",
        "صلح", "رکود", "همراهی با مردم", "دارایی بزرگ", "فروتنی", "شوق", "پیروی", "اصلاح تباهی", "نزدیک شدن", "نگریستن",
        "گاز زدن (داوری)", "آراستگی", "فروپاشی", "بازگشت", "بی‌گناهی", "نیروی رام‌کننده‌ی بزرگ", "تغذیه", "برتری بزرگ", "ژرفای خطر", "آتش روشن",
        "تأثیر متقابل", "پایداری", "عقب‌نشینی", "قدرت بزرگ", "پیشرفت", "تاریک شدن نور", "خانواده", "تضاد", "مانع", "رهایی",
        "کاهش", "افزایش", "قاطعیت", "رویارویی", "گردآمدن", "بالا رفتن", "تنگنا", "چاه", "دگرگونی", "دیگ",
        "تندر برانگیزنده", "کوه آرام", "رشد تدریجی", "دختر به خانه‌ی شوی", "فراوانی", "مسافر", "نرمی نافذ", "شادی", "پراکندگی", "اندازه نگه داشتن",
        "حقیقت درونی", "برتری کوچک", "پس از کمال", "پیش از کمال")
    val ADVICE = listOf(
        "نیروی آغازگر در اوج است؛ با پشتکار و درستی پیش بروید.", "پذیرا و پشتیبان باشید؛ پیروی از راه درست بهتر از رهبری است.", "آغاز دشوار است؛ یار بجویید و شتاب نکنید.", "از استاد بیاموزید؛ پرسش تکراری بی‌احترامی است.",
        "صبر کنید؛ زمان مناسب می‌رسد، خوراک و آرامش نگه دارید.", "از دعوا کناره بگیرید؛ میانجی بجویید، تا آخر نکشید.", "نظم و رهبر کاردان لازم است؛ کار گروهی با انضباط.", "به جمع بپیوندید؛ دیر رسیدن پشیمانی دارد.",
        "پیشرفت کوچک با ملایمت؛ هنوز زمان کار بزرگ نیست.", "با احتیاط و ادب گام بردارید، حتی بر دم ببر.", "هماهنگی آسمان و زمین؛ زمان کامیابی و گشایش است.", "راه بسته است؛ کناره بگیرید و ارزش‌ها را نگه دارید.",
        "با دیگران در آشکار همکاری کنید؛ هدف مشترک کارساز است.", "دارایی و روشنی؛ با فروتنی نگهش دارید.", "فروتنی هر کاری را به سرانجام می‌رساند.", "شور و انگیزه‌ی جمع؛ با آمادگی پیش بروید.",
        "برای رهبری کردن ابتدا پیروی بیاموزید؛ با زمان همراه شوید.", "آنچه خراب شده را اصلاح کنید؛ پیش و پس از کار تأمل.", "دوره‌ی نزدیکی و رشد؛ ولی پایانش را در نظر بگیرید.", "بنگرید و بیاموزید؛ الگوی دیگران باشید.",
        "مانع را با قاطعیت و عدالت از میان بردارید.", "زیبایی ظاهری خوب است اما جوهر مهم‌تر است.", "زمان فرو ریختن است؛ دست نگه دارید و صبر کنید.", "بازگشت نور؛ آغاز دوباره پس از سختی.",
        "صادق و بی‌غرض عمل کنید؛ نیرنگ بدبختی می‌آورد.", "نیرو را نگه دارید و بیندوزید؛ سپس کار بزرگ.", "مراقب آنچه می‌خورید و می‌گویید باشید.", "بار سنگین است؛ کاری فوق‌العاده لازم است اما با ملایمت.",
        "خطر تکرار می‌شود؛ صداقت و استمرار شما را عبور می‌دهد.", "روشنی و وابستگی به حق؛ به آنچه درست است بچسبید.", "جذب متقابل؛ برای ازدواج و دوستی نیک.", "ثبات و پایداری؛ مسیر را عوض نکنید.",
        "عقب‌نشینی به‌موقع، شکست نیست.", "قدرت بزرگ را با حق همراه کنید؛ زور بی‌جا نزنید.", "پیشرفت سریع و شناخته‌شدن؛ روشنی خود را نشان دهید.", "نور پنهان است؛ درون را روشن نگه دارید، آشکارا نجنگید.",
        "نقش هر کس در خانواده روشن باشد؛ نظم خانه.", "اختلاف دیدگاه؛ در کارهای کوچک می‌شود موفق شد.", "مانع در راه است؛ به عقب و به یاری دیگران بنگرید.", "گره باز می‌شود؛ ببخشید و زود به حالت عادی برگردید.",
        "کاستن از خود با صداقت سود می‌دهد.", "افزایش و بهره؛ زمان اقدام و یاری به دیگران.", "تصمیم قاطع و اعلام آشکار؛ ولی بدون خشونت.", "دیدار ناگهانی و وسوسه؛ با احتیاط.",
        "گرد هم آمدن پیرامون رهبر یا هدف؛ هدیه و قربانی.", "رشد به سوی بالا؛ با تلاش پیوسته بالا بروید.", "تنگنا و فرسودگی؛ سخن کمتر، استواری بیشتر.", "منبع ماندگار؛ اصل را نگه دارید، ابزار را نو کنید.",
        "زمان تغییر بنیادین است؛ پس از آمادگی.", "پرورش و نوسازی؛ فرصت روحی و مادی.", "تکان ناگهانی؛ ترس آغازین سپس آرامش و خنده.", "آرامش و توقف؛ اندیشه را آرام کنید.",
        "پیشرفت آهسته و درست؛ عجله نکنید.", "جایگاه فرعی؛ ادب و مدارا لازم است.", "فراوانی و اوج؛ قدر بدانید، پیش از افول.", "مسافر باشید: محتاط، فروتن، کوتاه‌مدت.",
        "نفوذ نرم و پیوسته، مثل باد؛ هدف روشن.", "شادی مشترک و گفت‌وگو؛ همراه با درستی.", "پراکندگی را با ایمان و هدف مشترک جمع کنید.", "حد نگه دارید؛ نه بسیار سخت‌گیر نه رها.",
        "صداقت درونی حتی بر نادان اثر می‌گذارد.", "در کارهای کوچک کامیاب، در بزرگ نه؛ فروتن بمانید.", "کار تمام شده؛ مراقب باشید که از هم نپاشد.", "کار در آستانه‌ی پایان است؛ با دقت قدم آخر را بردارید.")
}

/** Tarot (78 cards) with keywords. */
object Tarot {
    class Card(val name: String, val sym: String, val up: String, val rev: String, val suit: Int /* -1 major */)
    private val MAJOR = listOf(
        Triple("دیوانه", "آغاز تازه، آزادی، خطر کردن", "بی‌احتیاطی، تصمیم شتاب‌زده"), Triple("جادوگر", "توانایی، اراده، ابزار کافی", "فریب، استعداد هدر رفته"),
        Triple("کاهنه‌ی اعظم", "شهود، راز، دانش پنهان", "رازهای سرپوشیده، بی‌توجهی به درون"), Triple("ملکه", "باروری، فراوانی، مهر", "وابستگی، رکود خلاقیت"),
        Triple("امپراتور", "اقتدار، نظم، پدر", "سلطه‌جویی، خشکی"), Triple("کاهن اعظم", "سنت، آموزش، نهادها", "شکستن قالب‌ها، تمرد"),
        Triple("عاشقان", "عشق، انتخاب، هماهنگی", "ناهماهنگی، انتخاب نادرست"), Triple("ارابه", "پیروزی با اراده، پیشروی", "بی‌جهتی، شکست در کنترل"),
        Triple("قدرت", "شجاعت، مهار نفس، صبر", "تردید به خود، ضعف"), Triple("زاهد", "تنهایی، جست‌وجوی درون، راهنما", "انزوا، تنهایی ناخواسته"),
        Triple("چرخ بخت", "تقدیر، نقطه‌ی عطف، بخت", "بدشانسی، مقاومت در برابر تغییر"), Triple("عدالت", "انصاف، حقیقت، قانون", "بی‌عدالتی، فرار از مسئولیت"),
        Triple("به‌دارآویخته", "توقف، نگاه تازه، فداکاری", "تعلل، فداکاری بی‌حاصل"), Triple("مرگ", "پایان و دگرگونی، فصل تازه", "مقاومت در برابر پایان"),
        Triple("اعتدال", "میانه‌روی، ترکیب، شکیبایی", "افراط، ناهماهنگی"), Triple("شیطان", "وابستگی، وسوسه، مادیات", "رهایی از بند"),
        Triple("برج", "تحول ناگهانی، فروریختن", "پرهیز از فاجعه، ترس از تغییر"), Triple("ستاره", "امید، الهام، آرامش", "ناامیدی، بی‌ایمانی"),
        Triple("ماه", "توهم، ترس، ناخودآگاه", "روشن شدن حقیقت"), Triple("خورشید", "شادی، موفقیت، روشنی", "شادی موقت، کم‌انرژی"),
        Triple("رستاخیز", "داوری، بیداری، فراخوان", "خودسرزنشی، نادیده‌گرفتن ندا"), Triple("جهان", "کمال، پایان موفق، سفر", "ناتمامی، تأخیر"))
    private val SUITS = listOf("جام" to "احساس، عشق، رابطه", "شمشیر" to "اندیشه، کشمکش، تصمیم", "چوب" to "انرژی، کار، اشتیاق", "سکه" to "مال، تن، کار عملی")
    private val SUIT_SYM = listOf("♥", "⚔", "♣", "◈")
    private val RANKS = listOf(
        "آس" to "آغاز تازه", "دو" to "دوگانگی و همکاری", "سه" to "رشد و جمع", "چهار" to "ثبات و ایست", "پنج" to "سختی و کشمکش", "شش" to "هماهنگی و یاری",
        "هفت" to "ارزیابی و آزمون", "هشت" to "حرکت و مهارت", "نه" to "نزدیک به کمال", "ده" to "پایان یک چرخه", "سرباز" to "پیام و یادگیری", "شوالیه" to "اقدام و شتاب",
        "ملکه" to "پرورش و پختگی", "شاه" to "تسلط و رهبری")
    val deck: List<Card> by lazy {
        val l = ArrayList<Card>()
        for ((i, m) in MAJOR.withIndex()) l += Card(m.first, Fa.d(i), m.second, m.third, -1)
        for ((s, su) in SUITS.withIndex()) for ((r, rk) in RANKS.withIndex())
            l += Card("${rk.first} ${su.first}", SUIT_SYM[s], "${rk.second} در زمینه‌ی ${su.second}", "${rk.second} با تأخیر یا وارونه؛ ${su.second} گره خورده", s)
        l
    }
    val SPREADS = listOf("یک کارت" to listOf("پاسخ"), "سه کارت" to listOf("گذشته", "اکنون", "آینده"),
        "صلیب سلتی" to listOf("وضع کنونی", "مانع", "هدف آگاهانه", "ریشه", "گذشته‌ی نزدیک", "آینده‌ی نزدیک", "خود شما", "محیط", "امید و ترس", "نتیجه"))
}

/** occult-lab: usable traditional tools — letters & numbers, wafq builder, raml (geomancy), I Ching, tarot, numerology. */
object OccultLab : FPage() {
    var tab = 0
    var name = ""; var latin = ""
    var wN = 4; var wTarget = ""; var wFromName = ""
    private val rnd = SecureRandom()
    private var raml: Raml.Chart? = null; var topic = 0
    private var ichLines: IntArray? = null   // 6,7,8,9 bottom→top
    private var cards: List<Pair<Tarot.Card, Boolean>> = emptyList(); var spread = 1
    var bY = 1370; var bM = 1; var bD = 1
    private var app: NojumApp? = null
    private var castAt = 0L

    override fun onOpen(app: NojumApp) { this.app = app; PlaceStore.init(app.s) }

    override fun content(app: NojumApp): List<Node> {
        this.app = app
        val out = ArrayList<Node>()
        out += FW.hero("آزمایشگاه علوم غریبه", "حروف، وفق، رمل، ای‌چینگ، تاروت و اعداد · محاسبه‌ی واقعی با روش‌های سنتی", "abjad", FW.VIOLET)
        out += TabBar(listOf("حروف", "وفق", "رمل", "ای‌چینگ", "تاروت", "اعداد"), tab) { tab = it; refresh() }
        when (tab) { 0 -> huruf(app, out); 1 -> wafq(app, out); 2 -> raml(out); 3 -> iching(out); 4 -> tarot(out); else -> numbers(app, out) }
        out += FW.tradNote("روش‌های سنتی و فرهنگی؛ برای آشنایی و سرگرمی، نه پیشگویی قطعی.")
        return out
    }

    private fun huruf(app: NojumApp, out: ArrayList<Node>) {
        out += FW.card(FField("نام (فارسی یا عربی)", name, FInput.FA, "abjad", app) { name = it; refresh() })
        val n = name.ifBlank { "محمد" }
        val r = Abjad.compute(n); val ls = Huruf.letters(n)
        val counts = Huruf.ELEM.map { e -> e.first to ls.count { Huruf.elementOf(it) == e.first } }
        val dom = counts.maxByOrNull { it.second }!!
        val planet = Huruf.PLANETS7[((r.kabir - 1).coerceAtLeast(0)) % 7]
        val sign = ((r.kabir - 1).coerceAtLeast(0)) % 12
        val bast = Huruf.bast(n); val bv = Abjad.compute(bast).kabir
        out += GlassCard(Custom(214f) { g, w, h ->
            g.text(if (name.isBlank()) "نمونه: $n" else n, w / 2, 16f, 15f, Theme.TEXT, 0, 2)
            g.glowText(Fa.d(r.kabir), w / 2, 60f, 40f, FW.VIOLET, C.a(FW.VIOLET, .6f), 14f, 0, 2)
            val cols = mapOf("آتش" to 0xFFFF7A59.toInt(), "خاک" to 0xFF8BD66B.toInt(), "باد" to 0xFFFFD86B.toInt(), "آب" to 0xFF6FB6FF.toInt())
            val tot = max(1, ls.size); var x = w - 10f; val bw = w - 20f
            for ((e, c) in counts) { val ww = bw * c / tot; if (ww > 0) { g.rrect(x - ww, 104f, ww - 2f, 22f, 8f, C.a(cols[e]!!, .8f)); if (ww > 34) g.text("$e ${Fa.d(c)}", x - ww / 2, 115f, 10.5f, 0xFF0A0710.toInt(), 0, 2) }; x -= ww }
            g.text("طبع غالب: ${dom.first} — ${Huruf.ELEM_NATURE[dom.first]}", w / 2, 146f, 13f, cols[dom.first]!!, 0, 1)
            g.text("سیاره‌ی نام: ${planet.fa} · برج نام: ${ir.nojum.calendar.ikh.Zodiac.SIGNS[sign]}", w / 2, 172f, 12.5f, Theme.TEXT2, 0, 0)
            g.text("صغیر ${Fa.d(r.saghir)} · وسیط ${Fa.d(r.wasit)} · بسط ${Fa.d(bv)}", w / 2, 196f, 12f, Theme.TEXT3, 0, 0)
        }, pad = 14f, glow = FW.VIOLET)
        out += FW.card(FW.title("بسط حروف", "هر حرف به نام کامل خود نوشته می‌شود"), FW.note(bast, 1, Theme.TEXT, 14f), FW.note("ابجد بسط: ${Fa.d(bv)} · جمع با اصل: ${Fa.d(bv + r.kabir)}", 1, Theme.TEXT2))
        out += FW.card(FW.title("حرف به حرف"), RowList(ls.distinct().map { c -> val e = Huruf.elementOf(c) ?: "—"; RowList.Row4("$c", "طبع: $e", Fa.d(Abjad.kabir(c.toString())), FW.VIOLET) }, 44f))
        val hrs = SunDays.of(FT.localDate(FT.todayJdn()))?.let { PlanetaryHours.hours(it) }
        val next = hrs?.firstOrNull { it.planet == planet && it.end > Feat.now }
        out += FW.textCard("کاربرد سنتی", listOf(
            "در سنت علم حروف، نام با طبع «${dom.first}» را با ذکرها و اوقات همان طبع هماهنگ می‌دانند و برای تعدیل، طبع مقابل را توصیه می‌کنند (آتش↔آب، باد↔خاک).",
            "سیاره‌ی نام (${planet.fa}) از باقی‌مانده‌ی ابجد کبیر بر ۷ به ترتیب کلدانی به‌دست آمده؛ ساعت همان سیاره را برای نوشتن وفق نام مناسب دانسته‌اند." +
                (next?.let { " ساعت بعدی ${planet.fa} امروز: ${FT.hm(it.start)} تا ${FT.hm(it.end)}." } ?: ""),
            "برای ساختن وفق همین نام، در زبانه‌ی «وفق» عدد ${Fa.d(r.kabir)} را وارد کنید."), true, FW.VIOLET)
        out += Button("ساخت وفق با عدد این نام", "abjad") { wTarget = r.kabir.toString(); wFromName = n; tab = 1; refresh() }
    }

    private fun wafq(app: NojumApp, out: ArrayList<Node>) {
        out += FW.card(FW.title("ساخت وفق (مربع عددی)", "جمع هر سطر، ستون و قطر برابر عدد هدف"),
            numField(app, "عدد هدف (مثلاً ابجد یک نام)", wTarget) { wTarget = it; wFromName = ""; refresh() },
            SelChips((3..10).map { "${Fa.d(it)}×${Fa.d(it)}" }, wN - 3) { wN = it + 3; refresh() })
        val target = wTarget.toIntOrNull() ?: FInput.parse(wTarget)?.toInt() ?: (Wafq.base(wN).let { it[0].sum() })
        val res = Wafq.make(wN, target)
        val pl = Wafq.PLANET_OF[wN]
        val sq = res.sq
        if (sq == null) { out += FW.errorCard("این وفق ساخته نشد", res.note); return }
        val n = sq.size
        out += GlassCard(object : Node() {
            override fun measure(width: Float): Float { w = width; h = width; return h }
            override fun draw(g: G2) {
                val cs = w / n; val col = pl?.let { SaadArt.PC[it] } ?: Theme.accent
                g.rrect(0f, 0f, w, w, 14f, C.a(col, .06f))
                for (i in 0 until n) for (j in 0 until n) { val x = w - (j + 1) * cs; val y = i * cs
                    g.strokeRRect(x + 1.5f, y + 1.5f, cs - 3f, cs - 3f, 6f, 1f, C.a(col, .45f))
                    val s = Fa.d(sq[i][j]); var fs = cs * .38f; while (fs > 6f && g.textWidth(s, fs, 1) > cs - 6f) fs -= .5f
                    g.text(s, x + cs / 2, y + cs / 2, fs, Theme.TEXT, 0, 1) }
            }
        }, pad = 10f, glow = pl?.let { SaadArt.PC[it] } ?: Theme.accent)
        val ok = Wafq.check(sq)
        out += FW.card(FW.kv(listOfNotNull(
            "جمع هر سطر/ستون/قطر" to "${Fa.d(target)} ${if (ok) "✓" else "✗"}",
            if (wFromName.isNotEmpty()) "از نام" to wFromName else null,
            "سیاره‌ی منسوب" to (pl?.fa ?: "— (در سنت، وفق‌های بزرگ‌تر از ۹ به سیاره‌ای نسبت داده نمی‌شوند)"),
            "کمترین / بیشترین خانه" to "${Fa.d(sq.minOf { it.min() })} / ${Fa.d(sq.maxOf { it.max() })}"), rowH = 36f), FW.note(res.note, 1, Theme.TEXT2, 12f))
        if (pl != null) {
            val sd = SunDays.of(FT.localDate(FT.todayJdn()))
            val next = sd?.let { PlanetaryHours.hours(it).filter { h -> h.planet == pl && h.end > Feat.now } }
            out += FW.textCard("وقت سنتی نگارش", listOf(
                "در کتب اوفاق، وفق ${Fa.d(n)}×${Fa.d(n)} منسوب به ${pl.fa} است و نگارش آن را در روز و ساعت ${pl.fa}، با ماه آزاد از نحوست (نه در عقرب، نه در محاق) سفارش کرده‌اند.",
                if (next.isNullOrEmpty()) "امروز ساعت ${pl.fa} دیگری باقی نمانده است." else "ساعات ${pl.fa} باقی‌مانده‌ی امروز: " + next.joinToString("، ") { "${FT.hm(it.start)}–${FT.hm(it.end)}" },
                "برای دیدن حال ماه در آن ساعت، از «سعد و نحس ← ماشین زمان» استفاده کنید."), true, SaadArt.PC[pl] ?: FW.VIOLET)
        }
    }

    private fun raml(out: ArrayList<Node>) {
        out += FW.card(FW.title("پرسش شما درباره‌ی…"), SelChips(Raml.TOPICS.map { it.first }, topic) { topic = it; refresh() },
            Button(if (raml == null) "ریختن رمل" else "ریختن دوباره", "star") { raml = Raml.cast(rnd); castAt = Ui.now; refresh() })
        val ch = raml ?: run { out += FW.note("نیت کنید و دکمه را بزنید. چهار «مادر» به‌صورت تصادفی ریخته و ۱۶ خانه‌ی تخته محاسبه می‌شود.", 0); return }
        val since = castAt
        out += GlassCard(Custom(4 * 96f) { g, w, h ->
            val cw = w / 4; val k = ((Ui.now - since) / 900f).coerceIn(0f, 1f); if (k < 1f) Ui.frame()
            for (i in 0 until 16) { val f = ch.figs[i]; val cx = w - (i % 4 + .5f) * cw; val y0 = (i / 4) * 96f
                val good = f.good; val c = if (good > 0) Theme.GREEN else if (good < 0) Theme.RED else FW.AMBER
                val a = ((k * 16 - i).coerceIn(0f, 1f))
                g.rrect(cx - cw / 2 + 3f, y0 + 2f, cw - 6f, 92f, 12f, C.a(c, .08f * a + (if (i == 14) .1f else 0f)))
                for (r in 0 until 4) { val yy = y0 + 14f + r * 12f
                    if (f.rows[r] == 1) g.circle(cx, yy, 3.4f, C.a(-1, a)) else { g.circle(cx - 8f, yy, 3.4f, C.a(-1, a)); g.circle(cx + 8f, yy, 3.4f, C.a(-1, a)) } }
                g.text(f.ar, cx, y0 + 70f, 11f, C.a(c, a), 0, 1); g.text(Fa.d(i + 1), cx + cw / 2 - 12f, y0 + 12f, 8.5f, Theme.TEXT3, 0, 0) }
        }, pad = 10f, glow = FW.VIOLET)
        val house = Raml.TOPICS[topic].second
        val fh = ch.figs[house - 1]; val judge = ch.figs[14]; val rec = ch.figs[15]
        val score = fh.good + judge.good + rec.good / 2
        val verdict = when { score >= 2 -> "نیک و امیدبخش" to Theme.GREEN; score <= -2 -> "دشوار؛ صبر یا انصراف" to Theme.RED; else -> "میانه؛ با تلاش و تأخیر" to FW.AMBER }
        out += FW.card(FW.title("حکم برای «${Raml.TOPICS[topic].first}»", "خانه‌ی ${Fa.d(house)}: ${Raml.HOUSES[house - 1]}"),
            Custom(40f) { g, w, h -> g.glowText(verdict.first, w / 2, h / 2, 20f, verdict.second, C.a(verdict.second, .5f), 10f, 0, 2) },
            FW.kv(listOf("شکل خانه‌ی ${Fa.d(house)}" to "${fh.ar} (${fh.en})", "قاضی (خانه‌ی ۱۵)" to "${judge.ar} (${judge.en})", "عاقبت (خانه‌ی ۱۶)" to "${rec.ar}"), rowH = 34f),
            FW.note("• ${fh.ar}: ${fh.sense}", 1, Theme.TEXT2, 12.5f), FW.note("• قاضی ${judge.ar}: ${judge.sense}", 1, Theme.TEXT2, 12.5f), FW.note("• عاقبت ${rec.ar}: ${rec.sense}", 1, Theme.TEXT2, 12.5f))
        out += FW.card(FW.title("۱۶ خانه"), RowList(ch.figs.mapIndexed { i, f -> RowList.Row4("${Fa.d(i + 1)}. ${f.ar}", Raml.HOUSES[i], f.en, if (f.good > 0) Theme.GREEN else if (f.good < 0) Theme.RED else FW.AMBER) }, 52f))
    }

    private fun iching(out: ArrayList<Node>) {
        out += FW.card(FW.title("ای‌چینگ (کتاب دگرگونی‌ها)", "روش سه سکه، شش بار"), Button(if (ichLines == null) "انداختن سکه‌ها" else "انداختن دوباره", "star") {
            ichLines = IntArray(6) { var s = 0; repeat(3) { s += if (rnd.nextBoolean()) 3 else 2 }; s }; castAt = Ui.now; refresh() })
        val ls = ichLines ?: run { out += FW.note("پرسش خود را در دل نگه دارید و سکه‌ها را بیندازید. خط‌های ۶ و ۹ «متحرک»اند و هگزاگرام دوم را می‌سازند.", 0); return }
        val prim = IntArray(6) { if (ls[it] % 2 == 1) 1 else 0 }
        val moving = (0 until 6).filter { ls[it] == 6 || ls[it] == 9 }
        val rel = IntArray(6) { if (it in moving) 1 - prim[it] else prim[it] }
        val n1 = IChing.number(prim); val n2 = IChing.number(rel)
        val since = castAt
        fun hexNode(l: IntArray, n: Int, mv: List<Int>, title: String) = Custom(230f) { g, w, h ->
            val k = ((Ui.now - since) / 1200f).coerceIn(0f, 1f); if (k < 1f) Ui.frame()
            g.text(title, w / 2, 12f, 12f, Theme.TEXT3, 0, 1)
            for (i in 0 until 6) { val a = (k * 6 - i).coerceIn(0f, 1f); val y = 196f - i * 28f; val lw = w * .55f; val x0 = (w - lw) / 2
                val c = C.a(if (i in mv) FW.AMBER else Theme.TEXT, a)
                if (l[i] == 1) g.rrect(x0, y - 7f, lw, 14f, 4f, c) else { g.rrect(x0, y - 7f, lw * .43f, 14f, 4f, c); g.rrect(x0 + lw * .57f, y - 7f, lw * .43f, 14f, 4f, c) }
                if (i in mv) g.text(if (l[i] == 1) "○" else "×", x0 - 16f, y, 12f, FW.AMBER, 0, 1) }
            g.text("${Fa.d(n)}. ${IChing.NAMES[n - 1]}", w / 2, 222f, 14f, Theme.accent, 0, 2)
        }
        out += GlassCard(Row(listOfNotNull(hexNode(prim, n1, moving, "هگزاگرام اصلی"), if (moving.isNotEmpty()) hexNode(rel, n2, emptyList(), "هگزاگرام دگرگون") else null), gap = 8f), pad = 10f, glow = Theme.accent)
        val lo = IChing.tri(prim.copyOfRange(0, 3)); val up = IChing.tri(prim.copyOfRange(3, 6))
        out += FW.card(FW.title("${Fa.d(n1)}. ${IChing.NAMES[n1 - 1]}", "${IChing.TRI_FA[up]} بر فراز ${IChing.TRI_FA[lo]}"), FW.note(IChing.ADVICE[n1 - 1], 1, Theme.TEXT, 14f),
            FW.note(if (moving.isEmpty()) "خط متحرکی نیست: وضعیت پایدار است." else "خط‌های متحرک: ${moving.joinToString("، ") { Fa.d(it + 1) }} (از پایین) — موقعیت در حال گذر به «${IChing.NAMES[n2 - 1]}» است: ${IChing.ADVICE[n2 - 1]}", 1, FW.AMBER, 12.5f))
    }

    private fun tarot(out: ArrayList<Node>) {
        out += FW.card(FW.title("فال تاروت", "۷۸ کارت · ۲۲ کارت بزرگ و ۵۶ کوچک"), SelChips(Tarot.SPREADS.map { it.first }, spread) { spread = it; cards = emptyList(); refresh() },
            Button(if (cards.isEmpty()) "بُر زدن و کشیدن" else "کشیدن دوباره", "star") {
                val d = Tarot.deck.toMutableList(); java.util.Collections.shuffle(d, rnd)
                cards = d.take(Tarot.SPREADS[spread].second.size).map { it to (rnd.nextInt(3) == 0) }; castAt = Ui.now; refresh() })
        if (cards.isEmpty()) { out += FW.note("نیت کنید، چیدمان را انتخاب کنید و کارت بکشید.", 0); return }
        val pos = Tarot.SPREADS[spread].second; val since = castAt
        val cols = min(3, cards.size); val rows = (cards.size + cols - 1) / cols
        out += GlassCard(Custom(rows * 170f) { g, w, h ->
            val cw = w / cols
            for ((i, p) in cards.withIndex()) { val (c, rev) = p; val cx = w - (i % cols + .5f) * cw; val y0 = (i / cols) * 170f
                val k = ((Ui.now - since - i * 180) / 500f).coerceIn(0f, 1f); if (k < 1f) Ui.frame()
                val col = if (c.suit < 0) FW.AMBER else intArrayOf(0xFFFF6FA8.toInt(), 0xFF6FB6FF.toInt(), 0xFFFF9A3C.toInt(), 0xFF5CF29A.toInt())[c.suit]
                g.save(); g.translate(cx, y0 + 70f); g.scale(k.coerceAtLeast(.02f), 1f); if (rev) g.rotate(180f)
                g.rrect(-38f, -60f, 76f, 120f, 10f, 0xFF140F26.toInt()); g.strokeRRect(-37f, -59f, 74f, 118f, 9f, 1.5f, C.a(col, .9f))
                g.text(c.sym, 0f, -10f, 26f, col, 0, 2); g.restore()
                g.text(g.ellip(c.name, cw - 8f, 11.5f, 1), cx, y0 + 144f, 11.5f, Theme.TEXT, 0, 1); g.text(pos[i] + if (rev) " · وارونه" else "", cx, y0 + 162f, 10f, Theme.TEXT3, 0, 0) }
        }, pad = 10f, glow = FW.AMBER)
        out += FW.card(RowList(cards.mapIndexed { i, (c, rev) -> RowList.Row4("${pos[i]}: ${c.name}${if (rev) " (وارونه)" else ""}", if (rev) c.rev else c.up, null, if (rev) Theme.RED else Theme.GREEN) }, 58f))
    }

    private fun numbers(app: NojumApp, out: ArrayList<Node>) {
        out += FW.card(FW.title("عددشناسی تولد و نام"),
            FW.field("تاریخ تولد", "${Fa.d(bD)} ${Fa.months[bM - 1]} ${Fa.d(bY)}", "calendar") { FPick.date(app, "تاریخ تولد", 0, bY, bM, bD) { y, m, d -> bY = y; bM = m; bD = d; refresh() } },
            FField("نام به لاتین (اختیاری)", latin, FInput.EN, "font", app) { latin = it; refresh() })
        val g = CalMath.jdnToGregorian(Jalali.toJdn(bY, bM, clampDay(bD, Jalali.monthLength(bY, bM))))
        val lp = Huruf.reduce(Huruf.reduce(g[0]) + Huruf.reduce(g[1]) + Huruf.reduce(g[2]))
        val bday = Huruf.reduce(g[2]); val now = FT.zdt(Feat.now)
        val py = Huruf.reduce(Huruf.reduce(g[1]) + Huruf.reduce(g[2]) + Huruf.reduce(now.year), false)
        val dest = if (latin.isNotBlank()) Huruf.reduce(Huruf.pyth(latin)) else null
        out += FW.tiles(listOfNotNull(Triple("مسیر زندگی", Fa.d(lp), FW.VIOLET), Triple("عدد روز تولد", Fa.d(bday), Theme.accent), Triple("سال شخصی ${Fa.d(now.year)}", Fa.d(py), Theme.GREEN),
            dest?.let { Triple("عدد نام (فیثاغورسی)", Fa.d(it), FW.AMBER) }), 2, 70f, 22f)
        out += FW.card(FW.title("معنی"), FW.note("مسیر زندگی ${Fa.d(lp)}: ${Huruf.NUM_MEANING[lp]}", 1, Theme.TEXT, 13f),
            FW.note("سال شخصی ${Fa.d(py)}: " + when (py) { 1 -> "سال آغازها؛ بذر بکارید."; 2 -> "سال صبر و همکاری."; 3 -> "سال بیان و شادی."; 4 -> "سال کار و بنیان."; 5 -> "سال تغییر و سفر."
                6 -> "سال خانواده و مسئولیت."; 7 -> "سال درون‌نگری و آموختن."; 8 -> "سال پول و قدرت."; else -> "سال پایان‌ها و رها کردن." }, 1, Theme.TEXT2, 12.5f),
            *(if (dest != null) arrayOf(FW.note("عدد نام ${Fa.d(dest)}: ${Huruf.NUM_MEANING[dest]}", 1, Theme.TEXT2, 12.5f)) else emptyArray()))
    }
}

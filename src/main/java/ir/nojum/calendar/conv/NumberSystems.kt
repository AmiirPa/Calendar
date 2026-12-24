package ir.nojum.calendar.conv

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode

/** Positional bases 2–36 (with fractions), Roman numerals, Abjad numerals, digit scripts. */
object NumberSystems {
    private const val DIGITS = "0123456789abcdefghijklmnopqrstuvwxyz"

    data class BaseInfo(val base: Int, val fa: String, val en: String)
    val namedBases = listOf(BaseInfo(2, "دودویی (باینری)", "Binary"), BaseInfo(3, "سه‌تایی", "Ternary"), BaseInfo(8, "هشت‌تایی (اکتال)", "Octal"),
        BaseInfo(10, "ده‌دهی", "Decimal"), BaseInfo(12, "دوازده‌تایی", "Duodecimal"), BaseInfo(16, "شانزده‌تایی (هگز)", "Hexadecimal"),
        BaseInfo(20, "بیست‌تایی", "Vigesimal"), BaseInfo(32, "سی‌ودوتایی", "Base32"), BaseInfo(36, "سی‌وشش‌تایی", "Base36"), BaseInfo(60, "شصت‌گانی (بابلی)", "Sexagesimal"))

    /** Parse a string in [base] (2..36). Accepts sign, '.' fraction, Persian digits, 0x/0b/0o prefixes when base matches. */
    fun parse(text: String, base: Int): BigDecimal {
        require(base in 2..36) { "base must be 2..36" }
        var t = Fa.toLatinDigits(text.trim()).lowercase().replace("_", "").replace(" ", "")
        var neg = false
        if (t.startsWith("-")) { neg = true; t = t.substring(1) } else if (t.startsWith("+")) t = t.substring(1)
        if (base == 16 && t.startsWith("0x")) t = t.substring(2)
        if (base == 2 && t.startsWith("0b")) t = t.substring(2)
        if (base == 8 && t.startsWith("0o")) t = t.substring(2)
        require(t.isNotEmpty()) { "empty" }
        val dot = t.indexOf('.')
        val ip = if (dot >= 0) t.substring(0, dot) else t
        val fp = if (dot >= 0) t.substring(dot + 1) else ""
        var iv = BigInteger.ZERO
        val b = BigInteger.valueOf(base.toLong())
        for (c in ip) { val d = DIGITS.indexOf(c); require(d in 0 until base) { "invalid digit '$c' for base $base" }; iv = iv.multiply(b).add(BigInteger.valueOf(d.toLong())) }
        var result = BigDecimal(iv)
        if (fp.isNotEmpty()) {
            var num = BigInteger.ZERO
            for (c in fp) { val d = DIGITS.indexOf(c); require(d in 0 until base) { "invalid digit '$c' for base $base" }; num = num.multiply(b).add(BigInteger.valueOf(d.toLong())) }
            result = result.add(BigDecimal(num).divide(BigDecimal(b.pow(fp.length)), MathContext(60, RoundingMode.HALF_EVEN)))
        }
        return if (neg) result.negate() else result
    }

    /** Format value in [base], up to [maxFrac] fractional digits (trailing zeros trimmed). */
    fun format(value: BigDecimal, base: Int, maxFrac: Int = 20, upper: Boolean = true): String {
        require(base in 2..36)
        val neg = value.signum() < 0
        val a = value.abs()
        val ip = a.toBigInteger()
        var s = ip.toString(base)
        var frac = a.subtract(BigDecimal(ip))
        if (frac.signum() != 0 && maxFrac > 0) {
            val sb = StringBuilder(".")
            val bd = BigDecimal(base)
            var k = 0
            while (frac.signum() != 0 && k < maxFrac) {
                frac = frac.multiply(bd); val d = frac.toBigInteger().toInt(); sb.append(DIGITS[d]); frac = frac.subtract(BigDecimal(d)); k++
            }
            s += sb.toString().trimEnd('0').let { if (it == ".") "" else it }
        }
        if (upper) s = s.uppercase()
        return (if (neg) "-" else "") + s
    }
    fun convert(text: String, fromBase: Int, toBase: Int, maxFrac: Int = 20): String = format(parse(text, fromBase), toBase, maxFrac)

    /** Sexagesimal (degrees/hours) display: 12.5125 → 12;30,45 */
    fun toSexagesimal(v: Double, parts: Int = 3): String {
        var x = Math.abs(v); val out = ArrayList<String>()
        for (i in 0 until parts) { val d = Math.floor(x + 1e-9).toLong(); out.add(d.toString()); x = (x - d) * 60 }
        return (if (v < 0) "-" else "") + out[0] + (if (out.size > 1) ";" + out.drop(1).joinToString(",") else "")
    }

    // ---------------- Roman
    private val romanVals = intArrayOf(1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1)
    private val romanSyms = arrayOf("M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I")
    /** 1..3999 standard; up to 3,999,999 using vinculum (overline U+0305) for thousands. */
    fun toRoman(n: Int): String {
        require(n in 1..3_999_999) { "Roman numerals: 1..3999999" }
        if (n >= 4000) {
            val th = n / 1000; val rest = n % 1000
            val big = toRoman(th).map { "$it\u0305" }.joinToString("")
            return big + if (rest > 0) toRoman(rest) else ""
        }
        var x = n; val sb = StringBuilder()
        for (i in romanVals.indices) while (x >= romanVals[i]) { sb.append(romanSyms[i]); x -= romanVals[i] }
        return sb.toString()
    }
    /** Strict parse (must be canonical). Returns null if invalid. */
    fun fromRoman(s: String): Int? {
        val t = s.trim().uppercase()
        if (t.isEmpty()) return null
        if (t.contains('\u0305')) {
            val idx = t.lastIndexOf('\u0305')
            val big = t.substring(0, idx + 1).replace("\u0305", "")
            val rest = t.substring(idx + 1)
            val b = fromRoman(big) ?: return null
            val r = if (rest.isEmpty()) 0 else fromRoman(rest) ?: return null
            // review 5-L10: canonical only — «I̅» (1000) must be written «M»; the vinculum form is for 4 000 and above
            val v = b * 1000 + r
            return if (v in 4000..3_999_999 && toRoman(v) == t) v else null
        }
        val map = mapOf('I' to 1, 'V' to 5, 'X' to 10, 'L' to 50, 'C' to 100, 'D' to 500, 'M' to 1000)
        var total = 0
        for (i in t.indices) {
            val v = map[t[i]] ?: return null
            val nx = if (i + 1 < t.length) map[t[i + 1]] ?: return null else 0
            total += if (v < nx) -v else v
        }
        return if (total in 1..3999 && toRoman(total) == t) total else null
    }

    // ---------------- Abjad numerals (حساب جُمَّل، ترتیب ابجد)
    val abjadLetters: Map<Char, Int> = linkedMapOf(
        'ا' to 1, 'ب' to 2, 'ج' to 3, 'د' to 4, 'ه' to 5, 'و' to 6, 'ز' to 7, 'ح' to 8, 'ط' to 9,
        'ی' to 10, 'ک' to 20, 'ل' to 30, 'م' to 40, 'ن' to 50, 'س' to 60, 'ع' to 70, 'ف' to 80, 'ص' to 90,
        'ق' to 100, 'ر' to 200, 'ش' to 300, 'ت' to 400, 'ث' to 500, 'خ' to 600, 'ذ' to 700, 'ض' to 800, 'ظ' to 900, 'غ' to 1000)
    private val units = "ابجدهوزحط"; private val tensL = "یکلمنسعفص"; private val hundredsL = "قرشتثخذضظ"
    private fun abjadUnder1000(n: Int): String {
        val sb = StringBuilder()
        if (n / 100 > 0) sb.append(hundredsL[n / 100 - 1])
        if (n / 10 % 10 > 0) sb.append(tensL[n / 10 % 10 - 1])
        if (n % 10 > 0) sb.append(units[n % 10 - 1])
        return sb.toString()
    }
    /** Number → Abjad letters, largest first. 1403 → «غتج», 2000 → «بغ». */
    fun toAbjad(n: Long): String {
        require(n > 0) { "abjad: positive" }
        if (n < 1000) return abjadUnder1000(n.toInt())
        val th = n / 1000; val rest = (n % 1000).toInt()
        val thPart = if (th == 1L) "غ" else toAbjad(th) + "غ"
        return thPart + if (rest > 0) abjadUnder1000(rest) else ""
    }
    /** Abjad letters → number; a «غ» multiplies the value accumulated before it (بغ = 2000). Plain letter sum if [multiplier]=false. */
    fun fromAbjad(s: String, multiplier: Boolean = true): Long {
        val t = normalizeAbjad(s)
        // v12.4 (review logic-M13): «غ» multiplies only in a real numeral (canonical largest-first form whose thousands are written
        // with one letter, e.g. «بغ» 2000, «غتج» 1403). An ordinary word such as «باغ» or «تیغ» is a plain letter sum (1003, 1410).
        if (multiplier && t.contains('غ')) {
            val m = fromAbjadRaw(t, true)
            val canonical = m > 0 && try { toAbjad(m) == t.filter { abjadLetters.containsKey(it) } } catch (_: Throwable) { false }
            val singleLetterThousands = t.split('غ').dropLast(1).all { it.filter { c -> abjadLetters.containsKey(c) }.length <= 1 }
            return if (canonical && singleLetterThousands) m else fromAbjadRaw(t, false)
        }
        return fromAbjadRaw(t, multiplier)
    }
    private fun fromAbjadRaw(t: String, multiplier: Boolean): Long {
        var total = 0L; var acc = 0L
        for (c in t) {
            val v = abjadLetters[c] ?: continue
            if (multiplier && c == 'غ') { total += (if (acc == 0L) 1 else acc) * 1000; acc = 0 } else acc += v
        }
        return total + acc
    }
    /** review 5-M8: one letter table with ikh.Abjad — «ء» and «ٱ» count as alef (1), «ۀ» «ھ» «ہ» as «ه» (5), «ئ» as «ی», «ؤ» as «و». */
    fun normalizeAbjad(s: String): String = Fa.normalizeLetters(s).replace('آ', 'ا').replace('أ', 'ا').replace('إ', 'ا').replace('ء', 'ا').replace('ٱ', 'ا')
        .replace('ھ', 'ه').replace('ہ', 'ه')
        .replace('ؤ', 'و').replace('ئ', 'ی').replace('پ', 'ب').replace('چ', 'ج').replace('ژ', 'ز').replace('گ', 'ک')

    // ---------------- digit scripts
    enum class Script(val zero: Char, val fa: String, val en: String) {
        LATIN('0', "لاتین", "Latin"), PERSIAN('۰', "فارسی", "Persian"), ARABIC('٠', "عربی", "Arabic-Indic"),
        DEVANAGARI('०', "دوناگری", "Devanagari"), BENGALI('০', "بنگالی", "Bengali"), THAI('๐', "تایلندی", "Thai"),
        FULLWIDTH('０', "تمام‌عرض", "Fullwidth")
    }
    fun toScript(s: String, script: Script): String {
        val latin = Fa.toLatinDigits(s)
        val sb = StringBuilder()
        for (c in latin) sb.append(if (c in '0'..'9') script.zero + (c - '0') else c)
        var out = sb.toString()
        if (script == Script.PERSIAN || script == Script.ARABIC) out = out.replace('.', Fa.DECIMAL_SEP).replace(',', Fa.THOUSANDS_SEP)
        return out
    }
    /** Any script → Latin ASCII digits. */
    fun toLatin(s: String): String {
        val sb = StringBuilder()
        for (c in s) {
            val sc = Script.values().firstOrNull { c >= it.zero && c <= it.zero + 9 }
            sb.append(if (sc != null) '0' + (c - sc.zero) else c)
        }
        return Fa.toLatinDigits(sb.toString())
    }
}

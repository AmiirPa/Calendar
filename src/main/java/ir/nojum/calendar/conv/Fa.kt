package ir.nojum.calendar.conv

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** Persian digit / number formatting helpers. */
object Fa {
    const val PERSIAN_DIGITS = "۰۱۲۳۴۵۶۷۸۹"
    const val ARABIC_DIGITS = "٠١٢٣٤٥٦٧٨٩"
    const val THOUSANDS_SEP = '٬'   // U+066C
    const val DECIMAL_SEP = '٫'     // U+066B
    const val MINUS = '−'

    fun toPersianDigits(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s) sb.append(if (c in '0'..'9') PERSIAN_DIGITS[c - '0'] else c)
        return sb.toString()
    }
    fun toArabicDigits(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s) sb.append(when (c) { in '0'..'9' -> ARABIC_DIGITS[c - '0']; in '۰'..'۹' -> ARABIC_DIGITS[c - '۰']; else -> c })
        return sb.toString()
    }
    /** Converts Persian/Arabic-Indic digits and separators to ASCII. */
    fun toLatinDigits(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s) sb.append(when (c) {
            in '۰'..'۹' -> '0' + (c - '۰')
            in '٠'..'٩' -> '0' + (c - '٠')
            DECIMAL_SEP -> '.'
            THOUSANDS_SEP -> ','
            MINUS -> '-'
            else -> c
        })
        return sb.toString()
    }
    /** Normalizes Arabic letter forms to Persian (ي→ی، ك→ک، ى→ی). */
    fun normalizeLetters(s: String): String = s.replace('ي', 'ی').replace('ك', 'ک').replace('ى', 'ی').replace('ۀ', 'ه').replace('ة', 'ه')

    /** Parses user input with any digit script, thousands separators, '٫' decimal. Returns null if invalid. */
    fun parseNumber(input: String): BigDecimal? {
        val raw = input.trim()
        var t = toLatinDigits(raw).replace(" ", "").replace("\u200c", "").replace("_", "").replace('\u060C', ',')   // ، Arabic comma
        // L7: a single comma with no other decimal mark, followed by 1–2 digits (or more than 3), is a decimal comma: «3,5» = 3.5,
        // «1,25» = 1.25 (European keyboards). «1,000» / «12,345,678» and the explicit Arabic thousands mark «٬» stay grouping.
        val decimalComma = raw.indexOf(THOUSANDS_SEP) < 0 && t.count { it == ',' } == 1 && t.none { it == '.' || it == '٫' } &&
            Regex("\\d,(\\d{1,2}|\\d{4,})$").containsMatchIn(t)
        t = if (decimalComma) t.replace(',', '.') else t.replace(",", "")
        t = t.replace('٫', '.').replace(Regex("(?<=\\d)/(?=\\d)"), ".")   // v12.4 (review logic-L5): «۳/۵» and «۳٫۵» = 3.5
        if (t.startsWith("+")) t = t.substring(1)
        if (t.isEmpty()) return null
        return try { BigDecimal(t) } catch (e: NumberFormatException) { null }
    }
    fun parseDouble(input: String): Double? = parseNumber(input)?.toDouble()

    /**
     * Format a number.
     * @param maxFraction max fraction digits (trailing zeros stripped)
     * @param significant if > 0, round to this many significant digits first (good for converter output)
     * @param persian use Persian digits and Persian separators
     * @param grouping insert thousands separators
     * Very large / tiny magnitudes switch to scientific notation (×10ⁿ).
     */
    fun format(value: Double, maxFraction: Int = 6, significant: Int = 12, persian: Boolean = true, grouping: Boolean = true): String {
        if (value.isNaN()) return if (persian) "نامعین" else "NaN"
        if (value.isInfinite()) return (if (value < 0) "-" else "") + "∞"
        return format(BigDecimal(value.toString()), maxFraction, significant, persian, grouping)
    }

    fun format(value: BigDecimal, maxFraction: Int = 6, significant: Int = 12, persian: Boolean = true, grouping: Boolean = true): String {
        var v = value
        if (v.signum() == 0) return if (persian) "۰" else "0"
        if (significant > 0) v = v.round(MathContext(significant, RoundingMode.HALF_UP))
        val abs = v.abs()
        // digits after the point needed to show ~4 significant digits of a small number
        val needed = -(abs.precision() - abs.scale() - 1) + 3
        val sci = abs >= BigDecimal("1e15") || (abs < BigDecimal("0.001") && needed > maxFraction) || abs < BigDecimal("1e-9")
        if (sci) return scientific(v, if (significant > 0) significant.coerceAtMost(8) else 8, persian)
        v = v.setScale(maxFraction, RoundingMode.HALF_UP).stripTrailingZeros()
        if (v.scale() < 0) v = v.setScale(0)
        val plain = v.toPlainString()
        return groupAndLocalize(plain, persian, grouping)
    }

    /** Fixed number of decimals (e.g. money). */
    fun fixed(value: Double, decimals: Int, persian: Boolean = true, grouping: Boolean = true): String {
        val v = BigDecimal(value.toString()).setScale(decimals, RoundingMode.HALF_UP)
        return groupAndLocalize(v.toPlainString(), persian, grouping)
    }

    fun scientific(v: BigDecimal, sig: Int, persian: Boolean): String {
        val neg = v.signum() < 0
        val a = v.abs()
        val exp = a.precision() - a.scale() - 1
        var mant = a.movePointLeft(exp).round(MathContext(sig, RoundingMode.HALF_UP)).stripTrailingZeros()
        var e = exp
        if (mant >= BigDecimal.TEN) { mant = mant.movePointLeft(1); e++ }
        val m = (if (neg) "-" else "") + mant.toPlainString()
        return if (persian) toPersianDigits(m.replace('.', DECIMAL_SEP).replace('-', MINUS)) + " × ۱۰" + superscript(toPersianDigits(e.toString()))
        else "$m×10" + superscript(e.toString())
    }
    private fun superscript(s: String): String {
        val sb = StringBuilder()
        for (c in s) sb.append(when (c) { '-', MINUS -> '⁻'; in '0'..'9' -> "⁰¹²³⁴⁵⁶⁷⁸⁹"[c - '0']; in '۰'..'۹' -> "⁰¹²³⁴⁵⁶⁷⁸⁹"[c - '۰']; else -> c })
        return sb.toString()
    }

    fun groupAndLocalize(plain: String, persian: Boolean, grouping: Boolean): String {
        val neg = plain.startsWith("-")
        val p = if (neg) plain.substring(1) else plain
        val dot = p.indexOf('.')
        val intPart = if (dot >= 0) p.substring(0, dot) else p
        val frac = if (dot >= 0) p.substring(dot + 1) else ""
        val sb = StringBuilder()
        val sep = if (persian) THOUSANDS_SEP else ','
        for ((k, c) in intPart.withIndex()) {
            if (grouping && k > 0 && (intPart.length - k) % 3 == 0) sb.append(sep)
            sb.append(c)
        }
        if (frac.isNotEmpty()) sb.append(if (persian) DECIMAL_SEP else '.').append(frac)
        var out = sb.toString()
        if (neg) out = (if (persian) "−" else "-") + out
        return if (persian) toPersianDigits(out) else out
    }

    /** Group digits of a big integer string (e.g. rial prices). */
    fun money(amount: Long, persian: Boolean = true): String = groupAndLocalize(amount.toString(), persian, true)
}

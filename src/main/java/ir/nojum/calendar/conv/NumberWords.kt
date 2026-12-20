package ir.nojum.calendar.conv

import java.math.BigDecimal
import java.math.BigInteger

/** Number ⇄ Persian words (حروف), Persian ordinals, and English words. Short scale as used in Iran (میلیارد = 10⁹). */
object NumberWords {
    private val ones = arrayOf("صفر", "یک", "دو", "سه", "چهار", "پنج", "شش", "هفت", "هشت", "نه")
    private val teens = arrayOf("ده", "یازده", "دوازده", "سیزده", "چهارده", "پانزده", "شانزده", "هفده", "هجده", "نوزده")
    private val tens = arrayOf("", "", "بیست", "سی", "چهل", "پنجاه", "شصت", "هفتاد", "هشتاد", "نود")
    private val hundreds = arrayOf("", "صد", "دویست", "سیصد", "چهارصد", "پانصد", "ششصد", "هفتصد", "هشتصد", "نهصد")
    private val scales = arrayOf("", "هزار", "میلیون", "میلیارد", "تریلیون", "کوادریلیون", "کوینتیلیون", "سکستیلیون", "سپتیلیون", "اکتیلیون", "نونیلیون", "دسیلیون")
    private val fracNames = arrayOf("", "دهم", "صدم", "هزارم", "ده‌هزارم", "صدهزارم", "میلیونیم", "ده‌میلیونیم", "صدمیلیونیم", "میلیاردیم")
    private const val AND = " و "

    private fun under1000(n: Int): String {
        val parts = ArrayList<String>()
        val h = n / 100; val r = n % 100
        if (h > 0) parts.add(hundreds[h])
        if (r in 10..19) parts.add(teens[r - 10])
        else {
            if (r / 10 > 0) parts.add(tens[r / 10])
            if (r % 10 > 0) parts.add(ones[r % 10])
        }
        return parts.joinToString(AND)
    }

    /** Integer to Persian words. */
    fun toWords(n: BigInteger): String {
        if (n.signum() == 0) return ones[0]
        if (n.signum() < 0) return "منفی " + toWords(n.negate())
        val groups = ArrayList<Int>()
        var x = n
        val k = BigInteger.valueOf(1000)
        while (x.signum() > 0) { val qr = x.divideAndRemainder(k); groups.add(qr[1].toInt()); x = qr[0] }
        require(groups.size <= scales.size) { "Number too large" }
        val parts = ArrayList<String>()
        for (i in groups.indices.reversed()) {
            val g = groups[i]
            if (g == 0) continue
            parts.add(when {
                i == 0 -> under1000(g)
                i == 1 && g == 1 -> "هزار"
                else -> under1000(g) + " " + scales[i]
            })
        }
        return parts.joinToString(AND)
    }
    fun toWords(n: Long): String = toWords(BigInteger.valueOf(n))

    /** Decimal to words: 3.25 → «سه و بیست و پنج صدم» (or with «ممیز»). */
    fun toWords(d: BigDecimal, useMomayez: Boolean = false): String {
        val v = d.stripTrailingZeros()
        if (v.scale() <= 0) return toWords(v.toBigIntegerExact())
        val neg = v.signum() < 0
        val a = v.abs()
        val ip = a.toBigInteger()
        val scale = a.scale()
        val fp = a.subtract(BigDecimal(ip)).movePointRight(scale).toBigInteger()
        val fracName = if (scale < fracNames.size) fracNames[scale] else "به توان منفی " + toWords(scale.toLong()) + " ده"
        val fw = toWords(fp) + " " + fracName
        val s = if (ip.signum() == 0) fw else toWords(ip) + (if (useMomayez) " ممیز " else AND) + fw
        return (if (neg) "منفی " else "") + s
    }
    fun toWords(d: Double): String = toWords(BigDecimal(d.toString()))

    /** Ordinal: 1 → یکم (or اول), 3 → سوم, 30 → سی‌ام. @param suffixMin true → «یکمین/سومین». */
    fun ordinal(n: Long, firstAsAval: Boolean = false, suffixMin: Boolean = false): String {
        if (n == 1L && firstAsAval) return if (suffixMin) "نخستین" else "اول"
        val w = toWords(n)
        val base = when {
            w.endsWith("سه") -> w.dropLast(2) + "سوم"
            w.endsWith("ی") -> w + "\u200cام"
            else -> w + "م"
        }
        return if (suffixMin) base + "ین" else base
    }

    // ---------------- words → number
    private val wordValues: Map<String, Long> by lazy {
        val m = HashMap<String, Long>()
        ones.forEachIndexed { i, s -> m[s] = i.toLong() }
        teens.forEachIndexed { i, s -> m[s] = 10L + i }
        tens.forEachIndexed { i, s -> if (s.isNotEmpty()) m[s] = i * 10L }
        hundreds.forEachIndexed { i, s -> if (s.isNotEmpty()) m[s] = i * 100L }
        m["یکصد"] = 100; m["شیش"] = 6; m["هیجده"] = 18; m["هژده"] = 18; m["پونزده"] = 15; m["شونزده"] = 16; m["سیصد"] = 300
        m["دوصد"] = 200; m["پنصد"] = 500; m["یک"] = 1; m["یه"] = 1
        m
    }
    private val scaleValues: Map<String, Int> by lazy { scales.withIndex().filter { it.index > 0 }.associate { it.value to it.index } + mapOf("بیلیون" to 3, "بیلیارد" to 5) }

    /** Parses Persian number words (also accepts digits mixed in, e.g. «۲ میلیون و پانصد هزار»). Returns null if unparsable. */
    fun fromWords(text: String): BigDecimal? {
        var t = Fa.normalizeLetters(Fa.toLatinDigits(text)).replace('\u200c', ' ').replace("‌", " ").trim()
        if (t.isEmpty()) return null
        var neg = false
        if (t.startsWith("منفی")) { neg = true; t = t.removePrefix("منفی").trim() }
        // fraction: "... ممیز X صدم" or "... و X صدم" ending with a fraction name
        val fracIdx = fracNames.withIndex().filter { it.index > 0 }.sortedByDescending { it.value.length }
            .firstOrNull { t.replace(" ", "").endsWith(it.value.replace("‌", "").replace(" ", "")) }
        if (fracIdx != null) {
            val fname = fracIdx.value.replace("‌", " ")
            val body = t.removeSuffix(fname).removeSuffix(fracIdx.value).trim()
            // split integer part from fraction numerator by "ممیز" or the last " و " preceding a sub-1000*... value
            val mom = body.indexOf("ممیز")
            val (ip, fpText) = if (mom >= 0) body.substring(0, mom).trim() to body.substring(mom + 4).trim()
                else splitIntFrac(body, fracIdx.index)
            val num = parseInt(fpText) ?: return null
            val fraction = BigDecimal(num).movePointLeft(fracIdx.index)
            val ipv = if (ip.isBlank()) BigInteger.ZERO else parseInt(ip) ?: return null
            val r = BigDecimal(ipv).add(fraction)
            return if (neg) r.negate() else r
        }
        val v = parseDec(t) ?: return null
        return if (neg) v.negate() else v
    }

    /** Try every " و " split point: the numerator must be < 10^scale; pick the split where both sides parse. */
    private fun splitIntFrac(body: String, scale: Int): Pair<String, String> {
        val idxs = Regex(" و ").findAll(body).map { it.range.first }.toList()
        val limit = BigInteger.TEN.pow(scale)
        for (i in idxs) {
            val a = body.substring(0, i); val b = body.substring(i + 3)
            val bv = parseInt(b); val av = parseInt(a)
            if (av != null && bv != null && bv < limit) return a to b
        }
        return "" to body
    }

    private fun parseInt(text: String): BigInteger? = parseDec(text)?.let { try { it.toBigIntegerExact() } catch (_: ArithmeticException) { null } }

    /** v12.4 (review logic-M12): accumulates in BigDecimal, so «۲.۵ میلیون» = 2 500 000 and «دو و نیم میلیون» = 2 500 000
     *  (a decimal digit token may use '.', '٫' or '/' as the separator). */
    private fun parseDec(text: String): BigDecimal? {
        val tokens = text.replace(" و ", " ").split(Regex("\\s+")).filter { it.isNotEmpty() && it != "و" }
        if (tokens.isEmpty()) return null
        var total = BigDecimal.ZERO
        var group = BigDecimal.ZERO
        var lastScale = Int.MAX_VALUE
        for (tk0 in tokens) {
            val tk = tk0.removePrefix("و")
            val sc = scaleValues[tk]
            when {
                sc != null -> {
                    if (sc >= lastScale) {
                        // e.g. "هزار میلیارد" : multiply accumulated total
                        total = (total.add(group)).multiply(BigDecimal.TEN.pow(3 * sc)); group = BigDecimal.ZERO
                    } else {
                        val g = if (group.signum() == 0) BigDecimal.ONE else group
                        total = total.add(g.multiply(BigDecimal.TEN.pow(3 * sc))); group = BigDecimal.ZERO
                    }
                    lastScale = sc
                }
                tk == "نیم" -> group = group.add(BigDecimal("0.5"))
                wordValues.containsKey(tk) -> group = group.add(BigDecimal.valueOf(wordValues[tk]!!))
                tk.all { it.isDigit() || it == ',' || it == '.' || it == '٫' || it == '/' } -> {
                    val bd = tk.replace(",", "").replace('٫', '.').replace('/', '.').toBigDecimalOrNull() ?: return null
                    group = group.add(bd)
                }
                else -> return null
            }
        }
        return total.add(group).stripTrailingZeros().let { if (it.scale() < 0) it.setScale(0) else it }
    }

    // ---------------- English
    private val enOnes = arrayOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve",
        "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen")
    private val enTens = arrayOf("", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")
    private val enScales = arrayOf("", "thousand", "million", "billion", "trillion", "quadrillion", "quintillion", "sextillion")
    private fun enUnder1000(n: Int): String {
        val sb = StringBuilder()
        if (n >= 100) { sb.append(enOnes[n / 100]).append(" hundred"); if (n % 100 != 0) sb.append(" ") }
        val r = n % 100
        if (r in 1..19) sb.append(enOnes[r])
        else if (r >= 20) { sb.append(enTens[r / 10]); if (r % 10 != 0) sb.append("-").append(enOnes[r % 10]) }
        return sb.toString()
    }
    fun toEnglish(n: BigInteger): String {
        if (n.signum() == 0) return "zero"
        if (n.signum() < 0) return "minus " + toEnglish(n.negate())
        val groups = ArrayList<Int>(); var x = n; val k = BigInteger.valueOf(1000)
        while (x.signum() > 0) { val qr = x.divideAndRemainder(k); groups.add(qr[1].toInt()); x = qr[0] }
        require(groups.size <= enScales.size) { "Number too large" }
        return groups.indices.reversed().filter { groups[it] != 0 }.joinToString(" ") { i -> enUnder1000(groups[i]) + if (i > 0) " " + enScales[i] else "" }
    }
    fun toEnglish(n: Long) = toEnglish(BigInteger.valueOf(n))

    /** Rial amount in words, both rial and toman: 2_669_000 → «دو میلیون و ... ریال (= ... تومان)». */
    fun rialWords(rial: Long): Pair<String, String> = (toWords(rial) + " ریال") to (toWords(BigDecimal(rial).movePointLeft(1)) + " تومان")
}

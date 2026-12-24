package ir.nojum.calendar.ikh

/** حساب ابجد (جُمَّل) — علوم غریبه / تفسیر سنتی. */
object Abjad {
    private val A get() = IkhData.abjad
    private val kabirMap: Map<Char, Int> by lazy { J.m(A["kabir"]).entries.associate { it.key[0] to J.i(it.value) } }
    private val ORDER: String by lazy { J.s(A["order"]) }
    private val PERSIAN_EXTRA = setOf('پ', 'چ', 'ژ', 'گ')
    val label: String get() = J.s(A["label"])
    val definitions: Map<String, String> get() = J.m(A["definitions"]).mapValues { J.s(it.value) }

    data class LetterValue(val letter: Char, val kabir: Int, val saghir: Int, val wasit: Int, val akbar: Long, val ordinal: Int, val group: String)
    data class AbjadResult(
        val text: String, val letters: List<LetterValue>,
        /** ابجد کبیر */ val kabir: Int,
        /** ابجد صغیر: sum of per-letter (kabir mod 9) */ val saghir: Int,
        /** ابجد وسیط: sum of per-letter (kabir mod 12) */ val wasit: Int,
        /** ابجد اکبر: sum of squares */ val akbar: Long,
        /** sum of letter positions in abjad order (1..28) */ val ordinalSum: Int,
        /** classic remainder of total kabir by 9 (1..9) and by 12 (1..12) */ val root9: Int, val root12: Int,
    )

    /** Strips diacritics, tatweel, ZWNJ, spaces and punctuation; maps Arabic forms. */
    fun normalize(s: String, includePersianLetters: Boolean = true): String = buildString {
        for (c in s) {
            if (c in '\u064B'..'\u065F' || c == '\u0670' || c == 'ـ' || c == '\u200C' || c == '\u200F' || c == '\u200E') continue
            if (!includePersianLetters && c in PERSIAN_EXTRA) continue
            // review 5-M8: same letter table as conv.NumberSystems.normalizeAbjad — «ۀ» «ھ» «ہ» are «ه», alef-wasla «ٱ» is «ا» (they were dropped)
            val m = when (c) { 'ۀ', 'ھ', 'ہ' -> 'ه'; 'ٱ' -> 'ا'; else -> c }
            if (kabirMap.containsKey(m)) append(m)
        }
    }

    private fun base(c: Char): Char = when (c) { 'پ' -> 'ب'; 'چ' -> 'ج'; 'ژ' -> 'ز'; 'گ', 'ك' -> 'ک'; 'ي', 'ى', 'ئ' -> 'ی'; 'آ', 'أ', 'إ', 'ء' -> 'ا'; 'ة' -> 'ه'; 'ؤ' -> 'و'; else -> c }
    private val GROUPS = listOf("ابجد", "هوز", "حطی", "کلمن", "سعفص", "قرشت", "ثخذ", "ضظغ")

    fun compute(text: String, includePersianLetters: Boolean = true): AbjadResult {
        val n = normalize(text, includePersianLetters)
        val lv = n.map { c ->
            val k = kabirMap[c] ?: 0; val b = base(c)
            LetterValue(c, k, k % 9, k % 12, k.toLong() * k, ORDER.indexOf(b) + 1, GROUPS.firstOrNull { it.contains(b) } ?: "")
        }
        val kab = lv.sumOf { it.kabir }
        return AbjadResult(text, lv, kab, lv.sumOf { it.saghir }, lv.sumOf { it.wasit }, lv.sumOf { it.akbar }, lv.sumOf { it.ordinal },
            if (kab == 0) 0 else ((kab - 1) % 9) + 1, if (kab == 0) 0 else ((kab - 1) % 12) + 1)
    }
    fun kabir(text: String) = compute(text).kabir

    /** تفسیر ابجد: Naraqi's meanings of the eight words, for the groups present in the text. */
    fun tafsir(text: String): List<Pair<String, String>> {
        val groups = compute(text).letters.map { it.group }.filter { it.isNotEmpty() }.distinct()
        val nar = J.l(A["naraqi"]).map { J.m(it) }.associate { J.s(it["w"]) to J.s(it["m"]) }
        return groups.map { it to (nar[it] ?: "") }
    }

    data class BurjReading(val total: Int, val remainder: Int, val sign: Int, val signName: String, val element: String, val planet: String,
                           val text: String, val elementByFour: String, val planetBySeven: String, val number: String, val method: String)

    /** طالع با نام و نام مادر: (name + mother) mod 12, 1=حمل … 12/0=حوت. */
    fun burj(name: String, mother: String, zeroUsesNameOnly: Boolean = false): BurjReading {
        var total = kabir(name) + kabir(mother)
        var rem = total % 12
        if (rem == 0 && zeroUsesNameOnly) { total = kabir(name); rem = total % 12 }
        val sign = if (rem == 0) 11 else rem - 1
        val o = J.m(J.l(A["burj"])[sign])
        val el = J.sl(A["elements"]); val pl = J.sl(A["planets7"]); val nums = J.sl(A["numbers"])
        val e4 = total % 4; val p7 = total % 7; val r9 = if (total == 0) 9 else ((total - 1) % 9) + 1
        return BurjReading(total, rem, sign, J.s(o["sign"]), J.s(o["elem"]), J.s(o["planet"]), J.s(o["text"]),
            el[if (e4 == 0) 3 else e4 - 1], pl[if (p7 == 0) 6 else p7 - 1], nums[r9 - 1], J.s(A["burjMethod"]))
    }

    data class NameReading(val name: String, val abjad: AbjadResult, val meaning: String?, val number: String, val firstLetterElement: String)
    /** Name reading: abjad values, reduced number trait and (if known) the name's meaning. */
    fun nameReading(name: String): NameReading {
        val r = compute(name)
        val names = J.m(A["names"]); val key = name.trim().replace('ي', 'ی').replace('ك', 'ک')
        val first = r.letters.firstOrNull()?.let { base(it.letter) }
        // traditional letter natures: ا ه ط م ف ش ذ = fire; ب و ی ن ص ت ض = air?; classical cycle by abjad order: fire, earth, air, water
        val el = first?.let { listOf("آتشی", "خاکی", "بادی", "آبی")[(ORDER.indexOf(it)) % 4] } ?: ""
        return NameReading(name, r, names[key] as? String, J.sl(A["numbers"])[(r.root9 - 1).coerceAtLeast(0)], el)
    }

    data class Compatibility(val rA: Int, val rB: Int, val nineText: String, val mod5: Int, val mod5Text: String, val nineMethod: String)
    /** سازگاری دو نام: 9-based pair table (name+mother each) and the 5-based marriage method on the four names. */
    fun compatibility(nameA: String, motherA: String, nameB: String, motherB: String): Compatibility {
        fun red(n: Int) = if (n == 0) 9 else ((n - 1) % 9) + 1
        val ta = kabir(nameA) + kabir(motherA); val tb = kabir(nameB) + kabir(motherB)
        val a = red(ta); val b = red(tb)
        val key = "${minOf(a, b)}-${maxOf(a, b)}"
        val m5 = (ta + tb) % 5
        return Compatibility(a, b, J.s(J.m(A["nine"])[key]), m5, J.s(J.m(A["marriage5"])[m5.toString()]), J.s(A["nineMethod"]))
    }
}

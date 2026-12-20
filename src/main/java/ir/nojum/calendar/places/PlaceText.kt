package ir.nojum.calendar.places

import java.text.Normalizer

/**
 * Search-key normalization. MUST stay identical to tools/places/norm.py (the builder); test/places checks a golden list.
 *  faKey  : ی/ي/ى/ئ→ی, ک/ك→ک, ه/ة/ۀ→ه, ا/آ/أ/إ→ا, ؤ→و, Persian/Arabic digits→ASCII; diacritics, tatweel, hamza, ZWNJ,
 *           spaces and punctuation removed.
 *  latKey : accents stripped, lowercase, [a-z0-9] only.
 *  skelLat/skelFa : "Finglish" consonant skeleton so that "Hoseynabad", "hosein abad" and «حسین‌آباد» all give "hsnbd".
 */
object PlaceText {
    const val FA_LETTERS = "ابپتثجچحخدذرزژسشصضطظعغفقکگلمنوهی"

    private fun mapFa(c: Char): Char = when (c) {
        'ي', 'ى', 'ئ', 'ۍ', 'ې', 'ے' -> 'ی'
        'ك', 'ڪ' -> 'ک'
        'ة', 'ۀ', 'ە' -> 'ه'
        'أ', 'إ', 'ٱ', 'آ' -> 'ا'
        'ؤ' -> 'و'
        in '۰'..'۹' -> '0' + (c - '۰')
        in '٠'..'٩' -> '0' + (c - '٠')
        else -> c
    }

    private fun isDrop(c: Char): Boolean =
        c in '\u064B'..'\u065F' || c == '\u0670' || c == '\u0640' || c == '\u200C' || c == '\u200D' ||
            c == '\u200E' || c == '\u200F' || c == 'ء'

    /** normalized text with single spaces between words */
    fun faNorm(s: String): String {
        val sb = StringBuilder(s.length)
        var space = false
        for (ch0 in s) {
            val ch = mapFa(ch0)
            if (isDrop(ch)) continue
            val keep: Char? = when {
                FA_LETTERS.indexOf(ch) >= 0 || ch in 'a'..'z' || ch in '0'..'9' -> ch
                ch in 'A'..'Z' -> ch + 32
                else -> null
            }
            if (keep == null) { space = true; continue }
            if (space && sb.isNotEmpty()) sb.append(' ')
            space = false
            sb.append(keep)
        }
        return sb.toString()
    }

    fun faKey(s: String): String = faNorm(s).replace(" ", "")

    fun hasFa(s: String): Boolean = s.any { it in '\u0600'..'\u06FF' }

    private val SPECIAL = mapOf('ı' to "i", 'ø' to "o", 'ß' to "ss", 'æ' to "ae", 'œ' to "oe", 'đ' to "d", 'ł' to "l",
        'ð' to "d", 'þ' to "th", 'ħ' to "h")

    fun latWords(s: String): List<String> {
        val n = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFKD)
        val sb = StringBuilder(n.length)
        for (ch in n) {
            if (Character.getType(ch) == Character.NON_SPACING_MARK.toInt()) continue
            val sp = SPECIAL[ch]
            when {
                sp != null -> sb.append(sp)
                ch in 'a'..'z' || ch in '0'..'9' -> sb.append(ch)
                else -> sb.append(' ')
            }
        }
        return sb.split(' ').filter { it.isNotEmpty() }
    }

    fun latKey(s: String): String = latWords(s).joinToString("")

    private const val VOW = "aeiouy"

    private fun collapse(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) if (sb.isEmpty() || sb[sb.length - 1] != ch) sb.append(ch)
        return sb.toString()
    }

    private val reC = Regex("c(?!h)")
    private val reG = Regex("g(?!h)")

    fun skelLat(s: String): String {
        val sb = StringBuilder()
        for (w0 in latWords(s)) {
            var w = w0
            if (w.length > 2 && w.endsWith("h") && VOW.indexOf(w[w.length - 2]) >= 0) w = w.substring(0, w.length - 1)
            w = w.replace("x", "kh").replace("q", "gh").replace("w", "v").replace("dj", "j").replace("ph", "f")
            w = reC.replace(w, "k")
            w = reG.replace(w, "k")
            for (ch in w) if (VOW.indexOf(ch) < 0 && ch != 'v') sb.append(ch)
        }
        return collapse(sb.toString())
    }

    private fun skFa(ch: Char): String? = when (ch) {
        'ب' -> "b"; 'پ' -> "p"; 'ت' -> "t"; 'ث' -> "s"; 'ج' -> "j"; 'چ' -> "ch"; 'ح' -> "h"; 'خ' -> "kh"; 'د' -> "d"
        'ذ' -> "z"; 'ر' -> "r"; 'ز' -> "z"; 'ژ' -> "zh"; 'س' -> "s"; 'ش' -> "sh"; 'ص' -> "s"; 'ض' -> "z"; 'ط' -> "t"
        'ظ' -> "z"; 'غ' -> "gh"; 'ف' -> "f"; 'ق' -> "gh"; 'ک' -> "k"; 'گ' -> "k"; 'ل' -> "l"; 'م' -> "m"; 'ن' -> "n"
        'ه' -> "h"
        else -> null
    }

    fun skelFa(s: String): String {
        val sb = StringBuilder()
        for (w0 in faNorm(s).split(' ')) {
            if (w0.isEmpty()) continue
            val w = if (w0.length > 1 && w0.endsWith("ه")) w0.substring(0, w0.length - 1) else w0
            for (ch in w) {
                val m = skFa(ch)
                if (m != null) sb.append(m) else if (ch in '0'..'9' || ch in 'a'..'z') sb.append(ch)
            }
        }
        val t = StringBuilder()
        for (ch in sb) if (VOW.indexOf(ch) < 0 && ch != 'v') t.append(ch)
        return collapse(t.toString())
    }

    /** Persian key -> single-byte code used in the KFA blob (letters 0x80+i, ascii alnum as is). */
    fun encodeFa(key: String): ByteArray {
        val out = ByteArray(key.length)
        var n = 0
        for (ch in key) {
            val i = FA_LETTERS.indexOf(ch)
            if (i >= 0) out[n++] = (0x80 + i).toByte()
            else if (ch in 'a'..'z' || ch in '0'..'9') out[n++] = ch.code.toByte()
        }
        return out.copyOf(n)
    }

    fun ascii(s: String): ByteArray = ByteArray(s.length) { s[it].code.toByte() }
}

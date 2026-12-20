// Reference implementation of the Nojum v12 search-key normalization (must match tools/nj_norm.py).
// Pure Kotlin/JVM; no Android dependency. Package name is a suggestion for the integrator.
package ir.nojum.calendar.places

import java.text.Normalizer
import java.util.Locale

object NjNorm {
    private val MAP: Map<Int, String> = mapOf(
        0x064A to "\u06CC", 0x0649 to "\u06CC", 0x0643 to "\u06A9", 0x0629 to "\u0647", 0x06D5 to "\u0647",
        0x06C1 to "\u0647", 0x0671 to "\u0627",
        0x00DF to "ss", 0x00E6 to "ae", 0x0153 to "oe", 0x00F8 to "o", 0x0142 to "l",
        0x0111 to "d", 0x00F0 to "d", 0x00FE to "th", 0x0131 to "i", 0x0127 to "h",
    )

    /** NFKD -> lowercase(ROOT) -> drop marks/tatweel/hamza -> map -> digits -> non-alnum to space -> collapse. */
    fun norm(input: String?): String {
        if (input.isNullOrEmpty()) return ""
        val s = Normalizer.normalize(input, Normalizer.Form.NFKD).lowercase(Locale.ROOT)
        val sb = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val cp = s.codePointAt(i); i += Character.charCount(cp)
            val t = Character.getType(cp)
            if (t == Character.NON_SPACING_MARK.toInt() || t == Character.COMBINING_SPACING_MARK.toInt() ||
                t == Character.ENCLOSING_MARK.toInt() || cp == 0x0640 || cp == 0x0621) continue
            val m = MAP[cp]
            if (m != null) { sb.append(m); continue }
            if (cp in 0x06F0..0x06F9) { sb.append(('0'.code + cp - 0x06F0).toChar()); continue }
            if (cp in 0x0660..0x0669) { sb.append(('0'.code + cp - 0x0660).toChar()); continue }
            if (Character.isLetter(cp) || t == Character.DECIMAL_DIGIT_NUMBER.toInt() ||
                t == Character.LETTER_NUMBER.toInt() || t == Character.OTHER_NUMBER.toInt()) sb.appendCodePoint(cp)
            else sb.append(' ')
        }
        // collapse whitespace runs and trim (Python: ' '.join(s.split()))
        return sb.toString().trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")
    }

    /** Upper bound for a prefix range query: key >= p AND key < p + U+10FFFF (SQLite compares UTF-8 bytes). */
    fun prefixHigh(p: String): String = p + "\uDBFF\uDFFF"
}

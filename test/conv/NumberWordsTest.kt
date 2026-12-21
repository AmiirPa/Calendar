package convtest.words

import ir.nojum.calendar.conv.NumberWords
import java.math.BigDecimal

/** review 5-H3 regression: fromWords(toWords(x)) round-trips integers 0..200 000 and 6 003 decimals (k·7919 mod 1e5 × 10⁻¹..10⁻³),
 *  the review's examples parse right, invalid sequences are rejected. Run: test/conv/number_words.sh */
fun main() {
    var fail = 0
    fun eq(name: String, a: Any?, b: Any?) { val ok = (a is BigDecimal && b is BigDecimal && a.compareTo(b) == 0) || a == b; if (!ok) { fail++; println("FAIL $name: $a (want $b)") } }
    eq("صد و بیست و پنج و سه دهم", NumberWords.fromWords("صد و بیست و پنج و سه دهم"), BigDecimal("125.3"))
    eq("هفتاد و نه و نوزده صدم", NumberWords.fromWords("هفتاد و نه و نوزده صدم"), BigDecimal("79.19"))
    eq("بیست و پنج صدم", NumberWords.fromWords("بیست و پنج صدم"), BigDecimal("0.25"))
    eq("سه و بیست و پنج صدم", NumberWords.fromWords("سه و بیست و پنج صدم"), BigDecimal("3.25"))
    eq("ده هزارم", NumberWords.fromWords("ده هزارم"), BigDecimal("0.0001"))
    eq("دو میلیون و پانصد هزار", NumberWords.fromWords("دو میلیون و پانصد هزار"), BigDecimal("2500000"))
    eq("دو و نیم میلیون", NumberWords.fromWords("دو و نیم میلیون"), BigDecimal("2500000"))
    for (bad in listOf("پنج سه", "بیست سی", "صد صد")) eq("reject $bad", NumberWords.fromWords(bad), null)
    var bi = 0; for (n in 0..200_000) { val w = NumberWords.toWords(n.toLong()); if (NumberWords.fromWords(w)?.compareTo(BigDecimal(n)) != 0) { bi++; if (bi < 5) println("INT FAIL $n «$w» → ${NumberWords.fromWords(w)}") } }
    var bd = 0; var nd = 0
    for (k in 1..2001) { val base = (k.toLong() * 7919) % 100_000; for (sc in 1..3) { val x = BigDecimal.valueOf(base, sc).stripTrailingZeros(); if (x.scale() <= 0) continue; nd++
        val w = NumberWords.toWords(x); val back = NumberWords.fromWords(w); if (back?.compareTo(x) != 0) { bd++; if (bd < 8) println("DEC FAIL $x «$w» → $back") } } }
    println("integers 0..200000: ${200_001 - bi} ok, $bi fail; decimals: ${nd - bd}/$nd ok")
    fail += bi + bd
    println(if (fail == 0) "NUMBER WORDS: PASS" else "NUMBER WORDS: $fail FAIL"); if (fail != 0) System.exit(1)
}

package ir.nojum.calendar.ikh

/**
 * Birth chart input from module A. Longitudes: tropical ecliptic degrees.
 * @param cusps optional 12 house cusps (Placidus etc.; cusps[0] = Ascendant). If null and [asc] is given,
 *              whole-sign houses are used; if [asc] is null, solar houses (Sun's sign = house 1) are used.
 */
data class NatalChart(
    val bodies: Map<Body, Double>,
    val asc: Double? = null, val mc: Double? = null,
    val cusps: List<Double>? = null,
    val retrograde: Set<Body> = emptySet(),
) {
    val houseSystem: String get() = when { cusps != null -> "cusps"; asc != null -> "whole-sign"; else -> "solar" }
    /** 1..12 */
    fun houseOf(lon: Double): Int {
        val c = cusps
        if (c != null && c.size == 12) {
            for (h in 0 until 12) {
                val a = Zodiac.norm(c[h]); val b = Zodiac.norm(c[(h + 1) % 12])
                val x = Zodiac.norm(lon)
                val inside = if (a <= b) x >= a && x < b else x >= a || x < b
                if (inside) return h + 1
            }
        }
        val first = Zodiac.sign(asc ?: bodies[Body.SUN] ?: 0.0)
        return ((Zodiac.sign(lon) - first + 12) % 12) + 1
    }
    /** Sign on the cusp of house h (1..12). */
    fun houseSign(h: Int): Int {
        val c = cusps
        if (c != null && c.size == 12) return Zodiac.sign(c[h - 1])
        val first = Zodiac.sign(asc ?: bodies[Body.SUN] ?: 0.0)
        return (first + h - 1) % 12
    }
    fun mcSign(): Int = mc?.let { Zodiac.sign(it) } ?: houseSign(10)
}

/**
 * v12.2: only the computed chart and Ptolemy's domicile/exaltation table (Tetrabiblos I.17, I.19) remain.
 * The interpretation texts (natal.json: sign/house/aspect readings, forecasts, synastry «هماهنگی» score) had no
 * book/volume/page source and were removed with their asset (2026-12-20).
 */
object Natal {
    private val DOMICILE = mapOf(Body.SUN to listOf(4), Body.MOON to listOf(3), Body.MERCURY to listOf(2, 5), Body.VENUS to listOf(1, 6),
        Body.MARS to listOf(0, 7), Body.JUPITER to listOf(8, 11), Body.SATURN to listOf(9, 10))
    private val EXALT = mapOf(Body.SUN to 0, Body.MOON to 1, Body.MERCURY to 5, Body.VENUS to 11, Body.MARS to 9, Body.JUPITER to 3, Body.SATURN to 6)

    /** Essential dignity in Persian or null: خانه، شرف، وبال، هبوط (Tetrabiblos I.17 p.78, I.19 p.88). */
    fun dignity(b: Body, sign: Int): String? = listOfNotNull(
        // review 5-L11: every applicable label (Mercury in Virgo is domicile AND exaltation, in Pisces detriment AND fall)
        if (DOMICILE[b]?.contains(sign) == true) "در خانهٔ خود" else null,
        if (EXALT[b] == sign) "در شرف" else null,
        if (DOMICILE[b]?.any { (it + 6) % 12 == sign } == true) "در وبال" else null,
        if (EXALT[b]?.let { (it + 6) % 12 == sign } == true) "در هبوط" else null,
    ).takeIf { it.isNotEmpty() }?.joinToString(" و ")
}

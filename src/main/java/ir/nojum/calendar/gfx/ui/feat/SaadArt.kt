package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.ikh.Body
import ir.nojum.calendar.ikh.Quality

/** v12.2: what is left of the old sa'd/nahs page art — planet colours only. Verdict colours were removed (no sourced colour scale). */
object SaadArt {
    val PC = mapOf(Body.SATURN to 0xFF9C8CFF.toInt(), Body.JUPITER to 0xFF5CF29A.toInt(), Body.MARS to 0xFFFF5C6E.toInt(), Body.SUN to 0xFFFFC24A.toInt(),
        Body.VENUS to 0xFFFF8AD8.toInt(), Body.MERCURY to 0xFF6FD6FF.toInt(), Body.MOON to 0xFFE6E1F5.toInt())
    @Suppress("UNUSED_PARAMETER") fun qc(q: Quality?): Int = Theme.accent
}

/** v12.2: mansion names only (from astro Lunar.MANSIONS). The old MoonIkh rulings/qualities had no page-level source and were removed. */
object MoonIkh {
    class M(val index: Int, val nameFa: String, val nameAr: String) { val quality = Quality.VASAT }
    fun mansion(i: Int): M { val m = ir.nojum.calendar.astro.Lunar.MANSIONS[(i - 1).coerceIn(0, 27)]; return M(i, m.fa, m.ar) }
}

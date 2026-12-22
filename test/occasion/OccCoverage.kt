import ir.nojum.calendar.gfx.ui.occasion.*
import ir.nojum.calendar.cal.*
/** v13.1.2: occasion-scene coverage of a Jalali year (scene id#variant → days). Run: test/occasion/coverage.sh [year] */
fun main(args: Array<String>) { val Y = args.getOrNull(0)?.toIntOrNull() ?: 1405
    val a = Jalali.nowruzJdn(Y); val b = Jalali.nowruzJdn(Y + 1); val c = HashMap<String, Int>(); var occ = 0; val ctx = DayCtx()
    for (j in a until b) { val o = OccMap.occasionOf(j, ctx); val k = o.name + (if (ctx.variant != 0) "#${ctx.variant}" else ""); c[k] = (c[k] ?: 0) + 1 }
    val days = b - a; println("$Y: $days days, occasion scenes on ${days - (c["DAILY"] ?: 0)}"); c.entries.sortedByDescending { it.value }.forEach { println("  ${it.key}\t${it.value}") }
}

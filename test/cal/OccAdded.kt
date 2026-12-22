import ir.nojum.calendar.cal.*

/** v13.1.2 occasion gate: supplementary rows load, each has body + reference + source page, no same-date duplicate of an
 *  existing title (normalized), ids unique, and they surface through Events.forJdn on their Gregorian date. */
fun norm(s: String) = s.replace('\u200c', ' ').replace('ي', 'ی').replace('ك', 'ک').replace('ۀ', 'ه').replace(Regex("[«»()،,.:\\-–]"), " ").replace(Regex("\\s+"), " ").trim()
fun main() {
    var fail = 0; fun ck(n: String, ok: Boolean) { if (!ok) { fail++; println("FAIL $n") } }
    val added = Events.loadAdded(); val all = Events.load()
    println("added rows: ${added.size}; events total: ${all.size}")
    ck("136 added rows", added.size == 136)
    ck("unique ids", all.map { it.id }.toSet().size == all.size)
    for (e in added) {
        ck("source ${e.id}", e.sources.size == 1 && e.sources[0].startsWith("https://www.un.org/"))
        ck("note ${e.id}", e.note?.startsWith("تکمیلی · ") == true && e.note!!.count { it == '·' } == 2)
        ck("not holiday ${e.id}", !e.holiday)
        ck("supplementary tag ${e.id}", "supplementary" in e.tags)
        val same = all.filter { it.id != e.id && it.calendar == EventCalendar.GREGORIAN && it.month == e.month && it.day == e.day && norm(it.title) == norm(e.title) }
        ck("no duplicate ${e.id} ${e.title}", same.isEmpty())
        val jdn = CalMath.gregorianToJdn(2027, e.month, e.day)
        ck("forJdn ${e.id}", Events.forJdn(jdn).any { it.def.id == e.id })
    }
    val off = Events.forJdn(CalMath.gregorianToJdn(2027, 1, 26)).map { it.title }
    println("2027-01-26: $off")
    println(if (fail == 0) "OCC ADDED GATE: PASS" else "OCC ADDED GATE: FAIL ($fail)"); if (fail != 0) System.exit(1)
}

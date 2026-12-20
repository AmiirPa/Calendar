package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.Jalali

/** Countdowns, birthdays and notes kept in the settings store (shared by the pages and the alarm layer). */
object Personal {
    /** kind: 0 countdown to a date, 1 yearly birthday/anniversary (Jalali day), 2 service/period with start and end. */
    class Item(val id: Long, val title: String, val kind: Int, val startJdn: Int, val targetJdn: Int, val color: Int, val remind: Boolean)
    class Note(val id: Long, val pinned: Boolean, val color: Int, val time: Long, val title: String, val body: String)

    private fun esc(s: String) = s.replace("\n", "\u0001").replace("|", "\u0002")
    private fun unesc(s: String) = s.replace("\u0001", "\n").replace("\u0002", "|")

    fun items(kv: KV): List<Item> = kv.str("cd.items", "").split('\n').filter { it.isNotBlank() }.mapNotNull { l ->
        val f = l.split('|'); try { Item(f[0].toLong(), unesc(f[1]), f[2].toInt(), f[3].toInt(), f[4].toInt(), f[5].toInt(), f.getOrNull(6) != "0") } catch (_: Exception) { null } }
    fun saveItems(kv: KV, l: List<Item>) = kv.put("cd.items", l.joinToString("\n") { "${it.id}|${esc(it.title)}|${it.kind}|${it.startJdn}|${it.targetJdn}|${it.color}|${if (it.remind) 1 else 0}" })
    fun notes(kv: KV): List<Note> = kv.str("notes.items", "").split('\n').filter { it.isNotBlank() }.mapNotNull { l ->
        val f = l.split('|'); try { Note(f[0].toLong(), f[1] == "1", f[2].toInt(), f[3].toLong(), unesc(f[4]), unesc(f[5])) } catch (_: Exception) { null } }
    fun saveNotes(kv: KV, l: List<Note>) = kv.put("notes.items", l.joinToString("\n") { "${it.id}|${if (it.pinned) 1 else 0}|${it.color}|${it.time}|${esc(it.title)}|${esc(it.body)}" })

    /** Next occurrence (jdn ≥ today) of a yearly Jalali date; Esfand 30 falls back to 29 in common years. */
    fun nextYearly(birthJdn: Int, today: Int): Int {
        val b = Jalali.fromJdn(birthJdn); var y = Jalali.fromJdn(today).year
        while (true) { val d = if (b.month == 12 && b.day == 30 && !Jalali.isLeap(y)) 29 else b.day; val j = Jalali.toJdn(y, b.month, d); if (j >= today) return j; y++ }
    }
    /** Days until the item's next relevant date (0 = today). */
    fun daysLeft(i: Item, today: Int) = (if (i.kind == 1) nextYearly(i.targetJdn, today) else i.targetJdn) - today
    fun age(i: Item, today: Int): Int = Jalali.fromJdn(nextYearly(i.targetJdn, today)).year - Jalali.fromJdn(i.targetJdn).year
    fun weekday(jdn: Int) = CalMath.weekdaySat0(jdn)
}

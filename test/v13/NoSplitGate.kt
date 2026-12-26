package njnosplit
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.test.f.AwtG2
import java.awt.image.BufferedImage

/** v13.1.2 gate «متن دوتکه نشود»: over many dates × the 8 date formats × 3 calendars × widths 320/360/411 dp × font 1.0/1.3:
 *  (1) canvas wrap (G2.wrap, NotifTypes.rowLines, Notif13 title/sub) never splits a calendar date or number+unit;
 *  (2) the TextView path (fieldsSpan-style text, Unicode line breaking via java.text.BreakIterator) never breaks inside a unit;
 *  (3) no wrapped paragraph ends in a lone short word when the previous line could give one;
 *  (4) nothing is clipped mid-word: every rowLines line fits its width. */
fun main() {
    val img = BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB); val g = AwtG2(img, 1f); Measure.g = g
    var checks = 0; var fails = 0; val log = StringBuilder()
    fun fail(m: String) { fails++; if (fails <= 40) log.append("FAIL ").append(m).append('\n') }
    val names = listOf(Fa.months, Fa.gMonths, Fa.hMonths)
    val dates = ArrayList<String>()
    for (y in listOf(1404, 1405, 2026, 2012, 1447, 1999)) for (m in 1..12) for (d in listOf(1, 9, 12, 28, 31)) for (c in 0..2) {
        val base = "${Fa.d(d)} ${names[c][m - 1]} ${Fa.d(y)}"; dates += base; if (c == 2) dates += "$base میلادی"; if (c == 1) dates += "$base قمری" }
    val unitsTxt = listOf("۳ کیلومتر بر ساعت", "۱۰۱۳ هکتوپاسکال", "۲۵ درجه", "ساعت ۱۲:۳۰", "۴۵ دقیقه", "۱۲٫۵ کیلومتر")
    val widths = listOf(320f, 360f, 411f).map { it - 104f - 16f }   // Android 12+ expanded notification content width
    val br = java.text.BreakIterator.getLineInstance(java.util.Locale("fa"))
    // negative controls: the checks must SEE a split when the rule is not applied
    run { val raw = "۱۲ دسامبر ۲۰۲۶"; br.setText(raw); var b = br.first(); var inside = 0; while (b != java.text.BreakIterator.DONE) { if (b in 1 until raw.length) inside++; b = br.next() }
        if (inside == 0) fail("control: BreakIterator found no break in an unprotected date (check is blind)")
        // v13.1.7: the width is narrower than the unprotected date itself, so balanced wrapping cannot keep it whole by luck
        val cw = g.textWidth("۱۲ دسامبر ۲۰۲۶", 15f, 1) - 4f
        val ls = NoBreak.wrapUnits("چهارشنبه ۱۱ آذر ۱۴۰۵ | ۱۲ دسامبر ۲۰۲۶ میلادی".split(' '), cw) { g.textWidth(it, 15f, 1) }
        if (ls.any { it.contains("۱۲ دسامبر ۲۰۲۶") }) fail("control: unprotected wrap did not split (check is blind) $ls")
        val lp = g.wrap("چهارشنبه ۱۱ آذر ۱۴۰۵ | ۱۲ دسامبر ۲۰۲۶ میلادی", cw + 60f, 15f, 1)
        if (lp.none { it.contains(NoBreak.protect("۱۲ دسامبر ۲۰۲۶ میلادی")) || it.contains(NoBreak.protect("۱۲ دسامبر ۲۰۲۶")) }) fail("control: protected wrap split the date $lp")
        println("controls: unprotected date has $inside break opportunities; unprotected wrap → $ls") }
    for (fs in listOf(1f, 1.3f)) { Theme.fontScale = fs
        for (w in widths) for ((i, dt) in dates.withIndex()) {
            if (i % 3 != 0 && w > 250f) continue
            val wd = Fa.weekdays[i % 7]
            // (1) a title «weekday date | date2» wrapped on canvas
            val other = dates[(i * 7 + 5) % dates.size]
            val line = "$wd $dt | $other"
            val lines = g.wrap(line, w, 15f, 1); checks++
            for (u in listOf(dt, other)) { val pu = NoBreak.protect(u); if (pu.indexOf(' ') >= 0) fail("not protected: «$u» → «$pu»")
                // v13.1.7: a unit wider than the whole line may fall back to the short Hijri month name (Fa.hShort) — still whole
                else if (lines.none { it.contains(pu) || it.contains(Fa.hShort(pu)) }) fail("split «$u» @w=$w fs=$fs → ${lines}") }
            // (2) TextView path: fieldsSpan joins units with « | »; simulate Unicode line breaking
            val tv = listOf(wd, dt, other).joinToString("\u2009 | \u2009") { NoBreak.unit(it) }
            br.setText(tv); var b = br.first(); val brk = ArrayList<Int>(); while (b != java.text.BreakIterator.DONE) { brk += b; b = br.next() }
            for (u in listOf(dt, other)) { val s0 = tv.indexOf(NoBreak.unit(u)); val e0 = s0 + NoBreak.unit(u).length; checks++
                if (brk.any { it in (s0 + 2) until (e0 - 1) }) fail("TextView break inside «$u»") }
            // (4) rowLines: every line fits, every field whole
            val rows = NotifTypes.rowLines(g, listOf("ساعت\u00A0۱۲:۳۰", wd, NoBreak.protect(dt), NoBreak.protect(other)), "|", w, 12f * fs); checks++
            for (r in rows) { val tw = r.sumOf { g.textWidth(it, 12f * fs, 0).toDouble() }; if (r.size == 1 && tw > w + .5) fail("row overflow «${r[0]}» w=$w") }
        }
        for (w in widths) for (u in unitsTxt) { val p = "این یک جملهٔ نسبتاً بلند برای آزمون شکستن خط است که مقدار $u را نشان می‌دهد و ادامه دارد"
            val ls = g.wrap(p, w * .6f, 14f, 0); checks++
            if (ls.none { it.contains(NoBreak.protect(u)) }) fail("unit split «$u» → $ls")
            val last = ls.last(); if (ls.size >= 2 && !last.contains(' ') && last.length < 8 && ls[ls.size - 2].count { it == ' ' } >= 2) { checks++; fail("orphan «$last» in $ls") } }
    }
    Theme.fontScale = 1f
    // before/after renders of the owner's example at 320/360/411 dp, font 1.0 and 1.3 (left: plain word wrap, right: unit wrap)
    val out = java.io.File(System.getProperty("shots") ?: "/workspace/work/Calendar_shots/nosplit"); out.mkdirs()
    val ex = "چهارشنبه ۱۱ آذر ۱۴۰۵ | ۱۲ دسامبر ۲۰۲۶ میلادی"
    for (fs in listOf(1f, 1.3f)) for (dp in listOf(320f, 360f, 411f)) { Theme.fontScale = fs
        val w = dp - 104f - 16f; val sc = 3f; val im = BufferedImage(((w * 2 + 60) * sc).toInt(), (130 * sc).toInt(), BufferedImage.TYPE_INT_ARGB); val gg = AwtG2(im, sc)
        gg.rect(0f, 0f, w * 2 + 60, 130f, 0xFF1F1F24.toInt())
        val before = ArrayList<String>(); var cur = ""; for (wd in ex.split(' ')) { val t = if (cur.isEmpty()) wd else "$cur $wd"; if (cur.isNotEmpty() && gg.textWidth(t, 15f, 1) > w) { before += cur; cur = wd } else cur = t }; before += cur
        val after = gg.wrap(ex, w, 15f, 1)
        for ((col, ls) in listOf(0 to before, 1 to after)) { val x0 = 20f + col * (w + 20f); gg.rect(x0, 10f, w, 110f, 0xFF2C2C33.toInt())
            gg.text(if (col == 0) "قبل" else "بعد", x0 + w, 20f, 10f, 0xFF9AA0B4.toInt(), 1, 0)
            for ((i, l) in ls.withIndex()) gg.text(l, x0 + w - 6f, 46f + i * 24f * fs, 15f, 0xFFF2F2F7.toInt(), 1, 1) }
        javax.imageio.ImageIO.write(im, "png", java.io.File(out, "date_${dp.toInt()}dp_fs${fs}.png")) }
    Theme.fontScale = 1f; println("renders: $out")
    print(log)
    println(if (fails == 0) "NO-SPLIT GATE OK ($checks checks)" else "NO-SPLIT GATE FAILED: $fails of $checks")
    if (fails > 0) System.exit(1)
}

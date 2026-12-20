package ir.nojum.calendar.test.v12

import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.data.*
import ir.nojum.calendar.test.f.AwtG2
import java.awt.image.BufferedImage

/**
 * #103 gate (JVM half): renders every G2-painted notification view offscreen (date collapsed + expanded for every layout, the
 * collapsed alert of every NotifTypes type) through a recording G2 and asserts
 *  - font 0 («فونت برنامه», default) → every text is drawn with the app-font weights 0/1/2 (FontManager faces), never the fixed
 *    Vazirmatn 12/13 used by 12.0.14; font 1 → Scheherazade (11/14); font 2 → phone font (15/16)
 *  - Persian digits on → no ASCII digit in any drawn string.
 * Fixture values are typed in for the test only (Notif13Test.today()).
 */
object NotifFontGate {
    class Rec(val d: G2) : G2 by d {
        val calls = ArrayList<Pair<String, Int>>()
        override fun text(s: String, x: Float, y: Float, size: Float, color: Int, align: Int, weight: Int) { if (s.isNotEmpty()) calls += s to weight; d.text(s, x, y, size, color, align, weight) }
    }
    @JvmStatic fun main(a: Array<String>) {
        Fa.persian = true; Terms.on = true; Notif13.zone = Notif13Test.z
        var fail = 0; var checks = 0
        fun ok(c: Boolean, msg: String) { checks++; if (!c) { fail++; println("FAIL $msg") } }
        val allowed = mapOf(0 to setOf(0, 1, 2), 1 to setOf(11, 14), 2 to setOf(15, 16))
        val ascii = Regex("[0-9]")
        for (font in 0..2) for (layout in 0..2) for (exp in listOf(false, true)) {
            val kv = MemKV(); kv.put("n12.font", font); kv.put("nt.layout", layout)
            val c = Notif13.cfg(kv); val m = Notif13.build(kv, Notif13Test.today(), Notif13Test.prayers, Notif13Test.now, "۳ روز تا تولد")
            val p = Notif13.pal(c, false, 0xFF5B5BD6.toInt())
            val g = Rec(AwtG2(BufferedImage(720, 600, BufferedImage.TYPE_INT_ARGB), 2f))
            if (exp) Notif13.paintExpanded(g, 340f, c, m, p) else Notif13.paintCollapsed(g, 300f, c, m, p)
            val tag = "date font=$font layout=$layout ${if (exp) "expanded" else "collapsed"}"
            ok(g.calls.isNotEmpty(), "$tag drew no text")
            for ((s, w) in g.calls) { ok(w in allowed[font]!!, "$tag «$s» weight $w not in selected font ${allowed[font]}"); ok(!ascii.containsMatchIn(s), "$tag «$s» has ASCII digits") }
        }
        for (ty in NotifTypes.TYPES) for (font in listOf(-1, 0, 1, 2)) {
            val kv = MemKV(); if (font >= 0) kv.put("nt.${ty.id}.font", font)
            val f = NotifTypes.font(kv, ty.id)
            val g = Rec(AwtG2(BufferedImage(720, 120, BufferedImage.TYPE_INT_ARGB), 2f))
            Notif13.paintAlertCollapsed(g, 300f, "ساعت تیر · خنثی  •  06:00", "از 06:00 تا 07:12 · 2 آذر 1405", f, 1f, 0, -1, -1, ty.accent)
            val tag = "alert ${ty.id} font=${if (font < 0) "default($f)" else font} collapsed"
            ok(g.calls.isNotEmpty(), "$tag drew no text")
            for ((s, w) in g.calls) { ok(w in allowed[f]!!, "$tag «$s» weight $w not in selected font ${allowed[f]}"); ok(!ascii.containsMatchIn(s), "$tag «$s» has ASCII digits") }
        }
        // ---- #107: alignment — rendered text bbox follows the setting (right / centre / left) for the date notification and every alert type
        fun bbox(img: BufferedImage): IntArray? { var x0 = img.width; var x1 = -1
            for (y in 0 until img.height) for (x in 0 until img.width) if ((img.getRGB(x, y) ushr 24) > 60) { if (x < x0) x0 = x; if (x > x1) x1 = x }
            return if (x1 < 0) null else intArrayOf(x0, x1) }
        fun alignOk(bb: IntArray?, W: Int, al: Int): Boolean { if (bb == null) return false; val tol = W * 0.06
            return when (al) { 1 -> kotlin.math.abs((bb[0] + bb[1]) / 2.0 - W / 2.0) < tol; 2 -> bb[0] < tol; else -> bb[1] > W - tol } }
        val AL = listOf("right", "centre", "left")
        for (al in 0..2) {
            val kv = MemKV(); kv.put("nt.layout", 0); kv.put("n12.align", al)
            val c = Notif13.cfg(kv); val m = Notif13.build(kv, Notif13Test.today(), Notif13Test.prayers, Notif13Test.now, "")
            ok(c.align == al, "date cfg ignores n12.align=$al (got ${c.align})")
            val img = BufferedImage(600, 100, BufferedImage.TYPE_INT_ARGB)
            Notif13.paintCollapsed(AwtG2(img, 2f), 300f, c, m, Notif13.pal(c, true, 0xFF5B5BD6.toInt()))
            val bb = bbox(img); ok(alignOk(bb, 600, al), "date collapsed align=${AL[al]} bbox=${bb?.toList()} (W=600)")
            for (ty in NotifTypes.TYPES) {
                val kt = MemKV(); kt.put("nt.${ty.id}.align", al)
                val a2 = NotifTypes.align(kt, ty.id); ok(a2 == al, "alert ${ty.id}: align setting $al read as $a2")
                val im = BufferedImage(600, 88, BufferedImage.TYPE_INT_ARGB)
                Notif13.paintAlertCollapsed(AwtG2(im, 2f), 300f, "ساعت کیوان · نحس", "از ۶:۰۰", NotifTypes.font(kt, ty.id), 1f, a2, -1, -1, ty.accent, Notif13.verdictQ("نحس"))
                val b2 = bbox(im); ok(alignOk(b2, 600, al), "alert ${ty.id} collapsed align=${AL[al]} bbox=${b2?.toList()}")
            }
        }
        // ---- #106: verdict colour on rendered pixels (alert title clause + solid date pills), dark and light shade
        fun count(img: BufferedImage, pred: (Int, Int, Int) -> Boolean): Int { var n = 0
            for (y in 0 until img.height) for (x in 0 until img.width) { val v = img.getRGB(x, y); if ((v ushr 24) > 200 && pred((v shr 16) and 255, (v shr 8) and 255, v and 255)) n++ }; return n }
        val red = { r: Int, g: Int, b: Int -> r > 170 && r - g > 90 && r - b > 80 }
        val green = { r: Int, g: Int, b: Int -> g > 110 && g - r > 50 && g - b > 20 }
        val amber = { r: Int, g: Int, b: Int -> r > 140 && g > 80 && r - b > 100 && r >= g }
        for (dark in listOf(true, false)) for ((ttl, pr) in listOf("ساعت کیوان · نحس (بدیمن) بزرگ" to red, "ساعت مشتری · سعد بزرگ" to green, "ساعت تیر · خنثی" to amber)) {
            val fg = if (dark) 0xFFEDEBF5.toInt() else 0xFF1C1B22.toInt()
            val im = BufferedImage(600, 88, BufferedImage.TYPE_INT_ARGB)
            Notif13.paintAlertCollapsed(AwtG2(im, 2f), 300f, ttl, "", 0, 1f, 0, fg, fg, 0xFF5B5BD6.toInt(), Notif13.verdictQ(ttl))
            ok(count(im, pr) > 40, "alert title «$ttl» verdict clause not in verdict colour (${if (dark) "dark" else "light"} shade): ${count(im, pr)} px")
            ok(Notif13.vSolid(Notif13.verdictQ(ttl)) != 0xFF5B5BD6.toInt(), "accent bar of «$ttl» is not the verdict colour")
        }
        run { val kv = MemKV(); kv.put("nt.layout", 0); val c = Notif13.cfg(kv)
            val m0 = Notif13.build(kv, Notif13Test.today(), Notif13Test.prayers, Notif13Test.now, "")
            val m = Notif13.Model(m0.day, m0.title, m0.sub, m0.holiday, listOf(Notif13.Verdict("امروز", "نحس", -1), Notif13.Verdict("ساعت کیوان", "نحس بزرگ", -1)), m0.prayers, m0.next, m0.nextLine, m0.nextMs, m0.lines, m0.moon)
            for (dark in listOf(true, false)) { val im = BufferedImage(720, 600, BufferedImage.TYPE_INT_ARGB)
                Notif13.paintExpanded(AwtG2(im, 2f), 340f, c, m, Notif13.pal(c, dark, 0xFF5B5BD6.toInt()))
                ok(count(im, red) > 600, "date pills «نحس» are not solid red (${if (dark) "dark" else "light"}): ${count(im, red)} px") } }
        // ---- #109: default style = phone default: no custom background, not colorized, no background fill in the drawn body; old default migrated
        run { val kv = MemKV(); val c = Notif13.cfg(kv)
            ok(c.bg == 0 && Notif13.BG_NAMES[0] == "پیش‌فرض گوشی", "default notification background is not «پیش‌فرض گوشی» (bg=${c.bg})")
            ok(!Notif13.spec(kv, Notif13Test.now).colorized, "default date notification is colorized (custom background)")
            val old = MemKV(); old.put("nt.bg", 1); ok(Notif13.cfg(old).bg == 0, "old default «نیلی شب» not migrated to «پیش‌فرض گوشی»")
            val nv = MemKV(); nv.put("nt.bg.m109", true); nv.put("nt.bg", 2); ok(Notif13.cfg(nv).bg == 2, "a chosen navy background is not kept")
            val m = Notif13.build(kv, Notif13Test.today(), Notif13Test.prayers, Notif13Test.now, "")
            for (dark in listOf(true, false)) for (exp in listOf(false, true)) { val im = BufferedImage(680, if (exp) 560 else 100, BufferedImage.TYPE_INT_ARGB)
                val p = Notif13.pal(c, dark, 0xFF5B5BD6.toInt()); if (exp) Notif13.paintExpanded(AwtG2(im, 2f), 340f, c, m, p) else Notif13.paintCollapsed(AwtG2(im, 2f), 340f, c, m, p)
                var opaque = 0; for (y in 0 until im.height) for (x in 0 until im.width) if ((im.getRGB(x, y) ushr 24) > 0) opaque++
                ok(opaque < im.width * im.height * 0.5, "default style fills a background (${if (exp) "expanded" else "collapsed"} dark=$dark): ${opaque * 100 / (im.width * im.height)}% opaque")
                val shade = if (dark) 0xFF2A2A30.toInt() else 0xFFF7F6FB.toInt()
                for (q in listOf(-1, 0, 1)) ok(C.contrast(p.let { if (q == 1) it.good else if (q == -1) it.bad else it.neutral }, shade) >= 4.4, "verdict q=$q unreadable on ${if (dark) "dark" else "light"} shade") } }
        // ---- v12.0.17 #111: every rendered line's horizontal centre vs the card centre (±2dp) for each layout × alignment, collapsed + expanded
        class LRec(val d: G2) : G2 by d {
            val ls = ArrayList<Triple<String, Float, Float>>()   // text, left, right (dp)
            override fun text(s: String, x: Float, y: Float, size: Float, color: Int, align: Int, weight: Int) {
                if (s.isNotEmpty()) { val tw = d.textWidth(s, size, weight); val l = when (align) { 0 -> x - tw / 2; -1 -> x; else -> x - tw }; ls += Triple(s, l, l + tw) }
                d.text(s, x, y, size, color, align, weight) }
        }
        for (layout in 0..2) for (al in 0..2) for (exp in listOf(false, true)) {
            val kv = MemKV(); kv.put("nt.layout", layout); kv.put("n12.align", al)
            val c = Notif13.cfg(kv); val m = Notif13.build(kv, Notif13Test.today(), Notif13Test.prayers, Notif13Test.now, "۳ روز تا تولد")
            val W = 340f; val g = LRec(AwtG2(BufferedImage(720, 600, BufferedImage.TYPE_INT_ARGB), 2f))
            if (exp) Notif13.paintExpanded(g, W, c, m, Notif13.pal(c, false, 0xFF5B5BD6.toInt())) else Notif13.paintCollapsed(g, W, c, m, Notif13.pal(c, false, 0xFF5B5BD6.toInt()))
            val skip = HashSet<String>(); m.prayers.forEach { skip += Fa.norm(it.label); skip += Fa.norm(it.time); skip += it.label; skip += it.time }
            val numW = if (layout == 1) (if (exp) 54f * minOf(c.k, 1.15f) else 40f) + 10f else 0f
            for ((s, l, r) in g.ls) {
                if (s == m.day || s == Fa.norm(m.day) || s in skip || (exp && m.verdicts.any { s.startsWith(Fa.norm(it.label)) || s.startsWith(it.label) })) continue   // big number, prayer cells, verdict pills are not text lines
                val tag = "#111 layout=$layout ${AL[al]} ${if (exp) "expanded" else "collapsed"} «${s.take(24)}» [${"%.1f".format(l)}..${"%.1f".format(r)}]"
                when (al) { 1 -> ok(kotlin.math.abs((l + r) / 2 - W / 2) <= 2f, "$tag centre ${"%.1f".format((l + r) / 2)} vs ${W / 2}")
                    2 -> ok(l >= -2f && l <= 2f, "$tag not left-aligned"); else -> ok(r <= W + 2f && r >= W - numW - 2f, "$tag not right-aligned") }
            }
        }
        for (ty in NotifTypes.TYPES) { val g = LRec(AwtG2(BufferedImage(720, 120, BufferedImage.TYPE_INT_ARGB), 2f))
            Notif13.paintAlertCollapsed(g, 300f, "ساعت تیر · خنثی  •  06:00", "از 06:00 تا 07:12 · 2 آذر 1405", 0, 1f, 1, -1, -1, ty.accent)
            for ((s, l, r) in g.ls) ok(kotlin.math.abs((l + r) / 2 - 150f) <= 2f, "#111 alert ${ty.id} centre «${s.take(24)}» centre ${(l + r) / 2} vs 150") }
        // ---- v12.0.17 #113: home «اختیارات» tile — no text crosses the ring (short verdict) or the card content width, for every verdict
        for (v in listOf("سعد", "نحس", "ممتزج", "سعد (خوش‌یمن)", "نحس (بدیمن)", "ممتزج (خنثی)", "سعد بزرگ (بسیار خوش‌یمن)", "نحس بزرگ (بسیار بدیمن)", "نحس اصغر (بدیمن)"))
            for (w in listOf(130f, 150f, 170f)) {
                val g = AwtG2(BufferedImage(400, 400, BufferedImage.TYPE_INT_ARGB), 2f)
                val ls = TodayScreen.ikhLines(g, w, 176f, v, "ساعت مشتری · $v (بسیار خوش‌یمن)")
                for ((k, l) in ls.withIndex()) { val tw = g.textWidth(l.s, l.size, l.wt)
                    if (k == 0) ok(tw <= (TodayScreen.IKH_R - 4f) * 2f + .5f && !l.s.contains("("), "#113 verdict «${l.s}» ${tw}dp wider than ring inner ${(TodayScreen.IKH_R - 4f) * 2f} (w=$w)")
                    else ok(tw <= w - 4f + .5f && l.y + l.size / 2 <= 176f, "#113 line «${l.s}» ${tw}dp crosses card (w=$w)")
                    if (k == 1 && v.contains("(")) ok(l.y - l.size / 2 >= 72f + TodayScreen.IKH_R, "#113 paren line overlaps ring") } }
        // default notification font must be the app font
        ok(NotifTypes.font(MemKV(), "hour") == 0 && Notif13.cfg(MemKV()).font == 0, "default notification font is not 0 («فونت برنامه»)")
        ok(Notif13.FONTS[0] == "فونت برنامه", "font option 0 is not labelled «فونت برنامه»: ${Notif13.FONTS[0]}")
        println("notif_font_gate JVM: $checks checks, $fail failures")
        if (fail > 0) System.exit(1)
    }
}

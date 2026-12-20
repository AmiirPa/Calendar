package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.cal.HijriMode
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.places.Place
import ir.nojum.calendar.places.PlaceDb
import kotlin.math.max
import kotlin.math.min

/**
 * Text entry for the pure UI. The built-in glass keyboard (Persian / Latin / digits) opens in a dialog and
 * reports every keystroke, so results update live behind it. The shell may route to the system IME via [system].
 */
object FInput {
    const val FA = 0; const val EN = 1; const val NUM = 2
    /** Optional platform IME: (app, title, initial, mode, onChange) → true if handled. */
    @JvmStatic var system: ((NojumApp, String, String, Int, (String) -> Unit) -> Boolean)? = null

    fun edit(app: NojumApp, title: String, initial: String, mode: Int, onChange: (String) -> Unit) {
        if (system?.invoke(app, title, initial, mode, onChange) == true) return
        val buf = StringBuilder(initial)
        val disp = TextDisplay(buf, title)
        val kb = Keyboard(mode, buf) { disp.blink = 0f; onChange(buf.toString()) }
        // v12.3 (#131/#136): the in-app keyboard offers a way back to the phone keyboard (remembered choice)
        val btns = if (system != null) listOf("تأیید" to {}, "کیبورد گوشی" to { app.s.kv.put("input.system", true); edit(app, title, buf.toString(), mode, onChange) }) else listOf("تأیید" to {})
        Feat.showDialog(app, Dialog(title, Column(arrayListOf(disp, kb), gap = 10f), btns))
    }
    /** v12.3: true when text entry goes to the phone keyboard (default) rather than the in-app one. */
    fun usesSystem(app: NojumApp) = system != null && app.s.kv.bool("input.system", true)
    /** v12.3 (#136): theme-aware fills — the glass dialog is light in the light theme, so keys must not be white-on-white. */
    fun keyFill(special: Boolean) = if (Theme.isLight) (if (special) 0x1A3A3F8F else 0x0F3A3F8F) else (if (special) 0x22FFFFFF else 0x16FFFFFF)
    fun keyLine() = if (Theme.isLight) 0x262A2F7A else 0x1CFFFFFF

    /** Persian digits for display; numbers are typed with Persian digits and ٫ (parsed by conv.Fa). */
    fun parse(s: String): Double? = ir.nojum.calendar.conv.Fa.parseDouble(s.replace('٫', '.').replace('/', '.'))
}

class TextDisplay(val buf: StringBuilder, val hint: String) : Node() {
    var blink = 0f
    override fun measure(width: Float): Float { w = width; h = 54f; return h }
    override fun draw(g: G2) {
        blink += Ui.dt; Ui.ambient()
        g.rrect(0f, 0f, w, h, 16f, FInput.keyFill(false)); g.strokeRRect(.5f, .5f, w - 1, h - 1, 16f, 1.2f, C.a(Theme.accent, .7f))
        val s = buf.toString(); val rtl = s.isEmpty() || s.any { it in '\u0600'..'\u06FF' }
        val shown = if (s.isEmpty()) hint else s
        var tw = g.textWidth(shown, 17f, 1)
        g.save(); g.clipRect(10f, 0f, w - 20f, h)
        if (rtl) { val x = if (tw > w - 28f) 14f + tw else w - 14f; g.text(shown, x, h / 2, 17f, if (s.isEmpty()) Theme.TEXT3 else Theme.TEXT, 1, 1); if ((blink % 1f) < .55f) { val cx = if (s.isEmpty()) w - 14f else x - tw - 3f; g.rect(cx, h / 2 - 12f, 2f, 24f, Theme.accent) } }
        else { val x = if (tw > w - 28f) w - 14f - tw else 14f; g.text(shown, x, h / 2, 17f, if (s.isEmpty()) Theme.TEXT3 else Theme.TEXT, -1, 1); if ((blink % 1f) < .55f) { val cx = if (s.isEmpty()) 14f else x + tw + 2f; g.rect(cx, h / 2 - 12f, 2f, 24f, Theme.accent) } }
        g.restore(); if (tw < 0) tw = 0f
    }
}

/** On-screen keyboard: Persian, Latin and number layouts. */
class Keyboard(var mode: Int, val buf: StringBuilder, val onChange: () -> Unit) : Node() {
    private val faRows = listOf("ضصثقفغعهخحجچ", "شسیبلاتنمکگ", "ظطزرذدپوژآ⌫", "\u0001\u0002،\u0003\u200C.")
    private val enRows = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm⌫", "\u0001\u0004-\u0003'.")
    private val numRows = listOf("۷۸۹⌫", "۴۵۶-", "۱۲۳/", "\u0004٫۰:")
    private class K(val ch: Char, val x: Float, val y: Float, val w: Float, val h: Float)
    private val keys = ArrayList<K>(); private var down: K? = null; private var flash = 0f; private var flashK: K? = null
    private val kh = 44f; private val gap = 5f
    override fun measure(width: Float): Float { w = width; layoutKeys(); h = 4 * kh + 3 * gap; return h }
    private fun layoutKeys() {
        keys.clear()
        val rows = when (mode) { FInput.EN -> enRows; FInput.NUM -> numRows; else -> faRows }
        val ltr = mode != FInput.FA
        val unit = if (mode == FInput.NUM) (w - 3 * gap) / 4 else (w - 11 * gap) / 12
        for ((ri, row) in rows.withIndex()) {
            val widths = row.map { c -> when (c) { '\u0003' -> if (mode == FInput.NUM) unit else unit * 4.2f; '⌫' -> if (mode == FInput.NUM) unit else unit * 1.5f; '\u0001', '\u0002', '\u0004' -> if (mode == FInput.NUM) unit else unit * 1.6f; else -> unit } }
            val total = widths.sum() + gap * (row.length - 1)
            var x = (w - total) / 2; val y = ri * (kh + gap)
            val order = if (ltr) row.indices.toList() else row.indices.reversed().toList()
            val ws = if (ltr) widths else widths.reversed()
            for ((k, idx) in order.withIndex()) { keys += K(row[idx], x, y, ws[k], kh); x += ws[k] + gap }
        }
    }
    private fun label(c: Char) = when (c) { '\u0001' -> "۱۲۳"; '\u0002' -> "EN"; '\u0004' -> "فا"; '\u0003' -> "فاصله"; '\u200C' -> "نیم‌ف"; else -> c.toString() }
    override fun draw(g: G2) {
        flash = approach(flash, 0f, 8f)
        for (k in keys) {
            val special = k.ch in "\u0001\u0002\u0003\u0004⌫"
            val pressed = k === down || (k === flashK && flash > 0.05f)
            g.rrect(k.x, k.y, k.w, k.h, 11f, if (pressed) C.a(Theme.accent, .45f) else FInput.keyFill(special))
            g.strokeRRect(k.x + .5f, k.y + .5f, k.w - 1, k.h - 1, 11f, 1f, if (pressed) Theme.accent else FInput.keyLine())
            if (k.ch == '⌫') { val cx = k.x + k.w / 2; val cy = k.y + k.h / 2
                val p = Path2().moveTo(cx - 11f, cy).lineTo(cx - 5f, cy - 7f).lineTo(cx + 10f, cy - 7f).lineTo(cx + 10f, cy + 7f).lineTo(cx - 5f, cy + 7f).close()
                g.strokePath(p, 1.6f, Theme.TEXT); g.line(cx - 1f, cy - 3f, cx + 5f, cy + 3f, 1.5f, Theme.TEXT); g.line(cx + 5f, cy - 3f, cx - 1f, cy + 3f, 1.5f, Theme.TEXT) }
            else { val l = label(k.ch); val sz = if (l.length > 1) 11.5f else if (mode == FInput.NUM) 20f else 16f
                g.text(l, k.x + k.w / 2, k.y + k.h / 2, sz, if (special) Theme.accent else Theme.TEXT, 0, if (special) 1 else 0) }
        }
    }
    override fun onTouch(e: TouchEvent): Boolean {
        val k = keys.firstOrNull { e.x >= it.x - gap / 2 && e.x <= it.x + it.w + gap / 2 && e.y >= it.y - gap / 2 && e.y <= it.y + it.h + gap / 2 }
        when (e.type) {
            Ev.DOWN -> down = k
            Ev.UP -> { val d = down; down = null; if (d != null && d === k) press(d) }
            Ev.CANCEL -> down = null
            else -> {}
        }
        Ui.frame(); return true
    }
    override fun intercept(e: TouchEvent) = false
    private fun press(k: K) {
        Ui.haptic(); flashK = k; flash = 1f
        when (k.ch) {
            '⌫' -> if (buf.isNotEmpty()) buf.setLength(buf.length - 1)
            '\u0001' -> { mode = FInput.NUM; layoutKeys(); return }
            '\u0002' -> { mode = FInput.EN; layoutKeys(); return }
            '\u0004' -> { mode = FInput.FA; layoutKeys(); return }
            '\u0003' -> buf.append(' ')
            else -> buf.append(k.ch)
        }
        onChange()
    }
}

/** A text input row: shows the current value, opens the keyboard on tap. */
class FField(val hint: String, var value: String, val mode: Int = FInput.FA, val icon: String = "font", val app: NojumApp, val onChange: (String) -> Unit) : Node() {
    /** v12.3 (#136): custom opener (e.g. the place search with in-dialog results). */
    var onOpen: (() -> Unit)? = null
    private var down = false
    override fun measure(width: Float): Float { w = width; h = 54f; return h }
    override fun draw(g: G2) {
        g.rrect(0f, 0f, w, h, 18f, FInput.keyFill(down)); g.strokeRRect(.5f, .5f, w - 1, h - 1, 18f, 1.1f, C.a(Theme.accent, .5f))
        Icons.draw(g, icon, w - 26f, h / 2, 20f, Theme.accent, 1.8f)
        val s = value; val disp = if (mode == FInput.NUM) Fa.d(s) else s
        g.text(g.ellip(if (s.isEmpty()) hint else disp, w - 70f, 15f, if (s.isEmpty()) 0 else 1), w - 48f, h / 2, 15f, if (s.isEmpty()) Theme.TEXT3 else Theme.TEXT, 1, if (s.isEmpty()) 0 else 1)
        if (s.isNotEmpty()) { g.circle(22f, h / 2, 11f, 0x22FFFFFF); g.line(18f, h / 2 - 4f, 26f, h / 2 + 4f, 1.6f, Theme.TEXT2); g.line(26f, h / 2 - 4f, 18f, h / 2 + 4f, 1.6f, Theme.TEXT2) }
    }
    override fun onTouch(e: TouchEvent): Boolean {
        when (e.type) {
            Ev.DOWN -> down = true
            Ev.UP -> { if (down && hit(e.x, e.y)) { Ui.haptic(); if (value.isNotEmpty() && e.x < 40f) { value = ""; onChange("") } else if (onOpen != null) onOpen?.invoke() else FInput.edit(app, hint, value, mode) { value = it; onChange(it) } }; down = false }
            Ev.CANCEL -> down = false
            else -> {}
        }
        Ui.frame(); return true
    }
}

/** Numeric field with a label above the box (for calculators). */
fun numField(app: NojumApp, label: String, value: String, onChange: (String) -> Unit): Node =
    Column(arrayListOf(Label(label, 12f, Theme.TEXT3, 0, 1, 1.4f), FField(label, value, FInput.NUM, "abjad", app, onChange)), gap = 4f)

/** Wheel-based pickers in dialogs. */
object FPick {
    /** cal: 0 = Jalali, 1 = Gregorian, 2 = Hijri. */
    fun date(app: NojumApp, title: String, cal: Int, y: Int, m: Int, d: Int, onPick: (Int, Int, Int) -> Unit) {
        var yy = y; var mm = m; var dd = d
        val (y0, y1) = when (cal) { 1 -> 1800 to 2200; 2 -> 1250 to 1600; else -> 1200 to 1600 }
        val months = when (cal) { 1 -> Fa.gMonths.toList(); 2 -> Fa.hMonths.toList(); else -> Fa.months.toList() }
        val row = Row(listOf(
            WheelPicker((1..31).map { Fa.d(it) }, (d - 1).coerceIn(0, 30)) { dd = it + 1 },
            WheelPicker(months, (m - 1).coerceIn(0, 11)) { mm = it + 1 },
            WheelPicker((y0..y1).map { Fa.d(it) }, (y - y0).coerceIn(0, y1 - y0)) { yy = it + y0 }), floatArrayOf(.9f, 1.7f, 1.1f), gap = 6f)
        Feat.showDialog(app, Dialog(title, row, listOf("تأیید" to { onPick(yy, mm, dd) }, "انصراف" to {})))
    }
    fun time(app: NojumApp, title: String, h: Int, m: Int, onPick: (Int, Int) -> Unit) {
        var hh = h; var mi = m
        val row = Row(listOf(WheelPicker((0..59).map { Fa.two(it) }, m) { mi = it }, WheelPicker((0..23).map { Fa.two(it) }, h) { hh = it }), gap = 10f)
        Feat.showDialog(app, Dialog(title, Column(arrayListOf(Label("دقیقه                    ساعت", 12f, Theme.TEXT3, 0, 0), row), gap = 4f), listOf("تأیید" to { onPick(hh, mi) }, "انصراف" to {})))
    }

    /** Place search dialog (Iran incl. villages + world). */
    fun place(app: NojumApp, title: String = "جست‌وجوی مکان", onPick: (Place) -> Unit) {
        val buf = StringBuilder()
        val disp = TextDisplay(buf, "نام شهر یا روستا (فارسی یا لاتین)")
        var results: List<Place> = emptyList()
        var dlg: Dialog? = null
        val list = Custom(5 * 46f) { g, w, _ ->
            if (results.isEmpty()) { g.text(if (buf.isEmpty()) "مثلاً «ابیانه» یا «Kashan»" else "نتیجه‌ای یافت نشد", w / 2, 110f, 13f, Theme.TEXT3, 0, 0); return@Custom }
            for ((i, p) in results.take(5).withIndex()) {
                val y = i * 46f
                g.rrect(0f, y + 2f, w, 42f, 12f, FInput.keyFill(false))
                val kw = g.textWidth(p.kind.fa, 10.5f, 1)
                val nl = PlaceLines.of(g, p, w - 20f - kw - 12f)
                g.text(nl.name, w - 10f, y + 15f, nl.size, Theme.TEXT, 1, 1)
                g.text(nl.sub, w - 10f, y + 33f, 10.5f, Theme.TEXT3, 1, 0)
                g.text(p.kind.fa, 10f, y + 23f, 10.5f, if (p.kind.isCity) Theme.accent else Theme.accent2, -1, 1)
            }
        }
        list.onTapAt = { _, y -> val i = (y / 46f).toInt(); results.getOrNull(i)?.let { p -> onPick(p); dlg?.dismiss() } }
        val kb = Keyboard(FInput.FA, buf) { results = try { if (buf.isBlank()) emptyList() else PlaceDb.search(buf.toString(), 5) } catch (_: Exception) { emptyList() } }
        val d = Dialog(title, Column(arrayListOf(disp, list, kb), gap = 8f), listOf("بستن" to {})); dlg = d
        Feat.showDialog(app, d)
    }
}

/** Date with calendar kind for pages (Jalali by default). */
data class FDate(val jdn: Int)

fun hijriModeName(m: HijriMode) = HIJRI_MODES.firstOrNull { it.first == m }?.second ?: m.name
fun clampDay(v: Int, max: Int) = max(1, min(v, max))


/**
 * v11: fits a place row without ellipsis or wrapping. Line 1 = «فارسی | Latin» at 14 sp, shrinking one step to 12 sp;
 * if it still does not fit, line 1 keeps the Persian name and the Latin name opens line 2. Line 2 drops trailing
 * subtitle parts (country first kept) until it fits.
 */
object PlaceLines {
    class L(val name: String, val sub: String, val size: Float)
    fun of(g: G2, p: ir.nojum.calendar.places.Place, maxW: Float, sub: String = p.subtitleFa): L {
        var name = p.displayName; var size = 14f
        var parts = sub.split("، ").filter { it.isNotEmpty() }.toMutableList()
        if (g.textWidth(name, 14f, 1) > maxW) {
            if (g.textWidth(name, 12f, 1) <= maxW) size = 12f
            else { name = p.shortName; size = if (g.textWidth(name, 14f, 1) <= maxW) 14f else 12f
                   if (!p.isIran && p.nameEn.isNotEmpty() && p.nameEn != p.nameFa) parts.add(0, "\u2068${p.nameEn}\u2069") }
        }
        while (parts.size > 1 && g.textWidth(parts.joinToString("، "), 10.5f) > maxW) parts.removeAt(parts.size - (if (parts.last() == "آوانگاری") 2 else 1))
        return L(name, parts.joinToString("، "), size)
    }
}

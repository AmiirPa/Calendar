package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.astro.Ephemeris
import ir.nojum.calendar.astro.Lunar
import ir.nojum.calendar.astro.MoonInScorpio
import ir.nojum.calendar.astro.ScorpioMode
import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.cal.PrayerCalc
import ir.nojum.calendar.cal.PrayerTime
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.ikh.PlanetaryHours
import kotlin.math.*
import ir.nojum.calendar.astro.Body as AB

// =====================================================================================================================
//  v6 look & settings: unified graphics page, clock gallery (analog + digital), rich AOD, backup / restore / reset,
//  home card order, battery & lock screen, redesigned notification centre, prayer preferences, v6 home cards.
// =====================================================================================================================

/** v6 clock faces (in addition to ClockArt): 12 analog and 12 digital styles. */
object ClockArt6 {
    val ANALOG = listOf("کلاسیک طلایی", "مینیمال سفید", "رومی", "ارقام فارسی", "نجومی با بروج", "نئون", "اسکلتی چرخ‌دنده", "۲۴ ساعته", "ایستگاه قطار", "بریگه", "فاز ماه", "شمسه‌ی ایرانی")
    val DIGITAL = listOf("درشت", "نئون", "هفت‌بخشی LED", "ورق‌برگردان", "باینری", "حلقه‌های ثانیه", "ساعت کلمه‌ای فارسی", "گرادیانی", "ماتریسی", "خط زمانی", "کم‌مصرف AOD", "دوتقویمی")
    private val FA_NUM = listOf("۱۲", "۱", "۲", "۳", "۴", "۵", "۶", "۷", "۸", "۹", "۱۰", "۱۱"); private val ROMAN = listOf("XII", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI")
    private fun hand(g: G2, cx: Float, cy: Float, deg: Float, len: Float, wdt: Float, col: Int, tail: Float = .15f) { val a = Math.toRadians(deg.toDouble())
        g.line(cx - (len * tail * sin(a)).toFloat(), cy + (len * tail * cos(a)).toFloat(), cx + (len * sin(a)).toFloat(), cy - (len * cos(a)).toFloat(), wdt, col) }
    fun analog(g: G2, cx: Float, cy: Float, r: Float, h: Int, m: Int, s: Float, style: Int, col: Int, dim: Boolean = false) {
        val a = if (dim) .55f else 1f; val gold = 0xFFF5C451.toInt()
        val hd = (h % 12 + m / 60f) * 30f; val md = (m + s / 60f) * 6f; val sd = s * 6f
        when (style) {
            0 -> { g.radial(cx, cy, r, intArrayOf(C.a(0xFF2A1F0A.toInt(), .9f * a), C.a(0xFF0B0806.toInt(), a))); g.strokeCircle(cx, cy, r, 3f, C.a(gold, a)); g.strokeCircle(cx, cy, r * .93f, 1f, C.a(gold, .5f * a)) }
            1 -> g.circle(cx, cy, r, C.a(0xFFF4F1FA.toInt(), .06f * a)); 2 -> { g.circle(cx, cy, r, C.a(0xFF101418.toInt(), a)); g.strokeCircle(cx, cy, r, 2f, C.a(-1, .7f * a)) }
            3 -> { g.radial(cx, cy, r, intArrayOf(C.a(0xFF0D3B3A.toInt(), a), C.a(0xFF051514.toInt(), a))); g.strokeCircle(cx, cy, r, 2.5f, C.a(0xFF5CF2B0.toInt(), a)) }
            4 -> { g.radial(cx, cy, r, intArrayOf(C.a(0xFF1A237E.toInt(), .9f * a), C.a(0xFF000010.toInt(), a))); Wheel.ring(g, cx, cy, r * .78f, r, 0.0, -1) }
            5 -> { g.circle(cx, cy, r, 0xFF000000.toInt()); g.radial(cx, cy, r * 1.15f, intArrayOf(C.a(col, 0f), C.a(col, .25f * a), C.a(col, 0f)), floatArrayOf(.75f, .87f, 1f)); g.strokeCircle(cx, cy, r, 2.5f, C.a(col, a)) }
            6 -> { g.circle(cx, cy, r, C.a(0xFF15151A.toInt(), a)); for ((gx, gy, gr) in listOf(Triple(-.35f, .2f, .32f), Triple(.3f, .35f, .25f), Triple(.05f, -.38f, .22f))) { val gcx = cx + gx * r; val gcy = cy + gy * r
                g.save(); g.translate(gcx, gcy); g.rotate(s * 6f * (if (gr > .3f) 1 else -1)); for (k in 0 until 12) { g.rotate(30f); g.rrect(-3f, -r * gr - 4f, 6f, 8f, 2f, C.a(0xFFB08D57.toInt(), .8f * a)) }; g.restore(); g.strokeCircle(gcx, gcy, r * gr, 3f, C.a(0xFFB08D57.toInt(), .8f * a)) }
                g.strokeCircle(cx, cy, r, 3f, C.a(0xFFB08D57.toInt(), a)) }
            7 -> { g.radial(cx, cy, r, intArrayOf(C.a(0xFF0B2545.toInt(), a), C.a(0xFF020A14.toInt(), a))); g.strokeArc(cx, cy, r * .96f, -90f, 180f, 4f, C.a(0xFFFFC24A.toInt(), .6f * a), false); g.strokeArc(cx, cy, r * .96f, 90f, 180f, 4f, C.a(0xFF5C6BC0.toInt(), .6f * a), false) }
            8 -> { g.circle(cx, cy, r, C.a(0xFFF8F8F2.toInt(), a)); g.strokeCircle(cx, cy, r, 4f, C.a(0xFF222222.toInt(), a)) }
            9 -> { g.radial(cx, cy, r, intArrayOf(C.a(0xFFE8E4DA.toInt(), a), C.a(0xFFBDB6A6.toInt(), a))); for (k in 0 until 40) g.strokeCircle(cx, cy, r * k / 40f, .4f, C.a(0xFF8A8270.toInt(), .25f * a)); g.strokeCircle(cx, cy, r, 3f, C.a(gold, a)) }
            10 -> { g.circle(cx, cy, r, C.a(0xFF0B0F1E.toInt(), a)); val mi = Lunar.info(System.currentTimeMillis()); g.circle(cx, cy + r * .42f, r * .2f, 0xFF2A2E3A.toInt()); g.planet("tex/moon.webp", cx, cy + r * .42f, r * .2f, if (mi.waxing) 0f else 180f, mi.illumination.toFloat()); g.strokeCircle(cx, cy, r, 2f, C.a(col, a)) }
            else -> { g.circle(cx, cy, r, C.a(0xFF0A1A3A.toInt(), a)); val p = Path2(); for (k in 0 until 16) { val an = Math.toRadians(k * 22.5); val rr = if (k % 2 == 0) r * .95f else r * .62f; val x = cx + (rr * sin(an)).toFloat(); val y = cy - (rr * cos(an)).toFloat(); if (k == 0) p.moveTo(x, y) else p.lineTo(x, y) }; p.close()
                g.fillPath(p, C.a(0xFF1565C0.toInt(), .35f * a)); g.strokePath(p, 1.5f, C.a(0xFF4FC3F7.toInt(), a)); g.strokeCircle(cx, cy, r, 2f, C.a(gold, a)) }
        }
        val ink = when (style) { 8, 9 -> 0xFF1A1A1A.toInt(); 0 -> gold; 3 -> 0xFF5CF2B0.toInt(); 5 -> col; else -> 0xFFF4F1FA.toInt() }
        val ticks = if (style == 7) 24 else 60
        for (i in 0 until ticks) { val big = if (style == 7) i % 2 == 0 else i % 5 == 0; if (style == 1 && !big) continue
            val an = Math.toRadians(i * 360.0 / ticks); val r0 = if (big) r * .84f else r * .9f
            g.line(cx + (r0 * sin(an)).toFloat(), cy - (r0 * cos(an)).toFloat(), cx + (r * .95f * sin(an)).toFloat(), cy - (r * .95f * cos(an)).toFloat(), if (big) (if (style == 8) 4f else 2.2f) else 1f, C.a(ink, a * if (big) 1f else .5f)) }
        if (style in listOf(0, 2, 3, 7, 9)) for (i in 0 until 12) { val an = Math.toRadians(i * 30.0); val rr = r * .7f
            val t = when (style) { 2 -> ROMAN[i]; 3 -> FA_NUM[i]; 7 -> Fa.d(i * 2); else -> FA_NUM[i] }
            g.text(t, cx + (rr * sin(an)).toFloat(), cy - (rr * cos(an)).toFloat(), r * (if (style == 2) .12f else .14f), C.a(ink, a), 0, if (style == 9) 0 else 2) }
        val hdd = if (style == 7) (h + m / 60f) * 15f else hd
        hand(g, cx, cy, hdd, r * .5f, r * .06f, C.a(ink, a)); hand(g, cx, cy, md, r * .76f, r * .035f, C.a(ink, a))
        if (!dim && DateFmt.sec) { val sc = if (style == 8) 0xFFD32F2F.toInt() else if (style == 5) col else Theme.RED; hand(g, cx, cy, sd, r * .86f, 1.6f, sc, .22f); if (style == 8) { val an = Math.toRadians(sd.toDouble()); g.circle(cx + (r * .66f * sin(an)).toFloat(), cy - (r * .66f * cos(an)).toFloat(), r * .06f, sc) } }
        g.circle(cx, cy, r * .045f, C.a(ink, a))
    }

    private val SEG = intArrayOf(0x3F, 0x06, 0x5B, 0x4F, 0x66, 0x6D, 0x7D, 0x07, 0x7F, 0x6F)
    private fun seg7(g: G2, x: Float, y: Float, w: Float, h: Float, d: Int, on: Int, off: Int) {
        val t = w * .18f; val m = SEG[d]
        val segs = listOf(floatArrayOf(t, 0f, w - 2 * t, t), floatArrayOf(w - t, t, t, h / 2 - t), floatArrayOf(w - t, h / 2, t, h / 2 - t), floatArrayOf(t, h - t, w - 2 * t, t),
            floatArrayOf(0f, h / 2, t, h / 2 - t), floatArrayOf(0f, t, t, h / 2 - t), floatArrayOf(t, h / 2 - t / 2, w - 2 * t, t))
        for (i in 0 until 7) { val s = segs[i]; g.rrect(x + s[0], y + s[1], s[2], s[3], t / 2, if (m and (1 shl i) != 0) on else off) }
    }
    private val WORD_H = listOf("دوازده", "یک", "دو", "سه", "چهار", "پنج", "شش", "هفت", "هشت", "نه", "ده", "یازده")
    fun digital(g: G2, x: Float, y: Float, w: Float, h: Float, hh: Int, mm: Int, ss: Int, date: String, style: Int, col: Int) {
        val hhd = if (DateFmt.h12) (if (hh % 12 == 0) 12 else hh % 12) else hh
        val txt0 = Fa.two(hhd) + ":" + Fa.two(mm); val txt = if (DateFmt.sec && (style == 0 || style == 1 || style == 7 || style == 10)) txt0 + ":" + Fa.two(ss) else txt0; val cx = x + w / 2; val cy = y + h / 2
        when (style) {
            0 -> { g.text(txt, cx, cy - 6f, h * .5f, Theme.TEXT, 0, 2); g.text(date, cx, y + h - 14f, 13f, Theme.TEXT2, 0, 0) }
            1 -> { g.glowText(txt, cx, cy - 6f, h * .5f, col, C.a(col, .8f), 18f, 0, 2); g.text(date, cx, y + h - 14f, 13f, C.a(col, .8f), 0, 1) }
            2 -> { val dw = w / 6.2f; val dh = h * .6f; val digits = listOf(hhd / 10, hhd % 10, -1, mm / 10, mm % 10); var xx = x + (w - dw * 4.6f) / 2
                for (d in digits) { if (d < 0) { g.circle(xx + dw * .2f, y + h * .32f, 4f, col); g.circle(xx + dw * .2f, y + h * .58f, 4f, col); xx += dw * .5f; continue }; seg7(g, xx, y + 8f, dw * .8f, dh, d, col, C.a(col, .08f)); xx += dw } ; g.text(date, cx, y + h - 12f, 12f, C.a(col, .8f), 0, 0) }
            3 -> { val cw = w * .2f; for ((i, t) in listOf(Fa.two(hhd), Fa.two(mm)).withIndex()) { val bx = cx + (if (i == 0) 6f else -cw - 6f); g.rrect(bx, y + 6f, cw, h * .62f, 12f, 0xFF1E1E24.toInt()); g.line(bx, y + 6f + h * .31f, bx + cw, y + 6f + h * .31f, 2f, 0xFF000000.toInt()); g.text(t, bx + cw / 2, y + 6f + h * .31f, h * .36f, Theme.TEXT, 0, 2) }
                g.text(date, cx, y + h - 12f, 12f, Theme.TEXT2, 0, 0) }
            4 -> { val cols = listOf(hhd / 10, hhd % 10, mm / 10, mm % 10, ss / 10, ss % 10); val bs = min(w / 9f, h / 6f); val x0 = cx + bs * 3.3f
                for ((ci, v) in cols.withIndex()) for (b in 0 until 4) { val on = v and (1 shl b) != 0; g.circle(x0 - ci * bs * 1.2f, y + h * .7f - b * bs * 1.1f, bs * .42f, if (on) col else C.a(col, .12f)) }
                g.text("$txt:${Fa.two(ss)}", cx, y + h - 10f, 11f, Theme.TEXT3, 0, 0) }
            5 -> { val r = min(w, h) * .42f; g.strokeCircle(cx, cy, r, 6f, 0x22FFFFFF); g.strokeArc(cx, cy, r, -90f, ss * 6f, 6f, col); g.strokeArc(cx, cy, r - 12f, -90f, mm * 6f, 4f, C.a(col, .6f)); g.text(txt, cx, cy, r * .5f, Theme.TEXT, 0, 2) }
            6 -> { val hw = WORD_H[hh % 12]; val phrase = when { mm < 3 -> "ساعت $hw"; mm < 8 -> "$hw و پنج دقیقه"; mm < 13 -> "$hw و ده دقیقه"; mm < 18 -> "$hw و ربع"; mm < 23 -> "$hw و بیست دقیقه"; mm < 28 -> "$hw و بیست‌وپنج دقیقه"; mm < 33 -> "$hw و نیم"
                    mm < 48 -> "${Fa.d(60 - mm)} دقیقه به ${WORD_H[(hh + 1) % 12]}"; mm < 53 -> "ده دقیقه به ${WORD_H[(hh + 1) % 12]}"; mm < 58 -> "پنج دقیقه به ${WORD_H[(hh + 1) % 12]}"; else -> "ساعت ${WORD_H[(hh + 1) % 12]}" }
                g.text(phrase, cx, cy - 8f, min(26f, w / phrase.length * 1.6f), Theme.TEXT, 0, 2); g.text(if (hh < 12) "صبح" else if (hh < 17) "بعدازظهر" else "شب", cx, cy + 22f, 13f, col, 0, 1) }
            7 -> { g.gradRRect(x, y, w, h, 20f, x, y, x + w, y + h, intArrayOf(C.a(col, .35f), C.a(Theme.accent2, .25f))); g.text(txt, cx, cy - 6f, h * .48f, Theme.TEXT, 0, 2); g.text(date, cx, y + h - 14f, 12f, Theme.TEXT, 0, 0) }
            8 -> { val dots = 5; val ds = min(w / 34f, h / 9f); val str = txt; var xx = cx + str.length * ds * 3f
                for (ch in str) { xx -= ds * 6f; for (r in 0 until 7) for (c in 0 until dots) g.circle(xx + c * ds, y + 10f + r * ds, ds * .38f, C.a(col, .08f)) ; g.text(ch.toString(), xx + ds * 2f, y + 10f + ds * 3f, ds * 7f, col, 0, 2) } }
            9 -> { val f = (hh * 60 + mm) / 1440f; g.rrect(x + 10f, cy, w - 20f, 6f, 3f, 0x22FFFFFF); g.rrect(x + 10f + (w - 20f) * (1 - f), cy, (w - 20f) * f, 6f, 3f, col); g.text(txt, cx, cy - 26f, h * .3f, Theme.TEXT, 0, 2); g.text(date, cx, cy + 26f, 12f, Theme.TEXT2, 0, 0) }
            10 -> { g.text(txt, cx, cy - 6f, h * .44f, C.a(-1, .55f), 0, 0); g.text(date, cx, y + h - 14f, 12f, C.a(-1, .35f), 0, 0) }
            else -> { g.text(txt, cx, cy - 14f, h * .4f, Theme.TEXT, 0, 2); val j = FT.jShort(FT.todayJdn()); val gg = FT.gLong(FT.todayJdn()); g.text(j, cx, y + h - 30f, 12.5f, col, 0, 1); g.text(gg, cx, y + h - 12f, 11f, Theme.TEXT3, 0, 0) }
        }
    }
}

object Clocks6Page : FPage() {
    override fun content(app: NojumApp): List<Node> {
        val kv = app.s.kv; val out = ArrayList<Node>()
        out += FW.note("روی هر ساعت بزنید تا برای حالت همیشه‌روشن (AOD) و کارت ساعت صفحه‌ی اول انتخاب شود.", 1)
        val n = ClockArt6.ANALOG.size; val rows = (n + 2) / 3
        out += FW.card(FW.title("عقربه‌ای", "${Fa.d(n)} مدل"), Custom(rows * 150f) { g, w, _ ->
            val z = FT.zdt(Feat.now); val cw = w / 3; val sel = kv.int("clock6.analog", 0); val dig = kv.bool("clock6.digital", false)
            for (i in 0 until n) { val cx = w - cw * (i % 3) - cw / 2; val cy = (i / 3) * 150f + 62f
                ClockArt6.analog(g, cx, cy, 52f, z.hour, z.minute, z.second + z.nano / 1e9f, i, Theme.accent)
                g.text(ClockArt6.ANALOG[i], cx, cy + 74f, 11f, if (!dig && sel == i) Theme.accent else Theme.TEXT2, 0, if (!dig && sel == i) 2 else 0) }
            Ui.second()   // v12.4: 1 Hz instead of a vsync loop
        }.also { nd -> nd.onTapAt = { tx, ty -> val i = (ty / 150f).toInt() * 3 + ((nd.w - tx) / (nd.w / 3)).toInt(); if (i in 0 until n) { kv.put("clock6.analog", i); kv.put("clock6.digital", false); refresh() } } })
        val m = ClockArt6.DIGITAL.size
        out += FW.card(FW.title("دیجیتال", "${Fa.d(m)} مدل"), Custom(m / 2 * 118f) { g, w, _ ->
            val z = FT.zdt(Feat.now); val cw = w / 2; val sel = kv.int("clock6.dstyle", 0); val dig = kv.bool("clock6.digital", false)
            for (i in 0 until m) { val x = if (i % 2 == 0) cw else 0f; val y = (i / 2) * 118f
                g.rrect(x + 4f, y + 4f, cw - 8f, 110f, 16f, if (dig && sel == i) C.a(Theme.accent, .14f) else 0x0CFFFFFF)
                g.save(); g.clipRRect(x + 4f, y + 4f, cw - 8f, 110f, 16f); ClockArt6.digital(g, x + 6f, y + 6f, cw - 12f, 88f, z.hour, z.minute, z.second, FT.jShort(FT.todayJdn()), i, Theme.accent); g.restore()
                g.text(ClockArt6.DIGITAL[i], x + cw / 2, y + 104f, 10.5f, if (dig && sel == i) Theme.accent else Theme.TEXT3, 0, 1) }
            Ui.ambient()
        }.also { nd -> nd.onTapAt = { tx, ty -> val i = (ty / 118f).toInt() * 2 + (if (tx > nd.w / 2) 0 else 1); if (i in 0 until m) { kv.put("clock6.dstyle", i); kv.put("clock6.digital", true); refresh() } } })
        out += Button("نمایش همیشه‌روشن (AOD) تمام‌صفحه", "eye") { if (!app.host.action("aod")) Feat.openFeature(app, "aod") }
        return out
    }
}

/** Rich Always-On-Display face (drawn by the app's AOD activity and previewed here). */
object Aod6 {
    fun paint(g: G2, w: Float, h: Float, kv: KV) {
        g.rect(0f, 0f, w, h, 0xFF000000.toInt())
        val now = System.currentTimeMillis(); val z = FT.zone(); val t = FT.zdt(now, z)
        // burn-in protection: drift a few dp every minute
        val shift = if (kv.bool("aod.shift", true)) ((t.minute % 5) - 2) * 6f else 0f
        val dim = kv.float("aod.dim", .8f); val col = C.mix(Theme.accent, -1, .2f)
        g.save(); g.alphaLayer(dim.coerceIn(.2f, 1f)); g.translate(shift, shift * .6f)
        val cy = h * .3f
        if (kv.bool("clock6.digital", false)) ClockArt6.digital(g, 20f, cy - 90f, w - 40f, 170f, t.hour, t.minute, t.second, "", kv.int("clock6.dstyle", 10), col)
        else ClockArt6.analog(g, w / 2, cy, min(w, h) * .26f, t.hour, t.minute, t.second.toFloat(), kv.int("clock6.analog", 1), col, dim = true)
        val jdn = FT.todayJdn(); var y = cy + min(w, h) * .26f + 50f
        g.text(FT.jLong(jdn), w / 2, y, 20f, C.a(-1, .85f), 0, 2); y += 30f
        g.text(FT.hLong(HijriCache.of(jdn)) + "  ·  " + FT.gLong(jdn), w / 2, y, 13f, C.a(-1, .5f), 0, 0); y += 40f
        if (kv.bool("aod.moon", true)) { val mi = MoonNow.info(); g.circle(w / 2 - 70f, y, 16f, 0xFF15171E.toInt()); g.planet("tex/moon.webp", w / 2 - 70f, y, 16f, if (mi.waxing) 0f else 180f, mi.illumination.toFloat(), 0f)
            g.text("${FT.num(mi.illumination * 100, 0)}٪", w / 2 - 70f, y + 28f, 10f, C.a(-1, .45f), 0, 0) }
        if (kv.bool("aod.prayer", true)) try { val c = PlaceStore.current; val pd = PrayerCalc.compute(jdn, c.lat, c.lon, c.elev, z, PrayerPrefs.settings(kv))
            val nx = listOf(PrayerTime.FAJR, PrayerTime.SUNRISE, PrayerTime.DHUHR, PrayerTime.MAGHRIB, PrayerTime.ISHA).firstOrNull { (pd.epochMillis[it] ?: 0) > now }
            if (nx != null) { g.text(nx.titleFa, w / 2 + 40f, y - 8f, 12f, C.a(-1, .5f), 0, 0); g.text(FT.hm(pd.epochMillis[nx]!!), w / 2 + 40f, y + 14f, 18f, C.a(col, .9f), 0, 2) } } catch (_: Throwable) {}
        y += 60f
        if (kv.bool("aod.events", true)) { val ev = V6Events.forJdn(kv, jdn).take(3); for (e in ev) { g.text(g.ellip(e.title, w - 60f, 12f), w / 2, y, 12f, C.a(e.color, .7f), 0, 0); y += 22f } }
        if (kv.bool("aod.hour", false)) try { val hr = hoursAt(now).firstOrNull { now >= it.start && now < it.end }
            if (hr != null) { g.text("ساعت ${hr.planet.fa}", w / 2, y + 8f, 12f, C.a(FW.planetColor(hr.planet), .7f), 0, 1) } } catch (_: Throwable) {}
        g.restore()
        Ui.ambient()
    }
}

object AodPage : FPage() {
    override fun content(app: NojumApp): List<Node> {
        val kv = app.s.kv; val out = ArrayList<Node>()
        out += GlassCard(Custom(520f) { g, w, h -> g.save(); g.clipRRect(0f, 0f, w, h, 18f); Aod6.paint(g, w, h, kv); g.restore() }, pad = 4f)
        fun sw(t: String, k: String, def: Boolean) = ListItem(t, null, "eye", trailing = Switch(kv.bool(k, def)) { kv.put(k, it); refresh() })
        out += FW.card(FW.title("محتوای AOD"), sw("فاز ماه", "aod.moon", true), sw("اذان بعدی", "aod.prayer", true), sw("مناسبت‌های امروز", "aod.events", true), sw("ساعت سیاره‌ای", "aod.hour", false), sw("جابه‌جایی ضدسوختگی پیکسل", "aod.shift", true),
            FW.title("روشنایی"), Slider(kv.float("aod.dim", .8f), .2f, 1f, .05f) { kv.put("aod.dim", it) },
            Button("شروع نمایش همیشه‌روشن", "eye") { if (!app.host.action("aod")) app.toast("در گوشی اجرا کنید") },
            FW.note("این حالت روی صفحه‌ی قفل هم نمایش داده می‌شود و تا وقتی گوشی به شارژ وصل است یا دکمه‌ی بازگشت را بزنید باز می‌ماند. اندروید اجازه‌ی جایگزینی AOD خودِ سامسونگ را نمی‌دهد؛ این صفحه‌ی جداگانه‌ی برنامه است.", 1))
        return out
    }
}

// ---------------------------------------------------------------------------------------------- گرافیک یکپارچه
object GraphicsPage : FPage() {
    override fun content(app: NojumApp): List<Node> {
        val kv = app.s.kv; val s = app.s; val out = ArrayList<Node>()
        fun sl(t: String, k: String, def: Float, mn: Float, mx: Float, st: Float, fmt: (Float) -> String = { Fa.d((it * 100).roundToInt()) + "٪" }) = listOf<Node>(FW.title(t), Slider(kv.float(k, def), mn, mx, st, format = fmt) { kv.put(k, it); Theme.load(s); GlassCard.strength = kv.float("ui.glass", 1f); GlassCard.frost = kv.float("ui.blur", .2f); Ui.frame() })
        out += FW.card(listOf<Node>(FW.title("کارت‌ها", "گردی، فاصله، شفافیت و شیشه")) + sl("گردی گوشه‌ها", "gfx.radius", 1f, 0f, 2f, .05f) + sl("فاصله‌ی کارت‌ها", "gfx.gap", 1f, .4f, 2f, .05f) +
            sl("تیرگی پس‌زمینه‌ی کارت (کدری)", "gfx.cardFill", 0f, 0f, 1f, .05f) + sl("شدت شیشه‌ای", "ui.glass", 1f, 0f, 2f, .1f) + sl("مات‌شدگی", "ui.blur", .2f, 0f, 1f, .05f) +
            listOf(Button("اعمال فاصله‌ها", "check", filled = false) { app.restyle() }))
        out += FW.card(listOf<Node>(FW.title("پس‌زمینه‌ی کیهانی")) + sl("تعداد ستاره‌ها", "theme.stars", 1f, 0f, 2f, .1f) + sl("بسامد شهاب‌ها", "gfx.meteors", 1f, 0f, 4f, .1f, { if (it < .01f) "خاموش" else "×" + FT.num(it.toDouble(), 1) }) +
            sl("شدت پویانمایی", "theme.anim", 1f, 0f, 2f, .05f) + listOf(ListItem("ستاره‌ها و شهاب‌های متحرک", null, "star", trailing = Switch(s.particles) { s.particles = it; app.applyPrefs() })))
        out += FW.card(listOf<Node>(FW.title("آسمان زنده‌ی صفحه‌ی اول")) + sl("تعداد ابرها", "home.sky.cloudN", 6f, 0f, 6f, 1f, { Fa.d(it.toInt()) }) +
            listOf(ListItem("خطوط صورت‌های فلکی", null, "star", trailing = Switch(kv.bool("home.sky.lines", true)) { kv.put("home.sky.lines", it) })))   // review 3-L5: no «شهاب‌ها» switch (meteors in the live sky are disabled)
        out += FW.card(listOf<Node>(FW.title("پویانمایی طبیعی فصل‌ها", "شکوفه، برگ، باران و برف روی پس‌زمینه"),
            SelChips(SeasonFx.NAMES, kv.int("fx.season", 1), FW.AMBER) { kv.put("fx.season", it); Theme.load(s); refresh() }) + sl("تراکم ذرات", "fx.density", 1f, 0f, 3f, .1f) + sl("سرعت", "fx.speed", 1f, .2f, 3f, .1f) +
            listOf(ListItem("باران در پاییز و زمستان", null, "sun", trailing = Switch(kv.bool("fx.rain", true)) { kv.put("fx.rain", it); Theme.load(s); SeasonFx.mode = SeasonFx.mode }),
                ListItem("پوسته‌ی فصلی خودکار", "رنگ‌ها با فصل عوض می‌شوند (بهار صورتی-سبز، تابستان طلایی، پاییز نارنجی، زمستان یخی)", "palette", trailing = Switch(kv.bool("theme.seasonAuto", false)) { kv.put("theme.seasonAuto", it); app.restyle() })))
        // v12.0.11 (item 40b): scroll animation style — applies on the next frame to every scrollable page
        val sfx = listOf("استاندارد", "کشسان (اندروید ۱۲)", "فنری (iOS)", "محوشدن موارد", "مقیاس و پارالاکس", "بدون انیمیشن")
        val cur = kv.int("ui.scrollFx", 0).coerceIn(0, sfx.size - 1)
        out += FW.card(FW.title("انیمیشن پیمایش", "${sfx[cur]} · «بدون انیمیشن» برای گوشی‌های ضعیف و صرفه‌جویی باتری"),
            Chips(sfx.mapIndexed { i, t -> (if (i == cur) "✓ $t" else t) to (if (i == cur) Theme.accent else Theme.TEXT3) }) { i -> kv.put("ui.scrollFx", i); Ui.scrollFx = i; refresh() })
        out += FW.card(FW.title("کارایی", "روی گوشی آزموده نشده؛ اگر کند بود حالت سبک را روشن کنید"),
            ListItem("کش رندر کارت‌ها", "کارت‌های ثابت یک بار رسم و از حافظه نمایش داده می‌شوند (اسکرول روان‌تر)", "sensor", trailing = Switch(kv.bool("perf.cache", true)) { kv.put("perf.cache", it); Ui.renderCache = it }),
            ListItem("حالت سبک (Lite)", "بدون درخشش، سایه و ذرات", "sensor", trailing = Switch(kv.bool("ui.lite", true)) { kv.put("ui.lite", it); app.restyle() }),
            ListItem("نرخ تازه‌سازی ۱۲۰ هرتز", "روان‌تر، ولی مصرف باتری بیشتر", "eye", trailing = Switch(s.highRefresh) { s.highRefresh = it; app.host.applyFont() }),
            ListItem("تمام‌صفحه", "نوار وضعیت و ناوبری پنهان؛ با کشیدن از لبه موقتاً دیده می‌شوند", "eye", trailing = Switch(s.fullscreen) { s.fullscreen = it; app.host.applyFont() }))
        return out
    }
}

// ---------------------------------------------------------------------------------------------- پشتیبان، بازنشانی و چیدمان
object BackupPage : FPage() {
    override fun content(app: NojumApp): List<Node> {
        val kv = app.s.kv; val s = app.s; val out = ArrayList<Node>()
        out += FW.card(FW.title("پشتیبان‌گیری", "همه‌ی تنظیمات، یادداشت‌ها، رویدادها، اقساط و حساب‌ها در یک فایل JSON"),
            Button("ذخیره‌ی فایل پشتیبان", "plus") { if (!app.host.action("backupExport", V6Hooks.backup(kv))) app.toast("${Fa.d(kv.keys().size)} مورد آماده‌ی پشتیبان") },
            Button("بازیابی از فایل", "convert", filled = false) { if (!app.host.action("backupImport")) app.toast("در گوشی اجرا کنید") })
        // v13.1.2: the old launch sheet «انتقال از نسخه‌ی قبلی» lives here now (never shown at start)
        out += FW.card(FW.title("انتقال از نسخه‌ی قبلی", "اگر نسخه‌ی قبلی تقویم نجومی روی این گوشی نصب است، این نسخه جدا نصب شده و داده‌های آن را ندارد"),
            Label("۱. در نسخه‌ی قبلی: تنظیمات › پشتیبان › «ذخیره‌ی فایل پشتیبان».\n۲. این‌جا «بازیابی از فایل» را بزنید.\n۳. سپس نسخه‌ی قبلی را حذف کنید تا اعلان تاریخ و اذان دو بار نیاید.", 14f, Theme.TEXT2),
            Button("بازیابی از فایل", "convert", filled = true) { if (!app.host.action("backupImport")) app.toast("در گوشی اجرا کنید") })
        out += FW.card(FW.title("بازنشانی"),
            Button("بازنشانی تنظیمات (داده‌های شخصی می‌ماند)", "convert", filled = false) { Feat.showDialog(app, Dialog("بازنشانی تنظیمات؟", Label("ظاهر، اعلان‌ها، تقویم و ویجت‌ها به حالت پیش‌فرض برمی‌گردند. یادداشت‌ها، رویدادها، اقساط، حساب‌ها و مکان حفظ می‌شوند.", 13f, Theme.TEXT2), listOf("بازنشانی" to { V6Hooks.reset(kv, false); app.restyle(); app.host.rescheduleAlerts(); app.toast("بازنشانی شد") }, "انصراف" to {}))) },
            Button("پاک کردن همه‌چیز", "convert", filled = false) { Feat.showDialog(app, Dialog("همه‌چیز پاک شود؟", Label("همه‌ی تنظیمات و داده‌های شخصی پاک می‌شوند و برنامه مثل روز اول می‌شود. پیش از آن پشتیبان بگیرید.", 13f, Theme.RED), listOf("پاک کن" to { V6Hooks.reset(kv, true); app.restyle(); app.host.rescheduleAlerts() }, "انصراف" to {}))) })
        // home cards order
        val order = TodayCards.order(s); val hidden = TodayCards.hidden(s)
        out += FW.card(listOf<Node>(FW.title("چیدمان کارت‌های صفحه‌ی اول", "بالا/پایین و نمایش")) + order.mapIndexed { i, id -> Row(listOf(
            ListItem(TodayCards.names[id] ?: id, null, "chevron", trailing = Switch(id !in hidden) { on -> s.homeHidden = (if (on) hidden - id else hidden + id).joinToString(","); app.restyle() }),
            FW.pills(listOf("بالا" to { if (i > 0) { val l = order.toMutableList(); l.removeAt(i); l.add(i - 1, id); s.homeOrder = l.joinToString(","); app.restyle(); refresh() } }, "پایین" to { if (i < order.size - 1) { val l = order.toMutableList(); l.removeAt(i); l.add(i + 1, id); s.homeOrder = l.joinToString(","); app.restyle(); refresh() } }))),
            floatArrayOf(2.6f, 1f), gap = 4f) as Node }, gap = 4f)
        return out
    }
}

// ---------------------------------------------------------------------------------------------- باتری و صفحه‌ی قفل
object BatteryPage : FPage() {
    private var brand = 0
    val BRANDS = listOf(
        "سامسونگ One UI" to "۱. تنظیمات › برنامه‌ها › تقویم نجومی › باتری › «نامحدود».\n۲. تنظیمات › مراقبت از دستگاه/باتری › محدودیت‌های مصرف پس‌زمینه › «برنامه‌های هرگز در حالت خواب» › افزودن تقویم نجومی.\n۳. «خواباندن برنامه‌های استفاده‌نشده» را برای این برنامه خاموش کنید.\n۴. تنظیمات › برنامه‌ها › دسترسی ویژه › «هشدارها و یادآوری‌ها» › روشن.\n۵. صفحه‌ی قفل و AOD › اعلان‌ها › «نمایش نمادها» برای دیدن عدد تاریخ.",
        "شیائومی / پوکو HyperOS" to "۱. تنظیمات › برنامه‌ها › مدیریت برنامه‌ها › تقویم نجومی › «شروع خودکار» روشن.\n۲. همان‌جا › صرفه‌جویی باتری › «بدون محدودیت».\n۳. در صفحه‌ی برنامه‌های اخیر، کارت برنامه را نگه دارید و «قفل» کنید.\n۴. اعلان‌ها › «نمایش روی صفحه‌ی قفل» و «اعلان شناور» را روشن کنید.\n۵. دسترسی‌های دیگر › «نمایش پنجره‌ها هنگام اجرا در پس‌زمینه» برای اذان تمام‌صفحه.",
        "گوگل پیکسل" to "۱. تنظیمات › برنامه‌ها › تقویم نجومی › مصرف باتری برنامه › «نامحدود».\n۲. همان‌جا › «مدیریت برنامه در صورت عدم استفاده» را خاموش کنید.\n۳. دسترسی ویژه‌ی برنامه › «هشدارها و یادآوری‌ها» › روشن.",
        "وان‌پلاس OxygenOS" to "۱. تنظیمات › باتری › بهینه‌سازی باتری › تقویم نجومی › «بهینه نشود».\n۲. تنظیمات › برنامه‌ها › تقویم نجومی › مصرف باتری › «اجازه‌ی فعالیت پس‌زمینه» و «راه‌اندازی خودکار» روشن.\n۳. برنامه را در فهرست اخیر قفل کنید.",
        "اوپو ColorOS / ریلمی realme UI" to "۱. تنظیمات › باتری › «مدیریت مصرف برنامه‌ها» › تقویم نجومی › «اجازه‌ی فعالیت پس‌زمینه» و «اجازه‌ی شروع خودکار» روشن.\n۲. تنظیمات › مدیریت برنامه › تقویم نجومی › «اجازه‌ی شروع خودکار».\n۳. برنامه را در فهرست اخیر قفل کنید.",
        "ویوو OriginOS / Funtouch" to "۱. i Manager › مدیریت برنامه › «شروع خودکار» › تقویم نجومی را روشن کنید.\n۲. تنظیمات › باتری › «مصرف زیاد پس‌زمینه» › اجازه به تقویم نجومی.\n۳. برنامه را در فهرست اخیر قفل کنید.",
        "هوآوی EMUI / HarmonyOS" to "۱. تنظیمات › باتری › «راه‌اندازی برنامه» › تقویم نجومی › مدیریت دستی: شروع خودکار، شروع ثانویه و اجرای پس‌زمینه را روشن کنید.\n۲. تنظیمات › برنامه‌ها › تقویم نجومی › اعلان‌ها › اجازه‌ی همه.\n۳. برنامه را در فهرست اخیر قفل کنید.",
        "آنر MagicOS" to "۱. تنظیمات › باتری › «راه‌اندازی برنامه» › تقویم نجومی › مدیریت دستی و هر سه گزینه روشن.\n۲. تنظیمات › برنامه‌ها › تقویم نجومی › باتری › «بدون محدودیت» (در صورت وجود).",
        "ناتینگ Nothing OS" to "۱. تنظیمات › برنامه‌ها › تقویم نجومی › مصرف باتری › «نامحدود».\n۲. دسترسی ویژه › «هشدارها و یادآوری‌ها» روشن.\n۳. Nothing OS نزدیک به اندروید خام است؛ همین دو گام معمولاً کافی است.",
        "موتورولا" to "۱. تنظیمات › برنامه‌ها › تقویم نجومی › باتری › «نامحدود».\n۲. تنظیمات › باتری › «باتری تطبیقی» را برای کار دقیق هشدارها بررسی کنید.\n۳. دسترسی ویژه › «هشدارها و یادآوری‌ها» روشن.",
        "سایر (اندروید خام)" to "۱. تنظیمات › برنامه‌ها › تقویم نجومی › باتری › «نامحدود» یا «بهینه نشود».\n۲. دسترسی ویژه › «هشدارها و یادآوری‌ها» روشن.\n۳. اعلان‌ها روشن و کانال «اذان» با اهمیت بالا.")
    override fun content(app: NojumApp): List<Node> {
        val kv = app.s.kv; val out = ArrayList<Node>()
        out += FW.hero("باتری و اجرای پس‌زمینه", "برای اذان، اعلان‌ها و ویجت‌های دقیق، برنامه نباید «خوابانده» شود", "sensor", Theme.GREEN)
        out += FW.card(FW.title("دسترسی‌های لازم (همه‌ی گوشی‌ها)"),
            Button("درخواست معافیت از بهینه‌سازی باتری", "check") { app.host.action("battery") },
            Button("اجازه‌ی هشدار دقیق", "bell", filled = false) { app.host.requestExactAlarm() },
            Button("تنظیمات اعلان سیستم", "bell", filled = false) { app.host.action("notifSettings") })
        // v8: guidance for every major brand (menu names differ slightly between versions)
        out += SelChips(BRANDS.map { it.first }, brand, Theme.accent2) { brand = it; refresh() }
        val b = BRANDS[brand]
        out += FW.card(FW.title("گام‌ها روی ${b.first}", "نام منوها بسته به نسخه کمی فرق می‌کند"), Label(b.second, 13f, Theme.TEXT2, 0, 1, 1.9f))
        out += FW.card(FW.title("صفحه‌ی قفل"),
            ListItem("نمایش کامل اعلان تاریخ روی صفحه‌ی قفل", "در غیر این صورت فقط عنوان دیده می‌شود", "eye", trailing = Switch(kv.bool("notif.lock", true)) { kv.put("notif.lock", it); app.host.refreshNotification() }),
            ListItem("نمایش اذان روی صفحه‌ی قفل (تمام‌صفحه)", null, "bell", trailing = Switch(kv.int("adhan.display", 0) == 1) { kv.put("adhan.display", if (it) 1 else 0); if (it) app.host.action("fullScreenPerm") }),
            ListItem("حالت همیشه‌روشن (AOD) غنی", "ساعت، تاریخ سه‌گانه، ماه، اذان و مناسبت", "eye", chevron = true) { Feat.openFeature(app, "aod") })
        out += FW.card(FW.title("کم‌مصرف‌ترین حالت"), FW.note("حالت سبک را روشن کنید، پویانمایی فصل‌ها را خاموش کنید، اعلان ساعات سعد و نحس را بردارید و کیفیت سه‌بعدی را «متوسط» بگذارید. برنامه سرویس همیشه‌روشن ندارد و فقط در لحظه‌های لازم بیدار می‌شود.", 1),
            Button("فعال کردن حالت کم‌مصرف", "check", filled = false) { kv.put("ui.lite", true); kv.put("fx.season", 0); kv.put("notif.hourSaad", false); kv.put("notif.hourNahs", false); kv.put("notif.hourMixed", false); kv.put("gl.quality", 1); app.restyle(); app.host.rescheduleAlerts(); app.toast("حالت کم‌مصرف فعال شد") })
        return out
    }
}

// ---------------------------------------------------------------------------------------------- مرکز اعلان‌های v6
object Notif6Page : FPage() {
    val SIZE_KEYS = listOf(6, 0, 1, 2, 3, 4, 5)
    val SIZE_LABELS = listOf("خیلی کوچک", "کوچک", "معمولی", "بزرگ", "خیلی بزرگ", "درشت", "بسیار درشت")
    fun order8(kv: KV): List<String> { val all = NotifV8.ITEMS.map { it.first }
        val saved = kv.str("n8.order", "").split(',').filter { it in all }; return saved + all.filter { it !in saved } }
    /** Preview data for the merged card from the same engines the notification uses. */
    fun previewData(kv: KV): NotifV8.Data {
        val jdn = FT.todayJdn(); val j = Jalali.fromJdn(jdn); val h = HijriCache.of(jdn); val g = CalMath.jdnToGregorian(jdn); val now = Feat.now
        val c = PlaceStore.current; val z = FT.zone()
        val defP = setOf("FAJR", "SUNRISE", "DHUHR", "ASR", "SUNSET", "MAGHRIB", "ISHA", "MIDNIGHT")
        val pd = try { PrayerCalc.compute(jdn, c.lat, c.lon, c.elev, z, PrayerPrefs.settings(kv)) } catch (_: Throwable) { null }
        val ps = PRAYERS.filter { kv.bool("n8.p.${it.name}", it.name in defP) }.mapNotNull { p -> pd?.epochMillis?.get(p)?.takeIf { it != Long.MIN_VALUE }?.let { NotifV8.Prayer(p.name, NotifV8.SHORT[p.name] ?: p.titleFa, FT.hm(it, z), it) } }
        val mi = MoonNow.info(); val nx = ps.firstOrNull { it.ms > now }
        val lines = HashMap<String, String>()
        lines["moon"] = "ماه در ${Wheel.SIGNS[(Zodiac6.moon() / 30).toInt()]} · ${mi.phaseNameFa}"
        qamarRows(kv).getOrNull(1)?.let { lines["saad"] = it.first }
        kv.str("n8.wx", "").let { if (it.isNotEmpty()) lines["weather"] = it }
        kv.str("n8.fx", "").let { if (it.isNotEmpty()) lines["currency"] = it }
        val yl = Jalali.yearLength(j.year); val done = jdn - Jalali.toJdn(j.year, 1, 1) + 1
        lines["year"] = "روز ${Fa.d(done)} از ${Fa.d(yl)} سال · ${Fa.d(done * 100 / yl)}٪ گذشته · ${Fa.d(yl - done)} روز مانده"
        if (nx != null) { val m = ((nx.ms - now) / 60_000L).coerceAtLeast(0); lines["next"] = (if (m >= 60) "${Fa.d((m / 60).toInt())} ساعت و ${Fa.d((m % 60).toInt())} دقیقه" else "${Fa.d(m.toInt())} دقیقه") + " تا ${nx.label}" }
        return NotifV8.Data(Fa.d(j.day), "${DateFmt.weekday(CalMath.weekdaySat0(jdn))} · ${Fa.months[j.month - 1]} ${Fa.d(j.year)}", "${DateFmt.h(h.year, h.month, h.day)} · ${DateFmt.g(g[0], g[1], g[2])}", false,
            mi.illumination.toFloat(), mi.waxing, ps, now, V6Events.forJdn(kv, jdn).take(6).map { it.title to false }, lines, order8(kv),
            NotifV8.ITEMS.map { it.first }.filter { kv.bool("n8.on.$it", it in NotifV8.DEFAULT_ON) }.toSet(), c.name)
    }
    fun itemOrder(kv: KV): List<String> { val all = TYPES.map { it.first }
        val saved = kv.str("n6.order", "").split(',').filter { it in all }; return saved + all.filter { it !in saved } }
    val TYPES = listOf("n6.date" to "تاریخ امروز (دائمی)", "n6.events" to "مناسبت‌های امروز", "n6.prayer" to "اوقات شرعی (ستونی)", "n6.qamar" to "قمر در عقرب و سعد و نحس")
    val PRAYERS = listOf(PrayerTime.IMSAK, PrayerTime.FAJR, PrayerTime.SUNRISE, PrayerTime.DHUHR, PrayerTime.ASR, PrayerTime.SUNSET, PrayerTime.MAGHRIB, PrayerTime.ISHA, PrayerTime.MIDNIGHT)
    fun prayerOn(kv: KV, p: PrayerTime) = kv.bool("n6.p.${p.name}", p in setOf(PrayerTime.FAJR, PrayerTime.DHUHR, PrayerTime.MAGHRIB))
    fun style(kv: KV) = NotifArt6.St(kv.int("n6.style", 0), kv.int("notif.align", 0), NotifArt6.sizeOf(kv.int("notif.size", 1)), Theme.accent, NotifArt6.darkOf(kv.int("n6.dark", 2)), kv.bool("n6.mark", false))
    /** Prayer columns for today (shared with the preview). */
    fun prayerCols(kv: KV): Pair<List<Pair<String, String>>, Int> {
        val c = PlaceStore.current; val z = FT.zone(); val jdn = FT.todayJdn(); val pd = PrayerCalc.compute(jdn, c.lat, c.lon, c.elev, z, PrayerPrefs.settings(kv))
        val sel = PRAYERS.filter { prayerOn(kv, it) }; val now = Feat.now
        return sel.map { it.titleFa to (pd.epochMillis[it]?.let { t -> FT.hm(t, z) } ?: "—") } to sel.indexOfFirst { (pd.epochMillis[it] ?: 0L) > now }
    }
    /** Real values of today for the standard-notification preview. */
    fun previewStd(kv: KV): NotifStd.Data {
        val jdn = FT.todayJdn(); val j = Jalali.fromJdn(jdn); val h = HijriCache.of(jdn); val g = CalMath.jdnToGregorian(jdn)
        val (cols3, nx) = prayerCols6(kv); val cols = cols3.map { it.first to it.second }
        val wd = DateFmt.weekday(CalMath.weekdaySat0(jdn))
        val left = if (nx >= 0) ((cols3[nx].third - Feat.now) / 1000L).coerceAtLeast(0) else 0L
        val cdText = if (nx >= 0) "تا ${cols[nx].first}: " + Fa.d((left / 3600).toInt()) + ":" + Fa.two(((left / 60) % 60).toInt()) + ":" + Fa.two((left % 60).toInt()) else ""
        return NotifStd.Data("$wd ${DateFmt.j(j.year, j.month, j.day)}".trim(), "${DateFmt.h(h.year, h.month, h.day)} · ${DateFmt.g(g[0], g[1], g[2])}", cols, nx,
            cdText, listOf(ir.nojum.calendar.gfx.data.Terms.plain("ماه در ${Wheel.SIGNS[(Zodiac6.moon() / 30).toInt().coerceIn(0, 11)]}")) +
            V6Events.forJdn(kv, jdn).take(2).map { it.title })
    }
    fun prayerCols6(kv: KV): Pair<List<Triple<String, String, Long>>, Int> {
        val c = PlaceStore.current; val z = FT.zone(); val pd = PrayerCalc.compute(FT.todayJdn(), c.lat, c.lon, c.elev, z, PrayerPrefs.settings(kv))
        val sel = listOf(PrayerTime.FAJR, PrayerTime.SUNRISE, PrayerTime.DHUHR, PrayerTime.MAGHRIB, PrayerTime.ISHA, PrayerTime.MIDNIGHT); val now = Feat.now
        return sel.map { Triple(NotifV8.SHORT[it.name] ?: it.titleFa, pd.epochMillis[it]?.let { t -> FT.hm(t, z) } ?: "—", pd.epochMillis[it] ?: 0L) } to sel.indexOfFirst { (pd.epochMillis[it] ?: 0L) > now }
    }
    /** v12.0.11: today's real model for the live preview (same Notif13.build the phone posts). */
    fun model13(kv: KV): Notif13.Model {
        val c = PlaceStore.current
        val t = ir.nojum.calendar.gfx.data.Providers.today.today(Feat.now, c.lat, c.lon, FT.zone().id)
        val (cols, _) = prayerCols6(kv)
        Notif13.zone = FT.zone()
        return Notif13.build(kv, t, cols.filter { it.third > 0L }.map { Triple(it.first, it.first, it.third) }, Feat.now, "")
    }
    override fun content(app: NojumApp): List<Node> {
        val kv = app.s.kv; val out = ArrayList<Node>()
        fun ch(k: String, v: Any) { kv.put(k, v); app.host.refreshNotification(); refresh() }
        val c = Notif13.cfg(kv); val m = try { model13(kv) } catch (_: Throwable) { null }
        out += FW.hero("اعلان تاریخ", "هر تغییر همان لحظه روی اعلان اعمال می‌شود", "bell", Theme.accent)
        // v13.1.2: system text (default) reads on every shade; the picture card is an option with its own opaque background
        out += FW.card(FW.title("شیوه‌ی نمایش اعلان‌ها", "«متن سیستمی» رنگ نوشته را خود گوشی تعیین می‌کند و در سایه‌ی روشن، تیره و شیشه‌ای همیشه خواناست"),
            Seg(listOf("متن سیستمی (خوانا)", "نمایش تصویری"), kv.int("notif.render", 0)) { ch("notif.render", it); app.host.rescheduleAlerts() })
        if (m != null) {
            out += FW.title("پیش‌نمایش زنده", "بسته و باز — همان تصویری که روی گوشی رسم می‌شود")
            for (exp in listOf(false, true)) out += object : Node() {
                override fun measure(width: Float): Float { w = width; val g = Measure.g; h = (if (g == null) (if (exp) 300f else 90f) else Notif13.preview(g, width, c, m, Notif13.pal(c, !Theme.isLight, Theme.accent), exp, false)) + 8f; return h }
                override fun draw(g: G2) { Notif13.preview(g, w, c, m, Notif13.pal(c, !Theme.isLight, Theme.accent), exp) }
            }
        }
        out += FW.card(FW.title("ظاهر"),
            FW.title("چیدمان"), SelChips(Notif13.LAYOUTS, c.layout) { ch("nt.layout", it) },
            FW.title("رنگ زمینه‌ی کارت", "رنگ‌دار = کارت جدا و ثابت؛ «رنگ خود گوشی» ممکن است در اندروید ۱۶ با هشدارها گروه شود"), SelChips(Notif13.BG_NAMES, c.bg) { ch("nt.bg", it) },
            FW.title("قلم"), SelChips(Notif13.FONTS, c.font) { ch("n12.font", it) },
            FW.title("اندازه‌ی متن"), SelChips(Notif13.SIZE_NAMES, Notif13.SIZES.indexOfFirst { kotlin.math.abs(it - c.k) < .02f }.let { if (it < 0) 2 else it }) { ch("n12.size", Notif13.SIZES[it]) },
            FW.title("چینش"), SelChips(Notif13.ALIGNS, c.align) { ch("n12.align", it) })
        fun sw(t: String, sub: String?, k: String, def: Boolean, icon: String = "bell") = ListItem(t, sub, icon, trailing = Switch(kv.bool(k, def)) { kv.put(k, it); app.host.refreshNotification(); refresh() })
        out += FW.card(FW.title("محتوا"),
            sw("نام روز هفته", null, "notif.weekday", true, "calendar"),
            sw("تاریخ شمسی", null, "notif.cal.j", true, "calendar"), sw("تاریخ قمری", null, "notif.cal.h", true, "calendar"), sw("تاریخ میلادی", null, "notif.cal.g", true, "calendar"),
            FW.title("تقویم اصلی (سطر اول)"), SelChips(listOf("شمسی", "قمری", "میلادی"), c.primary) { ch("notif.primary", it) },
            sw("اوقات شرعی (۶ خانه)", null, "notif.prayerRow", true, "clock"),
            sw("سعد و نحس امروز (مکارم، با منبع) و ساعت جاری", "تفسیر سنتی، با برچسب", "nt.verdict", true, "star"),
            sw("ماه (برج، شکل و درصد روشنایی)", null, "notif.moon", true, "moon"), sw("مناسبت‌های امروز", null, "notif.occasion", true, "calendar"),
            sw("روزشمار شخصی", null, "notif.countdown", true, "clock"), sw("طلوع، ظهر و غروب", null, "notif.sun", false, "sun"),
            sw("قرمز برای روز تعطیل", null, "notif.holidayRed", true, "calendar"))
        out += FW.card(FW.title("شمارش معکوس زنده (کرنومتر)", "خاموش: فقط «بعدی: مغرب ساعت ۱۷:۲۸» بدون عدد در حال تغییر"),
            sw("نمایش کرنومتر تا اذان بعدی", "ساعت سیستم آن را می‌شمارد؛ گوشی را بیدار نمی‌کند", "nt.chrono", false, "clock"))
        // #132: tomorrow's prayer times late at night (on/off + trigger)
        val tm = kv.int("notif.tmrw", 1)
        out += FW.card(FW.title("اوقات شرعیِ فردا در شب", "پس از این لحظه ردیف اوقات، زمان‌های فردا را نشان می‌دهد و «اوقات شرعیِ فردا» کنار تاریخ می‌آید"),
            SelChips(listOf("خاموش", "پس از نیمه‌شب شرعی", "پس از عشا", "پس از مغرب", "ساعت دلخواه"), tm.coerceIn(0, 4)) { ch("notif.tmrw", it) },
            *(if (tm == 4) arrayOf<Node>(FW.title("از ساعت"), SelChips((18..23).map { Fa.d(it) + ":۰۰" }, (kv.int("notif.tmrwHour", 22) - 18).coerceIn(0, 5)) { ch("notif.tmrwHour", 18 + it) }) else emptyArray()))
        out += FW.card(FW.title("ماندگاری اعلان", "برای شیائومی/پوکو (پاک‌کردن همه) و راه‌اندازی دوباره‌ی گوشی"),
            sw("اعلان ماندگار (سرویس پیش‌زمینه)", "پس از «پاک کردن همه» و راه‌اندازی دوباره برمی‌گردد؛ کاری در پس‌زمینه انجام نمی‌دهد", "nt.fgs", false, "battery"),
            FW.note("روی شیائومی/پوکو: «شروع خودکار» را روشن کنید، صرفه‌جویی باتری را «بدون محدودیت» بگذارید و کارت برنامه را در «اخیر» قفل کنید. بدون این‌ها سیستم ممکن است برنامه را کامل ببندد.", 1),
            Button("باز کردن «شروع خودکار» این گوشی", "check") { app.host.action("oem", "") },
            Button("راهنمای کامل باتری برای هر برند", "battery", filled = false) { Feat.openFeature(app, "battery") })
        out += FW.card(FW.title("بیشتر"),
            ListItem("هشدارها (ساعت سعد و نحس، قمر در عقرب، اذان، …)", "قلم، اندازه، چینش و صدای هر نوع", "bell", chevron = true) { app.openFeature("notifs") },
            ListItem("نوار وضعیت", "عدد روز و نمادهای بیشتر", "bell", chevron = true) { app.openFeature("statusbar") },
            ListItem("قالب تاریخ", null, "calendar", chevron = true) { app.openFeature("datetpl") })
        out += FW.card(FW.title("هشدارها و اذان"), ListItem("نمایش اذان", if (kv.int("adhan.display", 0) == 1) "تمام‌صفحه (روی صفحه‌ی قفل)" else "اعلان بازشو", "bell", trailing = Switch(kv.int("adhan.display", 0) == 1) { kv.put("adhan.display", if (it) 1 else 0); if (it) app.host.action("fullScreenPerm"); refresh() }),
            ListItem("اذان‌گو و صدا", null, "bell", chevron = true) { Feat.openFeature(app, "adhan") }, ListItem("روش‌های محاسبه‌ی اوقات", null, "clock", chevron = true) { Feat.openFeature(app, "prayerset") },
            ListItem("آیکون تاریخ در نوار وضعیت", null, "bell", chevron = true) { Feat.openFeature(app, "statusicon") }, ListItem("باتری و صفحه‌ی قفل", null, "sensor", chevron = true) { Feat.openFeature(app, "battery") })
        return out
    }
    @Volatile private var qCache: List<Pair<String, Int>>? = null; @Volatile private var qAt = 0L; @Volatile private var qKey = ""; @Volatile private var qBusy = false
    /** Cached 30 s: the Moon-in-Scorpio search is far too heavy to run every frame. */
    fun qamarRows(kv: KV): List<Pair<String, Int>> {
        val now = Feat.now; val key = "${kv.int("n6.qmode", 0)}|${kv.bool("n6.qhour", true)}"
        val c = qCache
        if (c != null && now - qAt < 60_000L && key == qKey) return c
        if (!qBusy) { qBusy = true; Feat.bg("qrows") { try { qCache = qamarRows0(kv); qAt = Feat.now; qKey = key } finally { qBusy = false; root?.invalidateAsync() } } }   // v8: off the UI thread
        return c ?: listOf("در حال محاسبه‌ی قمر در عقرب…" to Theme.TEXT3)
    }
    fun qamarRows0(kv: KV): List<Pair<String, Int>> {
        val now = Feat.now; val out = ArrayList<Pair<String, Int>>()
        try { val mode = kv.int("n6.qmode", 0)
            val sm = if (mode == 2) ScorpioMode.CONSTELLATION else ScorpioMode.SIGN; val ay = if (mode == 1) ir.nojum.calendar.astro.Ayanamsa.LAHIRI else ir.nojum.calendar.astro.Ayanamsa.NONE
            val c = MoonInScorpio.current(now, sm, ay)
            if (c != null) out += "قمر در عقرب تا ${FT.jNoYear(FT.jdnOf(c.endMs))} ساعت ${FT.hm(c.endMs)}" to Theme.RED
            else { val n = MoonInScorpio.next(now, sm, ay); out += "قمر در عقرب بعدی: ${FT.jNoYear(FT.jdnOf(n.startMs))} ساعت ${FT.hm(n.startMs)}" to FW.BLUE } } catch (_: Throwable) {}
        // v12.2: unsourced day verdict removed
        if (kv.bool("n6.qhour", true)) try { val hr = hoursAt(now).firstOrNull { now >= it.start && now < it.end }
            if (hr != null) out += "ساعت ${hr.planet.fa} تا ${FT.hm(hr.end)}" to FW.planetColor(hr.planet) } catch (_: Throwable) {}
        return out
    }
}
/** Planetary hours of the planetary day containing [now] (before sunrise it is still yesterday's day). */
// review 3-M3: the cache is keyed by place + zone (a city change no longer keeps the old city's hours) and published atomically
// (read from the notification worker and the UI thread)
@Volatile private var hCache: Pair<String, List<ir.nojum.calendar.ikh.PlanetaryHour>> = "" to emptyList()
fun hoursAt(now: Long): List<ir.nojum.calendar.ikh.PlanetaryHour> {
    val c = PlaceStore.current; val key = "${c.lat},${c.lon},${FT.zone().id}"
    hCache.let { (k, l) -> if (k == key && l.size == 24 && now >= l[0].start && now < l[23].end) return l }
    return hoursAt0(now).also { hCache = key to it }
}
private fun hoursAt0(now: Long): List<ir.nojum.calendar.ikh.PlanetaryHour> {
    val d = FT.localDate(FT.jdnOf(now)); val sd = SunDays.of(d); val use = if (sd != null && now < sd.sunrise) SunDays.of(d.minusDays(1)) else sd
    return try { use?.let { PlanetaryHours.hours(it) } ?: emptyList() } catch (_: Exception) { emptyList() }
}
object Zodiac6 { @Volatile private var v = 0.0; @Volatile private var at = 0L
    fun moon(): Double { val n = Feat.now; if (n - at < 20_000L) return v; v = ir.nojum.calendar.ikh.Zodiac.norm(Ephemeris.position(AB.MOON, n, false).lonDeg); at = n; return v } }

// ---------------------------------------------------------------------------------------------- تنظیمات اوقات شرعی
object PrayerSetPage : FPage() {
    var lat = ""; var lon = ""
    override fun content(app: NojumApp): List<Node> {
        val kv = app.s.kv; val out = ArrayList<Node>()
        fun ch(k: String, items: List<String>, def: Int = 0) = SelChips(items, kv.int(k, def), Theme.accent, 12f) { kv.put(k, it); if (k == "prayer.asr") kv.put("prayer.hanafi", it == 4); app.applyPrefs(); app.restyle(); app.host.rescheduleAlerts(); refresh() }
        out += FW.card(FW.title("روش محاسبه"), ch("prayer.method", SettingsScreen.prayerMethods))
        out += FW.card(FW.title("مذهب در وقت عصر"), ch("prayer.asr", PrayerPrefs.ASR, if (kv.bool("prayer.hanafi", false)) 4 else 0),
            FW.note("جعفری، شافعی، مالکی و حنبلی: سایه‌ی شاخص برابر طول آن (به‌اضافه‌ی سایه‌ی ظهر). حنفی: دو برابر طول شاخص.", 1))
        out += FW.card(FW.title("عشاء و شفق"), ch("prayer.ishaA", PrayerPrefs.ISHA), FW.note("شفق احمر (سرخی مغرب) نزدیک ۱۴ تا ۱۵ درجه و شفق ابیض (سفیدی) نزدیک ۱۷ تا ۱۸ درجه زیر افق از بین می‌رود.", 1))
        out += FW.card(FW.title("زاویه‌ی فجر"), ch("prayer.fajrA", PrayerPrefs.FAJR))
        out += FW.card(FW.title("عرض‌های بالا"), ch("prayer.highlat", PrayerPrefs.HIGHLAT), FW.title("امساک پیش از اذان صبح"),
            Slider(kv.int("prayer.imsak", 10).toFloat(), 0f, 20f, 1f, format = { Fa.d(it.toInt()) + " دقیقه" }) { kv.put("prayer.imsak", it.toInt()); app.applyPrefs() })
        val c = PlaceStore.current
        if (lat.isEmpty()) { lat = FT.num(c.lat, 4).replace('٫', '.'); lon = FT.num(c.lon, 4).replace('٫', '.') }
        out += FW.card(FW.title("مختصات دستی", "برای جایی که در فهرست نیست"), Row(listOf(numField(app, "عرض جغرافیایی", lat) { lat = it }, numField(app, "طول جغرافیایی", lon) { lon = it }), gap = 8f),
            Button("ثبت این مختصات به‌عنوان مکان", "pin") { val la = FInput.parse(lat); val lo = FInput.parse(lon)
                if (la == null || lo == null || abs(la) > 90 || abs(lo) > 180) { app.toast("مختصات نامعتبر است"); return@Button }
                PlaceStore.set(PlaceStore.Cur(0, "مختصات دستی", "${FT.num(la, 3)}، ${FT.num(lo, 3)}", la, lo, 0.0, ir.nojum.calendar.places.PlaceDb.zoneFor(la, lo) ?: c.tz, ir.nojum.calendar.places.PlaceDb.countryAt(la, lo) ?: c.countryCode) /* review 3-L12: zone of the coordinates, not of the previous place */); app.restyle(); app.host.rescheduleAlerts(); app.toast("مکان ثبت شد") })
        out += ListItem("اوقات دو شهر کنار هم", null, "clock", chevron = true) { Feat.openFeature(app, "prayer2") }
        return out
    }
}

// ---------------------------------------------------------------------------------------------- v6 home cards
object HomeCards6 {
    private val cardFx = SeasonParticles()
    fun install() {
        HomeHooks.extra["remain"] = { a -> RemainingPage.homeCard(a) }
        HomeHooks.extra["clock6"] = { a -> GlassCard(Custom(170f) { g, w, h -> val z = FT.zdt(Feat.now); val kv = a.s.kv
            ClockArt6.analog(g, 86f, h / 2, 72f, z.hour, z.minute, z.second + z.nano / 1e9f, kv.int("clock6.analog", 0), Theme.accent)
            g.glowText(DateFmt.time(z.hour, z.minute), w - 6f, 50f, 34f, Theme.TEXT, C.a(Theme.accent, .5f), 10f, 1, 2)
            g.text(FT.jLong(FT.todayJdn()), w - 6f, 92f, 13f, Theme.TEXT2, 1, 0); g.text(PlaceStore.current.name, w - 6f, 118f, 12f, Theme.TEXT3, 1, 0); Ui.second()   // v12.4: home clock card ticks at 1 Hz (was a vsync loop forever)
        }, pad = 12f, onTap = { Feat.openFeature(a, "clocks6") }) }
        HomeHooks.extra["hourring"] = { a -> GlassCard(Custom(120f) { g, w, h ->
            val now = Feat.now; val hrs = hoursAt(now)
            val cur = hrs.firstOrNull { now >= it.start && now < it.end }; val cx = 60f; val cy = h / 2
            if (hrs.size == 24) { val t0 = hrs[0].start; val span = (hrs[23].end - t0).toFloat()
                for (ph in hrs) { val a0 = -90f + (ph.start - t0) / span * 360f; val sw = (ph.end - ph.start) / span * 360f; g.strokeArc(cx, cy, 44f, a0, sw - 1f, if (ph === cur) 14f else 9f, C.a(FW.planetColor(ph.planet), if (ph === cur) 1f else .45f), false) }
                val ang = Math.toRadians((-90f + (now - t0) / span * 360f).toDouble()); g.circle(cx + 44f * cos(ang).toFloat(), cy + 44f * sin(ang).toFloat(), 4f + sin(Ui.now / 300.0).toFloat(), -1) }
            if (cur != null) { g.text("ساعت ${cur.planet.fa}", w - 4f, 30f, 17f, FW.planetColor(cur.planet), 1, 2); g.text(if (cur.isDay) "ساعت روز" else "ساعت شب", w - 4f, 58f, 13f, Theme.TEXT, 1, 1); g.text("تا ${FT.hm(cur.end)} · ${FT.dur(cur.end - now)} مانده", w - 4f, 84f, 11.5f, Theme.TEXT3, 1, 0) }
            Ui.ambient()
        }, pad = 12f, onTap = { Feat.openFeature(a, "hourwheel") }) }
        HomeHooks.extra["qamar6"] = { a -> GlassCard(Custom(92f) { g, w, h ->
            val rows = Notif6Page.qamarRows(a.s.kv).take(3); var y = 20f
            for ((t, c) in rows) { g.circle(w - 8f, y, 4f, c); g.text(g.ellip(t, w - 24f, 13f), w - 20f, y, 13f, Theme.TEXT, 1, 0); y += 26f }
            val pulse = (sin(Ui.now / 500.0) * .5 + .5).toFloat(); g.radial(24f, h / 2, 22f + pulse * 6f, intArrayOf(C.a(Theme.RED, .35f), 0x00000000)); Icons.draw(g, "moon", 24f, h / 2, 22f, Theme.RED, 2f); Ui.ambient()
        }, pad = 12f, onTap = { Feat.openFeature(a, "qamar6") }) }
        HomeHooks.extra["season"] = { a -> GlassCard(Custom(150f) { g, w, h ->
            val se = SeasonFx.currentSeason(); val t = Ui.sec()
            val sky = when (se) { 0 -> intArrayOf(0xFF6FB6FF.toInt(), 0xFFFFD9E8.toInt()); 1 -> intArrayOf(0xFF2E86DE.toInt(), 0xFFFFE29A.toInt()); 2 -> intArrayOf(0xFF4A3B5C.toInt(), 0xFFE8A86B.toInt()); else -> intArrayOf(0xFF27364F.toInt(), 0xFFB8C9DE.toInt()) }
            g.save(); g.clipRRect(0f, 0f, w, h, 18f); g.gradRRect(0f, 0f, w, h, 0f, 0f, 0f, 0f, h, sky)
            val sx = w * .2f + sin(t * .05f) * 10f; g.radial(sx, 40f, 46f, intArrayOf(0xCCFFF6DA.toInt(), 0x00FFF6DA)); g.circle(sx, 40f, 16f, 0xFFFFF3C4.toInt())
            val hill = Path2().moveTo(0f, h).lineTo(0f, h * .7f).cubicTo(w * .3f, h * .5f, w * .6f, h * .85f, w, h * .62f).lineTo(w, h).close(); g.fillPath(hill, when (se) { 0 -> 0xFF4CAF50.toInt(); 1 -> 0xFF8BC34A.toInt(); 2 -> 0xFF8D5524.toInt(); else -> 0xFFE8EEF5.toInt() })
            for (k in 0 until 3) { val tx = w * (.55f + k * .14f); val ty = h * .7f; g.rect(tx - 2f, ty - 6f, 4f, 22f, 0xFF4E342E.toInt())
                g.circle(tx, ty - 14f, 15f, when (se) { 0 -> 0xFFF8BBD0.toInt(); 1 -> 0xFF2E7D32.toInt(); 2 -> 0xFFE65100.toInt(); else -> 0xFFFFFFFF.toInt() }) }
            cardFx.draw(g, w, h, se)
            g.text(listOf("بهار", "تابستان", "پاییز", "زمستان")[se], w - 14f, 26f, 18f, -1, 1, 2); g.text(FT.jLong(FT.todayJdn()), w - 14f, 50f, 12f, 0xDDFFFFFF.toInt(), 1, 0)
            g.restore(); Ui.ambient()
        }, pad = 0f, onTap = { Feat.openFeature(a, "graphics") }) }
    }
}

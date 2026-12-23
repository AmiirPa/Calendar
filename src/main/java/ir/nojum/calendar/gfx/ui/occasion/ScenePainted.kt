package ir.nojum.calendar.gfx.ui.occasion

import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

/**
 * v13.1.6 — painted shrine scenes for the births and martyrdoms that had no dedicated scene (they shared the generic
 * «mawlid» flowers or the Karbala mourning scene). Each [ShrineSpec] is one occasion: its shrine painting (night for dark,
 * day for light; mourning paintings are night only), title, subtitle and mood.
 *
 * All paintings are 1376×768 with the same symmetric framing (dome centred behind the iwan, two minarets at u≈467 / 908,
 * upper 40 % sky), so one live layer fits them all:
 *  - festive: twinkling stars, dome light sweep + sparkles, pulsing minaret balconies, two chasing bulb strings, swaying
 *    lanterns, fireworks on both sides, confetti, rising motes;
 *  - mourning: no festive motion — slow breathing dome light, flickering candle glows on the courtyard, drifting mist,
 *    slowly rising embers, a soft pulse on the crescent / stars, a black pennant on each minaret.
 */
class ShrineSpec(
    val key: String, val night: String, val day: String?, val mourning: Boolean,
    val title: (DayCtx) -> String, val sub: (DayCtx) -> String,
    /** dome left / right / top / base in painting pixels */
    val dL: Float = 580f, val dR: Float = 800f, val dT: Float = 212f, val dB: Float = 355f,
    val minU0: Float = 467f, val minU1: Float = 908f, val balV: Float = 250f, val tipV: Float = 125f,
    /** dome sweep / glow tint */
    val domeTint: Int = 0xFFFFF6D8.toInt(), val topRowNight: Int, val topRowDay: Int = topRowNight,
    /** v13.1.6: more domes (Kadhimiya has two): extra L, R, T, B quads in painting pixels, swept / lit like the main one */
    val extraDomes: FloatArray? = null,
    /** false = no shrine geometry (monument, landscape, cemetery): no dome light, minaret glows, bulb strings or pennants */
    val shrine: Boolean = true,
    /** extra live effects ([FX_WATER] …) */
    val fx: Int = 0,
    /** flickering point lights (u, v, radius) in painting pixels — flare stacks, lamps */
    val lights: FloatArray? = null,
    /** festive palette for fireworks / confetti (default gold, green, cream, pink) */
    val palette: IntArray? = null,
    /** y band (v0, v1) of the courtyard for candles / water shimmer */
    val floorV0: Float = 705f, val floorV1: Float = 760f,
    /** water channel (uL0, uR0 at v0 → uL1, uR1 at v1) for [FX_WATER] */
    val water: FloatArray? = null)

const val FX_WATER = 1; const val FX_RAYS = 2; const val FX_DOVES = 4; const val FX_CRIMSON = 8; const val FX_PETALS = 16
const val FX_NO_CONFETTI = 512; const val FX_NO_FIREWORKS = 32; const val FX_NO_LANTERNS = 64; const val FX_SMOKE = 128; const val FX_BIRDS = 256

object Shrines {
    val NAJAF_MOURN = ShrineSpec("najaf-m", "occ/najaf_mourn.webp", null, true,
        { c -> if (c.hd == 19) "ضربت خوردن امیرالمؤمنین علی (ع)" else "شهادت امیرالمؤمنین علی (ع)" }, { _ -> "لیالی قدر · التماس دعا" },
        topRowNight = 0xFF050A14.toInt())
    val MASHHAD = ShrineSpec("mashhad", "occ/mashhad_night.webp", "occ/mashhad_day.webp", false,
        { _ -> "ولادت امام رضا (ع)" }, { _ -> "میلاد هشتمین امام مبارک" }, dL = 575f, topRowNight = 0xFF071320.toInt(), topRowDay = 0xFFBEDBE1.toInt())
    val MASHHAD_MOURN = ShrineSpec("mashhad-m", "occ/mashhad_mourn.webp", null, true,
        { _ -> "شهادت امام رضا (ع)" }, { _ -> "السلام علیک یا علی بن موسی الرضا" }, dL = 575f, topRowNight = 0xFF060E19.toInt())
    val MEDINA = ShrineSpec("medina", "occ/medina_night.webp", "occ/medina_day.webp", false,
        { c -> if (c.hd == 17) "میلاد پیامبر اکرم (ص) و امام صادق (ع)" else "هفتهٔ وحدت" },
        { c -> if (c.hd == 17) "میلاد نور مبارک" else "میلاد پیامبر اکرم (ص)" },
        dL = 595f, dR = 785f, dT = 215f, tipV = 85f, domeTint = 0xFFE8FFF0.toInt(), topRowNight = 0xFF05121F.toInt(), topRowDay = 0xFFAFCFDE.toInt())
    val MEDINA_FATEMEH = ShrineSpec("medina-f", "occ/medina_night.webp", "occ/medina_day.webp", false,
        { _ -> "ولادت حضرت فاطمه زهرا (س)" }, { _ -> "روز مادر مبارک" },
        dL = 595f, dR = 785f, dT = 215f, tipV = 85f, domeTint = 0xFFE8FFF0.toInt(), topRowNight = 0xFF05121F.toInt(), topRowDay = 0xFFAFCFDE.toInt())
    val MEDINA_MOURN = ShrineSpec("medina-m", "occ/medina_mourn.webp", null, true,
        { c -> when (c.hm) { 2 -> "رحلت پیامبر اکرم (ص) و شهادت امام حسن (ع)"; 10 -> "شهادت امام جعفر صادق (ع)"; 1 -> "شهادت امام سجاد (ع)"; else -> "سوگواری" } },
        { _ -> "تسلیت باد" }, dL = 595f, dR = 785f, dT = 215f, tipV = 85f, domeTint = 0xFFDFF5E6.toInt(), topRowNight = 0xFF040910.toInt())
}

/** v13.1.6 — the rest of the dedicated scenes (paintings 1376×768, AI-assisted, see assets/ATTRIBUTIONS.txt). */
object Shrines2 {
    private val NAT = intArrayOf(0xFF239F40.toInt(), 0xFFFFFFFF.toInt(), 0xFFDA0000.toInt(), 0xFFFFD24A.toInt())
    private val MED = 0xFFE8FFF0.toInt()
    // ---- festive births
    val KADHIMIYA = ShrineSpec("kadhimiya", "occ/kadhimiya_night.webp", null, false, { _ -> "ولادت امام محمد تقی (ع)" }, { _ -> "میلاد جوادالائمه مبارک" },
        dL = 540f, dR = 685f, dT = 240f, dB = 352f, extraDomes = floatArrayOf(692f, 838f, 240f, 352f), balV = 256f, tipV = 152f, topRowNight = 0xFF071320.toInt())
    val SAMARRA = ShrineSpec("samarra", "occ/samarra_night.webp", null, false, { _ -> "ولادت امام علی النقی (ع)" }, { _ -> "میلاد امام هادی مبارک" },
        dL = 533f, dR = 845f, dT = 176f, dB = 384f, balV = 248f, tipV = 136f, topRowNight = 0xFF001D26.toInt())
    val SAMARRA_ASKARI = ShrineSpec("samarra-askari", "occ/samarra_night.webp", null, false, { _ -> "ولادت امام حسن عسکری (ع)" }, { _ -> "میلاد امام یازدهم مبارک" },
        dL = 533f, dR = 845f, dT = 176f, dB = 384f, balV = 248f, tipV = 136f, topRowNight = 0xFF001D26.toInt())
    val ALI_AKBAR = ShrineSpec("ali-akbar", "occ/hussain_night.webp", null, false, { _ -> "ولادت حضرت علی‌اکبر (ع)" }, { _ -> "روز جوان مبارک" },
        dT = 216f, dB = 360f, balV = 256f, tipV = 144f, topRowNight = 0xFF001B27.toInt())
    val HUSSAIN = ShrineSpec("hussain", "occ/hussain_night.webp", null, false, { _ -> "ولادت امام حسین (ع)" }, { _ -> "روز پاسدار مبارک" },
        dT = 216f, dB = 360f, balV = 256f, tipV = 144f, topRowNight = 0xFF001B27.toInt())
    val ABBAS = ShrineSpec("abbas", "occ/abbas_night.webp", null, false, { _ -> "ولادت حضرت ابوالفضل العباس (ع)" }, { _ -> "روز جانباز مبارک" },
        dT = 216f, dB = 360f, balV = 256f, tipV = 144f, topRowNight = 0xFF07121F.toInt())
    val QOM = ShrineSpec("qom", "occ/qom_night.webp", "occ/qom_day.webp", false, { _ -> "ولادت حضرت فاطمه معصومه (س)" }, { _ -> "روز دختر مبارک" },
        dT = 214f, dB = 356f, balV = 250f, tipV = 130f, topRowNight = 0xFF022633.toInt(), topRowDay = 0xFFC1D8DE.toInt())
    val ZAYNAB = ShrineSpec("zaynab", "occ/zaynab_night.webp", null, false, { _ -> "ولادت حضرت زینب (س)" }, { _ -> "روز پرستار مبارک" },
        dL = 600f, dR = 776f, dT = 200f, dB = 320f, balV = 224f, tipV = 136f, topRowNight = 0xFF072739.toInt())
    private fun medina(key: String, t: String, sub: String) = ShrineSpec(key, "occ/medina_night.webp", "occ/medina_day.webp", false, { _ -> t }, { _ -> sub },
        dL = 595f, dR = 785f, dT = 215f, tipV = 85f, domeTint = MED, topRowNight = 0xFF05121F.toInt(), topRowDay = 0xFFAFCFDE.toInt())
    val MEDINA_BAQIR = medina("medina-baqir", "ولادت امام محمد باقر (ع)", "میلاد باقرالعلوم مبارک")
    val MEDINA_SAJJAD = medina("medina-sajjad", "ولادت امام سجاد (ع)", "میلاد زین‌العابدین مبارک")
    val MEDINA_HASAN = medina("medina-hasan", "ولادت امام حسن مجتبی (ع)", "میلاد کریم اهل‌بیت مبارک")
    val MUBAHALA = ShrineSpec("mubahala", "occ/mubahala.webp", null, false, { _ -> "روز مباهله" }, { _ -> "۲۴ ذی‌الحجه · آیهٔ مباهله" },
        shrine = false, fx = FX_RAYS or FX_DOVES or FX_NO_FIREWORKS or FX_NO_LANTERNS or FX_NO_CONFETTI, topRowNight = 0xFFC3CCC3.toInt())
    // ---- national
    val BAHMAN22 = ShrineSpec("bahman22", "occ/bahman22_night.webp", null, false, { _ -> "۲۲ بهمن" }, { _ -> "سالروز پیروزی انقلاب اسلامی" },
        shrine = false, fx = FX_NO_LANTERNS, palette = NAT, topRowNight = 0xFF010F29.toInt())
    val OIL = ShrineSpec("oil", "occ/oil_day.webp", "occ/oil_day.webp", false, { _ -> "ملی شدن صنعت نفت" }, { _ -> "۲۹ اسفند" },
        shrine = false, fx = FX_NO_FIREWORKS or FX_NO_LANTERNS or FX_NO_CONFETTI or FX_BIRDS, lights = floatArrayOf(435f, 160f, 9f, 520f, 200f, 8f),
        topRowNight = 0xFF303364.toInt())
    // ---- mourning
    val KADHIMIYA_MOURN = ShrineSpec("kadhimiya-m", "occ/kadhimiya_mourn.webp", null, true,
        { c -> if (c.hm == 11) "شهادت امام محمد تقی (ع)" else "شهادت امام موسی کاظم (ع)" },
        { c -> if (c.hm == 11) "السلام علیک یا جوادالائمه" else "السلام علیک یا باب‌الحوائج" },
        dL = 582f, dR = 690f, dT = 264f, dB = 360f, extraDomes = floatArrayOf(692f, 800f, 264f, 360f), balV = 256f, tipV = 160f, floorV0 = 650f, floorV1 = 760f, topRowNight = 0xFF040914.toInt())
    val SAMARRA_MOURN = ShrineSpec("samarra-m", "occ/samarra_mourn.webp", null, true,
        { c -> if (c.hm == 3) "شهادت امام حسن عسکری (ع)" else "شهادت امام علی النقی (ع)" }, { _ -> "سامرا · تسلیت باد" },
        dL = 517f, dR = 859f, dT = 160f, dB = 384f, balV = 248f, tipV = 160f, floorV0 = 650f, floorV1 = 760f, topRowNight = 0xFF050914.toInt())
    val ASHURA = ShrineSpec("ashura", "occ/hussain_mourn.webp", null, true, { _ -> "عاشورای حسینی" }, { _ -> "السلام علیک یا اباعبدالله" },
        dT = 216f, dB = 360f, balV = 256f, tipV = 152f, fx = FX_CRIMSON or FX_SMOKE, floorV0 = 650f, floorV1 = 760f, domeTint = 0xFFFFD8C8.toInt(), topRowNight = 0xFF1D171D.toInt())
    val TASUA = ShrineSpec("tasua", "occ/abbas_mourn.webp", null, true, { _ -> "تاسوعای حسینی" }, { _ -> "السلام علیک یا اباالفضل العباس" },
        dT = 216f, dB = 360f, balV = 256f, tipV = 152f, fx = FX_WATER, floorV0 = 680f, floorV1 = 768f, water = floatArrayOf(608f, 768f, 528f, 848f), topRowNight = 0xFF051932.toInt())
    val ARBAEEN = ShrineSpec("arbaeen", "occ/bayn_mourn.webp", null, true, { _ -> "اربعین حسینی" }, { _ -> "زیارت اربعین" },
        shrine = false, floorV0 = 600f, floorV1 = 760f, topRowNight = 0xFF29282D.toInt())
    val BAQI_MOURN = ShrineSpec("baqi-m", "occ/baqi_mourn.webp", null, true,
        { c -> if (c.hm == 10) "شهادت امام جعفر صادق (ع)" else if (c.hm == 12) "شهادت امام محمد باقر (ع)" else "شهادت امام سجاد (ع)" }, { _ -> "بقیع · تسلیت باد" },
        shrine = false, floorV0 = 700f, floorV1 = 750f, topRowNight = 0xFF060B16.toInt())
    val ZAYNAB_MOURN = ShrineSpec("zaynab-m", "occ/zaynab_mourn.webp", null, true,
        { c -> if (c.hm == 7) "وفات حضرت زینب کبری (س)" else "ماه صفر" }, { c -> if (c.hm == 7) "تسلیت باد" else "السلام علی زینب الکبری" },
        dL = 592f, dR = 784f, dT = 192f, dB = 320f, balV = 248f, tipV = 160f, floorV0 = 650f, floorV1 = 760f, topRowNight = 0xFF050A15.toInt())
    val KHORDAD = ShrineSpec("khordad", "occ/khordad_mourn.webp", null, true,
        { c -> if (c.jd == 15) "قیام ۱۵ خرداد" else "سالروز رحلت امام خمینی (ره)" }, { c -> if (c.jd == 15) "یاد شهیدان ۱۵ خرداد" else "سوگ ملی" },
        dT = 216f, dB = 360f, balV = 256f, tipV = 152f, fx = FX_PETALS, floorV0 = 690f, floorV1 = 760f, topRowNight = 0xFF171935.toInt())
}

class PaintedScene(private val sp: ShrineSpec) : SceneBase("shrine-" + sp.key) {
    private val IW = 1376f; private val IH = 768f
    private var ih = 200f; private var y0 = 0f
    private fun px(u: Float) = u / IW * W
    private fun py(v: Float) = y0 + v / IH * ih
    private fun layout() { ih = W * IH / IW; y0 = H - ih }
    private val night get() = dk || sp.day == null

    override fun background(g: G2) {
        layout()
        val row = if (night) sp.topRowNight else sp.topRowDay
        if (y0 > 0f) OA.vgrad(g, 0f, 0f, W, y0 + 2f, intArrayOf(C.mix(row, 0xFF000000.toInt(), if (night) .3f else .06f), row))
        g.image(if (night) sp.night else sp.day!!, 0f, y0, W, ih)
        if (y0 > 0f) OA.vgrad(g, 0f, y0 - .5f, W, 16f, intArrayOf(row, C.a(row, 0f)))
        // v13.1.6 perf: the dome's large soft glow is part of the static layer (at its mean brightness) — breathing it meant blending
        // ~0.5 M px per frame; the dome still lives through the light sweep, the sparkles and the minaret lights
        if (sp.shrine) { val dcx = px((domeL + domeR) / 2f); val dcy = py((sp.dT + sp.dB) / 2f); val dw = px(domeR) - px(domeL)
            if (sp.mourning) OA.glow(g, dcx, dcy, dw * .95f, C.a(sp.domeTint, .22f), .5f)
            else OA.glow(g, dcx, dcy, dw * 1.05f, C.a(sp.domeTint, if (night) .4f else .33f), .55f) }
    }

    private val dome = Path2(); private var domeKey = -1f
    private fun domePath() {
        val key = W * 1000f + y0; if (key == domeKey) return; domeKey = key
        dome.ops.clear(); dome.native = null; dome.nativeN = -1
        dome1(sp.dL, sp.dR, sp.dT, sp.dB)
        sp.extraDomes?.let { e -> var i = 0; while (i + 3 < e.size) { dome1(e[i], e[i + 1], e[i + 2], e[i + 3]); i += 4 } }
    }
    private fun dome1(l: Float, r: Float, tp: Float, bt: Float) {
        val cxu = (l + r) / 2f; val hw = (r - l) / 2f; val mid = (tp + bt) / 2f
        dome.moveTo(px(cxu - hw * .96f), py(bt)).cubicTo(px(cxu - hw * 1.05f), py(mid), px(cxu - hw * .55f), py(tp + 20f), px(cxu), py(tp))
            .cubicTo(px(cxu + hw * .55f), py(tp + 20f), px(cxu + hw * 1.05f), py(mid), px(cxu + hw * .96f), py(bt)).close()
    }
    private val domeL get() = minOf(sp.dL, sp.extraDomes?.let { it[0] } ?: sp.dL)
    private val domeR get() = maxOf(sp.dR, sp.extraDomes?.let { e -> var m = sp.dR; var i = 1; while (i < e.size) { m = maxOf(m, e[i]); i += 4 }; m } ?: sp.dR)

    override fun animate(g: G2, t: Float) {
        layout(); domePath()
        if (sp.mourning) mourn(g, t) else festive(g, t)
        extras(g, t)
        title(g, t)
    }

    // ---------------------------------------------------------------- shared
    private fun stars(g: G2, t: Float, n: Int, a0: Float) {
        for (i in 0 until n(n)) { val x = OA.hash(i * 7 + 3) * W; val y = OA.hash(i * 7 + 4) * (y0 + 95f)
            if (x > px(400f) && x < px(980f) && y > py(140f)) continue
            val a = .35f + .65f * (.5f + .5f * sin(t * (1.3f + OA.hash(i) * 2f) + i * 1.7f))
            g.circle(x, y, .55f + OA.hash(i * 7 + 5) * .7f, C.a(-1, a * a0)) }
    }
    private fun sweep(g: G2, t: Float, per: Float, a: Int) {
        val ph = OA.wrap(t, per) / 1.6f; if (ph >= 1f) return
        val x0 = px(domeL - 20f); val x1 = px(domeR + 20f); val sx = x0 + (x1 - x0) * ph
        g.save(); g.clipPath(dome)
        g.gradRRect(sx - 16f, py(sp.dT - 10f), 32f, py(sp.dB + 5f) - py(sp.dT - 10f), 0f, sx - 16f, py(sp.dT + 50f), sx + 16f, py(sp.dT + 20f),
            intArrayOf(C.a(sp.domeTint, 0f), C.a(sp.domeTint, a / 255f), C.a(sp.domeTint, 0f)))
        g.restore()
    }

    // ---------------------------------------------------------------- festive
    private fun festive(g: G2, t: Float) {
        if (night) stars(g, t, 34, .85f)
        if (sp.shrine) festiveShrine(g, t)
        if (sp.fx and FX_NO_FIREWORKS == 0) for (b in 0 until (if (pk < .5f) 2 else 4)) firework(g, t, b)
        if (sp.fx and FX_NO_LANTERNS == 0) { lantern(g, t, 20f, 26f, 0); lantern(g, t, 48f, 10f, 1); lantern(g, t, W - 48f, 10f, 2); lantern(g, t, W - 20f, 26f, 3) }
        if (sp.fx and FX_NO_CONFETTI == 0) confetti(g, t)
        for (i in 0 until n(12)) { val p = OA.wrap(OA.hash(i + 500) + t * .07f, 1f); val x = OA.hash(i + 501) * W + sin(t + i) * 6f
            halo(g, x, H - p * (H * .55f), 4f, 0xFFFFE9A8.toInt(), sin(p * 3.14f) * .8f) }
    }
    private fun pal(i: Int): Int { val p = sp.palette; return if (p != null) p[i % p.size] else fwCol[i % 4] }
    private fun confetti(g: G2, t: Float) {
        for (i in 0 until n(22)) { val sp2 = .05f + OA.hash(i + 300) * .05f; val p = OA.wrap(OA.hash(i + 301) + t * sp2, 1f)
            val x = OA.hash(i + 302) * W + sin(t * 1.3f + i) * 8f; val y = -6f + p * (H + 12f)
            val c = if (sp.palette != null) pal(i) else when (i % 3) { 0 -> 0xFFFFD24A.toInt(); 1 -> 0xFF2FBF71.toInt(); else -> if (night) 0xFFFFFFFF.toInt() else 0xFFE8505B.toInt() }
            g.save(); g.translate(x, y); g.rotate(t * (90f + i * 13f) + i * 40f); g.scale(1f, .35f + .65f * abs(sin(t * 3f + i)))
            g.rect(-1.6f, -2.4f, 3.2f, 4.8f, C.a(c, .9f * sin(p * 3.14f).coerceAtLeast(0f) + .1f)); g.restore() }
    }
    /** v13.1.6 perf: soft point light from three flat discs (no gradient shader). */
    private fun halo(g: G2, x: Float, y: Float, r: Float, c: Int, a: Float) { if (a <= .01f) return
        OA.sprite(g, 1, x, y, r, c, a) }   // v13.1.6 perf: cached 1:1 sprite (same three discs)
    private fun festiveShrine(g: G2, t: Float) {
        val dcx = px((domeL + domeR) / 2f); val dcy = py((sp.dT + sp.dB) / 2f); val dw = px(domeR) - px(domeL)
        sweep(g, t, 4.2f, if (night) 0x88 else 0x99)
        for (i in 0 until 5) { val tw = sin(t * 2.1f + i * 2.3f); if (tw < .55f) continue
            val a = (tw - .55f) / .45f; sparkle(g, px(sp.dL + 30f + OA.hash(i + 70) * (sp.dR - sp.dL - 60f)), py(sp.dT + 25f + OA.hash(i + 80) * (sp.dB - sp.dT - 45f)), 2.2f + 2.4f * a, C.a(-1, a)) }
        for (u in floatArrayOf(sp.minU0, sp.minU1)) { val k = .5f + .5f * sin(t * 2f + u)
            OA.glowS(g, px(u), py(sp.balV), 13f, 0xAAFFE28A.toInt(), .45f + .4f * k); halo(g, px(u), py(sp.tipV), 5f, 0xFFFFF0C0.toInt(), .5f + .5f * k) }
        bulbs(g, t, 0f, py(300f), px(sp.minU0 - 15f), py(sp.balV - 10f), 0)
        bulbs(g, t, W, py(300f), px(sp.minU1 + 15f), py(sp.balV - 10f), 1)
    }
    private fun sparkle(g: G2, x: Float, y: Float, r: Float, c: Int) {
        g.line(x - r, y, x + r, y, .7f, c); g.line(x, y - r, x, y + r, .7f, c)
        g.line(x - r * .45f, y - r * .45f, x + r * .45f, y + r * .45f, .5f, C.a(c, .6f)); g.line(x - r * .45f, y + r * .45f, x + r * .45f, y - r * .45f, .5f, C.a(c, .6f))
        g.circle(x, y, r * .22f, c)
    }
    private val bulbCols = intArrayOf(0xFFFFD24A.toInt(), 0xFF39D98A.toInt(), 0xFFFFF4D6.toInt(), 0xFFFF8FA3.toInt())
    private fun bulbs(g: G2, t: Float, x0: Float, ys: Float, x1: Float, y1: Float, side: Int) {
        val n = 14; val sag = 22f; val wire = if (night) 0x66FFE7B0 else 0x88705A30.toInt(); var lx = x0; var ly = ys
        for (i in 1..n) { val u = i / n.toFloat(); val x = x0 + (x1 - x0) * u; val y = ys + (y1 - ys) * u + sag * 4f * u * (1f - u); g.line(lx, ly, x, y, .5f, wire); lx = x; ly = y }
        for (i in 1 until n) { val u = i / n.toFloat(); val x = x0 + (x1 - x0) * u; val y = ys + (y1 - ys) * u + sag * 4f * u * (1f - u) + 2.2f
            val chase = .5f + .5f * sin(t * 4f - i * .9f + side * 2f); val c = bulbCols[(i + side) % 4]
            if (night && pk > .5f) halo(g, x, y, 5f, c, .25f + .55f * chase)
            g.circle(x, y, 1.5f, C.mix(c, 0xFFFFFFFF.toInt(), .35f * chase)) }
    }
    private val fwCx = floatArrayOf(.16f, .84f, .08f, .93f); private val fwCy = floatArrayOf(.32f, .26f, .62f, .55f)
    private val fwCol = intArrayOf(0xFFFFD24A.toInt(), 0xFF3DDC84.toInt(), 0xFFFFF1C8.toInt(), 0xFFFF9EB5.toInt())
    private fun firework(g: G2, t: Float, b: Int) {
        val per = 3.4f + b * .55f; val lt = OA.wrap(t + b * 1.37f, per); val cycle = floor((t + b * 1.37f) / per).toInt()
        val cx = W * (fwCx[b] + (OA.hash(cycle * 7 + b) - .5f) * .06f); val top = y0 + 90f
        val cy = 14f + (top - 14f) * (fwCy[b] + (OA.hash(cycle * 5 + b + 9) - .5f) * .12f); val c = pal(b + cycle); val launch = .55f
        if (lt < launch) { val p = lt / launch; val y = H - (H - cy) * (1f - (1f - p) * (1f - p)); g.line(cx, y, cx, y + 8f, 1.1f, C.a(c, .8f)); g.circle(cx, y, 1.3f, C.a(-1, .9f)); return }
        val p = (lt - launch) / 1.8f; if (p >= 1f) return
        val e = 1f - (1f - p) * (1f - p) * (1f - p); val r = (if (b < 2) 40f else 28f) * e; val fall = 10f * p * p; val a = (1f - p).coerceIn(0f, 1f)
        if (p < .3f) OA.glow(g, cx, cy, 34f * (1f - p), C.a(c, if (night) 1f else .7f), 1f - p / .3f)
        val m = if (pk < .5f) 10 else 14   // v13.1.6 perf: 14 sparks per burst (was 20)
        for (i in 0 until m) { val ang = i * 6.2832f / m + cycle; val dx = cos(ang) * r; val dy = sin(ang) * r + fall
            g.line(cx + dx * .7f, cy + dy * .7f - fall * .2f, cx + dx, cy + dy, 1.3f, C.a(if (night) c else C.mix(c, 0xFF000000.toInt(), .25f), a * .85f))
            g.circle(cx + dx, cy + dy, 1.6f, C.a(if (i % 2 == 0 || !night) c else -1, a)) }
    }
    private val cap = Path2().moveTo(-4.5f, 2.5f).lineTo(0f, -1.5f).lineTo(4.5f, 2.5f).close()
    private val gl = Path2().moveTo(-4.5f, 2.5f).lineTo(4.5f, 2.5f).lineTo(6f, 9f).lineTo(4f, 15f).lineTo(-4f, 15f).lineTo(-6f, 9f).close()
    private fun lantern(g: G2, t: Float, x: Float, len: Float, i: Int) {
        val sw = sin(t * (1.1f + i * .13f) + i * 1.9f) * 7f; val body = if (night) 0xFF8A6A1E.toInt() else 0xFF7A5A18.toInt()
        val glass = if (i % 2 == 0) 0xFF34C77B.toInt() else 0xFFFFC94A.toInt()
        val fl = .75f + .25f * sin(t * 9f + i * 2f) * sin(t * 5.3f + i)
        // the glow is round: drawn UNrotated at the swung lantern's centre (a rotated sprite is resampled every frame)
        run { val th = Math.toRadians(sw.toDouble()); val d = len + 9f
            OA.glowS(g, x - d * kotlin.math.sin(th).toFloat(), -2f + d * kotlin.math.cos(th).toFloat(), 17f, C.a(glass, .85f), (if (night) .7f else .4f) * fl) }
        g.save(); g.translate(x, -2f); g.rotate(sw); g.line(0f, 0f, 0f, len, .7f, if (night) 0xAAE8D29A.toInt() else 0xAA6A5420.toInt()); g.translate(0f, len)
        g.fillPath(cap, body); g.fillPath(gl, C.a(glass, .9f)); g.strokePath(gl, .6f, body); g.line(0f, 2.5f, 0f, 15f, .5f, C.a(body, .8f))
        g.circle(0f, 9.5f, 2.2f * fl, 0xEEFFF6D0.toInt())
        g.rect(-3.5f, 15f, 7f, 1.6f, body); g.line(0f, 16.6f, 0f, 20f, .8f, body); g.circle(0f, 20.5f, 1f, body); g.restore()
    }

    // ---------------------------------------------------------------- mourning
    private val pennant = Path2().moveTo(0f, 0f).lineTo(14f, 3f).lineTo(0f, 7f).close()
    private fun mourn(g: G2, t: Float) {
        stars(g, t, 26, .55f)
        if (sp.shrine) { val dcx = px((domeL + domeR) / 2f); val dcy = py((sp.dT + sp.dB) / 2f); val dw = px(domeR) - px(domeL)
        sweep(g, t, 7.5f, 0x40)
        // black pennants waving from each minaret balcony
        for ((k, u) in floatArrayOf(sp.minU0, sp.minU1).withIndex()) { val dir = if (k == 0) -1f else 1f
            g.save(); g.translate(px(u) + dir * 4f, py(sp.balV) - 6f); g.scale(dir, 1f + .12f * sin(t * 2.2f + k)); g.rotate(4f * sin(t * 1.7f + k * 2f))
            g.line(0f, -2f, 0f, 10f, .6f, 0xFF2A2A2A.toInt()); g.fillPath(pennant, 0xF0080808.toInt()); g.restore() } }
        // candle glows on the courtyard floor (flicker)
        for (i in 0 until n(26)) { val u = OA.hash(i + 900); val v = OA.hash(i + 901)
            val x = u * W; val y = py(sp.floorV0 + v * (sp.floorV1 - sp.floorV0)); val f = .55f + .45f * sin(t * (7f + OA.hash(i) * 5f) + i) * sin(t * 3.1f + i * 1.3f)
            halo(g, x, y, 5f + 2f * v, 0xFFFFC46A.toInt(), .35f + .45f * f) }
        // drifting mist band over the courtyard
        val mx = OA.wrap(t * 6f, W * 2f) - W
        g.save(); g.alphaLayer(.22f + .08f * sin(t * .4f))
        g.gradRRect(mx, py(640f), W * 1.4f, py(768f) - py(640f), 30f, mx, 0f, mx + W * 1.4f, 0f, intArrayOf(0x00C8D2E0, 0x66C8D2E0, 0x00C8D2E0))
        g.restore()
        // slowly rising embers
        for (i in 0 until n(14)) { val p = OA.wrap(OA.hash(i + 950) + t * .03f, 1f); val x = OA.hash(i + 951) * W + sin(t * .6f + i) * 10f
            val y = H - p * (H * .7f); halo(g, x, y, 3f, if (sp.fx and FX_CRIMSON != 0) 0xFFFF5A3C.toInt() else 0xFFFFB060.toInt(), sin(p * 3.14f) * .7f) }
    }

    // ---------------------------------------------------------------- v13.1.6 per-occasion extras
    private fun extras(g: G2, t: Float) {
        val fx = sp.fx
        sp.lights?.let { l -> var i = 0; while (i + 2 < l.size) { val f = .6f + .4f * sin(t * (6f + i) + i) * sin(t * 2.7f + i * .7f)
            OA.glowS(g, px(l[i]), py(l[i + 1]), l[i + 2] * W / 360f, 0xCCFFB040.toInt(), .5f + .5f * f); i += 3 } }
        if (fx and FX_WATER != 0) sp.water?.let { wv -> // glints sliding along the water channel, narrowing toward the shrine
            for (i in 0 until n(18)) { val v = OA.hash(i + 1200); val p = OA.wrap(OA.hash(i + 1201) + t * (.05f + .04f * OA.hash(i + 1202)), 1f)
                val vv = sp.floorV0 + v * (IH - sp.floorV0); val k = (vv - sp.floorV0) / (IH - sp.floorV0)
                val uL = wv[0] + (wv[2] - wv[0]) * k; val uR = wv[1] + (wv[3] - wv[1]) * k; val x = px(uL + (uR - uL) * p)
                val a = sin(p * 3.14f) * (.35f + .4f * sin(t * 3f + i)); val len = 3f + 5f * k
                g.line(x - len, py(vv), x + len, py(vv), .8f, C.a(0xFFE6F2FF.toInt(), a.coerceAtLeast(0f))) } }
        if (fx and FX_RAYS != 0) { val cx = W * .5f; val cy = py(272f)   // slow turning light rays from the radiant centre
            for (i in 0 until 9) { val ang = i * 40f + t * 4f; val a = .10f + .07f * sin(t * .9f + i * 1.7f); val r = H * 1.2f
                val x1 = cx + cos(Math.toRadians(ang.toDouble()).toFloat()) * r; val y1 = cy + sin(Math.toRadians(ang.toDouble()).toFloat()) * r
                g.line(cx, cy, x1, y1, 10f, C.a(0xFFFFF4C8.toInt(), a)) }
            OA.glowS(g, cx, cy, 46f, 0xFFFFF6D8.toInt(), .45f + .2f * sin(t * 1.2f)) }
        if (fx and FX_DOVES != 0) for (i in 0 until 4) { val per = 11f + i * 2.3f; val p = OA.wrap(t / per + OA.hash(i + 1300), 1f)
            val dir = if (i % 2 == 0) 1f else -1f; val x = if (dir > 0) -20f + p * (W + 40f) else W + 20f - p * (W + 40f)
            val y = 30f + OA.hash(i + 1301) * (y0 + 40f) + sin(t * 1.3f + i) * 6f; dove(g, x, y, dir, t * 9f + i, 1f - .25f * (i % 2)) }
        if (fx and FX_BIRDS != 0) for (i in 0 until 5) { val p = OA.wrap(t / 16f + OA.hash(i + 1400), 1f); val x = -10f + p * (W + 20f)
            val y = 20f + OA.hash(i + 1401) * 40f + sin(t + i) * 3f; val wv = sin(t * 8f + i) * 2.2f
            val c = if (night) 0xCCE8E8F0.toInt() else 0xCC2A2A35.toInt(); g.line(x - 4f, y - wv, x, y, .9f, c); g.line(x, y, x + 4f, y - wv, .9f, c) }
        if (fx and FX_SMOKE != 0) { g.save(); g.alphaLayer(.18f)   // drifting dark smoke / haze bands
            for (i in 0 until 3) { val x = OA.wrap(t * (5f + i * 2f) + i * 130f, W + 220f) - 220f; val y = 10f + i * (y0 + 40f) / 3f
                g.gradRRect(x, y, 220f, 26f, 13f, x, 0f, x + 220f, 0f, intArrayOf(0x00202020, if (sp.fx and FX_CRIMSON != 0) 0xAA3A0E0E.toInt() else 0x88303030.toInt(), 0x00202020)) }
            g.restore() }
        if (fx and FX_CRIMSON != 0) { val a = .10f + .05f * sin(t * .5f)   // the red Ashura dusk breathing at the horizon
            OA.vgrad(g, 0f, py(250f), W, py(420f) - py(250f), intArrayOf(0x00000000, C.a(0xFF8E1B1B.toInt(), a), 0x00000000)) }
        if (fx and FX_PETALS != 0) for (i in 0 until n(16)) { val p = OA.wrap(OA.hash(i + 1500) + t * (.04f + .03f * OA.hash(i + 1501)), 1f)
            val x = OA.hash(i + 1502) * W + sin(t * 1.1f + i) * 12f; val y = -6f + p * (H + 12f)
            g.save(); g.translate(x, y); g.rotate(t * 60f + i * 50f); g.scale(1f, .4f + .6f * abs(sin(t * 2f + i)))
            g.circle(0f, 0f, 2.4f, C.a(0xFFD3202A.toInt(), .85f * sin(p * 3.14f).coerceAtLeast(0f))); g.restore() }
    }
    private fun dove(g: G2, x: Float, y: Float, dir: Float, ph: Float, k: Float) {
        val wv = sin(ph) * 5f * k; val c = 0xF2FFFFFF.toInt()
        g.save(); g.translate(x, y); g.scale(dir * k, k)
        g.circle(0f, 0f, 2.6f, c); g.circle(3f, -1.2f, 1.5f, c); g.line(-2f, 0f, -6f, 1.5f, 1.6f, c)
        g.line(-1f, -1f, -4f, -4f - wv, 1.6f, c); g.line(-4f, -4f - wv, -7f, -3f - wv * 1.4f, 1.2f, c)
        g.line(1f, -1f, 2f, -5f - wv, 1.6f, c); g.line(2f, -5f - wv, 0f, -8f - wv * 1.3f, 1.2f, c)
        g.restore()
    }

    // v13.1.6 perf: the title block is two cached 1:1 layers — text + pill (static) and the glowing title line — and the glow's
    // breathing is that layer's alpha (text over identical text, so only the glow brightens and dims), instead of re-rasterising a
    // glow text every frame.
    private var tS1 = ""; private var tS2 = ""; private var tSize = 0f; private var tTy = 0f; private var tSy = 0f; private var tH = 0f
    private var tKeyP = ""; private var tKeyG = ""; private var tW1 = 0f; private var tW2 = 0f; private var tK = 0f; private var tN = false
    private val tPlain: (G2) -> Unit = { c -> titleDraw(c, false) }
    private val tGlow: (G2) -> Unit = { c -> titleDraw(c, true) }
    private fun titleDraw(g: G2, glow: Boolean) {
        if (sp.mourning) {
            if (glow) { g.glowText(tS1, W / 2, tTy, tSize, 0xFFF2EEE8.toInt(), C.a(0xCC000000.toInt(), 1f), 6f, 0, 2); return }
            g.text(tS1, W / 2, tTy, tSize, 0xFFF2EEE8.toInt(), 0, 2)
            val sw = g.textWidth(tS2, 12f, 1) + 22f
            g.rrect(W / 2 - sw / 2, tSy - 10f, sw, 20f, 10f, 0xB0101010.toInt()); g.strokeRRect(W / 2 - sw / 2, tSy - 10f, sw, 20f, 10f, .6f, 0x80B0A090.toInt())
            g.text(tS2, W / 2, tSy, 12f, 0xFFE8E0D0.toInt(), 0, 1)
        } else {
            val tc = if (night) 0xFFFFE6A0.toInt() else 0xFF0B4A32.toInt(); val gc = if (night) 0xCCB8860B.toInt() else 0xEEFFFFFF.toInt()
            if (glow) { g.glowText(tS1, W / 2, tTy, tSize, tc, C.a(gc, 1f), 6f, 0, 2); return }
            g.text(tS1, W / 2, tTy, tSize, tc, 0, 2)
            val sw = g.textWidth(tS2, 12f, 1) + 22f
            g.rrect(W / 2 - sw / 2, tSy - 10f, sw, 20f, 10f, if (night) 0x8C0B3D2A.toInt() else 0xCCFFFFFF.toInt())
            g.strokeRRect(W / 2 - sw / 2, tSy - 10f, sw, 20f, 10f, .6f, if (night) 0x99FFD979.toInt() else 0x990B4A32.toInt())
            g.text(tS2, W / 2, tSy, 12f, if (night) 0xFFFFF1C8.toInt() else 0xFF0B4A32.toInt(), 0, 1)
        }
    }
    private fun title(g: G2, t: Float) {
        val avail = (y0 + 28f).coerceAtLeast(52f)
        val s1 = sp.title(cx); val s2 = sp.sub(cx)
        val k = OccasionFx.drawK
        if (s1 != tS1 || s2 != tS2 || tTy != avail * .36f || tH != H || tK != k || tN != night) {
            tS1 = s1; tS2 = s2; tTy = avail * .36f; tSy = avail * .74f; tH = H
            tSize = (17f * ((W - 44f) / g.textWidth(s1, 17f, 2).coerceAtLeast(1f))).coerceIn(12.5f, 17f)
            tW1 = g.textWidth(s1, tSize, 2); tW2 = g.textWidth(s2, 12f, 1)
            tK = k; tN = night
            val base = "occT|${sp.key}|${s1.hashCode()}|${s2.hashCode()}|${tTy.toInt()}|${H.toInt()}|$night|${(k * 10000f).toInt()}"; tKeyP = "$base|p"; tKeyG = "$base|g" }
        val pulse = if (sp.mourning) .75f + .25f * sin(t * .9f) else .85f + .15f * sin(t * 1.6f)
        // layers only as large as the text they hold (a full-width layer cost more to blend than it saved)
        val gw = (tW1 + 28f).coerceAtMost(W); val gy = (tTy - tSize - 10f).coerceAtLeast(0f); val gh = tSize * 2.2f + 20f
        val pw = (maxOf(tW1, tW2 + 22f) + 28f).coerceAtMost(W)
        layer(g, tKeyP, (W - pw) / 2f, gy, pw, tSy + 12f - gy, tPlain)
        g.save(); g.alphaLayer(pulse); layer(g, tKeyG, (W - gw) / 2f, gy, gw, gh, tGlow); g.restore()
    }
}

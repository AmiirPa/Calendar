package ir.nojum.calendar.gfx.ui.occasion

import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

/**
 * v12.0.12 item #66 — the scene for every ordinary day of the year.
 *
 * Composed from the real context of the day ([DayCtx]): a landscape biome for the Jalali month (12 painters, two per month,
 * terrain profile seeded by the day of the year), the real sky for the user's place right now (sun altitude → night / dawn /
 * day / golden hour / dusk colours, sun disc on its arc, the moon with its real phase when it is up, stars at night), a
 * curated per-day motif of Iranian flora / fauna / landscape (35 motifs, see [MOTIF_NAMES]; table in OccMap.MOTIFS), and the
 * season's weather (petals, rain, fireflies, leaves, snow; chosen per date). Same date → same scene every year; neighbouring
 * days always differ in motif and terrain. The static part (sky + land) is one cached layer re-rendered at most when the sky
 * level changes (quantised, ≈ every 15–30 min); the motif and weather animate live with no allocation.
 */
class DailyScene : SceneBase("daily") {
    companion object {
        val MOTIF_NAMES = arrayOf("شکوفهٔ بادام", "لاله‌ها", "پرستوها", "سرو", "سنبل", "پروانه‌ها", "گل محمدی", "شقایق", "پرندگان آوازخوان", "گندم‌زار",
            "شاخهٔ گیلاس", "کاروان شتر", "نخل خرما", "کرم شب‌تاب", "بادگیرهای یزد", "آسمان پرستاره", "لنج خلیج فارس", "آفتابگردان", "تاکستان", "شاخهٔ انجیر و پسته",
            "درخت انار", "درناها", "شاخهٔ به", "برگ چنار", "گل زعفران", "خرمالو", "مرال", "گربهٔ ایرانی", "قوچ وحشی", "دماوند در شفق",
            "توس برفی", "دریاچهٔ یخ‌زده", "سبزهٔ نوروزی", "ماهی قرمز", "جویبار برف‌آب")
        val BIOME_NAMES = arrayOf("باغ شکوفه", "دامنهٔ البرز", "گندم‌زار", "کویر", "ساحل خلیج فارس", "شالیزار شمال", "تاکستان", "تپه‌های پاییزی", "جنگل هیرکانی", "البرز برفی", "روستای برفی", "برف‌آب")
        fun motifName(i: Int) = MOTIF_NAMES.getOrElse(i) { "?" }
        fun biomeName(i: Int) = BIOME_NAMES.getOrElse(i) { "?" }
    }

    // ---- sky state (computed once per tick from DayCtx, quantised) ----
    private val sky = IntArray(3); private val skyS = floatArrayOf(0f, .55f, 1f)
    private var lk = 1f; private var warm = 0f; private var hz = 150f
    private val moonPath = Path2(); private val moonKey = FloatArray(2) { -1f }; private val tmp = Path2(); private val tmp2 = Path2()
    private fun q(): Int { val c = cx; return (c.light * 10f).roundToInt() * 100 + (if (c.tod == 1) 1 else if (c.tod == 3) 2 else 0) * 10 + (c.sunU.coerceIn(0f, 1f) * 8f).toInt() }
    override fun keyDay(c: DayCtx) = c.doy * 10000 + q()

    private fun setupSky() {
        val c = cx; val a = c.sunAlt
        lk = c.light; hz = H * .62f
        val day0 = when (c.biome) { 3 -> 0xFF6AA6DC.toInt(); 4 -> 0xFF4E9AE0.toInt(); 9, 10 -> 0xFF7AA8D8.toInt(); 5, 8 -> 0xFF8AAACC.toInt(); else -> 0xFF5C9EE0.toInt() }
        val dayH = when (c.biome) { 3 -> 0xFFF2E6CE.toInt(); 4 -> 0xFFDCEEF6.toInt(); 5, 8 -> 0xFFDCE4E8.toInt(); else -> 0xFFD6EAF6.toInt() }
        val nightZ = 0xFF040818.toInt(); val nightH = 0xFF101A38.toInt()
        val twZ = 0xFF24305E.toInt(); val twM = if (c.tod == 1) 0xFFB08AA8.toInt() else 0xFFA0607A.toInt(); val twH = if (c.tod == 1) 0xFFF4B88A.toInt() else 0xFFF08A5A.toInt()
        warm = 0f
        if (a >= 7f) { val g = OA.sm(7f, 22f, a); warm = (1f - g) * .55f
            sky[0] = C.mix(twZ, day0, .55f + .45f * g); sky[1] = C.mix(twM, C.mix(day0, dayH, .6f), .45f + .55f * g); sky[2] = C.mix(twH, dayH, .35f + .65f * g) }
        else if (a >= -8f) { val g = OA.sm(-8f, 7f, a); warm = .5f + .5f * (1f - abs(g - .5f) * 2f)
            sky[0] = C.mix(nightZ, twZ, g * 1.2f.coerceAtMost(1f)); sky[1] = C.mix(nightH, twM, g); sky[2] = C.mix(C.mix(nightH, twH, .5f), twH, g) }
        else { val g = OA.sm(-18f, -8f, a); sky[0] = C.mix(nightZ, twZ, g * .4f); sky[1] = C.mix(nightH, twM, g * .25f); sky[2] = C.mix(nightH, C.mix(nightH, twH, .3f), g) }
    }
    /** landscape colour lit by the current sky: darkened & blued at night, warmed at dawn / dusk. */
    private fun L(col: Int): Int { var c = col
        if (warm > 0f) c = C.mix(c, 0xFFE89060.toInt(), warm * .22f)
        if (lk < 1f) c = C.mix(c, 0xFF0C1428.toInt(), (1f - lk) * .78f)
        return c }

    override fun draw(g: G2, w: Float, h: Float, t: Float, c: DayCtx) { cx = c; H = h; W = w; setupSky(); super.draw(g, w, h, t, c) }

    override fun background(g: G2) {
        val c = cx
        OA.vgrad(g, 0f, 0f, W, hz + 10f, sky, skyS)
        val starA = 1f - OA.sm(-14f, -4f, c.sunAlt)
        if (starA > .02f) { OA.stars(g, W, hz, 0f, 150, .95f, starA, c.seed)
            if (c.motif == 15 || c.biome == 3) milkyWay(g, starA) }
        // sun
        if (c.sunAlt > -3f) { val sx = c.sunU.coerceIn(-.1f, 1.1f) * W; val sy = hz - (c.sunAlt / 70f).coerceIn(-.05f, 1f) * hz * .95f
            val col = if (c.sunAlt < 10f) 0xFFFFC27A.toInt() else 0xFFFFF4D8.toInt()
            OA.glow(g, sx, sy, 70f, C.a(col, .8f), 1f); g.circle(sx, sy, if (c.sunAlt < 10f) 11f else 8.5f, col) }
        // moon (real phase) when up
        if (c.moonAlt > 2f && c.moonIllum > .03f) { val mx = c.moonU.coerceIn(0f, 1f) * W; val my = hz - (c.moonAlt / 70f).coerceIn(0f, 1f) * hz * .9f
            OA.moon(g, mx, my, 8f, c.moonIllum, c.waxing, C.a(0xFFFFF6DC.toInt(), .35f + .65f * (1f - lk * .7f)), C.mix(sky[0], 0xFF8A94B0.toInt(), .12f), (1f - lk * .8f) * OA.sm(.05f, .6f, c.moonIllum), moonPath, moonKey) }
        if (c.weather >= 1) { for (i in 0 until 4) Nature.cloud(g, OA.hash(c.seed + i) * W, 20f + OA.hash(c.seed + i + 9) * 50f, 10f + OA.hash(c.seed + i + 4) * 10f,
            C.a(L(if (c.weather == 2) 0xFFB8C0CC.toInt() else 0xFFFFFFFF.toInt()), .85f), C.a(L(0xFF9AA8B8.toInt()), .4f)) }
        land(g, c)
        foreground(g, c)
        if (c.dark && lk > .3f) g.rect(0f, 0f, W, H, C.a(0xFF000000.toInt(), .14f * lk))   // dark theme: tone the daylight down so it sits in a dark UI
    }

    private fun milkyWay(g: G2, a: Float) {
        g.save(); g.alphaLayer(a * .5f); g.translate(W * .5f, hz * .4f); g.rotate(-24f)
        for (i in 0 until 12) OA.glow(g, -200f + i * 36f, OA.hash(i + 77) * 10f - 5f, 30f + OA.hash(i + 78) * 20f, 0x30C8D0FF, 1f)
        g.restore()
    }

    // ------------------------------------------------------------------ biomes (static, cached)
    private fun land(g: G2, c: DayCtx) {
        val s = c.seed; val m = c.jm
        when (c.biome) {
            0 -> { ridge(g, hz - 4f, 26f, s, L(0xFF8AA0C0.toInt()), L(0xFFF4F6FA.toInt()))
                ridge(g, hz + 8f, 14f, s + 1, L(0xFF7AB858.toInt()))
                g.rect(0f, hz + 14f, W, H, L(0xFF8CC860.toInt()))
                for (r in 0 until 3) for (i in 0 until 9) { val x = 14f + i * 42f + r * 14f + OA.h2(s, i + r * 9) * 8f; val y = hz + 18f + r * 14f; val sc = .6f + r * .25f
                    g.line(x, y, x, y - 10f * sc, 1.6f * sc, L(0xFF5A3A2A.toInt()))
                    for (k in 0 until 5) g.circle(x + (OA.h2(s + k, i) - .5f) * 14f * sc, y - 12f * sc - OA.h2(s + k, i + 3) * 8f * sc, 5.5f * sc, L(if ((k + i) % 3 == 0) 0xFFFFFFFF.toInt() else 0xFFF8C8DA.toInt())) } }
            1 -> { ridge(g, hz - 6f, 44f, s, L(0xFF7A88A8.toInt()), L(if (m <= 2 || m >= 11) 0xFFFFFFFF.toInt() else 0xFFE8EEF6.toInt()), .5f)
                ridge(g, hz + 6f, 18f, s + 2, L(if (m in 3..6) 0xFF9AAA5A.toInt() else 0xFF6AA64A.toInt()))
                g.rect(0f, hz + 12f, W, H, L(if (m in 3..6) 0xFFB8B86A.toInt() else 0xFF7CBC54.toInt())) }
            2 -> { ridge(g, hz - 2f, 18f, s, L(0xFFA8A890.toInt()))
                g.rect(0f, hz + 2f, W, H, L(0xFFE2BC5A.toInt()))
                for (i in 0 until 9) { val y = hz + 6f + i * i * 1.2f; g.line(0f, y, W, y + OA.h2(s, i) * 4f, .8f + i * .15f, L(0x55A87A2A)) }
                g.rect(0f, hz + 2f, W, 3f, L(0xFFC8A04A.toInt())) }
            3 -> { val d = intArrayD
                for (k in 0 until 4) { ridge(g, hz - 8f + k * 14f, 16f - k * 2f, s + k * 3, L(d[k]), 0, -1f, .35f)
                    for (i in 0 until 6) { val y = hz + k * 14f + i * 2f; g.line(0f, y, W, y - 3f, .4f, L(0x22000000)) } }
                g.rect(0f, hz + 50f, W, H, L(d[3])) }
            4 -> { g.rect(0f, hz - 2f, W, 40f, L(0xFF2E7AB0.toInt())); OA.vgrad(g, 0f, hz - 2f, W, 40f, seaG)
                OA.ellipse(g, 70f + OA.h2(s, 1) * 60f, hz - 2f, 30f, 4f, L(0xFF6A7A6A.toInt())); OA.ellipse(g, 260f, hz - 2f, 18f, 2.5f, L(0xFF7A8A7A.toInt()))
                g.rect(0f, hz + 36f, W, H, L(0xFFE8D2A0.toInt())); ridge(g, hz + 38f, 4f, s + 5, L(0xFFF0DEB0.toInt()), 0, -1f, .3f) }
            5 -> { for (k in 0 until 3) ridge(g, hz - 20f + k * 12f, 30f - k * 8f, s + k, L(C.mix(0xFF3A6A4A.toInt(), 0xFF9AB8A8.toInt(), (2 - k) / 2.5f)), 0, -1f, .55f)
                OA.glow(g, W * .5f, hz - 6f, 200f, C.a(L(0xFFFFFFFF.toInt()), .35f), 1f)
                for (i in 0 until 6) { val y = hz + 14f + i * (6f + i * 2.4f); g.rect(0f, y, W, 4f + i * 2f, L(if (m in 3..5) 0xFF8ACFA0.toInt() else 0xFF9AC0C8.toInt())); g.rect(0f, y + 3f + i * 2f, W, 2.5f + i, L(0xFF4E8A3A.toInt())) }
                g.rect(0f, hz + 14f + 6 * (6f + 14f), W, H, L(0xFF4E8A3A.toInt())) }
            6 -> { ridge(g, hz - 4f, 22f, s, L(0xFFB89A6A.toInt()))
                for (i in 0 until 6) { val x = 30f + i * 18f; g.rect(x, hz - 12f - (i % 3) * 4f, 14f, 14f + (i % 3) * 4f, L(0xFFC8A070.toInt())); g.rect(x + 4f, hz - 8f, 4f, 5f, L(0xFF5A3A2A.toInt())) }
                g.rect(0f, hz + 2f, W, H, L(0xFFC8A46A.toInt()))
                for (r in 0 until 7) { val y = hz + 8f + r * (4f + r * 2f); var x = -8f + (r % 2) * 7f; while (x < W) { g.circle(x, y, 2.2f + r * .7f, L(if (m == 7) 0xFFB8862E.toInt() else 0xFF6A9A3A.toInt())); x += 7f + r * 2f } } }
            7 -> { ridge(g, hz - 6f, 30f, s, L(0xFFB8805A.toInt()))
                ridge(g, hz + 8f, 16f, s + 1, L(0xFFC89A4A.toInt()))
                g.rect(0f, hz + 14f, W, H, L(0xFFB8843E.toInt()))
                for (i in 0 until 16) { val x = OA.h2(s, i) * W; val y = hz + 4f + OA.h2(s, i + 20) * 30f; val r = 5f + OA.h2(s, i + 40) * 5f
                    g.line(x, y + r, x, y + r * 2.2f, 1.4f, L(0xFF4A2E1E.toInt())); g.circle(x, y, r, L(intArrayA[i % 4])); g.circle(x - r * .4f, y - r * .3f, r * .6f, L(C.mix(intArrayA[i % 4], -1, .15f))) } }
            8 -> { val autumn = m == 8 || m == 9; val winter = m >= 10
                for (k in 0 until 4) { val col = when { winter -> C.mix(0xFF24423A.toInt(), 0xFFB8C8D0.toInt(), (3 - k) / 3.6f); autumn -> C.mix(intArrayA[k % 4], 0xFFC8B8A8.toInt(), (3 - k) / 5f); else -> C.mix(0xFF2E5A3A.toInt(), 0xFF9AB8A8.toInt(), (3 - k) / 4f) }
                    forest(g, hz - 16f + k * 13f, 8f + k * 5f, s + k, L(col), winter && k < 3)
                    if (k < 3) OA.vgrad(g, 0f, hz - 20f + k * 13f, W, 20f, mistG) }
                g.rect(0f, hz + 30f, W, H, L(if (winter) 0xFFE0E6EE.toInt() else if (autumn) 0xFF8A5A2E.toInt() else 0xFF3E6A2E.toInt())) }
            9 -> { ridge(g, hz - 2f, 40f, s, L(0xFF8A9AB8.toInt()), L(0xFFFFFFFF.toInt()), .2f + OA.h2(s, 3) * .6f)
                if (OA.h2(s, 5) < .45f) damavand(g, 0f)
                ridge(g, hz + 10f, 14f, s + 3, L(0xFFE8EEF6.toInt()))
                g.rect(0f, hz + 16f, W, H, L(0xFFF0F4FA.toInt()))
                for (i in 0 until 8) OA.shape(g, OA.cypress, OA.h2(s, i) * W, hz + 18f + OA.h2(s, i + 8) * 20f, 9f, 18f, 0f, L(0xFF3A5A4A.toInt())) }
            10 -> { ridge(g, hz - 4f, 26f, s, L(0xFF9AA8C0.toInt()), L(0xFFFFFFFF.toInt()))
                g.rect(0f, hz + 2f, W, H, L(0xFFEEF2F8.toInt()))
                for (i in 0 until 8) { val x = 40f + i * 30f + OA.h2(s, i) * 10f; val y = hz + 10f + (i % 3) * 5f; val hw = 12f + (i % 2) * 4f
                    g.rect(x, y - 12f, hw, 12f, L(0xFFB88A5A.toInt())); g.rrect(x - 2f, y - 15f, hw + 4f, 4f, 2f, L(0xFFFFFFFF.toInt())); g.rect(x + hw * .4f, y - 7f, 3f, 4f, L(if (lk < .5f) 0xFFFFD27A.toInt() else 0xFF5A3A2A.toInt())) } }
            else -> { ridge(g, hz - 4f, 34f, s, L(0xFF8A98B0.toInt()), L(0xFFF4F6FA.toInt()), .55f)
                ridge(g, hz + 8f, 14f, s + 1, L(0xFF8AB060.toInt()))
                g.rect(0f, hz + 14f, W, H, L(0xFF94BC64.toInt()))
                for (i in 0 until 9) OA.ellipse(g, OA.h2(s, i) * W, hz + 22f + OA.h2(s, i + 9) * 50f, 16f + OA.h2(s, i + 18) * 14f, 3.5f, L(0xFFF4F6FA.toInt())) }
        }
        // motif scenery that belongs to the static layer
        when (c.motif) { 14 -> badgirs(g); 29 -> damavand(g, 1f); 31 -> lake(g); 34 -> streamBed(g); 16 -> if (c.biome != 4) { g.rect(0f, hz - 2f, W, 26f, L(0xFF3A86C0.toInt())); OA.vgrad(g, 0f, hz - 2f, W, 26f, seaG) } }
    }
    /** per-day foreground (path / stream / rocks / wall) so the lower third differs day to day; ground tone patches. */
    private fun foreground(g: G2, c: DayCtx) {
        val s = c.seed; val winter = c.biome == 9 || c.biome == 10 || (c.biome == 8 && c.jm >= 10) || c.biome == 11
        val desert = c.biome == 3 || c.biome == 4
        val base = when { winter -> 0xFFE6ECF4.toInt(); desert -> 0xFFD8AE76.toInt(); c.season == 2 -> 0xFFA8783A.toInt(); c.season == 1 -> 0xFFB8B060.toInt(); else -> 0xFF7EBA52.toInt() }
        val fy = hz + 30f
        if (c.biome == 4 || c.biome == 5 || c.motif == 27 || c.motif == 33 || c.motif == 32) return
        for (i in 0 until 7) OA.ellipse(g, OA.h2(s, i + 300) * W, fy + 10f + OA.h2(s, i + 310) * (H - fy - 10f), 30f + OA.h2(s, i + 320) * 40f, 4f + OA.h2(s, i + 330) * 4f, L(C.mix(base, if (OA.h2(s, i) < .5f) -1 else 0xFF000000.toInt(), .08f)))
        when ((OA.h2(s, 999) * 4f).toInt()) {
            0 -> { val p = tmp2; p.ops.clear(); p.native = null; p.nativeN = -1   // a path winding to the horizon
                val x0 = 60f + OA.h2(s, 1) * 240f
                p.moveTo(x0 - 3f, hz + 14f).cubicTo(x0 + 40f, hz + 40f, x0 - 80f, hz + 60f, x0 - 40f, H + 2f).lineTo(x0 + 40f, H + 2f).cubicTo(x0 - 20f, hz + 60f, x0 + 50f, hz + 40f, x0 + 3f, hz + 14f).close()
                g.fillPath(p, L(if (winter) 0xFFC8D0DC.toInt() else if (desert) 0xFFC0905A.toInt() else 0xFFC8A87A.toInt())) }
            1 -> if (c.motif != 34) streamBed(g)
            2 -> for (i in 0 until 4) { val x = 30f + OA.h2(s, i + 40) * 300f; val y = fy + 18f + OA.h2(s, i + 41) * (H - fy - 26f); val r = 7f + OA.h2(s, i + 42) * 9f
                OA.ellipse(g, x, y + r * .4f, r * 1.2f, r * .3f, L(0x33000000)); OA.ellipse(g, x, y, r, r * .7f, L(0xFF8A8478.toInt())); OA.ellipse(g, x - r * .25f, y - r * .25f, r * .6f, r * .35f, L(0xFFA8A296.toInt()))
                if (winter) OA.ellipse(g, x, y - r * .5f, r * .8f, r * .25f, L(0xFFFFFFFF.toInt()))
                else for (k in 0 until 6) g.line(x + r - 2f + k * 1.6f, y + r * .4f, x + r + k * 2f, y - 4f - k % 3 * 2f, .7f, L(0xFF5A8A34.toInt())) }
            else -> {}   // v12.2 (#134): the full-width dry-stone wall read as an unfinished dark dashed band — removed
        }
    }
    private val intArrayD = intArrayOf(0xFFE8C08A.toInt(), 0xFFDEAE72.toInt(), 0xFFD49C62.toInt(), 0xFFC88A52.toInt())
    private val intArrayA = intArrayOf(0xFFD8702A.toInt(), 0xFFB8402A.toInt(), 0xFFE8A83A.toInt(), 0xFF8A9A3A.toInt())
    private val seaG = intArrayOf(0x22FFFFFF, 0x00FFFFFF); private val mistG = intArrayOf(0x00FFFFFF, 0x55FFFFFF)
    private fun ridge(g: G2, base: Float, amp: Float, seed: Int, col: Int, snow: Int = 0, peak: Float = -1f, rough: Float = .5f) = OA.ridge(g, W, base, amp, seed, rough, col, snow, peak, tmp)
    private fun forest(g: G2, base: Float, s: Float, seed: Int, col: Int, snow: Boolean) {
        g.rect(0f, base, W, 40f, col); var x = -6f; var i = 0
        while (x < W + 6f) { val hh = s * (1.2f + OA.h2(seed, i) * .9f); val q = OA.h2(seed + 2, i)
            // v12.2 (#134): no white cap sprites (they read as a row of white spikes on the treeline); winter is shown by the
            // frosted colour of the trees themselves (mixed by the caller) and, only with real snow, by the ground.
            if (q < .35f || snow) OA.shape(g, OA.cypress, x, base + 1f, hh * .9f, hh * 1.5f, 0f, col)
            else { g.circle(x, base - hh * .55f, hh * .62f, col); g.circle(x + hh * .4f, base - hh * .35f, hh * .45f, col); g.circle(x - hh * .4f, base - hh * .3f, hh * .42f, col) }
            x += s * (1.0f + OA.h2(seed + 1, i) * .9f); i++ }
    }
    private fun damavand(g: G2, glow: Float) {
        val x = W * (.3f + OA.h2(cx.seed, 7) * .45f); val b = hz + 2f
        val p = tmp2; p.ops.clear(); p.native = null; p.nativeN = -1
        p.moveTo(x - 120f, b).lineTo(x - 20f, b - 70f).lineTo(x - 8f, b - 76f).lineTo(x + 8f, b - 76f).lineTo(x + 22f, b - 69f).lineTo(x + 120f, b).close()
        g.fillPath(p, L(0xFF7A8AA8.toInt()))
        g.save(); g.clipPath(p); g.rect(x - 120f, b - 80f, 240f, 40f, L(0xFFFFFFFF.toInt()))
        for (i in 0 until 7) g.line(x - 30f + i * 10f, b - 42f, x - 40f + i * 13f, b - 26f - (i % 2) * 6f, 2.4f, L(0xFFFFFFFF.toInt()))
        if (glow > 0f) g.rect(x - 120f, b - 80f, 240f, 40f, C.a(0xFFFF9A7A.toInt(), .35f * (warm + .2f)))
        g.restore()
    }
    private fun badgirs(g: G2) {
        for (i in 0 until 5) { val x = 30f + i * 70f + OA.h2(cx.seed, i) * 20f; val hh = 26f + (i % 3) * 10f; val b = hz + 6f
            g.rect(x - 14f, b - 12f, 28f, 12f, L(0xFFC8A070.toInt())); OA.shape(g, OA.dome, x + 18f, b - 10f, 7f, 6f, 0f, L(0xFFC8A070.toInt()))
            g.rect(x - 5f, b - hh, 10f, hh, L(0xFFD2AA78.toInt())); for (k in 0 until 3) g.rect(x - 4f + k * 3f, b - hh + 3f, 1.4f, 9f, L(0xFF5A3A2A.toInt())) }
    }
    private fun lake(g: G2) { OA.ellipse(g, W * .5f, hz + 30f, 150f, 14f, L(0xFFBCD8EC.toInt())); OA.ellipse(g, W * .5f, hz + 28f, 130f, 9f, L(0xFFDCEEF8.toInt())) }
    private val streamP = Path2().moveTo(150f, 0f).cubicTo(170f, 20f, 110f, 40f, 160f, 60f).cubicTo(210f, 80f, 290f, 70f, 330f, 100f).lineTo(370f, 100f).cubicTo(320f, 66f, 230f, 70f, 186f, 54f).cubicTo(140f, 36f, 190f, 20f, 162f, 0f).close()
    private fun streamBed(g: G2) { g.save(); g.translate(0f, hz + 10f); g.scale(1f, (H - hz - 10f) / 100f); g.fillPath(streamP, L(0xFF7EC4E8.toInt())); g.restore() }

    // ------------------------------------------------------------------ live layer
    override fun animate(g: G2, t: Float) {
        val c = cx
        val night = 1f - OA.sm(-10f, 2f, c.sunAlt)
        if (night > .2f) for (i in 0 until 8) { val x = OA.h2(c.seed, i + 50) * W; val y = OA.h2(c.seed, i + 60) * hz * .7f; val a = night * (.5f + .5f * sin(t * (1.3f + i * .2f) + i))
            OA.glow(g, x, y, 4f, 0xAAFFFFFF.toInt(), a); g.circle(x, y, .8f, C.a(-1, a)) }
        if (c.motif == 15 && night > .3f) { val ph = OA.wrap(t, 6f); if (ph < .7f) { val k = ph / .7f; val x = 60f + k * 140f; val y = 20f + k * 50f; g.line(x - 18f, y - 6f, x, y, 1.2f, C.a(-1, (1f - k))) } }
        motif(g, t, c)
        weather(g, t, c)
    }

    private fun weather(g: G2, t: Float, c: DayCtx) {
        val season = c.season; val night = 1f - OA.sm(-6f, 4f, c.sunAlt)
        val known = c.weather >= 0
        val leafSeason = c.jm == 7 || c.jm == 8 || (c.jm == 9 && c.jd <= 15)   // Mehr, Aban, first half of Azar — never in late Azar or winter
        when {
            c.weather == 3 -> for (i in 0 until n(70)) { val d = .4f + OA.hash(i + 3000) * .9f   // snow (real reading only)
                val x = OA.wrap(OA.hash(i + 3001) * W + sin(t * .7f + i) * 10f * d + t * 6f, W); val y = OA.wrap(OA.hash(i + 3002) * H + t * (10f + 12f * d), H)
                g.circle(x, y, .5f + d * 1.2f, C.a(-1, .5f + .45f * d)) }
            c.weather == 2 -> for (i in 0 until n(60)) { val d = .5f + OA.hash(i + 3100) * .8f      // rain (real reading only)
                val x = OA.wrap(OA.hash(i + 3101) * W - t * 40f * d, W); val y = OA.wrap(OA.hash(i + 3102) * H + t * 260f * d, H)
                g.line(x, y, x - 2.5f * d, y + 9f * d, .6f, C.a(L(0xFFD8E4F0.toInt()), .5f)) }
            !known -> {}   // weather unknown → no seasonal particles either
            season == 0 && c.motif != 0 && c.weather == 0 -> for (i in 0 until n(12)) { val d = .6f + OA.hash(i + 3200) * .6f   // spring petals
                val x = OA.wrap(OA.hash(i + 3201) * W + t * 12f * d + sin(t + i) * 8f, W + 20f) - 10f; val y = OA.wrap(OA.hash(i + 3202) * H + t * 10f * d, H + 20f) - 10f
                g.save(); g.translate(x, y); g.rotate(i * 40f + t * 30f); g.scale(2.2f * d * (.3f + .7f * abs(cos(t + i))), 2.6f * d); g.fillPath(OA.petal, C.a(L(0xFFFFD0E0.toInt()), .9f)); g.restore() }
            season == 1 && night > .3f -> fireflies(g, t, (night * 14f).toInt().coerceAtLeast(3))
            leafSeason && c.motif != 23 -> for (i in 0 until n(10)) { val d = .6f + OA.hash(i + 3300) * .6f     // leaves
                val x = OA.wrap(OA.hash(i + 3301) * W + t * 14f * d + sin(t + i) * 10f, W + 20f) - 10f; val y = OA.wrap(OA.hash(i + 3302) * H + t * 15f * d, H + 20f) - 10f
                g.save(); g.translate(x, y); g.rotate(i * 50f + t * 40f); g.scale(3f * d * (.3f + .7f * abs(cos(t * 1.3f + i))), 3.6f * d); g.fillPath(OA.leaf, L(intArrayA[i % 4])); g.restore() }
            else -> {}
        }
    }
    private fun fireflies(g: G2, t: Float, n: Int) {
        for (i in 0 until n(n)) { val x = OA.hash(i + 3400) * W + sin(t * .6f + i) * 16f; val y = hz + 10f + OA.hash(i + 3401) * (H - hz - 20f) + cos(t * .8f + i * 2f) * 8f
            val a = (.5f + .5f * sin(t * 2.5f + i * 1.7f)).let { it * it }; OA.glow(g, x, y, 6f, 0xCCE8FF7A.toInt(), a); g.circle(x, y, .9f, C.a(0xFFF4FFB0.toInt(), a)) }
    }

    // ------------------------------------------------------------------ motifs (foreground, animated)
    private fun motif(g: G2, t: Float, c: DayCtx) {
        val gb = H - 4f   // foreground base line
        when (c.motif) {
            0 -> { // almond blossom branch from the top-left corner
                val sw = sin(t * .7f) * 1.5f; g.save(); g.translate(-6f, -4f); g.rotate(sw)
                val bark = L(0xFF4A3028.toInt()); g.line(0f, 0f, 90f, 40f, 3.6f, bark); g.line(90f, 40f, 150f, 44f, 2.2f, bark); g.line(56f, 26f, 84f, 66f, 2f, bark)
                for (i in 0 until 12) { val bx = 20f + i * 11f + (i % 3) * 3f; val by = 10f + i * 3f + (i % 2) * 8f - (if (i > 8) (i - 8) * 4f else 0f)
                    OA.blossom(g, bx, by, 5.5f, i * 33f + sin(t * 2f + i) * 6f, L(if (i % 3 == 0) 0xFFFFFFFF.toInt() else 0xFFFBD8E4.toInt()), 0xFFE07090.toInt()) }
                g.restore()
                for (i in 0 until n(14)) { val d = .6f + OA.hash(i + 4000) * .6f; val x = OA.wrap(OA.hash(i + 4001) * W + t * 14f * d, W + 20f) - 10f; val y = OA.wrap(OA.hash(i + 4002) * H + t * 11f * d + sin(t + i) * 6f, H + 20f) - 10f
                    g.save(); g.translate(x, y); g.rotate(t * 40f + i * 30f); g.scale(2.4f * d * (.3f + .7f * abs(cos(t * 1.4f + i))), 2.8f * d); g.fillPath(OA.petal, C.a(L(0xFFFFE0EA.toInt()), .95f)); g.restore() } }
            1 -> for (i in 0 until 14) { val x = 8f + i * 26f + OA.h2(c.seed, i) * 8f; val hh = 34f + OA.h2(c.seed, i + 20) * 20f
                val col = intArrayT[(i + c.jd) % 4]; OA.tulip(g, x, gb + 4f, hh, sin(t * 1.1f - x * .02f) * 4f, L(col), L(C.mix(col, 0xFF000000.toInt(), .3f)), L(0xFF3E7A36.toInt())) }
            2, 8, 21 -> flock(g, t, c.motif)
            3 -> { for (k in 0 until 3) { val x = if (k == 2) 300f else 40f + k * 26f; val hh = 120f - k * 24f; val sw = sin(t * .8f + k) * 1.4f
                    g.save(); g.translate(x, gb + 6f); g.rotate(sw); g.scale(24f + (2 - k) * 4f, hh); g.fillPath(OA.cypress, L(0xFF2E5A34.toInt())); g.restore()
                    g.save(); g.translate(x - 2f, gb + 6f); g.rotate(sw); g.scale(14f, hh * .96f); g.fillPath(OA.cypress, L(0xFF3E7040.toInt())); g.restore() }
                Nature.grass(g, W, gb, 6f, 16f, t, n(70), L(0xFF4E8A34.toInt()), L(0xFF8AC04A.toInt()), c.seed) }
            4 -> for (i in 0 until 9) { val x = 20f + i * 40f + OA.h2(c.seed, i) * 10f; hyacinth(g, x, gb + 2f, 30f + OA.h2(c.seed, i + 9) * 12f, t, intArrayH[i % 4]) }
            5 -> { Nature.grass(g, W, gb, 8f, 22f, t, n(90), L(0xFF4E8A34.toInt()), L(0xFF9AD04A.toInt()), c.seed)
                for (i in 0 until 5) { val bx = 40f + i * 66f + sin(t * (.6f + i * .13f) + i) * 34f; val by = H * .78f + cos(t * (.8f + i * .1f) + i * 2f) * 22f
                    Nature.butterfly(g, bx, by, 6.5f, t * 1.1f + i, intArrayB[i % 3 * 2], intArrayB[i % 3 * 2 + 1]) } }
            6 -> for (b in 0 until 3) { val bx = 50f + b * 130f; val by = gb + 2f
                for (k in 0 until 12) OA.shape(g, OA.leaf, bx + (OA.h2(b, k) - .5f) * 60f, by - 10f - OA.h2(b, k + 12) * 26f, 4f, 6f, OA.h2(b, k + 30) * 180f, L(0xFF3E7A36.toInt()))
                for (k in 0 until 6) { val rx = bx + (OA.h2(b, k + 40) - .5f) * 50f + sin(t + k) * 1.2f; val ry = by - 14f - OA.h2(b, k + 50) * 24f; damask(g, rx, ry, 5.5f + OA.h2(b, k) * 2f, k) } }
            7 -> { Nature.grass(g, W, gb, 8f, 24f, t, n(80), L(0xFF5A8A34.toInt()), L(0xFF9AC04A.toInt()), c.seed)
                for (i in 0 until 22) { val x = OA.h2(c.seed, i + 70) * W; val y = gb - 6f - OA.h2(c.seed, i + 80) * 30f; val sw = sin(t * 1.2f - x * .02f) * 3f
                    g.line(x, gb + 4f, x + sw, y, .9f, L(0xFF4E7A34.toInt())); poppy(g, x + sw, y, 4f + OA.h2(c.seed, i) * 2f) } }
            9 -> for (i in 0 until n(60)) { val x = OA.hash(i + 4100) * W; val hh = 40f + OA.hash(i + 4101) * 30f; val sw = (sin(t * 1.2f - x * .02f) * .5f + .5f) * 8f
                g.save(); g.translate(x, gb + 8f); g.rotate(sw - 2f); g.line(0f, 0f, 0f, -hh, 1f, L(0xFFC89A3A.toInt()))
                for (k in 0 until 6) { g.save(); g.translate(0f, -hh + k * 2.6f); g.rotate(if (k % 2 == 0) 25f else -25f); g.scale(1.4f, 2.8f); g.fillPath(OA.petal, L(0xFFE8C05A.toInt())); g.restore() }
                g.line(0f, -hh, 0f, -hh - 9f, .5f, L(0xFFE8C05A.toInt())); g.restore() }
            10, 19, 22, 25 -> fruitBranch(g, t, c.motif)
            11 -> { // caravan crossing the dunes
                for (k in 0 until 4) { val x = OA.wrap(t * 6f + k * 34f, W + 140f) - 70f; camel(g, x, hz + 30f, 14f, t + k * .7f) }
                g.line(0f, hz + 30f, W, hz + 30f, .3f, 0x00000000) }
            12 -> for (i in 0 until 4) { val x = 30f + i * 90f + OA.h2(c.seed, i) * 20f; palm(g, x, gb + 4f, 90f + OA.h2(c.seed, i + 4) * 30f, t, i) }
            13 -> { fireflies(g, t, 22); Nature.grass(g, W, gb, 8f, 22f, t, n(80), L(0xFF3E6A2E.toInt()), L(0xFF6A9A3A.toInt()), c.seed) }
            14 -> { for (i in 0 until 8) { val y = hz + 8f + i * 2f; val x = OA.wrap(t * 8f + i * 50f, W); g.line(x, y, x + 30f, y, .5f, C.a(-1, .12f)) } }   // heat shimmer
            15 -> {}
            16 -> { val x = OA.wrap(t * 5f, W + 120f) - 60f; val bob = sin(t * 1.4f) * 1.5f; val roll = sin(t * 1.1f) * 3f; lenj(g, x, hz + 12f + bob, roll, t)
                for (i in 0 until 14) { val wx = OA.wrap(OA.hash(i + 4200) * W - t * 10f, W); g.line(wx, hz + 4f + (i % 5) * 5f, wx + 8f, hz + 4f + (i % 5) * 5f, .6f, C.a(-1, .4f)) } }
            17 -> for (i in 0 until 8) { val x = 22f + i * 46f; val hh = 70f + OA.h2(c.seed, i) * 20f; val sw = sin(t * .9f + i) * 2f
                g.save(); g.translate(x, gb + 6f); g.rotate(sw); g.line(0f, 0f, 0f, -hh, 2.2f, L(0xFF4E7A2E.toInt()))
                g.save(); g.translate(5f, -hh * .5f); g.rotate(50f); g.scale(5f, 9f); g.fillPath(OA.leaf, L(0xFF5A8A34.toInt())); g.restore()
                g.save(); g.translate(0f, -hh); for (k in 0 until 14) { g.save(); g.rotate(k * 25.7f); g.translate(0f, -10f); g.scale(2.6f, 6f); g.fillPath(OA.petal, L(0xFFF8C21E.toInt())); g.restore() }
                g.circle(0f, 0f, 7f, L(0xFF5A3A1A.toInt())); g.restore(); g.restore() }
            18 -> { for (k in 0 until 2) { val y0 = 10f + k * 6f; g.line(-4f, y0, W + 4f, y0 + 10f, 2f, L(0xFF5A3A22.toInt()))
                    for (i in 0 until 9) { val x = 20f + i * 40f + k * 20f; val sw = sin(t * 1.1f + i) * 3f
                        OA.shape(g, OA.leaf, x - 8f, y0 + 8f, 8f, 9f, 40f + sw, L(0xFF5A8A34.toInt())); grapes(g, x + sw * .3f, y0 + 14f, if ((i + k) % 2 == 0) 0xFF5A2A6A.toInt() else 0xFFB8C84A.toInt()) } } }
            20 -> { pomTree(g, 90f, gb + 6f, t); pomTree(g, 290f, gb + 8f, t + 2f) }
            23 -> if (c.weather >= 0 && (c.jm == 7 || c.jm == 8 || (c.jm == 9 && c.jd <= 15))) for (i in 0 until n(16)) { val d = .7f + OA.hash(i + 4300) * .6f; val x = OA.wrap(OA.hash(i + 4301) * W + t * 12f * d + sin(t * .7f + i) * 16f, W + 30f) - 15f; val y = OA.wrap(OA.hash(i + 4302) * H + t * 13f * d, H + 30f) - 15f
                chinar(g, x, y, 11f * d, t * 50f * (OA.hash(i) - .5f) + i * 40f, abs(cos(t * 1.2f + i)), L(intArrayA[i % 4])) }
            24 -> for (i in 0 until 16) { val x = 10f + i * 22f + OA.h2(c.seed, i) * 8f; val y = gb - OA.h2(c.seed, i + 30) * 10f; crocus(g, x, y, 1f + OA.h2(c.seed, i) * .3f, t + i) }
            26 -> { deer(g, 110f, gb - 2f, 1.7f, t); deer(g, 250f, gb + 2f, 1.25f, t + 3f) }
            27 -> cat(g, t)
            28 -> { OA.ellipse(g, 240f, gb - 14f, 70f, 16f, L(0xFF7A746A.toInt())); OA.ellipse(g, 230f, gb - 20f, 50f, 10f, L(0xFF9A9488.toInt()))
                mouflon(g, 250f, gb - 26f, 2.1f, t); mouflon(g, 205f, gb - 22f, 1.7f, t + 2.4f) }
            29 -> for (i in 0 until 3) { val x = OA.wrap(t * 10f + i * 120f, W + 40f) - 20f; Nature.bird(g, x, 40f + i * 8f, 3.4f, t + i, L(0xFF2A2A3A.toInt())) }
            30 -> for (i in 0 until 7) { val x = 20f + i * 52f + OA.h2(c.seed, i) * 14f; birch(g, x, gb + 4f, 90f + OA.h2(c.seed, i + 7) * 40f, t, i) }
            31 -> for (i in 0 until 10) { val x = W * .5f + (OA.hash(i + 4400) - .5f) * 260f; val y = hz + 24f + OA.hash(i + 4401) * 12f; val a = OA.fract(t * .3f + OA.hash(i + 4402)); if (a < .1f) { val k = sin(a / .1f * PI.toFloat()); g.line(x - 4f * k, y, x + 4f * k, y, .6f, C.a(-1, k)); g.line(x, y - 4f * k, x, y + 4f * k, .6f, C.a(-1, k)) } }
            32 -> { OA.ellipse(g, 180f, gb - 2f, 44f, 9f, L(0xFF2F6E9A.toInt())); OA.ellipse(g, 180f, gb - 6f, 40f, 7f, L(0xFF4E3A22.toInt()))
                for (i in 0 until n(90)) { val u = OA.hash(i + 4500); val bx = 144f + u * 72f; val hh = 26f + OA.hash(i + 4501) * 26f - abs(u - .5f) * 20f
                    g.save(); g.translate(bx, gb - 6f + (OA.hash(i + 4502) - .5f) * 6f); g.rotate((u - .5f) * 24f + sin(t * 1.3f - bx * .05f) * 4f); g.scale(8f, hh); g.fillPath(OA.blade, L(C.mix(0xFF4F9A2E.toInt(), 0xFFA8D84A.toInt(), OA.hash(i + 4503)))); g.restore() }
                g.rrect(150f, gb - 16f, 60f, 5f, 2f, L(0xFFD7263D.toInt())) }
            33 -> pond(g, t)
            34 -> { g.save(); g.translate(0f, hz + 10f); g.scale(1f, (H - hz - 10f) / 100f); g.clipPath(streamP)
                for (i in 0 until n(24)) { val u = OA.wrap(OA.hash(i + 4600) + t * .06f, 1f); val x = if (u < .5f) 160f + sin(u * 12f) * 18f else OA.lerp(170f, 350f, (u - .5f) * 2f); val y = u * 100f
                    g.line(x - 4f, y, x + 4f, y, 1.2f, C.a(-1, .5f)) }
                g.restore() }
        }
    }
    private val intArrayT = intArrayOf(0xFFE02A3A.toInt(), 0xFFF2C21E.toInt(), 0xFFE86A9A.toInt(), 0xFFFFFFFF.toInt())
    private val intArrayH = intArrayOf(0xFF8E6BE0.toInt(), 0xFFE8A0C8.toInt(), 0xFFFFFFFF.toInt(), 0xFF6A8AE8.toInt())
    private val intArrayB = intArrayOf(0xFFF29A2E.toInt(), 0xFFF2C84A.toInt(), 0xFFFFFFFF.toInt(), 0xFFE8E0F8.toInt(), 0xFF5A8AF2.toInt(), 0xFF8AB4FF.toInt())

    private fun flock(g: G2, t: Float, kind: Int) {
        val col = L(if (kind == 21) 0xFFF4F4F4.toInt() else 0xFF20202A.toInt())
        val n = if (kind == 21) 9 else 12
        val cx0 = OA.wrap(t * (if (kind == 21) 9f else 18f), W + 160f) - 80f; val cy0 = 50f + sin(t * .3f) * 8f
        for (i in 0 until n) { val side = if (i % 2 == 0) 1 else -1; val kk = (i + 1) / 2
            val dx = if (kind == 21) -kk * 14f else (OA.hash(i + 4700) - .5f) * 90f; val dy = if (kind == 21) side * kk * 7f else (OA.hash(i + 4701) - .5f) * 40f
            val x = cx0 + dx + sin(t * .9f + i) * 3f; val y = cy0 + dy + cos(t * 1.1f + i) * 2f
            Nature.bird(g, x, y, if (kind == 21) 7f else if (kind == 2) 4.5f else 3.2f, t * (if (kind == 21) .6f else 1.2f) + i * .37f, col)
            if (kind == 21) { g.line(x + 6f, y, x + 11f, y - 1f, .8f, col); g.circle(x + 11f, y - 1f, .9f, L(0xFFC8102A.toInt())); g.line(x - 6f, y, x - 11f, y + 1f, .6f, col) } }
    }
    private fun hyacinth(g: G2, x: Float, y: Float, hh: Float, t: Float, col: Int) {
        val sw = sin(t * 1.1f + x) * 1.6f; g.save(); g.translate(x, y); g.rotate(sw)
        g.line(0f, 0f, 0f, -hh, 2f, L(0xFF4E8E3A.toInt())); OA.shape(g, OA.leaf, -3f, -hh * .3f, 2.6f, hh * .35f, -12f, L(0xFF5FA246.toInt())); OA.shape(g, OA.leaf, 3f, -hh * .28f, 2.4f, hh * .32f, 14f, L(0xFF4B9038.toInt()))
        for (i in 0 until 14) OA.blossom(g, (if (i % 2 == 0) -3f else 3f) * (1f - i / 20f), -hh * .5f - i * 1.3f, 2.4f, i * 41f, L(col), 0xFFFFFFFF.toInt())
        g.restore()
    }
    private fun damask(g: G2, x: Float, y: Float, r: Float, k: Int) {
        for (i in 0 until 5) OA.shape(g, OA.petal, x + cos(i * 1.2566f + k) * r * .45f, y + sin(i * 1.2566f + k) * r * .45f, r * .5f, r * .55f, i * 72f + k * 20f, L(0xFFE0608A.toInt()))
        g.circle(x, y, r * .45f, L(0xFFF08AAA.toInt())); g.circle(x, y, r * .18f, L(0xFFC0406A.toInt()))
    }
    private fun poppy(g: G2, x: Float, y: Float, r: Float) { for (i in 0 until 4) OA.shape(g, OA.petal, x + cos(i * 1.57f) * r * .4f, y + sin(i * 1.57f) * r * .4f, r * .55f, r * .5f, i * 90f, L(0xFFE0202A.toInt())); g.circle(x, y, r * .25f, L(0xFF1A1010.toInt())) }
    private fun fruitBranch(g: G2, t: Float, kind: Int) {
        val sw = sin(t * .7f) * 1.4f; g.save(); g.translate(W + 6f, -4f); g.rotate(sw)
        val bark = L(0xFF4A3028.toInt()); g.line(0f, 0f, -110f, 50f, 3.4f, bark); g.line(-60f, 26f, -90f, 74f, 2f, bark); g.line(-110f, 50f, -150f, 52f, 1.8f, bark)
        val leafC = when (kind) { 25 -> 0; 22 -> L(0xFF7A9A3A.toInt()); else -> L(0xFF4E8A34.toInt()) }
        val fruit = when (kind) { 10 -> L(0xFFC8102A.toInt()); 19 -> L(0xFF6A3A5A.toInt()); 22 -> L(0xFFE8C84A.toInt()); else -> L(0xFFF0802A.toInt()) }
        for (i in 0 until 10) { val bx = -16f - i * 13f; val by = 8f + i * 5f - (if (i > 6) (i - 6) * 6f else 0f) + (i % 2) * 6f
            if (leafC != 0) OA.shape(g, OA.leaf, bx, by + 6f, 4f, 8f, 30f + i * 20f + sin(t * 1.5f + i) * 5f, leafC)
            if (i % 2 == 0) { val fy = by + 12f + sin(t * 1.3f + i) * 1f
                when (kind) { 10 -> { g.line(bx, by, bx - 2f, fy, .6f, L(0xFF4E7A2E.toInt())); g.line(bx, by, bx + 3f, fy + 1f, .6f, L(0xFF4E7A2E.toInt())); g.circle(bx - 2f, fy, 3f, fruit); g.circle(bx + 3f, fy + 1f, 3f, fruit); g.circle(bx - 3f, fy - 1f, .8f, 0x88FFFFFF.toInt()) }
                    19 -> { OA.shape(g, OA.egg, bx, fy, 4f, 5f, 180f, fruit); g.circle(bx + 6f, fy - 4f, 2f, L(0xFFB8C86A.toInt())) }
                    else -> { g.circle(bx, fy, if (kind == 22) 6f else 5f, fruit); g.circle(bx - 1.5f, fy - 1.5f, 1.4f, 0x66FFFFFF); g.rect(bx - 1f, fy - (if (kind == 22) 7f else 6f), 2f, 2f, L(0xFF4E5A2E.toInt())) } } } }
        g.restore()
    }
    private fun camel(g: G2, x: Float, y: Float, s: Float, t: Float) {
        val col = L(0xFF5A3A22.toInt()); val step = sin(t * 3f)
        g.save(); g.translate(x, y - s * 1.6f - abs(step) * s * .04f)
        OA.ellipse(g, 0f, 0f, s * .8f, s * .38f, col); g.circle(-s * .1f, -s * .32f, s * .3f, col)                         // body + hump
        g.line(s * .7f, -s * .05f, s * 1.05f, -s * .6f, s * .16f, col); OA.ellipse(g, s * 1.15f, -s * .66f, s * .2f, s * .1f, col) // neck + head
        for (k in 0 until 4) { val lx = -s * .55f + k * s * .36f; val ph = if (k % 2 == 0) step else -step; g.line(lx, s * .2f, lx + ph * s * .15f, s * 1.6f, s * .1f, col) }
        g.restore()
    }
    private fun palm(g: G2, x: Float, y: Float, hh: Float, t: Float, i: Int) {
        val sw = sin(t * .8f + i) * 2.5f; val col = L(0xFF3A5A2A.toInt()); val trunk = L(0xFF6A4A2A.toInt())
        g.save(); g.translate(x, y); g.rotate(sw * .3f); g.line(0f, 0f, 6f, -hh, 3.4f, trunk)
        for (k in 0 until 8) g.line(1f + k * .7f, -k * hh / 8f, 4f + k * .7f, -k * hh / 8f - 2f, .7f, L(0xFF4A3018.toInt()))
        g.translate(6f, -hh)
        for (k in 0 until 9) { g.save(); g.rotate(-170f + k * 20f + sw * (1f + k * .1f)); g.save(); g.scale(26f, 4.5f); g.translate(1f, 0f); g.fillPath(OA.petal, col); g.restore(); g.restore() }
        g.circle(0f, 3f, 3f, L(0xFF8A4A1A.toInt())); g.restore()
    }
    private fun lenj(g: G2, x: Float, y: Float, roll: Float, t: Float) {
        g.save(); g.translate(x, y); g.rotate(roll)
        g.fillPath(hull, L(0xFF8A5A2E.toInt())); g.line(-26f, -3f, 26f, -3f, 1f, L(0xFF5A3A1E.toInt()))
        g.line(0f, -3f, 0f, -40f, 1.4f, L(0xFF4A2E1A.toInt())); g.fillPath(sail, L(0xFFF4ECDC.toInt()))
        g.restore()
    }
    private val hull = Path2().moveTo(-34f, -6f).lineTo(32f, -8f).lineTo(24f, 3f).lineTo(-26f, 3f).close()
    private val sail = Path2().moveTo(0f, -40f).lineTo(26f, -12f).cubicTo(16f, -18f, 6f, -14f, -4f, -8f).close()
    private fun grapes(g: G2, x: Float, y: Float, col: Int) { for (r in 0 until 4) for (k in 0 until 4 - r) g.circle(x - (3 - r) * 2.2f + k * 4.4f, y + r * 3.8f, 2.4f, L(col)); g.circle(x - 2f, y, .8f, 0x55FFFFFF) }
    private fun pomTree(g: G2, x: Float, y: Float, t: Float) {
        val sw = sin(t * .6f) * 1.2f; g.save(); g.translate(x, y); g.rotate(sw)
        g.line(0f, 0f, 0f, -40f, 4f, L(0xFF5A3A2A.toInt())); g.line(0f, -30f, -16f, -50f, 2.4f, L(0xFF5A3A2A.toInt())); g.line(0f, -34f, 18f, -52f, 2.4f, L(0xFF5A3A2A.toInt()))
        for (k in 0 until 9) g.circle((OA.hash(k + 4800) - .5f) * 64f, -56f - OA.hash(k + 4801) * 26f, 14f, L(0xFF4E7A30.toInt()))
        for (k in 0 until 8) { val fx = (OA.hash(k + 4810) - .5f) * 56f; val fy = -48f - OA.hash(k + 4811) * 30f + sin(t * 1.4f + k) * .8f
            g.save(); g.translate(fx, fy); g.scale(5f, 5f); g.fillPath(OA.pomegranate, L(0xFFC0182A.toInt())); g.restore() }
        g.restore()
    }
    private fun chinar(g: G2, x: Float, y: Float, s: Float, rot: Float, flip: Float, col: Int) {
        g.save(); g.translate(x, y); g.rotate(rot); g.scale(s * (.3f + .7f * flip), s)
        for (k in 0 until 5) { g.save(); g.rotate(-72f + k * 36f); g.translate(0f, -.6f); g.scale(.36f, .7f); g.fillPath(OA.leaf, col); g.restore() }
        g.line(0f, 0f, 0f, .9f, .1f, col); g.restore()
    }
    private fun crocus(g: G2, x: Float, y: Float, s: Float, t: Float) {
        val sw = sin(t * .9f) * 2f; g.save(); g.translate(x, y); g.rotate(sw)
        g.line(0f, 0f, 0f, -12f * s, .9f, L(0xFFE8E0C8.toInt())); g.line(-2f, 0f, -3f, -14f * s, .7f, L(0xFF4E7A34.toInt())); g.line(2f, 0f, 3f, -13f * s, .7f, L(0xFF4E7A34.toInt()))
        for (k in 0 until 3) OA.shape(g, OA.petal, (k - 1) * 2.4f * s, -16f * s, 2.4f * s, 5f * s, (k - 1) * 18f, L(0xFF8A5AC8.toInt()))
        for (k in 0 until 3) g.line(0f, -14f * s, (k - 1) * 2.5f * s, -19f * s, .7f, L(0xFFE0281A.toInt()))   // the saffron stigmas
        g.restore()
    }
    private fun deer(g: G2, x: Float, y: Float, s: Float, t: Float) {
        val col = L(0xFF6A3E22.toInt()); val graze = (sin(t * .5f) * .5f + .5f).let { it * it }
        g.save(); g.translate(x, y); g.scale(s, s)
        OA.ellipse(g, 0f, -26f, 16f, 7f, col)
        for (k in 0 until 4) { val lx = -11f + k * 7f; g.line(lx, -22f, lx + (if (k % 2 == 0) 1f else -1f), 0f, 2f, col) }
        val hx = 14f; val hy = -30f + graze * 18f
        g.line(12f, -28f, hx + 4f, hy - 8f, 4f, col); OA.ellipse(g, hx + 7f, hy - 9f, 5f, 2.6f, col)
        g.line(hx + 4f, hy - 12f, hx, hy - 24f, 1f, col); g.line(hx + 2f, hy - 18f, hx - 4f, hy - 22f, .8f, col); g.line(hx + 6f, hy - 12f, hx + 8f, hy - 24f, 1f, col); g.line(hx + 7f, hy - 18f, hx + 12f, hy - 22f, .8f, col)   // antlers
        g.line(-15f, -28f, -18f, -24f + sin(t * 3f) * 1.5f, 1.4f, col)
        g.restore()
    }
    private fun cat(g: G2, t: Float) {
        // Persian cat sitting on a mud-brick wall, fluffy tail swishing, blinking; a window lamp behind at night
        val wy = H - 26f; g.rect(0f, wy, W, 30f, L(0xFFB88A5A.toInt())); for (i in 0 until 12) g.line(i * 32f, wy, i * 32f, H, .6f, L(0x33000000)); g.line(0f, wy + 13f, W, wy + 13f, .6f, L(0x33000000))
        val x = 230f; val y = wy; val fur = L(0xFFF2EEE6.toInt()); val shade = L(0xFFD8D0C4.toInt())
        val tail = sin(t * 1.4f) * 18f + sin(t * 3.1f) * 4f
        g.save(); g.translate(x + 16f, y - 6f); g.rotate(-20f + tail); g.save(); g.scale(7f, 22f); g.translate(0f, -.9f); g.fillPath(OA.cypress, shade); g.restore(); g.restore()
        OA.ellipse(g, x, y - 16f, 20f, 17f, fur); OA.ellipse(g, x - 4f, y - 4f, 16f, 7f, shade)
        g.circle(x - 6f, y - 38f, 13f, fur)
        OA.shape(g, OA.drop, x - 15f, y - 47f, 4f, 7f, -20f, fur); OA.shape(g, OA.drop, x + 2f, y - 48f, 4f, 7f, 20f, fur)
        OA.shape(g, OA.drop, x - 15f, y - 46f, 2f, 4f, -20f, L(0xFFE8B8B8.toInt())); OA.shape(g, OA.drop, x + 2f, y - 47f, 2f, 4f, 20f, L(0xFFE8B8B8.toInt()))
        val blink = OA.fract(t * .22f); val open = if (blink < .04f) .15f else 1f
        for (sd in -1..1 step 2) { val ex = x - 6f + sd * 5f; OA.ellipse(g, ex, y - 39f, 2.6f, 2.4f * open, L(0xFF3AA0C8.toInt())); OA.ellipse(g, ex, y - 39f, .8f, 2f * open, 0xFF101010.toInt()) }
        g.circle(x - 6f, y - 34f, 1.2f, L(0xFFE89AA8.toInt()))
        for (sd in -1..1 step 2) for (k in 0 until 2) g.line(x - 6f + sd * 3f, y - 33f + k, x - 6f + sd * 14f, y - 35f + k * 3f, .4f, C.a(L(0xFF8A8A8A.toInt()), .7f))
    }
    private fun mouflon(g: G2, x: Float, y: Float, s: Float, t: Float) {
        val col = L(0xFF5A3A2A.toInt()); g.save(); g.translate(x, y); g.scale(s, s)
        OA.ellipse(g, 0f, -14f, 11f, 5.5f, col); for (k in 0 until 4) g.line(-8f + k * 5f, -10f, -8f + k * 5f, 0f, 1.6f, col)
        val look = sin(t * .4f) * 6f; g.save(); g.translate(10f, -18f); g.rotate(look); OA.ellipse(g, 3f, -2f, 4.5f, 3f, col); g.strokeArc(1f, -4f, 3.6f, 160f, 280f, 1.6f, L(0xFFC8A87A.toInt())); g.restore()
        g.restore()
    }
    private fun birch(g: G2, x: Float, y: Float, hh: Float, t: Float, i: Int) {
        val sw = sin(t * .6f + i) * 1f; g.save(); g.translate(x, y); g.rotate(sw)
        g.rect(-2.5f, -hh, 5f, hh, L(0xFFF4F2EE.toInt())); for (k in 0 until 8) g.rect(-2.5f + (k % 2) * 2f, -hh + k * hh / 8f + OA.hash(i * 9 + k) * 6f, 2f + OA.hash(k) * 1.5f, 1.2f, L(0xFF2A2A2A.toInt()))
        for (k in 0 until 5) { val by = -hh * (.5f + k * .1f); val d = if (k % 2 == 0) 1f else -1f; g.line(0f, by, d * 16f, by - 14f, .8f, L(0xFF5A4A44.toInt())) }
        g.restore()
    }
    private fun pond(g: G2, t: Float) {
        val px = 180f; val py = H - 26f
        OA.ellipse(g, px, py, 90f, 18f, L(0xFF8A7A6A.toInt())); OA.ellipse(g, px, py, 84f, 15f, L(0xFF2E6A8A.toInt()))
        for (k in 0 until 3) { val a = t * (.5f + k * .12f) + k * 2.1f; val fx = px + cos(a) * (50f - k * 12f); val fy = py + sin(a) * (9f - k * 2f); val dir = -sin(a)
            val beat = sin(t * 8f + k) * 20f
            g.save(); g.translate(fx, fy); g.scale(if (dir >= 0) 1f else -1f, .7f); g.rotate(cos(a) * 10f)
            g.save(); g.translate(-6f, 0f); g.rotate(beat); g.scale(6f, 6f); g.fillPath(OA.fishTail, L(0xEEFF8A2A.toInt())); g.restore()
            g.save(); g.scale(8f, 8f); g.fillPath(OA.fishBody, L(0xFFFF7A1A.toInt())); g.restore(); g.restore() }
        for (k in 0 until 2) { val ph = OA.fract(t * .3f + k * .5f); g.save(); g.translate(px - 30f + k * 60f, py - 2f); g.scale(1f, .25f); g.strokeCircle(0f, 0f, 3f + ph * 16f, 2.4f, C.a(-1, .5f * (1f - ph))); g.restore() }
        OA.ellipse(g, px - 50f, py - 6f, 9f, 2.2f, L(0xFF3E8A3A.toInt())); OA.ellipse(g, px + 40f, py + 6f, 8f, 2f, L(0xFF3E8A3A.toInt()))
    }
}

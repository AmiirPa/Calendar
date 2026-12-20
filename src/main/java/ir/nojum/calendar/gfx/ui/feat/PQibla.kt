package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.MoonCalc
import ir.nojum.calendar.cal.Qibla
import ir.nojum.calendar.cal.SolarCalc
import ir.nojum.calendar.conv.WeatherText
import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

/** qibla: bearing + distance to the Kaaba, compass visual, sun-based qibla times. */
object QiblaPage : FPage() {
    /** Device heading in degrees from true north (set by the sensor layer; null = no sensor → north is up). */
    @JvmStatic @Volatile var heading: Float? = null
    private var shown = 0f
    private var mode = 0
    /** Plain compass: big heading readout, cardinal names, sun azimuth now. */
    private fun compassMode(): List<Node> {
        val c = PlaceStore.current
        val names = listOf("شمال", "شمال شرقی", "شرق", "جنوب شرقی", "جنوب", "جنوب غربی", "غرب", "شمال غربی")
        val card = GlassCard(Custom(380f) { g, w, h ->
            val cx = w / 2; val cy = 190f; val R = min(w, 380f) / 2 - 16f; val hd = heading
            if (hd != null) { val d = norm180((hd - shown).toDouble()).toFloat(); shown += d * min(1f, Ui.dt * 10f); if (abs(d) > .05f) Ui.frame() } else shown = 0f
            g.radial(cx, cy, R + 24f, intArrayOf(C.a(Theme.accent, .18f), C.a(Theme.accent, 0f)))
            g.circle(cx, cy, R, 0x88070512.toInt()); g.strokeCircle(cx, cy, R, 2f, C.a(Theme.accent, .7f)); g.strokeCircle(cx, cy, R * .62f, 1f, 0x22FFFFFF)
            g.save(); g.translate(cx, cy); g.rotate(-shown)
            for (i in 0 until 120) { val a = Math.toRadians(i * 3.0 - 90); val major = i % 10 == 0; val r0 = R - (if (major) 18f else if (i % 5 == 0) 11f else 6f)
                g.line((cos(a) * r0).toFloat(), (sin(a) * r0).toFloat(), (cos(a) * (R - 2f)).toFloat(), (sin(a) * (R - 2f)).toFloat(), if (major) 2f else .8f, if (major) Theme.TEXT else 0x55FFFFFF) }
            for (k in 0 until 8) { val a = Math.toRadians(k * 45.0 - 90); val r = R - 34f
                g.save(); g.translate((cos(a) * r).toFloat(), (sin(a) * r).toFloat()); g.rotate(shown); g.text(if (k % 2 == 0) names[k] else Fa.d(k * 45), 0f, 0f, if (k % 2 == 0) 14f else 10f, if (k == 0) Theme.RED else if (k % 2 == 0) Theme.TEXT else Theme.TEXT3, 0, 2); g.restore() }
            // sun direction marker
            val sunAz = try { ir.nojum.calendar.astro.RiseSet.horizontal(ir.nojum.calendar.astro.Body.SUN, Feat.now, ir.nojum.calendar.astro.Observer(c.lat, c.lon)).azimuthDeg } catch (_: Throwable) { Double.NaN }
            if (!sunAz.isNaN()) { val a = Math.toRadians(sunAz - 90); val r = R * .62f; g.circle((cos(a) * r).toFloat(), (sin(a) * r).toFloat(), 8f, 0xFFFFD25A.toInt()) }
            g.restore()
            g.fillPath(Path2().moveTo(cx, cy - R + 6f).lineTo(cx + 9f, cy - R + 26f).lineTo(cx - 9f, cy - R + 26f).close(), Theme.RED)
            g.circle(cx, cy, 58f, 0xEE0B0914.toInt()); g.strokeCircle(cx, cy, 58f, 1.2f, C.a(Theme.accent, .6f))
            val hv = (((hd ?: 0f) % 360f) + 360f) % 360f
            g.glowText(if (hd == null) "—" else "${Fa.d(hv.roundToInt())}°", cx, cy - 8f, 30f, Theme.TEXT, C.a(Theme.accent, .5f), 10f, 0, 2)
            g.text(if (hd == null) "حسگر خاموش" else names[((hv + 22.5f) / 45f).toInt() % 8], cx, cy + 26f, 13f, Theme.accent, 0, 1)
        }, pad = 8f, glow = Theme.accent)
        return listOf(card, FW.note("دایره‌ی زرد: جهت خورشید در این لحظه. برای دقت بیشتر، گوشی را صاف نگه دارید و اگر خواست، با حرکت ۸ شکل کالیبره کنید. جهت نشان‌داده‌شده شمال جغرافیایی است.", 1))
    }

    override fun onOpen(app: NojumApp) { PlaceStore.init(app.s) }

    override fun content(app: NojumApp): List<Node> {
        val c = PlaceStore.current
        val brg = Qibla.bearing(c.lat, c.lon); val dist = Qibla.distanceKm(c.lat, c.lon)
        val out = ArrayList<Node>()
        out += SelChips(listOf("قبله‌نما", "قطب‌نما"), mode) { mode = it; refresh() }
        if (mode == 1) { out.addAll(compassMode()); return out }
        out += GlassCard(Column(arrayListOf(compass(brg), Custom(40f) { g, w, h ->
            val hd = heading
            val txt = if (hd == null) "شمال بالای صفحه است · قطب‌نمای گوشی را فعال کنید" else if (abs(norm180(brg - hd)) < 3) "رو به قبله هستید" else "گوشی را بچرخانید تا عقربه‌ی طلایی بالا بایستد"
            g.text(g.ellip(txt, w, 12.5f), w / 2, h / 2, 12.5f, if (hd != null && abs(norm180(brg - hd)) < 3) Theme.GREEN else Theme.TEXT2, 0, 1)
        }), gap = 4f), pad = 12f, glow = Theme.accent)
        out += FW.tiles(listOf(
            Triple("زاویه قبله از شمال", FT.num(brg, 1) + "°", Theme.accent),
            Triple("جهت", WeatherText.windDirection(brg), Theme.accent2),
            Triple("فاصله تا کعبه", "${FT.group(dist.roundToLong())} کیلومتر", FW.VIOLET)), 3, 70f, 15f)
        out += FW.card(FW.kv(listOf("مکان" to c.name, "مختصات" to "${FT.num(c.lat, 3)}°، ${FT.num(c.lon, 3)}°", "کعبه" to "${FT.num(Qibla.KAABA_LAT, 4)}°، ${FT.num(Qibla.KAABA_LON, 4)}°")),
            FW.pills(listOf("تغییر مکان" to { Feat.openFeature(app, "places") }, "اوقات شرعی" to { Feat.openFeature(app, "prayer") })))
        out += sunCard(c, brg)
        out += kaabaCard()
        out += FW.note("زاویه‌ی قبله بر پایه‌ی کوتاه‌ترین مسیر روی کره (دایره‌ی عظیمه) و فاصله با روش وینسنتی روی بیضوی WGS-84 محاسبه شده است. قطب‌نمای گوشی را از اشیای فلزی و آهنربا دور نگه دارید.", 1)
        return out
    }

    private fun norm180(a: Double): Double { var x = (a % 360 + 360) % 360; if (x > 180) x -= 360; return x }

    private fun compass(brg: Double) = Custom(330f) { g, w, h ->
        val cx = w / 2; val cy = h / 2; val R = min(w, h) / 2 - 12f
        val hd = heading
        if (hd != null) { val d = norm180((hd - shown).toDouble()).toFloat(); shown += d * min(1f, Ui.dt * 10f); if (abs(d) > .05f) Ui.frame() } else shown = 0f
        val aligned = hd != null && abs(norm180(brg - hd)) < 3
        val glow = if (aligned) Theme.GREEN else Theme.accent
        g.radial(cx, cy, R + 30f, intArrayOf(C.a(glow, .22f), C.a(glow, .06f), C.a(glow, 0f)), floatArrayOf(0f, .7f, 1f))
        g.circle(cx, cy, R, 0x66070512)
        g.strokeCircle(cx, cy, R, 1.5f, C.a(Theme.accent, .55f)); g.strokeCircle(cx, cy, R - 34f, 1f, 0x22FFFFFF); g.strokeCircle(cx, cy, R * .35f, 1f, 0x18FFFFFF)
        g.save(); g.translate(cx, cy); g.rotate(-shown)
        for (i in 0 until 72) {
            val a = Math.toRadians(i * 5.0 - 90); val major = i % 18 == 0; val mid = i % 6 == 0
            val r0 = R - (if (major) 16f else if (mid) 11f else 6f)
            g.line((cos(a) * r0).toFloat(), (sin(a) * r0).toFloat(), (cos(a) * (R - 2f)).toFloat(), (sin(a) * (R - 2f)).toFloat(), if (major) 2f else 1f, if (major) Theme.TEXT else 0x66FFFFFF)
        }
        val names = listOf("شمال", "شرق", "جنوب", "غرب")
        for ((i, n) in names.withIndex()) {
            val a = Math.toRadians(i * 90.0 - 90); val r = R - 26f
            g.save(); g.translate((cos(a) * r).toFloat(), (sin(a) * r).toFloat()); g.rotate(shown)
            g.text(n, 0f, 0f, 12f, if (i == 0) Theme.RED else Theme.TEXT2, 0, 2); g.restore()
        }
        for (k in 1..11) if (k % 3 != 0) { val a = Math.toRadians(k * 30.0 - 90); val r = R - 26f
            g.save(); g.translate((cos(a) * r).toFloat(), (sin(a) * r).toFloat()); g.rotate(shown); g.text(Fa.d(k * 30), 0f, 0f, 9.5f, Theme.TEXT3, 0, 0); g.restore() }
        // north needle
        g.fillPath(Path2().moveTo(0f, -(R - 44f)).lineTo(7f, 0f).lineTo(-7f, 0f).close(), C.a(Theme.RED, .85f))
        g.fillPath(Path2().moveTo(0f, R - 44f).lineTo(7f, 0f).lineTo(-7f, 0f).close(), 0x55FFFFFF)
        // qibla arrow + kaaba
        g.save(); g.rotate(brg.toFloat())
        val len = R - 40f
        g.shadowRRect(-3f, -len, 6f, len, 3f, 10f, C.a(glow, .8f))
        g.gradRRect(-3f, -len, 6f, len, 3f, 0f, -len, 0f, 0f, intArrayOf(glow, C.a(glow, .2f)))
        g.fillPath(Path2().moveTo(0f, -len - 14f).lineTo(11f, -len + 4f).lineTo(-11f, -len + 4f).close(), glow)
        g.save(); g.translate(0f, -R - 2f); g.rotate(-brg.toFloat() + shown)
        g.radial(0f, 0f, 26f, intArrayOf(C.a(glow, .6f), C.a(glow, 0f)))
        g.rrect(-11f, -11f, 22f, 22f, 3f, 0xFF111111.toInt()); g.rect(-11f, -6f, 22f, 4f, 0xFFE8C26A.toInt()); g.strokeRRect(-11f, -11f, 22f, 22f, 3f, 1f, 0x88E8C26A.toInt())
        g.restore(); g.restore()
        g.restore()
        // centre readout
        g.circle(cx, cy, 44f, 0xE60B0914.toInt()); g.strokeCircle(cx, cy, 44f, 1.2f, C.a(glow, .6f))
        g.glowText(FT.num(brg, 1) + "°", cx, cy - 6f, 20f, glow, C.a(glow, .6f), 8f, 0, 2)
        g.text("قبله", cx, cy + 18f, 11.5f, Theme.TEXT2, 0, 1)
        // fixed top marker (device forward)
        g.fillPath(Path2().moveTo(cx, cy - R - 10f).lineTo(cx + 7f, cy - R + 2f).lineTo(cx - 7f, cy - R + 2f).close(), Theme.TEXT)
    }

    /** Times today when the sun stands in the qibla direction (face the sun) or opposite (shadow points to qibla). */
    private fun sunCard(c: PlaceStore.Cur, brg: Double): Node {
        val jdn = FT.todayJdn(); val z = FT.zone()
        val t0 = FT.midnight(jdn, z)
        var face: Long? = null; var shadow: Long? = null
        var prevA = Double.NaN; var prevB = Double.NaN
        var t = t0
        while (t < t0 + 86_400_000L) {
            val jd = CalMath.millisToJd(t); val p = SolarCalc.position(jd); val hz = MoonCalc.horizontal(p.ra, p.dec, jd, c.lat, c.lon)
            val a = norm180(hz.az - brg); val b = norm180(hz.az - brg - 180)
            if (hz.alt > 2) {
                if (!prevA.isNaN() && prevA * a <= 0 && abs(a) < 20) face = t
                if (!prevB.isNaN() && prevB * b <= 0 && abs(b) < 20) shadow = t
                prevA = a; prevB = b
            } else { prevA = Double.NaN; prevB = Double.NaN }
            t += 60_000L
        }
        val rows = ArrayList<Pair<String, String>>()
        rows += "خورشید درست در جهت قبله" to (face?.let { FT.hm(it, z) } ?: "امروز رخ نمی‌دهد")
        rows += "سایه‌ی شاخص رو به قبله" to (shadow?.let { FT.hm(it, z) } ?: "امروز رخ نمی‌دهد")
        return FW.card(FW.title("قبله‌یابی با خورشید", "بی‌نیاز از قطب‌نما · ${FT.jLong(jdn)}"), FW.kv(rows, Theme.accent),
            FW.note("در این لحظه‌ها رو به خورشید بایستید یا امتداد سایه‌ی یک میله‌ی قائم را دنبال کنید.", 1))
    }

    private fun kaabaCard(): Node {
        val z = FT.zone(); val y = FT.zdt(Feat.now, z).year
        val rows = try { Qibla.sunOverKaabaJdUT(y).map { jd -> val ms = CalMath.jdToMillis(jd); FT.jLong(FT.jdnOf(ms, z)) to FT.hm(ms, z) } } catch (_: Exception) { emptyList() }
        return FW.card(FW.title("رصد قبله (خورشید بر فراز کعبه)", "به وقت ${PlaceStore.current.name}"), FW.kv(rows, Theme.accent2),
            FW.note("در این دو لحظه خورشید عمود بر کعبه است؛ هرجا خورشید پیداست، سایه‌ی اجسام قائم درست پشت به قبله می‌افتد.", 1))
    }
}

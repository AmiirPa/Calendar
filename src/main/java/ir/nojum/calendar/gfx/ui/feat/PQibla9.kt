package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.cal.Qibla
import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

/** Offline vector world map (Natural Earth 1:50m admin-0 outlines, public domain) with Persian country names. */
object GeoMap {
    class Country(val fa: String, val en: String, val iso: String, val rings: List<ShortArray>)
    val countries: List<Country> by lazy {
        val l = ArrayList<Country>()
        try { java.io.DataInputStream(java.io.BufferedInputStream(ir.nojum.calendar.core.Res.open("geo/world50.bin"))).use { d ->
            val n = d.readInt()
            repeat(n) {
                fun str(): String { val b = ByteArray(d.readUnsignedShort()); d.readFully(b); return String(b, Charsets.UTF_8) }
                val fa = str(); val en = str(); val iso = ByteArray(2).also { d.readFully(it) }.toString(Charsets.US_ASCII)
                val rings = ArrayList<ShortArray>()
                repeat(d.readUnsignedShort()) { val np = d.readUnsignedShort(); val a = ShortArray(np * 2); for (i in 0 until np * 2) a[i] = d.readShort(); rings += a }
                l += Country(fa, en, iso, rings)
            } } } catch (t: Throwable) { t.printStackTrace() }
        l
    }
    /** Azimuthal-equidistant projection about (lat0, lon0): returns (x, y) in units of radians of arc (north up), or null when beyond [maxC] rad. */
    fun aeqd(lat0: Double, lon0: Double, lat: Double, lon: Double, maxC: Double = 2.8): DoubleArray? {
        val p0 = Math.toRadians(lat0); val p = Math.toRadians(lat); val dl = Math.toRadians(lon - lon0)
        val cc = (sin(p0) * sin(p) + cos(p0) * cos(p) * cos(dl)).coerceIn(-1.0, 1.0); val c = acos(cc)
        if (c > maxC) return null
        val k = if (c < 1e-9) 1.0 else c / sin(c)
        return doubleArrayOf(k * cos(p) * sin(dl), -k * (cos(p0) * sin(p) - sin(p0) * cos(p) * cos(dl)))
    }
    /** Great-circle bearing (deg from true north) and central angle (rad). */
    fun bearing(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val p1 = Math.toRadians(lat1); val p2 = Math.toRadians(lat2); val dl = Math.toRadians(lon2 - lon1)
        return (Math.toDegrees(atan2(sin(dl) * cos(p2), cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl))) + 360) % 360
    }
    fun central(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val p1 = Math.toRadians(lat1); val p2 = Math.toRadians(lat2); val dl = Math.toRadians(lon2 - lon1)
        return acos((sin(p1) * sin(p2) + cos(p1) * cos(p2) * cos(dl)).coerceIn(-1.0, 1.0))
    }
    /** Draws land outlines in the azimuthal-equidistant view: centre (cx, cy), [scale] dp per radian, clipped to radius R. */
    fun drawAeqd(g: G2, lat0: Double, lon0: Double, cx: Float, cy: Float, R: Float, scale: Float, land: Int, border: Int, labels: Boolean) {
        val maxC = (R / scale * 1.25).coerceAtMost(2.9)
        for (c in countries) {
            var lx = 0.0; var ly = 0.0; var ln = 0
            for (r in c.rings) {
                val p = Path2(); var started = false; var any = false
                var i = 0
                while (i < r.size) {
                    val q = aeqd(lat0, lon0, r[i + 1] / 100.0, r[i] / 100.0, maxC)
                    if (q != null) { val x = cx + (q[0] * scale).toFloat(); val y = cy + (q[1] * scale).toFloat()
                        if (!started) { p.moveTo(x, y); started = true } else p.lineTo(x, y); any = true; lx += x; ly += y; ln++ }
                    i += 2
                }
                if (any) { p.close(); g.fillPath(p, land); g.strokePath(p, .6f, border) }
            }
            if (labels && ln > 40) { val x = (lx / ln).toFloat(); val y = (ly / ln).toFloat(); if (hypot(x - cx, y - cy) < R - 16f && c.fa.isNotEmpty()) g.text(c.fa, x, y, 9f, C.a(border, .9f), 0, 1) }
        }
    }
}

/**
 * v9 advanced qibla: compass (rotation-vector heading, low-pass, WMM declination → true north), big qibla arrow with a
 * Kaaba marker and alignment glow/haptic, deviation text, location + accuracy rows, magnetic interference warning,
 * figure-8 calibration sheet, and an offline great-circle map.
 */
object Qibla9 : FPage() {
    /** Magnetic heading (deg, from the rotation-vector sensor), WMM declination (deg, east +), sensor accuracy 0..3, field strength µT. */
    @JvmStatic @Volatile var magHeading: Float? = null
    @JvmStatic @Volatile var declination = Float.NaN
    @JvmStatic @Volatile var accuracy = -1
    @JvmStatic @Volatile var fieldUT = Float.NaN
    /** Called by the Android sensor layer. */
    @JvmStatic fun setSensor(mag: Float, decl: Float, acc: Int, field: Float) { magHeading = mag; declination = decl; if (acc >= 0) accuracy = acc; if (!field.isNaN()) fieldUT = field; Ui.frame() }
    @JvmStatic fun clearSensor() { magHeading = null }
    private var tab = 0
    private var sx = 0.0; private var sy = 1.0; private var smoothInit = false
    private var wasAligned = false
    /** True-north heading after low-pass smoothing on the unit circle (no 359→0 jump). */
    private fun trueHeading(): Float? {
        val m = magHeading ?: return null
        val t = m + (if (declination.isNaN()) 0f else declination)
        val a = Math.toRadians(t.toDouble())
        if (!smoothInit) { sx = sin(a); sy = cos(a); smoothInit = true } else { val k = min(1.0, Ui.dt * 8.0); sx += (sin(a) - sx) * k; sy += (cos(a) - sy) * k; if (abs(sin(a) - sx) + abs(cos(a) - sy) > .002) Ui.frame() }
        return ((Math.toDegrees(atan2(sx, sy)) + 360) % 360).toFloat()
    }
    private fun norm180(a: Double): Double { var x = (a % 360 + 360) % 360; if (x > 180) x -= 360; return x }
    val accNames = listOf("نامعتبر", "ضعیف", "متوسط", "خوب")

    override fun onOpen(app: NojumApp) { PlaceStore.init(app.s); smoothInit = false }

    override fun content(app: NojumApp): List<Node> {
        val c = PlaceStore.current
        val brg = Qibla.bearing(c.lat, c.lon); val dist = Qibla.distanceKm(c.lat, c.lon)
        val out = ArrayList<Node>()
        out += Seg(listOf("جهت‌نما", "نقشه"), tab) { tab = it; refresh() }
        if (tab == 1) { out.addAll(mapTab(app, c.lat, c.lon, brg, dist, c.name)); return out }
        out += Row(listOf(Spacer(1f), CleanHome.pillButton("کالیبره کردن", "infinity", Theme.accent) { calibrate(app) }), floatArrayOf(1f, 1f), gap = 10f)
        out += Custom(360f) { g, w, h -> dial(g, w, h, brg) }
        out += Custom(64f) { g, w, h ->
            val hd = trueHeading()
            if (hd == null) { g.text("حسگر جهت در دسترس نیست · شمال بالای صفحه است", w / 2, 22f, 14f, Theme.TEXT2, 0, 1); g.text("زاویه‌ی قبله از شمال حقیقی: ${FT.num(brg, 1)}°", w / 2, 48f, 13f, Theme.accent, 0, 1); return@Custom }
            val dev = norm180(brg - hd); val al = abs(dev) < 3
            g.text(if (al) "رو به قبله هستید" else "${Fa.d(abs(dev).roundToInt())} درجه انحراف از قبله", w / 2, 22f, 22f, if (al) Theme.GREEN else Theme.TEXT, 0, 2)
            g.text(if (al) "در محدوده‌ی ±۳ درجه" else if (dev > 0) "گوشی را به راست بچرخانید" else "گوشی را به چپ بچرخانید", w / 2, 50f, 12.5f, Theme.TEXT3, 0, 0)
        }
        out += FW.tiles(listOf(
            Triple("قبله از شمال حقیقی", FT.num(brg, 1) + "°", Theme.accent),
            Triple("قبله از شمال مغناطیسی", if (declination.isNaN()) "—" else FT.num(((brg - declination) % 360 + 360) % 360, 1) + "°", Theme.accent2),
            Triple("فاصله تا کعبه", "${FT.group(dist.roundToLong())} کیلومتر", FW.VIOLET)), 3, 70f, 14f)
        out += row(app, "pin", "موقعیت شما ${c.name}", null, true) { Feat.openFeature(app, "places") }
        out += Custom(56f, { calibrate(app) }) { g, w, h ->
            GlassCard.clean(g, 0f, 0f, w, h, 18f)
            val acc = accuracy; val col = when (acc) { 3 -> Theme.GREEN; 2 -> 0xFFE0A21B.toInt(); 1, 0 -> Theme.RED; else -> Theme.TEXT3 }
            for (i in 0..2) g.rrect(w - 30f + i * 7f, h / 2 + 8f - (i + 1) * 6f, 4f, (i + 1) * 6f, 1.5f, if (acc - 1 >= i) col else C.a(col, .25f))
            g.rect(w - 46f, 14f, 1.2f, h - 28f, Theme.HAIRLINE)
            val label = "دقت جهت‌یابی "; val v = if (acc < 0) "نامشخص" else accNames[acc.coerceIn(0, 3)]
            g.text(label, w - 58f, h / 2, 14f, Theme.TEXT, 1, 1); g.text(v, w - 58f - g.textWidth(label, 14f, 1), h / 2, 14f, col, 1, 2)
            Icons.draw(g, "help", 24f, h / 2, 24f, Theme.TEXT2, 1.8f)
        }
        val f = fieldUT
        if (!f.isNaN() && (f < 25f || f > 65f)) out += GlassCard(Custom(66f) { g, w, h ->
            g.exact { e -> e.rrect(-14f, -14f, w + 28f, h + 28f, 24f, C.a(0xFFE0323F.toInt(), if (Theme.isLight) .10f else .18f)) }
            Icons.draw(g, "wave", 22f, h / 2, 26f, Theme.RED, 2f)
            g.text("تداخل مغناطیسی: ${FT.num(f.toDouble(), 0)} میکروتسلا", w - 4f, 18f, 14.5f, Theme.RED, 1, 2)
            g.text("میدان عادی زمین ۲۵ تا ۶۵ است · گوشی را از فلز دور کنید و ۸ بکشید", w - 4f, 46f, 11.5f, Theme.TEXT2, 1, 0)
        }, pad = 14f)
        out += FW.card(FW.kv(listOf(
            "انحراف مغناطیسی (WMM)" to (if (declination.isNaN()) "در انتظار حسگر" else "${FT.num(abs(declination.toDouble()), 1)}° ${if (declination >= 0) "شرقی" else "غربی"}"),
            "شمال نمایش‌داده‌شده" to "شمال حقیقی (جغرافیایی)",
            "مختصات" to "${FT.num(c.lat, 3)}°، ${FT.num(c.lon, 3)}°",
            "کعبه" to "${FT.num(Qibla.KAABA_LAT, 4)}°، ${FT.num(Qibla.KAABA_LON, 4)}°")))
        out += FW.note("زاویه‌ی قبله کوتاه‌ترین مسیر روی کره (دایره‌ی عظیمه) است و فاصله با روش وینسنتی روی بیضوی WGS-84 محاسبه می‌شود. جهت گوشی از حسگر بردار چرخش با صافی پایین‌گذر به دست می‌آید و انحراف مغناطیسی با مدل جهانی WMM (کلاس GeomagneticField اندروید) به شمال حقیقی تبدیل می‌شود. دقت واقعی به حسگر و محیط بستگی دارد.", 1)
        return out
    }

    private fun row(app: NojumApp, icon: String, text: String, sub: String?, chevron: Boolean, onTap: () -> Unit) = Custom(56f, onTap) { g, w, h ->
        GlassCard.clean(g, 0f, 0f, w, h, 18f)
        Icons.draw(g, icon, w - 24f, h / 2, 22f, Theme.accent2, 2f)
        g.rect(w - 46f, 14f, 1.2f, h - 28f, Theme.HAIRLINE)
        g.text(g.ellip(text, w - 110f, 14f, 1), w - 58f, h / 2, 14f, Theme.TEXT, 1, 1)
        if (chevron) Icons.draw(g, "chevron", 22f, h / 2, 20f, Theme.TEXT2, 2f)
    }

    private fun dial(g: G2, w: Float, h: Float, brg: Double) {
        val cx = w / 2; val cy = h / 2 + 6f; val R = min(w, h) / 2 - 22f
        val hd = trueHeading()
        val rot = hd ?: 0f
        val dev = if (hd != null) norm180(brg - hd) else 0.0
        val aligned = hd != null && abs(dev) < 3
        if (aligned && !wasAligned) Ui.haptic(); wasAligned = aligned
        val acc = if (aligned) Theme.GREEN else Theme.accent
        if (aligned) g.radial(cx, cy, R + 34f, intArrayOf(C.a(acc, .28f), C.a(acc, .08f), C.a(acc, 0f)), floatArrayOf(0f, .75f, 1f))
        g.circle(cx, cy, R, Theme.CARD); g.strokeCircle(cx, cy, R, 3f, acc)
        g.save(); g.translate(cx, cy); g.rotate(-rot)
        for (i in 0 until 72) { val a = Math.toRadians(i * 5.0 - 90); val major = i % 6 == 0; val r0 = R - (if (major) 16f else 8f)
            g.line((cos(a) * r0).toFloat(), (sin(a) * r0).toFloat(), (cos(a) * (R - 4f)).toFloat(), (sin(a) * (R - 4f)).toFloat(), if (major) 2.2f else 1f, if (major) C.a(Theme.accent, .8f) else Theme.HAIRLINE) }
        val names = listOf("شمال", "شرق", "جنوب", "غرب")
        for (k in 0 until 4) { val a = Math.toRadians(k * 90.0 - 90); val r = R - 34f
            g.save(); g.translate((cos(a) * r).toFloat(), (sin(a) * r).toFloat()); g.rotate(rot); g.text(names[k], 0f, 0f, 13f, if (k == 0) Theme.RED else Theme.TEXT2, 0, 2); g.restore() }
        // magnetic north marker (small) when declination is known
        if (!declination.isNaN()) { val a = Math.toRadians(-declination.toDouble() - 90); val r = R - 4f
            g.circle((cos(a) * r).toFloat(), (sin(a) * r).toFloat(), 4f, Theme.TEXT3) }
        // qibla arrow from the centre to the bearing
        g.save(); g.rotate(brg.toFloat())
        val L = R - 44f
        val p = Path2().moveTo(0f, -L).lineTo(24f, -L + 46f).lineTo(9f, -L + 40f).lineTo(9f, 6f).lineTo(-9f, 6f).lineTo(-9f, -L + 40f).lineTo(-24f, -L + 46f).close()
        g.fillPath(p, C.a(acc, .92f))
        g.restore()
        val ka = Math.toRadians(brg - 90); val kr = R + 2f
        val kx = (cos(ka) * kr).toFloat(); val ky = (sin(ka) * kr).toFloat()
        g.save(); g.translate(kx, ky); g.rotate(rot)
        g.circle(0f, 0f, 21f, Theme.CARD); g.strokeCircle(0f, 0f, 21f, 3f, acc); g.exact { e -> Icons.draw(e, "kaaba", 0f, 0f, 24f, 0xFF1A1A1A.toInt(), 2f) }
        g.restore()
        g.restore()
        // fixed phone-direction marker
        g.fillPath(Path2().moveTo(cx, cy - R - 20f + 22f).lineTo(cx - 11f, cy - R - 20f).lineTo(cx + 11f, cy - R - 20f).close(), Theme.accent2)
        g.circle(cx, cy, 8f, Theme.CARD); g.strokeCircle(cx, cy, 8f, 2.5f, acc)
    }

    /** Figure-8 calibration bottom sheet with an animated vector phone tracing a lemniscate. */
    fun calibrate(app: NojumApp) {
        val body = Column(arrayListOf(
            Label("گوشی را چند بار در هوا به شکل عدد ۸ (بی‌نهایت) حرکت دهید و در هر محور بچرخانید تا «دقت جهت‌یابی» خوب شود.", 13f, Theme.TEXT2, 0, 1),
            Custom(260f) { g, w, h ->
                g.rrect(0f, 0f, w, h, 20f, Theme.CHIP)
                val cx = w / 2; val cy = h / 2; val A = min(w * .38f, 150f)
                val path = Path2(); for (i in 0..120) { val t = i / 120.0 * 2 * PI; val d = 1 + sin(t).pow(2); val x = cx + (A * cos(t) / d).toFloat(); val y = cy + (A * sin(t) * cos(t) / d).toFloat(); if (i == 0) path.moveTo(x, y) else path.lineTo(x, y) }
                for (i in 0 until 60) { val t0 = i / 60.0 * 2 * PI; val d = 1 + sin(t0).pow(2); g.circle(cx + (A * cos(t0) / d).toFloat(), cy + (A * sin(t0) * cos(t0) / d).toFloat(), 2.2f, C.a(Theme.accent, .5f)) }
                val t = (Ui.now % 3000L) / 3000.0 * 2 * PI; val d = 1 + sin(t).pow(2)
                val px = cx + (A * cos(t) / d).toFloat(); val py = cy + (A * sin(t) * cos(t) / d).toFloat()
                val dt = 0.01; val d2 = 1 + sin(t + dt).pow(2); val ang = Math.toDegrees(atan2(A * sin(t + dt) * cos(t + dt) / d2 - A * sin(t) * cos(t) / d, A * cos(t + dt) / d2 - A * cos(t) / d)).toFloat()
                g.save(); g.translate(px, py); g.rotate(ang + 90f)
                g.rrect(-17f, -30f, 34f, 60f, 8f, 0xFF262838.toInt()); g.rrect(-14f, -26f, 28f, 50f, 5f, Theme.accent)
                g.circle(0f, 26f, 1.8f, 0xFF9AA0C0.toInt()); g.restore()
                Ui.ambient()   // v12.4: sensor events redraw; no extra vsync loop
            }), gap = 12f)
        val d = Dialog("کالیبره کردن قبله‌نما", body, listOf("انجام شد" to {}))
        d.sheet = true
        Feat.showDialog(app, d)
    }

    private fun mapTab(app: NojumApp, lat: Double, lon: Double, brg: Double, dist: Double, name: String): List<Node> {
        val kLat = Qibla.KAABA_LAT; val kLon = Qibla.KAABA_LON
        val cAng = GeoMap.central(lat, lon, kLat, kLon)
        val map = Custom(420f) { g, w, h ->
            val cx = w / 2; val cy = h / 2; val R = min(w, h) / 2 - 6f
            val scale = (R * .78f / max(cAng, 0.05)).toFloat()
            g.cached("qmap|$lat|$lon|${w.toInt()}|${Theme.paletteKey}", 0f, 0f, w, h) { c ->
                c.save(); c.clipRRect(cx - R, cy - R, 2 * R, 2 * R, R)
                c.rect(cx - R, cy - R, 2 * R, 2 * R, if (Theme.isLight) 0xFFDDE7F7.toInt() else 0xFF14233A.toInt())
                // graticule every 10° (projected lines)
                for (la in -80..80 step 10) { val p = Path2(); var st = false; for (lo in -180..180 step 3) { val q = GeoMap.aeqd(lat, lon, la.toDouble(), lo.toDouble(), R / scale * 1.3) ; if (q == null) { st = false; continue }; val x = cx + (q[0] * scale).toFloat(); val y = cy + (q[1] * scale).toFloat(); if (!st) { p.moveTo(x, y); st = true } else p.lineTo(x, y) }; c.strokePath(p, .5f, C.a(Theme.accent, .15f)) }
                for (lo in -180..170 step 10) { val p = Path2(); var st = false; for (la in -88..88 step 2) { val q = GeoMap.aeqd(lat, lon, la.toDouble(), lo.toDouble(), R / scale * 1.3); if (q == null) { st = false; continue }; val x = cx + (q[0] * scale).toFloat(); val y = cy + (q[1] * scale).toFloat(); if (!st) { p.moveTo(x, y); st = true } else p.lineTo(x, y) }; c.strokePath(p, .5f, C.a(Theme.accent, .15f)) }
                GeoMap.drawAeqd(c, lat, lon, cx, cy, R, scale, if (Theme.isLight) 0xFFF8F7FD.toInt() else 0xFF262A40.toInt(), if (Theme.isLight) 0xFF8A8FB5.toInt() else 0xFF6B7299.toInt(), true)
                c.restore()
            }
            g.strokeCircle(cx, cy, R, 2f, Theme.accent)
            // in this projection every great circle through the centre is a straight line: the qibla path is exact
            // review 3-H2: the projection is defined up to π (antipode); no «!!» inside a painter (Papeete, Pitcairn, Rarotonga crashed)
            val q = GeoMap.aeqd(lat, lon, kLat, kLon, maxC = PI) ?: doubleArrayOf(0.0, 0.0)
            val kx = cx + (q[0] * scale).toFloat(); val ky = cy + (q[1] * scale).toFloat()
            g.line(cx, cy, kx, ky, 3f, Theme.accent2)
            g.circle(cx, cy, 6f, Theme.accent); g.strokeCircle(cx, cy, 10f, 2f, C.a(Theme.accent, .5f))
            g.circle(kx, ky, 15f, Theme.CARD); g.strokeCircle(kx, ky, 15f, 2.5f, Theme.accent2); g.exact { e -> Icons.draw(e, "kaaba", kx, ky, 18f, 0xFF1A1A1A.toInt(), 2f) }
            g.text("ش", cx, cy - R + 14f, 12f, Theme.RED, 0, 2)
            g.text(name, cx, cy + 22f, 11.5f, Theme.TEXT, 0, 2)
        }
        return listOf(GlassCard(map, pad = 8f),
            FW.tiles(listOf(Triple("زاویه از شمال حقیقی", FT.num(brg, 1) + "°", Theme.accent), Triple("فاصله‌ی دایره‌ی عظیمه", "${FT.group(dist.roundToLong())} کیلومتر", Theme.accent2),
                Triple("زاویه‌ی مرکزی", FT.num(Math.toDegrees(cAng), 2) + "°", FW.VIOLET)), 3, 70f, 14f),
            FW.note("نقشه‌ی آفلاین با تصویر هم‌فاصله‌ی سمتی به مرکز موقعیت شما رسم شده است؛ در این تصویر کوتاه‌ترین مسیر (دایره‌ی عظیمه) تا کعبه یک خط راست است و جهت آن همان زاویه‌ی قبله است. مرزها: Natural Earth (مالکیت عمومی).", 1))
    }
}

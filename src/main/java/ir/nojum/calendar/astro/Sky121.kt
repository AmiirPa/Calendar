package ir.nojum.calendar.astro

import kotlin.math.*

/** v12.1 coordinate tools (G323, R04, R05, A25, G322, G324). All angles in degrees. */
object Coords121 {
    // IAU galactic frame in ICRS/J2000 (Hipparcos vol. 1 §1.5.3): NGP α=192.85948°, δ=+27.12825°, l(NCP)=122.93192°
    const val NGP_RA = 192.85948; const val NGP_DEC = 27.12825; const val L_NCP = 122.93192
    fun eqToGal(raDeg: Double, decDeg: Double): Pair<Double, Double> {
        val a = Math.toRadians(raDeg - NGP_RA); val d = Math.toRadians(decDeg); val dg = Math.toRadians(NGP_DEC)
        val sb = sin(d) * sin(dg) + cos(d) * cos(dg) * cos(a)
        val l = L_NCP - Math.toDegrees(atan2(cos(d) * sin(a), sin(d) * cos(dg) - cos(d) * sin(dg) * cos(a)))
        return AMath.norm360(l) to Math.toDegrees(asin(sb.coerceIn(-1.0, 1.0)))
    }
    fun galToEq(lDeg: Double, bDeg: Double): Pair<Double, Double> {
        val l = Math.toRadians(L_NCP - lDeg); val b = Math.toRadians(bDeg); val dg = Math.toRadians(NGP_DEC)
        val sd = sin(b) * sin(dg) + cos(b) * cos(dg) * cos(l)
        val ra = NGP_RA + Math.toDegrees(atan2(cos(b) * sin(l), sin(b) * cos(dg) - cos(b) * sin(dg) * cos(l)))
        return AMath.norm360(ra) to Math.toDegrees(asin(sd.coerceIn(-1.0, 1.0)))
    }
    fun eqToEcl(raDeg: Double, decDeg: Double, epsDeg: Double): Pair<Double, Double> { val (l, b) = EarthFrame.eqToEcl(Math.toRadians(raDeg), Math.toRadians(decDeg), Math.toRadians(epsDeg)); return Math.toDegrees(l) to Math.toDegrees(b) }
    fun eclToEq(lonDeg: Double, latDeg: Double, epsDeg: Double): Pair<Double, Double> { val (r, d) = EarthFrame.eclToEq(Math.toRadians(lonDeg), Math.toRadians(latDeg), Math.toRadians(epsDeg)); return Math.toDegrees(r) to Math.toDegrees(d) }
    /** J2000 mean RA/Dec → horizontal at [ms] for [obs] (precession to date; nutation/aberration ignored: ≤ 30″). */
    fun j2000ToHorizontal(raDeg: Double, decDeg: Double, ms: Long, obs: Observer, refraction: Boolean = true, pressureMbar: Double = 1010.0, tempC: Double = 10.0): Horizontal {
        val jd = AstroTime.jdFromMillis(ms); val jde = AstroTime.jdeFromJd(jd)
        val (ra, dec) = EarthFrame.precessEquatorial(raDeg, decDeg, AstroTime.J2000, jde)
        val h = EarthFrame.horizontal(AMath.norm360(EarthFrame.lastDeg(jd, obs.lonDeg) - ra), dec, obs.latDeg)
        return if (refraction && h.altitudeDeg > -2) Horizontal(h.azimuthDeg, h.altitudeDeg + EarthFrame.refractionDeg(h.altitudeDeg, pressureMbar, tempC)) else h
    }
    /** Horizontal → J2000 RA/Dec (inverse of the above, geometric). */
    fun horizontalToJ2000(azDeg: Double, altDeg: Double, ms: Long, obs: Observer): Pair<Double, Double> {
        val a = Math.toRadians(azDeg); val h = Math.toRadians(altDeg); val p = Math.toRadians(obs.latDeg)
        val sd = sin(p) * sin(h) + cos(p) * cos(h) * cos(a)
        val dec = asin(sd.coerceIn(-1.0, 1.0))
        val ha = atan2(-sin(a) * cos(h), cos(p) * sin(h) - sin(p) * cos(h) * cos(a))
        val jd = AstroTime.jdFromMillis(ms); val jde = AstroTime.jdeFromJd(jd)
        val raDate = AMath.norm360(EarthFrame.lastDeg(jd, obs.lonDeg) - Math.toDegrees(ha))
        return EarthFrame.precessEquatorial(raDate, Math.toDegrees(dec), jde, AstroTime.J2000).let { AMath.norm360(it.first) to it.second }
    }
    fun separation(ra1: Double, dec1: Double, ra2: Double, dec2: Double) = AMath.separationDeg(ra1, dec1, ra2, dec2)
    /** Position angle (deg, from north through east) of object 2 as seen from object 1. */
    fun positionAngle(ra1: Double, dec1: Double, ra2: Double, dec2: Double): Double {
        val da = Math.toRadians(ra2 - ra1); val d1 = Math.toRadians(dec1); val d2 = Math.toRadians(dec2)
        return AMath.norm360(Math.toDegrees(atan2(sin(da), cos(d1) * tan(d2) - sin(d1) * cos(da))))
    }
    // magnitude tools (Pogson)
    fun fluxRatio(m1: Double, m2: Double) = 10.0.pow((m2 - m1) / 2.5)
    fun combinedMag(vararg m: Double) = -2.5 * log10(m.sumOf { 10.0.pow(-0.4 * it) })
    fun absoluteMag(m: Double, distPc: Double) = m - 5 * log10(distPc / 10)
    fun distanceModulusPc(m: Double, absM: Double) = 10.0.pow((m - absM + 5) / 5)
    fun hms(deg: Double): String { val h = AMath.norm360(deg) / 15; val hh = floor(h).toInt(); val mm = floor((h - hh) * 60).toInt(); val ss = ((h - hh) * 60 - mm) * 60; return "%02dh %02dm %04.1fs".format(java.util.Locale.US, hh, mm, ss) }
    fun dms(deg: Double): String { val s = if (deg < 0) "−" else "+"; val a = abs(deg); val d = floor(a).toInt(); val m = floor((a - d) * 60).toInt(); val ss = ((a - d) * 60 - m) * 60; return "%s%02d° %02d′ %04.1f″".format(java.util.Locale.US, s, d, m, ss) }
}

/** v12.1 meteor showers (G190, G017, G296, G267): IMO 2026 Meteor Shower Calendar (J. Rendtel, IMO INFO(3-25)), Table 5 Working List. */
object Meteors121 {
    /** activity start/end as (month, day); λ⊙ of maximum (J2000.0); radiant at max; V∞ km/s; population index r; ZHR (−1 = variable). */
    class Shower(val code: String, val en: String, val fa: String, val startM: Int, val startD: Int, val endM: Int, val endD: Int, val lambdaSun: Double,
                 val ra: Double, val dec: Double, val v: Int, val r: Double, val zhr: Int)
    const val SRC = "IMO 2026 Meteor Shower Calendar (Rendtel)، جدول ۵ فهرست کاری بارش‌ها؛ λ☉ در هم‌ارز J2000"
    val LIST = listOf(
        Shower("QUA", "Quadrantids", "ربعی‌ها (کوادرانتیدها)", 12, 28, 1, 12, 283.15, 230.0, 49.0, 41, 2.1, 80),
        Shower("GUM", "γ-Ursae Minorids", "گاما دب‌اصغری‌ها", 1, 10, 1, 22, 298.0, 228.0, 67.0, 31, 3.0, 3),
        Shower("ACE", "α-Centaurids", "آلفا قنطورسی‌ها", 1, 31, 2, 20, 319.4, 211.0, -58.0, 58, 2.0, 6),
        Shower("LYR", "April Lyrids", "شلیاقی‌ها (لیریدها)", 4, 14, 4, 30, 32.32, 271.0, 34.0, 49, 2.1, 18),
        Shower("PPU", "π-Puppids", "پی کشتی‌دنباله‌ای‌ها", 4, 15, 4, 28, 33.5, 110.0, -45.0, 18, 2.0, -1),
        Shower("ETA", "η-Aquariids", "اتا دلوی‌ها", 4, 19, 5, 28, 45.5, 338.0, -1.0, 66, 2.4, 50),
        Shower("ELY", "η-Lyrids", "اتا شلیاقی‌ها", 5, 3, 5, 14, 50.0, 291.0, 43.0, 43, 3.0, 3),
        Shower("ARI", "Daytime Arietids", "حملی‌های روزانه", 5, 14, 6, 24, 76.7, 43.0, 24.0, 38, 2.8, 30),
        Shower("JBO", "June Bootids", "عوایی‌های خرداد", 6, 22, 7, 2, 90.3, 221.0, 48.0, 18, 2.2, -1),
        Shower("JPE", "July Pegasids", "فرس‌اعظمی‌های تیر", 7, 1, 7, 20, 108.0, 347.0, 11.0, 63, 3.0, 3),
        Shower("GDR", "July γ-Draconids", "گاما تنینی‌های تیر", 7, 25, 7, 31, 125.13, 280.0, 51.0, 27, 3.0, 5),
        Shower("SDA", "Southern δ-Aquariids", "دلتا دلوی‌های جنوبی", 7, 12, 8, 23, 128.0, 340.0, -16.0, 41, 2.5, 25),
        Shower("CAP", "α-Capricornids", "آلفا جدیی‌ها", 7, 3, 8, 15, 128.0, 307.0, -10.0, 23, 2.5, 5),
        Shower("ERI", "η-Eridanids", "اتا نهری‌ها", 7, 31, 8, 19, 135.0, 41.0, -11.0, 64, 3.0, 3),
        Shower("PER", "Perseids", "برساوشی‌ها (پرساووشی‌ها)", 7, 17, 8, 24, 140.0, 48.0, 58.0, 59, 2.2, 100),
        Shower("KCG", "κ-Cygnids", "کاپا ماکیانی‌ها", 8, 3, 8, 28, 144.0, 286.0, 59.0, 23, 3.0, 3),
        Shower("AUR", "Aurigids", "ممسک‌الاعنه‌ای‌ها", 8, 28, 9, 5, 158.6, 91.0, 39.0, 66, 2.5, 6),
        Shower("SPE", "September ε-Perseids", "اپسیلون برساوشی‌های شهریور", 9, 5, 9, 21, 166.7, 48.0, 40.0, 64, 2.5, 8),
        Shower("SLY", "September Lyncids", "سیاه‌گوشی‌های شهریور", 9, 10, 10, 8, 170.0, 113.0, 56.0, 60, 3.0, 3),
        Shower("DSX", "Daytime Sextantids", "سدسی‌های روزانه", 9, 20, 10, 6, 188.0, 156.0, -2.0, 32, 2.5, 5),
        Shower("OCT", "October Camelopardalids", "زرافه‌ای‌های مهر", 10, 5, 10, 6, 192.58, 164.0, 79.0, 47, 2.5, 5),
        Shower("DRA", "Draconids", "تنینی‌ها (دراکونیدها)", 10, 6, 10, 10, 195.4, 262.0, 54.0, 20, 2.6, 5),
        Shower("EGE", "ε-Geminids", "اپسیلون جوزایی‌ها", 10, 14, 10, 27, 205.0, 102.0, 27.0, 70, 3.0, 3),
        Shower("ORI", "Orionids", "جباری‌ها (اوریونیدها)", 10, 2, 11, 7, 208.0, 95.0, 16.0, 66, 2.5, 20),
        Shower("LMI", "Leonis Minorids", "اسد اصغری‌ها", 10, 19, 10, 27, 211.0, 162.0, 37.0, 62, 3.0, 2),
        Shower("STA", "Southern Taurids", "ثوری‌های جنوبی", 9, 20, 11, 20, 223.0, 52.0, 15.0, 27, 2.3, 7),
        Shower("NTA", "Northern Taurids", "ثوری‌های شمالی", 10, 20, 12, 10, 230.0, 58.0, 22.0, 29, 2.3, 5),
        Shower("LEO", "Leonids", "اسدی‌ها (لئونیدها)", 11, 6, 11, 30, 235.27, 152.0, 22.0, 71, 2.5, 15),
        Shower("AMO", "α-Monocerotids", "آلفا تک‌شاخی‌ها", 11, 15, 11, 25, 239.32, 117.0, 1.0, 65, 2.4, -1),
        Shower("NOO", "November Orionids", "جباری‌های آبان", 11, 13, 12, 6, 246.0, 91.0, 16.0, 44, 3.0, 3),
        Shower("PHO", "Phoenicids", "ققنوسی‌ها", 12, 1, 12, 5, 249.5, 8.0, -27.0, 15, 2.8, -1),
        Shower("PUP", "Puppid-Velids", "کشتی‌دنباله-بادبانی‌ها", 12, 1, 12, 15, 255.0, 123.0, -45.0, 44, 2.9, 10),
        Shower("MON", "Monocerotids", "تک‌شاخی‌ها", 12, 1, 12, 19, 257.0, 100.0, 8.0, 41, 3.0, 3),
        Shower("HYD", "σ-Hydrids", "سیگما شجاعی‌ها", 12, 3, 12, 20, 257.0, 125.0, 2.0, 58, 3.0, 7),
        Shower("GEM", "Geminids", "جوزایی‌ها (جمینیدها)", 12, 4, 12, 20, 262.2, 112.0, 33.0, 35, 2.6, 150),
        Shower("COM", "Comae Berenicids", "گیسوی‌برنیکی‌ها", 12, 4, 1, 30, 271.0, 164.0, 29.0, 65, 3.0, 3),
        Shower("URS", "Ursids", "دب‌اصغری‌ها (اورسیدها)", 12, 17, 12, 26, 270.7, 217.0, 76.0, 33, 2.8, 10),
    )
    /** Sun's apparent ecliptic longitude referred to the J2000.0 equinox (deg). */
    fun solarLongitudeJ2000(ms: Long): Double {
        val p = Ephemeris.position(Body.SUN, ms, false)
        val (l, _) = EarthFrame.precessEcliptic(Math.toRadians(p.lonDeg), Math.toRadians(p.latDeg), p.jde, AstroTime.J2000)
        return AMath.norm360(Math.toDegrees(l))
    }
    /** Instant (ms) when λ⊙(J2000) = [lam], searching from [nearMs] ±200 d. */
    fun timeOfSolarLongitude(lam: Double, nearMs: Long): Long {
        var t = nearMs.toDouble()
        repeat(12) { val d = AMath.norm180(lam - solarLongitudeJ2000(t.toLong())); t += d / 0.98564736 * 86_400_000.0; if (abs(d) < 1e-6) return t.toLong() }
        return t.toLong()
    }
    class Peak(val shower: Shower, val peakMs: Long, val startMs: Long, val endMs: Long, val moonIllum: Double, val moonAltAtRadMax: Double,
               val radAltMax: Double, val radAltMaxMs: Long, val hourlyRate: Double, val darkHours: Double)
    /** Peak of [s] in Gregorian [year] (the maximum nearest to its listed month); visibility for [obs] on the night of the peak;
     *  expected hourly rate HR = ZHR·sin(h_rad)/r^(6.5−lm) (IMO handbook), lm = naked-eye limiting magnitude. */
    fun peak(s: Shower, year: Int, obs: Observer, lm: Double = 6.0, zone: java.time.ZoneId = java.time.ZoneOffset.UTC): Peak {
        fun md(m: Int, d: Int, y: Int) = java.time.LocalDate.of(y, m, d).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        // reference month for the maximum: λ⊙ 280–300 → January
        val guessMonth = (((s.lambdaSun + 80.0) % 360.0) / 30.0).toInt() % 12 + 1
        val peakMs = timeOfSolarLongitude(s.lambdaSun, md(guessMonth, 15, year))
        val sy = if (s.startM > s.endM && guessMonth <= s.endM) year - 1 else year
        val ey = if (s.startM > s.endM && guessMonth >= s.startM) year + 1 else year
        val start = md(s.startM, s.startD, sy); val end = md(s.endM, s.endD, ey) + 86_400_000L
        // night around the peak: scan peak −14 h … +14 h for radiant altitude while the Sun is below −12°
        var best = -90.0; var bestT = peakMs; var dark = 0.0; var moonAlt = -90.0
        val jde = AstroTime.jdeFromJd(AstroTime.jdFromMillis(peakMs))
        val (rr, dd) = EarthFrame.precessEquatorial(s.ra, s.dec, AstroTime.J2000, jde)
        var t = peakMs - 14 * 3_600_000L
        while (t <= peakMs + 14 * 3_600_000L) {
            val sun = RiseSet.horizontal(Body.SUN, t.toDouble(), obs).altitudeDeg
            if (sun < -12) {
                dark += 0.25
                val jd = AstroTime.jdFromMillis(t)
                val h = EarthFrame.horizontal(AMath.norm360(EarthFrame.lastDeg(jd, obs.lonDeg) - rr), dd, obs.latDeg).altitudeDeg
                if (h > best) { best = h; bestT = t; moonAlt = RiseSet.horizontal(Body.MOON, t.toDouble(), obs).altitudeDeg }
            }
            t += 15 * 60_000L
        }
        val illum = Lunar.info(peakMs).illumination
        val hr = if (s.zhr > 0 && best > 0) s.zhr * sin(Math.toRadians(best)) / s.r.pow(6.5 - lm) else 0.0
        return Peak(s, peakMs, start, end, illum, moonAlt, best, bestT, hr, dark)
    }
}

/** v12.1 sky darkness (A09, G228, M11): Bortle (Sky & Telescope, Feb 2001) classes with naked-eye limiting magnitude and the common SQM
 *  mapping; NELM↔SQM via the formula used by Unihedron (after Schaefer 1990). Approximate by nature — labelled in the UI. */
object SkyDark121 {
    class Bortle(val cls: Int, val fa: String, val nelmLo: Double, val nelmHi: Double, val sqmLo: Double, val sqmHi: Double)
    val BORTLE = listOf(
        Bortle(1, "آسمان کاملاً تاریک", 7.6, 8.0, 21.75, 22.0), Bortle(2, "آسمان تاریک واقعی", 7.1, 7.5, 21.6, 21.75),
        Bortle(3, "آسمان روستایی", 6.6, 7.0, 21.3, 21.6), Bortle(4, "گذار روستا و حومه", 6.1, 6.5, 20.8, 21.3),
        Bortle(5, "حومه‌ی شهر", 5.6, 6.0, 19.8, 20.8), Bortle(6, "حومه‌ی روشن", 5.1, 5.5, 19.1, 19.8),
        Bortle(7, "گذار حومه و شهر", 4.6, 5.0, 18.5, 19.1), Bortle(8, "آسمان شهر", 4.1, 4.5, 18.0, 18.5), Bortle(9, "مرکز شهر", 3.0, 4.0, 15.0, 18.0))
    const val SRC = "مقیاس Bortle (Sky & Telescope، فوریه‌ی ۲۰۰۱)؛ تبدیل SQM↔NELM: Unihedron/Schaefer (تقریبی)"
    fun nelmFromSqm(sqm: Double) = 7.93 - 5 * log10(10.0.pow(4.316 - sqm / 5) + 1)
    fun sqmFromNelm(nelm: Double): Double { var lo = 14.0; var hi = 23.0; repeat(60) { val m = (lo + hi) / 2; if (nelmFromSqm(m) < nelm) lo = m else hi = m }; return (lo + hi) / 2 }
    fun ofClass(c: Int) = BORTLE[(c - 1).coerceIn(0, 8)]
    /** Sky brightness added by the Moon, Krisciunas & Schaefer (1991), in nanoLamberts at a target [targetAltDeg] separated by
     *  [sepDeg] from a Moon at [moonAltDeg] with phase angle [phaseDeg]; k = extinction (mag/airmass). */
    fun moonSkyNl(phaseDeg: Double, sepDeg: Double, moonAltDeg: Double, targetAltDeg: Double, k: Double = 0.172): Double {
        if (moonAltDeg <= 0 || targetAltDeg <= 0) return 0.0
        val im = 10.0.pow(-0.4 * (3.84 + 0.026 * abs(phaseDeg) + 4e-9 * phaseDeg.pow(4)))
        val rho = max(sepDeg, 1.0); val fr = 10.0.pow(5.36) * (1.06 + cos(Math.toRadians(rho)).pow(2)) + 10.0.pow(6.15 - rho / 40)
        fun x(z: Double) = 1.0 / sqrt(1 - 0.96 * sin(Math.toRadians(z)).pow(2))
        val zm = 90 - moonAltDeg; val z = 90 - targetAltDeg
        return fr * im * 10.0.pow(-0.4 * k * x(zm)) * (1 - 10.0.pow(-0.4 * k * x(z)))
    }
    /** nanoLamberts → mag/arcsec² (Garstang) and combination with a dark-sky SQM. */
    fun nlToSqm(nl: Double) = (20.7233 - ln(nl / 34.08)) / 0.92104
    fun addNl(sqm: Double, extraNl: Double): Double { val base = 34.08 * exp(20.7233 - 0.92104 * sqm); return nlToSqm(base + extraNl) }
}

/** v12.1 observing-quality score (G229, R19, A27, I02): combines weather (clouds by layer, humidity, wind, seeing/transparency when
 *  available), darkness (Sun altitude, Moon light on the target region) and the site's sky class. Transparent weights; every factor is
 *  returned so the UI can explain the score. A forecast-dependent value (weather) — labelled so. */
object ObsScore121 {
    class Factor(val name: String, val value: String, val score: Double, val weight: Double)
    class Result(val score: Double, val factors: List<Factor>)
    fun score(cloudLow: Double?, cloudMid: Double?, cloudHigh: Double?, cloudTotal: Double?, humidity: Double?, windKmh: Double?,
              seeing: Int?, transparency: Int?, sunAlt: Double, moonIllum: Double, moonAlt: Double, bortle: Int): Result {
        val f = ArrayList<Factor>()
        val cl = listOfNotNull(cloudLow, cloudMid, cloudHigh).let { if (it.size == 3) (it[0] * 1.0 + it[1] * 0.8 + it[2] * 0.5).coerceAtMost(100.0) else cloudTotal }
        if (cl != null) f += Factor("ابر (پایین×۱، میانی×۰٫۸، بالا×۰٫۵)", "${cl.roundToInt()}٪", (1 - cl / 100).coerceIn(0.0, 1.0), 0.40)
        if (humidity != null) f += Factor("رطوبت نسبی", "${humidity.roundToInt()}٪", ((95 - humidity) / 45).coerceIn(0.0, 1.0), 0.07)
        if (windKmh != null) f += Factor("باد", "\u2066${windKmh.roundToInt()}\u00A0km/h\u2069", ((40 - windKmh) / 30).coerceIn(0.0, 1.0), 0.05)
        if (seeing != null) f += Factor("Seeing (7Timer، ۱ عالی … ۸ بد)", "$seeing", ((8 - seeing) / 7.0).coerceIn(0.0, 1.0), 0.08)
        if (transparency != null) f += Factor("شفافیت جو (7Timer، ۱ عالی … ۸ بد)", "$transparency", ((8 - transparency) / 7.0).coerceIn(0.0, 1.0), 0.08)
        f += Factor("تاریکی (ارتفاع خورشید)", "${"%.0f".format(java.util.Locale.US, sunAlt)}°", ((-sunAlt - 6) / 12).coerceIn(0.0, 1.0), 0.15)
        val ml = if (moonAlt <= 0) 0.0 else moonIllum * sin(Math.toRadians(moonAlt)).coerceAtLeast(0.2)
        f += Factor("نور ماه", "${(moonIllum * 100).roundToInt()}٪، ارتفاع ${moonAlt.roundToInt()}°", (1 - ml).coerceIn(0.0, 1.0), 0.12)
        f += Factor("آلودگی نوری محل (Bortle)", "$bortle", ((9 - bortle) / 8.0).coerceIn(0.0, 1.0), 0.05)
        val w = f.sumOf { it.weight }
        // a fully overcast sky caps the score regardless of the other factors
        var s = f.sumOf { it.score * it.weight } / w * 10
        if (cl != null && cl >= 90) s = min(s, 1.0)
        if (sunAlt > -6) s = min(s, 2.0)
        return Result((s * 10).roundToInt() / 10.0, f)
    }
}

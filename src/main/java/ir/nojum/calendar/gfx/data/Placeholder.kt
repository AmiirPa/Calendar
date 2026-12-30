package ir.nojum.calendar.gfx.data

import java.time.Instant
import java.time.ZoneId
import kotlin.math.*

/**
 * PLACEHOLDER data for Module F until modules A/B/D are wired in. Low-precision but real formulas:
 *  - planets: JPL/Standish Keplerian elements (1800–2050), ~arc-minute level
 *  - Moon: truncated series (~0.3° lon), crude optical libration
 *  - Jalali: Borkowski/jalaali-js algorithm (exact); Hijri: tabular civil (±1 day vs Iran official)
 *  - sunrise/prayer: NOAA-style with Tehran Geophysics angles (fajr 17.7°, isha 14°, maghrib 4.5°)
 * Replace by setting Providers.* to the real implementations.
 */
object Placeholder : PlanetPositions, MoonEphemeris, EarthSun, SkyCatalog, SkyBodies, TodayProvider {
    private const val D2R = PI / 180.0
    fun jd(ms: Long) = ms / 86400000.0 + 2440587.5

    // ---- planets (a, e, I, L, varpi, Omega) + rates per Julian century
    private val el = arrayOf(
        doubleArrayOf(0.38709927, 0.20563593, 7.00497902, 252.25032350, 77.45779628, 48.33076593, 0.00000037, 0.00001906, -0.00594749, 149472.67411175, 0.16047689, -0.12534081),
        doubleArrayOf(0.72333566, 0.00677672, 3.39467605, 181.97909950, 131.60246718, 76.67984255, 0.00000390, -0.00004107, -0.00078890, 58517.81538729, 0.00268329, -0.27769418),
        doubleArrayOf(1.00000261, 0.01671123, -0.00001531, 100.46457166, 102.93768193, 0.0, 0.00000562, -0.00004392, -0.01294668, 35999.37244981, 0.32327364, 0.0),
        doubleArrayOf(1.52371034, 0.09339410, 1.84969142, -4.55343205, -23.94362959, 49.55953891, 0.00001847, 0.00007882, -0.00813131, 19140.30268499, 0.44441088, -0.29257343),
        doubleArrayOf(5.20288700, 0.04838624, 1.30439695, 34.39644051, 14.72847983, 100.47390909, -0.00011607, -0.00013253, -0.00183714, 3034.74612775, 0.21252668, 0.20469106),
        doubleArrayOf(9.53667594, 0.05386179, 2.48599187, 49.95424423, 92.59887831, 113.66242448, -0.00125060, -0.00050991, 0.00193609, 1222.49362201, -0.41897216, -0.28867794),
        doubleArrayOf(19.18916464, 0.04725744, 0.77263783, 313.23810451, 170.95427630, 74.01692503, -0.00196176, -0.00004397, -0.00242939, 428.48202785, 0.40805281, 0.04240589),
        doubleArrayOf(30.06992276, 0.00859048, 1.77004347, -55.12002969, 44.96476227, 131.78422574, 0.00026291, 0.00005105, 0.00035372, 218.45945325, -0.32241464, -0.00508664),
    )

    override fun helio(body: Body, utcMillis: Long): V3 {
        val T = (jd(utcMillis) - 2451545.0) / 36525.0; val k = el[body.ordinal]
        val a = k[0] + k[6] * T; val e = k[1] + k[7] * T; val I = (k[2] + k[8] * T) * D2R
        val L = k[3] + k[9] * T; val wb = k[4] + k[10] * T; val om = (k[5] + k[11] * T) * D2R
        val w = wb * D2R - om; var M = ((L - wb) % 360.0) * D2R
        var E = M + e * sin(M); repeat(8) { E -= (E - e * sin(E) - M) / (1 - e * cos(E)) }
        val xp = a * (cos(E) - e); val yp = a * sqrt(1 - e * e) * sin(E)
        val cw = cos(w); val sw = sin(w); val co = cos(om); val so = sin(om); val ci = cos(I); val si = sin(I)
        return V3((cw * co - sw * so * ci) * xp + (-sw * co - cw * so * ci) * yp,
            (cw * so + sw * co * ci) * xp + (-sw * so + cw * co * ci) * yp,
            (sw * si) * xp + (cw * si) * yp)
    }

    private fun sunGeo(ms: Long) = helio(Body.EARTH, ms) * -1.0

    // ---- Moon (truncated ELP-like series)
    fun moonEcl(ms: Long): DoubleArray {
        val d = jd(ms) - 2451545.0
        val L = 218.316 + 13.176396 * d; val Mm = (134.963 + 13.064993 * d) * D2R; val F = (93.272 + 13.229350 * d) * D2R
        val D = (297.850 + 12.190749 * d) * D2R; val Ms = (357.529 + 0.98560028 * d) * D2R
        val lon = L + 6.289 * sin(Mm) + 1.274 * sin(2 * D - Mm) + 0.658 * sin(2 * D) + 0.214 * sin(2 * Mm) - 0.186 * sin(Ms) - 0.114 * sin(2 * F)
        val lat = 5.128 * sin(F) + 0.281 * sin(Mm + F) + 0.278 * sin(Mm - F)
        val dist = 385001.0 - 20905.0 * cos(Mm) - 3699.0 * cos(2 * D - Mm) - 2956.0 * cos(2 * D)
        return doubleArrayOf(((lon % 360) + 360) % 360, lat, dist, Mm, F)
    }

    override fun moon(utcMillis: Long): MoonState {
        val m = moonEcl(utcMillis); val lon = m[0] * D2R; val lat = m[1] * D2R
        val mv = V3(cos(lat) * cos(lon), cos(lat) * sin(lon), sin(lat)) * m[2]
        val sv = sunGeo(utcMillis) * 149597870.7
        val sunLon = atan2(sv.y, sv.x) / D2R
        val elong = (((m[0] - sunLon) % 360) + 360) % 360
        val illum = (1 - cos(elong * D2R)) / 2
        val age = elong / 360.0 * 29.530588
        // crude optical libration: longitude from equation of centre, latitude from argument of latitude
        return MoonState(mv, sv, -6.289 * sin(m[3]), -6.68 * sin(m[4]), 0.0, illum, age, elong)
    }

    // ---- Sun / sidereal
    fun gmstDeg(ms: Long): Double { val d = jd(ms) - 2451545.0; return ((280.46061837 + 360.98564736629 * d) % 360 + 360) % 360 }
    private const val EPS = 23.4392911 * PI / 180.0
    fun eclToEq(lonRad: Double, latRad: Double): DoubleArray {
        val x = cos(latRad) * cos(lonRad); val y = cos(latRad) * sin(lonRad); val z = sin(latRad)
        val ye = y * cos(EPS) - z * sin(EPS); val ze = y * sin(EPS) + z * cos(EPS)
        return doubleArrayOf((atan2(ye, x) + 2 * PI) % (2 * PI), asin(ze.coerceIn(-1.0, 1.0)))
    }
    fun sunRaDec(ms: Long): DoubleArray { val s = sunGeo(ms); return eclToEq(atan2(s.y, s.x), 0.0) }
    override fun subsolar(utcMillis: Long): DoubleArray {
        val rd = sunRaDec(utcMillis); var lon = rd[0] / D2R - gmstDeg(utcMillis)
        lon = ((lon + 540) % 360) - 180
        return doubleArrayOf(rd[1] / D2R, lon)
    }
    override fun lst(utcMillis: Long, lonDeg: Double) = ((gmstDeg(utcMillis) + lonDeg) * D2R) % (2 * PI)

    override fun bodies(utcMillis: Long): List<SkyBody> {
        val out = ArrayList<SkyBody>()
        val sr = sunRaDec(utcMillis); out += SkyBody("خورشید", sr[0], sr[1], -26.7, 0, "tex/sun.webp")
        val m = moonEcl(utcMillis); val mr = eclToEq(m[0] * D2R, m[1] * D2R); out += SkyBody("ماه", mr[0], mr[1], -12.0, 1, "tex/moon.webp")
        val e = helio(Body.EARTH, utcMillis)
        val mags = doubleArrayOf(0.0, -4.2, 0.0, 0.5, -2.3, 0.6, 5.7, 7.8)
        for (b in Body.values()) if (b != Body.EARTH) {
            val g = helio(b, utcMillis) - e
            val r = eclToEq(atan2(g.y, g.x), asin(g.z / g.len())); out += SkyBody(b.fa, r[0], r[1], mags[b.ordinal], 2, b.tex)
        }
        return out
    }

    // ---- Sky catalog (bright stars, J2000; ra hours→rad, dec deg→rad)
    private val starData = arrayOf(
        // name, raH, decD, mag, B-V
        "Sirius" to floatArrayOf(6.752f, -16.716f, -1.46f, 0.00f), "Canopus" to floatArrayOf(6.399f, -52.696f, -0.74f, 0.15f),
        "Arcturus" to floatArrayOf(14.261f, 19.182f, -0.05f, 1.23f), "Vega" to floatArrayOf(18.616f, 38.784f, 0.03f, 0.00f),
        "Capella" to floatArrayOf(5.278f, 45.998f, 0.08f, 0.80f), "Rigel" to floatArrayOf(5.242f, -8.202f, 0.13f, -0.03f),
        "Procyon" to floatArrayOf(7.655f, 5.225f, 0.34f, 0.42f), "Betelgeuse" to floatArrayOf(5.919f, 7.407f, 0.42f, 1.85f),
        "Altair" to floatArrayOf(19.846f, 8.868f, 0.76f, 0.22f), "Aldebaran" to floatArrayOf(4.599f, 16.509f, 0.86f, 1.54f),
        "Antares" to floatArrayOf(16.490f, -26.432f, 0.96f, 1.83f), "Spica" to floatArrayOf(13.420f, -11.161f, 0.97f, -0.23f),
        "Pollux" to floatArrayOf(7.755f, 28.026f, 1.14f, 1.00f), "Fomalhaut" to floatArrayOf(22.961f, -29.622f, 1.16f, 0.09f),
        "Deneb" to floatArrayOf(20.690f, 45.280f, 1.25f, 0.09f), "Regulus" to floatArrayOf(10.140f, 11.967f, 1.40f, -0.11f),
        "Castor" to floatArrayOf(7.577f, 31.888f, 1.58f, 0.03f), "Bellatrix" to floatArrayOf(5.419f, 6.350f, 1.64f, -0.22f),
        "Alnilam" to floatArrayOf(5.604f, -1.202f, 1.69f, -0.18f), "Alnitak" to floatArrayOf(5.679f, -1.943f, 1.77f, -0.21f),
        "Mintaka" to floatArrayOf(5.533f, -0.299f, 2.23f, -0.22f), "Saiph" to floatArrayOf(5.796f, -9.670f, 2.06f, -0.17f),
        "Polaris" to floatArrayOf(2.530f, 89.264f, 1.98f, 0.60f),
        "Dubhe" to floatArrayOf(11.062f, 61.751f, 1.79f, 1.07f), "Merak" to floatArrayOf(11.031f, 56.383f, 2.37f, -0.02f),
        "Phecda" to floatArrayOf(11.897f, 53.695f, 2.44f, 0.04f), "Megrez" to floatArrayOf(12.257f, 57.033f, 3.31f, 0.08f),
        "Alioth" to floatArrayOf(12.900f, 55.960f, 1.77f, -0.02f), "Mizar" to floatArrayOf(13.399f, 54.925f, 2.27f, 0.02f),
        "Alkaid" to floatArrayOf(13.792f, 49.313f, 1.86f, -0.10f),
        "Caph" to floatArrayOf(0.153f, 59.150f, 2.27f, 0.34f), "Schedar" to floatArrayOf(0.675f, 56.537f, 2.24f, 1.17f),
        "GammaCas" to floatArrayOf(0.945f, 60.717f, 2.47f, -0.15f), "Ruchbah" to floatArrayOf(1.430f, 60.235f, 2.68f, 0.13f),
        "Segin" to floatArrayOf(1.907f, 63.670f, 3.37f, -0.15f),
    )
    override val stars: FloatArray by lazy {
        val f = FloatArray(starData.size * 4)
        for ((i, s) in starData.withIndex()) { val v = s.second; f[i * 4] = (v[0] * 15 * D2R).toFloat(); f[i * 4 + 1] = (v[1] * D2R).toFloat(); f[i * 4 + 2] = v[2]; f[i * 4 + 3] = v[3] }
        f
    }
    private fun si(n: String) = starData.indexOfFirst { it.first == n }
    override val lines: IntArray by lazy {
        val pairs = listOf("Betelgeuse" to "Bellatrix", "Betelgeuse" to "Alnitak", "Bellatrix" to "Mintaka", "Mintaka" to "Alnilam", "Alnilam" to "Alnitak",
            "Alnitak" to "Saiph", "Mintaka" to "Rigel", "Dubhe" to "Merak", "Merak" to "Phecda", "Phecda" to "Megrez", "Megrez" to "Dubhe",
            "Megrez" to "Alioth", "Alioth" to "Mizar", "Mizar" to "Alkaid", "Caph" to "Schedar", "Schedar" to "GammaCas", "GammaCas" to "Ruchbah",
            "Ruchbah" to "Segin", "Vega" to "Deneb", "Deneb" to "Altair", "Altair" to "Vega", "Castor" to "Pollux")
        IntArray(pairs.size * 2) { i -> si(if (i % 2 == 0) pairs[i / 2].first else pairs[i / 2].second) }
    }
    override val labels: List<Triple<String, Float, Float>> = listOf(
        Triple("جبار (شکارچی)", (5.6 * 15 * D2R).toFloat(), (3.0 * D2R).toFloat()), Triple("دب اکبر", (12.3 * 15 * D2R).toFloat(), (58.0 * D2R).toFloat()),
        Triple("ذات‌الکرسی", (1.0 * 15 * D2R).toFloat(), (63.0 * D2R).toFloat()), Triple("مثلث تابستانی", (19.7 * 15 * D2R).toFloat(), (31.0 * D2R).toFloat()),
        Triple("جوزا", (7.6 * 15 * D2R).toFloat(), (25.0 * D2R).toFloat()))

    // ---- Calendars
    private val breaks = intArrayOf(-61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210, 1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178)
    private fun jalCal(jy: Int): IntArray {
        val gy = jy + 621; var leapJ = -14; var jp = breaks[0]; var jump = 0
        for (i in 1 until breaks.size) { val jm = breaks[i]; jump = jm - jp; if (jy < jm) break; leapJ += jump / 33 * 8 + (jump % 33) / 4; jp = jm }
        var n = jy - jp
        leapJ += n / 33 * 8 + ((n % 33) + 3) / 4
        if (jump % 33 == 4 && jump - n == 4) leapJ += 1
        val leapG = gy / 4 - (gy / 100 + 1) * 3 / 4 - 150
        val march = 20 + leapJ - leapG
        if (jump - n < 6) n = n - jump + (jump + 4) / 33 * 33
        var leap = (((n + 1) % 33) - 1) % 4; if (leap == -1) leap = 4
        return intArrayOf(leap, gy, march)
    }
    fun g2d(gy: Int, gm: Int, gd: Int): Int {
        var d = (gy + (gm - 8) / 6 + 100100) * 1461 / 4 + (153 * ((gm + 9) % 12) + 2) / 5 + gd - 34840408
        d = d - (gy + 100100 + (gm - 8) / 6) / 100 * 3 / 4 + 752; return d
    }
    fun d2g(jdn: Int): DateParts {
        var j = 4 * jdn + 139361631; j += (4 * jdn + 183187720) / 146097 * 3 / 4 * 4 - 3908
        val i = (j % 1461) / 4 * 5 + 308; val gd = (i % 153) / 5 + 1; val gm = (i / 153) % 12 + 1; val gy = j / 1461 - 100100 + (8 - gm) / 6
        return DateParts(gy, gm, gd)
    }
    fun j2d(jy: Int, jm: Int, jd: Int): Int { val r = jalCal(jy); return g2d(r[1], 3, r[2]) + (jm - 1) * 31 - jm / 7 * (jm - 7) + jd - 1 }
    fun d2j(jdn: Int): DateParts {
        val gy = d2g(jdn).y; var jy = gy - 621; val r = jalCal(jy); val jdn1f = g2d(gy, 3, r[2]); var k = jdn - jdn1f
        if (k >= 0) { if (k <= 185) return DateParts(jy, 1 + k / 31, k % 31 + 1) else k -= 186 }
        else { jy -= 1; k += 179; if (r[0] == 1) k += 1 }
        return DateParts(jy, 7 + k / 30, k % 30 + 1)
    }
    fun jalaliMonthLength(jy: Int, jm: Int) = if (jm <= 6) 31 else if (jm <= 11) 30 else (j2d(jy + 1, 1, 1) - j2d(jy, 12, 1))
    fun hijriTabular(jdn: Int): DateParts {
        var l = jdn - 1948440 + 10632; val n = (l - 1) / 10631; l = l - 10631 * n + 354
        val j = ((10985 - l) / 5316) * ((50 * l) / 17719) + (l / 5670) * ((43 * l) / 15238)
        l = l - ((30 - j) / 15) * ((17719 * j) / 50) - (j / 16) * ((15238 * j) / 43) + 29
        val m = (24 * l) / 709; val d = l - (709 * m) / 24; val y = 30 * n + j - 30
        return DateParts(y, m, d)
    }
    /** M2: the app's own Hijri date (user's mode) when it is cheap — table months / arithmetic calendars; tabular otherwise. */
    fun hijriCheap(jdn: Int): DateParts = try {
        val mode = Real.hijriMode
        val cheap = mode != ir.nojum.calendar.cal.HijriMode.ASTRONOMICAL && (mode != ir.nojum.calendar.cal.HijriMode.IRAN || jdn < ir.nojum.calendar.cal.Hijri.iranTableEndJdn)
        if (cheap) ir.nojum.calendar.cal.Hijri.fromJdn(jdn, mode).let { DateParts(it.year, it.month, it.day) } else hijriTabular(jdn)
    } catch (_: Throwable) { hijriTabular(jdn) }
    /** JDN (civil, noon-based integer) of the local date of [ms] in [zone]. */
    fun localJdn(ms: Long, zone: String): Int = ir.nojum.calendar.core.AppTime.localJdn(ms, zone)   // H3
    /** Weekday 0 = Saturday. */
    fun weekdaySat0(jdn: Int) = ((jdn + 2) % 7)

    private val fixed = mapOf(
        101 to Occasion("جشن نوروز", true), 102 to Occasion("عید نوروز", true), 103 to Occasion("عید نوروز", true), 104 to Occasion("عید نوروز", true),
        112 to Occasion("روز جمهوری اسلامی", true), 113 to Occasion("روز طبیعت", true), 315 to Occasion("قیام ۱۵ خرداد", true),
        1122 to Occasion("پیروزی انقلاب اسلامی", true), 1229 to Occasion("ملی شدن صنعت نفت", true), 930 to Occasion("شب یلدا", false),
        810 to Occasion("جشن آبانگان", false), 813 to Occasion("روز دانش‌آموز", false), 818 to Occasion("روز کیفیت", false), 824 to Occasion("روز کتاب و کتاب‌خوانی", false),
        702 to Occasion("روز آتش‌نشانی", false), 816 to Occasion("روز ملی کیفیت", false), 720 to Occasion("روز بزرگداشت حافظ", false), 1005 to Occasion("روز ایمنی در برابر زلزله", false),
        1201 to Occasion("روز بزرگداشت خواجه نصیر طوسی", false), 1225 to Occasion("روز بزرگداشت پروین اعتصامی", false), 225 to Occasion("روز بزرگداشت فردوسی", false))
    private fun occ(jm: Int, jd: Int) = listOfNotNull(fixed[jm * 100 + jd] ?: if (jm == 3 && jd == 14) Occasion("رحلت امام خمینی", true) else null)

    override fun month(jy: Int, jm: Int): MonthInfo {
        val n = jalaliMonthLength(jy, jm); val j1 = j2d(jy, jm, 1)
        val hol = BooleanArray(n + 1); val ev = HashMap<Int, List<Occasion>>()
        for (d in 1..n) { val o = occ(jm, d); if (o.isNotEmpty()) ev[d] = o; hol[d] = weekdaySat0(j1 + d - 1) == 6 || o.any { it.holiday } }
        return MonthInfo(jy, jm, n, weekdaySat0(j1), hol, d2g(j1), ev)
    }

    // ---- Sun times
    /** Hour angle (deg) for altitude [altDeg]; NaN when the Sun never reaches it. */
    private fun ha(lat: Double, dec: Double, altDeg: Double): Double {
        val c = (sin(altDeg * D2R) - sin(lat * D2R) * sin(dec)) / (cos(lat * D2R) * cos(dec)); return if (c < -1 || c > 1) Double.NaN else acos(c) / D2R
    }
    /** Minutes of local day for solar noon; returns [noonMin, decRad]. */
    private fun noon(jdn: Int, lon: Double, zoneOffMin: Int): DoubleArray {
        val ms = ((jdn - 2440588) * 86400000L) + 12 * 3600000L - (lon / 15 * 3600000).toLong()
        val d = jd(ms) - 2451545.0
        val g = (357.529 + 0.98560028 * d) * D2R; val q = 280.459 + 0.98564736 * d
        val L = (q + 1.915 * sin(g) + 0.020 * sin(2 * g)) * D2R
        val e = (23.439 - 0.00000036 * d) * D2R
        val ra = atan2(cos(e) * sin(L), cos(L)) / D2R / 15; val dec = asin(sin(e) * sin(L))
        var eqt = q / 15 - ((ra + 24) % 24); eqt = ((eqt + 12) % 24 + 24) % 24 - 12
        return doubleArrayOf(720 - lon * 4 - eqt * 60 + zoneOffMin, dec)
    }

    override fun today(utcMillis: Long, lat: Double, lon: Double, zone: String): TodayInfo {
        val jdn = localJdn(utcMillis, zone)
        val off = ir.nojum.calendar.core.AppTime.offsetMin(zone, utcMillis)
        val (nMin, dec) = noon(jdn, lon, off).let { it[0] to it[1] }
        fun at(alt: Double, morning: Boolean) = ha(lat, dec, alt).let { if (it.isNaN()) -1 else (nMin + (if (morning) -1 else 1) * it * 4).roundToInt() }
        val sunrise = at(-0.833, true); val sunset = at(-0.833, false); val noonM = nMin.roundToInt()
        val fajr = at(-17.7, true); val maghrib = at(-4.5, false)
        val midnight = ((sunset + (fajr + 1440)) / 2) % 1440
        val prayer = listOf(TimeRow("اذان صبح", fajr, "star"), TimeRow("طلوع آفتاب", sunrise, "sun"), TimeRow("اذان ظهر", noonM, "sun"),
            TimeRow("غروب آفتاب", sunset, "moon"), TimeRow("اذان مغرب", maghrib, "moon"), TimeRow("نیمه‌شب شرعی", midnight, "clock"))
        val j = d2j(jdn); val g = d2g(jdn); val h = hijriCheap(jdn); val wd = weekdaySat0(jdn)
        val ms = moon(utcMillis); val mEcl = moonEcl(utcMillis)
        val signs = arrayOf("حمل", "ثور", "جوزا", "سرطان", "اسد", "سنبله", "میزان", "عقرب", "قوس", "جدی", "دلو", "حوت")
        val phaseName = when (ms.phaseDeg) { in 0.0..10.0 -> "ماه نو"; in 10.0..80.0 -> "هلال افزاینده"; in 80.0..100.0 -> "تربیع اول"; in 100.0..170.0 -> "احدب افزاینده"
            in 170.0..190.0 -> "بدر کامل"; in 190.0..260.0 -> "احدب کاهنده"; in 260.0..280.0 -> "تربیع دوم"; in 280.0..350.0 -> "هلال کاهنده"; else -> "ماه نو" }
        // planetary hour (Chaldean)
        val chaldean = arrayOf("زحل", "مشتری", "مریخ", "شمس", "زهره", "عطارد", "قمر")
        val dayRuler = intArrayOf(0, 3, 6, 2, 5, 1, 4)[wd]
        val lm = ((utcMillis / 60000 + off) % 1440).toInt()
        val ph = if (lm in sunrise until sunset) { val len = (sunset - sunrise) / 12.0; ((lm - sunrise) / len).toInt() }
                 else { val nl = (1440 - sunset + sunrise) / 12.0; 12 + (((lm - sunset + 1440) % 1440) / nl).toInt().coerceAtMost(11) }
        val ruler = chaldean[(dayRuler + ph) % 7]
        val e = helio(Body.EARTH, utcMillis); val sl = atan2(-e.y, -e.x)
        val vis = Body.values().filter { it != Body.EARTH }.filter { b -> val gv = helio(b, utcMillis) - e; abs(((atan2(gv.y, gv.x) - sl) / D2R + 540) % 360 - 180) > 18 }.map { it.fa }
        val occs = occ(j.m, j.d) + listOf(Occasion("ماه در برج ${signs[(mEcl[0] / 30).toInt()]}", false, 3))
        return TodayInfo(j, wd, g, h, occs, sunrise, noonM, sunset, prayer, ms.illumination, ms.ageDays, ms.phaseDeg < 180, Terms.plain(phaseName),
            (mEcl[0] / 30).toInt().let { if (Terms.on) Terms.sign(it) else signs[it] }, mEcl[0] in 210.0..240.0, "ساعت $ruler", "—",   // M2: no unsourced «سعد/نحس» label (removed app-wide in v12.2)
            vis, wd == 6 || occs.any { it.holiday })
    }
}

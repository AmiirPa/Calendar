package ir.nojum.calendar.astro

import kotlin.math.*

/**
 * v12.1 planet detail data (G144–G167, A04, A06, R23, I08).
 *  - Galilean moons: Meeus, Astronomical Algorithms 2nd ed., ch. 44 «low accuracy» method (≈0.1 Jupiter radius).
 *  - Saturn rings: Meeus ch. 45 (B, a, b) — ring tilt to the Earth.
 *  - Mean orbital elements: E. M. Standish (JPL), «Keplerian Elements for Approximate Positions of the Major Planets», Table 1 (1800–2050).
 *  - Physical data: NASA Planetary Fact Sheet (D. R. Williams, NSSDCA).
 *  - Minor bodies / TNOs: osculating elements from JPL SBDB (epoch JD 2461200.5 TDB = 2026-06-23.0, ecliptic J2000), two-body Kepler
 *    propagation (no planetary perturbations → error grows from arcseconds near the epoch to arcminutes after years; shown in the UI).
 */
object Planets121 {
    // ---------------- Galilean moons ----------------
    class Moon4(val name: String, val fa: String, val x: Double, val y: Double, val behind: Boolean)
    /** X (Jupiter equatorial radii, + toward WEST), Y (+ north) of Io, Europa, Ganymede, Callisto at [jd] (UT ≈ TT ok at this accuracy). */
    fun galilean(jd: Double): List<Moon4> {
        val d = jd - 2451545.0
        val v = (172.74 + 0.00111588 * d) * AMath.DEG
        val m = (357.529 + 0.9856003 * d) * AMath.DEG
        val n = (20.020 + 0.0830853 * d) * AMath.DEG + 0.329 * AMath.DEG * sin(v)
        val j = (66.115 + 0.9025179 * d) * AMath.DEG - 0.329 * AMath.DEG * sin(v)
        val a = (1.915 * sin(m) + 0.020 * sin(2 * m)) * AMath.DEG
        val b = (5.555 * sin(n) + 0.168 * sin(2 * n)) * AMath.DEG
        val k = j + a - b
        val rr = 1.00014 - 0.01671 * cos(m) - 0.00014 * cos(2 * m)
        val r = 5.20872 - 0.25208 * cos(n) - 0.00611 * cos(2 * n)
        val delta = sqrt(r * r + rr * rr - 2 * r * rr * cos(k))
        val psi = asin(rr / delta * sin(k))
        val dd = d - delta / 173.0
        val u = doubleArrayOf(163.8069 + 203.4058646 * dd, 358.4140 + 101.2916335 * dd, 5.7176 + 50.2345180 * dd, 224.8092 + 21.4879800 * dd).map { it * AMath.DEG + psi - b }.toDoubleArray()
        val g = (331.18 + 50.310482 * dd) * AMath.DEG; val h = (87.45 + 21.569231 * dd) * AMath.DEG
        val u1 = u[0] + 0.473 * AMath.DEG * sin(2 * (u[0] - u[1])); val u2 = u[1] + 1.065 * AMath.DEG * sin(2 * (u[1] - u[2]))
        val u3 = u[2] + 0.165 * AMath.DEG * sin(g); val u4 = u[3] + 0.843 * AMath.DEG * sin(h)
        val r1 = 5.9057 - 0.0244 * cos(2 * (u[0] - u[1])); val r2 = 9.3966 - 0.0882 * cos(2 * (u[1] - u[2]))
        val r3 = 14.9883 - 0.0216 * cos(g); val r4 = 26.3627 - 0.1939 * cos(h)
        val lam = (34.35 + 0.083091 * d) * AMath.DEG + 0.329 * AMath.DEG * sin(v) + b
        val ds = 3.12 * sin(lam + 42.8 * AMath.DEG)
        val de = (ds - 2.22 * sin(psi) * cos(lam + 22 * AMath.DEG) - 1.30 * (r - delta) / delta * sin(lam - 100.5 * AMath.DEG)) * AMath.DEG
        val names = listOf("Io" to "آیو", "Europa" to "اروپا", "Ganymede" to "گانیمد", "Callisto" to "کالیستو")
        return listOf(u1 to r1, u2 to r2, u3 to r3, u4 to r4).mapIndexed { i, (ui, ri) ->
            // cos(u) > 0 → the moon is on the far side of Jupiter (Meeus: «the satellite is behind Jupiter» when cos u > 0 and |X| < 1)
            Moon4(names[i].first, names[i].second, ri * sin(ui), -ri * cos(ui) * sin(de), cos(ui) > 0)
        }
    }

    // ---------------- Saturn rings ----------------
    class Rings(val bDeg: Double, val majorArcsec: Double, val minorArcsec: Double)
    fun saturnRings(ms: Long): Rings {
        val p = Ephemeris.position(Body.SATURN, ms, false)
        val t = AstroTime.centuries(p.jde)
        val inc = (28.075216 - 0.012998 * t + 0.000004 * t * t) * AMath.DEG
        val om = (169.508470 + 1.394681 * t + 0.000412 * t * t) * AMath.DEG
        val lam = p.lonDeg * AMath.DEG; val bet = p.latDeg * AMath.DEG
        val b = asin(sin(inc) * cos(bet) * sin(lam - om) - cos(inc) * sin(bet))
        val a = 375.35 / p.distanceAU
        return Rings(b * AMath.RAD, a, a * abs(sin(b)))
    }

    // ---------------- orbital elements & physical data ----------------
    /** a (AU), e, i (deg), L, ϖ (long. perihelion), Ω (deg) at J2000 — Standish Table 1. */
    class Elements(val a: Double, val e: Double, val iDeg: Double, val lDeg: Double, val varpiDeg: Double, val nodeDeg: Double) {
        val periodYears get() = a.pow(1.5)
        val periAU get() = a * (1 - e)
        val aphAU get() = a * (1 + e)
    }
    val ELEMENTS: Map<Body, Elements> = mapOf(
        Body.MERCURY to Elements(0.38709927, 0.20563593, 7.00497902, 252.25032350, 77.45779628, 48.33076593),
        Body.VENUS to Elements(0.72333566, 0.00677672, 3.39467605, 181.97909950, 131.60246718, 76.67984255),
        Body.MARS to Elements(1.52371034, 0.09339410, 1.84969142, -4.55343205, -23.94362959, 49.55953891),
        Body.JUPITER to Elements(5.20288700, 0.04838624, 1.30439695, 34.39644051, 14.72847983, 100.47390909),
        Body.SATURN to Elements(9.53667594, 0.05386179, 2.48599187, 49.95424423, 92.59887831, 113.66242448),
        Body.URANUS to Elements(19.18916464, 0.04725744, 0.77263783, 313.23810451, 170.95427630, 74.01692503),
        Body.NEPTUNE to Elements(30.06992276, 0.00859048, 1.77004347, -55.12002969, 44.96476227, 131.78422574),
        Body.PLUTO to Elements(39.48211675, 0.24882730, 17.14001206, 238.92903833, 224.06891629, 110.30393684),
    )
    const val ELEMENTS_SRC = "JPL (Standish)، عناصر کپلری تقریبی سیارات، جدول ۱، J2000"
    /** diameter km, mass 10^24 kg, density kg/m³, gravity m/s², sidereal rotation h (− retrograde), orbital period d. */
    class Phys(val diamKm: Double, val mass24: Double, val density: Double, val gravity: Double, val rotH: Double, val orbitD: Double)
    val PHYS: Map<Body, Phys> = mapOf(
        Body.MERCURY to Phys(4879.0, 0.330, 5429.0, 3.7, 1407.6, 88.0), Body.VENUS to Phys(12104.0, 4.87, 5243.0, 8.9, -5832.5, 224.7),
        Body.MARS to Phys(6792.0, 0.642, 3934.0, 3.7, 24.6, 687.0), Body.JUPITER to Phys(142984.0, 1898.0, 1326.0, 23.1, 9.9, 4331.0),
        Body.SATURN to Phys(120536.0, 568.0, 687.0, 9.0, 10.7, 10747.0), Body.URANUS to Phys(51118.0, 86.8, 1270.0, 8.7, -17.2, 30589.0),
        Body.NEPTUNE to Phys(49528.0, 102.0, 1638.0, 11.0, 16.1, 59800.0), Body.PLUTO to Phys(2376.0, 0.0130, 1850.0, 0.7, -153.3, 90560.0),
        Body.MOON to Phys(3475.0, 0.073, 3344.0, 1.6, 655.7, 27.3), Body.SUN to Phys(1392700.0, 1988500.0, 1408.0, 274.0, 609.1, Double.NaN),
    )
    const val PHYS_SRC = "NASA Planetary Fact Sheet (NSSDCA)"

    /** Times of greatest elongation of Mercury/Venus in [fromMs, toMs) with elongation (deg) and east (evening) flag. */
    class MaxElong(val ms: Long, val elongDeg: Double, val evening: Boolean)
    fun maxElongations(body: Body, fromMs: Long, toMs: Long): List<MaxElong> {
        val out = ArrayList<MaxElong>(); val day = 86_400_000L
        fun e(t: Long) = Ephemeris.elongationDeg(body, t)
        var t = fromMs; var e0 = e(t - day); var e1 = e(t)
        while (t < toMs) {
            val e2 = e(t + day)
            if (e1 > e0 && e1 >= e2) {
                var a = t - day; var b = t + day
                while (b - a > 60_000) { val m1 = a + (b - a) / 3; val m2 = b - (b - a) / 3; if (e(m1) < e(m2)) a = m1 else b = m2 }
                val ms = (a + b) / 2
                val s = Ephemeris.position(Body.SUN, ms, false); val p = Ephemeris.position(body, ms, false)
                out += MaxElong(ms, e(ms), AMath.norm180(p.lonDeg - s.lonDeg) > 0)
            }
            t += day; e0 = e1; e1 = e2
        }
        return out
    }

    // ---------------- minor bodies (two-body) ----------------
    class Minor(val key: String, val fa: String, val full: String, val e: Double, val a: Double, val i: Double, val node: Double, val peri: Double, val m0: Double, val nDegDay: Double, val h: Double, val g: Double, val diamKm: Double, val kind: String)
    const val MINOR_EPOCH_JD = 2461200.5
    const val MINOR_SRC = "JPL Small-Body Database (عناصر مداری لحظه‌ای، مبدأ JD 2461200.5، دایرةالبروج J2000)، انتشار دوجسمی"
    val MINOR = listOf(
        Minor("Ceres", "سرس", "1 Ceres", .07969229514816586, 2.765552595034094, 10.58802780183462, 80.24862682043221, 73.29421453021587, 274.4193463761342, .21430445064843, 3.34, 0.12, 939.4, "سیاره‌ی کوتوله"),
        Minor("Pallas", "پالاس", "2 Pallas", .2307000995648547, 2.769559010737709, 34.93279321851542, 172.8866193357694, 310.9699161652136, 254.2496521742734, .2138396029251949, 4.12, 0.11, 513.0, "سیارک"),
        Minor("Vesta", "وستا", "4 Vesta", .09020374382834395, 2.361365965127599, 7.143925545058711, 103.701293265032, 151.4686478221564, 81.19015607686903, .2716183613599909, 3.25, 0.32, 522.77, "سیارک"),
        Minor("Eris", "اریس", "136199 Eris", .4382385347971672, 67.93394687853566, 43.9258279471791, 36.00477044417249, 150.7949235840312, 211.774434275007, .001760247770619088, -1.26, 0.15, 2326.0, "سیاره‌ی کوتوله‌ی فرانپتونی"),
        Minor("Makemake", "ماکی‌ماکی", "136472 Makemake", .1588889953992523, 45.57093317300052, 29.02785603743067, 79.2948338209406, 297.0922733397207, 169.9379962048232, .003203850120050116, -0.25, 0.15, 1430.0, "سیاره‌ی کوتوله‌ی فرانپتونی"),
        Minor("Haumea", "هائومیا", "136108 Haumea", .1944430148898797, 43.06029023650952, 28.20847393040364, 121.7860561329425, 240.6905472508661, 223.2104118812299, .003488097731816818, 0.14, 0.15, 1632.0, "سیاره‌ی کوتوله‌ی فرانپتونی"),
        Minor("Gonggong", "گونگ‌گونگ", "225088 Gonggong", .5042510000302973, 66.86666567773766, 30.89906721170288, 336.8383156185827, 206.6232839773693, 111.664541568459, .001802559348482343, 1.82, 0.15, 1230.0, "جرم فرانپتونی"),
        Minor("Quaoar", "کوائوار", "50000 Quaoar", .03520019261837198, 43.15617622670811, 7.991575800732639, 188.9191248092036, 163.209046106457, 292.8487574842713, .003476479214379914, 2.41, 0.15, 1110.0, "جرم فرانپتونی"),
        Minor("Orcus", "اورکوس", "90482 Orcus", .2205240628250881, 39.37686537914865, 20.55681019612, 268.4053519455824, 73.56848606705262, 189.0972913554275, .003988800931399829, 2.13, 0.15, 910.0, "جرم فرانپتونی"),
        Minor("Sedna", "سدنا", "90377 Sedna", .8598824585187618, 543.7195289104732, 11.92527582847476, 144.5061662673739, 311.0987725939751, 358.5956944005428, 7.773948799642578E-5, 1.50, 0.15, 995.0, "جرم فرانپتونی دوردست"),
    )
    /** Heliocentric ecliptic J2000 rectangular (AU) at TT jde. */
    fun minorHelio(o: Minor, jde: Double): Vec3 {
        val m = Math.toRadians(AMath.norm360(o.m0 + o.nDegDay * (jde - MINOR_EPOCH_JD)))
        var ea = if (o.e > 0.8) PI else m
        repeat(60) { val f = ea - o.e * sin(ea) - m; ea -= f / (1 - o.e * cos(ea)) }
        val xv = o.a * (cos(ea) - o.e); val yv = o.a * sqrt(1 - o.e * o.e) * sin(ea)
        val v = atan2(yv, xv); val r = sqrt(xv * xv + yv * yv)
        val om = Math.toRadians(o.node); val w = Math.toRadians(o.peri); val i = Math.toRadians(o.i)
        val u = v + w
        return Vec3(r * (cos(om) * cos(u) - sin(om) * sin(u) * cos(i)), r * (sin(om) * cos(u) + cos(om) * sin(u) * cos(i)), r * sin(u) * sin(i))
    }
    /** Earth heliocentric ecliptic J2000 rectangular (AU) from VSOP87D (of date) precessed to J2000. */
    fun earthHelioJ2000(jde: Double): Vec3 {
        val e = Vsop87.heliocentric(2, jde)
        val (l, b) = EarthFrame.precessEcliptic(e.lon, e.lat, jde, AstroTime.J2000)
        return Vec3.fromSpherical(l, b, e.r)
    }
    class MinorPos(val raJ2000: Double, val decJ2000: Double, val distAU: Double, val helioAU: Double, val mag: Double, val lonJ2000: Double, val latJ2000: Double)
    /** Astrometric geocentric RA/Dec J2000 (light-time corrected), distance, magnitude (H,G system). */
    fun minorPosition(o: Minor, ms: Long): MinorPos {
        val jde = AstroTime.jdeFromJd(AstroTime.jdFromMillis(ms))
        val earth = earthHelioJ2000(jde)
        var tau = 0.0; var geo = Vec3(0.0, 0.0, 0.0); var helio = Vec3(0.0, 0.0, 0.0)
        repeat(3) { helio = minorHelio(o, jde - tau); geo = helio - earth; tau = AMath.LIGHT_DAY_PER_AU * geo.norm() }
        val lon = geo.lon(); val lat = geo.lat()
        val eps = Math.toRadians(23.4392911)
        val (ra, dec) = EarthFrame.eclToEq(lon, lat, eps)
        val r = helio.norm(); val d = geo.norm()
        val sunR = earth.norm()
        val beta = acos(((r * r + d * d - sunR * sunR) / (2 * r * d)).coerceIn(-1.0, 1.0))
        val phi1 = exp(-3.33 * tan(beta / 2).pow(0.63)); val phi2 = exp(-1.87 * tan(beta / 2).pow(1.22))
        val mag = o.h + 5 * log10(r * d) - 2.5 * log10((1 - o.g) * phi1 + o.g * phi2)
        return MinorPos(AMath.norm360(Math.toDegrees(ra)), Math.toDegrees(dec), d, r, mag, AMath.norm360(Math.toDegrees(lon)), Math.toDegrees(lat))
    }

    // ---------------- Lagrange points ----------------
    /** Collinear points of the circular restricted 3-body problem: distance from the SECONDARY in units of the separation (L1 toward
     *  the primary, L2 beyond), and L3 distance from the PRIMARY (opposite side). Solved by Newton on the exact quintic equations. */
    fun collinear(mu: Double): Triple<Double, Double, Double> {
        fun solve(f: (Double) -> Double, x0: Double): Double { var x = x0; repeat(80) { val h = 1e-9; val d = (f(x + h) - f(x - h)) / (2 * h); x -= f(x) / d }; return x }
        // positions along the axis in the rotating frame: primary at −mu, secondary at 1−mu
        fun fx(x: Double): Double { val r1 = x + mu; val r2 = x - 1 + mu; return x - (1 - mu) * r1 / abs(r1).pow(3) - mu * r2 / abs(r2).pow(3) }
        val g = (mu / 3).pow(1.0 / 3)
        val l1 = solve(::fx, 1 - mu - g); val l2 = solve(::fx, 1 - mu + g); val l3 = solve(::fx, -1 - 5 * mu / 12)
        return Triple((1 - mu) - l1, l2 - (1 - mu), -(l3) - mu)
    }
    /** μ for Sun–(Earth+Moon) and Earth–Moon (IAU 2015 / DE440 mass ratios). */
    const val MU_SUN_EARTH = 3.0404234e-6
    const val MU_EARTH_MOON = 0.012150585
}

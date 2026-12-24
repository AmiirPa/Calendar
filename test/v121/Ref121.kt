package ir.nojum.calendar.test.v121

import ir.nojum.calendar.astro.*
import io.github.cosinekitty.astronomy.*
import kotlin.math.*
import io.github.cosinekitty.astronomy.Body as AEB

/** v12.1 engine tests against independent references: astronomy-engine (MIT, cosinekitty, compiled from
 *  a local copy of the reference app), Meeus worked examples, Vallado SGP4 verification set, JPL Horizons, NASA eclipse pages, IMO 2026 table. */
var fails = 0; var passes = 0
val log = StringBuilder()
fun check(name: String, ok: Boolean, msg: String) { if (ok) passes++ else fails++; val l = (if (ok) "PASS " else "FAIL ") + name + " — " + msg; println(l); log.append(l).append('\n') }
fun ms(s: String) = java.time.Instant.parse(s).toEpochMilli()
fun t(ms: Long) = Time.fromMillisecondsSince1970(ms)

fun main() {
    // 1 time scales
    val now = ms("2026-12-19T00:00:00Z")
    check("TAI-UTC 2026", TimeScales.taiMinusUtc(now) == 37.0, "${TimeScales.taiMinusUtc(now)} s (IERS Bulletin C: 37 s since 2017-01-01)")
    check("TT-UTC 2026", abs(TimeScales.ttMinusUtc(now) - 69.184) < 1e-9, "${TimeScales.ttMinusUtc(now)} s")
    check("GPS-UTC 2026", TimeScales.gpsMinusUtc(now) == 18.0, "${TimeScales.gpsMinusUtc(now)} s")
    check("TAI-UTC 1999-06", TimeScales.taiMinusUtc(ms("1999-06-01T00:00:00Z")) == 32.0, "32 s")
    check("DUT1 model |<0.9 s|", abs(TimeScales.dut1(now)) < 0.9, "${"%.3f".format(TimeScales.dut1(now))} s (IERS Bulletin A Dec 2026 is not available offline; |DUT1|<0.9 by definition)")
    check("TDB-TT bound", abs(TimeScales.tdbMinusTt(now)) < 0.0017, "${TimeScales.tdbMinusTt(now)} s")
    check("MJD", abs(TimeScales.mjd(now) - (now / 86400000.0 + 40587.0)) < 1e-9, "${TimeScales.mjd(now)}")
    // 2 nodes vs astronomy-engine
    val from = ms("2026-01-01T00:00:00Z"); val to = ms("2028-01-01T00:00:00Z")
    val nodes = MoonEvents.nodeCrossings(from, to)
    var ae = searchMoonNode(t(from)); var worstN = 0.0; var nN = 0
    for (n in nodes) { while (ae.time.toMillisecondsSince1970() < n.ms - 5 * 86_400_000L) ae = nextMoonNode(ae)
        val d = abs(ae.time.toMillisecondsSince1970() - n.ms) / 1000.0; worstN = max(worstN, d); nN++
        if (n.ascending != (ae.kind == NodeEventKind.Ascending)) worstN = 1e9 }
    check("Moon nodes 2026-27 vs astronomy-engine", worstN < 120 && nN > 50, "$nN crossings, worst |Δt| = ${"%.1f".format(worstN)} s (AE searchMoonNode; both apparent geocentric)")
    val aps = MoonEvents.apsides(from, to); var ap = searchLunarApsis(t(from)); var worstA = 0.0; var worstD = 0.0
    for (a in aps) { while (ap.time.toMillisecondsSince1970() < a.ms - 5 * 86_400_000L) ap = nextLunarApsis(ap)
        worstA = max(worstA, abs(ap.time.toMillisecondsSince1970() - a.ms) / 60000.0); worstD = max(worstD, abs(ap.distanceKm - a.distKm))
        if (a.perigee != (ap.kind == ApsisKind.Pericenter)) worstA = 1e9 }
    check("Moon apsides 2026-27 vs astronomy-engine", worstA < 15 && worstD < 30 && aps.size > 50, "${aps.size} apsides, worst |Δt| = ${"%.1f".format(worstA)} min, |Δd| = ${"%.1f".format(worstD)} km")
    // 3 Galilean: Meeus example 44.a (1992-12-16 0h UT): X1 −3.44 Y1 +0.21, X2 +7.44 +0.25, X3 +1.24 +0.65, X4 +7.08 +1.10
    val g = Planets121.galilean(2448972.5); val ex = listOf(-3.44 to 0.21, 7.44 to 0.25, 1.24 to 0.65, 7.08 to 1.10)
    val dg = g.indices.maxOf { max(abs(g[it].x - ex[it].first), abs(g[it].y - ex[it].second)) }
    check("Galilean moons Meeus 44.a", dg < 0.05, "worst |Δ| = ${"%.3f".format(dg)} Jupiter radii (" + g.joinToString { "${it.name} ${"%.2f".format(it.x)},${"%.2f".format(it.y)}" } + ")")
    var worstG = 0.0
    for (k in 0 until 40) { val tm = from + k * 9L * 86_400_000L + 3_600_000L * k; val gm = Planets121.galilean(AstroTime.jdFromMillis(tm))
        val jv = geoVector(AEB.Jupiter, t(tm), Aberration.Corrected)
        val dj = sqrt(jv.x * jv.x + jv.y * jv.y + jv.z * jv.z); val rJ = 71492.0 / (dj * 149597870.7); val jm = jupiterMoons(t(tm - (dj * 499.004784 * 1000).toLong()))
        for ((i, sv) in listOf(jm.io, jm.europa, jm.ganymede, jm.callisto).withIndex()) {
            val mx = jv.x + sv.x; val my = jv.y + sv.y; val mz = jv.z + sv.z; val dm = sqrt(mx * mx + my * my + mz * mz)
            val sep = acos(((jv.x * mx + jv.y * my + jv.z * mz) / (dj * dm)).coerceIn(-1.0, 1.0))
            worstG = max(worstG, abs(sep / rJ - hypot(gm[i].x, gm[i].y))) } }
    check("Galilean moons vs astronomy-engine (E5 theory), 40 dates", worstG < 0.35, "worst apparent-distance difference ${"%.3f".format(worstG)} Jupiter radii (Meeus low-accuracy method quoted ±0.1–0.3)")
    // 4 Saturn ring tilt
    var worstR = 0.0; for (k in 0 until 24) { val tm = from + k * 30L * 86_400_000L; worstR = max(worstR, abs(abs(Planets121.saturnRings(tm).bDeg) - abs(illumination(AEB.Saturn, t(tm)).ringTilt))) }
    check("Saturn ring tilt B vs astronomy-engine", worstR < 0.05, "worst |ΔB| = ${"%.4f".format(worstR)}° over 24 months")
    // 5 greatest elongations
    for (b in listOf(Body.MERCURY to AEB.Mercury, Body.VENUS to AEB.Venus)) {
        val my = Planets121.maxElongations(b.first, from, to); var w = 0.0; var we = 0.0
        for (e in my) { val r = searchMaxElongation(b.second, t(e.ms - 20 * 86_400_000L)); w = max(w, abs(r.time.toMillisecondsSince1970() - e.ms) / 3600000.0); we = max(we, abs(r.elongation - e.elongDeg)) }
        check("greatest elongation ${b.first.en}", w < 1.0 && we < 0.02 && my.isNotEmpty(), "${my.size} events, worst |Δt| ${"%.2f".format(w)} h, |Δelong| ${"%.4f".format(we)}°") }
    // 6 minor bodies vs JPL Horizons (astrometric J2000 RA/Dec, 0h UT)
    val hz = java.io.File((System.getenv("NJ_ROOT") ?: ".") + "/dl121/horizons_minor.txt").readLines().map { it.split(",").map { s -> s.trim() } }
    val key = mapOf("1" to "Ceres", "136199" to "Eris", "4" to "Vesta", "90377" to "Sedna")
    for (r in hz) { val o = Planets121.MINOR.first { it.key == key[r[0]] }
        val tm = java.time.LocalDate.parse(r[1].substring(0, 11), java.time.format.DateTimeFormatter.ofPattern("yyyy-MMM-dd", java.util.Locale.US)).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        val p = Planets121.minorPosition(o, tm); val sep = AMath.separationDeg(p.raJ2000, p.decJ2000, r[4].toDouble(), r[5].toDouble()) * 3600
        val tol = 600.0 // two-body propagation: arcminutes over ±1.5 years
        check("minor ${o.key} ${r[1].substring(0, 11)} vs Horizons", sep < tol, "Δ = ${"%.1f".format(sep)}″, Δdist = ${"%.4f".format(abs(p.distAU - r[8].toDouble()))} AU (two-body, perturbations ignored)") }
    // 7 galactic
    val (l, b) = Coords121.eqToGal(266.4168, -29.0078) // Sgr A* J2000
    check("galactic Sgr A*", abs(AMath.norm180(l - 359.9443)) < 0.01 && abs(b + 0.0462) < 0.01, "l=${"%.4f".format(l)} b=${"%.4f".format(b)} (ref 359.9443, −0.0462)")
    val (ra2, de2) = Coords121.galToEq(l, b); check("galactic round trip", abs(ra2 - 266.4168) < 1e-6 && abs(de2 + 29.0078) < 1e-6, "")
    val obs = ir.nojum.calendar.astro.Observer(35.6892, 51.389, 1190.0)
    val hz1 = Coords121.j2000ToHorizontal(101.287, -16.716, now, obs, false); val back = Coords121.horizontalToJ2000(hz1.azimuthDeg, hz1.altitudeDeg, now, obs)
    check("alt/az round trip", AMath.separationDeg(back.first, back.second, 101.287, -16.716) < 1e-6, "")
    // 8 meteors: computed 2026 peak date (UT) vs IMO Table 5 date
    val imo = mapOf("QUA" to "01-03", "LYR" to "04-22", "ETA" to "05-06", "SDA" to "07-31", "PER" to "08-13", "DRA" to "10-09", "ORI" to "10-21", "LEO" to "11-17", "GEM" to "12-14", "URS" to "12-22", "ACE" to "02-08", "AUR" to "09-01", "SPE" to "09-09", "NTA" to "11-12", "STA" to "11-05")
    var wm = 0L; for ((c, d) in imo) { val pk = Meteors121.peak(Meteors121.LIST.first { it.code == c }, 2026, obs)
        val dd = abs(pk.peakMs - ms("2026-${d}T12:00:00Z")) / 3_600_000L; wm = max(wm, dd) }
    check("meteor peaks 2026 vs IMO Table 5 dates", wm <= 36, "worst ${wm} h from the listed date's midday (listed dates are UT dates)")
    // 9 SGP4 Vallado verification (tcppver.out, satellite 00005)
    val tle = Tle("00005", "1 00005U 58002B   00179.78495062  .00000023  00000-0  28098-4 0  4753", "2 00005  34.2682 348.7242 1859667 331.7664  19.3264 10.82419157413667")
    val sg = Sgp4(tle); val r0 = sg.propagate(0.0)!!; val r360 = sg.propagate(360.0)!!
    val e0 = hypot(hypot(r0[0] - 7022.46529266, r0[1] + 1400.08296755), r0[2] - 0.03995155)
    val e360 = hypot(hypot(r360[0] + 7154.03120202, r360[1] + 3783.17682504), r360[2] + 3536.19412294)
    val v0 = hypot(hypot(r0[3] - 1.893841015, r0[4] - 6.405893759), r0[5] - 4.534807250)
    check("SGP4 Vallado 00005 t=0", e0 < 1e-3 && v0 < 1e-6, "|Δr| = ${"%.2e".format(e0)} km, |Δv| = ${"%.2e".format(v0)} km/s")
    check("SGP4 Vallado 00005 t=360 min", e360 < 1e-3, "|Δr| = ${"%.2e".format(e360)} km")
    // 10 eclipse central line vs NASA greatest-eclipse points (Espenak, NASA GSFC)
    val ecl = listOf(Triple("2024-04-08", 25.29 to -104.14, "NASA: 25°17′N 104°08′W"), Triple("2026-08-12", 65.16 to -25.21, "NASA: 65°10′N 25°13′W"), Triple("2027-08-02", 25.51 to 33.08, "NASA: 25°31′N 33°05′E"))
    for ((d, ll, src) in ecl) { val y = d.substring(0, 4).toInt(); val e = Eclipses.solarEclipses(y).minByOrNull { abs(it.maxMs - ms("${d}T10:00:00Z")) }!!
        val gp = EclipsePath121.greatest(e)!!; val dd = AMath.separationDeg(gp.lonDeg, gp.latDeg, ll.second, ll.first)
        check("eclipse greatest point $d", dd < 0.3, "${"%.2f".format(gp.latDeg)}, ${"%.2f".format(gp.lonDeg)} vs $src → ${"%.3f".format(dd)}° (${"%.0f".format(dd * 111)} km)") }
    // 11 mansions
    val miss = (0 until 28).filter { Mansions121.star(it) == null }
    check("mansion anchor stars resolve in catalogue", miss.isEmpty(), "missing: $miss")
    val eq = Mansions121.stays(from, from + 60L * 86_400_000L, Mansions121.Method.EQUAL_TROPICAL); val ing = Lunar.mansionIngresses(from, from + 60L * 86_400_000L)
    var wst = 0L; for (s in eq.filter { it.enterMs >= from }) { val m = ing.minByOrNull { abs(it.first - s.enterMs) } ?: continue; if (m.second.index == s.index) wst = max(wst, abs(m.first - s.enterMs)) else wst = Long.MAX_VALUE }
    check("mansion EQUAL_TROPICAL stays = Lunar.mansionIngresses", wst < 5000, "worst ${wst} ms over 60 days")
    val jde = AstroTime.jdeFromJd(AstroTime.jdFromMillis(now)); val sb = Mansions121.bounds(Mansions121.Method.STAR_BASED, jde)
    val spans = (0 until 28).map { AMath.norm360(sb[(it + 1) % 28] - sb[it]) }
    check("mansion STAR_BASED spans positive, sum 360", spans.all { it in 0.5..40.0 } && abs(spans.sum() - 360) < 1e-6, "min ${"%.1f".format(spans.min())}° max ${"%.1f".format(spans.max())}° (Iklil starts at ${"%.2f".format(sb[16])}°)")
    val sc = Mansions121.scorpioByMansions(from, from + 90L * 86_400_000L)
    check("Qamar (mansion definition) periods", sc.size in 3..4 && sc.all { it.durationMs in 40 * 3_600_000L..120 * 3_600_000L }, "${sc.size} periods in 90 days, durations ${sc.joinToString { "%.1f h".format(it.durationMs / 3.6e6) }}")
    // 12 Lagrange
    val (s1, s2, _) = Planets121.collinear(Planets121.MU_SUN_EARTH)
    check("Sun–Earth L1/L2", abs(s1 * 149597870.7 - 1.4915e6) < 0.01e6 && abs(s2 * 149597870.7 - 1.5015e6) < 0.01e6, "L1 ${"%.0f".format(s1 * 149597870.7)} km, L2 ${"%.0f".format(s2 * 149597870.7)} km from Earth (ref ≈1.49–1.50 million km)")
    val (m1, m2, m3) = Planets121.collinear(Planets121.MU_EARTH_MOON)
    check("Earth–Moon L1/L2/L3", abs(m1 - 0.15093) < 0.001 && abs(m2 - 0.16783) < 0.001 && abs(m3 + Planets121.MU_EARTH_MOON - 1.00506) < 0.001, "L1 ${"%.5f".format(m1)} L2 ${"%.5f".format(m2)} (from Moon), L3 ${"%.5f".format(m3)} from Earth = ${"%.5f".format(m3 + Planets121.MU_EARTH_MOON)} from barycentre — Szebehely: 0.15093, 0.16783, 1.00506 (barycentric)")
    // 13 sky brightness sanity: full Moon 40° away at 45° alt adds ≥ 2 mag/arcsec² to a 21.5 site
    val sk = SkyDark121.addNl(21.5, SkyDark121.moonSkyNl(0.0, 40.0, 45.0, 45.0))
    check("Krisciunas–Schaefer full-Moon sky", sk in 17.5..19.8, "21.5 → ${"%.2f".format(sk)} mag/arcsec² (K&S 1991 fig.: full Moon gives ≈18–19.5)")
    check("SQM↔NELM", abs(SkyDark121.nelmFromSqm(21.5) - 6.4) < 0.3 && abs(SkyDark121.sqmFromNelm(SkyDark121.nelmFromSqm(20.0)) - 20.0) < 1e-6, "SQM 21.5 → NELM ${"%.2f".format(SkyDark121.nelmFromSqm(21.5))}")
    // 14 events generator runs
    val t0 = System.currentTimeMillis(); val evs = Events121.generate(from, from + 31L * 86_400_000L, obs); val dt = System.currentTimeMillis() - t0
    check("event generator (Jan 2026)", evs.any { it.title.contains("بدر") } && evs.any { it.cat == EvCat.METEOR }, "${evs.size} events in ${dt} ms: " + evs.groupBy { it.cat }.map { "${it.key}=${it.value.size}" })
    println("RESULT passes=$passes fails=$fails")
    java.io.File((System.getenv("NJ_ROOT") ?: ".") + "/test/v121/ref121_result.txt").writeText(log.toString() + "RESULT passes=$passes fails=$fails\n")
}

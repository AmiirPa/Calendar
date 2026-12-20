package ir.nojum.calendar.test.v12

import ir.nojum.calendar.astro.*

/** v12.0.6 item 1: prints the app's apparent positions for docs/planetarium_validation.md (compared by tools12/planet_val.py). */
fun main() {
    val jds = doubleArrayOf(2444369.5, 2451545.0, 2455362.5, 2459205.25, 2461365.5, 2464388.75)
    val bodies = listOf(Body.SUN to 10, Body.MOON to 301, Body.MERCURY to 199, Body.VENUS to 299, Body.MARS to 499, Body.JUPITER to 599, Body.SATURN to 699, Body.URANUS to 799, Body.NEPTUNE to 899)
    for ((b, id) in bodies) for (jd in jds) { val p = Ephemeris.positionJd(b, jd, false); println("BODY\t$id\t$jd\t${p.raDeg}\t${p.decDeg}") }
    // stars: J2000 catalogue + proper motion (J2000 frame) and the app's apparent place of date
    for (hip in listOf(32349, 91262, 11767, 27989, 30438, 80763, 69673, 37279)) { val s = StarCatalog.byHip(hip) ?: continue
        for (jd in jds) { val jde = AstroTime.jdeFromJd(jd); val yrs = (jde - AstroTime.J2000) / 365.25
            val d0 = s.decDeg + s.pmDecMasYr * yrs / 3.6e6; val r0 = s.raDeg + s.pmRaMasYr * yrs / 3.6e6 / Math.cos(Math.toRadians(s.decDeg))
            val (rm, dm) = s.meanRaDecAt(jde); val (ra, de) = Apparent.raDec(Apparent.frame(jde), rm, dm)
            println("STAR\t$hip\t${s.name}\t$jd\t$r0\t$d0\t$ra\t$de") } }
    // topocentric horizontal with refraction (Tehran 35.6892 N, 51.3890 E, 1190 m)
    val o = Observer(35.6892, 51.389, 1190.0)
    for (b in listOf(Body.SUN, Body.MOON, Body.VENUS, Body.JUPITER)) for (ms in listOf(1795125600000L, 1795147200000L, 1795168800000L, 1763712000000L)) {
        val h = RiseSet.horizontal(b, ms, o, true); val h0 = RiseSet.horizontal(b, ms, o, false); println("HOR\t${b.name}\t$ms\t${h.azimuthDeg}\t${h.altitudeDeg}\t${h0.altitudeDeg}") }
    for (s in listOf(StarCatalog.byHip(32349)!!, StarCatalog.byHip(91262)!!)) for (ms in listOf(1795125600000L, 1795168800000L)) { val h = StarCatalog.horizontal(s, ms, o, true); val h0 = StarCatalog.horizontal(s, ms, o, false)
        println("SHOR\t${s.name}\t$ms\t${h.azimuthDeg}\t${h.altitudeDeg}\t${h0.altitudeDeg}") }
    for (a in listOf(-1.0, 0.0, 2.0, 5.0, 10.0, 20.0, 45.0, 80.0)) println("REFR\t$a\t${EarthFrame.refractionDeg(a)}")
}

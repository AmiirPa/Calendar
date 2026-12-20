package astrotest
import ir.nojum.calendar.astro.*
fun main() {
    // Meeus ex 25.b? Sun 1992-10-13 0h TD: app lon 199°54'21.818" lat +0.72" R 0.99760853
    val jde = 2448908.5; val jd = AstroTime.jdFromJde(jde)
    val s = Ephemeris.positionJd(Body.SUN, jd)
    println("Sun ${AMath.dms(s.lonDeg,3)} ${s.latDeg*3600} ${s.distanceAU} ra ${s.raDeg} dec ${s.decDeg}")
    // Meeus ex 47.a Moon 1992-04-12 0h TD: λ=133.162655 β=-3.229126 Δ=368409.7 km (Meeus series)
    val m = Ephemeris.positionJd(Body.MOON, AstroTime.jdFromJde(2448724.5))
    println("Moon ${m.lonDeg} ${m.latDeg} ${m.distanceKm} ra ${m.raDeg} dec ${m.decDeg}")
    // Meeus ex 33.a Venus 1992-12-20 0h TD: ra 21h04m41.454s = 316.172725 dec -18°53'16.84"
    val v = Ephemeris.positionJd(Body.VENUS, AstroTime.jdFromJde(2448976.5))
    println("Venus ra ${v.raDeg} dec ${AMath.dms(v.decDeg,2)} lon ${v.lonDeg} mag ${Ephemeris.magnitude(v)}")
    // Meeus ex 37.a Pluto 1992-10-13 0h TD astrometric J2000 ra 15h31m43.8s dec -4°27'29"
    val p = Ephemeris.positionJd(Body.PLUTO, AstroTime.jdFromJde(2448908.5))
    println("Pluto ra ${p.raDeg/15} dec ${p.decDeg}")
    println("dT 2025 ${AstroTime.deltaT(2460755.0)}  1990 ${AstroTime.deltaT(2447892.5)}")
    for (b in Body.values()) { val q = Ephemeris.position(b, System.currentTimeMillis()); println("$b ${"%.4f".format(q.lonDeg)} ${"%.4f".format(q.lonSpeedDegPerDay)} R=${q.retrograde}") }
}

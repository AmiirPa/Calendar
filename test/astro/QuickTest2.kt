package astrotest
import ir.nojum.calendar.astro.*
import java.time.*
fun t(ms: Long?, z: ZoneId = ZoneOffset.UTC) = ms?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), z).toString() } ?: "-"
fun main() {
    val teh = ZoneId.of("Asia/Tehran")
    for (y in 1400..1406) println("Nowruz $y: ${t(Seasons.nowruz(y), teh)}")
    println(Seasons.year(2025).map { it.first.name + " " + t(it.second) })
    val from = Instant.parse("2025-01-01T00:00:00Z").toEpochMilli(); val to = Instant.parse("2026-01-01T00:00:00Z").toEpochMilli()
    Lunar.phases(from, from + 70L*86400000).forEach { println("${it.type} ${t(it.epochMs)} ${it.distanceKm.toInt()} super=${it.isSupermoon}") }
    for (y in 2025..2026) { Eclipses.solarEclipses(y).forEach { println(it.toString() + " " + t(it.maxMs)) }; Eclipses.lunarEclipses(y).forEach { println("${it.type} ${t(it.maxMs)} U=${"%.4f".format(it.umbralMagnitude)} P=${"%.4f".format(it.penumbralMagnitude)} g=${"%.4f".format(it.gamma)} P1 ${t(it.p1)} U1 ${t(it.u1)} U2 ${t(it.u2)} U3 ${t(it.u3)} U4 ${t(it.u4)} P4 ${t(it.p4)}") } }
    val teh0 = Observer(35.6892, 51.3890, 1190.0)
    val d = LocalDate.of(2025, 3, 20)
    for (b in listOf(Body.SUN, Body.MOON, Body.VENUS)) { val r = RiseSet.of(b, d, teh, teh0); println("$b rise ${t(r.rise, teh)} transit ${t(r.transit, teh)} set ${t(r.set, teh)} alt ${r.transitAltitudeDeg}") }
    val tw = RiseSet.twilight(d, teh, teh0); println("civil ${t(tw.civilDawn, teh)} ${t(tw.civilDusk, teh)} astro ${t(tw.astronomicalDawn,teh)} ${t(tw.astronomicalDusk,teh)}")
    Transits.stations(Body.MERCURY, from, to).forEach { println("Mercury ${it.type} ${t(it.epochMs)} ${"%.3f".format(it.lonDeg)}") }
    MoonInScorpio.intervals(from, from + 62L*86400000, ScorpioMode.SIGN).forEach { println("SIGN ${t(it.startMs, teh)} -> ${t(it.endMs, teh)}") }
    MoonInScorpio.intervals(from, from + 62L*86400000, ScorpioMode.CONSTELLATION).forEach { println("CONST ${t(it.startMs, teh)} -> ${t(it.endMs, teh)}") }
    val mi = Lunar.info(Instant.parse("1992-04-12T00:00:00Z").toEpochMilli() - 59000)
    println(mi)
    val h = Houses.compute(Instant.parse("2000-01-01T12:00:00Z").toEpochMilli(), Observer(51.5, 0.0), HouseSystem.PLACIDUS); println(h.cusps.map{"%.3f".format(it)} + " asc ${h.ascendantDeg} mc ${h.mcDeg}")
    val hk = Houses.compute(Instant.parse("2000-01-01T12:00:00Z").toEpochMilli(), Observer(51.5, 0.0), HouseSystem.KOCH); println(hk.cusps.map{"%.3f".format(it)})
    println(Constellations.ofBody(Body.SUN, System.currentTimeMillis()).latin + " " + Constellations.find(15*16.49, -26.43).latin)
    println("stars ${StarCatalog.stars.size} first ${StarCatalog.stars[0].name} ${StarCatalog.stars[0].nameFa} ${StarCatalog.figures.size} ${Constellations.outline("Sco").map{it.size}}")
}

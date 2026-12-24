package ir.nojum.calendar.test.v12

import ir.nojum.calendar.astro.*
import ir.nojum.calendar.gfx.ui.feat9.Calc1209

/** v12.0.9: prints Calc1209 results (UTC ms) for tools12/val1209.py (astronomy-engine + NASA comparison). Tehran observer. */
fun main() {
    val o = Observer(35.6892, 51.389, 1190.0)
    val dump = java.io.File((System.getenv("NJ_ROOT") ?: ".") + "/docs/astro_val_1209_stars.tsv").printWriter()
    for (s in Calc1209.zodiacStars() + listOf(StarCatalog.byHip(32349)!!, StarCatalog.byHip(91262)!!)) dump.println("${Calc1209.starLabel(s)}\t${s.hip}\t${s.raDeg}\t${s.decDeg}\t${s.pmRaMasYr}\t${s.pmDecMasYr}")
    dump.close()
    val from = 1795132800000L // 2026-11-21 00:00 UTC
    val to = from + 730L * Calc1209.DAY
    for (c in Calc1209.conjunctions(from, from + 365L * Calc1209.DAY)) println("CONJ\t${c.star.hip}\t${c.star.name}\t${c.ms}\t${c.sepDeg}\t${c.moonNorth}")
    for (x in Calc1209.occultations(from, to, o)) println("OCC\t${x.name}\t${x.disappear}\t${x.reappear}\t${x.minSepDeg}\t${x.moonAltD}\t${x.moonAltR}\t${x.sunAltD}")
    // a known window for a wider check of the global/topocentric logic: 2023–2025 (Antares, Spica, Regulus series)
    for (x in Calc1209.occultations(1672531200000L, 1672531200000L + 1095L * Calc1209.DAY, o)) println("OCCP\t${x.name}\t${x.disappear}\t${x.reappear}\t${x.minSepDeg}\t${x.moonAltD}")
    for (b in listOf(Body.MERCURY, Body.VENUS)) for (t in Calc1209.transits(b, 1999, 2125)) println("TRANS\t${b.name}\t${t.c1}\t${t.c2}\t${t.max}\t${t.c3}\t${t.c4}\t${t.minSepArcsec}")
    for (l in Calc1209.moonMaxPerLunation(from, 13, o)) println("LMAX\t${l.newMoon}\t${l.ms}\t${l.altDeg}")
    for (b in listOf(Body.SUN, Body.MOON, Body.MERCURY, Body.VENUS, Body.MARS, Body.JUPITER, Body.SATURN)) { val s = Calc1209.speeds(b, from, 13, 30); for (i in 0 until 13) println("SPD\t${b.name}\t${from + i * 30L * Calc1209.DAY}\t${s[i * 2 + 1]}") }
    for (b in listOf(Body.MARS, Body.JUPITER, Body.SATURN, Body.URANUS, Body.NEPTUNE)) { val p = Calc1209.nextOpposition(b, from) ?: continue; println("OPP\t${b.name}\t${p.ms}\t${p.distAU}\t${p.mag}\t${p.constellation}") }
    for (y in listOf(1404, 1405, 1406)) { val c = Calc1209.yearCmp(y, 365); println("YEAR\t$y\t${c.seasons.joinToString("\t")}\t${c.newMoons}\t${c.fullMoons}") }
    val st = listOf(StarCatalog.byHip(32349)!! to 0, StarCatalog.byHip(91262)!! to 0)
    for (tr in Calc1209.night(from + 14 * Calc1209.HOUR, from + 26 * Calc1209.HOUR, o, st, 60)) { val a = tr.alt; for (i in 0 until a.size / 2) println("NIGHT\t${tr.name}\t${from + 14 * Calc1209.HOUR + i * 3_600_000L}\t${a[i * 2 + 1]}") }
}

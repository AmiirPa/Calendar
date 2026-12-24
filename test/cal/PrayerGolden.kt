import ir.nojum.calendar.cal.*
import java.io.File
import java.time.Instant
import java.time.ZoneId

/**
 * #63 Prayer-time regression gate (اوقات شرعی). Run: test/cal/prayer_gate.sh  (exit code 0 = PASS).
 *
 * Golden data: test/fixtures/prayer/ut_official_1404_1405.tsv — every day of 1404 and 1405 for the 31 provincial
 * centres + 7 pilgrimage cities (Najaf, Karbala, Kadhimain, Samarra, Makkah, Madinah, Damascus) as published by the
 * Institute of Geophysics, University of Tehran (calendar.ut.ac.ir; URLs in ut_official_sources.tsv), 166 440 cells.
 * Engine runs with DEFAULT settings at the coordinates printed on each official sheet; the compared value is the
 * minute the app displays ([PrayerDay.minutes]).
 *
 * Pass rule: no cell differs by more than 1 minute, and a 1-minute difference is accepted only for a genuine
 * rounding tie — the engine's exact time lies within TIE_SEC of hh:mm:30 (the official program and ours then differ
 * only by milliseconds of ephemeris). Any other difference fails.
 */
const val TIE_SEC = 0.06
var gp = 0; var gf = 0
fun gcheck(name: String, ok: Boolean, info: String = "") { if (ok) gp++ else { gf++; println("FAIL: $name $info") } }

fun zoneOfCity(city: String): ZoneId = ZoneId.of(when (city) {
    "Najaf", "Karbala", "Kadhimain", "Samarra" -> "Asia/Baghdad"
    "Makkah", "Madinah" -> "Asia/Riyadh"
    "Damascus" -> "Asia/Damascus"
    else -> "Asia/Tehran" })

fun main(args: Array<String>) {
    val root = args.getOrNull(0) ?: (System.getenv("NJ_ROOT") ?: ".")
    val keys = listOf(PrayerTime.FAJR, PrayerTime.SUNRISE, PrayerTime.DHUHR, PrayerTime.SUNSET, PrayerTime.MAGHRIB, PrayerTime.MIDNIGHT)
    val rows = File("$root/test/fixtures/prayer/ut_official_1404_1405.tsv").readLines().filter { it.isNotBlank() && !it.startsWith("#") }
    val t0 = System.currentTimeMillis()
    var cells = 0; var exact = 0; var ties = 0; var bad = 0; var maxAbs = 0
    val perKey = HashMap<PrayerTime, Int>(); val badList = ArrayList<String>()
    val ram = HashMap<String, IntArray>()   // city -> [cells, mismatches] for Ramadan imsak/iftar
    for (l in rows) {
        val p = l.split("\t")
        val city = p[0]; val y = p[1].toInt(); val mo = p[2].toInt(); val da = p[3].toInt()
        val jdn = Jalali.toJdn(y, mo, da); val z = zoneOfCity(city)
        val d = PrayerCalc.compute(jdn, p[4].toDouble(), p[5].toDouble(), zone = z)
        gcheck("$city $y/$mo/$da fully valid", d.fullyValid)
        val h = Hijri.fromJdn(jdn)
        for ((i, k) in keys.withIndex()) {
            val (hh, mm) = p[6 + i].split(":").map(String::toInt)
            var off = hh * 60 + mm
            var ours = d.minutes[k]!!
            if (k == PrayerTime.MIDNIGHT && off < 600) off += 1440
            val diff = ours - off
            cells++
            if (h.month == 9 && (k == PrayerTime.FAJR || k == PrayerTime.MAGHRIB)) {
                val r = ram.getOrPut(city) { IntArray(2) }; r[0]++; if (diff != 0) r[1]++
            }
            if (diff == 0) { exact++; continue }
            maxAbs = maxOf(maxAbs, Math.abs(diff)); perKey[k] = (perKey[k] ?: 0) + 1
            // exact seconds of the minute (local clock)
            val exMs = d.exactMillis[k]!!
            val localSec = ((exMs / 1000.0 + PrayerCalc.utcOffsetSec(z, Instant.ofEpochMilli(exMs))) % 60.0 + 60.0) % 60.0
            val isTie = Math.abs(diff) == 1 && Math.abs(localSec - 30.0) < TIE_SEC
            if (isTie) ties++ else { bad++; badList.add("$city $y/$mo/$da ${k.titleEn} official ${p[6 + i]} ours ${d.hm(k, Lang.EN)} (sec %.3f)".format(localSec)) }
        }
    }
    println("== #63 prayer golden: ${rows.size} days, $cells cells: exact=$exact rounding-ties(±${TIE_SEC}s of :30)=$ties other=$bad max|Δ|=$maxAbs min  per-time=$perKey  (%d ms)".format(System.currentTimeMillis() - t0))
    badList.take(30).forEach { println("   $it") }
    gcheck("no non-tie deviation from the official tables", bad == 0, "$bad")
    gcheck("max deviation ≤ 1 min", maxAbs <= 1)
    gcheck("ties < 0.05 % of cells", ties * 2000 < cells, "$ties")
    println("   Ramadan (1446 tail, 1447, 1448) imsak/iftar basis = Fajr/Maghrib: " + ram.entries.filter { it.key == "Tehran" || it.key == "Mashhad" || it.key == "Qom" }.joinToString { "${it.key} ${it.value[0] - it.value[1]}/${it.value[0]} exact" })
    for (c in listOf("Tehran", "Mashhad")) gcheck("Ramadan $c fajr/maghrib exact", (ram[c]?.get(1) ?: 1) == 0, "${ram[c]?.toList()}")

    // Imsak = Fajr − 10 min (Iranian custom; the official sheets do not print Imsak)
    run {
        val d = PrayerCalc.compute(Jalali.toJdn(1405, 12, 1), 35.70, 51.42)
        gcheck("imsak = fajr − 10", d.minutes[PrayerTime.IMSAK]!! == d.minutes[PrayerTime.FAJR]!! - 10)
    }
    // Iran: no DST since 1401/06/31 even on a device whose tzdata predates 2022b
    run {
        val tz = ZoneId.of("Asia/Tehran")
        gcheck("Iran 2026-07-01 offset +03:30", PrayerCalc.utcOffsetSec(tz, Instant.parse("2026-07-01T08:00:00Z")) == 12600)
        gcheck("Iran 2021-07-01 offset +04:30 (historic DST)", PrayerCalc.utcOffsetSec(tz, Instant.parse("2021-07-01T08:00:00Z")) == 16200)
    }
    // Other zones keep their tz-database DST (e.g. Europe/London summer time)
    run {
        val lon = PrayerCalc.compute(CalMath.gregorianToJdn(2026, 7, 1), 51.5074, -0.1278, zone = ZoneId.of("Europe/London"))
        val dh = lon.minutes[PrayerTime.DHUHR]!!
        gcheck("London dhuhr in BST ≈ 13:04", dh in 13 * 60 + 2..13 * 60 + 6, CalText.hm(dh, Lang.EN))
    }
    // High latitude / polar: explicit flags, never garbage
    run {
        val oslo = PrayerCalc.compute(CalMath.gregorianToJdn(2026, 6, 21), 59.91, 10.75, zone = ZoneId.of("Europe/Oslo"))
        println("   Oslo 2026-06-21: $oslo  adjusted=${oslo.highLatAdjusted} polar=${oslo.polar}")
        gcheck("Oslo June: fajr flagged high-lat adjusted", PrayerTime.FAJR in oslo.highLatAdjusted && !oslo.polar && !oslo.fullyValid)
        // official «شب‌های سفید» rule: Imsak = Dhuhr(prev day) + 12 h, Fajr = Imsak + 30 min
        val im = oslo.exactMillis[PrayerTime.IMSAK]!!; val fj = oslo.exactMillis[PrayerTime.FAJR]!!; val dh = oslo.exactMillis[PrayerTime.DHUHR]!!
        gcheck("Oslo white night: fajr = imsak + 30 min", Math.abs(fj - im - 1_800_000L) < 1000)
        gcheck("Oslo white night: imsak ≈ dhuhr − 12 h", Math.abs(dh - im - 43_200_000L) < 60_000, "${(dh - im) / 1000}s")
        val osloA = PrayerCalc.compute(CalMath.gregorianToJdn(2026, 6, 21), 59.91, 10.75, zone = ZoneId.of("Europe/Oslo"), s = PrayerSettings(utWhiteNights = false))
        println("   Oslo (utWhiteNights=false, ANGLE_BASED): $osloA")
        val tromso = PrayerCalc.compute(CalMath.gregorianToJdn(2026, 6, 21), 69.65, 18.96, zone = ZoneId.of("Europe/Oslo"))
        println("   Tromsø 2026-06-21: $tromso  polar=${tromso.polar}")
        gcheck("Tromsø midnight sun: polar, sunrise/sunset undefined", tromso.polar && tromso.epochMillis[PrayerTime.SUNRISE] == Long.MIN_VALUE && tromso.minutes[PrayerTime.SUNSET] == null)
        val tromsoW = PrayerCalc.compute(CalMath.gregorianToJdn(2026, 12, 21), 69.65, 18.96, zone = ZoneId.of("Europe/Oslo"))
        gcheck("Tromsø polar night: polar", tromsoW.polar)
        val tehran = PrayerCalc.compute(CalMath.gregorianToJdn(2026, 6, 21), 35.70, 51.42)
        gcheck("Tehran June fully valid", tehran.fullyValid)
    }
    // Qibla: great-circle value kept in sphericalBearing (218.476° at 35.6961N 51.4231E); review 4-L4 (v13.1.2) the shown bearing is the
    // WGS-84 geodesic (Vincenty α1; GeographicLib gives 218.615° here)
    gcheck("Qibla Tehran sphere 218.476°", Math.abs(Qibla.sphericalBearing(35.6961, 51.4231) - 218.476) < 0.001, "%.4f".format(Qibla.sphericalBearing(35.6961, 51.4231)))
    gcheck("Qibla Tehran geodesic 218.615°", Math.abs(Qibla.bearing(35.6961, 51.4231) - 218.615) < 0.002, "%.4f".format(Qibla.bearing(35.6961, 51.4231)))

    println("PRAYER GOLDEN: pass=$gp fail=$gf")
    if (gf > 0) System.exit(1)
}

package placestest.tehran

import ir.nojum.calendar.places.PlaceDb

/** v13.1: the default place must resolve to Tehran — nearest/display place for Tehran's coordinates is «تهران» (a field
 *  report showed another town on the widgets). Run: test/places/tehran_nearest.sh */
fun main() {
    var fails = 0
    fun check(ok: Boolean, msg: String) { println((if (ok) "PASS " else "FAIL ") + msg); if (!ok) fails++ }
    val lat = 35.6892; val lon = 51.3890
    val n = PlaceDb.nearest(lat, lon, 3, 50.0)
    println("nearest: " + n.map { "${it.place.displayName} ${"%.2f".format(it.distanceKm)}km ${it.place.lat},${it.place.lon} tz=${it.place.tz}" })
    val d = PlaceDb.displayPlaceFor(lat, lon)
    println("display: ${d?.place?.displayName} ${d?.distanceKm} tz=${d?.place?.tz}")
    val c = PlaceDb.nearestCity(lat, lon)
    println("nearestCity: ${c?.place?.displayName} ${c?.distanceKm}")
    check(d?.place?.nameFa == "تهران", "displayPlaceFor(Tehran) == تهران")
    check(c?.place?.nameFa == "تهران", "nearestCity(Tehran) == تهران")
    check((d?.place?.tz ?: "Asia/Tehran") == "Asia/Tehran", "Tehran zone == Asia/Tehran")
    val s = PlaceDb.search("تهران", 1).firstOrNull()
    check(s != null && Math.abs(s.lat - lat) < .2 && Math.abs(s.lon - lon) < .2, "search(تهران) coords ≈ default (${s?.lat}, ${s?.lon})")
    if (fails > 0) { println("TEHRAN NEAREST: $fails FAIL"); kotlin.system.exitProcess(1) }
    println("TEHRAN NEAREST: PASS")
}

package placestest.border

import ir.nojum.calendar.places.PlaceDb

/** review 4-H2 regression: fixes in Nakhchivan's Culfa and Azerbaijan's Astara must not resolve to an Iranian record
 *  (Asia/Tehran); the census village Zardban (Sistan, 25.888, 61.784) stays in Iran; Iranian Jolfa / Astara still resolve.
 *  Run: test/places/border.sh */
fun main() {
    var fails = 0
    fun check(ok: Boolean, msg: String) { println((if (ok) "PASS " else "FAIL ") + msg); if (!ok) fails++ }
    fun at(lat: Double, lon: Double) = PlaceDb.nearest(lat, lon, 1, 30.0).firstOrNull()
    for ((n, ll) in listOf("Culfa (AZ)" to (38.95591 to 45.63023), "Astara (AZ)" to (38.47798 to 48.87251))) {
        val p = at(ll.first, ll.second)
        println("$n → ${p?.place?.displayName} ${p?.place?.id} cc=${p?.place?.countryCode} tz=${p?.place?.tz} cc(poly)=${PlaceDb.countryAt(ll.first, ll.second)}")
        check(p == null || p.place.id !in PlaceDb.FOREIGN_IN_IR, "$n is not resolved to a foreign row labelled IR")
    }
    for ((n, ll) in listOf("Zardban" to (25.888 to 61.784), "Jolfa (IR)" to (38.9376 to 45.6252), "Astara (IR)" to (38.4291 to 48.8721))) {
        val p = at(ll.first, ll.second)
        println("$n → ${p?.place?.displayName} ${"%.2f".format(p?.distanceKm ?: -1.0)}km tz=${p?.place?.tz} cc(poly)=${PlaceDb.countryAt(ll.first, ll.second)}")
        check(p != null && p.place.countryCode == "IR" && p.place.tz == "Asia/Tehran", "$n resolves to an Iranian place on Asia/Tehran")
    }
    for (id in PlaceDb.FOREIGN_IN_IR) { val p = PlaceDb.byId(id); println("foreign row $id = ${p?.displayName} ${p?.lat},${p?.lon}"); check(p != null, "foreign id $id exists in ir.bin") }
    if (fails > 0) { println("BORDER: $fails FAIL"); kotlin.system.exitProcess(1) }
    println("BORDER: PASS")
}

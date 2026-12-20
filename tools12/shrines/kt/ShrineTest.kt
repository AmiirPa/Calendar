import ir.nojum.calendar.places.*
import java.io.File
fun main(args: Array<String>) {
    val bytes = File(args[0]).readBytes()
    val v1 = readShrines(bytes)                 // the reader shipped in src (must still work on v2 files)
    val v2 = readShrinesV2(bytes)
    println("old_reader_count\t${v1.size}"); println("v2_reader_count\t${v2.size}")
    println("search_imamzadeh_saleh\t" + v2.search("امامزاده صالح تجریش").size + "\t" + v2.search("امام زاده صالح").size)
    val origins = listOf("tehran" to (35.6892 to 51.3890), "tabriz" to (38.0800 to 46.2919))
    val keys = File(args[1]).readLines().filter { it.isNotBlank() }.toSet()
    val out = StringBuilder("origin\tkey\tlat\tlon\tvin_m\tvin_az\tsph_km\tsph_az\n")
    for ((on, o) in origins) for (x in v2.filter { it.s.key in keys }) {
        val r = ShrineGeo.inverse(o.first, o.second, x.s.lat, x.s.lon)
        out.append("$on\t${x.s.key}\t${x.s.lat}\t${x.s.lon}\t${r.meters}\t${r.azi1}\t${Data12h.hav(o.first, o.second, x.s.lat, x.s.lon)}\t${Data12h.brg(o.first, o.second, x.s.lat, x.s.lon)}\n")
    }
    File(args[2]).writeText(out.toString())
}
// copy of Data12.haversine / Data12.bearing (the formulas the shrine page uses today), to quantify their error
object Data12h {
    fun hav(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double { val p1 = Math.toRadians(lat1); val p2 = Math.toRadians(lat2); val dp = p2 - p1; val dl = Math.toRadians(lon2 - lon1)
        val a = Math.pow(Math.sin(dp / 2), 2.0) + Math.cos(p1) * Math.cos(p2) * Math.pow(Math.sin(dl / 2), 2.0); return 2 * 6371.0088 * Math.asin(Math.min(1.0, Math.sqrt(a))) }
    fun brg(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double { val p1 = Math.toRadians(lat1); val p2 = Math.toRadians(lat2); val dl = Math.toRadians(lon2 - lon1)
        return (Math.toDegrees(Math.atan2(Math.sin(dl) * Math.cos(p2), Math.cos(p1) * Math.sin(p2) - Math.sin(p1) * Math.cos(p2) * Math.cos(dl))) + 360) % 360 }
}

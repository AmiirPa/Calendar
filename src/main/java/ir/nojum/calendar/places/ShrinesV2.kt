// Drop-in for src/main/java/ir/nojum/calendar/places/ (package matches). NJSH v2 reader + WGS-84 geodesic (Vincenty inverse).
// v2 = the v1 record list unchanged (old readShrines() still works and simply ignores the tail) + an 'NJSX' extension block.
package ir.nojum.calendar.places

import java.nio.ByteBuffer
import kotlin.math.*

class ShrineX(val s: Shrine, val kind: Int /*1 major 2 imamzadeh 3 shrine 4 sayyid 5 tomb 6 pir*/, val coordQ: Int,
              val province: String, val county: String, val near: String, val fawiki: String, val note: String) {
    /** 0 = OSM tomb building/area, 1 = OSM node snapped to its building (or v1 OSM point), 2 = OSM node, 3 = Wikidata only, 4 = Wikidata point on a settlement centre */
    val approximate get() = coordQ >= 3
    /** normalised text for search by name / city / county / province (Persian + English + Arabic). */
    val searchKey: String by lazy { shrineNorm(listOf(s.nameFa, s.nameEn, s.nameAr, near, county, province).joinToString(" ")) }
}

private fun ByteBuffer.s16(): String { val n = short.toInt() and 0xFFFF; val b = ByteArray(n); get(b); return String(b, Charsets.UTF_8) }

fun readShrinesV2(bytes: ByteArray): List<ShrineX> {
    val base = readShrines(bytes)
    val b = leBuf(bytes)
    // skip header + records to reach the extension block
    b.position(8)
    repeat(base.size) { b.position(b.position() + 4 + 4 + 4 + 4 + 8 + 2); repeat(4) { b.s16() } }
    if (b.remaining() < 10) return base.map { ShrineX(it, if (it.tier <= 2) 1 else 2, if (it.coordFromOsm) 1 else 3, "", "", "", "", "") }
    val m = ByteArray(4); b.get(m); require(String(m, Charsets.US_ASCII) == "NJSX") { "bad ext magic" }
    b.short; val n = b.int; require(n == base.size)
    val ns = b.int; val st = Array(ns) { b.s16() }
    return base.map {
        val kind = b.get().toInt() and 0xFF; val q = b.get().toInt() and 0xFF
        val pr = st[b.short.toInt() and 0xFFFF]; val co = st[b.short.toInt() and 0xFFFF]; val ne = st[b.short.toInt() and 0xFFFF]; val fw = st[b.short.toInt() and 0xFFFF]
        ShrineX(it, kind, q, pr, co, ne, fw, b.s16())
    }
}

fun shrineNorm(s: String): String {
    var t = s.lowercase().replace('ي', 'ی').replace('ى', 'ی').replace('ك', 'ک').replace('ة', 'ه').replace('ۀ', 'ه')
        .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ؤ', 'و').replace('ئ', 'ی')
    t = t.filterNot { it in "\u200c\u200d\u200e\u200f\u064b\u064c\u064d\u064e\u064f\u0650\u0651\u0652\u0670\u0640" }
    t = java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFKD).filterNot { Character.getType(it) == Character.NON_SPACING_MARK.toInt() }
    return t.replace(Regex("[()\\[\\]{}«»\"'.,،:;!?\\-_/]"), " ").replace(Regex("\\s+"), " ").trim()
}
/** all query words must occur in the key (prefix-free substring match), so «امامزاده <شهر>» or «<شهر>» both find that town's shrine. */
fun List<ShrineX>.search(q: String): List<ShrineX> { val w = shrineNorm(q).split(' ').filter { it.isNotEmpty() }; return if (w.isEmpty()) this else filter { x -> w.all { x.searchKey.contains(it) } } }

object ShrineGeo {
    class Inv(val meters: Double, val azi1: Double, val azi2: Double)
    /** WGS-84 geodesic inverse (Vincenty 1975). Converges for every pair that is not nearly antipodal; otherwise falls back to the sphere. */
    fun inverse(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Inv {
        val a = 6378137.0; val f = 1 / 298.257223563; val b = a * (1 - f)
        val l = Math.toRadians(lon2 - lon1)
        val u1 = atan((1 - f) * tan(Math.toRadians(lat1))); val u2 = atan((1 - f) * tan(Math.toRadians(lat2)))
        val su1 = sin(u1); val cu1 = cos(u1); val su2 = sin(u2); val cu2 = cos(u2)
        var lam = l
        for (i in 0 until 200) {
            val sl = sin(lam); val cl = cos(lam)
            val ss = sqrt((cu2 * sl).pow(2) + (cu1 * su2 - su1 * cu2 * cl).pow(2))
            if (ss == 0.0) return Inv(0.0, 0.0, 0.0)
            val cs = su1 * su2 + cu1 * cu2 * cl; val sig = atan2(ss, cs)
            val sa = cu1 * cu2 * sl / ss; val c2a = 1 - sa * sa
            val c2sm = if (c2a != 0.0) cs - 2 * su1 * su2 / c2a else 0.0
            val c = f / 16 * c2a * (4 + f * (4 - 3 * c2a))
            val lp = lam
            lam = l + (1 - c) * f * sa * (sig + c * ss * (c2sm + c * cs * (-1 + 2 * c2sm * c2sm)))
            if (abs(lam - lp) < 1e-12) {
                val u2s = c2a * (a * a - b * b) / (b * b)
                val aa = 1 + u2s / 16384 * (4096 + u2s * (-768 + u2s * (320 - 175 * u2s)))
                val bb = u2s / 1024 * (256 + u2s * (-128 + u2s * (74 - 47 * u2s)))
                val ds = bb * ss * (c2sm + bb / 4 * (cs * (-1 + 2 * c2sm * c2sm) - bb / 6 * c2sm * (-3 + 4 * ss * ss) * (-3 + 4 * c2sm * c2sm)))
                val s = b * aa * (sig - ds)
                val az1 = Math.toDegrees(atan2(cu2 * sin(lam), cu1 * su2 - su1 * cu2 * cos(lam)))
                val az2 = Math.toDegrees(atan2(cu1 * sin(lam), -su1 * cu2 + cu1 * su2 * cos(lam)))
                return Inv(s, (az1 + 360) % 360, (az2 + 360) % 360)
            }
        }
        val p1 = Math.toRadians(lat1); val p2 = Math.toRadians(lat2); val dl = Math.toRadians(lon2 - lon1)
        val h = sin((p2 - p1) / 2).pow(2) + cos(p1) * cos(p2) * sin(dl / 2).pow(2)
        val az = (Math.toDegrees(atan2(sin(dl) * cos(p2), cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl))) + 360) % 360
        return Inv(2 * 6371008.8 * asin(min(1.0, sqrt(h))), az, Double.NaN)
    }
}

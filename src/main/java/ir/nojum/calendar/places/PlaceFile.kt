package ir.nojum.calendar.places

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min

/**
 * Reader for one NJPL v1 file (assets/places/ir.bin or world.bin; layout documented in tools/places/build_bin.py and
 * api/C.md). The record/string/id/grid sections are read in place from the ByteBuffer (heap or mmap); only the three
 * small search-key blobs are copied to arrays for fast scanning.
 */
class PlaceFile(buffer: ByteBuffer, val tag: String) {
    private val b: ByteBuffer = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
    val count: Int
    private val so = IntArray(13); private val sl = IntArray(13)

    private val kfa: ByteArray; private val kfaS: IntArray
    private val klat: ByteArray; private val klatS: IntArray
    private val ksk: ByteArray; private val kskS: IntArray

    private val gMinLat: Float; private val gMinLon: Float; private val gCell: Float
    private val gRows: Int; private val gCols: Int; private val gStart: Int

    private val admCount: Int
    private val admins: Array<Admin?>
    private val tzNames: Array<String?>
    private val countries: Array<Country?>

    init {
        require(b.get(0) == 'N'.code.toByte() && b.get(1) == 'J'.code.toByte() && b.get(2) == 'P'.code.toByte() &&
            b.get(3) == 'L'.code.toByte()) { "not a NJPL file" }
        require(b.getInt(4) == 1) { "NJPL version" }
        count = b.getInt(8)
        val ns = b.getInt(12)
        for (i in 0 until min(ns, 13)) { so[i] = b.getInt(16 + 8 * i); sl[i] = b.getInt(20 + 8 * i) }
        kfa = bytes(7); kfaS = ints(8); klat = bytes(9); klatS = ints(10); ksk = bytes(11); kskS = ints(12)
        val g = so[5]
        gMinLat = b.getFloat(g); gMinLon = b.getFloat(g + 4); gCell = b.getFloat(g + 8)
        gRows = b.getInt(g + 12); gCols = b.getInt(g + 16); gStart = g + 20
        admCount = sl[2] / 16
        admins = arrayOfNulls(admCount)
        tzNames = arrayOfNulls(sl[4] / 4)
        countries = arrayOfNulls(sl[3] / 12)
    }

    private fun bytes(s: Int): ByteArray { val a = ByteArray(sl[s]); val d = b.duplicate(); d.position(so[s]); d.get(a); return a }
    private fun ints(s: Int): IntArray {
        val n = sl[s] / 4; val a = IntArray(n); val base = so[s]
        for (i in 0 until n) a[i] = b.getInt(base + 4 * i)
        return a
    }

    // ---------------- strings / records ----------------
    internal fun str(off: Int): String {
        if (off == 0) return ""
        val p = so[0] + off
        val len = (b.getShort(p).toInt() and 0xFFFF)
        val a = ByteArray(len); val d = b.duplicate(); d.position(p + 2); d.get(a)
        return String(a, Charsets.UTF_8)
    }
    private fun rp(r: Int) = so[1] + 40 * r
    fun id(r: Int): Long = b.getLong(rp(r))
    fun lat(r: Int): Double = b.getInt(rp(r) + 8) / 1e6
    fun lon(r: Int): Double = b.getInt(rp(r) + 12) / 1e6
    fun pop(r: Int): Int = b.getInt(rp(r) + 24)
    fun adminIdx(r: Int): Int = b.getShort(rp(r) + 30).toInt() and 0xFFFF
    fun kindOrd(r: Int): Int = b.get(rp(r) + 32).toInt()
    fun approx(r: Int): Boolean = (b.get(rp(r) + 33).toInt() and 1) != 0
    fun nameFa(r: Int): String = str(b.getInt(rp(r) + 16))

    fun country(i: Int): Country {
        countries[i]?.let { return it }
        val p = so[3] + 12 * i
        val c = Country(str(b.getInt(p + 8)), str(b.getInt(p)), str(b.getInt(p + 4)))
        countries[i] = c; return c
    }
    fun countryCount() = countries.size
    fun tz(i: Int): String { tzNames[i]?.let { return it }; val s = str(b.getInt(so[4] + 4 * i)); tzNames[i] = s; return s }

    fun admin(i: Int): Admin? {
        if (i < 0 || i >= admCount) return null
        admins[i]?.let { return it }
        val p = so[2] + 16 * i
        val a = Admin(this, i, str(b.getInt(p)), str(b.getInt(p + 4)), b.get(p + 10).toInt(),
            country(b.getShort(p + 12).toInt() and 0xFFFF).code)
        admins[i] = a; return a
    }
    internal fun adminParentIdx(i: Int): Int = b.getShort(so[2] + 16 * i + 8).toInt() and 0xFFFF
    internal fun adminParent(i: Int): Admin? = adminParentIdx(i).let { if (it == 0xFFFF) null else admin(it) }
    fun adminCount() = admCount

    fun place(r: Int): Place {
        val p = rp(r)
        val ai = adminIdx(r)
        val a = if (ai == 0xFFFF) null else admin(ai)
        val prov = if (a == null) null else if (a.level == 2) a.parent else a
        val cnty = if (a != null && a.level == 2) a else null
        val c = country(b.getShort(p + 36).toInt() and 0xFFFF)
        val ele = b.getShort(p + 28).toInt()
        val pop = b.getInt(p + 24)
        return Place(
            id = b.getLong(p), nameFa = str(b.getInt(p + 16)), nameEn = str(b.getInt(p + 20)),
            province = prov?.nameFa ?: "", provinceEn = prov?.nameEn ?: "",
            county = cnty?.nameFa ?: "", countyEn = cnty?.nameEn ?: "",
            country = c.nameFa, countryEn = c.nameEn, countryCode = c.code,
            lat = b.getInt(p + 8) / 1e6, lon = b.getInt(p + 12) / 1e6,
            elevation = if (ele == -32768) null else ele, tz = tz(b.getShort(p + 34).toInt() and 0xFFFF),
            population = if (pop < 0) null else pop, kind = PlaceKind.values()[b.get(p + 32).toInt()],
            approximate = (b.get(p + 33).toInt() and 1) != 0,
            transliterated = (b.get(p + 33).toInt() and 2) != 0,
        )
    }

    // ---------------- id ----------------
    fun recById(id: Long): Int {
        var lo = 0; var hi = count - 1; val base = so[6]
        while (lo <= hi) {
            val m = (lo + hi) ushr 1
            val v = b.getLong(base + 12 * m)
            if (v < id) lo = m + 1 else if (v > id) hi = m - 1 else return b.getInt(base + 12 * m + 8)
        }
        return -1
    }

    // ---------------- search ----------------
    private var scores: FloatArray? = null
    private var touched = IntArray(256); private var nTouched = 0

    /** static importance added to every match */
    fun staticScore(r: Int): Float {
        val k = kindOrd(r)
        val kb = when (k) { 0 -> 450f; 1 -> 320f; 2 -> 220f; 3 -> 130f; 4 -> 0f; 5 -> -20f; else -> -40f }
        val p = pop(r)
        val pb = if (p > 0) (log10(p + 1.0) * 45).toFloat() else if (p == -2) 5f else 0f
        return kb + pb - (if (approx(r)) 25f else 0f)
    }

    private fun recOf(starts: IntArray, pos: Int): Int {
        var lo = 0; var hi = count - 1
        while (lo < hi) { val m = (lo + hi + 1) ushr 1; if (starts[m] <= pos) lo = m else hi = m - 1 }
        return lo
    }

    private fun scan(blob: ByteArray, starts: IntArray, key: ByteArray, wExact: Float, wPrefix: Float, wSub: Float,
                     filter: ((Int) -> Boolean)?) {
        val m = key.size
        if (m == 0) return
        val sc = scores ?: FloatArray(count).also { scores = it }
        val b0 = key[0]
        val end = blob.size - m
        var i = 0
        while (i <= end) {
            if (blob[i] != b0) { i++; continue }
            var j = 1
            while (j < m && blob[i + j] == key[j]) j++
            if (j == m) {
                val r = recOf(starts, i)
                if (filter == null || filter(r)) {
                    val before = blob[i - 1].toInt(); val after = if (i + m < blob.size) blob[i + m].toInt() else 0
                    val ks = before == 0 || before == 1; val ke = after == 0 || after == 1
                    var w = if (ks && ke) wExact else if (ks) wPrefix else wSub
                    if (i == starts[r] + 1) w += 150f // main name
                    if (sc[r] == 0f) {
                        if (nTouched == touched.size) touched = touched.copyOf(touched.size * 2)
                        touched[nTouched++] = r
                    }
                    if (w > sc[r]) sc[r] = w
                }
            }
            i++
        }
    }

    /** Returns (record, score) pairs, best first, at most [limit]. */
    @Synchronized
    fun search(query: String, limit: Int, filter: ((Int) -> Boolean)? = null): List<Pair<Int, Float>> {
        nTouched = 0
        if (PlaceText.hasFa(query)) {
            scan(kfa, kfaS, PlaceText.encodeFa(PlaceText.faKey(query)), 2600f, 2000f, 800f, filter)
        } else {
            val lk = PlaceText.latKey(query)
            scan(klat, klatS, PlaceText.ascii(lk), 2600f, 2000f, 800f, filter)
            val sk = PlaceText.skelLat(query)
            if (sk.length >= 2) scan(ksk, kskS, PlaceText.ascii(sk), 1800f, 1300f, 300f, filter)
            // digits-only queries etc. are covered by latin keys
        }
        val sc = scores ?: return emptyList()
        val res = ArrayList<Pair<Int, Float>>(nTouched)
        for (t in 0 until nTouched) { val r = touched[t]; res.add(r to sc[r] + staticScore(r)); sc[r] = 0f }
        nTouched = 0
        res.sortByDescending { it.second }
        return if (res.size > limit) res.subList(0, limit).toList() else res
    }

    // ---------------- nearest ----------------
    fun inGrid(lat: Double, lon: Double): Boolean =
        lat >= gMinLat && lon >= gMinLon && lat < gMinLat + gRows * gCell && lon < gMinLon + gCols * gCell

    private fun cellStart(c: Int) = b.getInt(gStart + 4 * c)

    /**
     * k nearest records to (lat,lon) within [maxKm] passing [accept]. Grid ring search with a conservative bound.
     */
    fun nearest(lat: Double, lon: Double, k: Int, maxKm: Double, accept: (Int) -> Boolean): List<Pair<Int, Double>> {
        val best = ArrayList<Pair<Int, Double>>()
        val r0 = floor((lat - gMinLat) / gCell).toInt().coerceIn(0, gRows - 1)
        val c0 = floor((lon - gMinLon) / gCell).toInt()
        val maxRing = max(gRows, gCols)
        var ring = 0
        while (ring <= maxRing) {
            // lower bound of the distance to any cell in this ring
            val latEdge = min(89.9, Math.abs(lat) + (ring + 1) * gCell)
            val bound = max(0, ring - 1) * gCell * 111.19 * cos(Math.toRadians(latEdge)).coerceAtLeast(0.0)
            val latBound = max(0, ring - 1) * gCell * 111.19
            if (bound > maxKm && latBound > maxKm) break
            if (best.size >= k && bound > best[k - 1].second) break
            for (dr in -ring..ring) {
                val rr = r0 + dr
                if (rr < 0 || rr >= gRows) continue
                val edge = Math.abs(dr) == ring
                var dc = -ring
                while (dc <= ring) {
                    var cc = c0 + dc
                    if (gCols * gCell >= 359.9f) cc = ((cc % gCols) + gCols) % gCols
                    if (cc in 0 until gCols) {
                        val cell = rr * gCols + cc
                        val s = cellStart(cell); val e = cellStart(cell + 1)
                        for (r in s until e) {
                            val d = Geo.hav(lat, lon, lat(r), lon(r))
                            if (d > maxKm || !accept(r)) continue
                            if (best.any { it.first == r }) continue   // wrapped longitude ring revisits
                            if (best.size < k || d < best[best.size - 1].second) {
                                var pos = best.size
                                while (pos > 0 && best[pos - 1].second > d) pos--
                                best.add(pos, r to d)
                                if (best.size > k) best.removeAt(best.size - 1)
                            }
                        }
                    }
                    dc += if (edge) 1 else 2 * ring.coerceAtLeast(1)
                }
            }
            ring++
        }
        return best
    }
}

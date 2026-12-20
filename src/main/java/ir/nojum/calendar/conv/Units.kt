package ir.nojum.calendar.conv

import ir.nojum.calendar.core.Res

/**
 * Data-driven unit converter. Catalogue: assets/conv/units.json.
 * Each unit maps to the category base unit:
 *   linear:     base = x·f + o
 *   reciprocal: base = r / x            (fuel economy km/L, mpg …)
 *   function:   named non-linear (dB scales) defined in [functions].
 */
class ConvUnit(
    val id: String, val fa: String, val en: String, val symbol: String,
    val factor: Double, val offset: Double, val reciprocal: Double, val fn: String?,
    val traditional: Boolean, val category: String
) {
    fun toBase(x: Double): Double = when {
        fn != null -> UnitCatalog.functions.getValue(fn).first(x)
        reciprocal != 0.0 -> reciprocal / x
        else -> x * factor + offset
    }
    fun fromBase(b: Double): Double = when {
        fn != null -> UnitCatalog.functions.getValue(fn).second(b)
        reciprocal != 0.0 -> reciprocal / b
        else -> (b - offset) / factor
    }
    fun name(persian: Boolean) = if (persian) fa else en
    override fun toString() = "$id($symbol)"
}

class ConvCategory(val id: String, val fa: String, val en: String, val base: String, val icon: String, val note: String?, val units: List<ConvUnit>) {
    private val byId = units.associateBy { it.id }
    fun unit(id: String): ConvUnit = byId[id] ?: throw IllegalArgumentException("Unknown unit '$id' in '${this.id}'")
    fun unitOrNull(id: String) = byId[id]
    fun name(persian: Boolean) = if (persian) fa else en
    /** Convert [value] from unit [from] to unit [to]. */
    fun convert(value: Double, from: String, to: String): Double = unit(to).fromBase(unit(from).toBase(value))
    /** Convert to every unit of the category (for list UIs). */
    fun convertAll(value: Double, from: String): List<Pair<ConvUnit, Double>> { val b = unit(from).toBase(value); return units.map { it to it.fromBase(b) } }
    /** Units whose converted value is "nice" (between 0.1 and 10000) – for suggestions. */
    fun bestUnits(value: Double, from: String, max: Int = 4): List<Pair<ConvUnit, Double>> =
        convertAll(value, from).filter { it.first.fn == null && Math.abs(it.second) in 0.1..9999.99 }.take(max)
}

object UnitCatalog {
    private const val DBREF_SPL = 20e-6
    private const val DBREF_SIL = 1e-12
    /** Non-linear unit functions: name → (toBase, fromBase). */
    val functions: Map<String, Pair<(Double) -> Double, (Double) -> Double>> = mapOf(
        "dbspl" to Pair({ db: Double -> DBREF_SPL * Math.pow(10.0, db / 20) }, { p: Double -> 20 * Math.log10(p / DBREF_SPL) }),
        "dbsil" to Pair({ db: Double -> DBREF_SIL * Math.pow(10.0, db / 10) }, { i: Double -> 10 * Math.log10(i / DBREF_SIL) }),
        "dbm" to Pair({ db: Double -> 1e-3 * Math.pow(10.0, db / 10) }, { w: Double -> 10 * Math.log10(w / 1e-3) }),
        "dbw" to Pair({ db: Double -> Math.pow(10.0, db / 10) }, { w: Double -> 10 * Math.log10(w) }),
        "powratio" to Pair({ r: Double -> 10 * Math.log10(r) }, { db: Double -> Math.pow(10.0, db / 10) }),
        "ampratio" to Pair({ r: Double -> 20 * Math.log10(r) }, { db: Double -> Math.pow(10.0, db / 20) }),
    )

    @Volatile private var cache: List<ConvCategory>? = null

    val categories: List<ConvCategory> get() = cache ?: synchronized(this) { cache ?: load().also { cache = it } }

    fun category(id: String): ConvCategory = categories.firstOrNull { it.id == id } ?: throw IllegalArgumentException("Unknown category '$id'")

    fun convert(category: String, value: Double, from: String, to: String): Double = category(category).convert(value, from, to)

    /** All traditional Iranian units (یکاهای سنتی) across categories. */
    fun traditionalUnits(): List<ConvUnit> = categories.flatMap { c -> c.units.filter { it.traditional } }

    /** Search by Persian/English name or symbol across all categories. */
    fun search(q: String): List<ConvUnit> {
        val t = Fa.normalizeLetters(q.trim()).lowercase()
        if (t.isEmpty()) return emptyList()
        return categories.flatMap { it.units }.filter { it.fa.contains(t) || it.en.lowercase().contains(t) || it.symbol.lowercase() == t || it.id == t }
    }

    val unitCount: Int get() = categories.sumOf { it.units.size }

    private fun load(): List<ConvCategory> {
        val root = Json.node(Res.text("conv/units.json"))
        return root["categories"].list().map { c ->
            val cid = c["id"].str()
            ConvCategory(cid, c["fa"].str(), c["en"].str(), c["base"].str(), c["icon"].str(), c["note"].strOrNull(),
                c["units"].list().map { u ->
                    ConvUnit(u["id"].str(), u["fa"].str(), u["en"].str(), u["sym"].str(),
                        u["f"].dbl(1.0), u["o"].dbl(0.0), u["r"].dbl(0.0), u["fn"].strOrNull(), u["trad"].bool(false), cid)
                })
        }
    }
}

package ir.nojum.calendar.conv

import ir.nojum.calendar.core.Res

/** Shoe / clothing / ring size tables (assets/conv/sizes.json). IR numbering = EU. */
object Sizes {
    data class Column(val id: String, val fa: String, val en: String)
    /** Row cells are numbers (Double) or labels (String). */
    data class Table(val id: String, val fa: String, val en: String, val columns: List<Column>, val rows: List<List<Any>>, val note: String) {
        fun col(id: String): Int = columns.indexOfFirst { it.id == id }.also { require(it >= 0) { "No column '$id' in ${this.id}" } }
        /** Find the row whose [fromCol] cell equals (or is nearest to, for numbers) [value]. */
        fun findRow(fromCol: String, value: Any): List<Any>? {
            val ci = col(fromCol)
            if (value is Number) {
                val v = value.toDouble()
                return rows.filter { it[ci] is Double }.minByOrNull { Math.abs((it[ci] as Double) - v) }
            }
            val s = value.toString().trim().uppercase()
            return rows.firstOrNull { it[ci].toString().uppercase() == s }
                ?: s.toDoubleOrNull()?.let { findRow(fromCol, it) }
        }
        /** Convert [value] in system [from] to system [to]; returns the cell (Double or String) or null. */
        fun convert(value: Any, from: String, to: String): Any? = findRow(from, value)?.get(col(to))
        fun name(persian: Boolean) = if (persian) fa else en
    }

    val tables: List<Table> by lazy {
        val root = Json.node(Res.text("conv/sizes.json"))
        root["tables"].list().map { t ->
            Table(t["id"].str(), t["fa"].str(), t["en"].str(),
                t["cols"].list().map { Column(it["id"].str(), it["fa"].str(), it["en"].str()) },
                t["rows"].list().map { r -> r.list().map { c -> if (c.raw is Number) c.dbl() else c.str() } },
                t["note"].str())
        }
    }
    fun table(id: String) = tables.first { it.id == id }

    /** Pretty cell text: 42.0 → "42", 8.5 → "8.5". */
    fun cellText(c: Any?, persian: Boolean = true): String = when (c) {
        null -> "—"
        is Double -> Fa.format(c, 2, 0, persian, false)
        else -> if (persian) Fa.toPersianDigits(c.toString()) else c.toString()
    }
}

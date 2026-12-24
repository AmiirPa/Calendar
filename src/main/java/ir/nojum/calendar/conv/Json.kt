package ir.nojum.calendar.conv

/**
 * Minimal self-written JSON parser (RFC 8259). Objects -> LinkedHashMap<String, Any?>,
 * arrays -> ArrayList<Any?>, numbers -> Double (or Long when integral and fits), strings, Boolean, null.
 * Wrap results with [JsonNode] for convenient typed access.
 */
object Json {
    class JsonException(msg: String) : RuntimeException(msg)
    const val MAX_DEPTH = 256

    fun parse(text: String): Any? {
        val p = Parser(text)
        p.ws()
        val v = p.value()
        p.ws()
        if (p.i != text.length) throw JsonException("Trailing data at ${p.i}")
        return v
    }

    fun node(text: String): JsonNode = JsonNode(parse(text))

    private class Parser(val s: String) {
        var i = 0
        /** review 5-L2: nesting limit — "[[[[…" no longer overflows the stack (a StackOverflowError escaped the stale-cache fallback). */
        var depth = 0
        fun ws() { while (i < s.length && (s[i] == ' ' || s[i] == '\n' || s[i] == '\r' || s[i] == '\t' || s[i] == '\uFEFF')) i++ }
        fun err(m: String): Nothing = throw JsonException("$m at $i")
        fun value(): Any? {
            if (i >= s.length) err("Unexpected end")
            return when (val c = s[i]) {
                '{' -> { if (++depth > MAX_DEPTH) err("Nesting deeper than $MAX_DEPTH"); try { obj() } finally { depth-- } }
                '[' -> { if (++depth > MAX_DEPTH) err("Nesting deeper than $MAX_DEPTH"); try { arr() } finally { depth-- } }
                '"' -> str()
                't' -> lit("true", true)
                'f' -> lit("false", false)
                'n' -> lit("null", null)
                else -> if (c == '-' || c in '0'..'9') num() else err("Unexpected '$c'")
            }
        }
        fun lit(w: String, v: Any?): Any? { if (!s.startsWith(w, i)) err("Bad literal"); i += w.length; return v }
        fun obj(): Map<String, Any?> {
            val m = LinkedHashMap<String, Any?>()
            i++; ws()
            if (i < s.length && s[i] == '}') { i++; return m }
            while (true) {
                ws(); if (i >= s.length || s[i] != '"') err("Expected key")
                val k = str(); ws()
                if (i >= s.length || s[i] != ':') err("Expected ':'")
                i++; ws()
                m[k] = value(); ws()
                if (i >= s.length) err("Unterminated object")
                when (s[i]) { ',' -> i++; '}' -> { i++; return m }; else -> err("Expected ',' or '}'") }
            }
        }
        fun arr(): List<Any?> {
            val l = ArrayList<Any?>()
            i++; ws()
            if (i < s.length && s[i] == ']') { i++; return l }
            while (true) {
                ws(); l.add(value()); ws()
                if (i >= s.length) err("Unterminated array")
                when (s[i]) { ',' -> i++; ']' -> { i++; return l }; else -> err("Expected ',' or ']'") }
            }
        }
        fun str(): String {
            i++
            val sb = StringBuilder()
            while (true) {
                if (i >= s.length) err("Unterminated string")
                val c = s[i++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (i >= s.length) err("Bad escape")
                        when (val e = s[i++]) {
                            '"' -> sb.append('"'); '\\' -> sb.append('\\'); '/' -> sb.append('/')
                            'b' -> sb.append('\b'); 'f' -> sb.append('\u000C'); 'n' -> sb.append('\n')
                            'r' -> sb.append('\r'); 't' -> sb.append('\t')
                            'u' -> { if (i + 4 > s.length) err("Bad \\u"); sb.append(s.substring(i, i + 4).toInt(16).toChar()); i += 4 }
                            else -> err("Bad escape '$e'")
                        }
                    }
                    else -> sb.append(c)
                }
            }
        }
        fun num(): Any {
            val st = i
            if (s[i] == '-') i++
            while (i < s.length && s[i] in '0'..'9') i++
            var isInt = true
            if (i < s.length && s[i] == '.') { isInt = false; i++; while (i < s.length && s[i] in '0'..'9') i++ }
            if (i < s.length && (s[i] == 'e' || s[i] == 'E')) {
                isInt = false; i++
                if (i < s.length && (s[i] == '+' || s[i] == '-')) i++
                while (i < s.length && s[i] in '0'..'9') i++
            }
            val t = s.substring(st, i)
            if (t == "-" || t.isEmpty()) err("Bad number")
            if (isInt && t.length < 19) return t.toLong()
            return t.toDouble()
        }
    }

    /** Serialize Map/List/primitive back to JSON (used for caches). */
    fun stringify(v: Any?): String = StringBuilder().also { write(it, v) }.toString()
    private fun write(sb: StringBuilder, v: Any?) {
        when (v) {
            null -> sb.append("null")
            is String -> { sb.append('"'); for (c in v) when {
                c == '"' -> sb.append("\\\""); c == '\\' -> sb.append("\\\\"); c == '\n' -> sb.append("\\n")
                c == '\r' -> sb.append("\\r"); c == '\t' -> sb.append("\\t")
                c < ' ' -> sb.append(String.format("\\u%04x", c.code))
                else -> sb.append(c) }; sb.append('"') }
            is Boolean -> sb.append(v)
            is Double -> if (v.isNaN() || v.isInfinite()) sb.append("null") else sb.append(v)
            is Number -> sb.append(v)
            is Map<*, *> -> { sb.append('{'); var f = true; for ((k, x) in v) { if (!f) sb.append(','); f = false; write(sb, k.toString()); sb.append(':'); write(sb, x) }; sb.append('}') }
            is Iterable<*> -> { sb.append('['); var f = true; for (x in v) { if (!f) sb.append(','); f = false; write(sb, x) }; sb.append(']') }
            is DoubleArray -> write(sb, v.toList())
            else -> write(sb, v.toString())
        }
    }
}

/** Null-safe navigator over parsed JSON. */
class JsonNode(val raw: Any?) {
    operator fun get(key: String): JsonNode = JsonNode((raw as? Map<*, *>)?.get(key))
    operator fun get(index: Int): JsonNode = JsonNode((raw as? List<*>)?.getOrNull(index))
    val isNull get() = raw == null
    val isArray get() = raw is List<*>
    val isObject get() = raw is Map<*, *>
    fun has(key: String) = (raw as? Map<*, *>)?.containsKey(key) == true
    fun size(): Int = (raw as? List<*>)?.size ?: (raw as? Map<*, *>)?.size ?: 0
    fun keys(): List<String> = (raw as? Map<*, *>)?.keys?.map { it.toString() } ?: emptyList()
    fun list(): List<JsonNode> = (raw as? List<*>)?.map { JsonNode(it) } ?: emptyList()
    fun str(def: String = ""): String = when (raw) { null -> def; is String -> raw; else -> raw.toString() }
    fun strOrNull(): String? = raw?.let { if (it is String) it else it.toString() }
    fun dbl(def: Double = Double.NaN): Double = when (raw) { is Number -> raw.toDouble(); is String -> raw.replace(",", "").toDoubleOrNull() ?: def; else -> def }
    fun dblOrNull(): Double? = dbl().let { if (it.isNaN()) null else it }
    fun long(def: Long = 0): Long = when (raw) { is Number -> raw.toLong(); is String -> raw.replace(",", "").toDoubleOrNull()?.toLong() ?: def; else -> def }
    fun int(def: Int = 0): Int = long(def.toLong()).toInt()
    fun bool(def: Boolean = false): Boolean = when (raw) { is Boolean -> raw; is Number -> raw.toInt() != 0; is String -> raw == "true" || raw == "1"; else -> def }
    /** Array of numbers (nulls -> NaN). */
    fun doubles(): DoubleArray = (raw as? List<*>)?.let { l -> DoubleArray(l.size) { (l[it] as? Number)?.toDouble() ?: Double.NaN } } ?: DoubleArray(0)
    fun longs(): LongArray = (raw as? List<*>)?.let { l -> LongArray(l.size) { (l[it] as? Number)?.toLong() ?: 0L } } ?: LongArray(0)
    fun strings(): List<String> = (raw as? List<*>)?.map { it?.toString() ?: "" } ?: emptyList()
    override fun toString() = Json.stringify(raw)
}

package ir.nojum.calendar.conv

import ir.nojum.calendar.core.Res

/** Currency metadata (Persian names) from assets/conv/currencies.json. */
object Currencies {
    data class Info(val code: String, val fa: String, val en: String, val symbol: String)
    val all: List<Info> by lazy { Json.node(Res.text("conv/currencies.json"))["currencies"].list().map { Info(it["code"].str(), it["fa"].str(), it["en"].str(), it["sym"].str()) } }
    private val byCode by lazy { all.associateBy { it.code } }
    fun info(code: String): Info = byCode[code.uppercase()] ?: Info(code.uppercase(), code.uppercase(), code.uppercase(), code.uppercase())
}

/**
 * Official/international exchange rates from open.er-api.com (ExchangeRate-API free tier, no key, updates daily).
 * Attribution required by its terms: "Rates By Exchange Rate API" (https://www.exchangerate-api.com).
 * Note: the IRR here is the official (CBI-like) rate, NOT the Tehran free market – use [IranMarket] for that.
 */
class CurrencyService(
    private val http: HttpClient = UrlConnectionHttp(),
    private val cache: TextCache? = null,
    private val maxAgeMs: Long = 6 * 3600_000L,
    private val now: () -> Long = System::currentTimeMillis
) {
    data class Rates(val base: String, val updatedUnix: Long, val nextUpdateUnix: Long, val rates: Map<String, Double>, val provider: String) {
        /** Convert [amount] of [from] into [to]. */
        fun convert(amount: Double, from: String, to: String): Double {
            val f = rate(from); val t = rate(to)
            return amount / f * t
        }
        fun rate(code: String): Double = if (code.equals(base, true)) 1.0 else rates[code.uppercase()] ?: throw IllegalArgumentException("No rate for $code")
        fun codes(): List<String> = (rates.keys + base).toSortedSet().toList()
    }

    fun parse(json: String): Rates {
        val n = Json.node(json)
        require(n["result"].str() == "success") { "API error: ${n["error-type"].str()}" }
        val r = n["rates"]; val m = LinkedHashMap<String, Double>()
        for (k in r.keys()) m[k] = r[k].dbl()
        return Rates(n["base_code"].str(), n["time_last_update_unix"].long(), n["time_next_update_unix"].long(), m, n["provider"].str("https://www.exchangerate-api.com"))
    }

    fun latest(base: String = "USD", forceRefresh: Boolean = false): Fetched<Rates> =
        cachedFetch(http, cache, "fx_${base.uppercase()}", "https://open.er-api.com/v6/latest/${base.uppercase()}", maxAgeMs, forceRefresh, now, ::parse)
}

/**
 * Iranian free-market rates, gold & coin prices from tgju.org's public JSON feed (https://call1.tgju.org/ajax.json).
 * No key needed. This is the feed tgju.org's own pages poll; it is unofficial/undocumented and may change.
 * All prices in IRR (rial). Per-item timestamps (ts, Tehran time) let the UI flag stale quotes.
 */
class IranMarket(
    private val http: HttpClient = UrlConnectionHttp(),
    private val cache: TextCache? = null,
    private val maxAgeMs: Long = 30 * 60_000L,
    private val now: () -> Long = System::currentTimeMillis
) {
    data class ItemDef(val key: String, val code: String, val fa: String, val en: String, val per: Int, val kind: String)
    data class Quote(val def: ItemDef, val price: Double, val high: Double, val low: Double, val change: Double, val changePercent: Double,
                     val direction: String, val timeText: String, val timestamp: String) {
        /** Price of ONE unit (JPY is quoted per 100). For kind "global" the value is USD. */
        val unitPrice get() = price / def.per
        val toman get() = unitPrice / 10.0
        /** review 5-H4 / 5-L8: the quote's own time (tgju «ts», Tehran local "yyyy-MM-dd HH:mm:ss") in epoch ms, or null. */
        val timestampMs: Long? get() = try {
            java.time.LocalDateTime.parse(timestamp.trim().replace(' ', 'T')).atZone(java.time.ZoneId.of("Asia/Tehran")).toInstant().toEpochMilli()
        } catch (_: Exception) { null }
    }
    data class Snapshot(val quotes: Map<String, Quote>) {
        fun byCode(code: String): Quote? = quotes.values.firstOrNull { it.def.code == code }
        /** review 5-H4: time of the dollar quote, i.e. when the source last updated the market (tgju keeps serving old quotes when
         *  its own feed stalls, so the fetch time alone does not prove the prices are current). */
        val marketTimeMs: Long? get() = byCode("USD")?.timestampMs
        fun currencies() = quotes.values.filter { it.def.kind == "currency" }
        fun coins() = quotes.values.filter { it.def.kind == "coin" }
        fun gold() = quotes.values.filter { it.def.kind == "gold" || it.def.kind == "global" }
        /** Free-market conversion between IRR and any listed currency (e.g. 100 USD → IRR). */
        fun convert(amount: Double, from: String, to: String): Double {
            fun rialPer(c: String) = if (c == "IRR") 1.0 else if (c == "IRT") 10.0 else byCode(c)?.unitPrice ?: throw IllegalArgumentException("No market rate for $c")
            return amount * rialPer(from) / rialPer(to)
        }
    }
    companion object {
        const val URL = "https://call1.tgju.org/ajax.json"
        val defs: List<ItemDef> by lazy {
            Json.node(Res.text("conv/market.json"))["items"].list().map { ItemDef(it["key"].str(), it["code"].str(), it["fa"].str(), it["en"].str(), it["per"].int(1), it["kind"].str()) }
        }
    }
    fun parse(json: String): Snapshot {
        // review 5-L8: a WAF / CDN challenge or captive-portal page arrives as HTML with HTTP 200
        if (json.trimStart().startsWith("<")) throw IllegalStateException("منبع tgju مسدود است یا شبکه نیاز به ورود دارد (پاسخ HTML به جای JSON)")
        val cur = Json.node(json)["current"]
        require(cur.isObject) { "Unexpected tgju payload" }
        val out = LinkedHashMap<String, Quote>()
        for (d in defs) {
            val q = cur[d.key]; if (q.isNull) continue
            val p = q["p"].dbl(); if (p.isNaN()) continue
            out[d.key] = Quote(d, p, q["h"].dbl(), q["l"].dbl(), q["d"].dbl(0.0), q["dp"].dbl(0.0), q["dt"].str(), q["t"].str(), q["ts"].str())
        }
        require(out.containsKey("price_dollar_rl")) { "USD quote missing" }
        return Snapshot(out)
    }
    /** Keep only the items we use (feed is ~190 KB). */
    fun shrink(json: String): String {
        val cur = Json.node(json)["current"].raw as? Map<*, *> ?: return json
        val keep = LinkedHashMap<String, Any?>(); for (d in defs) if (cur.containsKey(d.key)) keep[d.key] = cur[d.key]
        return Json.stringify(mapOf("current" to keep))
    }
    fun latest(forceRefresh: Boolean = false): Fetched<Snapshot> = cachedFetch(http, cache, "tgju", URL, maxAgeMs, forceRefresh, now, ::parse, ::shrink)
}

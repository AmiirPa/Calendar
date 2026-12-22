package convtest.gldata

import ir.nojum.calendar.conv.*
import ir.nojum.calendar.ikh.Abjad
import ir.nojum.calendar.ikh.Natal
import java.io.File
import java.math.BigDecimal

/** Regression tests for the gldata fix pass on v13.1.1 (review section 5): 5-M1 5-M2 5-M6 5-M7 5-M8 5-L1 5-L2 5-L6 5-L8 5-L9
 *  5-L10 5-L11, 5-H4 quote time. Run: test/conv/gldata_fix.sh (needs the built core/astro/ikh/conv jars and -Dnj.assets). */
var fail = 0; var pass = 0
fun ok(n: String, c: Boolean, d: String = "") { if (c) pass++ else { fail++; println("FAIL $n $d") } }

fun main() {
    // ---- 5-M2 FileCache: concurrent same-key writers never make the entry vanish for a reader
    val dir = File(System.getProperty("java.io.tmpdir"), "nj_gl_cache_" + System.nanoTime()); val fc = FileCache(dir)
    fc.write("k", "{\"v\":0}")
    val stopF = java.util.concurrent.atomic.AtomicBoolean(false); var misses = 0; var reads = 0
    val ws = (0 until 2).map { w -> Thread { var i = 0; while (!stopF.get()) { fc.write("k", "{\"v\":${w * 100000 + i++}}") } } }
    ws.forEach { it.start() }
    val t0 = System.currentTimeMillis()
    while (System.currentTimeMillis() - t0 < 1500) { reads++; val r = fc.read("k"); if (r == null || !r.second.startsWith("{")) misses++ }
    stopF.set(true); ws.forEach { it.join() }
    ok("M2 no missing reads", misses == 0, "$misses of $reads")
    ok("M2 no tmp left", dir.listFiles()!!.none { it.name.endsWith(".tmp") }, dir.list()!!.joinToString())

    // ---- 5-M2 a failing cache write keeps the fetched data
    val badCache = object : TextCache { override fun read(key: String): Pair<Long, String>? = null
        override fun write(key: String, text: String, nowMs: Long) { throw java.io.IOException("disk full") } }
    val f1 = OpenMeteo({ _ -> WX_OK }, badCache).forecast(35.7, 51.4)
    ok("M2 write failure not fatal", !f1.stale && f1.data.current != null)

    // ---- 5-M7 future cache time is not fresh
    val now = System.currentTimeMillis()
    val mc = object : TextCache { override fun read(key: String): Pair<Long, String>? = (now + 86_400_000L) to WX_OK
        override fun write(key: String, text: String, nowMs: Long) {} }
    var calls = 0
    OpenMeteo({ _ -> calls++; WX_OK }, mc, 30 * 60_000L).forecast(35.7, 51.4)
    ok("M7 future mtime refetches", calls == 1)

    // ---- 5-M6 missing weather_code → −1 «نامشخص», never «آسمان صاف»
    val r = OpenMeteo({ _ -> WX_MISSING }, null).forecast(35.7, 51.4).data.current!!
    ok("M6 code -1", r.weatherCode == -1, "${r.weatherCode}"); ok("M6 unknown text", r.info.fa == "نامشخص", r.info.fa)

    // ---- 5-L2 JSON depth
    val deep = try { Json.parse("[".repeat(100000)); "parsed" } catch (e: Json.JsonException) { "json" } catch (e: StackOverflowError) { "SOE" }
    ok("L2 depth limit", deep == "json", deep)
    ok("L2 normal nesting", (Json.parse("[".repeat(200) + "]".repeat(200)) as List<*>).size == 1)

    // ---- 5-L1
    ok("L1 bmi h=0", Calculators.bmi(70.0, 0.0).classFa == "نامعتبر"); ok("L1 bmi NaN", Calculators.bmi(Double.NaN, 170.0).classFa == "نامعتبر")
    ok("L1 bmi normal", Calculators.bmi(70.0, 175.0).classFa == "طبیعی"); ok("L1 moon NaN", WeatherText.moonPhaseName(Double.NaN) == "نامشخص")

    // ---- 5-L6
    val dl = java.util.Locale.getDefault(); java.util.Locale.setDefault(java.util.Locale("fa", "IR"))
    val off = TimeZones.offsetString(12600, false); java.util.Locale.setDefault(dl)
    ok("L6 latin offset", off == "UTC+3:30", off)

    // ---- 5-L9
    fun pn(s: String) = Fa.parseNumber(s)
    ok("L9 1,5 rejected", pn("1,5") == null, "${pn("1,5")}"); ok("L9 1,234", pn("1,234")?.compareTo(BigDecimal(1234)) == 0)
    ok("L9 ۱٬۲۳۴٫۵", pn("۱٬۲۳۴٫۵")?.compareTo(BigDecimal("1234.5")) == 0, "${pn("۱٬۲۳۴٫۵")}"); ok("L9 1,050,000", pn("1,050,000")?.compareTo(BigDecimal(1050000)) == 0)
    ok("L9 ۳٫۵", pn("۳٫۵")?.compareTo(BigDecimal("3.5")) == 0); ok("L9 12345", pn("12345")?.compareTo(BigDecimal(12345)) == 0)

    // ---- 5-L10
    ok("L10 I̅ rejected", NumberSystems.fromRoman("I\u0305") == null); ok("L10 M", NumberSystems.fromRoman("M") == 1000)
    ok("L10 4000", NumberSystems.fromRoman(NumberSystems.toRoman(4000)) == 4000); ok("L10 123456", NumberSystems.fromRoman(NumberSystems.toRoman(123456)) == 123456)

    // ---- 5-M8 one Abjad table
    for (w in listOf("خانۀ", "سماء", "ٱلله", "علی", "محمد", "باغ", "غتج", "فاطمه", "مسئله", "مؤمن", "ھلال")) {
        val a = NumberSystems.fromAbjad(w, false); val b = Abjad.kabir(w).toLong()
        ok("M8 $w", a == b, "conv $a ikh $b")
    }
    ok("M8 خانۀ = 656", Abjad.kabir("خانۀ") == 656); ok("M8 ٱلله = 66", Abjad.kabir("ٱلله") == 66, "${Abjad.kabir("ٱلله")}")

    // ---- 5-L11
    val mp = Natal.dignity(ir.nojum.calendar.ikh.Body.MERCURY, 11) ?: ""
    ok("L11 Mercury Pisces", mp.contains("وبال") && mp.contains("هبوط"), mp)
    val mv = Natal.dignity(ir.nojum.calendar.ikh.Body.MERCURY, 5) ?: ""
    ok("L11 Mercury Virgo", mv.contains("خانه") && mv.contains("شرف"), mv)

    // ---- 5-H4 quote time
    val snap = IranMarket({ _ -> TGJU }).latest(true).data
    val t = snap.marketTimeMs; val exp = java.time.ZonedDateTime.of(2026, 12, 22, 13, 39, 27, 0, java.time.ZoneId.of("Asia/Tehran")).toInstant().toEpochMilli()
    ok("H4 market time", t == exp, "$t vs $exp")
    val html = try { IranMarket({ _ -> "<html>blocked</html>" }).latest(true); "ok" } catch (e: java.io.IOException) { e.message ?: "" }
    ok("L8 html message", html.contains("مسدود"), html)

    // ---- 5-M1 deadline + body cap against a local server
    val srv = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0)
    srv.createContext("/trickle") { ex -> ex.sendResponseHeaders(200, 0); val o = ex.responseBody
        try { repeat(100) { o.write(' '.code); o.flush(); Thread.sleep(300) } } catch (_: Exception) {}; try { o.close() } catch (_: Exception) {} }
    srv.createContext("/big") { ex -> ex.sendResponseHeaders(200, 0); val o = ex.responseBody; val b = ByteArray(64 shl 10) { 'a'.code.toByte() }
        try { repeat(64) { o.write(b) } } catch (_: Exception) {}; try { o.close() } catch (_: Exception) {} }
    srv.createContext("/403") { ex -> val b = "<html>cf</html>".toByteArray(); ex.sendResponseHeaders(403, b.size.toLong()); ex.responseBody.use { it.write(b) } }
    srv.executor = java.util.concurrent.Executors.newCachedThreadPool(); srv.start()
    val base = "http://127.0.0.1:${srv.address.port}"
    val h = UrlConnectionHttp(timeoutMs = 2000, retries = 0, deadlineMs = 3000L, maxBytes = 1 shl 20)
    val s0 = System.currentTimeMillis(); val e1 = try { h.get("$base/trickle"); "none" } catch (e: java.io.IOException) { e.toString() }
    val took = System.currentTimeMillis() - s0
    ok("M1 deadline", took < 6000 && e1 != "none", "$took ms $e1")
    val e2 = try { h.get("$base/big"); "none" } catch (e: java.io.IOException) { e.message ?: "" }
    ok("M1 body cap", e2.contains("larger"), e2)
    val e3 = try { h.get("$base/403"); "none" } catch (e: HttpStatusException) { e.message ?: "" }
    ok("L8 403 blocked", e3.contains("blocked"), e3)
    srv.stop(0); (srv.executor as java.util.concurrent.ExecutorService).shutdownNow()

    println("gldata fixes: $pass ok, $fail fail"); println(if (fail == 0) "GLDATA FIX TEST: PASS" else "GLDATA FIX TEST: FAIL"); System.exit(if (fail == 0) 0 else 1)
}

const val WX_OK = """{"latitude":35.7,"longitude":51.4,"elevation":1200,"timezone":"Asia/Tehran","utc_offset_seconds":12600,
"current":{"time":1766400000,"temperature_2m":12.5,"weather_code":3,"is_day":1},"hourly":{"time":[]},"daily":{"time":[]}}"""
const val WX_MISSING = """{"latitude":35.7,"longitude":51.4,"elevation":1200,"timezone":"Asia/Tehran","utc_offset_seconds":12600,
"current":{"time":1766400000,"temperature_2m":null,"weather_code":null,"is_day":1},"hourly":{"time":[]},"daily":{"time":[]}}"""
const val TGJU = """{"current":{"price_dollar_rl":{"p":"2,895,400","h":"2,910,000","l":"2,889,000","d":"5,500","dp":0.19,"dt":"low","t":"۱۳:۳۹:۲۷","ts":"2026-12-22 13:39:27"}}}"""

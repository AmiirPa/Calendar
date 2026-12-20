package ir.nojum.calendar.conv.test

import ir.nojum.calendar.conv.*
import java.io.File
import java.time.Instant

/** Live network test: open.er-api.com, tgju.org feed, Open-Meteo forecast + air quality + geocoding. */
/** Sandbox note: this test machine only reaches some hosts (api.open-meteo.com) through $HTTPS_PROXY; on a phone no proxy is used. */
fun envProxyHttp(): HttpClient {
    val p = System.getenv("HTTPS_PROXY") ?: return UrlConnectionHttp()
    val u = java.net.URI(p)
    System.setProperty("jdk.http.auth.tunneling.disabledSchemes", "")
    val ui = u.rawUserInfo
    if (ui != null) {
        val user = java.net.URLDecoder.decode(ui.substringBefore(':'), "UTF-8"); val pass = java.net.URLDecoder.decode(ui.substringAfter(':', ""), "UTF-8")
        java.net.Authenticator.setDefault(object : java.net.Authenticator() {
            override fun getPasswordAuthentication() = java.net.PasswordAuthentication(user, pass.toCharArray())
        })
    }
    return UrlConnectionHttp(proxy = java.net.Proxy(java.net.Proxy.Type.HTTP, java.net.InetSocketAddress(u.host, u.port)))
}

fun main() {
    val http = if (System.getenv("NO_PROXY_TEST") != null) UrlConnectionHttp() else envProxyHttp()
    val dir = File(System.getProperty("java.io.tmpdir"), "nojum-conv-cache").also { it.mkdirs() }
    val cache = FileCache(dir)
    var fail = 0
    fun step(name: String, b: () -> Unit) = try { b(); println("OK   $name") } catch (e: Exception) { fail++; println("FAIL $name: $e") }

    step("open.er-api USD") {
        val r = CurrencyService(http, cache).latest(forceRefresh = true)
        val x = r.data
        println("   base=${x.base} updated=${Instant.ofEpochSecond(x.updatedUnix)} codes=${x.rates.size} EUR=${x.rate("EUR")} IRR(official)=${x.rate("IRR")}")
        println("   100 USD = ${Fa.format(x.convert(100.0, "USD", "EUR"), 2)} یورو ; 1 GBP = ${Fa.format(x.convert(1.0, "GBP", "JPY"), 2)} JPY")
        require(x.rates.size > 100 && x.rate("EUR") in 0.5..1.5)
        val again = CurrencyService(http, cache).latest(); require(again.fromCache) { "expected cache hit" }
    }
    step("tgju free market") {
        val r = IranMarket(http, cache).latest(forceRefresh = true).data
        for (q in r.currencies().take(6) + r.coins() + r.gold())
            println("   ${q.def.fa}: ${Fa.format(q.unitPrice, 2)} ${if (q.def.kind == "global") "دلار" else "ریال"}  (${q.timestamp})")
        val usd = r.byCode("USD")!!.unitPrice
        require(usd > 100_000) { "USD rial looks wrong: $usd" }
        val m = r.byCode("MESGHAL")!!.unitPrice; val g18 = r.byCode("GOLD18")!!.unitPrice
        println("   check mesghal/4.3318 = ${Fa.format(Calculators.gram18FromMesghal(m), 0)} vs gram18 ${Fa.format(g18, 0)}")
        val coin = r.byCode("COIN_EMAMI")!!.unitPrice
        println("   حباب سکه امامی: ${Fa.format(Calculators.coinBubblePercent(coin, Calculators.coins[0], g18), 1)}٪")
        println("   cached file size: ${File(dir, "tgju.json").length()} bytes")
    }
    step("Open-Meteo forecast Tehran") {
        val om = OpenMeteo(http, cache)
        val w = om.forecast(35.6892, 51.3890, forceRefresh = true).data
        val c = w.current!!
        println("   tz=${w.timezone} elev=${w.elevation} now=${Instant.ofEpochSecond(c.time).atZone(w.zone)} T=${c.temperature}°C feels=${c.apparent} RH=${c.humidity}% ${c.info.fa} icon=${c.icon}")
        println("   wind ${c.windSpeed} km/h از ${WeatherText.windDirection(c.windDirection)} (بوفورت ${WeatherText.beaufort(c.windSpeed).first}) UV=${c.uvIndex} ${WeatherText.uvCategory(c.uvIndex)} P=${c.pressureMsl} hPa")
        println("   hourly=${w.hourly.size} daily=${w.daily.size}")
        for (d in w.daily.take(3)) println("   ${d.date} ${d.info.fa} ${d.tMin}..${d.tMax} طلوع=${Instant.ofEpochSecond(d.sunrise).atZone(w.zone).toLocalTime()} غروب=${Instant.ofEpochSecond(d.sunset).atZone(w.zone).toLocalTime()} UVmax=${d.uvMax}")
        require(w.hourly.size == 48 && w.daily.size == 16 && w.timezone == "Asia/Tehran")
        require(w.daily.all { it.sunrise > 0 && it.sunset > it.sunrise })
    }
    step("Open-Meteo air quality Tehran") {
        val a = OpenMeteo(http, cache).airQuality(35.6892, 51.3890, forceRefresh = true).data
        println("   US AQI=${a.usAqi} (${a.usCategory.first}) EU AQI=${a.europeanAqi} PM2.5=${a.pm25} PM10=${a.pm10} O3=${a.o3} dust=${a.dust} UV=${a.uvIndex} hourly=${a.hourly.size}")
        require(!a.usAqi.isNaN() && a.hourly.isNotEmpty())
    }
    step("Open-Meteo geocoding «اصفهان»") {
        val p = OpenMeteo(http).searchPlace("اصفهان", count = 3)
        p.forEach { println("   ${it.name} / ${it.admin1} / ${it.country} ${it.latitude},${it.longitude} ${it.timezone}") }
        require(p.isNotEmpty() && p[0].timezone == "Asia/Tehran")
    }
    println(if (fail == 0) "LIVE ALL OK" else "LIVE FAILURES: $fail")
}

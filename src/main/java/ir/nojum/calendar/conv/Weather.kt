package ir.nojum.calendar.conv

import ir.nojum.calendar.core.Res
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** WMO weather-code → Persian/English description + icon key (assets/conv/wmo.json). */
object WeatherCodes {
    data class Info(val code: Int, val fa: String, val en: String, val icon: String) {
        /** Icon key with day/night variant for sky-condition codes: clear_day / clear_night … */
        fun iconKey(isDay: Boolean): String = if (icon in setOf("clear", "mostly_clear", "partly_cloudy")) icon + if (isDay) "_day" else "_night" else icon
    }
    private val map: Map<Int, Info> by lazy {
        Json.node(Res.text("conv/wmo.json"))["codes"].list().associate { it["code"].int() to Info(it["code"].int(), it["fa"].str(), it["en"].str(), it["icon"].str()) }
    }
    val all: Collection<Info> get() = map.values
    fun of(code: Int): Info = map[code] ?: Info(code, "نامشخص", "Unknown", "unknown")
}

/** Weather helper texts in Persian. */
object WeatherText {
    private val dirs16 = arrayOf("شمال", "شمال‌شمال‌شرقی", "شمال‌شرقی", "شرق‌شمال‌شرقی", "شرق", "شرق‌جنوب‌شرقی", "جنوب‌شرقی", "جنوب‌جنوب‌شرقی",
        "جنوب", "جنوب‌جنوب‌غربی", "جنوب‌غربی", "غرب‌جنوب‌غربی", "غرب", "غرب‌شمال‌غربی", "شمال‌غربی", "شمال‌شمال‌غربی")
    private val dirs16En = arrayOf("N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW")
    /** Direction the wind blows FROM. */
    /** v12.4 (review logic-M3): a missing value (NaN / infinite) is «نامشخص», never «شمال» / «هاریکن» / «خطرناک». */
    const val UNKNOWN_FA = "نامشخص"
    private fun bad(x: Double) = x.isNaN() || x.isInfinite()
    fun windDirection(deg: Double, persian: Boolean = true): String {
        if (bad(deg)) return if (persian) UNKNOWN_FA else "Unknown"
        val i = (((deg % 360 + 360) % 360) / 22.5 + 0.5).toInt() % 16
        return if (persian) dirs16[i] else dirs16En[i]
    }
    /** Beaufort number (0..12) and Persian label from wind speed in km/h. */
    fun beaufort(kmh: Double): Pair<Int, String> {
        val lim = doubleArrayOf(1.0, 6.0, 12.0, 20.0, 29.0, 39.0, 50.0, 62.0, 75.0, 89.0, 103.0, 118.0)
        val names = arrayOf("آرام", "نسیم بسیار ملایم", "نسیم ملایم", "نسیم آرام", "نسیم متوسط", "نسیم تازه", "باد قوی",
            "باد نزدیک به تند", "تندباد", "تندباد شدید", "توفان", "توفان شدید", "هاریکن")
        if (bad(kmh) || kmh < 0) return -1 to UNKNOWN_FA
        val b = lim.indexOfFirst { kmh < it }.let { if (it < 0) 12 else it }
        return b to names[b]
    }
    /** WHO UV index category. */
    fun uvCategory(uv: Double, persian: Boolean = true): String = when {
        bad(uv) || uv < 0 -> if (persian) UNKNOWN_FA else "Unknown"
        uv < 3 -> if (persian) "کم" else "Low"
        uv < 6 -> if (persian) "متوسط" else "Moderate"
        uv < 8 -> if (persian) "زیاد" else "High"
        uv < 11 -> if (persian) "خیلی زیاد" else "Very high"
        else -> if (persian) "شدید (خطرناک)" else "Extreme"
    }
    /** US EPA AQI category (as used by Tehran AQCC). Returns (fa, en, colorHex). */
    fun usAqiCategory(aqi: Double): Triple<String, String, String> = when {
        bad(aqi) || aqi < 0 -> Triple(UNKNOWN_FA, "Unknown", "#9E9E9E")
        aqi <= 50 -> Triple("پاک", "Good", "#00E400")
        aqi <= 100 -> Triple("قابل قبول", "Moderate", "#FFFF00")
        aqi <= 150 -> Triple("ناسالم برای گروه‌های حساس", "Unhealthy for sensitive groups", "#FF7E00")
        aqi <= 200 -> Triple("ناسالم", "Unhealthy", "#FF0000")
        aqi <= 300 -> Triple("بسیار ناسالم", "Very unhealthy", "#8F3F97")
        else -> Triple("خطرناک", "Hazardous", "#7E0023")
    }
    fun europeanAqiCategory(aqi: Double): Pair<String, String> = when {
        bad(aqi) || aqi < 0 -> UNKNOWN_FA to "Unknown"
        aqi <= 20 -> "خوب" to "Good"; aqi <= 40 -> "منصفانه" to "Fair"; aqi <= 60 -> "متوسط" to "Moderate"
        aqi <= 80 -> "ضعیف" to "Poor"; aqi <= 100 -> "بسیار ضعیف" to "Very poor"; else -> "به‌شدت ضعیف" to "Extremely poor"
    }
    /** Moon phase 0..1 (Open-Meteo daily moon_phase) → Persian name. */
    fun moonPhaseName(p: Double): String {
        if (!p.isFinite()) return "نامشخص"   // review 5-L1: NaN was «ماه نو»
        val names = arrayOf("ماه نو", "هلال افزاینده", "تربیع اول", "احدب افزاینده", "ماه کامل (بدر)", "احدب کاهنده", "تربیع دوم", "هلال کاهنده")
        return names[((((p % 1) + 1) % 1) * 8 + 0.5).toInt() % 8]
    }
}

/**
 * Open-Meteo client (no API key; free for non-commercial use, attribution "Weather data by Open-Meteo.com", CC BY 4.0).
 * All times are epoch seconds UTC (timeformat=unixtime); format with [WeatherReport.zone].
 */
class OpenMeteo(
    private val http: HttpClient = UrlConnectionHttp(),
    private val cache: TextCache? = null,
    private val maxAgeMs: Long = 30 * 60_000L,
    private val now: () -> Long = System::currentTimeMillis
) {
    data class Current(val time: Long, val temperature: Double, val apparent: Double, val humidity: Double, val isDay: Boolean,
                       val precipitation: Double, val rain: Double, val snowfall: Double, val weatherCode: Int, val cloudCover: Double,
                       val pressureMsl: Double, val surfacePressure: Double, val windSpeed: Double, val windDirection: Double, val windGusts: Double,
                       val uvIndex: Double, val dewPoint: Double, val visibility: Double) {
        val info get() = WeatherCodes.of(weatherCode)
        val icon get() = info.iconKey(isDay)
    }
    data class Hour(val time: Long, val temperature: Double, val apparent: Double, val humidity: Double, val dewPoint: Double,
                    val precipProbability: Double, val precipitation: Double, val weatherCode: Int, val cloudCover: Double,
                    val visibility: Double, val windSpeed: Double, val windDirection: Double, val windGusts: Double, val uvIndex: Double,
                    val isDay: Boolean, val pressureMsl: Double) {
        val info get() = WeatherCodes.of(weatherCode)
        val icon get() = info.iconKey(isDay)
    }
    data class Day(val date: LocalDate, val weatherCode: Int, val tMax: Double, val tMin: Double, val appMax: Double, val appMin: Double,
                   val sunrise: Long, val sunset: Long, val daylightSec: Double, val sunshineSec: Double, val uvMax: Double,
                   val precipSum: Double, val rainSum: Double, val snowSum: Double, val precipHours: Double, val precipProbMax: Double,
                   val windMax: Double, val gustMax: Double, val windDirDominant: Double) {
        val info get() = WeatherCodes.of(weatherCode)
    }
    data class WeatherReport(val latitude: Double, val longitude: Double, val elevation: Double, val timezone: String, val utcOffsetSec: Int,
                             val current: Current?, val hourly: List<Hour>, val daily: List<Day>) {
        val zone: ZoneId get() = try { ZoneId.of(timezone) } catch (e: Exception) { ZoneId.of("UTC") }
    }
    data class AirHour(val time: Long, val usAqi: Double, val euAqi: Double, val pm10: Double, val pm25: Double, val uvIndex: Double)
    data class AirQuality(val time: Long, val usAqi: Double, val europeanAqi: Double, val pm10: Double, val pm25: Double, val co: Double,
                          val no2: Double, val so2: Double, val o3: Double, val dust: Double, val uvIndex: Double, val uvIndexClearSky: Double,
                          val hourly: List<AirHour>) {
        val usCategory get() = WeatherText.usAqiCategory(usAqi)
    }
    data class Place(val name: String, val country: String, val admin1: String, val latitude: Double, val longitude: Double,
                     val elevation: Double, val timezone: String, val population: Long)

    companion object {
        const val FORECAST = "https://api.open-meteo.com/v1/forecast"
        const val AIR = "https://air-quality-api.open-meteo.com/v1/air-quality"
        const val GEO = "https://geocoding-api.open-meteo.com/v1/search"
        private const val CUR = "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,rain,snowfall,weather_code," +
            "cloud_cover,pressure_msl,surface_pressure,wind_speed_10m,wind_direction_10m,wind_gusts_10m,uv_index,dew_point_2m,visibility"
        private const val HOURLY = "temperature_2m,apparent_temperature,relative_humidity_2m,dew_point_2m,precipitation_probability,precipitation," +
            "weather_code,cloud_cover,visibility,wind_speed_10m,wind_direction_10m,wind_gusts_10m,uv_index,is_day,pressure_msl"
        private const val DAILY = "weather_code,temperature_2m_max,temperature_2m_min,apparent_temperature_max,apparent_temperature_min," +
            "sunrise,sunset,daylight_duration,sunshine_duration,uv_index_max,precipitation_sum,rain_sum,snowfall_sum,precipitation_hours," +
            "precipitation_probability_max,wind_speed_10m_max,wind_gusts_10m_max,wind_direction_10m_dominant"

        fun forecastUrl(lat: Double, lon: Double, timezone: String = "auto", hours: Int = 48, days: Int = 16): String =
            "$FORECAST?latitude=${"%.4f".format(java.util.Locale.US, lat)}&longitude=${"%.4f".format(java.util.Locale.US, lon)}" +
            "&current=$CUR&hourly=$HOURLY&daily=$DAILY&forecast_hours=$hours&forecast_days=$days&timezone=${enc(timezone)}&timeformat=unixtime"
        fun airUrl(lat: Double, lon: Double, timezone: String = "auto", hours: Int = 48): String =
            "$AIR?latitude=${"%.4f".format(java.util.Locale.US, lat)}&longitude=${"%.4f".format(java.util.Locale.US, lon)}" +
            "&current=us_aqi,european_aqi,pm10,pm2_5,carbon_monoxide,nitrogen_dioxide,sulphur_dioxide,ozone,dust,uv_index,uv_index_clear_sky" +
            "&hourly=us_aqi,european_aqi,pm10,pm2_5,uv_index&forecast_hours=$hours&timezone=${enc(timezone)}&timeformat=unixtime"
    }

    fun parseForecast(json: String): WeatherReport {
        val n = Json.node(json)
        if (n["error"].bool()) throw IllegalStateException("Open-Meteo: " + n["reason"].str())
        val c = n["current"]
        val cur = if (c.isNull) null else Current(c["time"].long(), c["temperature_2m"].dbl(), c["apparent_temperature"].dbl(), c["relative_humidity_2m"].dbl(),
            c["is_day"].int(1) == 1, c["precipitation"].dbl(), c["rain"].dbl(), c["snowfall"].dbl(), c["weather_code"].int(-1), c["cloud_cover"].dbl(),
            c["pressure_msl"].dbl(), c["surface_pressure"].dbl(), c["wind_speed_10m"].dbl(), c["wind_direction_10m"].dbl(), c["wind_gusts_10m"].dbl(),
            c["uv_index"].dbl(), c["dew_point_2m"].dbl(), c["visibility"].dbl())
        val h = n["hourly"]; val ht = h["time"].longs()
        fun hd(k: String) = h[k].doubles().let { if (it.size == ht.size) it else DoubleArray(ht.size) { Double.NaN } }
        val t = hd("temperature_2m"); val ap = hd("apparent_temperature"); val rh = hd("relative_humidity_2m"); val dp = hd("dew_point_2m")
        val pp = hd("precipitation_probability"); val pr = hd("precipitation"); val wc = hd("weather_code"); val cc = hd("cloud_cover")
        val vis = hd("visibility"); val ws = hd("wind_speed_10m"); val wd = hd("wind_direction_10m"); val wg = hd("wind_gusts_10m")
        val uv = hd("uv_index"); val day = hd("is_day"); val pm = hd("pressure_msl")
        val hours = ht.indices.map { i -> Hour(ht[i], t[i], ap[i], rh[i], dp[i], pp[i], pr[i], if (wc[i].isNaN()) -1 else wc[i].toInt(), cc[i], vis[i], ws[i], wd[i], wg[i], uv[i], day[i] == 1.0, pm[i]) }
        val d = n["daily"]; val dt = d["time"].longs()
        fun dd(k: String) = d[k].doubles().let { if (it.size == dt.size) it else DoubleArray(dt.size) { Double.NaN } }
        val zone = try { ZoneId.of(n["timezone"].str("UTC")) } catch (e: Exception) { ZoneId.of("UTC") }
        val offset = n["utc_offset_seconds"].int()
        val dwc = dd("weather_code"); val tx = dd("temperature_2m_max"); val tn = dd("temperature_2m_min"); val ax = dd("apparent_temperature_max"); val an = dd("apparent_temperature_min")
        val sr = d["sunrise"].longs(); val ss = d["sunset"].longs(); val dl = dd("daylight_duration"); val sh = dd("sunshine_duration"); val uvm = dd("uv_index_max")
        val ps = dd("precipitation_sum"); val rs = dd("rain_sum"); val sn = dd("snowfall_sum"); val ph = dd("precipitation_hours"); val ppm = dd("precipitation_probability_max")
        val wx = dd("wind_speed_10m_max"); val gx = dd("wind_gusts_10m_max"); val wdd = dd("wind_direction_10m_dominant")
        val days = dt.indices.map { i ->
            // daily time is local midnight expressed in unix seconds; add the offset to get the local date
            val date = Instant.ofEpochSecond(dt[i] + offset).atZone(ZoneId.of("UTC")).toLocalDate()
            Day(date, if (dwc[i].isNaN()) -1 else dwc[i].toInt(), tx[i], tn[i], ax[i], an[i], sr.getOrElse(i) { 0 }, ss.getOrElse(i) { 0 }, dl[i], sh[i], uvm[i],
                ps[i], rs[i], sn[i], ph[i], ppm[i], wx[i], gx[i], wdd[i])
        }
        return WeatherReport(n["latitude"].dbl(), n["longitude"].dbl(), n["elevation"].dbl(), zone.id, offset, cur, hours, days)
    }

    fun parseAir(json: String): AirQuality {
        val n = Json.node(json)
        if (n["error"].bool()) throw IllegalStateException("Open-Meteo AQ: " + n["reason"].str())
        val c = n["current"]; val h = n["hourly"]; val ht = h["time"].longs()
        fun hd(k: String) = h[k].doubles().let { if (it.size == ht.size) it else DoubleArray(ht.size) { Double.NaN } }
        val us = hd("us_aqi"); val eu = hd("european_aqi"); val p10 = hd("pm10"); val p25 = hd("pm2_5"); val uv = hd("uv_index")
        return AirQuality(c["time"].long(), c["us_aqi"].dbl(), c["european_aqi"].dbl(), c["pm10"].dbl(), c["pm2_5"].dbl(), c["carbon_monoxide"].dbl(),
            c["nitrogen_dioxide"].dbl(), c["sulphur_dioxide"].dbl(), c["ozone"].dbl(), c["dust"].dbl(), c["uv_index"].dbl(), c["uv_index_clear_sky"].dbl(),
            ht.indices.map { AirHour(ht[it], us[it], eu[it], p10[it], p25[it], uv[it]) })
    }

    fun parsePlaces(json: String): List<Place> = Json.node(json)["results"].list().map {
        Place(it["name"].str(), it["country"].str(), it["admin1"].str(), it["latitude"].dbl(), it["longitude"].dbl(), it["elevation"].dbl(0.0), it["timezone"].str(), it["population"].long(0))
    }

    private fun key(prefix: String, lat: Double, lon: Double) = "${prefix}_${"%.2f".format(java.util.Locale.US, lat)}_${"%.2f".format(java.util.Locale.US, lon)}"

    /** Current + 48 h hourly + 16-day daily (incl. sunrise/sunset, UV). */
    fun forecast(lat: Double, lon: Double, timezone: String = "auto", forceRefresh: Boolean = false): Fetched<WeatherReport> =
        cachedFetch(http, cache, key("wx", lat, lon), forecastUrl(lat, lon, timezone), maxAgeMs, forceRefresh, now, ::parseForecast)

    /** Air quality: US & European AQI, PM10, PM2.5, gases, dust, UV. */
    fun airQuality(lat: Double, lon: Double, timezone: String = "auto", forceRefresh: Boolean = false): Fetched<AirQuality> =
        cachedFetch(http, cache, key("aq", lat, lon), airUrl(lat, lon, timezone), maxAgeMs, forceRefresh, now, ::parseAir)

    /** Place search (Persian names supported with language=fa). Not cached. */
    fun searchPlace(name: String, language: String = "fa", count: Int = 10): List<Place> =
        parsePlaces(http.get("$GEO?name=${enc(name)}&count=$count&language=$language&format=json"))
}

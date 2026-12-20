package ir.nojum.calendar.test.feat

import ir.nojum.calendar.conv.HttpClient
import kotlin.math.*

/** Synthetic Open-Meteo / tgju / er-api payloads for offline previews (sandbox is rate-limited). */
object FakeNet : HttpClient {
    override fun get(url: String): String = when {
        url.contains("air-quality") -> air()
        url.contains("open-meteo") -> forecast()
        url.contains("tgju") -> market()
        url.contains("er-api") -> """{"result":"success","base_code":"USD","time_last_update_unix":${System.currentTimeMillis() / 1000},"time_next_update_unix":0,"rates":{"USD":1,"EUR":0.92,"GBP":0.79,"AED":3.6725,"TRY":34.1,"IRR":42100,"JPY":151.2,"CNY":7.24,"RUB":92.5,"CAD":1.37,"AUD":1.53,"CHF":0.88,"INR":83.4,"IQD":1310,"AFN":71}}"""
        else -> throw java.io.IOException("fake offline")
    }
    private fun arr(n: Int, f: (Int) -> Any) = (0 until n).joinToString(",", "[", "]") { f(it).toString() }
    private fun forecast(): String {
        val now = System.currentTimeMillis() / 1000 / 3600 * 3600; val off = 12600
        val day0 = (now + off) / 86400 * 86400 - off
        val codes = intArrayOf(0, 1, 2, 3, 61, 80, 2, 0, 1, 3, 95, 71, 2, 1, 0, 45)
        fun temp(t: Long) = 12 + 7 * sin(((t + off) % 86400) / 86400.0 * 2 * PI - PI / 2 - 0.6)
        return """{"latitude":35.7,"longitude":51.4,"elevation":1199,"utc_offset_seconds":$off,"timezone":"Asia/Tehran",
 "current":{"time":$now,"temperature_2m":${"%.1f".format(temp(now))},"relative_humidity_2m":38,"apparent_temperature":${"%.1f".format(temp(now) - 2)},"is_day":${if (((now + off) % 86400) / 3600 in 7..16) 1 else 0},"precipitation":0,"rain":0,"snowfall":0,"weather_code":2,"cloud_cover":35,"pressure_msl":1019.4,"surface_pressure":881,"wind_speed_10m":9.4,"wind_direction_10m":250,"wind_gusts_10m":21,"uv_index":2.1,"dew_point_2m":-1.2,"visibility":24000},
 "hourly":{"time":${arr(48) { now + it * 3600 }},"temperature_2m":${arr(48) { "%.1f".format(temp(now + it * 3600L)) }},"apparent_temperature":${arr(48) { "%.1f".format(temp(now + it * 3600L) - 2) }},"relative_humidity_2m":${arr(48) { 30 + it % 20 }},"dew_point_2m":${arr(48) { 0 }},"precipitation_probability":${arr(48) { if (it in 20..30) 40 else 0 }},"precipitation":${arr(48) { 0 }},"weather_code":${arr(48) { if (it in 20..30) 61 else codes[(it / 6) % 4] }},"cloud_cover":${arr(48) { 40 }},"visibility":${arr(48) { 24000 }},"wind_speed_10m":${arr(48) { 8 }},"wind_direction_10m":${arr(48) { 240 }},"wind_gusts_10m":${arr(48) { 18 }},"uv_index":${arr(48) { 1 }},"is_day":${arr(48) { if (((now + it * 3600 + off) % 86400) / 3600 in 7..16) 1 else 0 }},"pressure_msl":${arr(48) { 1019 }}},
 "daily":{"time":${arr(16) { day0 + it * 86400L }},"weather_code":${arr(16) { codes[it] }},"temperature_2m_max":${arr(16) { 17 + (it * 7) % 5 }},"temperature_2m_min":${arr(16) { 5 + (it * 3) % 4 }},"apparent_temperature_max":${arr(16) { 15 }},"apparent_temperature_min":${arr(16) { 2 }},"sunrise":${arr(16) { day0 + it * 86400L + 23900 }},"sunset":${arr(16) { day0 + it * 86400L + 61000 }},"daylight_duration":${arr(16) { 37000 }},"sunshine_duration":${arr(16) { 30000 }},"uv_index_max":${arr(16) { 3 }},"precipitation_sum":${arr(16) { 0 }},"rain_sum":${arr(16) { 0 }},"snowfall_sum":${arr(16) { 0 }},"precipitation_hours":${arr(16) { 0 }},"precipitation_probability_max":${arr(16) { if (codes[it] > 50) 60 else 0 }},"wind_speed_10m_max":${arr(16) { 15 }},"wind_gusts_10m_max":${arr(16) { 30 }},"wind_direction_10m_dominant":${arr(16) { 230 }}}}"""
    }
    private fun air(): String { val now = System.currentTimeMillis() / 1000 / 3600 * 3600
        return """{"current":{"time":$now,"us_aqi":128,"european_aqi":62,"pm10":61.2,"pm2_5":38.4,"carbon_monoxide":612,"nitrogen_dioxide":48,"sulphur_dioxide":21,"ozone":34,"dust":9,"uv_index":2.1,"uv_index_clear_sky":2.4},
 "hourly":{"time":${arr(48) { now + it * 3600 }},"us_aqi":${arr(48) { 120 + it % 10 }},"european_aqi":${arr(48) { 60 }},"pm10":${arr(48) { 60 }},"pm2_5":${arr(48) { 38 }},"uv_index":${arr(48) { 1 }}}}""" }
    private fun market(): String {
        val defs = ir.nojum.calendar.conv.IranMarket.defs
        val base = mapOf("USD" to 1_068_000.0, "EUR" to 1_215_000.0, "GBP" to 1_389_000.0, "AED" to 290_800.0, "TRY" to 31_200.0)
        return """{"current":{""" + defs.mapIndexed { i, d ->
            val p = base[d.code] ?: when (d.kind) { "coin" -> 1_120_000_000.0 / (1 + i % 4); "gold" -> 110_500_000.0; "global" -> 2650.0; else -> 150_000.0 * (1 + i % 7) } * d.per
            "\"${d.key}\":{\"p\":\"${"%,.0f".format(java.util.Locale.US, p)}\",\"h\":\"0\",\"l\":\"0\",\"d\":\"${"%,.0f".format(java.util.Locale.US, p * .004)}\",\"dp\":${if (i % 3 == 0) -0.4 else 0.8},\"dt\":\"${if (i % 3 == 0) "low" else "high"}\",\"t\":\"۱۲:۳۰:۰۰\",\"ts\":\"2026-11-14 12:30:00\"}"
        }.joinToString(",") + "}}"
    }
}

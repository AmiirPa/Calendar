package ir.nojum.calendar.conv

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Minimal HTTP abstraction (pure JVM, works on Android). Replaceable for tests. */
fun interface HttpClient {
    @Throws(IOException::class)
    fun get(url: String): String
}

class HttpStatusException(val code: Int, msg: String) : IOException(msg)

/** HttpURLConnection client; retries transient I/O failures (timeouts, resets) [retries] times, never HTTP 4xx. */
class UrlConnectionHttp(private val timeoutMs: Int = 15000, private val retries: Int = 2,
                        private val userAgent: String = "Nojum/1.0 (Android)", private val proxy: java.net.Proxy? = null) : HttpClient {
    override fun get(url: String): String {
        var last: IOException? = null
        for (attempt in 0..retries) {
            try { return once(url) } catch (e: HttpStatusException) { if (e.code in 400..499) throw e; last = e } catch (e: IOException) { last = e }
            if (attempt < retries) Thread.sleep(500L * (attempt + 1))
        }
        throw last!!
    }
    private fun once(url: String): String {
        val c = (if (proxy != null) URL(url).openConnection(proxy) else URL(url).openConnection()) as HttpURLConnection
        try {
            c.connectTimeout = timeoutMs; c.readTimeout = timeoutMs
            c.setRequestProperty("User-Agent", userAgent)
            c.setRequestProperty("Accept", "application/json")
            c.instanceFollowRedirects = true
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val body = stream?.use { String(it.readBytes(), Charsets.UTF_8) } ?: ""
            if (code !in 200..299) throw HttpStatusException(code, "HTTP $code for $url: ${body.take(200)}")
            return body
        } finally { c.disconnect() }
    }
}

/** Key/value text cache with timestamps. */
interface TextCache {
    fun read(key: String): Pair<Long, String>?   // (savedAtMillis, text)
    fun write(key: String, text: String, nowMs: Long = System.currentTimeMillis())
}

/** File-backed cache; on Android pass context.cacheDir (or filesDir) as [dir]. */
class FileCache(private val dir: File) : TextCache {
    init { dir.mkdirs() }
    private fun f(key: String) = File(dir, key.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".json")
    override fun read(key: String): Pair<Long, String>? {
        val file = f(key); if (!file.exists()) return null
        return try { file.lastModified() to file.readText(Charsets.UTF_8) } catch (e: IOException) { null }
    }
    override fun write(key: String, text: String, nowMs: Long) {
        val file = f(key); val tmp = File(dir, file.name + ".tmp")
        tmp.writeText(text, Charsets.UTF_8); file.delete(); tmp.renameTo(file); file.setLastModified(nowMs)
    }
}

class MemoryCache : TextCache {
    private val m = HashMap<String, Pair<Long, String>>()
    override fun read(key: String) = synchronized(m) { m[key] }
    override fun write(key: String, text: String, nowMs: Long) { synchronized(m) { m[key] = nowMs to text } }
}

/** Result wrapper telling the UI whether data is fresh, from cache, or stale due to an error. */
data class Fetched<T>(val data: T, val fetchedAtMs: Long, val fromCache: Boolean, val stale: Boolean, val error: String? = null)

/** fetch-with-cache policy shared by currency/market/weather clients. */
internal fun <T> cachedFetch(http: HttpClient, cache: TextCache?, key: String, url: String, maxAgeMs: Long, forceRefresh: Boolean,
                             now: () -> Long, parse: (String) -> T, shrink: ((String) -> String)? = null): Fetched<T> {
    val cached = cache?.read(key)
    if (!forceRefresh && cached != null && now() - cached.first < maxAgeMs) {
        try { return Fetched(parse(cached.second), cached.first, true, false) } catch (_: Exception) { }
    }
    return try {
        val body = http.get(url)
        val data = parse(body)            // validate before caching
        cache?.write(key, shrink?.invoke(body) ?: body, now())
        Fetched(data, now(), false, false)
    } catch (e: Exception) {
        if (cached != null) try { return Fetched(parse(cached.second), cached.first, true, true, e.message ?: e.toString()) } catch (_: Exception) { }
        throw IOException("Fetch failed and no cache for $key: ${e.message}", e)
    }
}

internal fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

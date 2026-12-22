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

class HttpStatusException(val code: Int, msg: String, val retryAfterMs: Long = 0L) : IOException(msg)

/** HttpURLConnection client; retries transient I/O failures (timeouts, resets) and 5xx [retries] times, never HTTP 4xx.
 *  review 5-M1: every attempt has a hard overall deadline ([deadlineMs], a watchdog disconnects a trickling connection) and the body
 *  is read through a bounded loop ([maxBytes], default 2 MB); 503 honours a short Retry-After. 403/HTML answers (a WAF / CDN
 *  challenge page instead of JSON) raise [HttpStatusException] with a «source blocked» message (review 5-L8); a 200 HTML page is rejected by the JSON
 *  parsers (this client also serves RSS/XML). */
class UrlConnectionHttp(private val timeoutMs: Int = 15000, private val retries: Int = 2,
                        private val userAgent: String = "Nojum/1.0 (Android)", private val proxy: java.net.Proxy? = null,
                        private val deadlineMs: Long = 20_000L, private val maxBytes: Int = 2 shl 20) : HttpClient {
    companion object {
        private val watchdog = java.util.concurrent.Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "nj-http-deadline").apply { isDaemon = true } }
    }
    override fun get(url: String): String {
        var last: IOException? = null
        for (attempt in 0..retries) {
            var wait = 500L * (attempt + 1)
            try { return once(url) }
            catch (e: HttpStatusException) { if (e.code in 400..499) throw e; last = e; if (e.retryAfterMs > 0) wait = e.retryAfterMs }
            catch (e: IOException) { last = e }
            if (attempt < retries) Thread.sleep(wait)
        }
        throw last!!
    }
    private fun once(url: String): String {
        val c = (if (proxy != null) URL(url).openConnection(proxy) else URL(url).openConnection()) as HttpURLConnection
        val timedOut = java.util.concurrent.atomic.AtomicBoolean(false)
        val dog = watchdog.schedule({ timedOut.set(true); try { c.disconnect() } catch (_: Throwable) {} }, deadlineMs, java.util.concurrent.TimeUnit.MILLISECONDS)
        try {
            c.connectTimeout = timeoutMs; c.readTimeout = timeoutMs
            c.setRequestProperty("User-Agent", userAgent)
            c.setRequestProperty("Accept", "application/json")
            c.instanceFollowRedirects = true
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val body = stream?.use { readBounded(it, if (code in 200..299) maxBytes else 16 shl 10, timedOut) } ?: ""
            if (code !in 200..299) {
                val ra = if (code == 503 || code == 429) (c.getHeaderField("Retry-After")?.trim()?.toLongOrNull() ?: 0L).coerceIn(0L, 5L) * 1000L else 0L
                val html = body.trimStart().startsWith("<")
                val msg = if (code == 403 || code == 451 || (html && code in 400..499)) "HTTP $code: source blocked (منبع دسترسی را مسدود کرده است)" else "HTTP $code: ${body.take(200)}"
                throw HttpStatusException(code, msg, ra)
            }
            return body
        } catch (e: IOException) {
            if (timedOut.get()) throw java.net.SocketTimeoutException("deadline ${deadlineMs / 1000} s exceeded")
            throw e
        } finally { dog.cancel(false); c.disconnect() }
    }
    private fun readBounded(input: java.io.InputStream, cap: Int, timedOut: java.util.concurrent.atomic.AtomicBoolean): String {
        val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(16 shl 10)
        // the deadline is also checked between reads: not every HttpURLConnection aborts a read in progress on disconnect()
        while (true) { if (timedOut.get()) throw java.net.SocketTimeoutException("deadline ${deadlineMs / 1000} s exceeded"); val n = input.read(buf); if (n < 0) break; if (out.size() + n > cap) throw IOException("response larger than ${cap shr 10} KB"); out.write(buf, 0, n) }
        return String(out.toByteArray(), Charsets.UTF_8)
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
    /** review 5-M2: unique temp file per writer + atomic replace (no delete-then-rename window in which readers see no entry; two
     *  writers of one key never share a temp file). The temp file gets the timestamp first; a rename keeps it. */
    override fun write(key: String, text: String, nowMs: Long) {
        val file = f(key); val tmp = File.createTempFile(file.name, ".tmp", dir)
        try {
            tmp.writeText(text, Charsets.UTF_8); tmp.setLastModified(nowMs)
            try { java.nio.file.Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE, java.nio.file.StandardCopyOption.REPLACE_EXISTING) }
            catch (_: java.nio.file.AtomicMoveNotSupportedException) { java.nio.file.Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING) }
        } finally { if (tmp.exists()) tmp.delete() }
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
    // review 5-M7: a negative age (file time in the future: the clock was wrong when it was saved) is NOT fresh
    if (!forceRefresh && cached != null && (now() - cached.first) in 0 until maxAgeMs) {
        try { return Fetched(parse(cached.second), cached.first, true, false) } catch (_: Exception) { } catch (_: StackOverflowError) { }
    }
    val data: T
    val body: String
    try {
        body = http.get(url)
        data = parse(body)            // validate before caching
    } catch (e: Throwable) {
        if (e !is Exception && e !is StackOverflowError) throw e
        if (cached != null) try { return Fetched(parse(cached.second), cached.first, true, true, e.message ?: e.toString()) } catch (_: Exception) { } catch (_: StackOverflowError) { }
        throw IOException("Fetch failed and no cache for $key: ${e.message}", e)
    }
    // review 5-M2: a failing cache write (disk full, I/O) never throws away a successfully fetched and parsed response
    try { cache?.write(key, shrink?.invoke(body) ?: body, now()) } catch (_: Exception) { }
    return Fetched(data, now(), false, false)
}

internal fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

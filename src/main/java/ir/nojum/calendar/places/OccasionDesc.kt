package ir.nojum.calendar.places

import java.util.zip.Inflater

/**
 * Occasion descriptions («توضیحات» sheet) from assets v12db/occasions_desc.sqlite (built by tools12/occasion_desc, see
 * HANDOFF_OCCASION_DESC.md). Text is verbatim from fa.wikipedia (CC BY-SA 4.0) and fa.wikishia (republication with attribution);
 * the UI MUST show [Article.attribution] and a link to [Article.url] under every text it shows.
 *
 * Lazy: [forEvent]/[forShia] return only metadata + the lead (one small inflate each); [body] inflates the full article on demand.
 * Thread-safe; call off the main thread (SQLite + inflate of up to ~190k chars for the longest article).
 */
object OccasionDesc {
    const val DB = "occasions_desc.sqlite"

    enum class Role { OCCASION, SUBJECT, DAY }          // about the day itself / the person-topic behind it / WikiShia "day of the Hijri month" page
    enum class Site { WIKIPEDIA, WIKISHIA }

    class Article(
        val id: Long, val site: Site, val title: String, val url: String, val revid: Long, val retrieved: String,
        val historyUrl: String, val role: Role, val leadChars: Int, val bodyChars: Int, val sections: Int,
        val attribution: String, val licenseName: String, val licenseUrl: String,
    ) { val siteNameFa get() = if (site == Site.WIKIPEDIA) "ویکی‌پدیا" else "ویکی‌شیعه" }

    /** One block of an article: [level] 0 = paragraph / list item, 1 = section heading, 2+ = sub-headings. */
    class Block(val level: Int, val text: String)

    class Entry(val oid: String, val title: String, val status: String, val articles: List<Article>) {
        /** false when no article exists on either wiki ([status] = missing / day_only): show «توضیحی در منابع یافت نشد» */
        val hasDescription get() = status == "ok"
        val primary get() = articles.firstOrNull { it.role != Role.DAY } ?: articles.firstOrNull()
    }

    fun available() = Sql12.has(DB)

    /** Occasion by assets/cal/events.json id (EventDef.id). */
    fun forEvent(eventId: Int): Entry? = entry("SELECT oid,title,status FROM occasion WHERE event_id=?", eventId.toString())

    /** Occasion from assets/cal/shia_occ.tsv (WS rows): month, day, exact title as in the TSV. */
    fun forShia(month: Int, day: Int, title: String): Entry? =
        entry("SELECT oid,title,status FROM occasion WHERE src='shia_occ.tsv' AND month=? AND day=? AND title=?", month.toString(), day.toString(), title)

    /** Occasion tap fallback: an occasion row without an event id (or one the id table lacks) is matched on its exact title. */
    fun forTitle(title: String): Entry? = entry("SELECT oid,title,status FROM occasion WHERE title=? ORDER BY (status='ok') DESC LIMIT 1", title.trim())

    fun forOid(oid: String): Entry? = entry("SELECT oid,title,status FROM occasion WHERE oid=?", oid)

    private fun entry(sql: String, vararg a: String): Entry? {
        val r = Sql12.q(DB, sql, *a).firstOrNull() ?: return null
        val oid = r[0].toString()
        val arts = Sql12.q(DB, """SELECT a.id, s.code, a.title, a.url, a.revid, a.retrieved, a.history_url, oa.role, a.lead_chars, a.body_chars,
              a.n_sections, s.attribution_template, s.license, s.license_url
            FROM occasion_article oa JOIN article a ON a.id=oa.article JOIN source s ON s.id=a.source WHERE oa.oid=? ORDER BY oa.ord""", oid).map { c ->
            val site = if (c[1] == "wp") Site.WIKIPEDIA else Site.WIKISHIA
            val title = c[2].toString(); val url = c[3].toString(); val rev = (c[4] as Number).toLong(); val hist = c[6].toString()
            Article((c[0] as Number).toLong(), site, title, url, rev, c[5].toString(), hist,
                when (c[7]) { "occasion" -> Role.OCCASION; "day" -> Role.DAY; else -> Role.SUBJECT },
                (c[8] as Number).toInt(), (c[9] as Number).toInt(), (c[10] as Number).toInt(),
                c[11].toString().replace("{title}", title).replace("{url}", url).replace("{revid}", rev.toString()).replace("{history_url}", hist),
                c[12].toString(), c[13].toString())
        }
        return Entry(oid, r[1].toString(), r[2].toString(), arts)
    }

    @Volatile private var dict: ByteArray? = null
    private fun dict(): ByteArray = dict ?: (Sql12.q(DB, "SELECT data FROM dict WHERE id=1").first()[0] as ByteArray).also { dict = it }

    // v13.1.7 size: bodies stored as LZMA chunks (tools/size/occdesc_lzma.py): body = "NJLZ" + chunk id, offset, length (int32 LE).
    // The last few decoded chunks (~1 MB of text each) are kept, so the lead + full text of one sheet decode a chunk once.
    private val chunks = object : LinkedHashMap<Int, ByteArray>(4, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<Int, ByteArray>?) = size > 3 }
    private fun chunk(id: Int): ByteArray {
        synchronized(chunks) { chunks[id]?.let { return it } }
        val raw = ir.nojum.calendar.core.Lzma.decode(Sql12.q(DB, "SELECT data FROM lzchunk WHERE id=?", id.toString()).first()[0] as ByteArray)
        synchronized(chunks) { chunks[id] = raw }; return raw
    }

    /** Full cleaned text of an article (decoded on demand; cache it in the sheet if you re-render). */
    fun text(articleId: Long): String {
        val blob = Sql12.q(DB, "SELECT body, body_chars FROM article WHERE id=?", articleId.toString()).firstOrNull() ?: return ""
        val b = blob[0] as ByteArray
        if (b.size == 16 && b[0] == 'N'.code.toByte() && b[1] == 'J'.code.toByte() && b[2] == 'L'.code.toByte() && b[3] == 'Z'.code.toByte()) {
            val bb = java.nio.ByteBuffer.wrap(b, 4, 12).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            val id = bb.int; val off = bb.int; val n = bb.int
            return String(chunk(id), off, n, Charsets.UTF_8)
        }
        val inf = Inflater(true)
        try {
            inf.setDictionary(dict())
            inf.setInput(blob[0] as ByteArray)
            val out = java.io.ByteArrayOutputStream(((blob[1] as Number).toInt() * 2).coerceAtLeast(64))
            val buf = ByteArray(16384)
            while (!inf.finished()) {
                val n = inf.inflate(buf)
                if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break
                out.write(buf, 0, n)
            }
            return out.toString("UTF-8")
        } finally { inf.end() }
    }

    /** The lead (summary) = text before the first heading. */
    fun lead(a: Article): String = text(a.id).let { it.substring(0, minOf(a.leadChars, it.length)) }

    /** Article split into headings and paragraphs (heading lines are U+0001 + level digit + text). */
    fun blocks(articleId: Long): List<Block> = text(articleId).split('\n').map { l ->
        if (l.length > 2 && l[0] == '\u0001') Block(l[1] - '0', l.substring(2)) else Block(0, l)
    }
}

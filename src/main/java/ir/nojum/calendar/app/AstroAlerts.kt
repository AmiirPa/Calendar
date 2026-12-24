package ir.nojum.calendar.app

import ir.nojum.calendar.astro.EvCat
import ir.nojum.calendar.astro.Events121
import ir.nojum.calendar.astro.Lunar
import ir.nojum.calendar.astro.Observer
import ir.nojum.calendar.gfx.ui.Fa
import ir.nojum.calendar.gfx.ui.Settings

/**
 * review 1-H1: the «اعلان‌های نجومی» switches of Settings › تنظیمات نجوم علمی (astro.n.<key>, lead astro.n.lead minutes) now
 * really notify. Events come from the same engine as the events calendar (astro.Events121, computed for this place), the
 * next 30 days, cached once per place and day. Alerts.scheduleAll plans ONE informational (non-exact, Doze-batched) entry for the
 * earliest enabled event; it is re-planned after it fires.
 */
object AstroAlerts {
    class E(val key: String, val ms: Long, val title: String, val detail: String)
    /** Settings key → event-id prefixes of Events121 (ph phase, ap apsis, nd node, mc/pc conjunctions, se season, mt meteor, es/el eclipse, me elongation). */
    private val PREFIX = linkedMapOf("phase" to listOf("ph"), "apsis" to listOf("ap"), "node" to listOf("nd"), "conj" to listOf("mc", "pc"),
        "season" to listOf("se"), "meteor" to listOf("mt"), "eclipse" to listOf("es", "el"), "elong" to listOf("me"))
    val KEYS = listOf("phase", "apsis", "node", "mansion", "conj", "season", "meteor", "eclipse", "sun", "elong", "rare")
    fun def(k: String) = k == "phase" || k == "eclipse" || k == "rare"
    fun on(s: Settings, k: String) = s.kv.bool("astro.n.$k", def(k))
    fun anyOn(s: Settings) = KEYS.any { on(s, it) }
    fun leadMs(s: Settings) = s.kv.int("astro.n.lead", 10).coerceIn(0, 1440) * 60_000L

    @Volatile private var cacheKey = ""; @Volatile private var cache: List<E> = emptyList()

    /** Enabled events in (now, now + 30 d], earliest first. */
    fun upcoming(s: Settings, now: Long): List<E> {
        val on = KEYS.filter { on(s, it) }.toSet(); if (on.isEmpty()) return emptyList()
        val key = "${s.lat}|${s.lon}|${now / 86_400_000L}|${on.sorted()}|${s.kv.bool("trad.show", true)}"
        if (key != cacheKey) { cache = compute(s, now, on); cacheKey = key }
        return cache.filter { it.ms > now }
    }

    private fun compute(s: Settings, now: Long, on: Set<String>): List<E> {
        val out = ArrayList<E>(); val from = now - 3_600_000L; val to = now + 30L * 86_400_000L
        val cats = HashSet<EvCat>()
        if (on.any { it in setOf("phase", "apsis", "node") }) cats += EvCat.LUNAR
        if ("season" in on) cats += EvCat.SOLAR
        if ("conj" in on || "elong" in on) cats += EvCat.PLANET
        if ("eclipse" in on) cats += EvCat.ECLIPSE
        if ("meteor" in on) cats += EvCat.METEOR
        if ("rare" in on) cats += EvCat.values().filter { it != EvCat.TRADITIONAL && it != EvCat.OBSERVING }
        // v13.1.5: the event generator works for an observer (visibility, local times) → it waits until a city is chosen
        if (cats.isNotEmpty() && s.hasPlace) try {
            for (e in Events121.generate(from, to, Observer(s.lat.toDouble(), s.lon.toDouble()), cats)) {
                val k = PREFIX.entries.firstOrNull { (_, ps) -> ps.any { e.id.startsWith(it) } }?.key
                val want = (k != null && k in on) || ("rare" in on && e.importance >= 3)
                if (want) out += E(k ?: "rare", e.peakMs, e.title, e.detail)
            }
        } catch (t: Throwable) { android.util.Log.w(NjApp.TAG, "astro alerts", t) }
        // traditional: Moon entering a mansion (only while traditional content is shown)
        if ("mansion" in on && s.kv.bool("trad.show", true)) try {
            for ((t, m) in Lunar.mansionIngresses(from, to)) out += E("mansion", t, "ورود ماه به منزل ${m.fa}", "تفسیر سنتی — منازل برابر ۲۸گانه از اعتدال بهاری")
        } catch (_: Throwable) {}
        // sunrise / sunset of this place (today and the next days)
        if ("sun" in on && s.hasPlace) try {
            val z = Alerts.zone(s); val d0 = java.time.LocalDate.now(z)
            for (i in 0..2) { val d = d0.plusDays(i.toLong()); val noon = d.atTime(12, 0).atZone(z).toInstant().toEpochMilli()
                val t = ir.nojum.calendar.gfx.data.Providers.today.today(noon, s.lat.toDouble(), s.lon.toDouble(), z.id)
                val st = d.atStartOfDay(z).toInstant().toEpochMilli()
                if (t.sunrise >= 0) out += E("sun", st + t.sunrise * 60_000L, "طلوع خورشید", "به افق ${s.placeName}")
                if (t.sunset >= 0) out += E("sun", st + t.sunset * 60_000L, "غروب خورشید", "به افق ${s.placeName}") }
        } catch (_: Throwable) {}
        return out.distinctBy { it.title + it.ms }.sortedBy { it.ms }
    }

    /** The next alert: (fire time = event − lead, event). */
    fun next(s: Settings, now: Long): Pair<Long, E>? {
        val lead = leadMs(s)
        return upcoming(s, now).asSequence().map { (it.ms - lead).coerceAtLeast(now + 5_000L) to it }.filter { it.second.ms - lead > now - 60_000L }.minByOrNull { it.first }
    }

    fun message(s: Settings, e: E): Pair<String, String> {
        val lead = s.kv.int("astro.n.lead", 10)
        val whenTxt = if (lead <= 0) "اکنون" else if (lead < 60) "${Fa.d(lead)} دقیقه دیگر" else if (lead < 1440) "${Fa.d(lead / 60)} ساعت دیگر" else "فردا"
        return e.title to listOf("$whenTxt · ${Alerts.fmtDay(e.ms)}", e.detail).filter { it.isNotBlank() }.joinToString("\n")
    }
}

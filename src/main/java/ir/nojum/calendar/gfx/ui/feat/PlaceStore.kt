package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.gfx.ui.KV
import ir.nojum.calendar.gfx.ui.Settings
import ir.nojum.calendar.places.Place

/**
 * The app's current place. Persisted through host.settings (Settings.placeName/lat/lon + extra keys in settings.kv),
 * so the Today screen (which reads Settings.lat/lon/placeName) follows automatically.
 * Listeners are called on the thread that changed the place (UI thread for user picks).
 */
private fun abs(x: Double) = kotlin.math.abs(x)
private fun abs(x: Float) = kotlin.math.abs(x)
object PlaceStore {
    data class Cur(val id: Long, val name: String, val sub: String, val lat: Double, val lon: Double, val elev: Double, val tz: String, val countryCode: String = "IR")

    /** v13.1.5: no built-in place — until the user picks a city the name is empty and the coordinates are NaN ([has] false). */
    @Volatile private var cur0: Cur = NONE
    val NONE: Cur get() = Cur(0, "", "", Double.NaN, Double.NaN, 0.0, java.time.ZoneId.systemDefault().id, "")
    /** True once the user has chosen a city. */
    val has: Boolean get() { val c = sync(); return c.name.isNotEmpty() && !c.lat.isNaN() && !c.lon.isNaN() }
    /** v8: single source of truth = Settings. If the app shell changed the place (e.g. automatic GPS location), re-sync here. */
    private fun sync(): Cur { val s = settings ?: Settings.last?.also { init(it) }; val c = cur0
        if (s != null && (s.placeName != c.name || s.lat.isNaN() != c.lat.isNaN() || abs(s.lat - c.lat) > 1e-4 || abs(s.lon - c.lon) > 1e-4)) { inited = false; init(s) }
        return cur0 }
    /** The chosen place; NaN coordinates while none is chosen (reading it then marks the page as location-based, see NoCity). */
    var current: Cur
        get() { val r = sync(); if (r.lat.isNaN()) ir.nojum.calendar.gfx.ui.NoCity.touched = true; return r }
        private set(v) { cur0 = v }
    /** The place without marking the page as location-based: for the time zone (device zone while no city) or a country hint. */
    val peek: Cur get() = sync()
    /** «به وقت …» label: the city, or «ساعت گوشی» (the device zone) while none is chosen. */
    val zoneLabel: String get() = if (has) peek.name else "ساعت گوشی"
    private val listeners = ArrayList<(Cur) -> Unit>()
    private var settings: Settings? = null
    private var inited = false

    fun addListener(l: (Cur) -> Unit) { synchronized(listeners) { listeners += l } }
    fun removeListener(l: (Cur) -> Unit) { synchronized(listeners) { listeners -= l } }

    /** Loads the persisted place (idempotent; called by every page). */
    fun init(s: Settings) {
        if (inited && settings === s) return
        settings = s; inited = true
        val kv = s.kv
        FT.override = kv.str("tz.override", "")
        current = Cur(kv.str("place.id", "0").toLongOrNull() ?: 0L, s.placeName, kv.str("place.sub", ""),
            s.lat.toDouble(), s.lon.toDouble(), kv.float("place.elev", 0f).toDouble(), kv.str("place.tz", "").ifEmpty { ir.nojum.calendar.gfx.ui.WLegacy.zone(s).id }, kv.str("place.cc", ""))
    }

    fun set(p: Place) = set(Cur(p.id, p.displayName, p.subtitleFa, p.lat, p.lon, (p.elevation ?: 0).toDouble(), p.tz.ifEmpty { java.time.ZoneId.systemDefault().id }, p.countryCode))

    fun set(c: Cur) {
        current = c
        settings?.let { s ->
            s.placeName = c.name; s.lat = c.lat.toFloat(); s.lon = c.lon.toFloat()
            val kv = s.kv
            kv.put("place.id", c.id.toString()); kv.put("place.sub", c.sub); kv.put("place.elev", c.elev.toFloat()); kv.put("place.tz", c.tz); kv.put("place.cc", c.countryCode)
            kv.put("place.manual", true)   // v13.1: an explicit pick — never replaced or reset automatically
            addRecent(kv, c)
        }
        // v13.1.2: adhan/alert alarms and their locked-boot mirror follow the new place at once (an old place name — e.g. a GPS village —
        // used to stay in the scheduled adhan text until the next reschedule)
        try { ir.nojum.calendar.gfx.ui.Ui.host?.rescheduleAlerts(); ir.nojum.calendar.gfx.ui.Ui.host?.refreshNotification() } catch (_: Throwable) {}
        val ls = synchronized(listeners) { ArrayList(listeners) }
        for (l in ls) try { l(c) } catch (_: Exception) {}
    }

    // ---- recent places, stored as lines "id|name|sub|lat|lon|elev|tz|cc"
    fun recent(): List<Cur> {
        val kv = settings?.kv ?: return emptyList()
        return kv.str("place.recent", "").split('\n').filter { it.isNotBlank() }.mapNotNull { l ->
            val f = if (l.indexOf('\u001F') >= 0) l.split('\u001F') else l.split('|'); if (f.size < 8) null else try { Cur(f[0].toLong(), f[1], f[2], f[3].toDouble(), f[4].toDouble(), f[5].toDouble(), f[6], f[7]) } catch (_: Exception) { null }
        }
    }
    private fun addRecent(kv: KV, c: Cur) {
        val l = (listOf(c) + recent().filter { !(it.name == c.name && Math.abs(it.lat - c.lat) < 1e-4) }).take(8)
        kv.put("place.recent", l.joinToString("\n") { listOf(it.id, it.name.replace('\n', ' '), it.sub.replace('\n', ' '), it.lat, it.lon, it.elev, it.tz, it.countryCode).joinToString("\u001F") })
    }
}

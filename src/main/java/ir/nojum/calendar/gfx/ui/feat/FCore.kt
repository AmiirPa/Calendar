package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.CalText
import ir.nojum.calendar.cal.Hijri
import ir.nojum.calendar.cal.HijriDate
import ir.nojum.calendar.cal.HijriMode
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.cal.JalaliDate
import ir.nojum.calendar.gfx.ui.*
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Shared plumbing for the feature pages (owner: feature agent).
 *
 * Shell integration hooks (all optional — sensible defaults are used when the shell leaves them null):
 *  - [Feat.relayout]  re-measure the open feature page after its content changed height (keep the scroll position).
 *                     Default: app.layout(w, h, insets) with unchanged values (re-measures without resetting screens).
 *  - [Feat.open]      open another feature page by id. Default: reflection call to NojumApp.openFeature(String).
 *  - [Feat.dialog]    show a modal dialog. Default: app.showDialog(d).
 *  - [FInput.system]  use the platform IME instead of the built-in Persian/Latin/number keyboard.
 *  - [QiblaPage.heading] compass heading (degrees from north) fed by the sensor layer.
 *  - [PlacesPage.gpsFix] feed a GPS fix; selects the nearest place.
 */
object Feat {
    @JvmStatic var relayout: ((NojumApp) -> Unit)? = null
    @JvmStatic var open: ((NojumApp, String) -> Unit)? = null
    @JvmStatic var dialog: ((NojumApp, Dialog) -> Unit)? = null
    /** Number of background jobs still running (harness waits on it). */
    @Volatile @JvmStatic var running = 0

    fun relayoutNow(app: NojumApp) {
        val r = relayout
        if (r != null) r(app) else try { app.layout(app.w, app.h, app.topInset, app.bottomInset) } catch (_: Exception) {}
        Ui.frame()
    }

    fun openFeature(app: NojumApp, id: String) {
        open?.let { it(app, id); return }
        try { app.javaClass.getMethod("openFeature", String::class.java).invoke(app, id) }
        catch (_: Exception) { app.toast(FeatureIndex.byId(id)?.title ?: id) }
    }

    fun showDialog(app: NojumApp, d: Dialog) { dialog?.let { it(app, d); return }; app.showDialog(d) }

    /** Runs [job] on a daemon thread; [done] is applied on the next frame (draw thread) via [PageRoot]. */
    fun bg(name: String, job: () -> Unit) {
        synchronized(this) { running++ }
        Thread({ try { job() } catch (t: Throwable) { t.printStackTrace() } finally { synchronized(this) { running-- }; Ui.frame(); Ui.poke?.invoke() } }, "feat-$name").apply { isDaemon = true; start() }
    }

    val now: Long get() = System.currentTimeMillis()
}

/** Async value with loading / error / stale states, safe to read from the draw thread. */
class Async<T> {
    @Volatile var data: T? = null
    @Volatile var error: String? = null
    @Volatile var loading = false
    @Volatile var key: Any? = null
    @Volatile var at = 0L
    /** Starts loading for [k] unless already loaded/loading for it. [onDone] runs on the worker thread after data is set. */
    fun load(k: Any?, force: Boolean = false, root: () -> PageRoot?, work: () -> T) {
        if (!force && key == k && (data != null || loading || error != null)) return
        // review H8 (v12.4): data is tagged by its key — a new key never shows the previous key's result under the new label
        if (key != k) data = null
        key = k; loading = true; error = null
        Feat.bg("async") {
            try { val v = work(); if (key == k) { data = v; at = System.currentTimeMillis() } }
            catch (e: Throwable) { if (key == k) error = e.message ?: e.toString() }
            finally { if (key == k) loading = false; root()?.invalidateAsync() }
        }
    }
}

/**
 * Root node of a feature page: owns a column whose content is rebuilt in place by [invalidate],
 * so pages can change shape without the shell having to rebuild them. State lives in the page objects.
 */
class PageRoot(val app: NojumApp, val builder: () -> List<Node>) : Node() {
    private val col = Column(ArrayList(), gap = 14f)
    private var built = false
    @Volatile private var asyncDirty = false
    /** review 3-M2/3-L16: a page whose content depends on «now» (current planetary hour, next prayer, Scorpio status) sets the
     *  instant it goes stale; the next draw after it (the minute tick redraws) rebuilds the page. Reset on every rebuild. */
    @Volatile var expiresAt = Long.MAX_VALUE
    override val kids: List<Node> get() = listOf(col)
    private fun rebuild() { expiresAt = Long.MAX_VALUE; col.items.clear(); col.items.addAll(try { builder() } catch (t: Throwable) { t.printStackTrace(); listOf(FW.errorCard("خطا در ساخت صفحه", t.toString())) }); built = true }
    override fun measure(width: Float): Float {
        w = width; if (!built) rebuild()
        col.x = 0f; col.y = 0f; h = col.measure(width); return h
    }
    /** Rebuild now (UI thread, e.g. from a tap) and relayout. */
    fun invalidate() { built = false; val oh = h; measure(w); if (oh != h) Feat.relayoutNow(app); Ui.frame() }
    /** Request a rebuild from a worker thread; applied on the next draw. */
    fun invalidateAsync() { asyncDirty = true; Ui.frame() }
    override fun draw(g: G2) {
        if (asyncDirty || Feat.now >= expiresAt) { asyncDirty = false; expiresAt = Long.MAX_VALUE; Measure.g = Measure.g ?: g; invalidate() }
        drawKids(g)
    }
}

/** Base for page objects: keeps the root so state changes can refresh the page. */
abstract class FPage {
    var root: PageRoot? = null
    fun page(app: NojumApp): MutableList<Node> { val r = PageRoot(app) { content(app) }; root = r; onOpen(app); return mutableListOf(r) }
    open fun onOpen(app: NojumApp) {}
    abstract fun content(app: NojumApp): List<Node>
    fun refresh() { root?.invalidate() }
    fun refreshAsync() { root?.invalidateAsync() }
    /** Call from [content]: rebuild once «now» reaches [ms] (keeps the earliest instant asked for in this build). */
    fun expireAt(ms: Long?) { val r = root ?: return; if (ms != null && ms > Feat.now && ms < r.expiresAt) r.expiresAt = ms }
}

/** Date/time helpers in the user's chosen place zone. */
object FT {
    val TEHRAN: ZoneId = ZoneId.of("Asia/Tehran")
    /** App-wide time zone: the user's override (World clock page) or the chosen place's zone. */
    @Volatile @JvmStatic var override: String = ""
    fun zone(): ZoneId = ir.nojum.calendar.gfx.ui.WLegacy.zoneOf(override.ifEmpty { PlaceStore.current.tz })
    fun zdt(ms: Long, z: ZoneId = zone()): ZonedDateTime = Instant.ofEpochMilli(ms).atZone(z)
    fun hm(ms: Long, z: ZoneId = zone()): String { val t = zdt(ms, z); return DateFmt.time(t.hour, t.minute) }
    fun hms(ms: Long, z: ZoneId = zone()): String { val t = zdt(ms, z); return Fa.time(t.hour, t.minute) + ":" + Fa.two(t.second) }
    fun jdnOf(ms: Long, z: ZoneId = zone()): Int { val off = z.rules.getOffset(Instant.ofEpochMilli(ms)).totalSeconds / 60; return CalMath.jdnOfMillis(ms, off) }
    fun todayJdn(): Int = jdnOf(Feat.now)
    fun jalali(jdn: Int): JalaliDate = Jalali.fromJdn(jdn)
    /** «سه‌شنبه ۲۵ آبان ۱۴۰۵» */
    fun jLong(jdn: Int): String { val j = Jalali.fromJdn(jdn); return (DateFmt.weekday(j.weekday) + " " + DateFmt.j(j.year, j.month, j.day)).trim() }
    fun jShort(jdn: Int): String { val j = Jalali.fromJdn(jdn); return DateFmt.j(j.year, j.month, j.day) }
    fun jNoYear(jdn: Int): String { val j = Jalali.fromJdn(jdn); return "${Fa.d(j.day)} ${Fa.months[j.month - 1]}" }
    fun gLong(jdn: Int): String { val g = CalMath.jdnToGregorian(jdn); return DateFmt.g(g[0], g[1], g[2]) }
    fun hLong(h: HijriDate): String = DateFmt.h(h.year, h.month, h.day)
    /** Millis of local midnight of [jdn] in [z]. */
    fun midnight(jdn: Int, z: ZoneId = zone()): Long { val g = CalMath.jdnToGregorian(jdn); return java.time.LocalDate.of(g[0], g[1], g[2]).atStartOfDay(z).toInstant().toEpochMilli() }
    fun localDate(jdn: Int): java.time.LocalDate { val g = CalMath.jdnToGregorian(jdn); return java.time.LocalDate.of(g[0], g[1], g[2]) }
    /** «۳ ساعت و ۱۲ دقیقه» */
    fun dur(ms: Long): String {
        val m = (ms / 60000).coerceAtLeast(0); val d = m / 1440; val h = (m % 1440) / 60; val mm = m % 60
        val parts = ArrayList<String>()
        if (d > 0) parts += "${Fa.d(d)} روز"; if (h > 0) parts += "${Fa.d(h)} ساعت"; if (mm > 0 && d == 0L) parts += "${Fa.d(mm)} دقیقه"
        return if (parts.isEmpty()) "کمتر از یک دقیقه" else parts.joinToString(" و ")
    }
    fun group(n: Long): String = Fa.d(String.format(java.util.Locale.US, "%,d", n)).replace(",", "٬")
    fun num(x: Double, dec: Int = 1): String { if (!x.isFinite()) return "—"   // review 5-M6: a missing value was shown as «NaN»
        val r = Fa.d(String.format(java.util.Locale.US, "%.${dec}f", x)).replace('.', '٫'); return if (r.startsWith("-")) "\u200E−" + r.substring(1) else r }
    fun deg(x: Double): String { val d = Math.floor(x).toInt(); val m = ((x - d) * 60).toInt(); return "${Fa.d(d)}°${Fa.two(m)}" }
}

/** Hijri lookups are slow far from the official table (~0.3 s): cache whole months. */
object HijriCache {
    private class M(val start: Int, val len: Int, val y: Int, val m: Int)
    private val months = HashMap<String, ArrayList<M>>()
    @Synchronized fun of(jdn: Int, mode: HijriMode = HijriMode.IRAN): HijriDate {
        val l = months.getOrPut("$mode|${Hijri.userAdjustDays}") { ArrayList() }   // review 4-H3: the user's ± correction is part of the key
        for (x in l) if (jdn >= x.start && jdn < x.start + x.len) return HijriDate(x.y, x.m, jdn - x.start + 1, mode)
        val h = Hijri.fromJdn(jdn, mode)
        val len = try { Hijri.monthLength(h.year, h.month, mode) } catch (_: Exception) { 30 }
        l += M(jdn - h.day + 1, len, h.year, h.month); if (l.size > 400) l.removeAt(0)
        return h
    }
    @Synchronized fun monthLength(jdn: Int, mode: HijriMode = HijriMode.IRAN): Int {
        of(jdn, mode); val l = months["$mode|${Hijri.userAdjustDays}"]!!
        return l.first { jdn >= it.start && jdn < it.start + it.len }.len
    }
}

val HIJRI_MODES = listOf(HijriMode.IRAN to "رسمی ایران", HijriMode.UMM_AL_QURA to "ام‌القری", HijriMode.ASTRONOMICAL to "رؤیت نجومی", HijriMode.TABULAR to "جدولی (حسابی)")
fun seasonOf(m: Int) = CalText.SEASONS_FA[(m - 1) / 3]

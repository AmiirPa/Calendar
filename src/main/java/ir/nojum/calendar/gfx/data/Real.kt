package ir.nojum.calendar.gfx.data

import ir.nojum.calendar.astro.Ephemeris
import ir.nojum.calendar.astro.Lunar
import ir.nojum.calendar.astro.StarCatalog
import ir.nojum.calendar.astro.EarthFrame
import ir.nojum.calendar.astro.AstroTime
import ir.nojum.calendar.core.AppTime
import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.Events
import ir.nojum.calendar.cal.EventType
import ir.nojum.calendar.cal.Hijri
import ir.nojum.calendar.cal.HijriMode
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.cal.PrayerCalc
import ir.nojum.calendar.cal.PrayerTime
import ir.nojum.calendar.ikh.PlanetaryHours
import ir.nojum.calendar.ikh.SunDay
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import kotlin.math.*
import ir.nojum.calendar.astro.Body as ABody

/**
 * Real data adapters: wire modules A (astro), B (cal) and D (ikh) into the [Providers] interfaces.
 * Every call is guarded: on any exception it logs once and falls back to [Placeholder], so the UI never crashes
 * because of a data problem. Results are cached (Today per minute, months per (y,m)) because screens query often.
 *
 * Call [Real.install] once (NjApp does it); [Real.warmUp] loads the heavy tables (VSOP87, ELP/MPP02, events, stars) —
 * run it off the UI thread. Until warm-up finished, [ready] is false and the cheap Placeholder answers instead.
 */
object Real : TodayProvider, MoonEphemeris, SkyCatalog, SkyBodies {
    @Volatile var ready = false
    @Volatile var lastError: String? = null
    var log: (String, Throwable?) -> Unit = { m, t -> System.err.println("Real: $m ${t ?: ""}") }
    private val warned = HashSet<String>()

    private inline fun <T> guard(tag: String, fallback: () -> T, f: () -> T): T = guardOk(tag, fallback, f).first

    /** M2: like [guard] but also says whether the real computation succeeded — fallback results must never be cached. */
    private inline fun <T> guardOk(tag: String, fallback: () -> T, f: () -> T): Pair<T, Boolean> {
        if (!ready) return fallback() to false
        return try { f() to true } catch (t: Throwable) {
            lastError = "$tag: $t"
            synchronized(warned) { if (warned.add(tag)) log("failed $tag → placeholder", t) }
            fallback() to false
        }
    }

    // ---- user configuration (set by the host from Settings; clears caches)
    @Volatile var hijriMode: HijriMode = HijriMode.IRAN
    /** v9 option: the Hijri date advances at Maghrib (traditional day start) instead of midnight. */
    @JvmStatic @Volatile var hijriAtMaghrib = false
        set(v) { if (field != v) { field = v; synchronized(todayCache) { todayCache.clear() } } }
    @Volatile var prayerSettings = ir.nojum.calendar.cal.PrayerSettings()
    /** v12.1 (#133): observer elevation of the current place, so TodayInfo (notification, widgets, Classic) and the prayer page
     *  use one engine with the same inputs. Only used when PrayerSettings.useElevation is on. */
    @Volatile var elevM = 0.0
        set(v) { if (field != v) { field = v; synchronized(todayCache) { todayCache.clear() }; synchronized(monthCache) { monthCache.clear() } } }
    @Volatile var includeIntl = true
    @Volatile var includeAstro = true
    /** hijri: 0 Iran 1 Umm al-Qura 2 tabular 3 astronomical; prayer: index into PrayerMethod.values(). */
    fun configure(hijri: Int, prayer: Int, intl: Boolean, astro: Boolean) {
        val hm = when (hijri) { 1 -> HijriMode.UMM_AL_QURA; 2 -> HijriMode.TABULAR; 3 -> HijriMode.ASTRONOMICAL; else -> HijriMode.IRAN }
        val pm = ir.nojum.calendar.cal.PrayerMethod.values().let { it[prayer.coerceIn(0, it.size - 1)] }
        if (hm == hijriMode && pm == prayerSettings.method && intl == includeIntl && astro == includeAstro) return
        hijriMode = hm; Events.defaultHijriMode = hm; includeIntl = intl; includeAstro = astro
        // L9: keep the user's prayer customisations (Asr school, angles, offsets…) — only the method changes here
        if (pm != prayerSettings.method) prayerSettings = prayerSettings.copy(method = pm)
        synchronized(todayCache) { todayCache.clear() }; synchronized(monthCache) { monthCache.clear() }
    }
    /** review 4-H3: user correction of the Iranian / astronomical lunar date (±1/±2 days, Settings › تقویم), and announced month
     *  starts («cal.hijriStarts» = "y-m=jdn,…") that anchor the prediction beyond the official table. */
    fun setHijriAdjust(days: Int, starts: String) {
        val d = days.coerceIn(-2, 2); val key = "$d|$starts"
        if (key == hijriAdjKey) return; hijriAdjKey = key
        Hijri.userAdjustDays = -d   // [days] shifts the DATE (+1 = one day later); Hijri's value shifts the month START
        val ov = HashMap<Int, Int>()
        for (e in starts.split(',')) { val p = e.split('='); val ym = p.getOrNull(0)?.split('-'); val j = p.getOrNull(1)?.trim()?.toIntOrNull()
            if (ym != null && ym.size == 2 && j != null) try { ov[Hijri.monthIndex(ym[0].trim().toInt(), ym[1].trim().toInt())] = j } catch (_: Throwable) {} }
        // M4: predictions are computed without the ± correction, so they are only recomputed when the announced starts change
        Hijri.setOverrides(ov); synchronized(todayCache) { todayCache.clear() }; synchronized(monthCache) { monthCache.clear() }
    }
    @Volatile private var hijriAdjKey = "0|"
    /** v6: full prayer preferences (Asr school, Isha/Fajr angles, high latitude) on top of [configure]. */
    fun setPrayer(ps: ir.nojum.calendar.cal.PrayerSettings) {
        if (ps == prayerSettings) return
        prayerSettings = ps; synchronized(todayCache) { todayCache.clear() }; synchronized(monthCache) { monthCache.clear() }
    }
    private fun types(): Set<EventType> = EventType.values().filter { (includeIntl || it != EventType.INTERNATIONAL) && (includeAstro || it != EventType.ASTRONOMICAL) }.toSet()

    fun install() {
        // L5 / H3: one ΔT model (astro's USNO table) for the cal engine, and the bundled tz database for zone ids the device lacks
        CalMath.deltaTModel = { jd -> AstroTime.deltaT(jd) }
        AppTime.bundled = { id, sec -> ir.nojum.calendar.places.Data12.tz?.zone(id)?.offsetAt(sec) }
        Providers.today = this; Providers.moon = this; Providers.skyBodies = this
        // Planet orbits & sub-solar point: Placeholder's Keplerian elements are already arc-minute accurate and cheap
        // enough for 120 Hz rendering; the precise VSOP87 path is used for the dashboard text instead.
        Providers.planets = Placeholder; Providers.earthSun = Placeholder
        Providers.sky = this
    }

    /** Heavy loads. Blocking; call from a worker thread. */
    fun warmUp() {
        val t0 = System.currentTimeMillis()
        try { Ephemeris.preload() } catch (t: Throwable) { log("ephemeris preload", t) }
        try { Events.all() } catch (t: Throwable) { log("events", t) }
        ready = true
        // M4: predicted Iranian month starts (beyond the official table) up to the end of next Hijri year, off the UI thread
        try { Hijri.prewarm(Hijri.fromJdn(ir.nojum.calendar.core.IranZone.todayJdn(), HijriMode.TABULAR).year + 1) } catch (t: Throwable) { log("hijri prewarm", t) }
        try { starsReal } catch (t: Throwable) { log("stars", t) }
        log("warm-up ${System.currentTimeMillis() - t0} ms", null)
    }

    // ------------------------------------------------------------------ Today
    private val signs = arrayOf("حمل", "ثور", "جوزا", "سرطان", "اسد", "سنبله", "میزان", "عقرب", "قوس", "جدی", "دلو", "حوت")
    private val todayCache = object : LinkedHashMap<String, TodayInfo>(16, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, TodayInfo>?) = size > 8 }
    private val monthCache = object : LinkedHashMap<Int, MonthInfo>(32, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<Int, MonthInfo>?) = size > 30 }

    override fun today(utcMillis: Long, lat: Double, lon: Double, zone: String): TodayInfo {
        val key = "${utcMillis / 60000}|${"%.3f".format(java.util.Locale.ROOT, lat)}|${"%.3f".format(java.util.Locale.ROOT, lon)}|$zone"
        synchronized(todayCache) { todayCache[key]?.let { return it } }
        // #133: before warm-up the cheap Placeholder answers, but prayer/sun times always come from the ONE prayer engine
        // (PrayerCalc with the user's settings) — the Placeholder's own NOAA formula differed by 1–2 minutes.
        val (r, ok) = guardOk("today", { exactPrayer(Placeholder.today(utcMillis, lat, lon, zone), utcMillis, lat, lon, zone) }) { computeToday(utcMillis, lat, lon, zone) }
        if (ok) synchronized(todayCache) { todayCache[key] = r }   // M2: a fallback is returned but not cached, so the next call retries
        return r
    }

    private fun exactPrayer(t: TodayInfo, ms: Long, lat: Double, lon: Double, zoneId: String): TodayInfo = try {
        val zone = ZoneId.of(zoneId); val offMin = AppTime.offsetMin(zone, ms)
        val pd = PrayerCalc.compute(CalMath.jdnOfMillis(ms, offMin), lat, lon, elevM, zone, prayerSettings)
        val rows = prayerRows(pd)
        t.copy(sunrise = rows[1].minutesOfDay, noon = rows[2].minutesOfDay, sunset = rows[3].minutesOfDay, prayer = rows, isha = pd.minutes[PrayerTime.ISHA]?.let { if (it < 0) -1 else it % 1440 } ?: -1)
    } catch (_: Throwable) { t }

    private fun prayerRows(pd: ir.nojum.calendar.cal.PrayerDay): List<TimeRow> {
        fun mn(t: PrayerTime) = pd.minutes[t]?.let { if (it < 0) -1 else it } ?: -1
        fun nt(t: PrayerTime) = if (mn(t) < 0 && (pd.polar || !pd.fullyValid)) "خارج از محدوده اعتبار" else if (t in pd.highLatAdjusted) "تقریبی" else ""
        return listOf(TimeRow("اذان صبح", mn(PrayerTime.FAJR), "star", nt(PrayerTime.FAJR)), TimeRow("طلوع آفتاب", mn(PrayerTime.SUNRISE), "sun", nt(PrayerTime.SUNRISE)), TimeRow("اذان ظهر", mn(PrayerTime.DHUHR), "sun", nt(PrayerTime.DHUHR)),
            TimeRow("غروب آفتاب", mn(PrayerTime.SUNSET), "moon", nt(PrayerTime.SUNSET)), TimeRow("اذان مغرب", mn(PrayerTime.MAGHRIB), "moon", nt(PrayerTime.MAGHRIB)), TimeRow("نیمه‌شب شرعی", mn(PrayerTime.MIDNIGHT).let { if (it < 0) -1 else it % 1440 }, "clock", nt(PrayerTime.MIDNIGHT)))
    }

    private fun computeToday(ms: Long, lat: Double, lon: Double, zoneId: String): TodayInfo {
        val zone = ZoneId.of(zoneId)
        val offMin = AppTime.offsetMin(zone, ms)   // H3: Iran +03:30 even on pre-2022b tzdata
        val jdn = CalMath.jdnOfMillis(ms, offMin)
        val j = Jalali.fromJdn(jdn)
        val g = CalMath.jdnToGregorian(jdn)
        val h0 = Hijri.fromJdn(jdn, hijriMode)
        val wd = CalMath.weekdaySat0(jdn)
        // ---- prayer / sun
        val pd = PrayerCalc.compute(jdn, lat, lon, elevM, zone, prayerSettings)
        fun mn(t: PrayerTime) = pd.minutes[t]?.let { if (it < 0) -1 else it } ?: -1
        val h = if (hijriAtMaghrib && mn(PrayerTime.MAGHRIB) >= 0 && Math.floorMod((ms / 60000L + offMin).toInt(), 1440) >= mn(PrayerTime.MAGHRIB)) Hijri.fromJdn(jdn + 1, hijriMode) else h0
        val sunrise = mn(PrayerTime.SUNRISE); val sunset = mn(PrayerTime.SUNSET); val noon = mn(PrayerTime.DHUHR)
        fun nt(t: PrayerTime) = if (mn(t) < 0 && (pd.polar || !pd.fullyValid)) "خارج از محدوده اعتبار" else if (t in pd.highLatAdjusted) "تقریبی" else ""
        val prayer = listOf(TimeRow("اذان صبح", mn(PrayerTime.FAJR), "star", nt(PrayerTime.FAJR)), TimeRow("طلوع آفتاب", sunrise, "sun", nt(PrayerTime.SUNRISE)), TimeRow("اذان ظهر", noon, "sun", nt(PrayerTime.DHUHR)),
            TimeRow("غروب آفتاب", sunset, "moon", nt(PrayerTime.SUNSET)), TimeRow("اذان مغرب", mn(PrayerTime.MAGHRIB), "moon", nt(PrayerTime.MAGHRIB)), TimeRow("نیمه‌شب شرعی", mn(PrayerTime.MIDNIGHT).let { if (it < 0) -1 else it % 1440 }, "clock", nt(PrayerTime.MIDNIGHT)))
        // ---- moon
        val mi = Lunar.info(ms)
        val moonPos = Ephemeris.position(ABody.MOON, ms, false)
        val sunPos = Ephemeris.position(ABody.SUN, ms, false)
        val sign = (((moonPos.lonDeg % 360) + 360) % 360 / 30).toInt().coerceIn(0, 11)
        val phaseNames = arrayOf("ماه نو", "هلال افزاینده", "تربیع اول", "احدب افزاینده", "بدر کامل", "احدب کاهنده", "تربیع دوم", "هلال کاهنده")
        // ---- occasions
        val occ = ArrayList<Occasion>()
        for (o in Events.forJdn(jdn, hijriMode, includeAstronomical = includeAstro, types = types(), hijri = h0)) {
            val kind = when (o.def.calendar) { ir.nojum.calendar.cal.EventCalendar.SOLAR -> 0; ir.nojum.calendar.cal.EventCalendar.HIJRI -> 1
                ir.nojum.calendar.cal.EventCalendar.GREGORIAN -> 2; else -> 3 }
            occ += Occasion(o.title, o.holiday, kind, o.def.id)
        }
        occ += Occasion(if (Terms.on) "ماه در ${Terms.sign(sign)}" else "ماه در برج ${signs[sign]}", false, 3)
        // ---- planetary hour + day quality (ikh)
        var hourFa = "—"; var saad = "—"
        try {

            val today = sunDay(jdn, lat, lon, zone, offMin)
            val yest = sunDay(jdn - 1, lat, lon, zone, offMin)
            val ph = if (today != null) PlanetaryHours.at(ms, today, yest) else null
            // v12.2: the hour is named by its planet only (Chaldean order = computation); the old unsourced «سعد/نحس» hour labels are gone.
            if (ph != null) hourFa = "ساعت ${ph.planet.fa}"
            // v12.2: day line from the sourced engine (Makarim al-Akhlaq 1/474–475 + Bihar 59/54) on the app's own Hijri date — no score.
            SaadBridge.mode = hijriMode
            saad = SaadBridge.dayShortFor(h.month, h.day)
        } catch (t: Throwable) { synchronized(warned) { if (warned.add("ikh")) log("ikh", t) } }
        // ---- visible planets (elongation > 18° from the Sun)
        val vis = ArrayList<String>()
        for ((b, fa) in listOf(ABody.MERCURY to "عطارد", ABody.VENUS to "زهره", ABody.MARS to "مریخ", ABody.JUPITER to "مشتری", ABody.SATURN to "زحل", ABody.URANUS to "اورانوس", ABody.NEPTUNE to "نپتون")) {
            val p = Ephemeris.position(b, ms, false)
            val el = abs(((p.lonDeg - sunPos.lonDeg) % 360 + 540) % 360 - 180)
            if (el > 18) vis += fa
        }
        val isHoliday = wd == 6 || occ.any { it.holiday }
        return TodayInfo(DateParts(j.year, j.month, j.day), wd, DateParts(g[0], g[1], g[2]), DateParts(h.year, h.month, h.day), occ,
            sunrise, noon, sunset, prayer, mi.illumination, mi.ageDays, mi.waxing, Terms.plain(phaseNames[mi.phaseIndex.coerceIn(0, 7)]),
            if (Terms.on) Terms.sign(sign) else signs[sign], sign == 7, hourFa, saad, vis, isHoliday, mn(PrayerTime.ISHA).let { if (it < 0) -1 else it % 1440 })
    }

    private fun dowOf(sat0: Int): DayOfWeek = when (sat0) { 0 -> DayOfWeek.SATURDAY; 1 -> DayOfWeek.SUNDAY; 2 -> DayOfWeek.MONDAY; 3 -> DayOfWeek.TUESDAY
        4 -> DayOfWeek.WEDNESDAY; 5 -> DayOfWeek.THURSDAY; else -> DayOfWeek.FRIDAY }

    /** Sunrise/sunset frame of local civil day [jdn] for planetary hours (null in polar day/night). */
    fun sunDay(jdn: Int, lat: Double, lon: Double, zone: ZoneId, offMin: Int = 0): SunDay? {
        val a = PrayerCalc.compute(jdn, lat, lon, 0.0, zone); val b = PrayerCalc.compute(jdn + 1, lat, lon, 0.0, zone)
        val r = a.epochMillis[PrayerTime.SUNRISE] ?: return null; val s = a.epochMillis[PrayerTime.SUNSET] ?: return null
        val n = b.epochMillis[PrayerTime.SUNRISE] ?: return null
        if (r == Long.MIN_VALUE || s == Long.MIN_VALUE || n == Long.MIN_VALUE) return null
        return SunDay(r, s, n, dowOf(CalMath.weekdaySat0(jdn)))
    }

    /** Planetary hours covering [fromMs]..+36 h at (lat, lon) — yesterday's night through tomorrow. */
    fun planetaryHours(fromMs: Long, lat: Double, lon: Double, zone: ZoneId = ZoneId.systemDefault()): List<ir.nojum.calendar.ikh.PlanetaryHour> {
        val jdn = AppTime.localJdn(fromMs, zone)
        val out = ArrayList<ir.nojum.calendar.ikh.PlanetaryHour>()
        for (k in -1..1) sunDay(jdn + k, lat, lon, zone)?.let { out.addAll(PlanetaryHours.hours(it)) }
        return out.filter { it.end > fromMs && it.start < fromMs + 36 * 3600_000L }.sortedBy { it.start }
    }

    override fun month(jy: Int, jm: Int): MonthInfo {
        val key = jy * 100 + jm
        synchronized(monthCache) { monthCache[key]?.let { return it } }
        val (r, ok) = guardOk("month", { Placeholder.month(jy, jm) }) {
            val n = Jalali.monthLength(jy, jm); val j1 = Jalali.toJdn(jy, jm, 1)
            val hol = BooleanArray(n + 1); val ev = HashMap<Int, List<Occasion>>()
            for (d in 1..n) {
                val os = Events.forJdn(j1 + d - 1, hijriMode, includeAstronomical = false, types = types())
                if (os.isNotEmpty()) ev[d] = os.map { Occasion(it.title, it.holiday, when (it.def.calendar) { ir.nojum.calendar.cal.EventCalendar.SOLAR -> 0; ir.nojum.calendar.cal.EventCalendar.HIJRI -> 1; ir.nojum.calendar.cal.EventCalendar.GREGORIAN -> 2; else -> 3 }, it.def.id) }   // occasion tap fix: month rows carry the event id (was -1 → «توضیحی یافت نشد»)
                hol[d] = CalMath.weekdaySat0(j1 + d - 1) == 6 || os.any { it.holiday }
            }
            val g = CalMath.jdnToGregorian(j1)
            MonthInfo(jy, jm, n, CalMath.weekdaySat0(j1), hol, DateParts(g[0], g[1], g[2]), ev)
        }
        if (ok) synchronized(monthCache) { monthCache[key] = r }   // M2: never cache the degraded Placeholder month
        return r
    }

    // ------------------------------------------------------------------ Moon (3D scene). Quantised to 1 simulated minute.
    @Volatile private var moonKey = Long.MIN_VALUE; @Volatile private var moonVal: MoonState? = null
    override fun moon(utcMillis: Long): MoonState {
        val k = utcMillis / 60000
        moonVal?.let { if (k == moonKey) return it }
        val r = guard("moon", { Placeholder.moon(utcMillis) }) {
            val m = Ephemeris.position(ABody.MOON, utcMillis, false); val s = Ephemeris.position(ABody.SUN, utcMillis, false)
            fun vec(lonD: Double, latD: Double, dKm: Double): V3 { val l = Math.toRadians(lonD); val b = Math.toRadians(latD); return V3(cos(b) * cos(l) * dKm, cos(b) * sin(l) * dKm, sin(b) * dKm) }
            val el = ((m.lonDeg - s.lonDeg) % 360 + 360) % 360
            val (ll, lb) = Lunar.libration(m.jde, m.lonDeg, m.latDeg)
            val illum = (1 - cos(Math.toRadians(el))) / 2
            MoonState(vec(m.lonDeg, m.latDeg, m.distanceKm), vec(s.lonDeg, s.latDeg, s.distanceAU * 149597870.7), ll, lb, 0.0, illum, el / 360.0 * 29.530588, el)
        }
        moonVal = r; moonKey = k
        return r
    }

    // ------------------------------------------------------------------ Sky
    private class StarsPack(val stars: FloatArray, val lines: IntArray, val labels: List<Triple<String, Float, Float>>)
    private val starsReal: StarsPack by lazy {
        val all = StarCatalog.brighterThan(6.0)
        val idx = HashMap<Int, Int>()   // catalog index → our index
        val f = FloatArray(all.size * 4)
        for ((i, s) in all.withIndex()) {
            idx[s.index] = i
            f[i * 4] = Math.toRadians(s.raDeg).toFloat(); f[i * 4 + 1] = Math.toRadians(s.decDeg).toFloat(); f[i * 4 + 2] = s.mag.toFloat(); f[i * 4 + 3] = (if (s.bv.isNaN()) 0.6 else s.bv).toFloat()
        }
        val byHip = HashMap<Int, Int>(); for ((i, s) in all.withIndex()) byHip[s.hip] = i
        val ln = ArrayList<Int>(); val labels = ArrayList<Triple<String, Float, Float>>()
        for (fig in StarCatalog.figures) {
            var sx = 0.0; var sy = 0.0; var sz = 0.0; var cnt = 0
            for (pl in fig.polylines) {
                // polyline values are catalog indices if in range, otherwise HIP numbers
                val ids = pl.map { v -> idx[v] ?: byHip[v] ?: (StarCatalog.byHip(v)?.let { idx[it.index] }) ?: -1 }
                for (k in 0 until ids.size - 1) if (ids[k] >= 0 && ids[k + 1] >= 0) { ln += ids[k]; ln += ids[k + 1] }
                for (id in ids) if (id >= 0) { val ra = f[id * 4].toDouble(); val de = f[id * 4 + 1].toDouble(); sx += cos(de) * cos(ra); sy += cos(de) * sin(ra); sz += sin(de); cnt++ }
            }
            if (cnt > 0) labels += Triple(fig.constellation.fa, ((atan2(sy, sx) + 2 * PI) % (2 * PI)).toFloat(), atan2(sz, sqrt(sx * sx + sy * sy)).toFloat())
        }
        if (ln.isEmpty()) throw IllegalStateException("no constellation lines resolved")
        StarsPack(f, ln.toIntArray(), labels)
    }
    private fun pack(): StarsPack? = if (!ready) null else try { starsReal } catch (t: Throwable) { synchronized(warned) { if (warned.add("stars")) log("stars", t) }; null }
    override val stars: FloatArray get() = pack()?.stars ?: Placeholder.stars
    override val lines: IntArray get() = pack()?.lines ?: Placeholder.lines
    override val labels: List<Triple<String, Float, Float>> get() = pack()?.labels ?: Placeholder.labels

    @Volatile private var bodiesKey = Long.MIN_VALUE; @Volatile private var bodiesVal: List<SkyBody>? = null
    override fun bodies(utcMillis: Long): List<SkyBody> {
        val k = utcMillis / 60000
        bodiesVal?.let { if (k == bodiesKey) return it }
        val r = guard("bodies", { Placeholder.bodies(utcMillis) }) {
            val list = ArrayList<SkyBody>()
            val defs = listOf(Triple(ABody.SUN, "خورشید", 0), Triple(ABody.MOON, "ماه", 1), Triple(ABody.MERCURY, "عطارد", 2), Triple(ABody.VENUS, "زهره", 2),
                Triple(ABody.MARS, "مریخ", 2), Triple(ABody.JUPITER, "مشتری", 2), Triple(ABody.SATURN, "زحل", 2), Triple(ABody.URANUS, "اورانوس", 2), Triple(ABody.NEPTUNE, "نپتون", 2))
            val tex = mapOf(ABody.SUN to "tex/sun.webp", ABody.MOON to "tex/moon.webp", ABody.MERCURY to "tex/mercury.webp", ABody.VENUS to "tex/venus.webp", ABody.MARS to "tex/mars.webp",
                ABody.JUPITER to "tex/jupiter.webp", ABody.SATURN to "tex/saturn.webp", ABody.URANUS to "tex/uranus.webp", ABody.NEPTUNE to "tex/neptune.webp")
            for ((b, fa, kind) in defs) {
                val p = Ephemeris.position(b, utcMillis, false)
                val mag = when (b) { ABody.SUN -> -26.7; ABody.MOON -> -12.0; else -> try { Ephemeris.magnitude(p) } catch (_: Throwable) { 1.0 } }
                list += SkyBody(fa, Math.toRadians(p.raDeg), Math.toRadians(p.decDeg), if (mag.isNaN()) 1.0 else mag, kind, tex[b])
            }
            list
        }
        bodiesVal = r; bodiesKey = k
        return r
    }
    override fun lst(utcMillis: Long, lonDeg: Double): Double = guard("lst", { Placeholder.lst(utcMillis, lonDeg) }) {
        Math.toRadians(EarthFrame.lastDeg(AstroTime.jdFromMillis(utcMillis), lonDeg))
    }
}

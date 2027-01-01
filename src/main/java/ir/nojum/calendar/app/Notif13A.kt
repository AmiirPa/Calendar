package ir.nojum.calendar.app

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.widget.RemoteViews
import ir.nojum.calendar.R
import ir.nojum.calendar.gfx.data.Providers
import ir.nojum.calendar.gfx.ui.*

/**
 * v12.0.11 — posts the persistent date notification from [Notif13] (same painters as the in-app preview and the JVM test).
 *  - body = two bitmaps drawn with the app's fonts (collapsed ≤ 44 dp, expanded ≤ 252 dp) inside n14_img_{r,c,l}
 *  - NO group key, setShowWhen(false), no `when` in the future, chronometer only when «nt.chrono» is on (bug 36)
 *  - colorized foreground-service card by default (DateService): exempt from Android 16 force-grouping, keeps the process
 *    alive across MIUI/HyperOS «clear all» much better than a plain ongoing notification (bug 5)
 *  - re-posted immediately whenever any setting in [Notif13.KEYS] changed (bug 1), never throttled in that case.
 */
object Notif13A {
    /** Placeholder returned by [build] when the signature equals [skipSig] (nothing rendered). */
    private val SAME: Notification by lazy { Notification() }
    fun build(ctx: Context, s: Settings, now: Long, skipSig: String? = null): Pair<Notification, String>? {
        val kv = s.kv
        val t = Providers.today.today(now, s.lat.toDouble(), s.lon.toDouble(), ir.nojum.calendar.gfx.ui.WLegacy.zone(s).id)
        val z = AppZone.of(s); Notif13.zone = z
        val d0 = java.time.Instant.ofEpochMilli(now).atZone(z).toLocalDate()
        val names = setOf("FAJR", "SUNRISE", "DHUHR", "MAGHRIB", "ISHA", "MIDNIGHT")
        val all = try { PrayerPlan.times(s, now).filter { it.first.name in names } } catch (_: Throwable) { emptyList() }
        val todayP = all.filter { java.time.Instant.ofEpochMilli(it.second).atZone(z).toLocalDate() == d0 }
            .map { Triple(it.first.name, NotifV8.SHORT[it.first.name] ?: it.first.titleFa, it.second) }
        // countdown target may roll over to tomorrow's Fajr; it is appended (not drawn as a cell) so «بعدی» never goes stale at night
        val rolled = all.firstOrNull { it.second - now >= 30_000L }?.let { r -> if (todayP.any { it.third == r.second }) null else Triple(r.first.name, NotifV8.SHORT[r.first.name] ?: r.first.titleFa, r.second) }
        val personal = if (kv.bool("notif.countdown", true)) try {
            val off = ir.nojum.calendar.core.AppTime.offsetSec(z, now) / 60; val today = ir.nojum.calendar.cal.CalMath.jdnOfMillis(now, off)
            Personal.items(kv).map { it to Personal.daysLeft(it, today) }.filter { it.second >= 0 }.minByOrNull { it.second }?.let { (it2, d) -> if (d == 0) "امروز: ${it2.title}" else "${Fa.d(d)} روز تا ${it2.title}" } ?: ""
        } catch (_: Throwable) { "" } else ""
        // #132: after the chosen trigger (default shar'i midnight) the row shows TOMORROW's times, marked «فردا» in the sub line.
        // 0 off · 1 after shar'i midnight · 2 after Isha · 3 after Maghrib · 4 after a chosen hour (notif.tmrwHour)
        val tmode = kv.int("notif.tmrw", 1)
        val fajrMs = todayP.firstOrNull { it.first == "FAJR" }?.third ?: 0L
        val trigMs: Long? = when (tmode) {
            0 -> null
            2 -> todayP.firstOrNull { it.first == "ISHA" }?.third
            3 -> todayP.firstOrNull { it.first == "MAGHRIB" }?.third
            4 -> d0.atTime(kv.int("notif.tmrwHour", 22).coerceIn(0, 23), 0).atZone(z).toInstant().toEpochMilli()
            else -> todayP.firstOrNull { it.first == "MIDNIGHT" }?.third
        }?.takeIf { it > fajrMs }   // a shar'i midnight after 00:00 belongs to the previous night: the new day's row is already the coming one
        val tmrwP = if (trigMs != null && now >= trigMs) all.filter { java.time.Instant.ofEpochMilli(it.second).atZone(z).toLocalDate() == d0.plusDays(1) }
            .map { Triple(it.first.name, NotifV8.SHORT[it.first.name] ?: it.first.titleFa, it.second) } else emptyList()
        val showTmrw = tmrwP.isNotEmpty()
        val c = Notif13.cfg(kv)
        var m = Notif13.build(kv, t, if (showTmrw) tmrwP else todayP, now, personal)
        if (showTmrw && c.prayers) m = Notif13.Model(m.day, m.title, (m.sub + " • اوقات شرعیِ فردا").trimStart(' ', '•'), m.holiday, m.verdicts, m.prayers, m.next, m.nextLine, m.nextMs, m.lines, m.moon, m.occ)
        if (rolled != null && m.nextLine.isEmpty()) m = Notif13.Model(m.day, m.title, m.sub, m.holiday, m.verdicts, m.prayers, -1,
            DateFmt.digits("بعدی: ${rolled.second} ساعت ${Notif13.fmtTime(rolled.third)}"), rolled.third, m.lines, m.moon, m.occ)
        // 13.2.2: the ink follows the SYSTEM night mode (SysNight), never the app theme; on Android 12+ both variants are attached and
        // SystemUI picks one at every inflation, so a day/night switch can never leave the wrong ink on the shade
        val seed = NotifInk.of(false).primary
        val palL = Notif13.pal(c, false, seed); val palD = Notif13.pal(c, true, seed)
        val night = SysNight.isNight(ctx)
        val p = if (night) palD else palL
        val sp = Notif13.spec(kv, now)
        // v12.2 battery (review M9): the signature is known before any bitmap is drawn → nothing is rendered when it is unchanged
        val dm0 = ctx.resources.displayMetrics; val wDp0 = minOf(dm0.widthPixels, dm0.heightPixels) / dm0.density
        val sig0 = listOf(Notifier.dayStart(s, now), m.title, m.sub, m.verdicts.joinToString { it.label + it.value }, m.prayers.joinToString { it.label + it.time }, m.next, m.nextLine,
            m.moon, m.lines, m.occ, SysNight.token(ctx), wDp0, Notif13.sig(kv), StatusItems.mainSig(kv, t)).joinToString("|")
        if (skipSig != null && skipSig == sig0) return SAME to sig0
        FontManager.assets = ctx.applicationContext.assets; FontManager.appCtx = ctx.applicationContext
        val dm = ctx.resources.displayMetrics; val dens = dm.density
        val wDp = minOf(dm.widthPixels, dm.heightPixels) / dens
        // content width of the decorated custom view: Android 12+ collapsed sits beside the app icon and the expand button
        // v13.1 (real-phone report): the expanded area on Android 12+ sits right of the app-icon column (≈ 104 dp of the screen width
        // goes to the shade insets + icon column), and the drawing keeps its own 8 dp inner padding on both sides → text never touches
        // or is clipped at the card edges; the bitmap is drawn for the area's true width so nothing is scaled down.
        val padX = 8f
        val wC = (if (Build.VERSION.SDK_INT >= 31) wDp - 140f else wDp - 72f).coerceIn(160f, 520f)
        val wE = (if (Build.VERSION.SDK_INT >= 31) wDp - 104f else wDp - 64f).coerceIn(200f, 560f)
        val hC = Notif13.paintCollapsed(MeasureG2.of(ctx), wC - 2 * padX, c, m, p, false); val hE = Notif13.paintExpanded(MeasureG2.of(ctx), wE - 2 * padX, c, m, p, false) + 8f
        // bg 0 («پیش‌فرض گوشی»): transparent — the shade's own surface shows through; the ink is the scheme of the system mode
        val simple = ir.nojum.calendar.gfx.ui.Simple.on   // v13.1.1 «حالت ساده»: one big line + holiday + next adhan, static
        val sH = ir.nojum.calendar.gfx.ui.Simple.NOTIF_H
        val small = SysNight.render(ctx) { dk -> val pp = if (dk) palD else palL
            if (simple) Notifier.art(ctx, (wC * dens).toInt(), (sH * dens).toInt()) { g -> g.translate(padX, 0f); ir.nojum.calendar.gfx.ui.Simple.paintNotif(g, wC - 2 * padX, sH, s, t, now, dk) }
            else Notifier.art(ctx, (wC * dens).toInt(), (hC * dens).toInt()) { g -> g.translate(padX, 0f); Notif13.paintCollapsed(g, wC - 2 * padX, c, m, pp) } }
        val big = SysNight.render(ctx) { dk -> val pp = if (dk) palD else palL
            if (simple) Notifier.art(ctx, (wE * dens).toInt(), (sH * dens).toInt()) { g -> g.translate(padX, 0f); ir.nojum.calendar.gfx.ui.Simple.paintNotif(g, wE - 2 * padX, sH, s, t, now, dk) }
            else Notifier.art(ctx, (wE * dens).toInt(), (hE * dens).toInt()) { g -> g.translate(padX, 4f); Notif13.paintExpanded(g, wE - 2 * padX, c, m, pp) } }
        val lay = when (c.align) { 1 -> R.layout.n14_img_c; 2 -> R.layout.n14_img_l; else -> R.layout.n14_img_r }
        val rvS = RemoteViews(ctx.packageName, lay); SysNight.apply(rvS, R.id.n14_img, small)
        rvS.setContentDescription(R.id.n14_img, m.title + "، " + m.sub)
        val rvB = RemoteViews(ctx.packageName, lay); SysNight.apply(rvB, R.id.n14_img, big)
        rvB.setContentDescription(R.id.n14_img, (listOf(m.title, m.sub) + m.verdicts.map { "${it.label}: ${it.value}" } + m.nextLine + m.moon).filter { it.isNotEmpty() }.joinToString("، "))
        if (!simple && c.chrono && m.nextMs > now && Build.VERSION.SDK_INT >= 24) {
            // the ONLY ticking element, and only when the user turned the timer on (system-ticked, no wakeups)
            val lbl = m.prayers.getOrNull(m.next)?.label ?: (rolled?.second ?: "")
            rvB.setViewVisibility(R.id.n14_crow, android.view.View.VISIBLE)
            rvB.setTextViewText(R.id.n14_clabel, "تا $lbl:"); SysNight.color(ctx, rvB, R.id.n14_clabel, "setTextColor", palL.fg2, palD.fg2)
            rvB.setChronometer(R.id.n14_chrono, android.os.SystemClock.elapsedRealtime() + (m.nextMs - now), null, true)
            rvB.setChronometerCountDown(R.id.n14_chrono, true); SysNight.color(ctx, rvB, R.id.n14_chrono, "setTextColor", palL.acc, palD.acc)
        }
        val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        fun base() = (if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, Notifier.CH_TODAY) else @Suppress("DEPRECATION") Notification.Builder(ctx))
            .setSmallIcon(StatusItems.mainIcon(ctx, s, t)).setContentTitle(m.title).setContentText(m.sub.ifEmpty { m.nextLine })
            .setOngoing(sp.ongoing).setShowWhen(sp.showWhen).setUsesChronometer(false).setOnlyAlertOnce(sp.onlyAlertOnce)
            .setCategory(Notification.CATEGORY_STATUS).setSortKey(sp.sortKey).setContentIntent(open)
        val b = base().setStyle(Notification.DecoratedCustomViewStyle()).setCustomContentView(rvS).setCustomBigContentView(rvB)
            .setColor(sp.color).setVisibility(Notifier.lockVis(kv))
        if (sp.colorized) b.setColorized(true)
        @Suppress("DEPRECATION") b.setPriority(Notification.PRIORITY_LOW)
        if (Notifier.lockVis(kv) == Notification.VISIBILITY_PRIVATE) b.setPublicVersion(base().build())
        if (Build.VERSION.SDK_INT >= 31 && sp.foreground) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        return b.build() to sig0
    }

    /** Posts (or updates) the date notification. Returns false when the caller should fall back to the legacy path. */
    fun post(ctx: Context, s: Settings, force: Boolean): Boolean {
        val kv = s.kv; val now = System.currentTimeMillis()
        val sp = ctx.getSharedPreferences("nojum", Context.MODE_PRIVATE)
        val cfgNow = Notif13.sig(kv); val cfgChanged = sp.getString("n14.cfg", null) != cfgNow
        // v12.2 battery: when the posted notification still shows the same content, skip the bitmap render and the re-post entirely
        val active = try { ctx.getSystemService(android.app.NotificationManager::class.java).activeNotifications.any { it.id == Notifier.ID_TODAY } } catch (_: Throwable) { false }
        val skip = if (!force && !cfgChanged && active && Notif13.cfg(kv).fgs == DateService.running) sp.getString("nsig.${Notifier.ID_TODAY}", null) else null
        val (n, sig) = NFont.scope(ctx) { build(ctx, s, now, skip) } ?: return false   // #103: app font + notification digits
        if (n === SAME) return true
        val svcChanged = try { Notifier.syncDateService(ctx, kv, n) } catch (_: Throwable) { false }   // review H3: one start/stop rule for every mode
        Notifier.notifyStable(ctx, Notifier.ID_TODAY, n, sig, force || cfgChanged || svcChanged)
        sp.edit().putString("n14.cfg", cfgNow).apply()
        return true
    }
}

/** Measuring G2 for layout passes outside a Canvas: backed by a 1×1 bitmap AndroidG2. */
object MeasureG2 {
    @Volatile private var g: G2? = null
    fun of(ctx: Context): G2 = g ?: run {
        val b = android.graphics.Bitmap.createBitmap(1, 1, android.graphics.Bitmap.Config.ALPHA_8)
        AndroidG2(ctx, android.graphics.Canvas(b), ctx.resources.displayMetrics.density, 1f, 1f).also { g = it } }
}

/**
 * v12.0.11 foreground service that owns the date notification (type specialUse — a permanent calendar/date indicator the user
 * turned on; no work runs in it, no wake locks, no timers). START_STICKY so OEM task killers that stop the process restart it.
 */
class DateService : Service() {
    companion object { @Volatile var running = false; @Volatile var latest: Notification? = null
        /** review H3: set before stopService when only «اعلان ثابت» was turned off — the date notification stays (detached) instead
         *  of disappearing with the service; false when the date notification itself was turned off. */
        @Volatile var keepOnStop = false }
    override fun onBind(i: Intent?): IBinder? = null
    override fun onCreate() { super.onCreate(); running = true }
    override fun onDestroy() {
        running = false
        try { if (keepOnStop && Build.VERSION.SDK_INT >= 24) stopForeground(Service.STOP_FOREGROUND_DETACH)
              else if (Build.VERSION.SDK_INT >= 24) stopForeground(Service.STOP_FOREGROUND_REMOVE) else @Suppress("DEPRECATION") stopForeground(true) } catch (_: Throwable) {}
        keepOnStop = false
        super.onDestroy()
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val n = latest ?: quick()
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(Notifier.ID_TODAY, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            else startForeground(Notifier.ID_TODAY, n)
        } catch (t: Throwable) { android.util.Log.w(NjApp.TAG, "startForeground", t); running = false; stopSelf(); return START_NOT_STICKY }
        if (latest == null) Thread { try { NjApp.warmUpBlocking(this); Notifier.channels(this); Notifier.showToday(this, true) } catch (t: Throwable) { android.util.Log.w(NjApp.TAG, "date fgs refresh", t) } }.start()
        return START_STICKY
    }
    /** Minimal date notification for the first second after a restart (no astronomy engine needed). */
    private fun quick(): Notification {
        Notifier.channels(this)
        val kv = Notifier.settings(this).kv; val z = try { AppZone.of(Notifier.settings(this)) } catch (_: Throwable) { java.time.ZoneId.systemDefault() }
        val off = ir.nojum.calendar.core.AppTime.offsetSec(z, java.time.Instant.now()) / 60
        val jdn = ir.nojum.calendar.cal.CalMath.jdnOfMillis(System.currentTimeMillis(), off); val j = ir.nojum.calendar.cal.Jalali.fromJdn(jdn)
        val fa = when (kv.int("notif.iconDigits", 0)) { 1 -> true; 2 -> false; else -> Fa.persian }
        return (if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, Notifier.CH_TODAY) else @Suppress("DEPRECATION") Notification.Builder(this))
            .setSmallIcon(StatusItems.mainShape(this, kv, j.day, j.month) ?: StatusBmp.icon(this, j.day, fa, kv.int("notif.iconStyle", 1).let { if (it == 6) 1 else it }))
            .setContentTitle("${Fa.weekdays[ir.nojum.calendar.cal.CalMath.weekdaySat0(jdn)]} ${Fa.d(j.day)} ${Fa.months[j.month - 1]} ${Fa.d(j.year)}")
            .setOngoing(true).setShowWhen(false).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_STATUS).setSortKey("0nojum.date")
            .also { b -> NFont.plain(this, b, "${Fa.weekdays[ir.nojum.calendar.cal.CalMath.weekdaySat0(jdn)]} ${Fa.d(j.day)} ${Fa.months[j.month - 1]} ${Fa.d(j.year)}", "") }.build()
    }
}

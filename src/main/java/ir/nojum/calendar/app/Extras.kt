package ir.nojum.calendar.app

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.widget.RemoteViews
import ir.nojum.calendar.R
import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.PrayerCalc
import ir.nojum.calendar.cal.PrayerTime
import ir.nojum.calendar.gfx.data.Providers
import ir.nojum.calendar.gfx.data.Real
import ir.nojum.calendar.gfx.ui.*
import java.time.Instant
import java.time.ZoneId

/** App time zone outside the UI: user override → chosen place zone → Tehran. */
object AppZone {
    fun of(s: Settings): ZoneId = WLegacy.zone(s)
}

/** Prayer plan with per-prayer switches, pre-alerts and manual minute corrections (keys written by the Adhan page). */
object PrayerPlan {
    val ALL = WLegacy.PRAYERS
    fun enabled(s: Settings, p: PrayerTime) = s.kv.bool("adhan.on.${p.name}", p == PrayerTime.FAJR || p == PrayerTime.DHUHR || p == PrayerTime.MAGHRIB)
    fun pre(s: Settings, p: PrayerTime) = s.kv.int("adhan.pre.${p.name}", 0)
    fun adj(s: Settings, p: PrayerTime) = WLegacy.adj(s, p)
    /** (prayer, epoch ms incl. correction) for today and tomorrow, sorted. */
    fun times(s: Settings, now: Long): List<Pair<PrayerTime, Long>> = WLegacy.prayerTimes(s, now)
    fun nextMain(s: Settings, now: Long) = times(s, now).firstOrNull { it.second > now && it.first in setOf(PrayerTime.FAJR, PrayerTime.SUNRISE, PrayerTime.DHUHR, PrayerTime.ASR, PrayerTime.MAGHRIB, PrayerTime.ISHA) }
}

/** Foreground playback of the user's adhan audio (or the system alarm tone), with a stop action. */
class AdhanService : Service() {
    private var mp: MediaPlayer? = null
    private var playFile: String? = null
    /** v12.4 (review H10/N1): what is playing now, so a second start for the same adhan does not restart the audio. */
    private var playingTitle: String? = null
    private val h by lazy { android.os.Handler(mainLooper) }
    private val stopper = Runnable { stopSelf() }
    private var focus: Any? = null
    companion object {
        const val CH = "adhan_play"
        fun start(ctx: Context, title: String, text: String) {
            val i = Intent(ctx, AdhanService::class.java).putExtra("title", title).putExtra("text", text)
            try { if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i) } catch (t: Throwable) { Log.w(NjApp.TAG, "adhan fgs", t); tapToPlay(ctx, title, text, i, t) }
        }
        /** review 1-L6: Android 12+ refuses a background FGS start without the exact-alarm exemption — instead of silence, a
         *  notification with «پخش اذان»; the user's tap is allowed to start the playback service. */
        private fun tapToPlay(ctx: Context, title: String, text: String, i: Intent, t: Throwable) {
            if (Build.VERSION.SDK_INT < 31 || t !is android.app.ForegroundServiceStartNotAllowedException) return
            try {
                val pi = PendingIntent.getForegroundService(ctx, 8, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                val b = Notification.Builder(ctx, Notifier.CH_PRAYER_SILENT).setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle(title).setContentText("$text — اندروید اجازهٔ پخش خودکار نداد (مجوز «هشدار دقیق»)").setAutoCancel(true)
                    .setContentIntent(pi).addAction(Notification.Action.Builder(null, "پخش اذان", pi).build()).setCategory(Notification.CATEGORY_ALARM)
                ctx.getSystemService(NotificationManager::class.java).notify(56, b.build())
                ctx.getSharedPreferences("nojum", Context.MODE_PRIVATE).edit().putLong("diag.fgsBlocked", System.currentTimeMillis()).apply()
            } catch (e: Throwable) { Log.w(NjApp.TAG, "adhan tap-to-play", e) }
        }
        fun stop(ctx: Context) { ctx.stopService(Intent(ctx, AdhanService::class.java)) }
        /** v12.0.3: plays [file] (the user's own صلوات recording) through the alarm stream, to the end. */
        fun startFile(ctx: Context, title: String, text: String, file: String) {
            val i = Intent(ctx, AdhanService::class.java).putExtra("title", title).putExtra("text", text).putExtra("file", file)
            try { if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i) } catch (t: Throwable) { Log.w(NjApp.TAG, "salawat fgs", t) }
        }
    }
    override fun onBind(i: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop") { stopSelf(); return START_NOT_STICKY }
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(android.app.NotificationChannel(CH, "پخش اذان", NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null) })
        val stopPi = PendingIntent.getService(this, 7, Intent(this, AdhanService::class.java).setAction("stop"), PendingIntent.FLAG_IMMUTABLE)
        val n = (if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CH) else @Suppress("DEPRECATION") Notification.Builder(this))
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setShowWhen(false).setWhen(0L).setContentTitle(intent?.getStringExtra("title") ?: "اذان").setContentText(intent?.getStringExtra("text") ?: "")
            .addAction(Notification.Action.Builder(null, "قطع اذان", stopPi).build()).setDeleteIntent(stopPi).setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PUBLIC)
            .also { b -> if (!DirectBootAdhan.locked(this)) try { NFont.plain(this, b, intent?.getStringExtra("title") ?: "اذان", intent?.getStringExtra("text") ?: "", "adhan") } catch (_: Throwable) {} }.build()
        try { if (Build.VERSION.SDK_INT >= 29) startForeground(55, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(55, n) } catch (t: Throwable) { Log.w(NjApp.TAG, "startForeground", t); stopSelf(); return START_NOT_STICKY }
        val title = intent?.getStringExtra("title") ?: "اذان"
        if (title == playingTitle && mp?.isPlaying == true) return START_NOT_STICKY   // duplicate start for the same alert
        playingTitle = title
        playFile = intent?.getStringExtra("file")
        play()
        return START_NOT_STICKY
    }
    private fun play() {
        // review 1-H2: before the first unlock only device-protected data is readable — sound settings come from the mirror
        val lockedBoot = DirectBootAdhan.locked(this)
        val dp = DayChange.dp(this)
        val s = if (lockedBoot) null else Notifier.settings(this)
        val vol = (s?.kv?.int("adhan.volume", 100) ?: dp.getInt("db.volume", 100)) / 100f
        val sound = s?.kv?.int("adhan.sound", 0) ?: dp.getInt("db.sound", 0)
        try {
            h.removeCallbacks(stopper)
            mp?.let { try { it.stop() } catch (_: Throwable) {}; it.release() }; mp = null
            val p = MediaPlayer()
            val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
            p.setAudioAttributes(attrs)
            try { p.setWakeMode(this, android.os.PowerManager.PARTIAL_WAKE_LOCK) } catch (_: Throwable) {}
            if (focus == null && Build.VERSION.SDK_INT >= 26) try {
                val fr = android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attrs).build()
                getSystemService(android.media.AudioManager::class.java).requestAudioFocus(fr); focus = fr } catch (_: Throwable) {}
            val f = s?.kv?.str("adhan.file", "") ?: (dp.getString("db.file", "") ?: "")
            val pf = playFile
            if (pf != null && java.io.File(pf).exists()) { p.setDataSource(pf); p.setVolume(vol, vol); p.setOnCompletionListener { stopSelf() }; p.prepare(); p.start(); mp = p; return }
            if (sound == 2 && f.startsWith("asset:")) assets.openFd(f.removePrefix("asset:")).use { fd -> p.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length) }   // v12 bundled adhans (stored uncompressed)
            else if (sound == 2 && f.isNotEmpty() && java.io.File(f).exists()) p.setDataSource(f)
            else p.setDataSource(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
            p.setVolume(vol, vol); p.setOnCompletionListener { stopSelf() }; p.prepare(); p.start(); mp = p
            if (sound != 2) h.postDelayed(stopper, 20_000)
        } catch (t: Throwable) { Log.w(NjApp.TAG, "adhan play", t); stopSelf() }
    }
    override fun onDestroy() { try { getSystemService(NotificationManager::class.java).cancel(78) } catch (_: Throwable) {}   // review 1-L7: full-screen adhan card
        h.removeCallbacks(stopper); try { mp?.stop(); mp?.release() } catch (_: Throwable) {}; mp = null; playingTitle = null
        if (Build.VERSION.SDK_INT >= 26) try { (focus as? android.media.AudioFocusRequest)?.let { getSystemService(android.media.AudioManager::class.java).abandonAudioFocusRequest(it) } } catch (_: Throwable) {}
        focus = null; super.onDestroy() }
}

/** Day / night launcher icon via two activity-aliases (opt-in). */
object IconSwitcher {
    fun apply(ctx: Context) {
        val s = Notifier.settings(ctx); val pm = ctx.packageManager
        val day = ComponentName(ctx, "ir.nojum.calendar.LauncherDay"); val night = ComponentName(ctx, "ir.nojum.calendar.LauncherNight")
        val mode = s.kv.int("icon.mode", 0)   // 0 follows the phone light/dark theme (12.0.11: mipmap-anydpi-v26 light, mipmap-night-anydpi-v26 dark), 1 dynamic day/night, 2 fixed day
        val wantDay = when (mode) { 2 -> true; 1 -> isDay(s); else -> false }
        // review L17: every component change makes the launcher reload its shortcuts. Only real changes are made: a component in
        // its manifest default state counts as that default (the 124 day aliases ship disabled, LauncherNight enabled), the new
        // alias is enabled before the old one is disabled, and on API 33+ all changes go to the system as ONE batch.
        val changes = ArrayList<Pair<ComponentName, Boolean>>()
        fun set(c: ComponentName, on: Boolean, manifestOn: Boolean = false) {
            val cur = when (pm.getComponentEnabledSetting(c)) {
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> manifestOn
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                else -> false }
            if (cur != on) changes += c to on
        }
        fun commit() {
            if (changes.isEmpty()) return
            val ordered = changes.sortedBy { if (it.second) 0 else 1 }   // enable first: never a moment with no launcher entry
            fun st(on: Boolean) = if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            if (Build.VERSION.SDK_INT >= 33) try {
                pm.setComponentEnabledSettings(ordered.map { PackageManager.ComponentEnabledSetting(it.first, st(it.second), PackageManager.DONT_KILL_APP) }); return
            } catch (t: Throwable) { Log.w(NjApp.TAG, "icon batch", t) }
            for ((c, on) in ordered) pm.setComponentEnabledSetting(c, st(on), PackageManager.DONT_KILL_APP)
        }
        try {
            if (mode == 3) {   // v6: today's day number on the launcher icon (one alias per day 1..31) — experimental: launchers may reload/move the icon daily
                val t = Providers.today.today(System.currentTimeMillis(), s.lat.toDouble(), s.lon.toDouble(), ir.nojum.calendar.gfx.ui.WLegacy.zone(s).id)
                val dn = when (s.kv.int("icon.dayCal", 0)) { 1 -> t.hijri.d; 2 -> t.gregorian.d; else -> t.jalali.d }.coerceIn(1, 31)
                val st = s.kv.int("icon.dayStyle", 0).coerceIn(0, 3)   // v12.0.9: 0 classic, 1 astrolabe night ۱۲, 2 astrolabe day ۱۲, 3 astrolabe night 12
                fun alias(style: Int, k: Int) = ComponentName(ctx, if (style == 0) "ir.nojum.calendar.LauncherD$k" else "ir.nojum.calendar.LauncherS${style}D$k")
                set(alias(st, dn), true)
                for (style in 0..3) for (k in 1..31) if (style != st || k != dn) set(alias(style, k), false)
                set(day, false); set(night, false, manifestOn = true); commit(); return
            }
            for (k in 1..31) { set(ComponentName(ctx, "ir.nojum.calendar.LauncherD$k"), false); for (style in 1..3) set(ComponentName(ctx, "ir.nojum.calendar.LauncherS${style}D$k"), false) }
            if (wantDay) { set(day, true); set(night, false, manifestOn = true) } else { set(night, true, manifestOn = true); set(day, false) }
            commit() } catch (t: Throwable) { Log.w(NjApp.TAG, "icon", t) }
    }
    fun isDay(s: Settings): Boolean = try {
        val t = Providers.today.today(System.currentTimeMillis(), s.lat.toDouble(), s.lon.toDouble(), ir.nojum.calendar.gfx.ui.WLegacy.zone(s).id)
        val z = AppZone.of(s); val n = Instant.now().atZone(z); val m = n.hour * 60 + n.minute; m in t.sunrise until t.sunset
    } catch (_: Throwable) { val h = Instant.now().atZone(AppZone.of(s)).hour; h in 6..18 }
}

/** Artwork for the extra widgets (drawn with the app's font through AndroidG2). */
object WArt {
    fun bg(g: G2, w: Float, h: Float, s: Settings) = WLegacy.baseBg(g, w, h, s)
    fun prayer(g: G2, w: Float, h: Float, s: Settings) {
        bg(g, w, h, s); val now = System.currentTimeMillis(); val z = AppZone.of(s)
        val list = PrayerPlan.times(s, now).filter { it.first in setOf(PrayerTime.FAJR, PrayerTime.SUNRISE, PrayerTime.DHUHR, PrayerTime.ASR, PrayerTime.MAGHRIB, PrayerTime.ISHA) }
        val today = list.filter { Instant.ofEpochMilli(it.second).atZone(z).toLocalDate() == Instant.ofEpochMilli(now).atZone(z).toLocalDate() }.ifEmpty { list.take(6) }
        val next = list.firstOrNull { it.second > now }
        g.text("اوقات شرعی · ${s.placeName}", w - 14f, 18f, 12f, Theme.TEXT2, 1, 1)
        if (next != null) { val m = (next.second - now) / 60000; g.text("${next.first.titleFa} تا ${Fa.d(m / 60)}:${Fa.two((m % 60).toInt())}", 14f, 18f, 12f, Theme.accent, -1, 2) }
        val cw = (w - 16f) / 6f
        for ((i, p) in today.take(6).withIndex()) {
            val x = w - 8f - (i + .5f) * cw; val t = Instant.ofEpochMilli(p.second).atZone(z); val hot = next != null && p == next
            if (hot) g.rrect(x - cw / 2 + 2f, 32f, cw - 4f, h - 40f, 14f, C.a(Theme.accent, .25f))
            g.text(p.first.titleFa, x, 32f + (h - 40f) * .32f, 11.5f, if (hot) Theme.TEXT else Theme.TEXT2, 0, 1)
            g.text(Fa.time(t.hour, t.minute), x, 32f + (h - 40f) * .7f, 15f, if (hot) Theme.accent else Theme.TEXT, 0, 2)
        }
    }
    fun moon(g: G2, w: Float, h: Float, s: Settings) {
        bg(g, w, h, s)
        val t = Providers.today.today(System.currentTimeMillis(), s.lat.toDouble(), s.lon.toDouble(), ir.nojum.calendar.gfx.ui.WLegacy.zone(s).id)
        val r = minOf(h * .34f, w * .2f)
        try { g.planet("tex/moon.webp", r + 16f, h / 2, r, 0f, t.moonIllum.toFloat(), 0f) } catch (_: Throwable) { g.circle(r + 16f, h / 2, r, 0xFFCCCCCC.toInt()) }
        g.text(t.moonPhaseName, w - 14f, h * .28f, 16f, Theme.TEXT, 1, 2)
        g.text("ماه در ${t.moonSignFa}", w - 14f, h * .52f, 13f, Theme.TEXT2, 1, 0)
        g.text(if (t.qamarDarAqrab) "⚠ قمر در عقرب" else "${Fa.d((t.moonIllum * 100).toInt())}٪ روشن · ${Fa.d(t.moonAgeDays.toInt())} روزه", w - 14f, h * .76f, 13f, if (t.qamarDarAqrab) Theme.RED else Theme.accent, 1, 1)
        if (h > 140 && s.kv.int("widget.detail", 1) >= 1) g.text("${Fa.d(t.hijri.d)} ${Fa.hMonths[t.hijri.m - 1]} · ساعت ${t.planetaryHourFa}", w - 14f, h * .92f, 11f, Theme.TEXT3, 1, 0)
    }
    fun countdown(g: G2, w: Float, h: Float, s: Settings) {
        bg(g, w, h, s)
        val z = AppZone.of(s); val off = ir.nojum.calendar.core.AppTime.offsetSec(z, java.time.Instant.now()) / 60; val today = CalMath.jdnOfMillis(System.currentTimeMillis(), off)
        val items = Personal.items(s.kv).sortedBy { Personal.daysLeft(it, today) }.filter { Personal.daysLeft(it, today) >= 0 }.take(3)
        if (items.isEmpty()) { g.text("روزشماری ثبت نشده", w / 2, h / 2, 13f, Theme.TEXT2, 0, 0); return }
        val rh = (h - 16f) / items.size
        for ((i, it) in items.withIndex()) { val y = 8f + i * rh + rh / 2; val d = Personal.daysLeft(it, today)
            g.circle(w - 18f, y, 5f, it.color); g.text(it.title, w - 30f, y, 13.5f, Theme.TEXT, 1, 1)
            g.text(if (d == 0) "امروز" else "${Fa.d(d)} روز", 14f, y, 15f, it.color, -1, 2) }
    }
    fun clockDate(g: G2, w: Float, h: Float, s: Settings) {
        val t = Providers.today.today(System.currentTimeMillis(), s.lat.toDouble(), s.lon.toDouble(), ir.nojum.calendar.gfx.ui.WLegacy.zone(s).id)
        val det = s.kv.int("widget.detail", 1)
        g.text("${Fa.weekdays[t.weekday]} ${Fa.d(t.jalali.d)} ${Fa.months[t.jalali.m - 1]} ${Fa.d(t.jalali.y)}", w / 2, h * (if (det >= 1) .22f else .32f), 16f, if (t.isHolidayToday) Theme.RED else Theme.TEXT, 0, 2)
        g.text("${Fa.d(t.hijri.d)} ${Fa.hMonths[t.hijri.m - 1]} · ${Fa.d(t.gregorian.d)} ${Fa.gMonths[t.gregorian.m - 1]}", w / 2, h * (if (det >= 1) .5f else .72f), 12f, Theme.TEXT2, 0, 0)
        // 13.2.2: the Moon/day line alone; occasions on their own complete line(s) below (were glued to it and cut at 28 characters)
        if (det >= 1) { g.text("ماه در ${t.moonSignFa}${if (t.qamarDarAqrab) " (عقرب)" else ""} · روز ${t.saadNahsFa}", w / 2, h * .68f, 10.5f, if (t.qamarDarAqrab) Theme.RED else Theme.TEXT3, 0, 0)
            val items = ir.nojum.calendar.gfx.ui.OccLines.items(t.occasions, withAstro = true); val top = h * .68f + 9f
            ir.nojum.calendar.gfx.ui.OccLines.block(g, items, w - 12f, top, w - 24f, h - 2f - top, 10.5f, Theme.TEXT3, Theme.RED) { s0, _, yy, z, c -> g.text(s0, w / 2, yy, z, c, 0, 0) } }
    }
}

/** Base for bitmap widgets. */
abstract class ArtWidget : AppWidgetProvider() {
    abstract val defW: Int; abstract val defH: Int
    abstract fun paint(g: G2, w: Float, h: Float, s: Settings)
    /** #73: in-app previews (configuration screen) — the home-screen widget gets its time from a TextClock, the preview must draw it. */
    open fun previewPaint(g: G2, w: Float, h: Float, s: Settings) = paint(g, w, h, s)
    open fun views(ctx: Context, bmp: Bitmap): RemoteViews { val rv = RemoteViews(ctx.packageName, R.layout.widget_date); rv.setImageViewBitmap(R.id.widget_image, bmp)
        rv.setOnClickPendingIntent(R.id.widget_image, PendingIntent.getActivity(ctx, 2, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)); return rv }
    /** v12.0.6: per-widget settings available to the RemoteViews builder (clock styles). */
    open fun views2(ctx: Context, bmp: Bitmap, s: Settings, wDp: Float, hDp: Float): RemoteViews = views(ctx, bmp)
    /** v12.4 (review N5): every input that lives only in the RemoteViews (TextClock format, seconds, colours, style) must change the
     *  skip signature, or a settings toggle never reaches the launcher while the artwork stays the same. */
    open fun rvKey(ctx: Context, s: Settings): Int { val g = Notifier.settings(ctx).kv
        return (if (g.bool("sec.widget", false)) 1 else 0) + (if (g.bool("fmt.h12", false)) 2 else 0) + 4 * s.kv.int("widget.tap", 0) }
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) { for (id in ids) forget(id); Notifier.async(this, ctx) { for (id in ids) draw(ctx, mgr, id) } }
    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, id: Int, o: android.os.Bundle?) { forget(id); Notifier.async(this, ctx) { draw(ctx, mgr, id) } }
    fun draw(ctx: Context, mgr: AppWidgetManager, id: Int) { Notifier.rendering { drawLocked(ctx, mgr, id) } }   // review M10: one render at a time
    private fun drawLocked(ctx: Context, mgr: AppWidgetManager, id: Int) {
        try {
            lastCtx = ctx.applicationContext
            val base = Notifier.prefs(ctx); val s = Settings(WidgetKV(base.kv, id)); val o = mgr.getAppWidgetOptions(id)
            val (wDp, hDp) = WSize.of(ctx, o, defW, defH)
            val d0 = ctx.resources.displayMetrics.density
            WStyle.sysNight = SysNight.isNight(ctx)   // 13.2.2: the system mode (re-rendered on a day/night switch by Notifier «uimode»)
            // v13.1 / 13.2.1: M3 widget corners = the launcher's radius on Android 12+ (outer and inner); 28 dp fallback below 12 (WStyle)
            if (android.os.Build.VERSION.SDK_INT >= 31) try {
                WStyle.sysRadius = ctx.resources.getDimension(android.R.dimen.system_app_widget_background_radius) / d0
                WStyle.sysInner = ctx.resources.getDimension(android.R.dimen.system_app_widget_inner_radius) / d0 } catch (_: Throwable) {}
            // 13.2.1: size-mapped RemoteViews on Android 12+ — one rendering per size the launcher reports (at most 3), so a resize or a
            // rotation shows a layout drawn for that size at once. The pixel budget (1.5 MP, review M9) is shared by all renderings.
            val sizes: List<Pair<Int, Int>> = run {
                val l = ArrayList<Pair<Int, Int>>(); l += wDp to hDp
                if (android.os.Build.VERSION.SDK_INT >= 31) try {
                    @Suppress("DEPRECATION") val sz = o.getParcelableArrayList<android.util.SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
                    sz?.forEach { f -> val p = f.width.toInt().coerceIn(80, 640) to f.height.toInt().coerceIn(40, 640); if (l.none { it == p } && l.size < 3) l += p }
                } catch (_: Throwable) {}
                l }
            val budget = 1_500_000f / sizes.size
            fun render(w0: Int, h0: Int): Triple<Bitmap, String, RemoteViews> {
                val d = minOf(d0, kotlin.math.sqrt(budget / (w0.toFloat() * h0.toFloat()).coerceAtLeast(1f)))
                val bmp = Bitmap.createBitmap((w0 * d).toInt().coerceAtLeast(1), (h0 * d).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888); val c = Canvas(bmp); c.scale(d, d)
                val spoken = AndroidG2.collectingText { FontManager.withWidgetFont(ctx, WStyle.font(s)) { WStyle.themed(s, this is W9) { paint(AndroidG2(ctx, c, d, w0.toFloat(), h0.toFloat()), w0.toFloat(), h0.toFloat(), s) } } }.second
                val rv = views2(ctx, bmp, s, w0.toFloat(), h0.toFloat())   // review N6: the real dp size, not the downscaled bitmap's
                decorate(ctx, rv, s, id, h0.toFloat(), spoken)
                return Triple(bmp, spoken, rv)
            }
            val main = render(wDp, hDp)
            val extra = if (sizes.size > 1) sizes.drop(1).map { (w, h) -> (w to h) to render(w, h) } else emptyList()
            val rv = if (android.os.Build.VERSION.SDK_INT >= 31 && extra.isNotEmpty())
                RemoteViews(LinkedHashMap<android.util.SizeF, RemoteViews>().apply { put(android.util.SizeF(wDp.toFloat(), hDp.toFloat()), main.third); extra.forEach { (k, v) -> put(android.util.SizeF(k.first.toFloat(), k.second.toFloat()), v.third) } })
                else main.third
            // v12.2 battery (M9): identical pixels + same tap config → no RemoteViews IPC / launcher redraw
            var sig = 0
            for (bmp in listOf(main.first) + extra.map { it.second.first }) { val px = IntArray(bmp.width * bmp.height); bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
                sig = 31 * (31 * sig + px.contentHashCode()) + (bmp.width * 13 + bmp.height) }
            sig = 31 * (31 * sig + rvKey(ctx, s)) + main.second.hashCode()
            if (drawn[id] == sig) { main.first.recycle(); extra.forEach { it.second.first.recycle() }; return }
            mgr.updateAppWidget(id, rv); drawn[id] = sig
        } catch (t: Throwable) { Log.e(NjApp.TAG, "widget ${javaClass.simpleName}", t) }
    }
    /** Description, tap action and the 48 dp refresh button, applied to every size's RemoteViews. */
    private fun decorate(ctx: Context, rv: RemoteViews, s: Settings, id: Int, hDp: Float, spoken: String) {
        // review L3: TalkBack reads the date/time/prayer text actually drawn into the bitmap (the clock widgets' TextClock speaks itself)
        try { rv.setContentDescription(R.id.widget_image, spoken.ifEmpty { ctx.getString(R.string.app_name) }) } catch (_: Throwable) {}
        // v12: per-widget tap action (configuration screen)
        when (s.kv.int("widget.tap", 0)) {
            1, 2 -> rv.setOnClickPendingIntent(R.id.widget_image, PendingIntent.getActivity(ctx, 9000 + id, Intent(ctx, MainActivity::class.java).putExtra("open", if (s.kv.int("widget.tap", 0) == 1) "month" else "prayer")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            3 -> rv.setOnClickPendingIntent(R.id.widget_image, PendingIntent.getBroadcast(ctx, 9500 + id, Intent("ir.nojum.calendar.NOOP").setPackage(ctx.packageName), PendingIntent.FLAG_IMMUTABLE))
        }
        // #87: refresh button (every ArtWidget layout carries @id/w_refresh) → DailyReceiver REFRESH → widgets + notification now
        // v13.1: refresh button readable on every scheme; hidden on widgets too short to keep its corner free
        try { val light = WStyle.isLight(s, this is W9); val ic = if (!WStyle.bg(s)) -1 else if (light) 0xFF3C4058.toInt() else 0xFFE8EAF4.toInt()
            rv.setInt(R.id.w_refresh, "setColorFilter", ic); rv.setInt(R.id.w_refresh, "setImageAlpha", 230)
            rv.setViewVisibility(R.id.w_refresh, if (hDp >= ir.nojum.calendar.gfx.ui.WidgetsV9.REFRESH_MIN_H) android.view.View.VISIBLE else android.view.View.GONE) } catch (_: Throwable) {}
        try { rv.setOnClickPendingIntent(R.id.w_refresh, PendingIntent.getBroadcast(ctx, 9800, Intent(Notifier.ACTION_REFRESH).setClass(ctx, DailyReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)) } catch (_: Throwable) {}
    }
    companion object {
        /** last posted content signature per widget id (process lifetime; a new process always posts once) */
        private val drawn = java.util.concurrent.ConcurrentHashMap<Int, Int>()
        fun forget(id: Int) { drawn.remove(id) }
        fun updateClasses(ctx: Context, l: List<Class<out ArtWidget>>) {
            val mgr = AppWidgetManager.getInstance(ctx); lastCtx = ctx.applicationContext
            for (cls in l) { val ids = mgr.getAppWidgetIds(ComponentName(ctx, cls)); if (ids.isEmpty()) continue; val w = cls.getDeclaredConstructor().newInstance(); for (id in ids) w.draw(ctx, mgr, id) }
        }
        @Volatile var lastCtx: Context? = null
        fun updateAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx); lastCtx = ctx.applicationContext
            for (cls in listOf(PrayerWidget::class.java, MoonWidget::class.java, CountdownWidget::class.java, ClockWidget::class.java, W12Clock::class.java, AstroWidget::class.java, TripleWidget::class.java, WeatherWidget::class.java) + W9.ALL) {
                val ids = mgr.getAppWidgetIds(ComponentName(ctx, cls)); if (ids.isEmpty()) continue
                val w = cls.getDeclaredConstructor().newInstance(); for (id in ids) w.draw(ctx, mgr, id)
            }
        }
    }
}
class PrayerWidget : ArtWidget() { override val defW = 320; override val defH = 110; override fun paint(g: G2, w: Float, h: Float, s: Settings) = WArt5.prayer(g, w, h, s) }
class MoonWidget : ArtWidget() { override val defW = 250; override val defH = 110; override fun paint(g: G2, w: Float, h: Float, s: Settings) = WArt5.moon(g, w, h, s) }
class CountdownWidget : ArtWidget() { override val defW = 250; override val defH = 120; override fun paint(g: G2, w: Float, h: Float, s: Settings) = WArt5.countdown(g, w, h, s) }
/** Live clock (system TextClock, so it ticks without waking the app) over the app-font date artwork. */
class ClockWidget : ArtWidget() {
    override val defW = 300; override val defH = 150
    override fun paint(g: G2, w: Float, h: Float, s: Settings) { WArt.bg(g, w, h, s); g.save(); g.translate(0f, h * .52f); WArt5.clockDate(g, w, h * .48f, s); g.restore() }
    override fun previewPaint(g: G2, w: Float, h: Float, s: Settings) { paint(g, w, h, s)
        val tz = ir.nojum.calendar.gfx.ui.WLegacy.zone(s).id
        val txt = ir.nojum.calendar.gfx.ui.WClock12.timeText(s, System.currentTimeMillis(), java.time.ZoneId.of(tz))
        g.textFit(txt, w / 2, h * .26f, w - 24f, kotlin.math.min(46f, h * .36f), ir.nojum.calendar.gfx.ui.Theme.TEXT, 0, 1) }
    override fun views(ctx: Context, bmp: Bitmap): RemoteViews { val rv = RemoteViews(ctx.packageName, R.layout.widget_clock); rv.setImageViewBitmap(R.id.widget_image, bmp)
        // v12.0.4 «نمایش ثانیه › ویجت‌ها»: TextClock ticks inside the launcher, the app is never woken for it
        val sec = Notifier.settings(ctx).kv.bool("sec.widget", false); val h12 = Notifier.settings(ctx).kv.bool("fmt.h12", false)
        val f = (if (h12) "h:mm" else "HH:mm") + (if (sec) ":ss" else "")
        rv.setCharSequence(R.id.widget_clock, "setFormat24Hour", f); rv.setCharSequence(R.id.widget_clock, "setFormat12Hour", f)
        rv.setTextViewTextSize(R.id.widget_clock, android.util.TypedValue.COMPLEX_UNIT_SP, if (sec) 38f else 46f)
        // #81: the clock digits follow the widget theme (was a fixed near-white → invisible on the light card)
        rv.setTextColor(R.id.widget_clock, Notifier.settings(ctx).let { s -> ir.nojum.calendar.gfx.ui.WStyle.themed(s) { ir.nojum.calendar.gfx.ui.Theme.TEXT } } or 0xFF000000.toInt())
        rv.setOnClickPendingIntent(R.id.widget_image, PendingIntent.getActivity(ctx, 3, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)); return rv }
}

/**
 * v12.0.6 NEXT_BATCH item 9: «ساعت و تاریخ (۸ سبک)». The artwork (dial, date, prayer row, moon) is a bitmap redrawn only by the
 * midnight refresh / alarms / a non-waking refresh at prayer times; the TIME is a system TextClock (digital styles) or AnalogClock
 * (analog styles, vector hands; second hand via AnalogClock.setSecondHand on Android 12+ only when the user turns seconds on).
 * Nothing here runs every second or every minute.
 */
class W12Clock : ArtWidget() {
    override val defW = 300; override val defH = 170
    override fun paint(g: G2, w: Float, h: Float, s: Settings) {
        val tz = ir.nojum.calendar.gfx.ui.WLegacy.zone(s).id; val now = System.currentTimeMillis()
        val t = ir.nojum.calendar.gfx.data.Providers.today.today(now, s.lat.toDouble(), s.lon.toDouble(), tz)
        ir.nojum.calendar.gfx.ui.WClock12.paint(g, w, h, s, t, now, java.time.ZoneId.of(tz), false)
    }
    override fun previewPaint(g: G2, w: Float, h: Float, s: Settings) {
        val tz = ir.nojum.calendar.gfx.ui.WLegacy.zone(s).id; val now = System.currentTimeMillis()
        val t = ir.nojum.calendar.gfx.data.Providers.today.today(now, s.lat.toDouble(), s.lon.toDouble(), tz)
        ir.nojum.calendar.gfx.ui.WClock12.paint(g, w, h, s, t, now, java.time.ZoneId.of(tz), true)
    }
    override fun rvKey(ctx: Context, s: Settings): Int { val W = ir.nojum.calendar.gfx.ui.WClock12
        return super.rvKey(ctx, s) * 31 + W.style(s) * 7 + (if (W.seconds(s)) 1 else 0) }
    override fun views2(ctx: Context, bmp: Bitmap, s: Settings, wDp: Float, hDp: Float): RemoteViews {
        val W = ir.nojum.calendar.gfx.ui.WClock12; val st = W.style(s)
        val col = ir.nojum.calendar.gfx.ui.WStyle.themed(s) { ir.nojum.calendar.gfx.ui.Theme.TEXT } or 0xFF000000.toInt()   // #81: never transparent
        val acc = ir.nojum.calendar.gfx.ui.WStyle.themed(s) { ir.nojum.calendar.gfx.ui.Theme.accent } or 0xFF000000.toInt()
        val rv: RemoteViews
        if (st <= 1) {
            rv = RemoteViews(ctx.packageName, if (st == 0) R.layout.c12_analog_classic else R.layout.c12_analog_astro)
            if (Build.VERSION.SDK_INT >= 31) try {
                rv.setIcon(R.id.c_analog, "setSecondHand", if (W.seconds(s)) android.graphics.drawable.Icon.createWithResource(ctx, if (st == 0) R.drawable.c12_classic_s else R.drawable.c12_astro_s) else null)
                if (st == 0) { // classic hands follow the light/dark content colour (the vector default is the dark ink)
                    rv.setIcon(R.id.c_analog, "setHourHand", android.graphics.drawable.Icon.createWithResource(ctx, R.drawable.c12_classic_h).setTint(col))
                    rv.setIcon(R.id.c_analog, "setMinuteHand", android.graphics.drawable.Icon.createWithResource(ctx, R.drawable.c12_classic_m).setTint(col)) }
            } catch (t: Throwable) { Log.w(NjApp.TAG, "analog hands", t) }
        } else {
            val lay = when (st) { 2 -> R.layout.c12_digital_2; 3 -> R.layout.c12_digital_3; 4 -> R.layout.c12_digital_4; 5 -> R.layout.c12_digital_5; 6 -> R.layout.c12_digital_6; else -> R.layout.c12_digital_7 }
            rv = RemoteViews(ctx.packageName, lay)
            if (st == 7) { val half = hDp * (W.timeBot(7) - W.timeTop(7)) / 2; val sz = W.timeSize(wDp - 16f, half, 2)
                for ((id, part, c) in listOf(Triple(R.id.c_hh, 1, col), Triple(R.id.c_mm, 2, acc))) { val f = W.pattern(s, part)
                    rv.setCharSequence(id, "setFormat24Hour", f); rv.setCharSequence(id, "setFormat12Hour", f)
                    rv.setTextViewTextSize(id, android.util.TypedValue.COMPLEX_UNIT_DIP, sz); rv.setTextColor(id, c) } }
            else { val f = W.pattern(s); val sz = W.timeSize(wDp - 16f, hDp * (W.timeBot(st) - W.timeTop(st)), f.length)
                rv.setCharSequence(R.id.c_time, "setFormat24Hour", f); rv.setCharSequence(R.id.c_time, "setFormat12Hour", f)
                rv.setTextViewTextSize(R.id.c_time, android.util.TypedValue.COMPLEX_UNIT_DIP, sz); rv.setTextColor(R.id.c_time, col) }
        }
        rv.setImageViewBitmap(R.id.widget_image, bmp)
        rv.setOnClickPendingIntent(R.id.widget_image, PendingIntent.getActivity(ctx, 4, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        return rv
    }
}

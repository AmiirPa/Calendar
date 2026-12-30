package ir.nojum.calendar.app

import android.app.Activity
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import android.widget.RemoteViews
import ir.nojum.calendar.R
import ir.nojum.calendar.gfx.ui.*

/** v6 Android glue: device calendar, sensors, backup buffer, notification styles. */
object V6Android {
    @Volatile var tilt: FloatArray? = null
    @Volatile var pendingBackup = ""
    fun install(ctx: Context) {
        val app = ctx.applicationContext
        V6Hooks.tilt = { tilt }
        V6Hooks.calendarAllowed = { Build.VERSION.SDK_INT < 23 || app.checkSelfPermission(android.Manifest.permission.READ_CALENDAR) == android.content.pm.PackageManager.PERMISSION_GRANTED }
        V6Hooks.deviceEvents = { from, to -> deviceEvents(app, from, to) }
        HomeHooks.aod   // touch
    }
    /** Every visible event of every device calendar (Google, Samsung, Exchange…) overlapping [from, to). Read-only. */
    fun deviceEvents(ctx: Context, from: Long, to: Long): List<V6Hooks.DevEvent> {
        if (V6Hooks.calendarAllowed?.invoke() != true) return emptyList()
        val out = ArrayList<V6Hooks.DevEvent>()
        try {
            val b = android.provider.CalendarContract.Instances.CONTENT_URI.buildUpon(); android.content.ContentUris.appendId(b, from); android.content.ContentUris.appendId(b, to)
            val proj = arrayOf(android.provider.CalendarContract.Instances.BEGIN, android.provider.CalendarContract.Instances.END, android.provider.CalendarContract.Instances.TITLE,
                android.provider.CalendarContract.Instances.CALENDAR_DISPLAY_NAME, android.provider.CalendarContract.Instances.ALL_DAY, android.provider.CalendarContract.Instances.DISPLAY_COLOR)
            ctx.contentResolver.query(b.build(), proj, null, null, android.provider.CalendarContract.Instances.BEGIN + " ASC")?.use { c ->
                while (c.moveToNext() && out.size < 60) out += V6Hooks.DevEvent(c.getLong(0), c.getLong(1), c.getString(2) ?: "", c.getString(3) ?: "", c.getInt(4) == 1, c.getInt(5)) }
        } catch (t: Throwable) { Log.w(NjApp.TAG, "calendar", t) }
        return out
    }
    fun bindNight(ctx: Context) { val app = ctx.applicationContext
        NotifArt6.sysNight = { (android.content.res.Resources.getSystem().configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES } }
    /** v8: user's order of the notification items ("n6.date,n6.prayer,…") and connected/separate grouping. */
    private val ITEMS = listOf("n6.date", "n6.events", "n6.prayer", "n6.qamar")
    fun sortKey(kv: KV, item: String): String { val saved = kv.str("n6.order", "").split(',').filter { it in ITEMS }; val o = saved + ITEMS.filter { it !in saved }
        return "nj" + ('a' + o.indexOf(item).coerceAtLeast(0)) }
    fun applyGroup(b: Notification.Builder, kv: KV, item: String) {
        b.setSortKey(sortKey(kv, item))
        if (kv.int("n6.group", 0) == 1) b.setGroup("nojum.all") else b.setGroup("nojum.$item")
    }
    fun style(kv: KV, holiday: Boolean = false): NotifArt6.St {
        val night = NotifArt6.darkOf(kv.int("n6.dark", 2))
        return NotifArt6.St(kv.int("n6.style", 0), kv.int("notif.align", 0), NotifArt6.sizeOf(kv.int("notif.size", 1)), Theme.accent, night, holiday, kv.bool("n6.mark", false))
    }
}

/** v6 notifications besides the date: today's events, prayer times in aligned columns, Qamar dar Aqrab + sa'd/nahs. */
object Notif6 {
    const val CH_EVENTS = "n6_events"; const val CH_PRAYER = "n6_prayer"; const val CH_QAMAR = "n6_qamar"
    const val ID_EVENTS = 21; const val ID_PRAYER = 22; const val ID_QAMAR = 23
    private fun channels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_EVENTS, "مناسبت‌های امروز", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        nm.createNotificationChannel(NotificationChannel(CH_PRAYER, "اوقات شرعی امروز (ستونی)", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        nm.createNotificationChannel(NotificationChannel(CH_QAMAR, "قمر در عقرب و سعد و نحس", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
    }
    private fun feat() = try { Class.forName("ir.nojum.calendar.gfx.ui.feat.FeatureIndex"); true } catch (_: Throwable) { false }

    fun showAll(ctx: Context) {
        val s = Notifier.prefs(ctx); val kv = s.kv; val nm = ctx.getSystemService(NotificationManager::class.java)
        if (!Notifier.notifAllowed(ctx)) return
        V6Android.bindNight(ctx)
        // v12.0.3: at most ONE persistent Nojum notification — with the standard date notification (default) or the merged card, the
        // separate v6 cards (prayer columns / events / qamar) are never posted
        if (ir.nojum.calendar.gfx.ui.Notif13.mergedCard(kv)) {   // v8 merged card: everything lives in the date notification
            nm.cancel(ID_PRAYER); nm.cancel(ID_EVENTS); nm.cancel(ID_QAMAR); feat(); V6Hooks.prepare?.invoke(s); scheduleNext(ctx, kv, true); return }
        channels(ctx); feat(); V6Hooks.prepare?.invoke(s); V6Android.install(ctx)
        val st = V6Android.style(kv); val d = ctx.resources.displayMetrics.density
        val wDp = (ctx.resources.displayMetrics.widthPixels / d - 56f).coerceIn(220f, 460f)
        val now = System.currentTimeMillis(); val z = AppZone.of(s); val off = z.rules.getOffset(java.time.Instant.ofEpochMilli(now)).totalSeconds / 60
        val jdn = ir.nojum.calendar.cal.CalMath.jdnOfMillis(now, off)
        fun post(id: Int, ch: String, title: String, text: String, hS: Float, hB: Float, ongoing: Boolean, item: String = "", draw: (G2, Float, Float) -> Unit) {
            val small = Notifier.art(ctx, (wDp * d).toInt(), (hS * d).toInt()) { g -> draw(g, wDp, hS) }
            val big = Notifier.art(ctx, (wDp * d).toInt(), (hB * d).toInt()) { g -> draw(g, wDp, hB) }
            val rv = RemoteViews(ctx.packageName, R.layout.notif_body); rv.setImageViewBitmap(R.id.notif_image, small)
            val rb = RemoteViews(ctx.packageName, R.layout.notif_body); rb.setImageViewBitmap(R.id.notif_image, big)
            val open = PendingIntent.getActivity(ctx, id, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val b = (if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, ch) else @Suppress("DEPRECATION") Notification.Builder(ctx))
                .setSmallIcon(Notifier.appIcon(ctx))   /* #104: only ID_TODAY carries the day number */.setContentTitle(NFont.dig(kv, title)).setContentText(NFont.dig(kv, text))
                .setOngoing(ongoing).setShowWhen(false).setWhen(0L).setOnlyAlertOnce(true).setContentIntent(open).setColor(Theme.accent)
                .setVisibility(if (kv.bool("notif.lock", true)) Notification.VISIBILITY_PUBLIC else Notification.VISIBILITY_PRIVATE)
            if (item.isNotEmpty()) V6Android.applyGroup(b, kv, item)
            if (kv.int("n6.render", 0) == 0) b.setStyle(Notification.DecoratedCustomViewStyle()).setCustomContentView(rv).setCustomBigContentView(rb)
            else NFont.plain(ctx, b, title, text)   // #103: was BigTextStyle (system font)
            nm.notify(id, b.build())
        }
        // prayer columns
        if (kv.bool("n6.prayer", true)) try {
            val (cols, next) = V6Hooks.prayers?.invoke(kv) ?: (emptyList<Pair<String, String>>() to -1)
            if (cols.isNotEmpty()) {
                val nextTxt = if (next >= 0 && kv.bool("n6.countdown", true)) "بعدی: ${cols[next].first} ${cols[next].second}" else "اوقات شرعی امروز"
                val text = cols.joinToString("  │  ") { "${it.first} ${it.second}" }
                post(ID_PRAYER, CH_PRAYER, DateFmt.digits(nextTxt), DateFmt.digits(text), NotifArt6.prayerHeight(st.size, cols.size, false), NotifArt6.prayerHeight(st.size, cols.size, true), false, "n6.prayer") { g, w, h ->
                    NotifArt6.prayers(g, w, h, st, cols.map { DateFmt.digits(it.first) to DateFmt.digits(it.second) }, next, if (h > 80f) DateFmt.digits("$nextTxt · به افق ${s.placeName}") else "") }
            }
        } catch (t: Throwable) { Log.w(NjApp.TAG, "n6 prayer", t) } else nm.cancel(ID_PRAYER)
        // events
        if (kv.bool("n6.events", false)) try {
            val ev = V6Hooks.events?.invoke(kv, jdn) ?: emptyList()
            if (ev.isNotEmpty()) post(ID_EVENTS, CH_EVENTS, "مناسبت‌های امروز", ev.joinToString(" · ") { it.first }, NotifArt6.listHeight(st.size, 1), NotifArt6.listHeight(st.size, ev.size.coerceAtMost(6)), false, "n6.events") { g, w, h ->
                NotifArt6.list(g, w, h, st, "مناسبت‌های امروز", ev.take(((h - 32f * st.size) / (21f * st.size)).toInt().coerceAtLeast(1)).map { DateFmt.digits(it.first) to it.second }, "bell") }
            else nm.cancel(ID_EVENTS)
        } catch (t: Throwable) { Log.w(NjApp.TAG, "n6 events", t) } else nm.cancel(ID_EVENTS)
        // qamar + sa'd/nahs
        if (kv.bool("n6.qamar", false)) try {
            val rows = V6Hooks.qamar?.invoke(kv) ?: emptyList()
            if (rows.isNotEmpty()) post(ID_QAMAR, CH_QAMAR, rows.first().first, rows.drop(1).joinToString(" · ") { it.first }, NotifArt6.listHeight(st.size, 1), NotifArt6.listHeight(st.size, rows.size), false, "n6.qamar") { g, w, h ->
                NotifArt6.list(g, w, h, st, "قمر در عقرب و سعد و نحس", rows.take(((h - 32f * st.size) / (21f * st.size)).toInt().coerceAtLeast(1)).map { DateFmt.digits(it.first) to it.second }, "moon") }
        } catch (t: Throwable) { Log.w(NjApp.TAG, "n6 qamar", t) } else nm.cancel(ID_QAMAR)
        scheduleNext(ctx, kv)
    }
    /** Redraw at the next prayer time / planetary-hour boundary (inexact while-idle: no exact-alarm permission needed). */
    fun scheduleNext(ctx: Context, kv: KV, merged: Boolean = false) {
        if (!merged && !kv.bool("n6.prayer", true) && !kv.bool("n6.qamar", false)) return
        var at = try { V6Hooks.nextChange?.invoke(kv) } catch (_: Throwable) { null } ?: (System.currentTimeMillis() + 3_600_000L)
        // v12.0.3: also wake at the next (adjusted) prayer time the notification counts down to, so the countdown rolls over on time
        try { val s = Notifier.settings(ctx); val now = System.currentTimeMillis()
            PrayerPlan.times(s, now).firstOrNull { it.second - now >= 30_000L }?.let { at = minOf(at, it.second - 25_000L) } } catch (_: Throwable) {}
        // v8 update interval: 0 = only at prayer / planetary-hour changes (lightest), 1 = every 15 min, 2 = every 5 min (inexact, no wakelock)
        when (kv.int("n8.every", 0)) { 1 -> at = minOf(at, System.currentTimeMillis() + 15 * 60_000L); 2 -> at = minOf(at, System.currentTimeMillis() + 15 * 60_000L) }   /* v12.2: never more often than 15 min (non-waking) */
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(ctx, 31, Intent(ctx, Notif6Receiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        try { am.setAndAllowWhileIdle(AlarmManager.RTC, at + 5000, pi) } catch (t: Throwable) { Log.w(NjApp.TAG, "n6 alarm", t) }
    }
}

class Notif6Receiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) { Notifier.async(this, ctx) { Notifier.showToday(ctx); Notif6.showAll(ctx) } }
}

/** Rich Always-On-Display: clock, three dates, Moon, next prayer, events. Over the lock screen, black, dimmed, burn-in shift. */
class AodActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        @Suppress("DEPRECATION") window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_FULLSCREEN)
        window.attributes = window.attributes.apply { screenBrightness = 0.08f }
        val s = Notifier.prefs(this)
        try { Class.forName("ir.nojum.calendar.gfx.ui.feat.FeatureIndex") } catch (_: Throwable) {}
        V6Hooks.prepare?.invoke(s)
        val surf = object : UiSurface {
            var w = 0f; var h = 0f
            override fun layout(wDp: Float, hDp: Float, top: Float, bottom: Float) { w = wDp; h = hDp }
            override fun draw(g: G2) { HomeHooks.aod?.invoke(g, w, h, s.kv) ?: g.rect(0f, 0f, w, h, 0xFF000000.toInt()) }
            override fun touch(e: TouchEvent): Boolean { if (e.type == Ev.UP) finish(); return true }
            override fun back(): Boolean { finish(); return true }
        }
        val v = UiHostView(this, surf, false)
        setContentView(v)
        // review L20: the screen is never kept lit forever — on battery it closes after «aod.minutes» (default 10), while charging
        // after «aod.minutesCharging» (default 60); unplugging restarts the shorter battery limit
        limitKv = s.kv; armTimeout()
        try { val f = android.content.IntentFilter().apply { addAction(android.content.Intent.ACTION_POWER_CONNECTED); addAction(android.content.Intent.ACTION_POWER_DISCONNECTED) }
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(power, f, Context.RECEIVER_NOT_EXPORTED) else registerReceiver(power, f); powerReg = true } catch (_: Throwable) {}
    }
    private var limitKv: KV? = null
    private val h = android.os.Handler(android.os.Looper.getMainLooper())
    private val end = Runnable { try { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) } catch (_: Throwable) {}; finish() }
    private var powerReg = false
    private val power = object : BroadcastReceiver() { override fun onReceive(c: Context, i: android.content.Intent) { armTimeout() } }
    private fun charging(): Boolean = try { (getSystemService(Context.BATTERY_SERVICE) as android.os.BatteryManager).isCharging } catch (_: Throwable) { false }
    private fun armTimeout() {
        val kv = limitKv
        val min = if (charging()) (kv?.int("aod.minutesCharging", 60) ?: 60) else (kv?.int("aod.minutes", 10) ?: 10)
        h.removeCallbacks(end); h.postDelayed(end, min.coerceIn(1, 24 * 60) * 60_000L)
    }
    override fun onDestroy() { h.removeCallbacks(end); if (powerReg) try { unregisterReceiver(power) } catch (_: Throwable) {}; powerReg = false; super.onDestroy() }
}

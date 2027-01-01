package ir.nojum.calendar.app

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log
import ir.nojum.calendar.gfx.ui.DayMath

/**
 * v9 day-change + restart engine (release blockers: date not updating after 00:00, nothing after reboot).
 *  - One exact, silent wake-up per day: setExactAndAllowWhileIdle(RTC_WAKEUP) at local 00:00:05 (never setAlarmClock → no alarm icon).
 *    If exact alarms are denied: setAndAllowWhileIdle + a prompt in Diagnostics. A second inexact safety alarm at 00:01:30.
 *  - Optional Hijri day change at Maghrib (cal.hijriMaghrib): one more silent alarm at today's Maghrib.
 *  - Re-posted on BOOT_COMPLETED / LOCKED_BOOT_COMPLETED / QUICKBOOT / MY_PACKAGE_REPLACED / TIME_SET / TIMEZONE_CHANGED / DATE_CHANGED /
 *    LOCALE_CHANGED and when the process starts. Everything is idempotent (same notification id, same PendingIntent request codes).
 *  - While the process is alive: DATE_CHANGED + SCREEN_ON/USER_PRESENT (checks only whether the local day changed).
 */
object DayChange {
    const val ACTION_MIDNIGHT = "ir.nojum.calendar.MIDNIGHT"
    private const val RC_MID = 10; private const val RC_SAFE = 12; private const val RC_MAGHRIB = 13
    fun sp(ctx: Context) = ctx.getSharedPreferences("nojum", Context.MODE_PRIVATE)
    /** Device-protected copy of the few prefs needed before the first unlock (direct boot). */
    fun dp(ctx: Context) = (if (Build.VERSION.SDK_INT >= 24) ctx.createDeviceProtectedStorageContext() else ctx).getSharedPreferences("nojum_dp", Context.MODE_PRIVATE)

    fun canExact(ctx: Context): Boolean { val am = ctx.getSystemService(AlarmManager::class.java); return Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms() }

    private fun pi(ctx: Context, rc: Int, action: String) = PendingIntent.getBroadcast(ctx, rc, Intent(ctx, DailyReceiver::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /** Schedules the next local midnight (+5 s) exactly, a safety alarm at +90 s, and (optionally) today's Maghrib. Idempotent. */
    fun schedule(ctx: Context, zoneId: String, maghribMs: Long = -1L, hijriAtMaghrib: Boolean = false) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val now = System.currentTimeMillis()
        val next = DayMath.nextMidnight(now, zoneId) + 5_000L
        val exact = canExact(ctx)
        try { if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi(ctx, RC_MID, ACTION_MIDNIGHT)) else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi(ctx, RC_MID, ACTION_MIDNIGHT)) }
        catch (e: SecurityException) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi(ctx, RC_MID, ACTION_MIDNIGHT)) }
        try { am.set(AlarmManager.RTC, next + 85_000L, pi(ctx, RC_SAFE, ACTION_MIDNIGHT)) } catch (_: Throwable) {}   // v12.2: safety pass never wakes the phone (runs at its next wake)
        if (hijriAtMaghrib && maghribMs > now) try { if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, maghribMs + 5_000L, pi(ctx, RC_MAGHRIB, ACTION_MIDNIGHT)) else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, maghribMs + 5_000L, pi(ctx, RC_MAGHRIB, ACTION_MIDNIGHT)) } catch (_: Throwable) {}
        else am.cancel(pi(ctx, RC_MAGHRIB, ACTION_MIDNIGHT))
        sp(ctx).edit().putLong("diag.nextMidnight", next).putBoolean("diag.exact", exact).apply()
    }

    /** Records why and when a refresh ran (Diagnostics). */
    fun mark(ctx: Context, why: String) {
        val now = System.currentTimeMillis()
        val e = sp(ctx).edit().putLong("diag.last.$why", now).putString("diag.lastWhy", why).putLong("diag.lastRefresh", now)
        e.apply()
    }

    /** v12.4: the effective zone id (manual override → place zone; "" = device zone). */
    fun tzId(p: android.content.SharedPreferences): String = (p.getString("tz.override", "") ?: "").ifEmpty { p.getString("place.tz", "") ?: "" }
    /** Mirror for direct boot. */
    fun mirror(ctx: Context) {
        try { val s = sp(ctx); val d = dp(ctx).edit()
            for (k in listOf("notif.ongoing", "ui.faDigits")) d.putBoolean(k, s.getBoolean(k, true))
            for (k in listOf("notif.iconStyle", "notif.iconDigits", "notif.lockMode")) d.putInt(k, s.getInt(k, if (k == "notif.iconStyle") 1 else 0))
            d.putString("place.tz", tzId(s)); d.apply() } catch (_: Throwable) {}
    }

    /** Process-alive extras: DATE_CHANGED, SCREEN_ON / USER_PRESENT (only checks the local day; full refresh when it changed).
     *  v12.0.11 battery (bug 8): TIME_TICK removed — with the date foreground service keeping the process alive it woke the app
     *  1 440 times a day; a day check on screen-on catches a deferred midnight alarm just as well. */
    @Volatile private var registered = false
    fun registerLive(app: Context) {
        if (registered) return; registered = true
        val r = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) {
            // 13.2.2: configuration changes (runtime-only broadcast) — re-render only when the system night mode / scheme changed
            if (i.action == Intent.ACTION_CONFIGURATION_CHANGED) { if (SysNight.changed(c)) Notifier.async(this, c) { Notifier.refreshAll(c, "uimode") }; return }
            val tz = tzId(sp(c))
            val day = DayMath.dayKey(System.currentTimeMillis(), tz)
            if ((i.action == Intent.ACTION_SCREEN_ON || i.action == Intent.ACTION_USER_PRESENT) && day == sp(c).getLong("diag.postedDay", -1L)) return
            Notifier.async(this, c) { Notifier.refreshAll(c, "live:" + (i.action?.substringAfterLast('.') ?: "")) }
        } }
        val f = IntentFilter().apply { addAction(Intent.ACTION_DATE_CHANGED); addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_USER_PRESENT); addAction(Intent.ACTION_TIMEZONE_CHANGED); addAction(Intent.ACTION_TIME_CHANGED); addAction(Intent.ACTION_CONFIGURATION_CHANGED) }
        try { if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(r, f, Context.RECEIVER_NOT_EXPORTED) else app.registerReceiver(r, f) } catch (t: Throwable) { Log.w(NjApp.TAG, "live receiver", t) }
    }

    /** On process start: re-post if the date notification is missing or shows another day. */
    fun onProcessStart(ctx: Context) {
        Thread({
            try {
                val tz = tzId(sp(ctx))
                val nm = ctx.getSystemService(NotificationManager::class.java)
                val active = try { nm.activeNotifications.any { it.id == Notifier.ID_TODAY } } catch (_: Throwable) { false }
                val stale = sp(ctx).getLong("diag.postedDay", -1L) != DayMath.dayKey(System.currentTimeMillis(), tz)
                if (!active || stale || sp(ctx).getLong("diag.nextMidnight", 0L) < System.currentTimeMillis()) { NjApp.warmUpBlocking(ctx); Notifier.refreshAll(ctx, "process") }
                else if (SysNight.changed(ctx)) { NjApp.warmUpBlocking(ctx); Notifier.refreshAll(ctx, "uimode") }   // 13.2.2: mode changed while the process was gone
            } catch (t: Throwable) { Log.w(NjApp.TAG, "process start refresh", t) }
        }, "nojum-start").apply { priority = Thread.MIN_PRIORITY + 1; start() }
    }
}

/**
 * Restart/clock receiver. Direct boot (LOCKED_BOOT_COMPLETED, before the first unlock): credential storage is unavailable,
 * so only a minimal date notification is posted from the device-protected mirror; the full refresh follows at BOOT_COMPLETED.
 */
class RestartReceiver : BroadcastReceiver() {
    companion object {
        /** Protected system broadcasts: only the system can send them, so they are trusted as they come. */
        private val SYSTEM = setOf(Intent.ACTION_LOCKED_BOOT_COMPLETED, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_DATE_CHANGED, Intent.ACTION_LOCALE_CHANGED,
            Intent.ACTION_USER_UNLOCKED, "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED")
        private val QUICKBOOT = setOf("android.intent.action.QUICKBOOT_POWERON", "com.htc.intent.action.QUICKBOOT_POWERON")
        /** review L15: the receiver stays exported only for the OEM quick-boot actions, which any app could send. A quick-boot
         *  broadcast is honoured once per boot and only in the first 10 minutes after it; everything else is ignored, so another app
         *  cannot make us re-render notifications, widgets and launcher aliases in a loop. */
        fun quickbootAllowed(ctx: Context): Boolean {
            val up = android.os.SystemClock.elapsedRealtime()
            if (up > 10 * 60_000L) return false
            val bootAt = (System.currentTimeMillis() - up) / 60_000L   // boot time in minutes: stable within one boot
            val sp = DayChange.sp(ctx)
            if (sp.getLong("boot.quick", -1L) in (bootAt - 1)..(bootAt + 1)) return false
            sp.edit().putLong("boot.quick", bootAt).apply(); return true
        }
    }
    override fun onReceive(ctx: Context, intent: Intent) {
        val a = intent.action ?: return
        if (a !in SYSTEM && !(a in QUICKBOOT && !DirectBootAdhan.locked(ctx) && quickbootAllowed(ctx))) { Log.i(NjApp.TAG, "restart receiver: ignored $a"); return }
        if (a == Intent.ACTION_LOCKED_BOOT_COMPLETED) { val pr = goAsync(); Thread { try { DirectBootAdhan.scheduleNext(ctx) } catch (t: Throwable) { Log.w(NjApp.TAG, "direct boot adhan", t) }   // review 1-H2
            try { Notifier.directBoot(ctx) } catch (t: Throwable) { Log.w(NjApp.TAG, "direct boot", t) } finally { pr.finish() } }.start(); return }
        // v12.0.11 (bug 6, Samsung): show the date at once — the foreground service posts a quick date line before the astronomy
        // engine is warm; the full card replaces it (forced re-post, never kept as «same content»)
        // #81: widgets must come back after a reboot without opening the app — a JobScheduler job is not bound by the receiver's time limit.
        // v12.4 (review N8): only after a boot, and then refreshAll below leaves the widgets to that job (each widget drawn once, not twice
        // concurrently); time/zone/locale changes redraw them in refreshAll as before.
        // review M8: a process started before the first unlock skipped NjApp's unlocked start-up (live day-change receiver,
        // channels, migrations) — run it now, in this same process
        if (a == Intent.ACTION_BOOT_COMPLETED || a == Intent.ACTION_USER_UNLOCKED) try { NjApp.initUnlocked(ctx.applicationContext) } catch (t: Throwable) { Log.w(NjApp.TAG, "unlocked init", t) }
        val boot = a == Intent.ACTION_BOOT_COMPLETED || a.endsWith("QUICKBOOT_POWERON")
        if (boot) try { Jobs.widgetsNow(ctx) } catch (t: Throwable) { Log.w(NjApp.TAG, "boot widgets", t) }
        if (a == Intent.ACTION_BOOT_COMPLETED || a == Intent.ACTION_MY_PACKAGE_REPLACED || a.endsWith("QUICKBOOT_POWERON")) try {
            Notifier.channels(ctx)
            if (Notifier.settings(ctx).let { it.ongoingNotification && it.kv.bool("nt.fgs", false) } && Notifier.notifAllowed(ctx) && !DateService.running) {
                val i = Intent(ctx, DateService::class.java); if (android.os.Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i) }
        } catch (t: Throwable) { Log.w(NjApp.TAG, "boot fgs", t) }
        Notifier.async(this, ctx) { Notifier.channels(ctx); Notifier.refreshAll(ctx, a.substringAfterLast('.').lowercase(), widgets = !boot) }
    }
}

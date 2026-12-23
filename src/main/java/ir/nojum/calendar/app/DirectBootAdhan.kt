package ir.nojum.calendar.app

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

/**
 * review 1-H2 (v13.1.1): adhans after a reboot BEFORE the first unlock (Direct Boot).
 * Every full re-plan writes the next adhans (two days, with their final title/text and the sound settings) to device-protected
 * storage. At LOCKED_BOOT_COMPLETED the receiver registers the next one from that mirror; while the phone stays locked each fired
 * adhan registers the next. The first unlock (BOOT_COMPLETED → Alerts.scheduleAll) cancels this alarm and the normal plan takes over.
 * The mirror is plain text (times and «اذان ظهر ۱۲:۰۳ به افق …»), nothing private. A user-picked adhan file is copied to
 * device-protected storage so it plays while locked; bundled adhans are read from the APK.
 */
object DirectBootAdhan {
    private const val RC = 16
    const val KIND = "dbadhan"
    class E(val at: Long, val title: String, val text: String)
    fun locked(ctx: Context): Boolean = Build.VERSION.SDK_INT >= 24 && try { !(ctx.getSystemService(android.os.UserManager::class.java)?.isUserUnlocked ?: true) } catch (_: Throwable) { false }
    fun dpCtx(ctx: Context): Context = if (Build.VERSION.SDK_INT >= 24) ctx.createDeviceProtectedStorageContext() else ctx
    private fun enc(x: String) = x.replace("%", "%25").replace("|", "%7C").replace(";", "%3B").replace("\n", " ")
    private fun dec(x: String) = x.replace("%3B", ";").replace("%7C", "|").replace("%25", "%")
    fun parse(s: String): List<E> = s.split(';').mapNotNull { r -> val p = r.split('|'); if (p.size < 3) null else p[0].toLongOrNull()?.let { E(it, dec(p[1]), dec(p[2])) } }

    /** Called from the full planner (credential storage available). [list] = upcoming adhans (epoch ms, title, text). */
    fun mirror(ctx: Context, list: List<E>, sound: Int, display: Int, volume: Int, file: String) {
        try {
            var f = file
            if (sound == 2 && f.isNotEmpty() && !f.startsWith("asset:")) {   // copy the user's own adhan file once (size check)
                val src = java.io.File(f); val dst = java.io.File(dpCtx(ctx).filesDir, "adhan_db")
                if (src.exists()) { if (!dst.exists() || dst.length() != src.length()) src.copyTo(dst, overwrite = true); f = dst.absolutePath } else f = ""
            }
            DayChange.dp(ctx).edit().putString("db.adhans", list.sortedBy { it.at }.take(12).joinToString(";") { "${it.at}|${enc(it.title)}|${enc(it.text)}" })
                .putInt("db.sound", sound).putInt("db.display", display).putInt("db.volume", volume).putString("db.file", f).apply()
        } catch (t: Throwable) { Log.w(NjApp.TAG, "db mirror", t) }
    }

    private fun pi(ctx: Context, at: Long) = PendingIntent.getBroadcast(ctx, RC, Intent(ctx, AlertReceiver::class.java).setAction(Alerts.ACTION).putExtra("kind", KIND).putExtra("at", at),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /** Registers the next mirrored adhan after [after] (LOCKED_BOOT_COMPLETED, or after one fired while locked). */
    fun scheduleNext(ctx: Context, after: Long = System.currentTimeMillis()) {
        val d = DayChange.dp(ctx); val next = parse(d.getString("db.adhans", "") ?: "").firstOrNull { it.at > after + 1000 } ?: return
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        try {
            if (d.getInt("db.sound", 0) in 1..2 || d.getInt("db.display", 0) == 1)
                am.setAlarmClock(AlarmManager.AlarmClockInfo(next.at, null), pi(ctx, next.at))
            else if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.at, pi(ctx, next.at))
            else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.at, pi(ctx, next.at))
        } catch (t: Throwable) { Log.w(NjApp.TAG, "db schedule", t); try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.at, pi(ctx, next.at)) } catch (_: Throwable) {} }
    }
    /** Full plan available again (first unlock): the locked-boot alarm is no longer needed. */
    fun cancel(ctx: Context) { try { ctx.getSystemService(AlarmManager::class.java)?.cancel(pi(ctx, 0)) } catch (_: Throwable) {} }

    /** The mirrored adhan is due: post it from device-protected data only, play the sound, plan the next one. */
    fun fire(ctx: Context, at: Long) {
        val d = DayChange.dp(ctx); val now = System.currentTimeMillis()
        val e = parse(d.getString("db.adhans", "") ?: "").firstOrNull { kotlin.math.abs(it.at - at) < 1000 }
        if (e != null && now - e.at < 30 * 60_000L && (d.getLong("db.fired", 0L) != e.at)) {
            d.edit().putLong("db.fired", e.at).apply()
            val sound = d.getInt("db.sound", 0)
            val played = (sound == 1 || sound == 2) && AdhanService.start(ctx, e.title, e.text)
            try {
                val nm = ctx.getSystemService(NotificationManager::class.java)
                val ch = if (sound == 0 || ((sound == 1 || sound == 2) && !played)) Notifier.CH_PRAYER else Notifier.CH_PRAYER_SILENT
                val n = (if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, ch) else @Suppress("DEPRECATION") Notification.Builder(ctx))
                    .setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(e.title).setContentText(e.text).setWhen(e.at).setShowWhen(true)
                    .setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PUBLIC).setAutoCancel(true).build()
                nm.notify(102, n)
            } catch (t: Throwable) { Log.w(NjApp.TAG, "db post", t) }
            if (sound == 3) try { val v = ctx.getSystemService(android.os.Vibrator::class.java); if (Build.VERSION.SDK_INT >= 26) v.vibrate(android.os.VibrationEffect.createWaveform(longArrayOf(0, 400, 200, 400, 200, 800), -1)) } catch (_: Throwable) {}
        }
        if (locked(ctx)) scheduleNext(ctx, maxOf(now, at))
    }
}

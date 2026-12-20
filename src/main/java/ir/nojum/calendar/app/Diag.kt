package ir.nojum.calendar.app

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.PowerManager

/**
 * v12 diagnostics for the alert path on Android 14–16 / One UI. Writes plain status values into the app's prefs
 * (keys «dg.*»), which the in-app «عیب‌یابی هشدارها» page reads. Every value is read from the system, nothing assumed.
 */
object Diag {
    fun fill(ctx: Context) {
        val sp = ctx.getSharedPreferences("nojum", Context.MODE_PRIVATE).edit()
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pm = ctx.getSystemService(PowerManager::class.java)
        fun put(k: String, v: Int) { sp.putInt("dg.$k", v) }   // 1 ok · 0 problem · -1 not applicable
        put("notif", if (Notifier.notifAllowed(ctx) && (Build.VERSION.SDK_INT < 24 || nm.areNotificationsEnabled())) 1 else 0)
        put("exact", if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) 1 else 0)
        put("fsi", if (Build.VERSION.SDK_INT < 34) -1 else if (nm.canUseFullScreenIntent()) 1 else 0)
        put("battery", if (pm.isIgnoringBatteryOptimizations(ctx.packageName)) 1 else 0)
        put("bgr", if (Build.VERSION.SDK_INT >= 28 && ctx.getSystemService(android.app.ActivityManager::class.java).isBackgroundRestricted) 0 else 1)
        if (Build.VERSION.SDK_INT >= 26) for ((k, id) in listOf("chPrayer" to Notifier.CH_PRAYER, "chDate" to Notifier.CH_TODAY, "chHours" to Notifier.CH_HOURS, "chQamar" to Notifier.CH_QAMAR, "chEvents" to Notifier.CH_EVENTS)) {
            val ch = nm.getNotificationChannel(id)
            put(k, when { ch == null -> 0; ch.importance == NotificationManager.IMPORTANCE_NONE -> 0; ch.importance < NotificationManager.IMPORTANCE_DEFAULT && k == "chPrayer" -> 0; else -> 1 })
            sp.putInt("dg.$k.imp", ch?.importance ?: -1)
        }
        sp.putLong("dg.nextClock", am.nextAlarmClock?.triggerTime ?: 0L)
        sp.putLong("dg.at", System.currentTimeMillis())
        sp.apply()
    }
}

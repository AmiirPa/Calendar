package ir.nojum.calendar.app

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.Log

/**
 * v12.0.4 battery: periodic work through the platform JobScheduler (the engine WorkManager itself uses on API 23+; the AndroidX
 * WorkManager library is not bundled because this project builds without Gradle/AndroidX).
 *  - Weather widget: refreshed every 3 h, only with a network connection, only while a weather widget exists, batched by the
 *    system with other jobs (no exact alarm, no 30-minute updatePeriodMillis wake).
 *  - Clock widget: no periodic work at all (TextClock ticks in the launcher; the date artwork is redrawn by the midnight refresh).
 */
object Jobs {
    const val WX = 7101
    /** #81: persisted widget refresh (survives reboot even when the OEM blocks BOOT_COMPLETED) + one-shot refresh right after boot. */
    const val WG = 7102; const val WG_NOW = 7103
    fun widgetsNow(ctx: Context) {
        val js = ctx.getSystemService(JobScheduler::class.java) ?: return
        try { js.schedule(JobInfo.Builder(WG_NOW, ComponentName(ctx, NjJob::class.java)).setMinimumLatency(0).setOverrideDeadline(10_000L).build()) } catch (t: Throwable) { Log.w(NjApp.TAG, "wg now", t) }
    }
    private fun scheduleWidgets(ctx: Context, js: JobScheduler) {
        if (js.getPendingJob(WG) != null) return
        try { js.schedule(JobInfo.Builder(WG, ComponentName(ctx, NjJob::class.java)).setPeriodic(6 * 3600_000L, 60 * 60_000L).setPersisted(true).build()) } catch (t: Throwable) { Log.w(NjApp.TAG, "wg job", t) }
    }
    /** v12.2 «zero battery when closed»: no network job (the weather widget shows the forecast cached when the user last opened the
     *  weather screen). v12.4 (review N8): one persisted, inexact daily widget redraw is kept while any widget exists — it is the only
     *  thing that brings widgets back after a reboot on phones whose OEM blocks BOOT_COMPLETED (MIUI / One UI auto-start off). */
    fun schedule(ctx: Context) {
        val js = ctx.getSystemService(JobScheduler::class.java) ?: return
        // v13.1 weather: one inexact network job per hour (flex 20 min, battery-not-low, any network, no wakeups of its own) once the
        // user has used weather (a reading exists) and kept «wx.bg» on; Settings › آب‌وهوا can turn it off.
        try { val kv = Notifier.settings(ctx).kv
            if (kv.bool("wx.bg", true) && kv.str("n8.wx", "").isNotEmpty()) { val cur = js.getPendingJob(WX)
                if (cur == null || cur.intervalMillis != 3600_000L) js.schedule(JobInfo.Builder(WX, ComponentName(ctx, NjJob::class.java)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setRequiresBatteryNotLow(true).setPeriodic(3600_000L, 20 * 60_000L).setPersisted(true).build()) }
            else js.cancel(WX) } catch (t: Throwable) { Log.w(NjApp.TAG, "wx job", t) }
        if (!hasWidgets(ctx)) { try { js.cancel(WG) } catch (_: Throwable) {}; return }
        val cur = try { js.getPendingJob(WG) } catch (_: Throwable) { null }
        if (cur != null && cur.intervalMillis == 24 * 3600_000L) return
        try { js.schedule(JobInfo.Builder(WG, ComponentName(ctx, NjJob::class.java)).setPeriodic(24 * 3600_000L, 6 * 3600_000L).setPersisted(true).build()) } catch (t: Throwable) { Log.w(NjApp.TAG, "wg job", t) }
    }
    fun hasWidgets(ctx: Context): Boolean = try { val mgr = AppWidgetManager.getInstance(ctx)
        (listOf(DateWidget::class.java, PrayerWidget::class.java, MoonWidget::class.java, CountdownWidget::class.java, ClockWidget::class.java, W12Clock::class.java,
            AstroWidget::class.java, TripleWidget::class.java, WeatherWidget::class.java) + W9.ALL).any { mgr.getAppWidgetIds(ComponentName(ctx, it)).isNotEmpty() }
    } catch (_: Throwable) { true }
    @Suppress("unused") private fun scheduleLegacy(ctx: Context) {
        val js = ctx.getSystemService(JobScheduler::class.java) ?: return
        scheduleWidgets(ctx, js)
        val has = try { AppWidgetManager.getInstance(ctx).getAppWidgetIds(ComponentName(ctx, WeatherWidget::class.java)).isNotEmpty() } catch (_: Throwable) { false }
        if (!has) { js.cancel(WX); return }
        if (js.getPendingJob(WX) != null) return   // idempotent
        val ji = JobInfo.Builder(WX, ComponentName(ctx, NjJob::class.java))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(3 * 3600_000L, 30 * 60_000L).setPersisted(true).build()
        try { js.schedule(ji) } catch (t: Throwable) { Log.w(NjApp.TAG, "job", t) }
    }
}

class NjJob : JobService() {
    override fun onStartJob(p: JobParameters): Boolean {
        Thread {
            if (p.jobId == Jobs.WG || p.jobId == Jobs.WG_NOW) {
                try { NjApp.warmUpBlocking(this); try { DateWidget.updateAll(this) } catch (_: Throwable) {}; ArtWidget.updateAll(this) } catch (t: Throwable) { Log.w(NjApp.TAG, "wg job", t) } finally { jobFinished(p, false) }
                return@Thread }
            try { NjApp.warmUpBlocking(this)
                if (p.jobId == Jobs.WX) { if (ir.nojum.calendar.gfx.ui.feat.WeatherPage.refreshBlocking(Notifier.settings(this))) { ir.nojum.calendar.gfx.ui.Ui.cacheGen++; ir.nojum.calendar.gfx.ui.Ui.poke?.invoke() } }
                val mgr = AppWidgetManager.getInstance(this); ArtWidget.lastCtx = applicationContext
                val w = WeatherWidget(); for (id in mgr.getAppWidgetIds(ComponentName(this, WeatherWidget::class.java))) w.draw(this, mgr, id)
            } catch (t: Throwable) { Log.w(NjApp.TAG, "wx job", t) } finally { jobFinished(p, false) }
        }.start(); return true
    }
    override fun onStopJob(p: JobParameters): Boolean = true
}

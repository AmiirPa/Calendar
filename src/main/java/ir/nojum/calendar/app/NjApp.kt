package ir.nojum.calendar.app

import android.app.Application
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import ir.nojum.calendar.core.Res
import ir.nojum.calendar.gfx.data.Real

/**
 * Process entry: points the pure modules' asset reader at the APK assets, installs the real data providers and
 * warms the heavy tables (VSOP87, ELP/MPP02, events, star catalogue) on a background thread.
 * [wire] is idempotent and is also called from receivers/widgets, which can run before onCreate finished in odd cases.
 */
class NjApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try { getSharedPreferences("nojum", Context.MODE_PRIVATE).edit().putString("last.crash", Log.getStackTraceString(e).take(4000)).commit() } catch (_: Throwable) {}
            prev?.uncaughtException(t, e)
        }
        // review 1-H2: started for a locked-boot adhan (direct boot) → credential-encrypted prefs are unreadable; nothing else runs
        // review M8: the process can outlive the lock — the rest of the start-up then runs at the first unlock (initUnlocked)
        if (DirectBootAdhan.locked(this)) { waitForUnlock(this); return }
        initUnlocked(this)
        try { DayChange.onProcessStart(this) } catch (t: Throwable) { Log.e(TAG, "start", t) }
    }

    /** 13.2.2: the system day/night switch reaches every running process of the app (also with no activity on screen, e.g. while
     *  the date service keeps it alive) → the notifications and widgets are re-rendered for the new mode at once. */
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        try { if (!DirectBootAdhan.locked(this) && SysNight.changed(this)) Notifier.refreshAsync(this, "uimode") } catch (t: Throwable) { Log.w(TAG, "uimode", t) }
    }

    companion object {
        const val TAG = "Nojum"
        /** One-time v8 migration: v6 defaults that produced unreadable/unwanted output on light shades and the filled-disc status icon. */
        fun migrateV8(ctx: Context) {
            val sp = ctx.getSharedPreferences("nojum", Context.MODE_PRIVATE)
            if (sp.getBoolean("mig.v8", false)) return
            sp.edit().remove("n6.dark").remove("notif.subText").putInt("notif.iconShape", 10).putInt("notif.iconSrc", 0).putBoolean("mig.v8", true).apply()
        }
        /** One-time v9 migration: status icon → plain bold digits (the v8 filled-disc default rendered solid on some devices). */
        fun migrateV9(ctx: Context) {
            val sp = ctx.getSharedPreferences("nojum", Context.MODE_PRIVATE)
            if (sp.getBoolean("mig.v9n", false)) return
            sp.edit().putInt("notif.iconStyle", 1).putBoolean("mig.v9n", true).apply()
        }
        @Volatile private var unlockedInit = false
        /** Start-up that needs credential-encrypted storage: backup scrub, wiring, migrations, channels and the live day-change
         *  receiver. Idempotent; called from onCreate, and (review M8) from the boot/unlock path when the process was started
         *  before the first unlock (direct-boot adhan), where onCreate had to skip it. */
        fun initUnlocked(ctx: Context) {
            val app = ctx.applicationContext ?: ctx
            if (unlockedInit || DirectBootAdhan.locked(app)) return
            synchronized(this) {
                if (unlockedInit) return
                unlockedInit = true
                BackupScrub.check(app)   // review H4: before anything reads alarm/notification bookkeeping restored from another phone
                wire(app)
                try { migrateV8(app) } catch (t: Throwable) { Log.e(TAG, "migrate", t) }
                try { migrateV9(app) } catch (t: Throwable) { Log.e(TAG, "migrate9", t) }
                try { Notifier.channels(app) } catch (t: Throwable) { Log.e(TAG, "channels", t) }
                try { DayChange.registerLive(app) } catch (t: Throwable) { Log.e(TAG, "live", t) }
            }
        }
        /** Locked start: ACTION_USER_UNLOCKED reaches only runtime receivers, so one is registered here; BOOT_COMPLETED
         *  (RestartReceiver) calls [initUnlocked] as well — whichever comes first wins. */
        private fun waitForUnlock(app: Context) {
            try {
                val r = object : android.content.BroadcastReceiver() { override fun onReceive(c: Context, i: android.content.Intent) {
                    try { app.unregisterReceiver(this) } catch (_: Throwable) {}
                    val pr = goAsync()
                    Thread { try { initUnlocked(app); NjApp.warmUpBlocking(app); Notifier.refreshAll(app, "user_unlocked") } catch (t: Throwable) { Log.w(TAG, "unlock init", t) } finally { pr.finish() } }.start()
                } }
                val f = android.content.IntentFilter(android.content.Intent.ACTION_USER_UNLOCKED)
                if (android.os.Build.VERSION.SDK_INT >= 33) app.registerReceiver(r, f, Context.RECEIVER_NOT_EXPORTED) else app.registerReceiver(r, f)
            } catch (t: Throwable) { Log.w(TAG, "unlock receiver", t) }
        }
        @Volatile private var wired = false
        @Volatile private var warming = false
        private val readyListeners = ArrayList<() -> Unit>()
        private val main = Handler(Looper.getMainLooper())

        fun wire(ctx: Context) {
            if (wired) return
            synchronized(this) {
                if (wired) return
                val am = ctx.applicationContext.assets
                Res.provider = { p -> am.open(p) }
                // v13.1.7 size: LZMA-stored assets are decoded once into files/lz/<versionCode>
                try { @Suppress("DEPRECATION") val vc = ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionCode
                    Res.lzCache(ctx.applicationContext.filesDir, vc.toString()) } catch (t: Throwable) { Log.w(TAG, "lz cache", t) }
                ir.nojum.calendar.places.Sql12.backend = Sql12Android(ctx)
                Real.log = { m, t -> if (t != null) Log.w(TAG, m, t) else Log.i(TAG, m) }
                Real.install()
                // review N9/N10 (v12.4): the extra-occasions hook is installed here, in EVERY process (receivers, widgets, the
                // activity), instead of as a side effect of class-initialising the whole feat9 page index on a startup thread.
                try { ir.nojum.calendar.gfx.data.ExtraOccasions.source = { ir.nojum.calendar.gfx.ui.feat9.ExtraOccMain.of(it) } } catch (t: Throwable) { Log.w(TAG, "extra occasions", t) }
                // review 1-H1: keyword colours of occasion titles (Settings › رنگ واژه‌ها)
                try { val kv0 = AndroidKV(ctx.applicationContext); ir.nojum.calendar.gfx.ui.Holi.kwColor = { t -> ir.nojum.calendar.gfx.ui.feat9.KwColors.colorFor(kv0, t) } } catch (t: Throwable) { Log.w(TAG, "kw", t) }
                wired = true
            }
        }

        /** Starts the background warm-up once; [onReady] runs on the main thread when real data is available. */
        fun warmUp(ctx: Context, onReady: (() -> Unit)? = null) {
            wire(ctx)
            synchronized(readyListeners) {
                if (Real.ready) { if (onReady != null) main.post(onReady); return }
                if (onReady != null) readyListeners += onReady
                if (warming) return
                warming = true
            }
            Thread({
                try { Real.warmUp() } catch (t: Throwable) { Log.e(TAG, "warm-up", t) }
                val l = synchronized(readyListeners) { ArrayList(readyListeners).also { readyListeners.clear() } }
                for (r in l) main.post { try { r() } catch (t: Throwable) { Log.e(TAG, "ready listener", t) } }
            }, "nojum-warmup").apply { priority = Thread.NORM_PRIORITY - 1; start() }
        }

        /** Synchronous warm-up for receivers/widgets (they run off the UI thread budget anyway, ≤ ~1 s). */
        fun warmUpBlocking(ctx: Context) { wire(ctx); if (!Real.ready) try { Real.warmUp() } catch (t: Throwable) { Log.e(TAG, "warm-up", t) } }
    }
}

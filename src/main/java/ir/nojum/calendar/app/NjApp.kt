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
        if (DirectBootAdhan.locked(this)) return
        wire(this)
        try { afterRestore(this) } catch (t: Throwable) { Log.e(TAG, "restore check", t) }
        try { migrateV8(this) } catch (t: Throwable) { Log.e(TAG, "migrate", t) }
        try { migrateV9(this) } catch (t: Throwable) { Log.e(TAG, "migrate9", t) }
        try { Notifier.channels(this) } catch (t: Throwable) { Log.e(TAG, "channels", t) }
        try { DayChange.registerLive(this) } catch (t: Throwable) { Log.e(TAG, "live", t) }
        try { DayChange.onProcessStart(this) } catch (t: Throwable) { Log.e(TAG, "start", t) }
    }

    companion object {
        const val TAG = "Nojum"
        /**
         * review 1-M8: Auto Backup restores the main prefs onto a NEW device. Their device-specific part (this phone's alarm plan and
         * fired keys, diagnostics, notification signatures, the last crash) must not survive that. An install id is kept both in
         * the prefs (backed up) and in noBackupFilesDir (never backed up): when they differ, the prefs came from another device.
         */
        fun afterRestore(ctx: Context) {
            val sp = ctx.getSharedPreferences("nojum", Context.MODE_PRIVATE)
            val f = java.io.File(ctx.noBackupFilesDir, "install.id"); val local = try { if (f.exists()) f.readText().trim() else "" } catch (_: Throwable) { "" }
            val saved = sp.getString("install.id", "") ?: ""
            if (saved.isNotEmpty() && saved == local) return
            val id = local.ifEmpty { java.util.UUID.randomUUID().toString() }
            if (saved.isNotEmpty()) {   // restored from another device (or this one after «clear data» + restore)
                val e = sp.edit()
                for (k in sp.all.keys) if (k == "alarm.plan" || k == "alarm.fired" || k == "last.crash" || k == "icon.applied" || k.startsWith("diag.") || k.startsWith("nsig.")) e.remove(k)
                e.apply(); Log.i(TAG, "restored prefs: device-specific keys cleared")
            }
            sp.edit().putString("install.id", id).apply()
            if (local.isEmpty()) try { f.writeText(id) } catch (_: Throwable) {}
        }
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
                Res.unpack = { s -> ir.nojum.calendar.core.Lzma.stream(s) }   // v13.2 size: «name.lz» assets (tools/size/njlz_list.txt)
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

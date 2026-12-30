package ir.nojum.calendar.app

import android.content.Context
import android.util.Log
import java.io.File

/**
 * review H4: Auto Backup copies nojum.xml whole (Android has no per-key rules). After a restore onto another phone, the
 * device-specific keys of the old phone (alarm plan, fired-alarm list, posted-notification signatures, diagnostics) must not be
 * trusted. An install token is kept both in the prefs (backed up) and in noBackupFilesDir (never backed up); when they differ,
 * the prefs came from a restore and those keys are dropped. Runs once per process, before anything reads them.
 */
object BackupScrub {
    private const val KEY = "inst.token"
    private val DROP_PREFIX = listOf("nsig.", "diag.", "dg.", "perf.")
    private val DROP = listOf("alarm.plan", "alarm.fired", "n14.cfg", "last.crash")

    fun check(ctx: Context) {
        try {
            val sp = ctx.getSharedPreferences("nojum", Context.MODE_PRIVATE)
            val f = File(ctx.noBackupFilesDir, "inst.token")
            val local = if (f.exists()) f.readText().trim() else ""
            val saved = sp.getString(KEY, "") ?: ""
            if (local.isNotEmpty() && local == saved) return
            val e = sp.edit()
            if (saved.isNotEmpty()) {   // the prefs carry another install's token → restored from a backup
                for (k in sp.all.keys) if (k in DROP || DROP_PREFIX.any { k.startsWith(it) }) e.remove(k)
                Log.i(NjApp.TAG, "backup restore detected: device-specific keys cleared")
            }
            // no token in the prefs yet = fresh install or the first run of this version: nothing to clear
            val tok = local.ifEmpty { java.util.UUID.randomUUID().toString().also { f.parentFile?.mkdirs(); f.writeText(it) } }
            e.putString(KEY, tok).apply()
        } catch (t: Throwable) { Log.w(NjApp.TAG, "backup scrub", t) }
    }

}

package ir.nojum.calendar.app

import android.app.Activity
import android.os.Build

/**
 * review 1-H4 (v13.1.4, targetSdk 36): on Android 16 an app that targets API 36 no longer receives onBackPressed() nor
 * KEYCODE_BACK — back arrives only through OnBackInvokedDispatcher (android:enableOnBackInvokedCallback="true" in the manifest).
 * [install] registers one callback per activity on API 33+; below 33 the activities keep their onBackPressed() overrides,
 * which call the same handler. [onBack] returns true when it consumed the back event (an in-app page, sheet or keyboard bar was
 * closed); otherwise the activity leaves the way the system default would.
 */
object BackNav {
    fun install(a: Activity, onBack: () -> Boolean) {
        if (Build.VERSION.SDK_INT < 33) return
        try {
            a.onBackInvokedDispatcher.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT) { if (!onBack()) leave(a) }
        } catch (t: Throwable) { android.util.Log.w(NjApp.TAG, "back callback", t) }
    }
    /** System default for a back that nothing consumed: a task root goes to the background (Android 12+ behaviour), others finish. */
    fun leave(a: Activity) { if (a.isTaskRoot) a.moveTaskToBack(true) else a.finish() }
}

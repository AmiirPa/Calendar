package ir.nojum.calendar.app

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.os.Build
import android.widget.RemoteViews
import ir.nojum.calendar.gfx.ui.NotifInk

/**
 * 13.2.2 — notifications follow the SYSTEM night mode (owner, ~10 reports: «با عوض شدن حالت روز و شب گوشی، رنگ اعلان‌ها خراب می‌شود»).
 *
 * Root cause: the picture bodies (date card, alerts, status items) are bitmaps whose ink was chosen ONCE, at post time, and the only
 * re-post on a day/night switch was MainActivity.onConfigurationChanged — i.e. only while the app was on screen. With the app in the
 * background the shade kept light-mode ink on the dark shade (and the reverse). Accent colours also came from the APP theme.
 *
 * Fix, in order of robustness:
 *  1. Android 12+: every picture is rendered for BOTH modes and attached with RemoteViews.setIcon(id, "setImageIcon", light, dark);
 *     colours set from code use setColorInt(id, method, light, dark). SystemUI picks the variant itself at every inflation, and it
 *     re-inflates all notifications when the system night mode changes — no re-post needed, nothing can go stale.
 *  2. XML colours are resources with values / values-night (resolved by SystemUI in its own configuration).
 *  3. Below Android 12 (and as a safety net everywhere): the render token ([token]: mode + scheme) is stored with every post; a change
 *     of the system night mode re-posts every live Nojum notification and re-renders the widgets — from NjApp.onConfigurationChanged,
 *     a runtime ACTION_CONFIGURATION_CHANGED receiver (DayChange.registerLive, in the process the date service keeps alive), process
 *     start, and every scheduled refresh (which compares the token first).
 */
object SysNight {
    /** The SYSTEM night mode now — never the app's own light/dark setting. UiModeManager when the user fixed it (yes/no), otherwise the
     *  configuration the system delivered to this process (Resources.getSystem() as the fallback). */
    fun isNight(ctx: Context): Boolean {
        try { when (ctx.getSystemService(UiModeManager::class.java)?.nightMode) { UiModeManager.MODE_NIGHT_YES -> return true; UiModeManager.MODE_NIGHT_NO -> return false } } catch (_: Throwable) {}
        val cfg = try { ctx.applicationContext.resources.configuration } catch (_: Throwable) { Resources.getSystem().configuration }
        return (cfg.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }
    /** Both variants are attached (Android 12+): the system chooses per mode. */
    val dual: Boolean get() = Build.VERSION.SDK_INT >= 31
    /** What a posted notification depends on besides its content: the mode (only below Android 12) and the colour scheme. */
    fun token(ctx: Context): String = (if (dual) "dual" else "n" + isNight(ctx)) + "|" + NotifInk.sig()
    private fun sp(ctx: Context) = ctx.getSharedPreferences("nojum", Context.MODE_PRIVATE)
    /** True when live notifications were rendered for another mode / scheme than the current one. */
    fun changed(ctx: Context): Boolean = sp(ctx).getString("ink.token", null) != token(ctx)
    fun mark(ctx: Context) { sp(ctx).edit().putString("ink.token", token(ctx)).apply() }

    /** A picture for each mode (Android 12+) or for the current mode only. */
    class Pics(val light: Bitmap?, val dark: Bitmap?, val single: Bitmap?)
    fun render(ctx: Context, draw: (dark: Boolean) -> Bitmap): Pics = if (dual) Pics(draw(false), draw(true), null) else Pics(null, null, draw(isNight(ctx)))
    fun apply(rv: RemoteViews, id: Int, p: Pics) {
        if (p.single != null) rv.setImageViewBitmap(id, p.single)
        else rv.setIcon(id, "setImageIcon", Icon.createWithBitmap(p.light), Icon.createWithBitmap(p.dark))
    }
    /** An int colour setter (setTextColor, setBackgroundColor, setColorFilter) with a value per mode. */
    fun color(ctx: Context, rv: RemoteViews, id: Int, method: String, light: Int, dark: Int) {
        if (dual) rv.setColorInt(id, method, light, dark) else rv.setInt(id, method, if (isNight(ctx)) dark else light)
    }
}

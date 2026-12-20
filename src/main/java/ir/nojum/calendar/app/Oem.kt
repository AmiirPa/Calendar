package ir.nojum.calendar.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * OEM "autostart / never sleeping / app launch" settings pages. Component names are the ones the vendors' own settings apps
 * expose; they change between OS versions, so every entry is tried in order and the generic app-details page is the fallback.
 */
object Oem {
    private val targets = mapOf(
        "xiaomi" to listOf(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
        "samsung" to listOf(ComponentName("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"),
            ComponentName("com.samsung.android.sm", "com.samsung.android.sm.battery.ui.BatteryActivity")),
        "oppo" to listOf(ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            ComponentName("com.oplus.safecenter", "com.oplus.safecenter.startupapp.StartupAppListActivity")),
        "vivo" to listOf(ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
            ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager")),
        "realme" to listOf(ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity")),
        "huawei" to listOf(ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity")),
        "honor" to listOf(ComponentName("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity")),
        "oneplus" to listOf(ComponentName("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity")))
    fun brand(): String = Build.MANUFACTURER.lowercase().let { m -> when { "xiaomi" in m || "redmi" in m || "poco" in m -> "xiaomi"; "samsung" in m -> "samsung"; "oppo" in m -> "oppo"; "vivo" in m || "iqoo" in m -> "vivo"
        "realme" in m -> "realme"; "huawei" in m -> "huawei"; "honor" in m -> "honor"; "oneplus" in m -> "oneplus"; else -> m } }
    /** Opens the vendor page for [which] ("" = this phone's brand); falls back to the app-details page. */
    fun open(ctx: Context, which: String): Boolean {
        val b = which.ifEmpty { brand() }
        for (c in targets[b] ?: emptyList()) try { ctx.startActivity(Intent().setComponent(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true } catch (_: Throwable) {}
        return try { ctx.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(android.net.Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (_: Throwable) { false }
    }
}

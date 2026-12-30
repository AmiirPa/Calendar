package ir.nojum.calendar.gfx.ui

/**
 * Notification permission without popups (LaunchPolicy: nothing modal on app open). The system prompt is only shown when the user
 * turns a notification feature ON ([UiHost.requestNotificationPermission] from the switch). When a feature is already on but the
 * permission is missing (an upgrade to Android 13+, a denial, a reset), this non-modal card is shown in the page instead, with a
 * button that asks; «بعداً» hides it until the feature is switched on again.
 */
object NotifHint {
    const val KEY_HIDDEN = "perm.notif.hintHidden"
    fun wanted(s: Settings): Boolean = s.ongoingNotification || s.prayerAlerts
    fun show(app: NojumApp): Boolean = try { wanted(app.s) && app.host.notificationPermissionMissing() && !app.s.kv.bool(KEY_HIDDEN, false) } catch (_: Throwable) { false }
    /** The switch turned a feature on: ask now (the user's own action) and let the hint show again later if it is denied. */
    fun turnedOn(app: NojumApp) { app.s.kv.put(KEY_HIDDEN, null); app.host.requestNotificationPermission() }
    fun card(app: NojumApp): Node? {
        if (!show(app)) return null
        val what = when { app.s.ongoingNotification && app.s.prayerAlerts -> "تاریخ در نوار اعلان و یادآور اذان"; app.s.ongoingNotification -> "تاریخ در نوار اعلان"; else -> "یادآور اذان" }
        return GlassCard(Column(mutableListOf(
            Label("اجازه‌ی اعلان داده نشده", 14f, Theme.TEXT, 1),
            Label("«$what» روشن است، اما بدون اجازه‌ی اعلان دیده نمی‌شود.", 12f, Theme.TEXT2, 0, 1, 1.6f),
            TileRow(listOf(
                Button("اجازه دادن", "bell", true, 40f) { app.host.requestNotificationPermission() },
                Button("بعداً", null, false, 40f) { app.s.kv.put(KEY_HIDDEN, true); app.rebuild() }), gap = 10f)
        ), gap = 8f), pad = 14f)
    }
}

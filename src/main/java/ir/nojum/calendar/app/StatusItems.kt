package ir.nojum.calendar.app

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.gfx.data.TodayInfo
import ir.nojum.calendar.gfx.ui.Fa
import ir.nojum.calendar.gfx.ui.KV
import ir.nojum.calendar.gfx.ui.Settings
import ir.nojum.calendar.gfx.ui.StatusBar

/**
 * v12.0.3 «نوار وضعیت»: up to four status-bar items, each its own ongoing, silent (IMPORTANCE_LOW) notification with a stable id,
 * posted in a fixed order and re-posted ONLY when its content changes (= at midnight): the user saw the VPN key icon jump because
 * Nojum icons appeared, disappeared and changed.
 *   item 0 شمسی (on by default) · 1 قمری · 2 میلادی · 3 روز هفته (text icon «ش»، «۱ش» … «ج»)
 * The FIRST enabled item is the small icon of the main date notification (id 1); the others get ids 2..5.
 * They are deliberately NOT children of one group: in AOSP SystemUI a group child shows no status-bar icon, which would defeat
 * the purpose. Each has its own group key (so Android's auto-grouping never bundles and re-sorts them), a one-line content,
 * and sits in the silent section of the shade.
 */
object StatusItems {
    private val IDS = intArrayOf(5, 2, 3, 4)
    fun enabled(kv: KV): List<Int> = StatusBar.enabled(kv)
    private fun fa(kv: KV) = when (kv.int("notif.iconDigits", 0)) { 1 -> true; 2 -> false; else -> Fa.persian }
    private fun weight(kv: KV) = kv.int("notif.iconStyle", 1).let { if (it in 0..2) it else 1 }
    /** v12.0.4: the one-line text of each extra status item follows «قالب تاریخ › نوار وضعیت» (tpl.status). */
    fun label(kind: Int, t: TodayInfo, kv: KV? = null): String = when (kind) {
        3 -> Fa.weekdays[t.weekday]
        else -> if (kv != null) ir.nojum.calendar.gfx.ui.DateTpl.statusLine(kv, kind, t) else ir.nojum.calendar.gfx.ui.DateTpl.status(ir.nojum.calendar.gfx.ui.DateTpl.STATUS[0], kind, t)
    }
    private fun glyphText(kind: Int, t: TodayInfo): String = when (kind) { 3 -> StatusBar.weekdayShort(t.weekday); 1 -> "${t.hijri.d}"; 2 -> "${t.gregorian.d}"; else -> "${t.jalali.d}" }
    fun icon(ctx: Context, kv: KV, kind: Int, t: TodayInfo): Icon = when (kind) {
        3 -> StatusBmp.textIcon(ctx, StatusBar.weekdayShort(t.weekday))
        1 -> mainShape(ctx, kv, t.hijri.d, t.hijri.m) ?: StatusBmp.icon(ctx, t.hijri.d, fa(kv), weight(kv))
        2 -> mainShape(ctx, kv, t.gregorian.d, t.gregorian.m) ?: StatusBmp.icon(ctx, t.gregorian.d, fa(kv), weight(kv))
        else -> mainShape(ctx, kv, t.jalali.d, t.jalali.m) ?: StatusBmp.icon(ctx, t.jalali.d, fa(kv), weight(kv))
    }
    /** v13.1.6: shaped / app-symbol day icon when the user picked one (StatusIcon.shapeFor), else null (packaged digits). */
    fun mainShape(ctx: Context, kv: KV, day: Int, month: Int): Icon? = try { when (val sh = ir.nojum.calendar.gfx.ui.StatusIcon.shapeFor(kv)) {
        null -> null; -1 -> Notifier.appIcon(ctx); else -> Icon.createWithBitmap(Notifier.dayIconBitmap(ctx, day, month, sh)) } } catch (t: Throwable) { null }
    fun mainIcon(ctx: Context, s: Settings, t: TodayInfo): Icon = icon(ctx, s.kv, ir.nojum.calendar.gfx.ui.StatusBar.mainKind(s.kv), t)
    /** Part of the main notification's signature that depends on its icon. */
    fun mainSig(kv: KV, t: TodayInfo): String { val k = ir.nojum.calendar.gfx.ui.StatusBar.mainKind(kv); return "i$k:${glyphText(k, t)}:${fa(kv)}:${weight(kv)}:${ir.nojum.calendar.gfx.ui.StatusIcon.shapeFor(kv)}" }

    fun post(ctx: Context, s: Settings, t: TodayInfo, now: Long) {
        val kv = s.kv; val nm = ctx.getSystemService(NotificationManager::class.java)
        val en = enabled(kv); val extras = en.drop(1)
        val day0 = Notifier.dayStart(s, now)
        for (kind in 0..3) if (kind !in extras) { if (try { nm.activeNotifications.any { it.id == IDS[kind] } } catch (_: Throwable) { false }) nm.cancel(IDS[kind]) }
        if (!s.ongoingNotification) { for (kind in 0..3) nm.cancel(IDS[kind]); return }
        for ((order, kind) in extras.withIndex()) {
            val text = label(kind, t, kv)
            val open = PendingIntent.getActivity(ctx, 40 + kind, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val b = (if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, Notifier.CH_STATUS) else @Suppress("DEPRECATION") Notification.Builder(ctx))
                .setSmallIcon(icon(ctx, kv, kind, t)).setContentTitle(text).setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
                .setWhen(0L)   /* #136: was day-start − n s → One UI printed «23:59» on every status item; when=0 → no header time */.setSortKey("1nojum.sb.$order").also { if (Build.VERSION.SDK_INT < 36) it.setGroup("nojum.sb.$kind") }   /* v12.0.11: Android 16 force-groups «group without summary» */.setCategory(Notification.CATEGORY_STATUS)
                .setVisibility(Notifier.lockVis(kv)).setContentIntent(open)
            @Suppress("DEPRECATION") b.setPriority(Notification.PRIORITY_LOW)
            NFont.plain(ctx, b, text, "")   // #103: shade row in the notification font + digit setting (status-bar icon unchanged)
            Notifier.notifyStable(ctx, IDS[kind], b.build(), "d$day0|$text|${glyphText(kind, t)}|${fa(kv)}|${weight(kv)}|$order|${kv.raw("n12.font")}|${kv.raw("font.custom")}|${NFont.persian(kv)}|${SysNight.token(ctx)}")
        }
    }
}

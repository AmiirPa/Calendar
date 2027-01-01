package ir.nojum.calendar.app

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Icon
import android.os.Build
import android.widget.RemoteViews
import ir.nojum.calendar.R
import ir.nojum.calendar.gfx.data.Providers
import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.PrayerTime
import ir.nojum.calendar.gfx.ui.*
import java.time.LocalDate
import java.time.ZoneId

/** Notification channels, the persistent date notification and the daily refresh alarm. */
object Notifier {
    const val CH_TODAY = "date_v1203"; const val CH_TODAY_V12 = "date_v12"; const val CH_STATUS = "status_v1203"; const val CH_TODAY_OLD = "today"; const val CH_TODAY_V9 = "date_v9"; const val CH_PRAYER = "prayer"; const val CH_QAMAR = "qamar"; const val CH_EVENTS = "events"; const val CH_HOURS = "hours"; const val CH_PRAYER_SILENT = "prayer_silent"
    const val ID_TODAY = 1
    const val ACTION_REFRESH = "ir.nojum.calendar.REFRESH"
    val zone: ZoneId get() = ZoneId.systemDefault()   // v12.4: legacy field; real code uses WLegacy.zone(settings)

    fun channels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        // v9: new id because importance/lock-screen visibility of an existing channel cannot be changed by the app.
        // LOW = silent, but shown in the status bar, on the lock screen and as an AOD indicator (never MIN).
        // v12: IMPORTANCE_DEFAULT with sound, vibration and lights OFF. LOW counts as a «silent» notification and One UI / Android 13+
        // hide silent notifications on the lock screen by default — that is why nothing showed on the lock screen (bug 4).
        // No sound + setOnlyAlertOnce → still never makes a noise or a heads-up.
        try { nm.deleteNotificationChannel(CH_TODAY_V9) } catch (_: Throwable) {}
        // v12.0.3 (user: «the date notification jumps and pushes the others aside; the VPN key icon moves»): the persistent date
        // notification and the status-bar day items live on IMPORTANCE_LOW channels — silent, never heads-up, sorted with the
        // silent group so they never re-rank above/below alerting ones, and (unlike MIN) they keep their status-bar icon.
        try { nm.deleteNotificationChannel(CH_TODAY_V12) } catch (_: Throwable) {}
        nm.createNotificationChannel(NotificationChannel(CH_TODAY, "تاریخ امروز", NotificationManager.IMPORTANCE_LOW).apply {
            description = "اعلان دائمی و بی‌صدای تاریخ با عدد روز در نوار وضعیت"; setShowBadge(false); setSound(null, null); enableVibration(false); enableLights(false)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC })
        nm.createNotificationChannel(NotificationChannel(CH_STATUS, "نمادهای نوار وضعیت (قمری، میلادی، روز هفته)", NotificationManager.IMPORTANCE_LOW).apply {
            description = "هر نماد یک اعلان کوچک و ثابت؛ فقط نیمه‌شب عوض می‌شود"; setShowBadge(false); setSound(null, null); enableVibration(false); enableLights(false)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC })
        try { nm.deleteNotificationChannel(CH_TODAY_OLD) } catch (_: Throwable) {}
        nm.createNotificationChannel(NotificationChannel(CH_PRAYER, "اذان و اوقات شرعی", NotificationManager.IMPORTANCE_HIGH).apply { description = "یادآور اوقات شرعی" })
        nm.createNotificationChannel(NotificationChannel(CH_PRAYER_SILENT, "اذان (بی‌صدا / صدای اختصاصی)", NotificationManager.IMPORTANCE_HIGH).apply { description = "وقتی صدای اذان دلخواه یا لرزش انتخاب شده"; setSound(null, null) })
        nm.createNotificationChannel(NotificationChannel(CH_QAMAR, "قمر در عقرب", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "ورود و خروج ماه از برج عقرب" })
        nm.createNotificationChannel(NotificationChannel(CH_EVENTS, "رویدادهای نجومی", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "خسوف، کسوف، مقارنه‌ها" })
        nm.createNotificationChannel(NotificationChannel(CH_HOURS, "ساعات سعد و نحس", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "آغاز ساعات سیاره‌ای سعد، نحس و ممتزج" })
    }

    /** v12.0.3: one channel per (type, sound mode) — Android fixes a channel's sound/importance at creation, so a sound choice
     *  is a different channel. 0 silent + no status icon (MIN), 1 silent with icon (LOW), 2 notification sound (DEFAULT), 3 vibrate. */
    fun alertChannel(ctx: Context, type: String, sound: Int): String {
        // #103: mode 0 used the minimum importance → One UI shows it «minimised» (system-drawn title + Latin `when` time, custom font body
        // never shown). It now lives on a new LOW channel id (importance of an existing channel cannot be changed by the app).
        val id = if (sound == 0) "nt_${type}_0L" else "nt_${type}_$sound"
        if (Build.VERSION.SDK_INT >= 26) try {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (sound == 0) try { if (nm.getNotificationChannel("nt_${type}_0") != null) nm.deleteNotificationChannel("nt_${type}_0") } catch (_: Throwable) {}
            if (nm.getNotificationChannel(id) == null) {
                val ty = NotifTypes.type(type)
                val imp = when (sound) { 0, 1 -> NotificationManager.IMPORTANCE_LOW; else -> NotificationManager.IMPORTANCE_DEFAULT }
                nm.createNotificationChannel(NotificationChannel(id, "${ty.title} · ${NotifTypes.SOUND_NAMES[sound.coerceIn(0, 3)]}", imp).apply {
                    setShowBadge(false)
                    if (sound == 3) { setSound(null, null); enableVibration(true); vibrationPattern = longArrayOf(0, 300, 150, 300) }
                    else if (sound < 2) { setSound(null, null); enableVibration(false) }
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC })
            }
        } catch (t: Throwable) { android.util.Log.w(NjApp.TAG, "channel $id", t) }
        return id
    }

    // ------------------------------------------------------------------ v12.0.3: post only when the content really changed
    /** Posts [n] under [id] unless the same content ([sig]) is already showing. A different content within 60 s of the last post is
     *  deferred (one refresh is scheduled for when the minute is over) — except at a day change ([sig] starts with the day key).
     *  Never cancels-and-reposts: an update replaces the notification in place, so its position and icon never move. */
    fun notifyStable(ctx: Context, id: Int, n: Notification, sig: String, force: Boolean = false): Boolean {
        val nm = ctx.getSystemService(NotificationManager::class.java); val sp = ctx.getSharedPreferences("nojum", Context.MODE_PRIVATE)
        val active = try { nm.activeNotifications.any { it.id == id } } catch (_: Throwable) { false }
        val prev = sp.getString("nsig.$id", null); val prevAt = sp.getLong("nsig.at.$id", 0L); val now = System.currentTimeMillis()
        if (!force && active && prev == sig) return false
        if (!force && active && prev != null && prev.substringBefore('|') == sig.substringBefore('|') && now - prevAt in 0 until 60_000L) {
            try { val am = ctx.getSystemService(AlarmManager::class.java)
                val pi = PendingIntent.getBroadcast(ctx, 33, Intent(ctx, Notif6Receiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                am.set(AlarmManager.RTC, prevAt + 61_000L, pi) } catch (_: Throwable) {}
            return false
        }
        nm.notify(id, n); sp.edit().putString("nsig.$id", sig).putLong("nsig.at.$id", now).apply(); return true
    }
    fun dayStart(s: Settings, now: Long): Long { val z = AppZone.of(s); return java.time.Instant.ofEpochMilli(now).atZone(z).toLocalDate().atStartOfDay(z).toInstant().toEpochMilli() }

    fun settings(ctx: Context) = Settings(AndroidKV(ctx))

    /** Settings + theme (incl. Material You palette) + data-layer configuration, for code running outside the UI. */
    fun prefs(ctx: Context): Settings {
        val s = settings(ctx)
        // 13.2.1 flicker fix: a background refresh (widgets, date notification, alerts — every minute and after each settings change)
        // re-ran Theme.load on its worker thread while the UI thread was drawing, rewriting the shared theme / colour / motion globals
        // under it mid-frame. When the app UI is running in this process the theme is already loaded (by the UI thread, from the
        // same settings), so workers only read it; a process without UI still loads it here.
        val ui = Theme.uiThread
        if (ui == null || !ui.isAlive || Thread.currentThread() === ui) { DynamicColor.install(ctx); Theme.load(s) }
        try { ir.nojum.calendar.gfx.data.Real.configure(s.hijriMethod, s.prayerMethod, s.showIntlDays, s.showAstroEvents); ir.nojum.calendar.gfx.data.Real.hijriAtMaghrib = s.kv.bool("cal.hijriMaghrib", false)
            ir.nojum.calendar.gfx.data.Real.setHijriAdjust(s.kv.int("cal.hijriAdj", 0), s.kv.str("cal.hijriStarts", "")) } catch (_: Throwable) {}
        // v12.1 (#133): the background process used the method defaults (no user Fajr/Isha/Asr/offsets, no elevation) while the
        // UI used PrayerPrefs → Classic and Minimal differed by a minute. Same settings + same elevation everywhere now.
        try { ir.nojum.calendar.gfx.data.Real.setPrayer(PrayerPrefs.settings(s.kv)); ir.nojum.calendar.gfx.data.Real.elevM = s.kv.float("place.elev", 0f).toDouble() } catch (_: Throwable) {}
        try { FontManager.load(ctx, s) } catch (_: Throwable) {}
        return s
    }

    fun art(ctx: Context, w: Int, h: Int, draw: (G2) -> Unit): Bitmap {
        val d = ctx.resources.displayMetrics.density
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(b); c.scale(d, d)
        NFont.scope(ctx) { draw(AndroidG2(ctx, c, d, w / d, h / d)) }; return b   // #103: app font loaded + notification digit setting
    }

    /** #104: monochrome app/concept small icon for every notification that is NOT the main date notification (id ID_TODAY).
     *  Only ID_TODAY may carry the day-number icon — an alert on a LOW channel (12.0.15) showed a second «۲» in the status bar. */
    fun appIcon(ctx: Context): Icon = Icon.createWithResource(ctx, R.drawable.ic_stat_app)

    /** Small icon with today's day number (white glyph, tinted by the system). ONLY for the main date notification (ID_TODAY). */
    fun dayIcon(ctx: Context, day: Int, month: Int = 0): Icon {
        val kv = settings(ctx).kv
        // v8: packaged monochrome VectorDrawables (what One UI / AOD render reliably):
        // notif.iconStyle 0 number (Black) · 1 number (Bold, v9 default) · 2 number (Regular) · 3 ring · 4 filled circle, digits cut out (v9: CCW shape → holes under both fill rules)
        //                 5 filled rounded square · 6 legacy dynamic shapes (alpha bitmap) · 7 app symbol only (no number)
        // v12: alpha bitmap of the digits (vector resources only as a fallback) — see StatusBmp
        val style = kv.int("notif.iconStyle", 1).let { if (it == 6) 1 else it }
        val fa = when (kv.int("notif.iconDigits", 0)) { 1 -> true; 2 -> false; else -> Fa.persian }
        return StatusBmp.icon(ctx, day.coerceIn(1, 31), fa, style)
    }

    /** White day-number glyph on transparency (the system tints it). Filled shapes get the digits cut out so they stay readable on AOD. */
    fun dayIconBitmap(ctx: Context, day: Int, month: Int, shape: Int, sizeDp: Int = 24): Bitmap {
        val d = ctx.resources.displayMetrics.density; val px = (sizeDp * d).toInt(); val s = px.toFloat()
        val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        val txt = Fa.norm(if (Fa.persian) Fa.d(day) else day.toString())
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = -1 }
        val shp = StatusIcon.path(shape, s)
        if (shp != null) {
            val ap = android.graphics.Path(); shp.replay({ x, y -> ap.moveTo(x, y) }, { x, y -> ap.lineTo(x, y) }, { a1, b1, x, y -> ap.quadTo(a1, b1, x, y) }, { a1, b1, c1, d1, x, y -> ap.cubicTo(a1, b1, c1, d1, x, y) }, { ap.close() })
            if (StatusIcon.filled(shape)) { p.style = android.graphics.Paint.Style.FILL } else { p.style = android.graphics.Paint.Style.STROKE; p.strokeWidth = s * .07f }
            c.drawPath(ap, p); p.style = android.graphics.Paint.Style.FILL
        }
        if (shape == 12) c.drawRect(s * .07f, s * .07f, s * .93f, s * .27f, p)
        val tp = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = -1; textAlign = android.graphics.Paint.Align.CENTER
            typeface = try { FontManager.face(2) } catch (_: Throwable) { android.graphics.Typeface.DEFAULT_BOLD }; isFakeBoldText = typeface == android.graphics.Typeface.DEFAULT
            if (StatusIcon.filled(shape)) xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_OUT) }
        fun t(str: String, cy: Float, size: Float) { tp.textSize = size; val fm = tp.fontMetrics; c.drawText(str, s / 2, cy - (fm.ascent + fm.descent) / 2f, tp) }
        when (shape) {
            10 -> t(txt, s * .54f, if (txt.length > 1) s * .78f else s * .95f)
            11 -> { t(txt, s * .44f, s * .6f); c.drawRect(s * .2f, s * .82f, s * .8f, s * .9f, p) }
            12 -> t(txt, s * .62f, s * .46f)
            13 -> { t(txt, s * .34f, s * .5f); c.drawRect(s * .18f, s * .6f, s * .82f, s * .65f, p); t(Fa.norm(if (Fa.persian) Fa.d(month) else month.toString()), s * .8f, s * .3f) }
            else -> t(txt, s * .53f, if (txt.length > 1) s * .5f else s * .62f)
        }
        return b
    }

    fun notifAllowed(ctx: Context) = Build.VERSION.SDK_INT < 33 || ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED

    fun showToday(ctx: Context) = showToday(ctx, false)
    fun showToday(ctx: Context, force: Boolean) = synchronized(renderLock) { showTodayLocked(ctx, force) }
    private fun showTodayLocked(ctx: Context, force: Boolean) {
        val s = prefs(ctx); val kv = s.kv
        val nm = ctx.getSystemService(NotificationManager::class.java)
        V6Android.bindNight(ctx)
        if (!s.ongoingNotification) { if (DateService.running) try { DateService.keepOnStop = false; ctx.stopService(Intent(ctx, DateService::class.java)) } catch (_: Throwable) {}; nm.cancel(ID_TODAY); return }
        if (!notifAllowed(ctx)) return
        // v12.0.11: one engine (Notif13) for the date notification; the older paths below run only if it throws
        // v13.1.2 (owner, top priority): the date notification is drawn with SYSTEM text (TextAppearance.Material.Notification.*, no
        // hard-coded ink) so it is readable on every shade — light, dark, translucent/blurred. The picture card (Notif13A, own colours
        // on an opaque card) runs only when the user picks «نمایش تصویری» (notif.render = 1).
        try { if (ir.nojum.calendar.gfx.ui.Notif13.render(kv) == 1 && Notif13A.post(ctx, s, force)) { StatusItems.post(ctx, s, Providers.today.today(System.currentTimeMillis(), s.lat.toDouble(), s.lon.toDouble(), ir.nojum.calendar.gfx.ui.WLegacy.zone(s).id), System.currentTimeMillis()); return } }
        catch (t: Throwable) { android.util.Log.e(NjApp.TAG, "notif13", t) }
        val now = System.currentTimeMillis()
        val t = Providers.today.today(now, s.lat.toDouble(), s.lon.toDouble(), ir.nojum.calendar.gfx.ui.WLegacy.zone(s).id)
        val wd = if (kv.bool("notif.weekday", true)) Fa.weekdays[t.weekday] + " " else ""
        val jal = "${Fa.d(t.jalali.d)} ${Fa.months[t.jalali.m - 1]} ${Fa.d(t.jalali.y)}"
        val greg = "${Fa.d(t.gregorian.d)} ${Fa.gMonths[t.gregorian.m - 1]} ${Fa.d(t.gregorian.y)}"
        val hij = "${Fa.d(t.hijri.d)} ${Fa.hMonths[t.hijri.m - 1]} ${Fa.d(t.hijri.y)}"
        val showJ = kv.bool("notif.cal.j", true); val showH = kv.bool("notif.cal.h", true); val showG = kv.bool("notif.cal.g", true)
        var prim = kv.int("notif.primary", s.calPrimary)
        val on = listOf(showJ, showH, showG)
        if (!on[prim]) prim = on.indexOfFirst { it }.let { if (it < 0) 0 else it }
        val cals = listOf(jal, hij, greg)
        val title = wd + cals[prim]
        val others = (0..2).filter { it != prim && on[it] }.map { cals[it] }
        val line2 = others.joinToString(ir.nojum.calendar.gfx.ui.UiText.SEP)
        val parts = ArrayList<String>()
        if (kv.bool("notif.moon", true)) parts += "ماه در ${t.moonSignFa}" + (if (t.qamarDarAqrab) " (قمر در عقرب)" else "") + " · ${t.moonPhaseName}"
        if (s.notifShowHour) parts += "ساعت ${t.planetaryHourFa} · روز ${t.saadNahsFa}"
        val np = if (kv.bool("notif.prayerLine", true)) try { PrayerPlan.nextMain(s, now)?.let { "${it.first.titleFa} ${Alerts.fmt(it.second)}" } ?: "" } catch (_: Throwable) { "" } else ""
        if (np.isNotEmpty()) parts += np
        val sunL = if (kv.bool("notif.sun", true)) "طلوع ${minFa(t.sunrise)}، ظهر ${minFa(t.noon)}، غروب ${minFa(t.sunset)}" else ""
        val occ = if (kv.bool("notif.occasion", true)) t.occasions.firstOrNull { it.kind != 3 }?.title ?: "" else ""
        val cd = if (kv.bool("notif.countdown", true)) try {
            val z = AppZone.of(s); val off = ir.nojum.calendar.core.AppTime.offsetSec(z, now) / 60; val today = ir.nojum.calendar.cal.CalMath.jdnOfMillis(now, off)
            Personal.items(kv).map { it to Personal.daysLeft(it, today) }.filter { it.second >= 0 }.minByOrNull { it.second }?.let { (it2, d) -> if (d == 0) "امروز: ${it2.title}" else "${Fa.d(d)} روز تا ${it2.title}" } ?: "" } catch (_: Throwable) { "" } else ""
        val detail = listOf(parts.joinToString(ir.nojum.calendar.gfx.ui.UiText.SEP), sunL, listOf(occ, cd).filter { it.isNotEmpty() }.joinToString(ir.nojum.calendar.gfx.ui.UiText.SEP)).filter { it.isNotEmpty() }
        val align = kv.int("notif.align", 0)          // 0 right, 1 centre, 2 left
        val mode = if (kv.int("n6.render", 0) == 0) 3 else kv.int("notif.mode2", 1)   // 0 system, 1 crisp custom text, 2 artwork, 3 v6 artwork
        val iconCal = kv.int("notif.iconCal", prim)
        val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val b = (if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, CH_TODAY) else @Suppress("DEPRECATION") Notification.Builder(ctx))
            .setSmallIcon(StatusItems.mainIcon(ctx, s, t))
            .setContentTitle(title).setContentText(line2.ifEmpty { detail.firstOrNull() ?: "" })
            .setOngoing(true).setShowWhen(false).setContentIntent(open).setColor(kv.int("notif.color", 0).takeIf { it != 0 } ?: NotifInk.of(false).primary)   /* 13.2.2: scheme accent, the system adapts it per shade */.setCategory(Notification.CATEGORY_STATUS)
            .setVisibility(lockVis(kv)).setOnlyAlertOnce(true)
        if (lockVis(kv) == Notification.VISIBILITY_PRIVATE) b.setPublicVersion((if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, CH_TODAY) else @Suppress("DEPRECATION") Notification.Builder(ctx))
            .setSmallIcon(StatusItems.mainIcon(ctx, s, t)).setContentTitle(title).setOngoing(true).setShowWhen(false).setCategory(Notification.CATEGORY_STATUS).build())
        // v12.0.3: fixed `when` (start of the day) + stable sort key + its own group → the system never re-sorts it on an update
        val day0 = dayStart(s, now); val dayKey = "d$day0"
        b.setWhen(day0).setShowWhen(false).setOnlyAlertOnce(true).setOngoing(true).setSortKey("0nojum.date").setGroup("nojum.date")
        @Suppress("DEPRECATION") b.setPriority(Notification.PRIORITY_LOW)
        if (kv.bool("notif.subText", false)) b.setSubText(if (t.qamarDarAqrab) "قمر در عقرب" else t.moonSignFa)
        // 13.2.2: holiday red only on the holiday date itself (no red header tint)
        val prayers = if (kv.bool("notif.prayerRow", true)) try {
            val z = AppZone.of(s); val d0 = java.time.Instant.ofEpochMilli(now).atZone(z).toLocalDate()
            PrayerPlan.times(s, now).filter { java.time.Instant.ofEpochMilli(it.second).atZone(z).toLocalDate() == d0 }
                .filter { it.first.name in setOf("FAJR", "SUNRISE", "DHUHR", "ASR", "MAGHRIB", "ISHA") }.take(6).map { it.first.titleFa to Alerts.fmt(it.second) }
        } catch (_: Throwable) { emptyList() } else emptyList()
        // ---- v12 (default): STANDARD notification. Collapsed = the system's own title/text row; expanded = notif12_big.xml
        // (system text appearances, wrap_content rows, autosizing prayer cells, a system-ticked Chronometer). No bitmaps, so
        // nothing is cropped or scaled by One UI and the phone's font size / light-dark shade are respected.
        if (ir.nojum.calendar.gfx.ui.Notif13.render(kv) == 0 || kv.int("n12.style", 0) == 0) try {
            val z = AppZone.of(s); val d0 = java.time.Instant.ofEpochMilli(now).atZone(z).toLocalDate()
            val pts = try { PrayerPlan.times(s, now).filter { java.time.Instant.ofEpochMilli(it.second).atZone(z).toLocalDate() == d0 && it.first.name in setOf("FAJR", "SUNRISE", "DHUHR", "SUNSET", "MAGHRIB", "ISHA", "MIDNIGHT") }   // #70: «غروب» added
                .map { Triple(NotifV8.SHORT[it.first.name] ?: it.first.titleFa, DateFmt.digits(Alerts.fmt(it.second)), it.second) } } catch (_: Throwable) { emptyList() }
            // v12.0.3: countdown target = first main time ≥ 30 s away, rolling over to tomorrow's Fajr (never «۰ دقیقه», never negative)
            val tgt = try { PrayerPlan.times(s, now).filter { it.first.name in setOf("FAJR", "SUNRISE", "DHUHR", "MAGHRIB", "ISHA", "MIDNIGHT") }.firstOrNull { it.second - now >= 30_000L } } catch (_: Throwable) { null }
            val nextI = if (tgt == null) -1 else pts.indexOfFirst { it.third == tgt.second }
            // 13.2.3: the text is composed by StdNotif (shared with the screenshot / gate harness): red day number + date on holidays and
            // Fridays (no «تعطیل» word), «،» between dates, moon / verdict / planetary hour as separate short lines, occasions with a marker
            ir.nojum.calendar.gfx.ui.Notif13.zone = z   // the day (and the Moon's sign change) in the app zone
            val sm = ir.nojum.calendar.gfx.ui.StdNotif.compose(kv, t, pts, nextI, prim, title, others, cd, s.notifShowHour, NText.k(kv))
            val titleS = sm.title; val subS = sm.sub; val red = sm.red; val dayS = sm.day; val det = ArrayList(sm.detail)
            val occ = sm.occHoliday + sm.occOther
            val occH = sm.occHoliday.joinToString("\n"); val occN = sm.occOther.joinToString("\n")
            val big = NText.rv(ctx, kv, "n12_date"); val small = NText.rv(ctx, kv, "n12_small")
            fun rid(n: String) = ctx.resources.getIdentifier(n, "id", ctx.packageName)
            val iT = rid("s_title"); val iS = rid("s_sub")
            for (r in listOf(big, small)) { r.setTextViewText(iT, titleS); r.setTextViewText(iS, subS); NText.style(r, kv, iT, NText.TITLE_SP); NText.style(r, kv, iS, NText.BODY_SP)
 }
            // 13.2.3: the big day number (error colour on holidays / Fridays, primary otherwise) and a red date title on those days —
            // light and dark tones of the notification scheme (SysNight.color: SystemUI picks per mode on Android 12+)
            run { val iD = rid("s_day"); if (iD != 0) { big.setTextViewText(iD, dayS); val inkL = NotifInk.of(false); val inkD = NotifInk.of(true)
                if (red) SysNight.color(ctx, big, iD, "setTextColor", inkL.error, inkD.error) else if (SysNight.dual) SysNight.color(ctx, big, iD, "setTextColor", inkL.primary, inkD.primary)
                if (red) for (r in listOf(big, small)) SysNight.color(ctx, r, iT, "setTextColor", inkL.error, inkD.error) } }
            // ≤ 6 prayer cells in one row; at the two largest text sizes (or > 6 items) they split into rows of 3 so each time keeps its width
            val split = NText.k(kv) >= 1.12f
            // #70: 7 times (with «غروب») → 4 + 3 on two rows; ≤ 6 keep the single row unless the text is large
            val nP = sm.prayers.size; val split2 = sm.split; val row1 = sm.row1
            val slot = IntArray(pts.size) { i -> if (i < row1) i else 6 + (i - row1) }
            for (c in 0 until 9) big.setViewVisibility(rid("s_c$c"), android.view.View.GONE)
            if (!split2) big.setViewVisibility(rid("s_prow2"), android.view.View.GONE)
            if (pts.isEmpty() || !kv.bool("notif.prayerRow", true)) { big.setViewVisibility(rid("s_prow"), android.view.View.GONE); big.setViewVisibility(rid("s_prow2"), android.view.View.GONE) }
            else for ((i, p) in pts.withIndex()) { if (i >= nP || slot[i] > 8) break; val c = slot[i]
                big.setViewVisibility(rid("s_c$c"), android.view.View.VISIBLE)
                val li = rid("s_l$c"); val ti = rid("s_t$c")
                big.setTextViewText(li, p.first); big.setTextViewText(ti, p.second)
                NText.style(big, kv, li, 12f, false); NText.style(big, kv, ti, 14.5f, false)
                big.setInt(rid("s_c$c"), "setBackgroundResource", if (i == nextI) R.drawable.n_pill else 0) }   // v13.1.2: pill, system ink
            val tgtLabel = tgt?.let { NotifV8.SHORT[it.first.name] ?: it.first.titleFa } ?: ""
            // 13.2.2 (owner: «تکرار»): «بعدی: … ساعت …» repeated the highlighted cell of the prayer row → shown only as the live
            // countdown (sec.notif) or when the next time is not in the row (rolled over to tomorrow)
            if (tgt != null && Build.VERSION.SDK_INT >= 24 && kv.bool("sec.notif", false)) {
                // system-ticked Chronometer: live seconds without re-posting the notification
                big.setTextViewText(rid("s_clabel"), "تا $tgtLabel:"); NText.style(big, kv, rid("s_clabel"), NText.BODY_SP, false)
                big.setChronometer(rid("s_chrono"), android.os.SystemClock.elapsedRealtime() + (tgt.second - now), null, true)
                big.setChronometerCountDown(rid("s_chrono"), true); NText.style(big, kv, rid("s_chrono"), NText.BODY_SP, false)
            } else if (tgt != null && (nextI < 0 || pts.isEmpty() || !kv.bool("notif.prayerRow", true) || ir.nojum.calendar.gfx.ui.Simple.on)) { big.setTextViewText(rid("s_clabel"), DateFmt.digits("بعدی: $tgtLabel ساعت ${Alerts.fmt(tgt.second)}")); NText.style(big, kv, rid("s_clabel"), NText.BODY_SP, false); big.setViewVisibility(rid("s_chrono"), android.view.View.GONE) }
            else big.setViewVisibility(rid("s_crow"), android.view.View.GONE)
            big.setTextViewText(rid("s_detail"), det.joinToString("\n")); NText.style(big, kv, rid("s_detail"), NText.BODY_SP)
            for ((idn, txt) in listOf("s_occh" to occH, "s_occ" to occN)) { val i = rid(idn); if (i == 0) continue
                if (txt.isEmpty() || ir.nojum.calendar.gfx.ui.Simple.on) big.setViewVisibility(i, android.view.View.GONE) else { big.setTextViewText(i, NText.nbWords(txt)); NText.style(big, kv, i, NText.BODY_SP) } }
            if (ir.nojum.calendar.gfx.ui.Simple.on) { det.clear(); for (r in listOf("s_prow", "s_prow2")) big.setViewVisibility(rid(r), android.view.View.GONE) }   // «حالت ساده»: date + next adhan only
            if (det.isEmpty()) big.setViewVisibility(rid("s_detail"), android.view.View.GONE)
            b.setContentTitle(titleS).setContentText(subS.ifEmpty { occ.firstOrNull() ?: det.firstOrNull() ?: "" })
            b.setStyle(Notification.DecoratedCustomViewStyle()).setCustomContentView(small).setCustomBigContentView(big)
            val sig = listOf(dayKey, titleS, subS, det.joinToString("\n"), occH, occN, pts.joinToString { it.first + it.second }, nextI, tgt?.second ?: 0L, kv.bool("sec.notif", false),
                NText.font(kv), NText.k(kv), kv.int("n12.align", 0), t.isHolidayToday, red, dayS, StatusItems.mainSig(kv, t), SysNight.token(ctx)).joinToString("|")
            postToday(ctx, kv, b.build(), sig); StatusItems.post(ctx, s, t, now)
            return
        } catch (t3: Throwable) { android.util.Log.w(NjApp.TAG, "standard notif", t3) }
        // ---- v8: one merged rich card (default). Items, order, layout and style are user-chosen; ≤64 dp collapsed, ≤256 dp expanded.
        if (kv.int("n8.mode", 1) == 1) try {
            val z = AppZone.of(s); val d0 = java.time.Instant.ofEpochMilli(now).atZone(z).toLocalDate()
            val defP = setOf("FAJR", "SUNRISE", "DHUHR", "ASR", "SUNSET", "MAGHRIB", "ISHA", "MIDNIGHT")
            val pts = try { PrayerPlan.times(s, now).filter { java.time.Instant.ofEpochMilli(it.second).atZone(z).toLocalDate() == d0 && kv.bool("n8.p.${it.first.name}", it.first.name in defP) }
                .map { NotifV8.Prayer(it.first.name, NotifV8.SHORT[it.first.name] ?: it.first.titleFa, DateFmt.digits(Alerts.fmt(it.second)), it.second) } } catch (_: Throwable) { emptyList() }
            // v12.0.3: rollover target (≥ 30 s away), tomorrow's Fajr after the last time of today
            val tomorrowP = try { PrayerPlan.times(s, now).firstOrNull { java.time.Instant.ofEpochMilli(it.second).atZone(z).toLocalDate() != d0 && it.second > now && it.first.name == "FAJR" }
                ?.let { NotifV8.Prayer(it.first.name, NotifV8.SHORT[it.first.name] ?: it.first.titleFa, DateFmt.digits(Alerts.fmt(it.second)), it.second) } } catch (_: Throwable) { null }
            val primDay = when (prim) { 1 -> t.hijri.d; 2 -> t.gregorian.d; else -> t.jalali.d }
            val monthYear = when (prim) { 1 -> "${Fa.hMonths[t.hijri.m - 1]} ${Fa.d(t.hijri.y)}"; 2 -> "${Fa.gMonths[t.gregorian.m - 1]} ${Fa.d(t.gregorian.y)}"; else -> "${Fa.months[t.jalali.m - 1]} ${Fa.d(t.jalali.y)}" }
            val title8 = DateFmt.digits((if (kv.bool("notif.weekday", true)) Fa.weekdays[t.weekday] + ir.nojum.calendar.gfx.ui.UiText.SEP else "") + monthYear)
            val sub8 = DateFmt.digits(others.joinToString(ir.nojum.calendar.gfx.ui.UiText.SEP))
            val lines = HashMap<String, String>()
            lines["moon"] = DateFmt.digits("ماه در ${t.moonSignFa}" + (if (t.qamarDarAqrab) " · قمر در عقرب" else "") + " · ${t.moonPhaseName}")
            lines["saad"] = DateFmt.digits("امروز ${t.saadNahsFa} · ساعت ${t.planetaryHourFa}")
            if (sunL.isNotEmpty() || true) lines["sun"] = DateFmt.digits("طلوع ${minFa(t.sunrise)}، ظهر ${minFa(t.noon)}، غروب ${minFa(t.sunset)}")
            if (cd.isNotEmpty()) lines["countdown"] = DateFmt.digits(cd)
            kv.str("n8.wx", "").let { if (it.isNotEmpty()) lines["weather"] = DateFmt.digits(it) }
            kv.str("n8.fx", "").let { if (it.isNotEmpty()) lines["currency"] = DateFmt.digits(it) }
            run { val y = t.jalali.y; val a = ir.nojum.calendar.cal.Jalali.toJdn(y, 1, 1); val len = ir.nojum.calendar.cal.Jalali.yearLength(y)
                val today = ir.nojum.calendar.cal.Jalali.toJdn(y, t.jalali.m, t.jalali.d); val done = today - a + 1
                lines["year"] = DateFmt.digits("روز ${Fa.d(done)} از ${Fa.d(len)} سال · ${Fa.d((done * 100 / len))}٪ گذشته · ${Fa.d(len - done)} روز مانده") }
            val order = kv.str("n8.order", "").split(',').filter { id -> NotifV8.ITEMS.any { it.first == id } }.let { sv -> sv + NotifV8.ITEMS.map { it.first }.filter { it !in sv } }
            val on = NotifV8.ITEMS.map { it.first }.filter { kv.bool("n8.on.$it", it in NotifV8.DEFAULT_ON) }.toSet()
            val data = NotifV8.Data(DateFmt.digits(Fa.d(primDay)), title8, sub8, t.isHolidayToday && kv.bool("notif.holidayRed", true), t.moonIllum.toFloat(), t.moonWaxing,
                pts, now, if (kv.bool("notif.occasion", true)) t.occasions.filter { it.kind != 3 }.take(6).map { DateFmt.digits(it.title) to it.holiday } else emptyList(),
                lines, order, on, s.placeName, tomorrowP)
            val nextP = NotifV8.target(data)
            NotifV8.layout = kv.int("n8.layout", NotifV8.CLEAN)
            val st = V6Android.style(kv, t.isHolidayToday)
            val d = ctx.resources.displayMetrics.density; val wDp = (ctx.resources.displayMetrics.widthPixels / d - 56f).coerceIn(220f, 460f)
            val line1 = nextP?.let { DateFmt.digits(NotifV8.countdown(it, now)) } ?: sub8
            val sm = art(ctx, (wDp * d).toInt(), (NotifV8.COLLAPSED_MAX * d).toInt()) { g -> Measure.g = g; NotifV8.collapsed(g, wDp, NotifV8.COLLAPSED_MAX, st, data, line1) }
            val (_, hB) = NotifV8.plan(null, wDp, st, data)
            val bg = art(ctx, (wDp * d).toInt(), (hB * d).toInt()) { g -> Measure.g = g; NotifV8.expanded(g, wDp, hB, st, data) }
            val rv = RemoteViews(ctx.packageName, R.layout.notif_body); rv.setImageViewBitmap(R.id.notif_image, sm)
            val rb = RemoteViews(ctx.packageName, R.layout.notif_body); rb.setImageViewBitmap(R.id.notif_image, bg)
            b.setContentTitle(title8).setContentText(line1)
            b.setStyle(Notification.DecoratedCustomViewStyle()).setCustomContentView(rv).setCustomBigContentView(rb)
            // system-ticked countdown to the next adhan in the header: no wakeups needed (Chronometer)
            if (nextP != null && kv.bool("n8.chrono", false) && Build.VERSION.SDK_INT >= 24) { b.setShowWhen(true).setWhen(nextP.ms).setUsesChronometer(true).setChronometerCountDown(true) }
            val sig = listOf(dayKey, title8, sub8, line1, lines.toSortedMap().toString(), data.occasions.toString(), nextP?.ms ?: 0L, NotifV8.layout, kv.int("notif.size", 1), wDp, StatusItems.mainSig(kv, t)).joinToString("|")
            postToday(ctx, kv, b.build(), sig); StatusItems.post(ctx, s, t, now)
            return
        } catch (t2: Throwable) { android.util.Log.w(NjApp.TAG, "v8 notif", t2) }
        when (mode) {
            0 -> b.setStyle(Notification.BigTextStyle().bigText((listOf(line2) + detail).filter { it.isNotEmpty() }.joinToString("\n") +
                    (if (prayers.isNotEmpty()) "\n" + prayers.joinToString(ir.nojum.calendar.gfx.ui.UiText.SEP) { "${it.first} ${it.second}" } else "")))
            1 -> try {
                val grav = when (align) { 1 -> android.view.Gravity.CENTER_HORIZONTAL; 2 -> android.view.Gravity.LEFT; else -> android.view.Gravity.RIGHT }
                val sz = when (kv.int("notif.size", 1)) { 0 -> .9f; 2 -> 1.15f; 3 -> 1.3f; else -> 1f }
                fun fill(rv: RemoteViews, big: Boolean) {
                    rv.setTextViewText(R.id.n_title, title); rv.setTextViewText(R.id.n_line2, if (big) line2.ifEmpty { detail.firstOrNull() ?: "" } else (line2.ifEmpty { detail.firstOrNull() ?: "" }))
                    for (id in if (big) intArrayOf(R.id.n_title, R.id.n_line2, R.id.n_line3) else intArrayOf(R.id.n_title, R.id.n_line2)) {
                        rv.setInt(id, "setGravity", grav or android.view.Gravity.CENTER_VERTICAL)
                        rv.setFloat(id, "setTextScaleX", 1f)
                    }
                    rv.setTextViewTextSize(R.id.n_title, android.util.TypedValue.COMPLEX_UNIT_SP, (if (big) 15.5f else 14.5f) * sz)
                    rv.setTextViewTextSize(R.id.n_line2, android.util.TypedValue.COMPLEX_UNIT_SP, 13f * sz)
                    // v13.1.2: no hard-coded title ink (accent/red were unreadable on dark shades); system TextAppearance only
                    if (big) {
                        val rest = detail.joinToString("\n"); rv.setTextViewText(R.id.n_line3, rest)
                        rv.setViewVisibility(R.id.n_line3, if (rest.isEmpty()) android.view.View.GONE else android.view.View.VISIBLE)
                        rv.setTextViewTextSize(R.id.n_line3, android.util.TypedValue.COMPLEX_UNIT_SP, 12.5f * sz)
                        val ids = intArrayOf(R.id.n_p0, R.id.n_p1, R.id.n_p2, R.id.n_p3, R.id.n_p4, R.id.n_p5)
                        if (prayers.isEmpty()) rv.setViewVisibility(R.id.n_prow, android.view.View.GONE)
                        else for ((i, id) in ids.withIndex()) { val p = prayers.getOrNull(i); rv.setTextViewText(id, if (p == null) "" else "${p.first}\n${p.second}")
                            rv.setTextViewTextSize(id, android.util.TypedValue.COMPLEX_UNIT_SP, 11.5f * sz) }
                    }
                }
                val small = RemoteViews(ctx.packageName, R.layout.notif_text); fill(small, false)
                val big = RemoteViews(ctx.packageName, R.layout.notif_text_big); fill(big, true)
                b.setStyle(Notification.DecoratedCustomViewStyle()).setCustomContentView(small).setCustomBigContentView(big)
            } catch (t2: Throwable) { android.util.Log.w(NjApp.TAG, "text notif", t2) }
            3 -> try {
                val d = ctx.resources.displayMetrics.density; val wDp = (ctx.resources.displayMetrics.widthPixels / d - 56f).coerceIn(220f, 460f)
                val st = V6Android.style(kv, t.isHolidayToday)
                val dayN = DateFmt.digits(Fa.d(when (iconCal) { 1 -> t.hijri.d; 2 -> t.gregorian.d; else -> t.jalali.d }))
                val t1 = DateFmt.digits(title); val l2 = DateFmt.digits(line2); val extra = detail.map { DateFmt.digits(it) }
                val smH = NotifArt6.dateHeight(st.size, 0) - 6f
                val sm = art(ctx, (wDp * d).toInt(), (smH * d).toInt()) { g -> NotifArt6.date(g, wDp, smH, st, dayN, t1, l2, "") }
                val bigH = NotifArt6.dateHeight(st.size, extra.size)
                val bg = art(ctx, (wDp * d).toInt(), (bigH * d).toInt()) { g -> NotifArt6.date(g, wDp, bigH, st, dayN, t1, l2, extra.firstOrNull() ?: "", extra.drop(1)) }
                val rv = RemoteViews(ctx.packageName, R.layout.notif_body); rv.setImageViewBitmap(R.id.notif_image, sm)
                val rb = RemoteViews(ctx.packageName, R.layout.notif_body); rb.setImageViewBitmap(R.id.notif_image, bg)
                b.setStyle(Notification.DecoratedCustomViewStyle()).setCustomContentView(rv).setCustomBigContentView(rb)
            } catch (t2: Throwable) { android.util.Log.w(NjApp.TAG, "v6 notif", t2) }
            else -> try {
                val d = ctx.resources.displayMetrics.density; val wDp = (ctx.resources.displayMetrics.widthPixels / d - 56f).coerceIn(220f, 460f)
                val st = NotifArt.Style(align, kv.int("notif.bg", 1), kv.int("notif.size", 1), t.isHolidayToday, Theme.accent)
                val sm = art(ctx, (wDp * d).toInt(), (46f * d).toInt()) { g -> NotifArt.collapsed(g, wDp, 46f, title, line2.ifEmpty { detail.firstOrNull() ?: "" }, st) }
                val bigH = 64f + detail.size * 20f + (if (prayers.isNotEmpty()) 50f else 0f)
                val bg = art(ctx, (wDp * d).toInt(), (bigH * d).toInt()) { g -> NotifArt.expanded(g, wDp, bigH, title, line2, detail, prayers, t.moonIllum.toFloat(), t.moonWaxing, st) }
                val rv = RemoteViews(ctx.packageName, R.layout.notif_body); rv.setImageViewBitmap(R.id.notif_image, sm)
                val rb = RemoteViews(ctx.packageName, R.layout.notif_body); rb.setImageViewBitmap(R.id.notif_image, bg)
                b.setStyle(Notification.DecoratedCustomViewStyle()).setCustomContentView(rv).setCustomBigContentView(rb)
            } catch (t2: Throwable) { android.util.Log.w(NjApp.TAG, "custom notif", t2) }
        }
        postToday(ctx, kv, b.build(), listOf(dayKey, title, line2, detail.joinToString("\n"), prayers.toString(), mode, StatusItems.mainSig(kv, t)).joinToString("|"))
        StatusItems.post(ctx, s, t, now)
    }

    /** review H3: «اعلان ثابت» (nt.fgs) is honoured in EVERY rendering mode, not only the picture card (Notif13A, which does the
     *  same itself): on → [DateService] owns the date notification (started at once), off → the service stops and the notification
     *  stays as a plain ongoing one (detached, re-posted). A change of the switch always re-posts. */
    fun syncDateService(ctx: Context, kv: KV, n: Notification): Boolean {
        val want = kv.bool("nt.fgs", false)
        if (want) {
            DateService.latest = n
            if (!DateService.running) {
                try { val i = Intent(ctx, DateService::class.java)
                    if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
                } catch (t: Throwable) { android.util.Log.w(NjApp.TAG, "date fgs not allowed now → plain ongoing", t) }
                return true
            }
        } else if (DateService.running) {
            try { DateService.keepOnStop = true; ctx.stopService(Intent(ctx, DateService::class.java)) } catch (_: Throwable) {}
            return true
        }
        return false
    }
    private fun postToday(ctx: Context, kv: KV, n: Notification, sig: String, force: Boolean = false): Boolean {
        val changed = try { syncDateService(ctx, kv, n) } catch (t: Throwable) { android.util.Log.w(NjApp.TAG, "date fgs", t); false }
        return notifyStable(ctx, ID_TODAY, n, sig + "|fgs=" + kv.bool("nt.fgs", false), force || changed)
    }
    private fun minFa(m: Int) = if (m < 0) "—" else Fa.time((m / 60) % 24, m % 60)

    fun canExact(ctx: Context): Boolean { val am = ctx.getSystemService(AlarmManager::class.java); return Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms() }

    /** Schedules the next refresh at local midnight (+5 s); exact when allowed, otherwise an inexact while-idle alarm. */
    fun scheduleDaily(ctx: Context) {
        val s = settings(ctx); val zz = AppZone.of(s)
        val hm = s.kv.bool("cal.hijriMaghrib", false)
        val mg = if (hm) try { PrayerPlan.times(s, System.currentTimeMillis()).firstOrNull { it.first == PrayerTime.MAGHRIB && it.second > System.currentTimeMillis() }?.second ?: -1L } catch (_: Throwable) { -1L } else -1L
        DayChange.schedule(ctx, zz.id, mg, hm)
    }

    /** Everything that must be refreshed when the day changes. Each part is isolated so one failure doesn't stop the rest. */
    /** v9 lock-screen mode: 0 public (default), 1 private with a date-only public version, 2 hidden on the lock screen. */
    fun lockVis(kv: KV): Int = when (kv.int("notif.lockMode", if (kv.bool("notif.lock", true)) 0 else 1)) { 1 -> Notification.VISIBILITY_PRIVATE; 2 -> Notification.VISIBILITY_SECRET; else -> Notification.VISIBILITY_PUBLIC }

    /** Direct boot (before the first unlock): minimal silent date notification from the device-protected mirror. */
    fun directBoot(ctx: Context) {
        if (!notifAllowed(ctx)) return
        val d = DayChange.dp(ctx); if (!d.getBoolean("notif.ongoing", true)) return
        val tz = d.getString("place.tz", "") ?: ""
        val z = DayMath.zone(tz); val off = ir.nojum.calendar.core.AppTime.offsetSec(z, java.time.Instant.now()) / 60
        val jdn = CalMath.jdnOfMillis(System.currentTimeMillis(), off); val j = ir.nojum.calendar.cal.Jalali.fromJdn(jdn)
        Fa.withDigits(d.getBoolean("ui.faDigits", true)) {   // app #10: direct-boot digits on this thread only
            val style = d.getInt("notif.iconStyle", 1); val fa = when (d.getInt("notif.iconDigits", 0)) { 1 -> true; 2 -> false; else -> Fa.persian }
            val pre = when (style) { 1 -> "ic_statb_"; 2 -> "ic_statm_"; 3 -> "ic_statr_"; 4 -> "ic_statc_"; 5 -> "ic_stats_"; else -> "ic_statb_" }
            val id = ctx.resources.getIdentifier(pre + (if (fa) "fa_" else "en_") + j.day, "drawable", ctx.packageName)
            val title = "${Fa.weekdays[CalMath.weekdaySat0(jdn)]} ${Fa.d(j.day)} ${Fa.months[j.month - 1]} ${Fa.d(j.year)}"
            val b = (if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, CH_TODAY) else @Suppress("DEPRECATION") Notification.Builder(ctx))
                .setSmallIcon(StatusBmp.icon(ctx, j.day, fa, if (style == 6) 1 else style)).setContentTitle(title)
                .setContentText("پس از باز کردن قفل گوشی، جزئیات کامل نمایش داده می‌شود").setOngoing(true).setShowWhen(false).setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_STATUS).setVisibility(Notification.VISIBILITY_PUBLIC)
            // #103: credential storage is locked in direct boot → app font = bundled Vazirmatn, digits from the device-protected copy
            try { val p = Fa.persian; b.setContentTitle(NFont.dig(p, title)); val sm = RemoteViews(ctx.packageName, R.layout.n14_img_r)
                SysNight.apply(sm, R.id.n14_img, SysNight.render(ctx) { dk -> NFont.textBitmap(ctx, 0, p, title, listOf("پس از باز کردن قفل گوشی، جزئیات کامل نمایش داده می‌شود"), 1f, 0, 1, dk, true) })   // 13.2.2: was always light ink
                b.setStyle(Notification.DecoratedCustomViewStyle()).setCustomContentView(sm) } catch (t: Throwable) { android.util.Log.w(NjApp.TAG, "db nfont", t) }
            ctx.getSystemService(NotificationManager::class.java).notify(ID_TODAY, b.build())
        }
    }

    fun refreshAll(ctx: Context) = refreshAll(ctx, "")
    /** Runs [block] under the background render lock (widgets drawn outside refreshAll). */
    fun <T> rendering(block: () -> T): T = synchronized(renderLock) { block() }
    /** Reasons after which the date notification is re-posted even when its content looks unchanged (a placeholder from direct boot,
     *  a killed process, or a settings change must never be kept because of the «same content» shortcut). */
    val FORCE_WHY = setOf("uimode", "settings", "boot_completed", "locked_boot_completed", "quickboot_poweron", "my_package_replaced", "process", "user_unlocked")
    /** review M10: every background render (date notification, widgets, alerts) runs under ONE lock — two refreshes never overlap,
     *  redo the same bitmaps, or interleave their temporary global settings (theme, digits, prayer configuration). */
    private val renderLock = Any()
    private val refreshExec = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "nojum-refresh").apply { priority = Thread.NORM_PRIORITY - 1; isDaemon = true } }
    private val refreshPending = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    /** review M10: UI-side refresh requests go through one worker thread; a request equal to one still waiting in the queue is merged
     *  into it (a burst of setting changes renders once, not once per tap on its own raw thread). */
    fun refreshAsync(ctx: Context, why: String = "", before: (() -> Unit)? = null) {
        val c = ctx.applicationContext ?: ctx
        val key = why + (if (before != null) "+pre" else "")
        if (!refreshPending.add(key)) return
        try { refreshExec.execute {
            refreshPending.remove(key)
            try { NjApp.warmUpBlocking(c); before?.invoke(); refreshAll(c, why) } catch (t: Throwable) { android.util.Log.e(NjApp.TAG, "refresh", t) }
        } } catch (t: Throwable) { refreshPending.remove(key); android.util.Log.w(NjApp.TAG, "refresh queue", t) }
    }
    fun refreshAll(ctx: Context, why: String, widgets: Boolean = true) = synchronized(renderLock) { refreshAllLocked(ctx, why, widgets) }
    private fun refreshAllLocked(ctx: Context, why0: String, widgets: Boolean) {
        // 13.2.2: a system day/night (or colour scheme) change since the last render → everything is re-posted, alerts included
        val why = try { prefs(ctx); if (why0 != "uimode" && SysNight.changed(ctx)) "uimode" else why0 } catch (_: Throwable) { why0 }
        try { if (why.isNotEmpty()) DayChange.mark(ctx, why) } catch (_: Throwable) {}
        // v12.0.11: the notification first (it is what the user sees), alarms after
        try { showToday(ctx, why in FORCE_WHY) } catch (t: Throwable) { android.util.Log.e(NjApp.TAG, "notification", t) }
        // #81: widgets right after the notification (before alarms), so a slow boot never leaves them blank
        if (widgets) { try { DateWidget.updateAll(ctx) } catch (t: Throwable) { android.util.Log.e(NjApp.TAG, "widget", t) }
            try { ArtWidget.updateAll(ctx) } catch (t: Throwable) { android.util.Log.e(NjApp.TAG, "widgets", t) } }
        try { Alerts.scheduleAll(ctx) } catch (t: Throwable) { android.util.Log.e(NjApp.TAG, "alerts", t) }
        try { Notif6.showAll(ctx) } catch (t: Throwable) { android.util.Log.e(NjApp.TAG, "notif6", t) }
        if (why == "uimode" || why == "settings") try { Alerts.repostLive(ctx) } catch (t: Throwable) { android.util.Log.e(NjApp.TAG, "repost alerts", t) }
        try { SysNight.mark(ctx) } catch (_: Throwable) {}
        try { IconSwitcher.apply(ctx) } catch (t: Throwable) { android.util.Log.e(NjApp.TAG, "icon", t) }
        try { scheduleDaily(ctx) } catch (t: Throwable) { android.util.Log.e(NjApp.TAG, "alarm", t) }
        try { Jobs.schedule(ctx) } catch (t: Throwable) { android.util.Log.e(NjApp.TAG, "jobs", t) }
        try { DayChange.mirror(ctx); val s = settings(ctx); DayChange.sp(ctx).edit().putLong("diag.postedDay", DayMath.dayKey(System.currentTimeMillis(), AppZone.of(s).id)).apply() } catch (_: Throwable) {}
    }

    /** #83 battery: after an alarm fires only what can change within the day is redone (notification, widgets, the next alarms).
     *  The launcher-icon alias switch (PackageManager component changes make launchers reload), the midnight alarm and the
     *  job re-check stay with the day-change / boot / settings refreshes. */
    /** v12.2 battery (review M4): a planetary-hour boundary only changes the notification's hour line and the two widgets that
     *  show the hour (AstroWidget, W9Saad); everything else stays as drawn. */
    fun refreshHourOnly(ctx: Context) { synchronized(renderLock) {
        if (try { prefs(ctx); SysNight.changed(ctx) } catch (_: Throwable) { false }) { refreshAllLocked(ctx, "uimode", true); return }   // 13.2.2
        try { showToday(ctx, false) } catch (t: Throwable) { android.util.Log.e(NjApp.TAG, "notification", t) }
        try { ArtWidget.updateClasses(ctx, listOf(AstroWidget::class.java, W9Saad::class.java)) } catch (t: Throwable) { android.util.Log.e(NjApp.TAG, "widgets", t) }
        try { Alerts.scheduleAll(ctx) } catch (t: Throwable) { android.util.Log.e(NjApp.TAG, "alerts", t) }
    } }
    fun refreshAfterAlert(ctx: Context) { synchronized(renderLock) {
        if (try { prefs(ctx); SysNight.changed(ctx) } catch (_: Throwable) { false }) { refreshAllLocked(ctx, "uimode", true); return }   // 13.2.2
        try { showToday(ctx, false) } catch (t: Throwable) { android.util.Log.e(NjApp.TAG, "notification", t) }
        try { DateWidget.updateAll(ctx) } catch (t: Throwable) { android.util.Log.e(NjApp.TAG, "widget", t) }
        try { ArtWidget.updateAll(ctx) } catch (t: Throwable) { android.util.Log.e(NjApp.TAG, "widgets", t) }
        try { Alerts.scheduleAll(ctx) } catch (t: Throwable) { android.util.Log.e(NjApp.TAG, "alerts", t) }
        try { Notif6.showAll(ctx) } catch (t: Throwable) { android.util.Log.e(NjApp.TAG, "notif6", t) }
    } }

    /** Runs [work] for a receiver on a worker thread (goAsync) after the real data is loaded. */
    fun async(r: BroadcastReceiver, ctx: Context, work: () -> Unit) {
        val pr = r.goAsync()
        Thread {
            try { NjApp.warmUpBlocking(ctx); work() } catch (t: Throwable) { android.util.Log.e(NjApp.TAG, "receiver", t) } finally { try { pr.finish() } catch (_: Throwable) {} }
        }.start()
    }
}

/** Midnight alarm + time/zone/date changes. */
class DailyReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) { Notifier.async(this, ctx) { Notifier.refreshAll(ctx, if (intent.action == DayChange.ACTION_MIDNIGHT) "midnight" else "refresh") } }
}

// review L18: the old BootReceiver (never in the manifest) was removed — RestartReceiver (DayChange.kt) handles boot.

/** Home-screen date widget; artwork drawn by the same toolkit as the app (WidgetArt). */
class DateWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) { Notifier.async(this, ctx) { for (id in ids) update(ctx, mgr, id); Notifier.scheduleDaily(ctx) } }
    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, id: Int, o: android.os.Bundle?) { Notifier.async(this, ctx) { update(ctx, mgr, id) } }
    companion object {
        fun updateAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx); for (id in mgr.getAppWidgetIds(ComponentName(ctx, DateWidget::class.java))) update(ctx, mgr, id)
        }
        fun update(ctx: Context, mgr: AppWidgetManager, id: Int) = Notifier.rendering { updateLocked(ctx, mgr, id) }
        private fun updateLocked(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val s = Notifier.prefs(ctx)
            ir.nojum.calendar.gfx.ui.WStyle.sysNight = SysNight.isNight(ctx)   // 13.2.2: widget colours follow the system mode
            val o = mgr.getAppWidgetOptions(id)
            val (wDp, hDp) = WSize.of(ctx, o, 300, 140)
            // review M9: same 1.5 MP pixel budget as ArtWidget.draw — a large date widget at xxxhdpi was ~26 MB and could exceed the
            // RemoteViews bitmap-memory limit (blank/stale widget)
            val d0 = ctx.resources.displayMetrics.density; val d = minOf(d0, kotlin.math.sqrt(1_500_000f / (wDp.toFloat() * hDp.toFloat()).coerceAtLeast(1f)))
            val bmp = Bitmap.createBitmap((wDp * d).toInt().coerceAtLeast(1), (hDp * d).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp); c.scale(d, d)
            val g = AndroidG2(ctx, c, d, wDp.toFloat(), hDp.toFloat())
            val ws = Settings(WidgetKV(s.kv, id))
            val spoken = AndroidG2.collectingText {
                if (s.widgetStyle == 0 || s.widgetStyle == 2) WArt5.date(g, wDp.toFloat(), hDp.toFloat(), ws, s.widgetStyle == 2)
                else { val t = Providers.today.today(System.currentTimeMillis(), s.lat.toDouble(), s.lon.toDouble(), ir.nojum.calendar.gfx.ui.WLegacy.zone(s).id); WidgetArt.dateWidget(g, wDp.toFloat(), hDp.toFloat(), t, s.widgetStyle) }
            }.second
            val rv = RemoteViews(ctx.packageName, R.layout.widget_date)
            rv.setImageViewBitmap(R.id.widget_image, bmp)
            rv.setContentDescription(R.id.widget_image, spoken.ifEmpty { ctx.getString(R.string.app_name) })   // review L3: the drawn date text
            rv.setOnClickPendingIntent(R.id.widget_image, PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            mgr.updateAppWidget(id, rv)
        }
    }
}

/** Real on-screen widget size in dp (portrait: min width × max height; Android 12+ exact size list). */
object WSize {
    fun of(ctx: Context, o: android.os.Bundle, defW: Int, defH: Int): Pair<Int, Int> {
        var w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, defW); var h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        if (h <= 0) h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, defH)
        if (Build.VERSION.SDK_INT >= 31) try {
            @Suppress("DEPRECATION") val sizes = o.getParcelableArrayList<android.util.SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            val land = ctx.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
            if (!sizes.isNullOrEmpty()) { val sz = if (land) sizes.maxByOrNull { it.width }!! else sizes.maxByOrNull { it.height }!!; w = sz.width.toInt(); h = sz.height.toInt() }
        } catch (_: Throwable) {}
        if (w <= 0) w = defW; if (h <= 0) h = defH
        return w.coerceIn(80, 640) to h.coerceIn(40, 640)
    }
}

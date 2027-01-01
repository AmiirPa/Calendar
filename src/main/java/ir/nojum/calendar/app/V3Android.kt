package ir.nojum.calendar.app

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import android.widget.*
import ir.nojum.calendar.conv.FileCache
import ir.nojum.calendar.conv.OpenMeteo
import ir.nojum.calendar.conv.UrlConnectionHttp
import ir.nojum.calendar.gfx.data.Providers
import ir.nojum.calendar.gfx.ui.*
import java.time.Instant
import kotlin.math.*

/** Per-widget settings: keys "widget.*" are looked up as "wcfg.<id>.*" first (set by [WidgetConfigActivity]). */
class WidgetKV(private val base: KV, private val id: Int) : KV {
    private fun k(key: String) = if (key.startsWith("widget.")) "wcfg.$id.${key.removePrefix("widget.")}" else key
    private fun has(key: String) = (base as? AndroidKV)?.sp?.contains(k(key)) == true
    override fun str(k: String, def: String) = if (has(k)) base.str(k(k), def) else base.str(k, def)
    override fun int(k: String, def: Int) = if (has(k)) base.int(k(k), def) else base.int(k, def)
    override fun float(k: String, def: Float) = if (has(k)) base.float(k(k), def) else base.float(k, def)
    override fun bool(k: String, def: Boolean) = if (has(k)) base.bool(k(k), def) else base.bool(k, def)
    override fun put(k: String, v: Any?) = base.put(k, v)
}

// ------------------------------------------------------------------------------------------------ full-screen adhan

/** Spectacular full-screen adhan: animated sky by prayer time, rising crescent / sun, rotating geometric star, stop button. Shows over the lock screen. */
class AdhanSurface(val title: String, val sub: String, val prayer: Int, val onStop: () -> Unit) : UiSurface {
    private var w = 0f; private var h = 0f; private val t0 = System.currentTimeMillis()
    private val stars = List(220) { floatArrayOf(Math.random().toFloat(), Math.random().toFloat(), (Math.random() * 1.6 + .3).toFloat(), (Math.random() * 6.28).toFloat()) }
    override fun layout(wDp: Float, hDp: Float, top: Float, bottom: Float) { w = wDp; h = hDp }
    override fun draw(g: G2) {
        val t = (System.currentTimeMillis() - t0) / 1000f
        // sky by prayer: fajr dawn, dhuhr/asr day-gold, maghrib sunset, isha night
        val sky = when (prayer) { 0 -> intArrayOf(0xFF0B1030.toInt(), 0xFF2A2A6E.toInt(), 0xFFE08A5A.toInt()); 1, 2 -> intArrayOf(0xFF0E2A55.toInt(), 0xFF2E6DB0.toInt(), 0xFFF2C46B.toInt())
            3 -> intArrayOf(0xFF1A0E2E.toInt(), 0xFF7A2E55.toInt(), 0xFFFF8A4C.toInt()); else -> intArrayOf(0xFF02030C.toInt(), 0xFF0B0F2A.toInt(), 0xFF1E1A4A.toInt()) }
        g.gradRRect(0f, 0f, w, h, 0f, 0f, 0f, 0f, h, sky)
        for (s in stars) { val a = (.4f + .6f * sin(t * s[2] + s[3])) * (if (prayer == 1 || prayer == 2) .25f else 1f); g.circle(s[0] * w, s[1] * h * .7f, s[2] * .7f, C.a(-1, a.coerceIn(0f, 1f))) }
        // rotating 8-point star (shamseh) rosette
        val cx = w / 2; val cy = h * .36f; val R = min(w, h) * .3f
        for (k in 0 until 3) { val rr = R * (1f - k * .22f); val rot = t * (if (k % 2 == 0) 8f else -6f)
            val p = Path2(); for (i in 0 until 16) { val a = Math.toRadians(rot + 22.5 * i - 90); val r2 = if (i % 2 == 0) rr else rr * .78f
                val x = cx + r2 * cos(a).toFloat(); val y = cy + r2 * sin(a).toFloat(); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }; p.close()
            g.strokePath(p, 1.6f, C.a(0xFFFFD27A.toInt(), .55f - k * .12f)) }
        val pulse = .5f + .5f * sin(t * 2.2f)
        g.radial(cx, cy, R * 1.25f, intArrayOf(C.a(0xFFFFD27A.toInt(), .28f + .15f * pulse), 0x00FFD27A))
        // crescent (night/dawn) or sun disc (day)
        if (prayer == 1 || prayer == 2) { g.radial(cx, cy, R * .45f, intArrayOf(0xFFFFF4D6.toInt(), 0xFFFFC24A.toInt(), 0x00FFC24A), floatArrayOf(0f, .6f, 1f)) }
        else { g.circle(cx, cy, R * .32f, 0xFFFFF1C9.toInt()); g.circle(cx + R * .14f, cy - R * .06f, R * .29f, sky[1]) }
        // minaret & dome silhouette
        val base = h * .78f; val sil = 0xFF05060F.toInt()
        val dome = Path2().moveTo(cx - w * .26f, base).cubicTo(cx - w * .26f, base - h * .2f, cx + w * .26f, base - h * .2f, cx + w * .26f, base).close(); g.fillPath(dome, sil)
        g.rect(cx - 1.5f, base - h * .2f - 26f, 3f, 26f, sil); g.circle(cx, base - h * .2f - 30f, 5f, sil)
        for (sx in listOf(cx - w * .36f, cx + w * .36f)) { g.rect(sx - 9f, base - h * .32f, 18f, h * .32f, sil); g.rect(sx - 13f, base - h * .25f, 26f, 6f, sil)
            val cap = Path2().moveTo(sx - 10f, base - h * .32f).lineTo(sx, base - h * .38f).lineTo(sx + 10f, base - h * .32f).close(); g.fillPath(cap, sil) }
        g.rect(0f, base, w, h - base, sil)
        // text
        val a = (t / 1.2f).coerceIn(0f, 1f)
        g.save(); g.alphaLayer(a)
        g.glowText(title, cx, h * .62f, 38f, 0xFFFFF1C9.toInt(), 0x88FFD27A.toInt(), 22f, 0, 2)
        g.text(sub, cx, h * .62f + 46f, 16f, 0xCCFFFFFF.toInt(), 0, 1)
        g.text("حَیَّ عَلَى الصَّلَاة", cx, h * .62f + 84f, 22f, C.a(0xFFFFD27A.toInt(), .6f + .4f * pulse), 0, 11)
        g.restore()
        // stop button
        val by = h - 110f; g.rrect(cx - 110f, by, 220f, 60f, 30f, 0x33FFFFFF); g.strokeRRect(cx - 110f, by, 220f, 60f, 30f, 1.5f, 0x88FFD27A.toInt())
        g.text("قطع اذان", cx, by + 30f, 18f, -1, 0, 2)
        Ui.frame()
    }
    override fun touch(e: TouchEvent): Boolean { if (e.type == Ev.UP && e.y > h - 120f && abs(e.x - w / 2) < 120f) onStop(); return true }
    override fun back(): Boolean { onStop(); return true }
}

class AdhanActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        @Suppress("DEPRECATION") window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        try { FontManager.load(this, Notifier.settings(this)) } catch (_: Throwable) {}
        val title = intent.getStringExtra("title") ?: "وقت اذان"; val sub = intent.getStringExtra("text") ?: ""
        val kv = Notifier.settings(this).kv
        val v = UiHostView(this, AdhanArt(title, sub, intent.getIntExtra("prayer", 4), kv.int("adhan.style", 0), { val n = ir.nojum.calendar.core.AppTime.localDateTime(System.currentTimeMillis(), AppZone.of(Notifier.settings(this))).toLocalTime(); Fa.time(n.hour, n.minute) }) { stopAndClose() }, true)
        v.alwaysAnimate = true
        setContentView(v)
        // v12.2 battery (review M8): the full-screen adhan never keeps the screen lit and animating indefinitely —
        // it closes itself after 5 minutes (an adhan recording is 3-5 min; the audio service stops on its own completion).
        h.postDelayed(end, 5 * 60_000L)
        // review H2: targetSdk 36 on Android 16 never calls onBackPressed() — the system would just finish the screen while the
        // adhan keeps playing. Back is an explicit «stop adhan» here, on every API level.
        if (Build.VERSION.SDK_INT >= 33 && backCb == null) try {
            val cb = android.window.OnBackInvokedCallback { stopAndClose() }
            onBackInvokedDispatcher.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb); backCb = cb
        } catch (t: Throwable) { Log.w(NjApp.TAG, "adhan back", t) }
    }
    private var backCb: Any? = null
    private fun stopAndClose() { try { AdhanService.stop(this) } catch (_: Throwable) {}; finish() }
    private val h = android.os.Handler(android.os.Looper.getMainLooper())
    private val end = Runnable { try { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) } catch (_: Throwable) {}; finish() }
    override fun onNewIntent(i: Intent?) { super.onNewIntent(i); if (i != null) { setIntent(i); recreate() } }   // a second adhan shows its own title
    override fun onPause() { super.onPause(); if (isFinishing) h.removeCallbacks(end) }
    override fun onDestroy() {
        h.removeCallbacks(end)
        if (Build.VERSION.SDK_INT >= 33) (backCb as? android.window.OnBackInvokedCallback)?.let { try { onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it) } catch (_: Throwable) {} }
        backCb = null
        super.onDestroy()
    }
    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        if (keyCode == android.view.KeyEvent.KEYCODE_BACK) { stopAndClose(); return true }
        return super.onKeyDown(keyCode, event)
    }
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { stopAndClose() }
    companion object {
        const val CH = "adhan_fullscreen"
        /** Posts a high-priority notification whose full-screen intent opens the adhan screen (over the lock screen). */
        /** Android 14+: whether the full-screen intent is allowed (always true before 34). */
        fun canFullScreen(ctx: Context): Boolean = Build.VERSION.SDK_INT < 34 ||
            try { ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent() } catch (_: Throwable) { true }
        fun show(ctx: Context, title: String, text: String, prayerIdx: Int) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CH, "نمایش تمام‌صفحه‌ی اذان", NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null) })
            val i = Intent(ctx, AdhanActivity::class.java).putExtra("title", title).putExtra("text", text).putExtra("prayer", prayerIdx).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
            val pi = PendingIntent.getActivity(ctx, 77, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            // review H5: Android 14+ may deny USE_FULL_SCREEN_INTENT (Play policy, or the user revoked it). Then the adhan is a
            // heads-up notification on the IMPORTANCE_HIGH channel (tap opens the screen); the denial is recorded for Settings/Diagnostics.
            val fsi = canFullScreen(ctx)
            if (!fsi) try { ctx.getSharedPreferences("nojum", Context.MODE_PRIVATE).edit().putLong("diag.fsiBlocked", System.currentTimeMillis()).apply() } catch (_: Throwable) {}
            val b0 = (if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, CH) else @Suppress("DEPRECATION") Notification.Builder(ctx))
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setShowWhen(false).setWhen(0L).setContentTitle(title).setContentText(text).setCategory(Notification.CATEGORY_ALARM)
                .setContentIntent(pi).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PUBLIC)
            @Suppress("DEPRECATION") b0.setPriority(Notification.PRIORITY_MAX)
            if (fsi) b0.setFullScreenIntent(pi, true)
            val n = b0.also { b -> NFont.plain(ctx, b, title, text, "adhan") }.build()
            try { nm.notify(78, n) } catch (t: Throwable) { Log.w(NjApp.TAG, "adhan fs", t) }
            try { ctx.startActivity(i) } catch (_: Throwable) { /* background start blocked → the full-screen intent handles it */ }
        }
    }
}

// ------------------------------------------------------------------------------------------------ widget configuration (long-press → reconfigure)

class WidgetConfigActivity : Activity() {
    private var id = AppWidgetManager.INVALID_APPWIDGET_ID
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        id = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        val kv = AndroidKV(this); val base = Settings(kv)
        Theme.systemDark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        WStyle.sysNight = Theme.systemDark
        try { DynamicColor.install(this) } catch (_: Throwable) {}
        try { Theme.load(base) } catch (_: Throwable) {}
        try { FontManager.load(this, base) } catch (_: Throwable) {}
        // review L13 / UI: Ui.host is NOT touched here — it belongs to MainActivity (nulling it stopped a place change from
        // rescheduling adhans until the app was reopened). MainActivity restores it in onResume anyway.
        // the real painter of THIS widget (v9 designs, original art widgets, or the classic date widget)
        val cls = try { AppWidgetManager.getInstance(this).getAppWidgetInfo(id)?.provider?.className } catch (_: Throwable) { null }
        val art: ArtWidget? = try { if (cls != null) Class.forName(cls).newInstance() as? ArtWidget else null } catch (_: Throwable) { null }
        val label = try { AppWidgetManager.getInstance(this).getAppWidgetInfo(id)?.loadLabel(packageManager) } catch (_: Throwable) { null } ?: "ویجت"
        ArtWidget.lastCtx = applicationContext
        val painter: (G2, Float, Float, Settings) -> Unit = if (art != null) { g, w, h, s -> art.previewPaint(g, w, h, s) } else { g, w, h, s -> WArt5.date(g, w, h, s, false) }
        val ui = WidgetConfigUi(label, (art?.defW ?: 300).toFloat(), (art?.defH ?: 130).toFloat(), WidgetKV(kv, id), art is W9, painter,
            onSave = { edits ->
                for ((k, v) in edits) if (k.startsWith("widget.")) kv.put("wcfg.$id." + k.removePrefix("widget."), v)
                kv.put("wcfg.$id.v12", "1")
                Notifier.refreshAsync(applicationContext, "settings")
                setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)); finish() },
            onCancel = { finish() }, clockStyles = art is W12Clock)
        val v = UiHostView(this, ui)
        window.statusBarColor = android.graphics.Color.TRANSPARENT; window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false)
        setContentView(v)
    }
    @Deprecated("system back") override fun onBackPressed() { finish() }
}

// ------------------------------------------------------------------------------------------------ new widgets

object WArt3 {
    val TINTS = WLegacy.TINTS
    fun tint(s: Settings) = WLegacy.tint(s)
    fun detail(s: Settings) = WLegacy.detail(s)
    fun cal(s: Settings) = WLegacy.cal(s)
    fun bg(g: G2, w: Float, h: Float, s: Settings) = WLegacy.bg(g, w, h, s)

    /** Astro: moon phase & sign, Scorpio state, planetary hour, sa'd/nahs of the day, sunrise/sunset. */
    fun astro(g: G2, w: Float, h: Float, s: Settings) {
        bg(g, w, h, s); val ac = tint(s)
        val t = Providers.today.today(System.currentTimeMillis(), s.lat.toDouble(), s.lon.toDouble(), ir.nojum.calendar.gfx.ui.WLegacy.zone(s).id)
        val r = min(h * .3f, w * .16f)
        try { g.planet("tex/moon.webp", r + 16f, h * .42f, r, if (t.moonWaxing) 0f else 180f, t.moonIllum.toFloat(), 0f) } catch (_: Throwable) { g.circle(r + 16f, h * .42f, r, 0xFFCCCCCC.toInt()) }
        g.text("${Fa.d((t.moonIllum * 100).toInt())}٪ · ${Fa.d(t.moonAgeDays.toInt())} روزه", r + 16f, h * .42f + r + 14f, 10.5f, Theme.TEXT2, 0, 0)
        val x = w - 14f; var y = 20f; val lh = if (h > 150) 24f else 20f
        g.text("ماه در ${t.moonSignFa} · ${t.moonPhaseName}", x, y, 14f, Theme.TEXT, 1, 2); y += lh
        g.text(if (t.qamarDarAqrab) "⚠ قمر در عقرب است" else "قمر در عقرب نیست", x, y, 13f, if (t.qamarDarAqrab) Theme.RED else Theme.GREEN, 1, 1); y += lh
        g.text("ساعت ${t.planetaryHourFa} · روز ${t.saadNahsFa}", x, y, 12.5f, ac, 1, 1); y += lh
        if (detail(s) >= 1 && y < h - 10) { g.text("طلوع ${mf(t.sunrise)} · ظهر ${mf(t.noon)} · غروب ${mf(t.sunset)}", x, y, 11.5f, Theme.TEXT2, 1, 0); y += lh }
        if (detail(s) >= 2 && y < h - 10 && t.visiblePlanets.isNotEmpty()) g.text("امشب: " + t.visiblePlanets.take(4).joinToString("، "), x, y, 11f, Theme.TEXT3, 1, 0)
    }
    /** Three calendars + this week's strip + next occasion. */
    fun triple(g: G2, w: Float, h: Float, s: Settings) {
        bg(g, w, h, s); val ac = tint(s)
        val t = Providers.today.today(System.currentTimeMillis(), s.lat.toDouble(), s.lon.toDouble(), ir.nojum.calendar.gfx.ui.WLegacy.zone(s).id)
        val big = when (cal(s)) { 1 -> Fa.d(t.hijri.d); 2 -> Fa.d(t.gregorian.d); else -> Fa.d(t.jalali.d) }
        g.glowText(big, w - 46f, h * .36f, min(64f, h * .42f), ac, C.a(ac, .55f), 14f, 0, 2)
        g.text(Fa.weekdays[t.weekday], w - 46f, h * .36f + min(64f, h * .42f) * .62f, 12f, if (t.isHolidayToday) Theme.RED else Theme.TEXT2, 0, 1)
        val x = w - 96f; val lines = listOf("${Fa.d(t.jalali.d)} ${Fa.months[t.jalali.m - 1]} ${Fa.d(t.jalali.y)}" to Theme.TEXT, "${Fa.d(t.hijri.d)} ${Fa.hMonths[t.hijri.m - 1]} ${Fa.d(t.hijri.y)}" to 0xFF5CF29A.toInt(),
            "${Fa.d(t.gregorian.d)} ${Fa.gMonths[t.gregorian.m - 1]} ${Fa.d(t.gregorian.y)}" to 0xFF5CB8FF.toInt())
        for ((i, l) in lines.withIndex()) g.text(l.first, x, 22f + i * 22f, if (i == 0) 15f else 13f, l.second, 1, if (i == 0) 2 else 1)
        // 13.2.2: every occasion, complete (was the first one cut at 42 characters)
        if (detail(s) >= 1 && h > 110) { val top = 22f + 2 * 22f + 12f; val bottom = if (detail(s) >= 2 && h > 150) h - 64f else h - 4f
            ir.nojum.calendar.gfx.ui.OccLines.block(g, ir.nojum.calendar.gfx.ui.OccLines.items(t.occasions, withAstro = true), w - 14f, top, w - 110f, bottom - top, 11.5f, Theme.TEXT3, Theme.RED) }
        if (detail(s) >= 2 && h > 150) { // week strip
            val cw = (w - 28f) / 7f; val yy = h - 46f
            for (i in 0 until 7) { val d = i - t.weekday; val xx = w - 14f - (i + .5f) * cw
                if (d == 0) g.rrect(xx - cw / 2 + 2f, yy - 14f, cw - 4f, 26f, 10f, C.a(ac, .3f))
                g.text(Fa.weekdays[i].take(1), xx, yy - 2f, 10f, if (i == 6) Theme.RED else Theme.TEXT3, 0, 0) } }
    }
    /** Weather from the app's cached Open-Meteo report. The widget never uses the network (v12.2): it shows the forecast cached when
     *  the weather screen was last opened. v12.4 (review N7): the reading's time is shown, days before today are dropped, and a reading
     *  older than 6 h is labelled «قدیمی» (older than 3 days: values hidden). */
    fun weather(ctx: Context, g: G2, w: Float, h: Float, s: Settings) {
        bg(g, w, h, s); val ac = tint(s)
        val f = try { OpenMeteo({ _ -> throw java.io.IOException("v12.2: widgets never use the network") }, FileCache(java.io.File(ctx.cacheDir, "nojum_net")), Long.MAX_VALUE / 4).forecast(s.lat.toDouble(), s.lon.toDouble()) } catch (t: Throwable) { null }
        val nowMs = System.currentTimeMillis(); val age = if (f == null) Long.MAX_VALUE else nowMs - f.fetchedAtMs
        val rep = if (f == null || age > 3 * 86_400_000L) null else f.data
        val c = rep?.current
        if (rep == null || c == null) { g.text("آب‌وهوا · ${s.placeName}", w / 2, h * .4f, 14f, Theme.TEXT, 0, 2); g.text("برای دریافت، برنامه را با اینترنت باز کنید", w / 2, h * .65f, 11f, Theme.TEXT3, 0, 0); return }
        val ic = c.info.icon; val cx = 44f; val cy = h * .42f
        icon(g, ic, c.isDay, cx, cy, min(30f, h * .22f))
        g.glowText("${Fa.d(c.temperature.roundToInt())}°", w - 14f, h * .3f, min(40f, h * .3f), Theme.TEXT, C.a(ac, .5f), 10f, 1, 2)
        g.text("${c.info.fa} · ${s.placeName}", w - 14f, h * .3f + min(40f, h * .3f) * .7f, 12f, Theme.TEXT2, 1, 1)
        val zone = ir.nojum.calendar.gfx.ui.WLegacy.zone(s); val today = java.time.Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val daily = rep.daily.filter { !it.date.isBefore(today) }
        run { val at = java.time.Instant.ofEpochMilli(f!!.fetchedAtMs).atZone(zone)
            val stale = age > 6 * 3_600_000L
            g.text((if (stale) "قدیمی · " else "") + (if (at.toLocalDate() == today) "" else "${Fa.d(at.dayOfMonth)} ${Fa.gMonths[at.monthValue - 1]} ") + Fa.time(at.hour, at.minute),
                14f, h - 14f, 10f, if (stale) Theme.RED else Theme.TEXT3, -1, 0) }
        val d0 = daily.firstOrNull()
        if (d0 != null) g.text("بیشینه ${Fa.d(d0.tMax.roundToInt())}° · کمینه ${Fa.d(d0.tMin.roundToInt())}° · احتمال بارش ${Fa.d(d0.precipProbMax.roundToInt())}٪", w - 14f, h * .3f + min(40f, h * .3f) * .7f + 20f, 11f, Theme.TEXT3, 1, 0)
        if (detail(s) >= 1 && h > 140) { val days = daily.drop(1).take(5); val cw = (w - 28f) / max(1, days.size); val yy = h - 40f
            for ((i, d) in days.withIndex()) { val xx = w - 14f - (i + .5f) * cw
                g.text(Fa.weekdays[(d.date.dayOfWeek.value + 1) % 7].take(3), xx, yy - 10f, 10f, Theme.TEXT3, 0, 0)
                g.text("${Fa.d(d.tMax.roundToInt())}°/${Fa.d(d.tMin.roundToInt())}°", xx, yy + 10f, 11f, Theme.TEXT, 0, 1) } }
        if (detail(s) >= 2) g.text("رطوبت ${Fa.d(c.humidity.roundToInt())}٪ · باد \u2066${Fa.d(c.windSpeed.roundToInt())}\u00A0km/h\u2069", 14f, 16f, 10.5f, Theme.TEXT3, -1, 0)
    }
    private fun icon(g: G2, key: String, day: Boolean, x: Float, y: Float, r: Float) {
        val sunny = key.startsWith("clear") || key.startsWith("mostly_clear"); val partly = key.startsWith("partly")
        if (sunny || partly) { if (day) { g.radial(x, y, r * 2f, intArrayOf(0x66FFC24A, 0x00FFC24A)); g.circle(x, y, r * .8f, 0xFFFFD25A.toInt()) } else { g.circle(x, y, r * .7f, 0xFFE6E9FF.toInt()); g.circle(x + r * .3f, y - r * .2f, r * .6f, 0xFF141225.toInt()) } }
        if (!sunny) { g.circle(x - r * .3f, y + r * .2f, r * .55f, 0xFFDDE3F0.toInt()); g.circle(x + r * .25f, y, r * .7f, 0xFFDDE3F0.toInt()); g.rrect(x - r * .85f, y + r * .1f, r * 1.7f, r * .6f, r * .3f, 0xFFDDE3F0.toInt()) }
        if (key.contains("rain") || key.contains("drizzle") || key.contains("shower")) for (i in 0 until 3) g.line(x - r * .5f + i * r * .5f, y + r * .9f, x - r * .65f + i * r * .5f, y + r * 1.3f, 2.5f, 0xFF5CB8FF.toInt())
        if (key.contains("snow")) for (i in 0 until 3) g.circle(x - r * .5f + i * r * .5f, y + r * 1.1f, 2.5f, -1)
        if (key.contains("thunder")) { val p = Path2().moveTo(x, y + r * .6f).lineTo(x - r * .25f, y + r * 1.1f).lineTo(x + r * .05f, y + r * 1.05f).lineTo(x - r * .1f, y + r * 1.5f).lineTo(x + r * .3f, y + r * .9f).lineTo(x, y + r * .95f).close(); g.fillPath(p, 0xFFFFD25A.toInt()) }
    }
    private fun mf(m: Int) = if (m < 0) "—" else Fa.time((m / 60) % 24, m % 60)
}
class AstroWidget : ArtWidget() { override val defW = 300; override val defH = 130; override fun paint(g: G2, w: Float, h: Float, s: Settings) = WArt5.astro(g, w, h, s) }
class TripleWidget : ArtWidget() { override val defW = 300; override val defH = 130; override fun paint(g: G2, w: Float, h: Float, s: Settings) = WArt5.triple(g, w, h, s) }
class WeatherWidget : ArtWidget() { override val defW = 300; override val defH = 140
    override fun paint(g: G2, w: Float, h: Float, s: Settings) { val c = lastCtx; if (c != null) WArt3.weather(c, g, w, h, s) } }

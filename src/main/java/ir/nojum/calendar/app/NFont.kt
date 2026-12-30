package ir.nojum.calendar.app

import android.app.Notification
import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.widget.RemoteViews
import ir.nojum.calendar.gfx.ui.DateFmt
import ir.nojum.calendar.gfx.ui.Fa
import ir.nojum.calendar.gfx.ui.KV

/**
 * #103 (12.0.15): ONE font + digit policy for every Nojum notification.
 *  Root causes on One UI (test phone, Android 15) found in 12.0.14:
 *   1. the planetary-hour alert defaulted to sound mode 0 → a minimum-importance channel; One UI/AOSP show MIN notifications
 *      «minimised»: a single system-drawn line (contentTitle in the system font + the `when` time in Latin digits) and the
 *      custom bitmap views are not used. → mode 0 now posts on an IMPORTANCE_LOW channel (still silent, no heads-up).
 *   2. every alert showed the system `when` time → the header time «06:00» is drawn by SystemUI (system font, device-locale digits).
 *      → showWhen off everywhere; the time is drawn inside our own bitmap with the selected font/digits.
 *   3. font choice 0 was hard-wired to bundled Vazirmatn (weights 12/13), not the app font (custom imported font ignored).
 *      → font 0 = «فونت برنامه» = FontManager faces (live: imported font or bundled Vazirmatn).
 *   4. adhan service, full-screen adhan, status-bar items, direct-boot/first-second date and the alert summary used plain
 *      contentTitle/contentText (system font). → body drawn as a bitmap with the selected font ([plain]).
 *  Text spans with custom typefaces are stripped/ignored by SystemUI, and @font in RemoteViews TextViews is ignored by One UI,
 *  so the only reliable method is bitmap-rendered text in a DecoratedCustomViewStyle body (small icon stays monochrome).
 */
object NFont {
    val FONT_NAMES = listOf("فونت برنامه", "نسخ (شهرزاد)", "قلم گوشی")

    /** Persian digits in notifications: «fmt.wdigits» 1 Persian · 2 Latin · 0 follow the app («ui.faDigits»). */
    fun persian(kv: KV): Boolean = when (kv.int("fmt.wdigits", 0)) { 1 -> true; 2 -> false; else -> kv.bool("ui.faDigits", true) }
    fun dig(p: Boolean, s: String): String {
        if (s.isEmpty()) return s
        val sb = StringBuilder(s.length)
        for (ch in s) sb.append(when {
            p && ch in '0'..'9' -> '۰' + (ch - '0')
            p && ch in '٠'..'٩' -> '۰' + (ch - '٠')
            !p && ch in '۰'..'۹' -> '0' + (ch - '۰')
            !p && ch in '٠'..'٩' -> '0' + (ch - '٠')
            else -> ch })
        return sb.toString()
    }
    fun dig(kv: KV, s: String) = dig(persian(kv), s)

    private val lock = Any()
    /** Runs [block] with the notification digit setting active for every Fa.norm/Fa.d call, and the app font loaded. */
    fun <T> scope(ctx: Context, block: () -> T): T = synchronized(lock) {
        val s = try { Notifier.settings(ctx) } catch (_: Throwable) { null }
        FontManager.assets = ctx.applicationContext.assets; FontManager.appCtx = ctx.applicationContext
        if (s != null) try { FontManager.load(ctx, s); DateFmt.load(s.kv) } catch (_: Throwable) { }
        // review M10: Fa.persian is app-wide (the on-screen UI reads it too) — it is changed only when the notification digit
        // setting really differs, and the UI is asked to redraw right after it is restored, so a frame drawn meanwhile is corrected
        val old = Fa.persian
        val want = if (s != null) persian(s.kv) else old
        if (want == old) return@synchronized block()
        Fa.persian = want
        try { block() } finally { Fa.persian = old; try { ir.nojum.calendar.gfx.ui.Ui.poke?.invoke() } catch (_: Throwable) {} }
    }

    /** Typefaces (regular, bold) of notification font [font]: 0 app font (live), 1 Scheherazade New, 2 phone font. */
    @Volatile private var sche: Typeface? = null
    fun faces(ctx: Context, font: Int): Pair<Typeface, Typeface> = when (font) {
        1 -> { val b = sche ?: try { FontManager.naskh(ctx) } catch (_: Throwable) { Typeface.SERIF }.also { sche = it }
               b to Typeface.create(b, Typeface.BOLD) }
        2 -> Typeface.DEFAULT to Typeface.DEFAULT_BOLD
        else -> { try { FontManager.load(ctx, Notifier.settings(ctx)) } catch (_: Throwable) { }
                  val r = FontManager.face(0); val b = FontManager.face(1)
                  if (r === Typeface.DEFAULT) { val a = try { Typeface.createFromAsset(ctx.assets, "fonts/Vazirmatn-Regular.ttf") } catch (_: Throwable) { r }
                      a to (try { Typeface.createFromAsset(ctx.assets, "fonts/Vazirmatn-Bold.ttf") } catch (_: Throwable) { Typeface.DEFAULT_BOLD }) } else r to b }
    }

    /** Last rendered faces/strings — read by the on-device self check and the notif font gate harness. */
    @Volatile var lastFace: Typeface? = null
    @Volatile var lastText: String = ""

    /** Title + lines drawn into one bitmap (RTL, selected font, digits normalised). */
    fun textBitmap(ctx: Context, font: Int, persian: Boolean, title: String, lines: List<String>, k: Float, align: Int, maxLines: Int, night: Boolean, collapsed: Boolean): android.graphics.Bitmap {
        val res = ctx.resources; val dm = res.displayMetrics; val d = dm.density; val sd = dm.scaledDensity
        val (tfR, tfB) = faces(ctx, font)
        val fg = if (night) 0xFFEDEBF5.toInt() else 0xFF1C1B22.toInt(); val fg2 = if (night) 0xFFB9B6C6.toInt() else 0xFF5A5866.toInt()
        val wDp = minOf(dm.widthPixels, dm.heightPixels) / d
        val w = ((if (collapsed) (if (android.os.Build.VERSION.SDK_INT >= 31) wDp - 140f else wDp - 72f) else wDp - 64f).coerceIn(160f, 560f) * d).toInt()
        val al = when (align) { 1 -> android.text.Layout.Alignment.ALIGN_CENTER; 2 -> android.text.Layout.Alignment.ALIGN_OPPOSITE; else -> android.text.Layout.Alignment.ALIGN_NORMAL }
        fun lay(t0: String, tf: Typeface, sp: Float, c: Int, maxL: Int): android.text.StaticLayout {
            val t = dig(persian, t0)
            val p = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; textSize = sp * k * sd; color = c }
            lastFace = tf; lastText = t
            return android.text.StaticLayout.Builder.obtain(t, 0, t.length, p, w).setAlignment(al)
                .setTextDirection(android.text.TextDirectionHeuristics.RTL).setLineSpacing(0f, 1.1f).setIncludePad(false)
                .setMaxLines(maxL).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
        }
        val parts = ArrayList<android.text.StaticLayout>()
        if (title.isNotEmpty()) parts += lay(title, tfB, if (collapsed) 14f else 14.5f, fg, if (collapsed) 1 else 2)
        for (l in lines.filter { it.isNotEmpty() }.take(maxLines)) parts += lay(l, tfR, 12.5f, fg2, if (collapsed) 1 else 3)
        val gap = 3 * d; var h = 0f; for (l in parts) h += l.height + gap
        val H = h.coerceIn(20 * d, 250 * d).toInt()
        val bmp = android.graphics.Bitmap.createBitmap(w, H, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp); var y = if (collapsed && h < H) (H - h) / 2 else 0f
        for (l in parts) { if (y + l.height > H + 1) break; c.save(); c.translate(0f, y); l.draw(c); c.restore(); y += l.height + gap }
        return bmp
    }

    /**
     * Gives a plain notification (title + text) a bitmap body in the selected notification font with the digit setting applied;
     * contentTitle/contentText (lock-screen redaction, accessibility, Wear) get the same digits. showWhen is turned off.
     */
    fun plain(ctx: Context, b: Notification.Builder, title: String, text: String, type: String = "") {
        val kv = try { Notifier.settings(ctx).kv } catch (_: Throwable) { null }
        val p = if (kv != null) persian(kv) else Fa.persian
        val t = dig(p, title); val x = dig(p, text)
        b.setContentTitle(t).setContentText(x).setShowWhen(false).setUsesChronometer(false)
        // v13.1.2: system notification text (readable on any shade) unless the user chose the picture rendering
        if (kv == null || ir.nojum.calendar.gfx.ui.Notif13.render(kv) == 0) { try { NText.apply(ctx, kv ?: Notifier.settings(ctx).kv, b, t, x.split('\n')) } catch (e: Throwable) { android.util.Log.w(NjApp.TAG, "ntext plain", e) }; return }
        try {
            val font = if (kv == null) 0 else if (type.isNotEmpty()) ir.nojum.calendar.gfx.ui.NotifTypes.font(kv, type) else kv.int("n12.font", 0).coerceIn(0, 2)
            val k = if (kv == null) 1f else kv.float("n12.size", 1f).coerceIn(.85f, 1.4f)
            val align = if (kv == null) 0 else if (type.isNotEmpty()) ir.nojum.calendar.gfx.ui.NotifTypes.align(kv, type).coerceIn(0, 2) else kv.int("n12.align", 0).coerceIn(0, 2)   // #107: an alert type follows ITS alignment setting
            val night = (android.content.res.Resources.getSystem().configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
            val lay = when (align) { 1 -> "n14_img_c"; 2 -> "n14_img_l"; else -> "n14_img_r" }
            val lid = ctx.resources.getIdentifier(lay, "layout", ctx.packageName); val iid = ctx.resources.getIdentifier("n14_img", "id", ctx.packageName)
            val sm = RemoteViews(ctx.packageName, lid); sm.setImageViewBitmap(iid, textBitmap(ctx, font, p, t, listOf(x), k, align, 1, night, true)); sm.setContentDescription(iid, "$t، $x")
            val bg = RemoteViews(ctx.packageName, lid); bg.setImageViewBitmap(iid, textBitmap(ctx, font, p, t, x.split('\n'), k, align, 6, night, false)); bg.setContentDescription(iid, "$t، $x")
            b.setStyle(Notification.DecoratedCustomViewStyle()).setCustomContentView(sm).setCustomBigContentView(bg)
        } catch (e: Throwable) { android.util.Log.w(NjApp.TAG, "nfont plain", e) }
    }
    @Suppress("unused") val GRAVITY_RIGHT = Gravity.RIGHT
}

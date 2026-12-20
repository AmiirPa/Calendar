package ir.nojum.calendar.app

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Icon

/**
 * v12 status-bar small icon: the day number rendered as a WHITE-ON-TRANSPARENT ALPHA bitmap (Icon.createWithBitmap).
 * The system ignores the colour of a small icon and uses only its alpha channel, so the digit must be the opaque part.
 * Why bitmap first: resource icons are referenced by resource id; after an app update / at a day change One UI could show
 * a stale or unresolved id, which it draws as a solid disc. A bitmap is carried inside the notification itself.
 * Same fit algorithm as test/v12/IconProof.kt (JVM proof → v12shots/status_icons.png):
 *   glyph bounds measured at 100 px → scale so the ink box is ≤ 94 % of the width and ≤ 80 % of the height → centred on the ink box.
 * Styles (notif.iconStyle): 0 Black digits, 1 Bold digits (default), 2 Regular digits, 3 ring + digits, 4 filled disc with the digits
 * punched out (real alpha holes), 5 filled rounded square with digits punched out, 7 app symbol (no number).
 */
object StatusBmp {
    @Volatile private var faces: Array<Typeface>? = null
    private fun face(ctx: Context, w: Int): Typeface {
        val f = faces ?: arrayOf("Regular", "Bold", "Black").map { n -> try { Typeface.createFromAsset(ctx.assets, "fonts/Vazirmatn-$n.ttf") } catch (_: Throwable) { Typeface.DEFAULT_BOLD } }.toTypedArray().also { faces = it }
        return f[w.coerceIn(0, 2)]
    }
    fun digits(day: Int, fa: Boolean): String = if (fa) day.toString().map { ('\u06F0' + (it - '0')) }.joinToString("") else day.toString()

    fun bitmap(ctx: Context, day: Int, fa: Boolean, style: Int, sizeDp: Int = 24): Bitmap {
        val d = ctx.resources.displayMetrics.density
        val px = (sizeDp * d).toInt().coerceAtLeast(24); val s = px.toFloat()
        val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        val txt = digits(day, fa)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        // v12.0.3 (user: «the number is too small»): Black weight by default (style 2 = Bold), ink fills the whole icon box
        val weight = if (style == 2) 1 else 2
        val tp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { color = Color.WHITE; typeface = face(ctx, weight); textAlign = Paint.Align.LEFT }
        // inner box the ink must fit in
        val (bw, bh) = when (style) { 3 -> .60f to .50f; 4, 5 -> .66f to .52f; else -> .98f to .94f }
        when (style) {
            3 -> { p.style = Paint.Style.STROKE; p.strokeWidth = s * .085f; c.drawCircle(s / 2, s / 2, s / 2 - p.strokeWidth / 2 - s * .01f, p) }
            4 -> c.drawCircle(s / 2, s / 2, s / 2 - s * .01f, p)
            5 -> c.drawRoundRect(RectF(s * .02f, s * .02f, s * .98f, s * .98f), s * .26f, s * .26f, p)
        }
        if (style == 4 || style == 5) tp.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        tp.textSize = 100f; val r = Rect(); tp.getTextBounds(txt, 0, txt.length, r)
        val k = minOf(s * bw / r.width().coerceAtLeast(1), s * bh / r.height().coerceAtLeast(1))
        tp.textSize = 100f * k; tp.getTextBounds(txt, 0, txt.length, r)
        c.drawText(txt, (s - r.width()) / 2f - r.left, (s - r.height()) / 2f - r.top, tp)
        return b
    }

    /** v12.0.3 (user): the status-bar icon is ALWAYS the day NUMBER — white digits on transparent, never a disc / ring / square /
     *  moon / app symbol, never alternating. Old styles 3/4/5/7 map to bold digits. One bitmap per (day, digits, weight) is cached,
     *  so every re-post carries exactly the same pixels. Vector drawables of the digits are only the fallback. */
    private val cache = HashMap<String, Bitmap>()
    fun icon(ctx: Context, day: Int, fa: Boolean, style0: Int): Icon {
        val style = if (style0 in 0..2) style0 else 1
        // v12.0.10: One UI renders bitmap small icons as a solid white disc — packaged vector digits first, bitmap only as fallback.
        run { val pre0 = when (style) { 0 -> "ic_stat_"; 2 -> "ic_statm_"; else -> "ic_statb_" }
            val rid = ctx.resources.getIdentifier(pre0 + (if (fa) "fa_" else "en_") + day.coerceIn(1, 31), "drawable", ctx.packageName)
            if (rid != 0) return Icon.createWithResource(ctx, rid) }
        try { val b = synchronized(cache) { cache.getOrPut("d$day:$fa:$style") { if (cache.size > 64) cache.clear(); bitmap(ctx, day, fa, style) } }; return Icon.createWithBitmap(b) } catch (t: Throwable) { android.util.Log.w(NjApp.TAG, "status bitmap", t) }
        val pre = when (style) { 0 -> "ic_stat_"; 2 -> "ic_statm_"; else -> "ic_statb_" }
        val id = ctx.resources.getIdentifier(pre + (if (fa) "fa_" else "en_") + day.coerceIn(1, 31), "drawable", ctx.packageName)
        return Icon.createWithResource(ctx, if (id != 0) id else ctx.resources.getIdentifier("ic_stat_app", "drawable", ctx.packageName))
    }
    /** Short text (weekday «ش»، «۱ش» … «ج») as a white-on-transparent alpha bitmap, ink box fitted to ≤ 96 % × 80 % of the icon. */
    fun textBitmap(ctx: Context, txt: String, sizeDp: Int = 24): Bitmap {
        val d = ctx.resources.displayMetrics.density; val px = (sizeDp * d).toInt().coerceAtLeast(24); val s = px.toFloat()
        val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        val tp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { color = Color.WHITE; typeface = face(ctx, 2); textAlign = Paint.Align.LEFT }
        tp.textSize = 100f; val r = Rect(); tp.getTextBounds(txt, 0, txt.length, r)
        val k = minOf(s * .98f / r.width().coerceAtLeast(1), s * .94f / r.height().coerceAtLeast(1)); tp.textSize = 100f * k; tp.getTextBounds(txt, 0, txt.length, r)
        c.drawText(txt, (s - r.width()) / 2f - r.left, (s - r.height()) / 2f - r.top, tp); return b
    }
    fun textIcon(ctx: Context, txt: String): Icon = try { Icon.createWithBitmap(synchronized(cache) { cache.getOrPut("t$txt") { textBitmap(ctx, txt) } }) }
        catch (_: Throwable) { Icon.createWithResource(ctx, ctx.resources.getIdentifier("ic_stat_app", "drawable", ctx.packageName)) }
}

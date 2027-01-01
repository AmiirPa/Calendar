package ir.nojum.calendar.app

import android.app.Notification
import android.content.Context
import android.util.TypedValue
import android.view.Gravity
import android.widget.RemoteViews
import ir.nojum.calendar.gfx.ui.KV

/**
 * v12 standard notification text engine (every Nojum notification): DecoratedCustomViewStyle keeps the system header,
 * icon, expand arrow and actions; the body is a wrap_content RemoteViews layout (tools12/gen_notif_layouts.py) with
 *  - font   n12.font  0 Vazirmatn (Persian digits) · 1 Scheherazade New (naskh) · 2 phone font  → layout variant _f0/_f1/_f2
 *  - size   n12.size  0.85 … 1.4 × base sp (sp → also follows the phone's font size)
 *  - align  n12.align 0 right · 1 centre · 2 left
 * Colours come from the system notification text appearances (correct in light and dark shades).
 */
object NText {
    val FONT_NAMES = NFont.FONT_NAMES
    val SIZE_VALUES = floatArrayOf(.9f, 1f, 1.15f, 1.3f)
    val SIZE_NAMES = listOf("کوچک", "معمولی", "بزرگ", "خیلی بزرگ")
    val ALIGN_NAMES = listOf("راست", "وسط", "چپ")
    fun font(kv: KV) = kv.int("n12.font", 0).coerceIn(0, 2)
    fun k(kv: KV) = kv.float("n12.size", 1f).coerceIn(.85f, 1.4f)
    fun grav(kv: KV) = when (kv.int("n12.align", 0)) { 1 -> Gravity.CENTER_HORIZONTAL; 2 -> Gravity.LEFT; else -> Gravity.RIGHT }
    fun rv(ctx: Context, kv: KV, base: String): RemoteViews {
        val id = ctx.resources.getIdentifier("${base}_f${font(kv)}", "layout", ctx.packageName)
        return RemoteViews(ctx.packageName, if (id != 0) id else ctx.resources.getIdentifier("${base}_f0", "layout", ctx.packageName))
    }
    /** Size (sp × user factor) + alignment for one TextView. */
    fun style(rv: RemoteViews, kv: KV, id: Int, sp: Float, align: Boolean = true) {
        rv.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, sp * k(kv))
        if (align) rv.setInt(id, "setGravity", grav(kv) or Gravity.CENTER_VERTICAL)
    }
    const val TITLE_SP = 15f; const val BODY_SP = 13.5f; const val INFO_SP = 11.5f

    /** v13.1.2: dates / times / number+unit stay on one line in every notification TextView. */
    private fun nb(s: String) = ir.nojum.calendar.gfx.ui.NoBreak.protect(s)
    /** 13.2.2: occasion rows — dates / number units kept together (NoBreak), lines break only at spaces (never inside a ZWNJ word). */
    fun nbWords(s: String): String = s.split('\n').joinToString("\n") { ir.nojum.calendar.gfx.ui.NoBreak.protect(it) }
    private fun id(ctx: Context, n: String) = ctx.resources.getIdentifier(n, "id", ctx.packageName)

    /** Applies a title + lines (+ source) body to [b]: collapsed = title + first line, expanded = everything. */
    fun apply(ctx: Context, kv: KV, b: Notification.Builder, title0: String, lines0: List<String>, src: String = "") {
        val title = NFont.dig(kv, title0); val lines = lines0.map { NFont.dig(kv, it) }
        val small = rv(ctx, kv, "n12_small")
        val iT = id(ctx, "s_title"); val iS = id(ctx, "s_sub")
        small.setTextViewText(iT, nb(title)); small.setTextViewText(iS, nb(lines.firstOrNull() ?: ""))
        style(small, kv, iT, TITLE_SP); style(small, kv, iS, BODY_SP)
        val big = rv(ctx, kv, "n12_text")
        big.setTextViewText(iT, nb(title)); style(big, kv, iT, TITLE_SP)
        for (i in 0 until 6) { val li = id(ctx, "s_l${i}x"); val l = lines.getOrNull(i)
            if (l == null) big.setViewVisibility(li, android.view.View.GONE) else { big.setTextViewText(li, nb(l)); style(big, kv, li, BODY_SP) } }
        val si = id(ctx, "s_src"); if (src.isEmpty()) big.setViewVisibility(si, android.view.View.GONE) else { big.setTextViewText(si, nb(src)); style(big, kv, si, INFO_SP) }
        b.setContentTitle(title).setContentText(lines.firstOrNull() ?: "")
        b.setStyle(Notification.DecoratedCustomViewStyle()).setCustomContentView(small).setCustomBigContentView(big)
    }

    // ------------------------------------------------------------------ v12.0.3: per-type clean graphical alert
    fun rvT(ctx: Context, base: String, font: Int): RemoteViews {
        val id = ctx.resources.getIdentifier("${base}_f$font", "layout", ctx.packageName)
        return RemoteViews(ctx.packageName, if (id != 0) id else ctx.resources.getIdentifier("${base}_f0", "layout", ctx.packageName))
    }
    private val glyphCache = HashMap<String, android.graphics.Bitmap>()
    private fun glyph(ctx: Context, name: String, color: Int): android.graphics.Bitmap = synchronized(glyphCache) {
        glyphCache.getOrPut("$name:$color") { val d = ctx.resources.displayMetrics.density; val px = (22 * d).toInt()
            Notifier.art(ctx, px, px) { g -> ir.nojum.calendar.gfx.ui.Icons.draw(g, name, 11f, 11f, 19f, color, 1.7f) } } }
    /** The «|» field row as a Spannable: separators thin and low-contrast, fields in the system text colour. */
    fun fieldsSpan(fields: List<String>, sep: String): CharSequence {
        val sb = android.text.SpannableStringBuilder()
        for ((i, f) in fields.withIndex()) {
            if (i > 0) { val a = sb.length; sb.append("\u2009 $sep \u2009"); sb.setSpan(android.text.style.ForegroundColorSpan(0x99888888.toInt()), a, sb.length, 0) }   // 13.2.2: mid-grey, visible on both shades (decorative)
            sb.append(ir.nojum.calendar.gfx.ui.NoBreak.unit(f))   // v13.1.2: a field (a date) is ONE unit — NBSP inside, FSI…PDI around   // bidi-isolate each field (dates/times never reorder across separators)
        }
        return sb
    }
    /** Applies the type's clean layout to [b]: collapsed = title + first body line; expanded = n13_alert. Keeps the system header. */
    fun alert(ctx: Context, s: ir.nojum.calendar.gfx.ui.Settings, b: Notification.Builder, m: ir.nojum.calendar.gfx.ui.NotifTypes.Msg) {
        val kv = s.kv; val ty = ir.nojum.calendar.gfx.ui.NotifTypes.type(m.type)
        val o = ir.nojum.calendar.gfx.ui.NotifTypes.compose(s, m)
        // 13.2.2: ONE accent from the notification scheme (NotifInk) for the SYSTEM mode — light and dark tones, no per-type hue
        val vq = ir.nojum.calendar.gfx.ui.Notif13.verdictQ(o.title.ifEmpty { m.title })
        val inkL = ir.nojum.calendar.gfx.ui.NotifTypes.ink(kv, m.type, false); val inkD = ir.nojum.calendar.gfx.ui.NotifTypes.ink(kv, m.type, true)
        b.setColor(inkL.primary)
        val f = ir.nojum.calendar.gfx.ui.NotifTypes.font(kv, m.type); val k = ir.nojum.calendar.gfx.ui.NotifTypes.size(kv, m.type)
        val gr = when (ir.nojum.calendar.gfx.ui.NotifTypes.align(kv, m.type)) { 1 -> Gravity.CENTER_HORIZONTAL; 2 -> Gravity.LEFT; else -> Gravity.RIGHT }
        fun st(rv: RemoteViews, id: Int, sp: Float) { rv.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, sp * 0.9f * k); rv.setInt(id, "setGravity", gr or Gravity.CENTER_VERTICAL) }
        // #103: the alert time is drawn by us (showWhen off) in the selected font/digits; digits of every string follow the setting
        val P = NFont.persian(kv)
        val tm = try { if (m.atMs > 0) NFont.dig(P, Alerts.fmt(m.atMs)) else "" } catch (_: Throwable) { "" }
        val title0 = NFont.dig(P, o.title.ifEmpty { m.kind })
        // 13.2.2 (owner: «تکرار»): the alert time is added to the collapsed title only when neither the title nor the body says it already
        val title = ir.nojum.calendar.gfx.ui.NotifTypes.collapsedTitle(title0, o.body, tm)
        val small = rvT(ctx, "n12_small", f)
        val iT = id(ctx, "s_title"); val iS = id(ctx, "s_sub")
        small.setTextViewText(iT, NFont.dig(P, nb(title))); small.setTextViewText(iS, NFont.dig(P, o.body.firstOrNull()?.let { nb(it) } ?: o.fields.joinToString(" ${o.sep} ") { ir.nojum.calendar.gfx.ui.NoBreak.unit(it) }))
        st(small, iT, TITLE_SP); st(small, iS, BODY_SP)
        if (f != 2 && ir.nojum.calendar.gfx.ui.Notif13.render(kv) == 1) try {   // v13.1.2: picture body only on request — default = system text colours
            val lay = when (ir.nojum.calendar.gfx.ui.NotifTypes.align(kv, m.type)) { 1 -> "n14_img_c"; 2 -> "n14_img_l"; else -> "n14_img_r" }
            val img = RemoteViews(ctx.packageName, ctx.resources.getIdentifier(lay, "layout", ctx.packageName))
            var trunc = false
            // 13.2.2: one picture per system mode (Android 12+: both attached, SystemUI picks) — ink never baked for the wrong mode
            SysNight.apply(img, id(ctx, "n14_img"), SysNight.render(ctx) { dk -> alertBitmap(ctx, o, f, k, gr, if (dk) inkD else inkL, ty.glyph).also { if (lastTruncated) trunc = true } })
            // v12.0.11 (bug 2): the COLLAPSED alert is drawn with the app font too (One UI ignored @font in the TextView layout)
            FontManager.assets = ctx.applicationContext.assets; FontManager.appCtx = ctx.applicationContext
            val dm = ctx.resources.displayMetrics; val dens = dm.density; val wDp = minOf(dm.widthPixels, dm.heightPixels) / dens
            val wC = (if (android.os.Build.VERSION.SDK_INT >= 31) wDp - 140f else wDp - 72f).coerceIn(160f, 520f)
            val sub = NFont.dig(P, o.body.firstOrNull() ?: o.fields.joinToString(" ${o.sep} "))
            val sm = RemoteViews(ctx.packageName, ctx.resources.getIdentifier(lay, "layout", ctx.packageName))
            SysNight.apply(sm, id(ctx, "n14_img"), SysNight.render(ctx) { dk -> val ink = if (dk) inkD else inkL
                Notifier.art(ctx, (wC * dens).toInt(), (44 * dens).toInt()) { g -> ir.nojum.calendar.gfx.ui.Notif13.paintAlertCollapsed(g, wC, title, sub, f, k, ir.nojum.calendar.gfx.ui.NotifTypes.align(kv, m.type), ink.onSurface, ink.onSurfaceVariant, ink.primary, vq) } })
            sm.setContentDescription(id(ctx, "n14_img"), "$title، $sub"); img.setContentDescription(id(ctx, "n14_img"), (listOf(title) + o.body).joinToString("، "))
            lastTruncated = trunc
            b.setContentTitle(title).setContentText(NFont.dig(P, o.body.firstOrNull() ?: ""))
            b.setStyle(Notification.DecoratedCustomViewStyle()).setCustomContentView(sm).setCustomBigContentView(img)
            if (lastTruncated) fullTextAction(ctx, b, title, (listOf(o.title) + o.body + listOf(o.tag)).filter { it.isNotEmpty() }.joinToString("\n\n") { NFont.dig(P, it) })
            return
        } catch (t: Throwable) { android.util.Log.w(NjApp.TAG, "alert bitmap", t) }
        val big = rvT(ctx, "n13_alert", f)
        val aF = id(ctx, "a_fields"); val aR = id(ctx, "a_rule"); val aT = id(ctx, "a_title"); val aB = id(ctx, "a_body"); val aG = id(ctx, "a_tag")
        if (o.fields.isEmpty()) { big.setViewVisibility(aF, android.view.View.GONE); big.setViewVisibility(aR, android.view.View.GONE) }
        else { big.setTextViewText(aF, fieldsSpan(o.fields.map { NFont.dig(P, it) }, o.sep)); st(big, aF, 12f) }
        if (o.title.isEmpty()) big.setViewVisibility(aT, android.view.View.GONE) else { big.setTextViewText(aT, NFont.dig(P, nb(o.title))); st(big, aT, TITLE_SP) }
        if (o.body.isEmpty()) big.setViewVisibility(aB, android.view.View.GONE) else { big.setTextViewText(aB, NFont.dig(P, nb(o.body.joinToString("\n")))); st(big, aB, BODY_SP) }
        if (o.tag.isEmpty()) big.setViewVisibility(aG, android.view.View.GONE) else { big.setTextViewText(aG, NFont.dig(P, nb(o.tag))); st(big, aG, INFO_SP) }   // v13.1.2: system Info ink
        // 13.2.2: stripe + glyph = the scheme primary. The layout's @color/nj_n_primary (values / values-night / -v31 dynamic) already
        // follows the system mode; Android 12+ gets the app seed's own light/dark tones (setColorInt: SystemUI picks per mode), and a
        // colour the user picked on purpose is applied for the current mode below 12 (re-posted on a mode change, see SysNight).
        val seeded = ir.nojum.calendar.gfx.ui.NotifTypes.seed(kv, m.type) != 0
        if (SysNight.dual || seeded) SysNight.color(ctx, big, id(ctx, "a_stripe"), "setBackgroundColor", inkL.primary, inkD.primary)
        try { big.setImageViewBitmap(id(ctx, "a_glyph"), glyph(ctx, ty.glyph, -1))   // white glyph, tinted by android:tint / setColorFilter
            if (SysNight.dual || seeded) SysNight.color(ctx, big, id(ctx, "a_glyph"), "setColorFilter", inkL.primary, inkD.primary)
        } catch (_: Throwable) { big.setViewVisibility(id(ctx, "a_glyph"), android.view.View.GONE) }
        b.setContentTitle(title).setContentText(NFont.dig(P, o.body.firstOrNull() ?: ""))
        b.setStyle(Notification.DecoratedCustomViewStyle()).setCustomContentView(small).setCustomBigContentView(big)
    }

    /** Expanded alert drawn with the app's own Vazirmatn/naskh font: notification RemoteViews do not reliably honour app fonts (Samsung One UI ignores them). */
    /** #108: «متن کامل» action → MainActivity shows the whole text (nothing is lost when the ~250 dp big view is too small). */
    fun fullTextAction(ctx: Context, b: Notification.Builder, title: String, text: String) { try {
        val i = android.content.Intent(ctx, MainActivity::class.java).setAction("nojum.fulltext." + text.hashCode()).putExtra("fullTitle", title).putExtra("fullText", text)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pi = android.app.PendingIntent.getActivity(ctx, 7000 + (text.hashCode() and 0x3FF), i, android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT)
        b.addAction(Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(ctx, android.R.drawable.ic_menu_view), "متن کامل", pi).build())
    } catch (t: Throwable) { android.util.Log.w(NjApp.TAG, "full text action", t) } }
    /** #108: true when the last [alertBitmap] could not fit the whole text (an explicit «ادامه…» was drawn). */
    @Volatile var lastTruncated = false
    fun alertBitmap(ctx: Context, o: ir.nojum.calendar.gfx.ui.NotifTypes.Out, font: Int, k: Float, gravity: Int, ink: ir.nojum.calendar.gfx.ui.NotifInk.Ink, glyphName: String): android.graphics.Bitmap {
        val res = ctx.resources; val dm = res.displayMetrics; val d = dm.density; val sd = dm.scaledDensity
        fun fid(n: String) = res.getIdentifier(n, "font", ctx.packageName)
        // #82: app font from res/font, else from assets (some OEM receivers fail res.getFont) — never the system font for f 0/1
        fun asset(n: String) = android.graphics.Typeface.createFromAsset(ctx.assets, "fonts/$n")
        val tfR = if (font == 1) FontManager.naskh(ctx) else try { res.getFont(fid("nj_vazir_r")) } catch (_: Throwable) { asset("Vazirmatn-Regular.ttf") }
        val tfB = if (font == 1) android.graphics.Typeface.create(tfR, android.graphics.Typeface.BOLD) else try { res.getFont(fid("nj_vazir_b")) } catch (_: Throwable) { asset("Vazirmatn-Bold.ttf") }
        // #99: «فونت برنامه» — with the default font choice (0) an imported app font is used for alerts too
        // #103: font 0 = «فونت برنامه» → the app's live faces (imported font or bundled Vazirmatn), the same faces the app draws with
        val (tfR2, tfB2) = if (font == 0) try { NFont.faces(ctx, 0) } catch (_: Throwable) { tfR to tfB } else tfR to tfB
        val P = try { NFont.persian(Notifier.settings(ctx).kv) } catch (_: Throwable) { true }
        // 13.2.2: every colour from the scheme of the mode this picture is for (the caller renders one per system mode)
        val night = ink.dark; val acc = ink.primary; val fg = ink.onSurface; val fg2 = ink.onSurfaceVariant
        val w = (minOf(dm.widthPixels, dm.heightPixels) - 64 * d).toInt().coerceAtLeast((240 * d).toInt())
        val glyphW = (30 * d).toInt(); val stripe = 3 * d; val inner = w - glyphW - (6 * d).toInt()
        val al = when (gravity) { Gravity.CENTER_HORIZONTAL -> android.text.Layout.Alignment.ALIGN_CENTER; Gravity.LEFT -> android.text.Layout.Alignment.ALIGN_OPPOSITE; else -> android.text.Layout.Alignment.ALIGN_NORMAL }
        var kk = 1f; var lsp = 1.12f   // #108: auto-fit — size and line spacing shrink until the FULL text fits the ~250 dp big view
        fun lay(t0: CharSequence, tf: android.graphics.Typeface, sp: Float, c: Int, width: Int, maxL: Int, verdict: Boolean = false): android.text.StaticLayout {
            val t1 = NFont.dig(P, t0.toString()); NFont.lastFace = tf; NFont.lastText = t1
            // #106: the verdict clause («نحس (بدیمن) بزرگ») in the verdict colour
            val vq = if (verdict) ir.nojum.calendar.gfx.ui.Notif13.verdictQ(t1) else ir.nojum.calendar.gfx.ui.Notif13.NO_Q
            val t: CharSequence = ir.nojum.calendar.gfx.ui.Notif13.verdictSpan(t1)?.takeIf { vq != ir.nojum.calendar.gfx.ui.Notif13.NO_Q }?.let { r ->
                android.text.SpannableString(t1).also { it.setSpan(android.text.style.ForegroundColorSpan(ir.nojum.calendar.gfx.ui.Notif13.vText(vq, night)), r.first, r.last + 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) } } ?: t1
            val p = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; textSize = sp * k * kk * sd; color = c }
            return android.text.StaticLayout.Builder.obtain(t, 0, t.length, p, width).setAlignment(al)
                .setTextDirection(android.text.TextDirectionHeuristics.RTL).setLineSpacing(0f, lsp).setIncludePad(false)
                .setMaxLines(maxL).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
        }
        val parts = ArrayList<Pair<android.text.StaticLayout, Boolean>>() // (layout, fullWidth)
        val maxH = 248 * d; var gap = 4 * d; var h = 0f; var withFields = o.fields.isNotEmpty()
        // #108: never cut the text silently. Try: full size → smaller (≥ 80 %) with tighter lines → without the fields row.
        // Body lines are no longer capped at 3 lines; only if the text still does not fit, it is cut at a line and «ادامه…» is drawn
        // (lastTruncated → the caller adds a «متن کامل» action that opens the whole text in the app).
        for ((step, cfg) in listOf(Triple(1f, 1.12f, true), Triple(.92f, 1.04f, true), Triple(.86f, 1f, true), Triple(.86f, 1f, false), Triple(.8f, .98f, false)).withIndex()) {
            kk = cfg.first; lsp = cfg.second; withFields = cfg.third && o.fields.isNotEmpty(); gap = if (step >= 2) 2 * d else 4 * d
            parts.clear()
            if (withFields) parts += lay(o.fields.joinToString("  ${o.sep}  "), tfR2, 11f, fg2, w, 2) to true
            if (o.title.isNotEmpty()) parts += lay(o.title, tfB2, 13.5f, fg, inner, 2, verdict = true) to false
            for (l in o.body) parts += lay(l, tfR2, 12f, fg, inner, 60) to false
            if (o.tag.isNotEmpty()) parts += lay(o.tag, tfR2, 10.5f, acc, inner, 2) to false
            h = 0f; for ((l, _) in parts) h += l.height + gap
            if (withFields) h += 6 * d
            if (h <= maxH) break
        }
        lastTruncated = h > maxH
        val H = minOf(h, maxH).toInt().coerceAtLeast((24 * d).toInt())
        val bmp = android.graphics.Bitmap.createBitmap(w, H, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp); var y = 0f; var blockTop = -1f
        val rule = android.graphics.Paint().apply { color = ink.separator }
        val more = if (lastTruncated) lay("ادامه… (متن کامل در برنامه)", tfB2, 11f, acc, inner, 1) else null
        val lim = H - (more?.height ?: 0)
        for ((l, full) in parts) {
            if (y + l.height > lim) {   // #108: draw the lines that fit, then an explicit «ادامه…»
                val last = l.getLineForVertical((lim - y).toInt().coerceAtLeast(0)).let { if (l.getLineBottom(it) > lim - y) it - 1 else it }
                if (last >= 0) { c.save(); c.translate(0f, y); c.clipRect(0f, 0f, w.toFloat(), l.getLineBottom(last).toFloat()); l.draw(c); c.restore(); y += l.getLineBottom(last) }
                break }
            if (!full && blockTop < 0) blockTop = y
            c.save(); c.translate(if (full) 0f else 0f, y); l.draw(c); c.restore()
            y += l.height + gap
            if (full) { c.drawRect(0f, y, w.toFloat(), y + 1, rule); y += 6 * d }
        }
        if (more != null) { c.save(); c.translate(0f, H - more.height.toFloat()); more.draw(c); c.restore(); y = H.toFloat() }
        if (blockTop >= 0) {
            val sp = android.graphics.Paint().apply { color = acc }
            c.drawRect(w - stripe, blockTop, w.toFloat(), minOf(y, H.toFloat()), sp)
            try { val g = glyph(ctx, glyphName, acc); val gs = 20 * d
                c.drawBitmap(g, null, android.graphics.RectF(inner + 4 * d, blockTop + 2 * d, inner + 4 * d + gs, blockTop + 2 * d + gs), null) } catch (_: Throwable) { }
        }
        return bmp
    }
}

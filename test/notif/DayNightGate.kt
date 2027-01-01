package ir.nojum.calendar.test.notif

import ir.nojum.calendar.gfx.data.*
import ir.nojum.calendar.gfx.data.Real
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.test.f.AwtG2
import java.awt.image.BufferedImage

/**
 * 13.2.2 notification day/night + colour + repetition gate (JVM, headless). Owner reports: «در حالت شب رنگ اعلان‌ها خراب می‌شود»,
 * «رنگ‌ها خوب نیست», «عبارت‌های تکراری در اعلان‌ها».
 *
 *  A. scheme: NotifInk for light and dark, for 12 seed hues × every scheme variant × contrast level — every text role ≥ 4.5:1 on EVERY
 *     reference notification background of that mode; onPrimaryContainer on primaryContainer ≥ 4.5; graphics (primary) ≥ 3.
 *  B. app theme independence: the scheme, and every colour the painters draw, are identical with the app in light and in dark mode
 *     (ui.mode 1 / 2) — notifications follow only the SYSTEM mode.
 *  C. renders: the date picture notification (3 layouts × holiday × custom card colours × optional lines), the alert collapsed body
 *     and the settings previews of every alert type are drawn in light and dark through a recording G2; every text is checked against
 *     the colour under it (the fill it sits on composited over each reference shade) ≥ 4.5:1, and light ≠ dark ink.
 *  D. repetition: every alert type (wording from the same builders Alerts.kt posts) and the date notification model — no time string,
 *     phrase or content word appears in two parts (title / body lines / header fields / tag), with default settings and with every
 *     header field switched on (an older configuration).
 */
object DayNightGate {
    var fails = 0; var checks = 0
    fun fail(m: String) { fails++; println("FAIL $m") }
    fun check(ok: Boolean, m: String) { checks++; if (!ok) fail(m) }
    fun hx(c: Int) = "#" + Integer.toHexString(c).uppercase()

    class T(val s: String, val x: Float, val y: Float, val size: Float, val color: Int)
    class F(val x: Float, val y: Float, val w: Float, val h: Float, val color: Int)
    /** Records text and fills in absolute (translated) coordinates, delegating the drawing (and text measuring) to AwtG2. */
    class Rec(val d: G2) : G2 by d {
        var tx = 0f; var ty = 0f; val st = ArrayList<FloatArray>()
        val texts = ArrayList<T>(); val fills = ArrayList<F>()
        override fun save() { st += floatArrayOf(tx, ty); d.save() }
        override fun restore() { if (st.isNotEmpty()) { val a = st.removeAt(st.size - 1); tx = a[0]; ty = a[1] }; d.restore() }
        override fun translate(dx: Float, dy: Float) { tx += dx; ty += dy; d.translate(dx, dy) }
        override fun text(s: String, x: Float, y: Float, size: Float, color: Int, align: Int, weight: Int) { if (s.isNotBlank()) texts += T(s, x + tx, y + ty, size, color); d.text(s, x, y, size, color, align, weight) }
        override fun rrect(x: Float, y: Float, w: Float, h: Float, r: Float, color: Int) { fills += F(x + tx, y + ty, w, h, color); d.rrect(x, y, w, h, r, color) }
        override fun rect(x: Float, y: Float, w: Float, h: Float, color: Int) { if (h > 2f && w > 2f) fills += F(x + tx, y + ty, w, h, color); d.rect(x, y, w, h, color) }
        override fun textBlock(s: String, x: Float, y: Float, width: Float, size: Float, color: Int, harakat: Int, weight: Int, lineMult: Float, align: Int, draw: Boolean): Float =
            super<G2>.textBlock(s, x, y, width, size, color, harakat, weight, lineMult, align, draw)
        override fun glowText(s: String, x: Float, y: Float, size: Float, color: Int, glow: Int, radius: Float, align: Int, weight: Int) { text(s, x, y, size, color, align, weight) }
        override fun circle(cx: Float, cy: Float, r: Float, color: Int) { fills += F(cx - r + tx, cy - r + ty, 2 * r, 2 * r, color); d.circle(cx, cy, r, color) }
        /** Colour under the anchor of [t] over base [bg]: the last fill containing it (alpha-composited), else the base. */
        fun under(t: T, bg: Int): Int { var c = bg or (0xFF shl 24)
            for (f in fills) if (t.x >= f.x - .5f && t.x <= f.x + f.w + .5f && t.y >= f.y && t.y <= f.y + f.h) c = C.mix(c, f.color or (0xFF shl 24), (f.color ushr 24) / 255f) or (0xFF shl 24)
            return c }
    }
    fun rec(): Rec { val img = BufferedImage(1200, 1100, BufferedImage.TYPE_INT_ARGB); val g = AwtG2(img, 2f); Measure.g = g; return Rec(g) }

    fun appMode(mode: Int) { val kv = MemKV(); kv.put("ui.mode", mode); try { Theme.load(Settings(kv)) } catch (t: Throwable) { println("  (Theme.load: $t)") } }

    // ------------------------------------------------------------------ A + B: scheme
    fun scheme() {
        val hues = (0 until 12).map { M3.hct(it * 30.0, 60.0, 50.0) }
        for (variant in 0..8) for (cl in 0..2) for (seed in listOf(0) + hues) for (dark in listOf(false, true)) {
            M3.variant = variant; M3.contrastLevel = cl; M3.userSeed = seed
            val k = NotifInk.of(dark); val bgs = NotifInk.bgs(dark); val tag = "v$variant c$cl seed ${hx(seed)} ${if (dark) "dark" else "light"}"
            check(NotifInk.minContrast(k.onSurface, bgs) >= 7.0, "$tag onSurface ${hx(k.onSurface)} ${"%.2f".format(NotifInk.minContrast(k.onSurface, bgs))}")
            check(NotifInk.minContrast(k.onSurfaceVariant, bgs) >= 4.5, "$tag onSurfaceVariant ${hx(k.onSurfaceVariant)}")
            check(NotifInk.minContrast(k.primary, bgs) >= 4.5, "$tag primary ${hx(k.primary)}")
            check(NotifInk.minContrast(k.error, bgs) >= 4.5, "$tag error ${hx(k.error)}")
            check(C.contrast(k.onPrimaryContainer, k.primaryContainer) >= 4.5, "$tag onPrimaryContainer on container")
            check(C.contrast(k.onPrimary, k.primary) >= 4.5, "$tag onPrimary on primary")
            check(if (dark) C.lum(k.onSurface) > .5 else C.lum(k.onSurface) < .1, "$tag onSurface has the wrong polarity")
        }
        M3.variant = 0; M3.contrastLevel = 0; M3.userSeed = 0
        // per-type seeds the user can pick
        for (a in NotifTypes.ACCENTS.filter { it != 0 }) for (dark in listOf(false, true)) { val k = NotifInk.of(dark, a)
            check(NotifInk.minContrast(k.primary, NotifInk.bgs(dark)) >= 4.5, "type accent ${hx(a)} dark=$dark primary") }
        // B: app light vs app dark → identical notification scheme
        appMode(1); val l1 = NotifInk.sig(); appMode(2); val l2 = NotifInk.sig(); appMode(0)
        check(l1 == l2, "NotifInk depends on the app theme: $l1 vs $l2")
        // one accent: the default of every alert type is the app scheme, not the type's own hue
        for (ty in NotifTypes.TYPES) check(NotifTypes.seed(MemKV(), ty.id) == 0, "type ${ty.id} default accent is not the app scheme")
        println("A/B scheme: ${checks} checks")
    }

    // ------------------------------------------------------------------ C: renders
    fun today(holiday: Boolean, occ: Boolean) = TodayInfo(DateParts(1405, 10, 11), 6, DateParts(2027, 1, 1), DateParts(1448, 7, 21),
        if (occ) listOf(Occasion("جشن آغاز سال نو میلادی", false, 2), Occasion("ولادت امام محمد تقی (ع)", holiday, 1)) else emptyList(),
        7 * 60 + 37, 12 * 60 + 25, 17 * 60 + 13, emptyList(), .62, 20.0, true, "تربیع دوم", "حمل", false, "ساعت مشتری", "سعد", emptyList(), holiday)
    val now = 1767250000000L
    fun prayers(): List<Triple<String, String, Long>> = listOf("FAJR" to 5.7, "SUNRISE" to 7.6, "DHUHR" to 12.4, "MAGHRIB" to 17.5, "ISHA" to 18.4, "MIDNIGHT" to 23.2)
        .map { (k, h) -> Triple(k, NotifV8.SHORT[k] ?: k, now - 3_600_000L * 14 + (h * 3_600_000).toLong()) }
    fun checkTexts(r: Rec, base: IntArray, tag: String, min: Double = 4.5) {
        for (t in r.texts) { val worst = base.minOf { C.contrast(t.color, r.under(t, it)) }
            check(worst >= min, "$tag «${t.s.take(24)}» ${hx(t.color)} ${"%.2f".format(worst)}:1 < $min") }
    }
    fun renders() {
        val c0 = checks
        val inks = HashMap<String, List<Int>>()
        for (appM in listOf(1, 2)) { appMode(appM)
            for (layout in 0..2) for (bg in 0 until Notif13.BGS.size) for (hol in listOf(false, true)) for (extra in listOf(false, true)) for (dark in listOf(false, true)) {
                val kv = MemKV(); kv.put("nt.layout", layout); kv.put("nt.bg", bg); kv.put("nt.bg.m109", true); kv.put("notif.m1317", true)
                if (extra) { kv.put("nt.verdict", true); kv.put("notif.moon", true); kv.put("notif.sun", true); kv.put("notif.nextLine", true) }
                val c = Notif13.cfg(kv); val m = Notif13.build(kv, today(hol, true), prayers(), now)
                val p = Notif13.pal(c, dark, NotifInk.of(false).primary)
                val base = if (bg == 0) NotifInk.bgs(dark) else intArrayOf(p.bg)
                val r = rec(); Notif13.paintExpanded(r, 300f, c, m, p); r.save(); r.translate(0f, 300f); Notif13.paintCollapsed(r, 260f, c, m, p); r.restore()
                val tag = "date L$layout bg$bg hol=$hol extra=$extra ${if (dark) "dark" else "light"} app=$appM"
                check(r.texts.size >= 4, "$tag drew ${r.texts.size} texts")
                checkTexts(r, base, tag)
                inks["$layout|$bg|$hol|$extra|$dark|$appM"] = r.texts.map { it.color }
                if (hol) check(r.texts.any { it.color == p.holiday }, "$tag holiday date not in the error colour")
                val holOcc = " " + nsp(m.occ.filter { it.second }.joinToString(" ") { it.first }) + " "
                check(r.texts.none { it.color == p.holiday && !(it.s.contains(Fa.norm(m.day)) || it.s == m.day || it.s.contains("دی") || holOcc.contains(nsp(it.s))) }, "$tag error red used beyond the holiday date / holiday occasions")
            }
            // alert collapsed body + previews
            for (dark in listOf(false, true)) { val k = NotifInk.of(dark)
                val r = rec(); Notif13.paintAlertCollapsed(r, 280f, "اذان ظهر ۱۲:۲۵", "به افق تهران", 0, 1f, 0, k.onSurface, k.onSurfaceVariant, k.primary)
                checkTexts(r, NotifInk.bgs(dark), "alert collapsed ${if (dark) "dark" else "light"} app=$appM"); inks["alert|$dark|$appM"] = r.texts.map { it.color }
                for (ty in NotifTypes.TYPES) { val kv = MemKV(); val s = Settings(kv)
                    val o = NotifTypes.compose(s, msgs(ty.id).first(), java.time.ZoneId.of("Asia/Tehran"))
                    val rp = rec(); NotifTypes.paint(rp, 340f, dark, kv, ty.id, o)
                    checkTexts(rp, intArrayOf(NotifInk.refBg(dark)), "preview ${ty.id} ${if (dark) "dark" else "light"} app=$appM"); inks["prev|${ty.id}|$dark|$appM"] = rp.texts.map { it.color } }
            }
        }
        appMode(0)
        // B: identical ink with the app in light and in dark mode; C: light ≠ dark on the shade
        for ((key, v) in inks) if (key.endsWith("|1")) { val o = inks[key.dropLast(1) + "2"]; check(o == v, "ink of $key changes with the app theme") }
        for (layout in 0..2) { val l = inks["$layout|0|false|false|false|1"]!!; val d = inks["$layout|0|false|false|true|1"]!!; check(l.zip(d).all { it.first != it.second }, "L$layout: a text keeps the same ink in light and dark") }
        println("C renders: ${checks - c0} checks")
    }

    // ------------------------------------------------------------------ D: repetition
    val STOP = setOf("از", "تا", "به", "و", "در", "با", "برای", "را", "که", "است", "شد", "ساعت", "روز", "امروز", "یا", "این", "آن", "ی", "نه", "شما",
        "—", "-", "…", "؛", ".", "،", "تعطیل")
    /** Content words (numbers are checked as whole time strings below: a day number may equal an hour by chance). */
    fun toks(x: String): List<String> = NotifTypes.norm(x).replace(Regex("[«»()\\[\\]،؛:.!?؟\"'/]"), " ").split(' ').map { it.trim('‌', ' ') }
        .filter { it.length >= 2 && it !in STOP && it.any { ch -> ch !in '۰'..'۹' && ch != '٪' } }
    fun dupCheck(tag: String, parts: List<Pair<String, String>>) {
        val seen = HashMap<String, String>()
        for ((name, text) in parts) { val ts = toks(text).toSet()
            for (t in ts) { val prev = seen[t]; if (prev != null && prev != name) fail("$tag: «$t» in $prev and $name") else seen[t] = name }
            checks++ }
        // a time string anywhere twice (also inside one part, e.g. «اذان ظهر: ۱۲:۲۵ … ۱۲:۲۵»)
        val times = parts.flatMap { (n, t) -> Regex("[۰-۹]{1,2}:[۰-۹]{2}").findAll(NotifTypes.norm(t)).map { it.value to n }.toList() }
        val byT = times.groupBy { it.first }; for ((tm, l) in byT) check(l.map { it.second }.distinct().size == 1, "$tag: time $tm repeated in ${l.map { it.second }}")
    }
    fun msgs(type: String): List<NotifTypes.Msg> = when (type) {
        "hour" -> listOf(NotifTypes.msgHour("مشتری", "۱۳:۱۳", "۱۴:۰۱", true, now), NotifTypes.msgHour("زحل", "۱۹:۲۰", "۲۰:۱۸", false, now))
        "adhan" -> listOf(NotifTypes.msgAdhan("اذان ظهر ۱۲:۲۵", "شیخ بیگلو", now), NotifTypes.msgAdhan("اذان مغرب ۱۷:۳۱", "تهران", now))
        "preadhan" -> listOf(NotifTypes.msgPreAdhan("۱۰", "اذان مغرب", "۱۷:۳۱", "شیخ بیگلو", now))
        "qamar" -> listOf(NotifTypes.msgQamar(true, "از پنجشنبه ۱۶ دی ساعت ۰۸:۰۵ تا شنبه ۱۸ دی ساعت ۱۴:۲۰", false, now), NotifTypes.msgQamar(false, "از پنجشنبه ۱۶ دی ساعت ۰۸:۰۵ تا شنبه ۱۸ دی ساعت ۱۴:۲۰", true, now), NotifTypes.msgQamarEnd("شنبه ۱۸ دی ساعت ۱۴:۲۰", now))
        "saad" -> listOf(NotifTypes.msgSaad("سعد", "۲۱", now))
        "occasion" -> listOf(NotifTypes.msgOccasions(listOf("جشن آغاز سال نو میلادی" to false, "ولادت امام محمد تقی (ع)" to true), now))
        "salawat" -> listOf(NotifTypes.Msg("salawat", SalawatText.TITLE, "صلوات", "", SalawatText.ARABIC, "", SalawatText.SOURCE_TAG, now))
        "ayat" -> listOf(NotifTypes.msgAyat("خورشیدگرفتگی", "۱۰:۰۲", "۱۲:۱۱", "۱۱:۰۵", now))
        "reminder" -> listOf(NotifTypes.msgAstro("طلوع خورشید", "۱۰ دقیقه دیگر · پنجشنبه ۱۶ دی\nبه افق تهران", "تهران", now), NotifTypes.msgAstro("مقارنه‌ی ماه و زهره", "فردا · پنجشنبه ۱۶ دی", "تهران", now),
            NotifTypes.Msg("reminder", "یادآور روزشمار", "روزشمار", "", "۷ روز تا «سالگرد ازدواج»", "", "", now))
        else -> listOf(NotifTypes.Msg(type, "جمعه ۱۱ دی ۱۴۰۵", "تاریخ", "", "ماه در حمل · تربیع دوم", "", "", now, "تهران"))
    }
    fun repetition() {
        val c0 = checks; val z = java.time.ZoneId.of("Asia/Tehran")
        for (allFields in listOf(false, true)) for (ty in NotifTypes.TYPES) for (m in msgs(ty.id)) {
            val kv = MemKV(); kv.put("nt.m1322", true)
            if (allFields) { kv.put(NotifTypes.k(ty.id, "fields"), NotifTypes.FIELDS.joinToString(",") { it.first }); kv.put(NotifTypes.k(ty.id, "fieldsOn"), true) }
            val s = Settings(kv); s.kv.put("place.name", "تهران")
            val o = try { NotifTypes.compose(s, m, z) } catch (t: Throwable) { fail("compose ${ty.id}: $t"); continue }
            val tag = "${ty.id}${if (allFields) " (all fields)" else ""} «${o.title}»"
            if (!allFields) check(o.fields.isEmpty(), "$tag: header row shown by default: ${o.fields}")
            val parts = listOf("title" to o.title) + o.body.mapIndexed { i, l -> "body$i" to l } + listOf("fields" to o.fields.joinToString(" | "), "tag" to o.tag)
            dupCheck(tag, parts.filter { it.second.isNotEmpty() })
            // the collapsed title (NText): the post time only when not already said
            val ct = NotifTypes.collapsedTitle(o.title, o.body, NotifTypes.norm("۱۳:۱۳"))
            dupCheck("$tag collapsed", listOf("title" to ct, "sub" to (o.body.firstOrNull() ?: "")))
        }
        // migration clears stored header fields once
        run { val kv = MemKV(); kv.put("nt.hour.fields", "time,jalali,hijri,kind"); check(NotifTypes.fields(kv, "hour").isEmpty(), "migrate1322 kept an old header row") }
        // date notification: title / sub / prayer cells / lines
        for (sun in listOf(false, true)) for (hol in listOf(false, true)) {
            val kv = MemKV(); kv.put("notif.sun", sun); kv.put("notif.moon", true); kv.put("nt.verdict", true)
            val m = Notif13.build(kv, today(hol, true), prayers(), now)
            val parts = listOf("title" to m.title, "sub" to m.sub) + m.prayers.mapIndexed { i, p -> "cell$i" to "${p.label} ${p.time}" } + m.lines.mapIndexed { i, l -> "line$i" to l.first } +
                listOf("moon" to m.moon) + m.verdicts.mapIndexed { i, v -> "verdict$i" to "${v.label} ${v.value}" }
            dupCheck("date sun=$sun hol=$hol", parts.filter { it.second.isNotEmpty() })
            if (sun) check(m.lines.any { it.first.contains("غروب") } && m.lines.none { it.first.contains("طلوع") || it.first.contains("ظهر") }, "date: sun line must keep only غروب (طلوع/ظهر are in the prayer row): ${m.lines}")
        }
        println("D repetition: ${checks - c0} checks")
    }

    // ------------------------------------------------------------------ E: occasions complete (owner: «ناقص و تکه‌تکه»)
    fun nsp(x: String) = x.replace('\u00A0', ' ').replace('\u2068', ' ').replace('\u2069', ' ').replace(Regex(" +"), " ").trim()
    /** Every occasion text appears whole in the drawn lines (lines joined by a space = the text re-assembled at its word breaks), and
     *  no drawn line is wider than [maxW]. */
    fun complete(tag: String, r: Rec, occ: List<String>, maxW: Float) {
        val all = " " + nsp(r.texts.joinToString(" ") { it.s }) + " "
        for (o in occ) check(all.contains(" " + nsp(o) + " ") || all.contains(nsp(o)), "$tag: occasion not complete «${o.take(40)}»")
        check(!all.contains("…"), "$tag: «…» in an expanded/complete view")
        for (t in r.texts) check(r.d.textWidth(t.s, t.size, 0) <= maxW + 1f || t.s.length < 3, "$tag: line wider than the box «${t.s.take(30)}»")
    }
    fun occasions() {
        val c0 = checks
        try { Real.install(); Real.warmUp() } catch (t: Throwable) { fail("Real data: $t"); return }
        val real = Providers.today
        val days = ArrayList<List<Occasion>>()
        for (jy in 1404..1406) for (jm in 1..12) { val mi = try { real.month(jy, jm) } catch (_: Throwable) { null } ?: continue; for ((_, ev) in mi.events) if (ev.isNotEmpty()) days += ev }
        check(days.size > 200, "occasion data: only ${days.size} days")
        val allTitles = days.flatten().filter { it.kind != 3 }.distinctBy { it.title }
        val longest = allTitles.sortedByDescending { OccLines.items(listOf(it)).firstOrNull()?.first?.length ?: 0 }.take(3)
        val multi = days.map { d -> d.filter { it.kind != 3 } }.filter { it.size in 2..3 }.sortedByDescending { d -> d.sumOf { it.title.length } }.take(6)
        println("  occasion data: ${days.size} days, longest «${longest.firstOrNull()?.title}» (${longest.firstOrNull()?.title?.length} chars), ${multi.size} busy days")
        val cases = multi + listOf(longest) + listOf(longest.take(2))
        for ((ci, occs) in cases.withIndex()) {
            val items = OccLines.items(occs); val texts = items.map { it.first }
            val tdy = today(occs.any { it.holiday }, false).copy(occasions = occs)
            // notification (picture, expanded): 360 dp phone → 240 dp body; also at the largest notification text size
            for (kk in listOf(1f, 1.2f)) for (dark in listOf(false, true)) {
                val kv = MemKV(); kv.put("notif.sun", true); kv.put("n12.size", kk); kv.put("nt.bg.m109", true); kv.put("notif.m1317", true)
                val c = Notif13.cfg(kv); val m = Notif13.build(kv, tdy, prayers(), now); val p = Notif13.pal(c, dark, 0)
                val r = rec(); val hh = Notif13.paintExpanded(r, 240f, c, m, p)
                val occAll = " " + nsp(m.occ.joinToString(" ") { it.first }) + " "
                val occDrawn = Rec(r.d).also { rr -> r.texts.filter { t -> (t.color == p.fg2 || t.color == p.holiday) && (occAll.contains(" " + nsp(t.s).removeSuffix("…").trim()) || t.s.startsWith("…")) }.forEach { rr.texts += it } }
                complete("notif case$ci k=$kk", occDrawn, m.occ.map { it.first }, 240f)
                check(hh <= 252f, "notif case$ci: expanded body ${hh}dp > 252")
                check(r.texts.none { it.s.contains("طلوع") && m.occ.any { o -> it.s.contains(nsp(o.first).split(' ').first()) } }, "notif case$ci: occasion glued to the sun line")
                for ((o, hol) in m.occ) { val first = nsp(o).split(' ').first(); val t = r.texts.firstOrNull { nsp(it.s).contains(first) }
                    if (t != null) check(t.color == if (hol) p.holiday else p.fg2, "notif case$ci: «${o.take(20)}» colour ${hx(t.color)}") }
            }
            // widgets: the events widget (v9) at its default and a wide size, the legacy date/triple widgets
            for ((ww, wh) in listOf(300f to 150f, 320f to 180f)) { val kv = MemKV(); val s = Settings(kv)
                val r = rec(); WidgetsV9.paint("events", r, ww, wh, s, tdy.copy(occasions = occs))
                complete("widget events ${ww.toInt()}×${wh.toInt()} case$ci", Rec(r.d).also { rr -> r.texts.filter { t -> texts.any { o -> nsp(o).contains(nsp(t.s).split(' ').first()) } }.forEach { rr.texts += it } }, texts, ww - 28f) }
            // in-app day card (month card on the home page): 360 dp and 320 dp wide
            for (cw in listOf(360f, 320f)) { val r = rec(); val titles = occs.map { ir.nojum.calendar.gfx.data.Terms.plain(it.title) to it.holiday }
                OccLines.card(r, titles, cw, 30f, true, 0xFF111111.toInt(), 0xFF444444.toInt(), 0xFFB00020.toInt())
                complete("day card ${cw.toInt()} case$ci", r, titles.map { it.first }, cw - 32f) }
        }
        // mid-word / mid-ZWNJ: no drawn line starts or ends inside a word of the source text
        run { val o = "سالروز شهادت امام محمد باقر علیه‌السلام و روز بزرگداشت دانشمندان و پژوهشگران ایرانی در همه‌ی شهرها"
            val r = rec(); val out = OccLines.layout(r, listOf(o to false), 150f, 13f)
            check(out.complete && out.lines.joinToString(" ") { it.text }.let { nsp(it) } == nsp(o), "wrap is not whole-word: ${out.lines.map { it.text }}")
            check(out.lines.none { it.text.startsWith("‌") || it.text.endsWith("‌") }, "a line breaks at a ZWNJ") }
        // collapsed one-liner: clean «…» at a word
        run { val r = rec(); val l = OccLines.oneLine(r, listOf("جشن آغاز سال نو میلادی" to false, "ولادت امام محمد تقی (ع)" to true), 120f, 13f)
            check(l.endsWith("…") && !l.dropLast(1).endsWith(" "), "collapsed one-liner «$l»") }
        println("E occasions: ${checks - c0} checks")
    }

    @JvmStatic fun main(a: Array<String>) {
        try { scheme(); renders(); repetition(); occasions() } catch (t: Throwable) { t.printStackTrace(); fail("exception $t") }
        println(if (fails == 0) "DAYNIGHT GATE: PASS ($checks checks)" else "DAYNIGHT GATE: FAIL ($fails of $checks)")
        System.exit(if (fails == 0) 0 else 1)
    }
}

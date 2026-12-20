package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.astro.*
import ir.nojum.calendar.astro.EvCat
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*
import kotlin.math.*
import ir.nojum.calendar.astro.Body as AB

object Ev121 {
    fun catColor(c: EvCat): Int = when (c) { EvCat.LUNAR -> 0xFFB9C4FF.toInt(); EvCat.SOLAR -> 0xFFFFB13A.toInt(); EvCat.PLANET -> 0xFF7FD6FF.toInt(); EvCat.ECLIPSE -> 0xFFFF6B6B.toInt()
        EvCat.METEOR -> 0xFFB98CFF.toInt(); EvCat.OBSERVING -> 0xFF66E0BD.toInt(); EvCat.TRADITIONAL -> 0xFFE8A05C.toInt() }
    fun enabled(c: EvCat) = V121.s().bool("ev.cat.${c.name}", c != EvCat.TRADITIONAL || V121.showTrad) && (c != EvCat.TRADITIONAL || V121.showTrad)
    fun kind(e: AstroEvent) = when (e.certainty) { Certainty.COMPUTED -> V121.Kind.COMPUTED; Certainty.FORECAST -> V121.Kind.FORECAST; Certainty.TRADITIONAL -> V121.Kind.TRADITIONAL }
    fun card(e: AstroEvent): Node = FW.card(FW.title(e.title, listOfNotNull(e.cat.fa, "اهمیت " + "★".repeat(e.importance)).joinToString(" · ")),
        FW.kv(listOfNotNull(e.startMs?.let { "آغاز" to V121.dt(it) }, "اوج / لحظه" to V121.dts(e.peakMs), e.endMs?.let { "پایان" to V121.dt(it) },
            e.detail.takeIf { it.isNotEmpty() }?.let { "جزئیات" to it }, e.visibility.takeIf { it.isNotEmpty() }?.let { "از ${PlaceStore.current.name}" to it }), rowH = 34f),
        V121.tag(kind(e), e.method, e.source, e.accuracy, "محاسبه ${V121.dt(e.computedAtMs)} · ${e.engine}"), glow = 0)
}

/** v12.1 — month grid of astronomical events with category filters (G005, G017, G023–G031, G199–G202, G255, I18, I21). */
object EventsCal121 : P121() {
    private var mOff = 0; private var selDay = -1
    private val data = Async<List<AstroEvent>>()
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        val tj = FT.jalali(FT.todayJdn()); var y = tj.year; var m = tj.month + mOff
        while (m > 12) { m -= 12; y++ }; while (m < 1) { m += 12; y-- }
        val j0 = ir.nojum.calendar.cal.Jalali.toJdn(y, m, 1); val len = ir.nojum.calendar.cal.Jalali.toJdn(if (m == 12) y + 1 else y, if (m == 12) 1 else m + 1, 1) - j0
        out += FW.hero("تقویم رویدادهای نجومی", "${Fa.months[m - 1]} ${Fa.d(y)} · هر رویداد با آغاز، اوج، پایان، دقت و منبع", "calendar", Theme.accent)
        out += FW.stepper("${Fa.months[m - 1]} ${Fa.d(y)}", null, { mOff--; selDay = -1; refresh() }, { mOff++; selDay = -1; refresh() })
        val cats = EvCat.values().filter { it != EvCat.OBSERVING }
        out += FW.card(FW.title("دسته‌ها", "لمس برای روشن/خاموش (فیلتر تقویم)"),
            FW.pills(cats.map { c -> ((if (Ev121.enabled(c)) "● " else "○ ") + c.fa) to { if (c == EvCat.TRADITIONAL && !V121.showTrad) app.toast("احکام سنتی در تنظیمات ۱۲.۱ خاموش است") else { V121.s().put("ev.cat.${c.name}", !Ev121.enabled(c)); refresh() } } }))
        val on = cats.filter { Ev121.enabled(it) }.toSet()
        data.load("$y-$m|${on.joinToString()}|${PlaceStore.current.id}", root = { root }) { Events121.generate(Pages1207.localMs(j0, 0), Pages1207.localMs(j0 + len, 0), V121.obs(), on) }
        val ev = data.data ?: run { out += FW.note(if (data.error != null) "محاسبه انجام نشد." else "در حال محاسبه‌ی رویدادهای ماه…", 1); return out }
        val byDay = ev.groupBy { FT.jdnOf(it.peakMs) - j0 }
        val wd0 = (FT.jalali(j0).weekday) // 0 = Saturday
        out += GlassCard(Custom(6 * 54f + 26f, null) { g, w, h ->
            val cw = w / 7; val names = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
            for (k in 0 until 7) g.text(names[k], w - (k + .5f) * cw, 14f, 11f, Theme.TEXT3, 0)
            for (dd in 0 until len) { val cell = dd + wd0; val r = cell / 7; val col = cell % 7; val x = w - (col + 1) * cw; val yy = 24f + r * 54f
                val isToday = j0 + dd == FT.todayJdn(); if (isToday) g.rrect(x + 2, yy + 1, cw - 4, 50f, 10f, C.a(Theme.accent, .18f)); if (dd == selDay) g.strokeRRect(x + 2, yy + 1, cw - 4, 50f, 10f, 1.5f, Theme.accent)
                g.text(Fa.d(dd + 1), x + cw / 2, yy + 18f, 13f, Theme.TEXT, 0, if (isToday) 1 else 0)
                val es = byDay[dd] ?: continue; val cs = es.map { it.cat }.distinct().take(4)
                for ((i, c) in cs.withIndex()) g.circle(x + cw / 2 + (i - (cs.size - 1) / 2f) * 9f, yy + 34f, 3.2f, Ev121.catColor(c)) }
        }.also { }, pad = 10f)
        out += Custom(0f) { _, _, _ -> }
        out += FW.pills((0 until len).filter { byDay.containsKey(it) }.map { dd -> "${Fa.d(dd + 1)} ${Fa.months[m - 1]} (${Fa.d(byDay[dd]!!.size)})" to { selDay = if (selDay == dd) -1 else dd; refresh() } })
        val shown = if (selDay >= 0) byDay[selDay].orEmpty() else ev
        out += FW.note(if (selDay >= 0) "رویدادهای ${Fa.d(selDay + 1)} ${Fa.months[m - 1]}" else "همه‌ی ${Fa.d(ev.size)} رویداد این ماه", 1, Theme.TEXT2, 13f)
        for (e in shown) out += Ev121.card(e)
        return out
    }
}

/** v12.1 — Astro Sentinel / rare-event hunter (I01, I05, A28, G203, G274): the notable events of the next 24 months for this place. */
object Sentinel121 : P121() {
    private val data = Async<List<AstroEvent>>()
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val c = PlaceStore.current
        out += FW.hero("رصدبان رویدادهای نادر", "دو سال آینده از ${c.name} · فقط رویدادهای مهم", "bell", 0xFFFF8A80.toInt())
        data.load("${c.id}|${FT.todayJdn()}", root = { root }) {
            val now = Feat.now; val to = now + 730L * 86_400_000L; val o = V121.obs()
            val ev = Events121.generate(now, to, o, setOf(EvCat.ECLIPSE, EvCat.METEOR, EvCat.SOLAR)).filter { it.cat != EvCat.METEOR || it.importance >= 3 }.toMutableList()
            // close planetary conjunctions (< 1°) and supermoons from a lighter scan
            ev += Events121.generate(now, to, o, setOf(EvCat.PLANET)).filter { it.importance >= 3 }
            ev += Events121.generate(now, to, o, setOf(EvCat.LUNAR)).filter { it.title.contains("ابرماه") }
            // occultations of bright stars/planets visible from here (12.0.9 engine)
            try { for (x in Calc1209.occultations(now, to, o).filter { it.moonAltD > 0 || it.moonAltR > 0 }) ev += AstroEvent("oc${x.disappear}", EvCat.OBSERVING, "اختفای ${x.name} توسط ماه", "پنهان ${FT.hms(x.disappear)} · پیدا ${FT.hms(x.reappear)}",
                x.disappear, x.disappear, x.reappear, 3, Certainty.COMPUTED, "توپوسنتریک، لبه‌ی میانگین ماه", Events121.SRC_ENGINE, "چند ثانیه (ناهمواری لبه لحاظ نشده)", "ماه بالای افق") } catch (_: Throwable) {}
            ev.sortedBy { it.peakMs }
        }
        val ev = data.data ?: run { out += FW.note(if (data.error != null) "محاسبه انجام نشد." else "در حال پایش دو سال آینده…", 1); return out }
        out += FW.card(FW.note("${Fa.d(ev.size)} رویداد مهم. برای هشدار پیش از هر رویداد، «اعلان‌های نجومی» را در تنظیمات ۱۲.۱ روشن کنید."),
            Button("تنظیم اعلان‌ها", "bell", false) { app.openFeature("v121-settings") })
        for (e in ev) out += Ev121.card(e)
        return out
    }
}

/** v12.1 — meteor showers computed from the IMO working list (G190, G017, G296, G267). */
object Meteors121Page : P121() {
    private var yOff = 0; private var all = false
    private val data = Async<List<Meteors121.Peak>>()
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val c = PlaceStore.current
        val y = java.time.Instant.ofEpochMilli(Feat.now).atZone(FT.zone()).year + yOff
        out += FW.hero("بارش‌های شهابی", "سال ${Fa.d(y)} میلادی · ${c.name}", "star", 0xFFB98CFF.toInt())
        out += FW.stepper("سال ${Fa.d(y)}", null, { yOff--; refresh() }, { yOff++; refresh() })
        out += SelChips(listOf("بارش‌های اصلی (ZHR ≥ ۱۰ یا متغیر)", "همه‌ی ${Fa.d(Meteors121.LIST.size)} بارش"), if (all) 1 else 0) { all = it == 1; refresh() }
        val lm = SkyDark121.ofClass(V121.bortle).let { (it.nelmLo + it.nelmHi) / 2 }
        data.load("$y|${c.id}|$all|${V121.bortle}", root = { root }) { Meteors121.LIST.filter { all || it.zhr !in 0..9 }.map { Meteors121.peak(it, y, V121.obs(), lm, FT.zone()) }.sortedBy { it.peakMs } }
        val ps = data.data ?: run { out += FW.note("در حال محاسبه…", 1); return out }
        for (p in ps) { val s = p.shower
            out += FW.card(FW.title(s.fa, "${s.en} (${s.code}) · ZHR ${if (s.zhr < 0) "متغیر" else Fa.d(s.zhr)}"),
                FW.kv(listOf("بازه‌ی فعالیت" to "${FT.jShort(FT.jdnOf(p.startMs))} تا ${FT.jShort(FT.jdnOf(p.endMs - 1))}", "اوج (λ☉ = ${FT.num(s.lambdaSun, 2)}°)" to V121.dt(p.peakMs),
                    "رادیان در اوج (J2000)" to V121.ltr("RA ${FT.num(s.ra, 0)}°  Dec ${FT.num(s.dec, 0)}°") + " · ${Constellations.find(s.ra, s.dec).fa}",
                    "سرعت ورود به جو" to "${Fa.d(s.v)} کیلومتر بر ثانیه" + if (s.v > 55) " (تند)" else if (s.v < 30) " (کند)" else "", "شاخص جمعیت r" to FT.num(s.r, 1),
                    "بیشترین ارتفاع رادیان در شب اوج" to if (p.radAltMax > -90) "${V121.deg(p.radAltMax, 0)} ساعت ${FT.hm(p.radAltMaxMs)}" else "رادیان در تاریکی بالا نمی‌آید",
                    "ماه در شب اوج" to "روشنایی ${FT.num(p.moonIllum * 100, 0)}٪ · ارتفاع ${V121.deg(p.moonAltAtRadMax, 0)} در آن ساعت", "ساعت‌های تاریک (خورشید زیر −۱۲°)" to FT.num(p.darkHours, 1),
                    "نرخ قابل انتظار (آسمان Bortle ${Fa.d(V121.bortle)}، حد قدر ${FT.num(lm, 1)})" to if (s.zhr < 0) "متغیر — پیش‌بینی ندارد" else "حدود ${Fa.d(p.hourlyRate.roundToInt())} شهاب در ساعت",
                    "توصیه" to advice(p)), rowH = 34f),
                V121.tag(V121.Kind.FORECAST, "زمان اوج از طول خورشید (J2000)؛ نرخ = ZHR·sin(h)/r^(6.5−حد قدر)؛ ابر و آلودگی نوری محلی لحاظ نشده جز Bortle تنظیمات", Meteors121.SRC, "اوج بارش‌ها طبیعتاً چند ساعت پراکندگی دارد"))
        }
        out += FW.attribution("داده: International Meteor Organization، Meteor Shower Calendar 2026، جدول ۵. رادیان در روزهای دیگر حدود ۱° در روز جابه‌جا می‌شود (جدول ۶ IMO).")
        return out
    }
    private fun advice(p: Meteors121.Peak): String = when {
        p.radAltMax < 10 -> "رادیان از این عرض جغرافیایی پایین است؛ بارش ضعیف دیده می‌شود"
        p.moonIllum > 0.6 && p.moonAltAtRadMax > 0 -> "ماه روشن بالای افق است؛ پشت به ماه یا پس از غروب ماه رصد کنید"
        else -> "شرایط ماه مناسب است؛ ساعت ${FT.hm(p.radAltMaxMs)} و جای تاریک، بی‌تلسکوپ و با چشم"
    }
}

/** v12.1 — eclipse shadow path on the world map (G138, M06). */
object EclipseMap121 : P121() {
    private var idx = -1
    class D(val list: List<SolarEclipse>, val line: List<EclipsePath121.Pt>, val gp: EclipsePath121.Pt?)
    private val data = Async<D>()
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.hero("مسیر سایه‌ی کسوف", "خط مرکزی گرفت کامل یا حلقوی روی زمین", "sun", 0xFFFFB13A.toInt())
        val y0 = java.time.Instant.ofEpochMilli(Feat.now).atZone(FT.zone()).year
        data.load("$idx", root = { root }) {
            val l = (y0..y0 + 10).flatMap { Eclipses.solarEclipses(it) }.filter { it.central }.sortedBy { it.maxMs }
            val i = if (idx < 0) l.indexOfFirst { it.maxMs > Feat.now }.coerceAtLeast(0) else idx.coerceIn(0, l.size - 1)
            D(l, EclipsePath121.centralLine(l[i], 60), EclipsePath121.greatest(l[i]))
        }
        val d = data.data ?: run { out += FW.note("در حال محاسبه‌ی مسیر…", 1); return out }
        val i = if (idx < 0) d.list.indexOfFirst { it.maxMs > Feat.now }.coerceAtLeast(0) else idx.coerceIn(0, d.list.size - 1)
        val e = d.list[i]
        out += FW.stepper("${e.type.fa} · ${FT.jShort(FT.jdnOf(e.maxMs))}", "${Fa.d(i + 1)} از ${Fa.d(d.list.size)} گرفت مرکزی تا ${Fa.d(y0 + 10)}", { idx = (i - 1).coerceAtLeast(0); refresh() }, { idx = (i + 1).coerceAtMost(d.list.size - 1); refresh() })
        val line = d.line
        out += GlassCard(Custom(210f) { g, w, h ->
            val mw = w; val mh = mw / 2; val y0p = (h - mh) / 2
            g.image("tex/earth_day.webp", 0f, y0p, mw, mh, .85f)
            val px = { lon: Double -> ((lon + 180) / 360 * mw).toFloat() }
            val py = { lat: Double -> y0p + ((90 - lat) / 180 * mh).toFloat() }
            for (k in 1 until line.size) { val a = line[k - 1]; val b = line[k]; if (abs(a.lonDeg - b.lonDeg) < 90 && b.ms - a.ms <= 61_000) g.line(px(a.lonDeg), py(a.latDeg), px(b.lonDeg), py(b.latDeg), 2.5f, 0xFFFF3B30.toInt()) }
            d.gp?.let { g.circle(px(it.lonDeg), py(it.latDeg), 4f, 0xFFFFE066.toInt()) }
            val c = PlaceStore.current; g.strokeCircle(px(c.lon), py(c.lat), 4f, 1.5f, 0xFF00E5FF.toInt()) }, pad = 8f)
        out += FW.card(FW.kv(listOfNotNull("بیشینه‌ی گرفت" to V121.dts(e.maxMs), d.gp?.let { "نقطه‌ی بیشینه" to "${V121.lat(it.latDeg)} · ${V121.lon(it.lonDeg)}" },
            d.gp?.let { "پهنای تقریبی سایه در آن نقطه" to V121.km(it.umbraWidthKm) }, d.gp?.let { "ارتفاع خورشید آنجا" to V121.deg(it.sunAltDeg, 0) },
            "قدر / گاما" to "${FT.num(e.magnitude, 4)} / ${FT.num(e.gamma, 4)}", "طول خط مرکزی روی زمین" to "${Fa.d(line.size)} دقیقه"), rowH = 34f),
            FW.note("خط قرمز: مسیر مرکز سایه (ماه دقیقاً روی خورشید)؛ نقطه‌ی زرد: بیشترین گرفت؛ دایره‌ی آبی: مکان شما. ناحیه‌ی گرفت جزئی هزاران کیلومتر پهن‌تر است."),
            V121.tag(V121.Kind.COMPUTED, "برخورد محور سایه (خط خورشید–ماه) با بیضوی WGS-84، دوران زمین با GAST", Events121.SRC_ENGINE, "در برابر نقطه‌ی بیشینه‌ی ناسا (اسپناک) برای ۲۰۲۴، ۲۰۲۶، ۲۰۲۷: زیر ۱۰ کیلومتر (test/v121)"))
        return out
    }
}

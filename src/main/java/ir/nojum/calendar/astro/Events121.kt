package ir.nojum.calendar.astro

import kotlin.math.abs

/**
 * v12.1 unified astronomical event model (G199–G202, G255, G005, G023–G031, A21, I18, R34) and a generator for any period.
 * Every event carries start/peak/end, category, importance, a three-way certainty class (computed fact / forecast that depends on
 * weather or local observation / traditional belief), its method & source, the engine version and the time it was computed.
 */
enum class EvCat(val fa: String) { LUNAR("ماه"), SOLAR("خورشید و فصل"), PLANET("سیارات"), ECLIPSE("گرفت"), METEOR("بارش شهابی"), OBSERVING("رصدی"), TRADITIONAL("احکام سنتی") }
enum class Certainty(val fa: String) { COMPUTED("محاسبه‌ی علمی"), FORECAST("پیش‌بینی وابسته به هوا یا رصد"), TRADITIONAL("باور سنتی — نه پیش‌بینی علمی") }

data class AstroEvent(
    val id: String, val cat: EvCat, val title: String, val detail: String,
    val startMs: Long?, val peakMs: Long, val endMs: Long?,
    /** 1 low … 3 high */
    val importance: Int, val certainty: Certainty,
    val method: String, val source: String, val accuracy: String,
    val visibility: String = "", val computedAtMs: Long = System.currentTimeMillis(), val engine: String = Events121.ENGINE,
)

object Events121 {
    const val ENGINE = "Nojum engine 12.1 (VSOP87D + ELP/MPP02 + Pluto Meeus ch.37, ΔT model)"
    const val SRC_ENGINE = "محاسبه با موتور همین برنامه (VSOP87D، ELP/MPP02)"
    private val PLANETS = listOf(Body.MERCURY, Body.VENUS, Body.MARS, Body.JUPITER, Body.SATURN)

    /** All events in [fromMs, toMs) for observer [obs]; [cats] restricts the categories (heavy ones are skipped when off). */
    fun generate(fromMs: Long, toMs: Long, obs: Observer, cats: Set<EvCat> = EvCat.values().toSet()): List<AstroEvent> {
        val out = ArrayList<AstroEvent>()
        if (EvCat.LUNAR in cats) {
            for (p in Lunar.phases(fromMs, toMs)) out += AstroEvent("ph${p.epochMs}", EvCat.LUNAR, p.type.fa + (if (p.isSupermoon) " (ابرماه)" else if (p.isMicromoon) " (ریزماه)" else ""),
                "فاصله‌ی ماه ${(p.distanceKm / 1000).toInt()} هزار کیلومتر" + if (p.isSupermoon || p.isMicromoon) " · تعریف ابرماه: فاز در فاصله‌ی کمتر از ${(Lunar.SUPERMOON_KM / 1000).toInt()} هزار کیلومتر (تعریف رایج timeanddate/ناسا)" else "",
                null, p.epochMs, null, if (p.type.targetDeg % 180.0 == 0.0) 2 else 1, Certainty.COMPUTED, "اختلاف طول ظاهری ماه و خورشید = ۰/۹۰/۱۸۰/۲۷۰°", SRC_ENGINE, "کمتر از ۱ ثانیه (نسبت به astronomy-engine)")
            for (a in MoonEvents.apsides(fromMs, toMs)) out += AstroEvent("ap${a.ms}", EvCat.LUNAR, if (a.perigee) "حضیض ماه (نزدیک‌ترین)" else "اوج ماه (دورترین)", "فاصله‌ی مرکز به مرکز ${"%,d".format(a.distKm.toLong())} کیلومتر",
                null, a.ms, null, 1, Certainty.COMPUTED, "کمینه/بیشینه‌ی فاصله‌ی زمین‌مرکزی", SRC_ENGINE, "حدود ۱ دقیقه")
            for (n in MoonEvents.nodeCrossings(fromMs, toMs)) out += AstroEvent("nd${n.ms}", EvCat.LUNAR, if (n.ascending) "عبور ماه از گره‌ی صعودی (رأس)" else "عبور ماه از گره‌ی نزولی (ذنب)",
                "عرض دایرةالبروجی ماه صفر می‌شود؛ گرفت‌ها فقط نزدیک گره‌ها رخ می‌دهند", null, n.ms, null, 1, Certainty.COMPUTED, "ریشه‌ی عرض دایرةالبروجی ظاهری ماه", SRC_ENGINE, "کمتر از ۱ ثانیه")
        }
        if (EvCat.SOLAR in cats) {
            val y0 = java.time.Instant.ofEpochMilli(fromMs).atZone(java.time.ZoneOffset.UTC).year
            val y1 = java.time.Instant.ofEpochMilli(toMs).atZone(java.time.ZoneOffset.UTC).year
            for (y in y0..y1) for ((s, t) in Seasons.year(y)) if (t in fromMs until toMs) out += AstroEvent("se$t", EvCat.SOLAR, s.fa, "طول ظاهری خورشید ${s.targetDeg.toInt()}°", null, t, null, 3, Certainty.COMPUTED, "طول ظاهری خورشید", SRC_ENGINE, "کمتر از ۱ ثانیه")
        }
        if (EvCat.PLANET in cats) {
            for (b in PLANETS + listOf(Body.URANUS, Body.NEPTUNE)) for (st in Transits.stations(b, fromMs, toMs)) out += AstroEvent("st${b}${st.epochMs}", EvCat.PLANET, "${b.fa}: ${st.type.fa}", "", null, st.epochMs, null, 1, Certainty.COMPUTED, "سرعت طولی ظاهری = صفر", SRC_ENGINE, "چند دقیقه (ایستایی کند است)")
            for (b in listOf(Body.MERCURY, Body.VENUS)) for (e in Planets121.maxElongations(b, fromMs, toMs)) out += AstroEvent("me${b}${e.ms}", EvCat.PLANET, "بیشترین کشیدگی ${if (e.evening) "شرقی (شامگاهی)" else "غربی (صبحگاهی)"} ${b.fa}",
                "${"%.1f".format(e.elongDeg)}° از خورشید", null, e.ms, null, 2, Certainty.COMPUTED, "بیشینه‌ی فاصله‌ی زاویه‌ای از خورشید", SRC_ENGINE, "حدود ۱ دقیقه")
            for (b in PLANETS) for (a in Transits.aspects(Body.MOON, b, fromMs, toMs, listOf(Aspect.values()[0]))) {
                val m = Ephemeris.position(Body.MOON, a.epochMs, false); val p = Ephemeris.position(b, a.epochMs, false)
                val sep = AMath.separationDeg(m.lonDeg, m.latDeg, p.lonDeg, p.latDeg)
                out += AstroEvent("mc${b}${a.epochMs}", EvCat.PLANET, "مقارنه‌ی ماه و ${b.fa}", "هم‌طولی دایرةالبروجی؛ فاصله‌ی زاویه‌ای در همان لحظه ${"%.1f".format(sep)}°",
                    null, a.epochMs, null, if (b == Body.VENUS || b == Body.JUPITER) 2 else 1, Certainty.COMPUTED, "مقارنه‌ی طولی (نه کمترین فاصله)", SRC_ENGINE, "کمتر از ۱ دقیقه")
            }
            for (i in PLANETS.indices) for (j in i + 1 until PLANETS.size) for (a in Transits.aspects(PLANETS[i], PLANETS[j], fromMs, toMs, listOf(Aspect.values()[0]))) {
                val p = Ephemeris.position(PLANETS[i], a.epochMs, false); val q = Ephemeris.position(PLANETS[j], a.epochMs, false)
                val sep = AMath.separationDeg(p.lonDeg, p.latDeg, q.lonDeg, q.latDeg)
                out += AstroEvent("pc${a.epochMs}", EvCat.PLANET, "مقارنه‌ی ${PLANETS[i].fa} و ${PLANETS[j].fa}", "فاصله‌ی زاویه‌ای ${"%.1f".format(sep)}°" + if (Ephemeris.elongationDeg(PLANETS[i], a.epochMs) < 12) " · نزدیک خورشید، دیده نمی‌شود" else "",
                    null, a.epochMs, null, if (sep < 1) 3 else 2, Certainty.COMPUTED, "مقارنه‌ی طولی", SRC_ENGINE, "کمتر از ۱ دقیقه")
            }
        }
        if (EvCat.ECLIPSE in cats) {
            val y0 = java.time.Instant.ofEpochMilli(fromMs).atZone(java.time.ZoneOffset.UTC).year
            val y1 = java.time.Instant.ofEpochMilli(toMs).atZone(java.time.ZoneOffset.UTC).year
            for (y in y0..y1) {
                for (e in Eclipses.solarEclipses(y)) if (e.maxMs in fromMs until toMs) { val l = Eclipses.solarLocal(e, obs)
                    out += AstroEvent("es${e.maxMs}", EvCat.ECLIPSE, "خورشیدگرفتگی ${e.type.fa}", "قدر ${"%.3f".format(e.magnitude)}", null, e.maxMs, null, 3, Certainty.COMPUTED, "هندسه‌ی سایه (گاما، قدر)", SRC_ENGINE, "چند ثانیه", localVis(l)) }
                for (e in Eclipses.lunarEclipses(y)) if (e.maxMs in fromMs until toMs) { val l = Eclipses.lunarLocal(e, obs)
                    out += AstroEvent("el${e.maxMs}", EvCat.ECLIPSE, "ماه‌گرفتگی ${e.type.fa}", "", null, e.maxMs, null, 3, Certainty.COMPUTED, "سایه‌ی زمین (Danjon برای بزرگ‌شدن سایه)", SRC_ENGINE, "چند ثانیه", localVis(l)) }
            }
        }
        if (EvCat.METEOR in cats) {
            val y0 = java.time.Instant.ofEpochMilli(fromMs).atZone(java.time.ZoneOffset.UTC).year
            val y1 = java.time.Instant.ofEpochMilli(toMs).atZone(java.time.ZoneOffset.UTC).year
            for (y in y0 - 1..y1 + 1) for (s in Meteors121.LIST) { if (s.zhr in 0..9) continue
                val pk = Meteors121.peak(s, y, obs); if (pk.peakMs !in fromMs until toMs) continue
                out += AstroEvent("mt${s.code}$y", EvCat.METEOR, "اوج بارش ${s.fa}", "ZHR ${if (s.zhr < 0) "متغیر" else s.zhr} · روشنایی ماه ${(pk.moonIllum * 100).toInt()}٪ · بیشترین ارتفاع رادیان ${pk.radAltMax.toInt()}°",
                    pk.startMs, pk.peakMs, pk.endMs, if (s.zhr >= 50) 3 else 2, Certainty.FORECAST, "زمان اوج از λ☉ فهرست IMO؛ نرخ واقعی به آسمان و هوا بستگی دارد", Meteors121.SRC, "اوج: چند ساعت (طبیعت بارش)") }
        }
        if (EvCat.TRADITIONAL in cats) {
            for (iv in MoonInScorpio.intervals(fromMs, toMs, ScorpioMode.SIGN)) out += AstroEvent("qs${iv.startMs}", EvCat.TRADITIONAL, "قمر در عقرب (برج استوایی)", "", iv.startMs, iv.startMs, iv.endMs, 1, Certainty.TRADITIONAL, "طول دایرةالبروجی ظاهری ماه ۲۱۰° تا ۲۴۰°", "زمان: موتور همین برنامه؛ حکم: متون اختیارات", "کمتر از ۵ ثانیه")
        }
        return out.sortedBy { it.peakMs }
    }
    private fun localVis(l: LocalEclipse): String = if (!l.visible) "از این مکان دیده نمی‌شود" else "از این مکان دیده می‌شود؛ ارتفاع در بیشینه ${l.altitudeAtMaxDeg.toInt()}°"
}

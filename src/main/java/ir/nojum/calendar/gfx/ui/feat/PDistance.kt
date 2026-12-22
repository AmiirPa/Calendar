package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.astro.*
import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

object DistancePage : FPage() {
    private var tab = 0
    private var a: PlaceStore.Cur? = null
    private var b: PlaceStore.Cur? = null
    private val KM_AU = 149597870.7
    private val C_KMS = 299792.458
    private fun cur(p: ir.nojum.calendar.places.Place) = PlaceStore.Cur(p.id, p.displayName, p.subtitleFa, p.lat, p.lon, (p.elevation ?: 0).toDouble(), p.tz, p.countryCode)

    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += SelChips(listOf("شهر تا شهر", "تا خورشید، ماه و سیارات", "فاصله‌های دیگر"), tab) { tab = it; refresh() }
        val here = PlaceStore.current
        when (tab) {
            0 -> {
                val pa = a ?: here
                out += FW.field("مبدأ", pa.name + " · " + pa.sub, "pin") { FPick.place(app, "مبدأ") { a = cur(it); refresh() } }
                out += FW.field("مقصد", b?.let { it.name + " · " + it.sub } ?: "یک شهر یا روستا انتخاب کنید", "pin", Theme.accent2) { FPick.place(app, "مقصد") { b = cur(it); refresh() } }
                val pb = b
                if (pb != null) {
                    val d = Geo.km(pa.lat, pa.lon, pb.lat, pb.lon); val br = Geo.bearing(pa.lat, pa.lon, pb.lat, pb.lon)
                    out += GlassCard(Custom(150f) { g, w, h ->
                        g.glowText("${FT.group(d.roundToLong())} km", w / 2, 40f, 34f, Theme.accent, C.a(Theme.accent, .6f), 14f, 0, 2)
                        g.text("فاصله‌ی مستقیم (کمان بزرگ کره‌ی زمین)", w / 2, 80f, 12f, Theme.TEXT2, 0, 0)
                        val cx = w / 2; val cy = 118f
                        g.line(cx - 120f, cy, cx + 120f, cy, 1f, Theme.HAIRLINE); g.circle(cx + 120f, cy, 6f, Theme.accent); g.circle(cx - 120f, cy, 6f, Theme.accent2)
                        g.text(pa.name, cx + 120f, cy + 18f, 11f, Theme.TEXT2, 0, 0); g.text(pb.name, cx - 120f, cy + 18f, 11f, Theme.TEXT2, 0, 0)
                    }, pad = 12f, glow = Theme.accent)
                    out += FW.card(FW.kv(listOf(
                        "به مایل" to "${FT.group((d / 1.609344).roundToLong())} مایل",
                        "مایل دریایی" to "${FT.group((d / 1.852).roundToLong())} nmi",
                        "جهت از مبدأ" to "${FT.num(br, 0)}° · ${Geo.dir(br)}",
                        "پرواز (۸۵۰ کیلومتر بر ساعت)" to FT.dur((d / 850 * 3600_000).toLong()),
                        "خودرو (تقریبی، ۱٫۳ برابر مسیر مستقیم با ۹۰ کیلومتر بر ساعت)" to FT.dur((d * 1.3 / 90 * 3600_000).toLong()),
                        "پیاده (۵ کیلومتر بر ساعت)" to FT.dur((d / 5 * 3600_000).toLong()),
                        "نور" to "${FT.num(d / C_KMS * 1000, 2)} میلی‌ثانیه",
                        "اختلاف ارتفاع" to "${FT.group((pb.elev - pa.elev).roundToLong())} متر",
                        "اختلاف طول جغرافیایی (زمان خورشیدی)" to "${FT.num(abs(pb.lon - pa.lon) * 4, 0)} دقیقه")))
                }
            }
            1 -> {
                val ms = Feat.now; val obs = Observer(here.lat, here.lon, here.elev)
                out += FW.note("فاصله‌ی لحظه‌ای از ${here.name} (برای ماه، فاصله‌ی توپوسنتریک یعنی از سطح زمین در محل شما).", 1)
                val bodies = listOf(Body.SUN, Body.MOON, Body.MERCURY, Body.VENUS, Body.MARS, Body.JUPITER, Body.SATURN, Body.URANUS, Body.NEPTUNE, Body.PLUTO)
                val rows = ArrayList<RowList.Row4>()
                for (bd in bodies) try {
                    val p = Ephemeris.position(bd, ms, true)
                    val hz = RiseSet.horizontal(bd, ms, obs)
                    val geo = p.distanceKm; val re = 6371.0 + here.elev / 1000
                    val topo = sqrt(geo * geo + re * re - 2 * geo * re * sin(Math.toRadians(hz.altitudeDeg)))
                    val km = if (bd == Body.MOON) topo else topo
                    val light = km / C_KMS
                    val trend = if (p.distSpeedAUPerDay < 0) "در حال نزدیک شدن" else "در حال دور شدن"
                    rows += RowList.Row4("${bd.fa} (${bd.faAlt})", "${if (km > 2e6) FT.num(km / KM_AU, 4) + " واحد نجومی · " else ""}نور: ${if (light < 120) FT.num(light, 2) + " ثانیه" else FT.dur((light * 1000).toLong())} · $trend · ${if (hz.altitudeDeg > 0) "بالای افق" else "زیر افق"}",
                        "${FT.group(km.roundToLong())} km", if (hz.altitudeDeg > 0) Theme.GREEN else Theme.TEXT3)
                } catch (_: Throwable) {}
                out += FW.card(RowList(rows, 66f))
                out += FW.attribution("محاسبه با VSOP87 و ELP/MPP02؛ دقت فاصله بهتر از چند کیلومتر برای ماه و چند صد کیلومتر برای سیارات.")
            }
            else -> {
                val rows = ArrayList<Pair<String, String>>()
                fun d(n: String, la: Double, lo: Double) { rows += n to "${FT.group(Geo.km(here.lat, here.lon, la, lo).roundToLong())} km · ${Geo.dir(Geo.bearing(here.lat, here.lon, la, lo))}" }
                d("کعبه (مکه)", 21.4225, 39.8262); d("حرم امام حسین (کربلا)", 32.6165, 44.0324); d("حرم امام علی (نجف)", 31.9960, 44.3148); d("حرم امام رضا (مشهد)", 36.2880, 59.6157)
                d("مسجد النبی (مدینه)", 24.4672, 39.6112); d("بیت‌المقدس", 31.7780, 35.2354); d("تخت جمشید", 29.9353, 52.8916); d("قله‌ی دماوند", 35.9517, 52.1092)
                d("قطب شمال", 90.0, 0.0); d("قطب جنوب", -90.0, 0.0)
                rows += "تا خط استوا" to "${FT.group((abs(here.lat) * 111.195).roundToLong())} km"
                rows += "تا نصف‌النهار گرینویچ (روی مدار شما)" to "${FT.group((abs(here.lon) * 111.32 * cos(Math.toRadians(here.lat))).roundToLong())} km"
                val rLat = 6378.137 * sqrt(((6378.137 * 6378.137 * cos(Math.toRadians(here.lat))).pow(2) + (6356.752 * 6356.752 * sin(Math.toRadians(here.lat))).pow(2)) / ((6378.137 * cos(Math.toRadians(here.lat))).pow(2) + (6356.752 * sin(Math.toRadians(here.lat))).pow(2))) / 6378.137
                rows += "تا مرکز زمین" to "${FT.group((rLat + here.elev / 1000).roundToLong())} km"
                rows += "نقطه‌ی مقابل شما روی زمین (آنتی‌پود)" to "${FT.num(-here.lat, 1)}°، ${FT.num(if (here.lon > 0) here.lon - 180 else here.lon + 180, 1)}°"
                rows += "ایستگاه فضایی بین‌المللی (ارتفاع مدار)" to "حدود ۴۲۰ km"
                val yrs = (Feat.now - 1735689600000L) / (365.25 * 86400_000)
                rows += "وویجر ۱ (تخمینی)" to "${FT.num((24.96e9 + yrs * 17 * 3.15576e7) / 1e9, 2)} میلیارد km"
                rows += "پروکسیما قنطورس (نزدیک‌ترین ستاره)" to "۴٫۲۴ سال نوری"
                rows += "مرکز کهکشان راه شیری" to "حدود ۲۶٬۰۰۰ سال نوری"
                rows += "کهکشان آندرومدا" to "حدود ۲٫۵ میلیون سال نوری"
                out += FW.card(FW.title("از ${here.name}"), FW.kv(rows, rowH = 40f))
            }
        }
        return out
    }
}

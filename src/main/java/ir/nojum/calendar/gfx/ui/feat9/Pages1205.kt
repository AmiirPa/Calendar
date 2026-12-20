package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.astro.Body
import ir.nojum.calendar.astro.Observer
import ir.nojum.calendar.astro.RiseSet
import ir.nojum.calendar.gfx.data.Shari
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*
import java.time.ZoneId

/** v12.0.5 «اوقات شرعی دقیق» (NEXT_BATCH item 2): midnight per marja', last third of the night, zawal, fasting length,
 *  Sun over the Kaaba, eclipses visible here with the Salat al-Ayat window. Sources: gfx/data/Shari.kt. */
object Pages1205 {
    fun install() { Index9.reg(Index9.F("shari-exact", "اوقات شرعی دقیق", "نیمه‌شب شرعی، زوال، روزه، خورشید بر فراز کعبه، نماز آیات", "moon") { ShariExactPage.page(it) }) }
}

object ShariExactPage : FPage() {
    private var dayOff = 0
    private val ecl = Async<List<Shari.Ecl>>()
    override fun onOpen(app: NojumApp) { PlaceStore.init(app.s) }
    private fun hms(ms: Long): String { val t = FT.zdt(ms); return Fa.d("%02d:%02d:%02d".format(t.hour, t.minute, t.second)) }
    private fun hm(ms: Long): String = FT.hm(ms)

    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val c = PlaceStore.current; val z = FT.zone(); val jdn = FT.todayJdn() + dayOff
        out += FW.hero("اوقات شرعی دقیق", "به افق ${c.name} · محاسبه از موقعیت خورشید، بدون جدول", "moon", 0xFF5CF29A.toInt())
        out += FW.stepper(FT.jLong(jdn), null, { dayOff--; refresh() }, { dayOff++; refresh() })
        val d = try { Shari.day(jdn, c.lat, c.lon, z) } catch (_: Throwable) { null }
        if (d == null) { out += FW.note("در این روز و این عرض جغرافیایی، غروب یا فجر رخ نمی‌دهد؛ این اوقات تعریف نمی‌شود.", 1); return out }
        out += FW.card(FW.title("نیمه‌شب شرعی", "پایان وقت اختیاری نماز مغرب و عشا"), FW.kv(listOf(
            "میانه‌ی غروب تا اذان صبح (آیت‌الله سیستانی، آیت‌الله خامنه‌ای)" to hm(d.midnightJafari),
            "میانه‌ی غروب تا طلوع آفتاب (امام خمینی)" to hm(d.midnightKhomeini),
            "آغاز ثلث آخر شب (غروب تا اذان صبح)" to hm(d.lastThird)), rowH = 44f),
            FW.note("منابع: ${Shari.SRC_MID_SISTANI} · ${Shari.SRC_MID_LEADER} · ${Shari.SRC_MID_KHOMEINI} · ثلث آخر: ${Shari.SRC_THIRD}. غروب ${hm(d.sunset)}، اذان صبح فردا ${hm(d.fajrNext)}، طلوع فردا ${hm(d.sunriseNext)}."))
        out += FW.card(FW.title("زوال (ظهر شرعی)"), FW.kv(listOf(
            "عبور مرکز خورشید از نصف‌النهار" to hms(d.transit),
            "میانه‌ی طلوع تا غروب آفتاب" to hms(d.zawalMid),
            "اختلاف دو تعریف" to Fa.d(kotlin.math.abs(d.transit - d.zawalMid) / 1000) + " ثانیه"), rowH = 40f),
            FW.note("تعریف دوم در پاسخ دفتر آیت‌الله سیستانی آمده است (${Shari.SRC_MID_SISTANI})."))
        out += FW.card(FW.title("روزه", "از اذان صبح تا اذان مغرب، با روش محاسبه‌ی انتخاب‌شده"), FW.kv(listOf(
            "اذان صبح" to hm(d.fajr), "اذان مغرب" to hm(d.maghrib), "مدت روزه" to FT.dur(d.fastMs)), rowH = 38f))
        // Sun over the Kaaba
        val y = FT.zdt(Feat.now).year; val obs = Observer(c.lat, c.lon, c.elev)
        val kr = (Shari.kaaba(y) + Shari.kaaba(y + 1)).filter { it > Feat.now - 86_400_000L }.take(2).map { ms ->
            val alt = RiseSet.horizontal(Body.SUN, ms, obs, true).altitudeDeg
            val mk = FT.zdt(ms, ZoneId.of("Asia/Riyadh"))
            FT.jLong(FT.jdnOf(ms, z)) to "${hm(ms)} به وقت شما · ${Fa.time(mk.hour, mk.minute)} مکه · " + if (alt > 3) "خورشید ${Fa.d(alt.toInt())}° بالای افق شماست" else "در افق شما خورشید زیر افق یا نزدیک آن است" }
        if (kr.isNotEmpty()) out += FW.card(FW.title("خورشید بر فراز کعبه", "در این لحظه سایه‌ی هر شاخص قائم درست در جهت مخالف قبله است"), FW.kv(kr, rowH = 54f),
            FW.note("محاسبه: روزی که میل خورشید هنگام عبور از نصف‌النهار مکه به عرض کعبه (۲۱٫۴۲۲۵°) نزدیک‌ترین است؛ دقت در حد دقیقه."))
        // eclipses + Salat al-Ayat
        ecl.load(c.id, root = { root }) { Shari.eclipses(Feat.now, obs, 4) }
        val el = ecl.data
        if (el == null) out += FW.note("در حال محاسبه‌ی گرفت‌های پیش‌رو…", 1)
        else {
            val rows = el.take(8).map { e ->
                val when_ = FT.jLong(FT.jdnOf(e.startMs, z))
                Label("${e.title} · $when_", 14f, if (e.ayat) Theme.TEXT else Theme.TEXT2, 1) to
                    (if (e.ayat) "از ${hm(e.startMs)} تا ${hm(e.endMs)} (بیشینه ${hm(e.maxMs)}) · قدر ${FT.num(e.magnitude, 2)} · نماز آیات: از آغاز گرفتگی تا پایان آن"
                     else "نیم‌سایه‌ای، ${hm(e.startMs)} تا ${hm(e.endMs)} · ماه با چشم تیره دیده نمی‌شود؛ حکمی برای آن ادعا نمی‌شود — از مرجع خود بپرسید")
            }
            out += FW.card(listOf(FW.title("گرفت‌های قابل مشاهده در افق شما", "۴ سال آینده · نماز آیات")) +
                (if (rows.isEmpty()) listOf(FW.note("در این بازه گرفتی در افق شما دیده نمی‌شود.", 1)) else rows.flatMap { (l, s) -> listOf(l, FW.note(s)) }) +
                listOf(FW.note("حکم: ${Shari.SRC_AYAT} — «هر چند مقدار گرفتگی کم باشد». وقت: ${Shari.SRC_AYAT_TIME}. زمان‌ها از محاسبه‌ی نجومی (Meeus، فصل ۵۴، با اِفِمِرید کامل) و برای مکان شماست.")))
        }
        out += FW.attribution("احکام از سایت‌های رسمی دفاتر مراجع نقل شده است؛ برای مرجع دیگر به رساله‌ی او مراجعه کنید.")
        return out
    }
}

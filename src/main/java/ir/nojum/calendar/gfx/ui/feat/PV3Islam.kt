package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.Hijri
import ir.nojum.calendar.cal.HijriMode
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.gfx.ui.*
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin

/* v12.0.5: ShiaExtra (v3, unsourced list) removed — the Shia calendar now loads assets/cal/shia_occ.tsv with a source per entry. */

/** Day-by-day Muharram & Safar counter (روزشمار محرم و صفر) with the customary daily commemorations of Iranian mourning gatherings. */
object MuharramPage : FPage() {
    private val MUH = listOf("حضرت مسلم بن عقیل (ع) · ورود کاروان به منزل ثعلبیه", "ورود کاروان امام حسین (ع) به کربلا", "حضرت رقیه (س) · ورود عمر سعد",
        "حضرت حر بن یزید ریاحی", "حضرت عبدالله بن حسن (ع) · طفلان حضرت زینب (س)", "حضرت قاسم بن الحسن (ع)", "حضرت علی‌اصغر (ع) · بستن آب",
        "حضرت علی‌اکبر (ع)", "تاسوعا · حضرت ابوالفضل العباس (ع)", "عاشورا · شهادت امام حسین (ع) و یاران", "شام غریبان · اسارت اهل‌بیت (ع)",
        "حرکت کاروان اسرا به کوفه · امام سجاد (ع)", "دفن شهدای کربلا به دست بنی‌اسد")
    private val SAFAR = mapOf(1 to "ورود اسرای کربلا به شام", 5 to "شهادت حضرت رقیه (س) به روایتی", 7 to "شهادت امام حسن مجتبی (ع) به روایتی",
        10 to "حرکت اسرا از شام به سوی مدینه/کربلا (به روایتی)", 20 to "اربعین حسینی", 28 to "رحلت پیامبر اکرم (ص) و شهادت امام حسن مجتبی (ع)")
    private var month = 1
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>(); val today = FT.todayJdn(); val h = HijriCache.of(today)
        var y = h.year; if (h.month > 2) y += 1
        val mStart = Hijri.monthStart(y, month, HijriMode.IRAN); val len = try { Hijri.monthLength(y, month, HijriMode.IRAN) } catch (_: Exception) { 30 }
        val ashura = Hijri.monthStart(y, 1, HijriMode.IRAN) + 9; val arbaeen = Hijri.monthStart(y, 2, HijriMode.IRAN) + 19
        out += FW.hero("روزشمار محرم و صفر", "${Fa.hMonths[month - 1]} ${Fa.d(y)} · عاشورا: ${FT.jLong(ashura)}", "moon", 0xFFFF5C6E.toInt())
        out += FW.tiles(listOf(Triple("تا عاشورا", dd(ashura - today), 0xFFFF5C6E.toInt()), Triple("تا اربعین", dd(arbaeen - today), Theme.accent),
            Triple("امروز", "${Fa.d(h.day)} ${Fa.hMonths[h.month - 1]}", Theme.accent2)))
        out += SelChips(listOf("محرم", "صفر"), month - 1) { month = it + 1; refresh() }
        val rows = ArrayList<RowList.Row4>()
        for (d in 1..len) {
            val j = mStart + d - 1
            val t = if (month == 1) MUH.getOrNull(d - 1) ?: "ایام سوگواری محرم" else if (d == len) "شهادت امام رضا (ع)" else SAFAR[d] ?: if (d > 20) "دهه‌ی آخر صفر" else "ایام سوگواری صفر"
            val sp = (month == 1 && d in 9..10) || (month == 2 && (d == 20 || d == 28 || d == len))
            rows += RowList.Row4("${Fa.d(d)} ${Fa.hMonths[month - 1]} · $t", "${FT.jLong(j)} · ${FT.gLong(j)} · شب ${Fa.d(d)}م: عصر ${FT.jNoYear(j - 1)}",
                if (j == today) "امروز" else if (j > today) "${Fa.d(j - today)} روز" else "گذشته", if (sp) 0xFFFF5C6E.toInt() else Theme.accent, if (j == today) Theme.accent else Theme.TEXT3, j == today || sp)
        }
        out += FW.card(RowList(rows, 64f))
        out += FW.attribution("نام‌گذاری روزهای دهه‌ی اول محرم بر پایه‌ی رسم رایج مجالس عزاداری در ایران است و در شهرها و هیئت‌ها اندکی تفاوت دارد. تاریخ‌ها بر پایه‌ی تقویم رسمی قمری ایران.")
        return out
    }
    private fun dd(n: Int) = if (n == 0) "امروز" else if (n > 0) "${Fa.d(n)} روز" else "گذشت"
}

/** Islamic calculators: age of religious maturity (سن تکلیف), dowry at today's value (مهریه), khums, zakat al-fitr, fasting kaffara. */
object IslamCalcPage : FPage() {
    private var tab = 0
    private var by = 1385; private var bm = 1; private var bd = 1; private var girl = false
    private var mahr = "1000000"; private var yAqd = 1380; private var yPay = 1405; private var rial = true
    private var khumsIn = "100000000"; private var fitrPrice = "250000"; private var fitrN = "1"; private var kaffPrice = "250000"
    /** Central Bank of Iran annual CPI (base 1395 = 100) for dowry — official table 1315–1401 (CBI letter 1402/01/22). */
    val CPI: Map<Int, Double> by lazy {
        val m = HashMap<Int, Double>()
        val raw = "1315:0.004,1316:0.004,1317:0.004,1318:0.004,1319:0.004,1320:0.008,1321:0.012,1322:0.028,1323:0.028,1324:0.024,1325:0.020,1326:0.024,1327:0.024,1328:0.028,1329:0.020,1330:0.024,1331:0.024,1332:0.028,1333:0.032,1334:0.032,1335:0.036,1336:0.036,1337:0.036,1338:0.044,1339:0.048,1340:0.048,1341:0.048,1342:0.048,1343:0.052,1344:0.052,1345:0.052,1346:0.052,1347:0.052,1348:0.052,1349:0.056,1350:0.056,1351:0.060,1352:0.069,1353:0.077,1354:0.085,1355:0.101,1356:0.125,1357:0.137,1358:0.153,1359:0.190,1360:0.234,1361:0.278,1362:0.319,1363:0.355,1364:0.379,1365:0.468,1366:0.597,1367:0.770,1368:0.903,1369:0.984,1370:1.189,1371:1.480,1372:1.814,1373:2.456,1374:3.665,1375:4.520,1376:5.298,1377:6.258,1378:7.516,1379:8.463,1380:9.427,1381:10.915,1382:12.624,1383:14.544,1384:16.048,1385:17.955,1386:21.265,1387:26.660,1388:29.527,1389:33.188,1390:40.321,1391:52.635,1392:70.916,1393:81.948,1394:91.714,1395:100.0,1396:109.650,1397:143.842,1398:203.150,1399:298.858,1400:437.042,1401:640.225"
        for (p in raw.split(',')) { val (a, b) = p.split(':'); m[a.toInt()] = b.toDouble() }
        // 1402–1404: estimated from CBI annual inflation (47.4%, 35.8%, 48.3%) — provisional until the official table is published
        m[1402] = 640.225 * 1.474; m[1403] = m[1402]!! * 1.358; m[1404] = m[1403]!! * 1.483
        m
    }
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.hero("محاسبات شرعی", "سن تکلیف، مهریه به نرخ روز، خمس، فطریه و کفاره", "abjad", 0xFF5CF29A.toInt())
        out += SelChips(listOf("سن تکلیف", "مهریه", "خمس", "فطریه", "کفاره‌ی روزه"), tab) { tab = it; refresh() }
        when (tab) {
            0 -> {
                out += FW.card(FW.field("تاریخ تولد (شمسی)", "${Fa.d(bd)} ${Fa.months[bm - 1]} ${Fa.d(by)}") { FPick.date(app, "تاریخ تولد", 0, by, bm, bd) { y, m, d -> by = y; bm = m; bd = d; refresh() } },
                    SelChips(listOf("پسر", "دختر"), if (girl) 1 else 0) { girl = it == 1; refresh() })
                val birth = Jalali.toJdn(by, bm, bd); val hb = HijriCache.of(birth)
                val years = if (girl) 9 else 15
                val target = try { Hijri.toJdn(hb.year + years, hb.month, hb.day.coerceAtMost(29), HijriMode.IRAN) } catch (_: Exception) { birth + (years * 354.367).toInt() }
                val left = target - FT.todayJdn()
                out += FW.card(FW.title("زمان تکلیف شرعی"), FW.kv(listOf(
                    "تولد به قمری" to FT.hLong(hb), "پایان ${Fa.d(years)} سال قمری" to "${FT.hLong(HijriCache.of(target))}",
                    "به شمسی" to FT.jLong(target), "به میلادی" to FT.gLong(target),
                    "وضعیت" to if (left <= 0) "مکلف شده (${Fa.d(-left)} روز پیش)" else "${Fa.d(left)} روز مانده")), FW.note("ملاک مشهور: دختران پایان ۹ سال قمری؛ پسران پایان ۱۵ سال قمری یا نشانه‌های دیگر بلوغ. برای حکم دقیق به رساله‌ی مرجع تقلید خود رجوع کنید."))
            }
            1 -> {
                out += FW.card(numField(app, "مبلغ مهریه در عقدنامه", mahr) { mahr = it; refresh() }, SelChips(listOf("ریال", "تومان"), if (rial) 0 else 1) { rial = it == 0; refresh() },
                    FW.stepper("سال عقد: ${Fa.d(yAqd)}", null, { if (yAqd > 1315) yAqd--; refresh() }, { if (yAqd < 1404) yAqd++; refresh() }),
                    FW.stepper("سال پرداخت: ${Fa.d(yPay)}", "شاخص سال قبل از پرداخت (${Fa.d(yPay - 1)}) مبناست", { if (yPay > yAqd + 1) yPay--; refresh() }, { if (yPay < 1405) yPay++; refresh() }))
                val a = FInput.parse(mahr) ?: 0.0; val i0 = CPI[yAqd]; val i1 = CPI[yPay - 1]
                if (i0 != null && i1 != null && i0 > 0) {
                    val v = a * i1 / i0; val unit = if (rial) "ریال" else "تومان"
                    out += FW.card(FW.title("مهریه به نرخ روز"), Custom(56f) { g, w, _ -> g.glowText(FT.group(v.roundToLong()) + " " + unit, w / 2, 26f, 22f, Theme.accent, C.a(Theme.accent, .5f), 10f, 0, 2) },
                        FW.kv(listOf("شاخص سال عقد (${Fa.d(yAqd)})" to FT.num(i0, 3), "شاخص سال ${Fa.d(yPay - 1)}" to FT.num(i1, 3), "ضریب" to FT.num(i1 / i0, 2) + " برابر")),
                        FW.note(if (yPay - 1 >= 1402 || yAqd >= 1402) "⚠️ شاخص سال‌های ۱۴۰۲ به بعد برآورد موقت از نرخ تورم سالانه‌ی بانک مرکزی است و ممکن است با جدول رسمی تفاوت داشته باشد." else "شاخص‌ها از جدول رسمی بانک مرکزی (پایه‌ی ۱۳۹۵=۱۰۰)."),
                        FW.note("فرمول: مهریه × شاخص سال قبل از پرداخت ÷ شاخص سال عقد (آیین‌نامه‌ی تبصره‌ی ماده‌ی ۱۰۸۲ قانون مدنی). مهریه‌ی سکه و طلا شاخص‌گذاری نمی‌شود. عدد قطعی را دادگاه تعیین می‌کند."))
                }
            }
            2 -> {
                out += FW.card(numField(app, "مازاد درآمد سالانه (پس از کسر مخارج سال)", khumsIn) { khumsIn = it; refresh() })
                val a = FInput.parse(khumsIn) ?: 0.0
                out += FW.card(FW.kv(listOf("خمس (یک‌پنجم)" to FT.group((a / 5).roundToLong()), "سهم امام (ع)" to FT.group((a / 10).roundToLong()), "سهم سادات" to FT.group((a / 10).roundToLong()))),
                    FW.note("خمس به مازاد درآمد سال خمسی تعلق می‌گیرد. جزئیات (سال خمسی، مؤونه، اموال خمس‌داده) طبق فتوای مرجع تقلید شماست."))
            }
            3 -> {
                out += FW.card(numField(app, "قیمت یک کیلو گندم/برنج/خوراک غالب (تومان)", fitrPrice) { fitrPrice = it; refresh() }, numField(app, "تعداد نان‌خورها", fitrN) { fitrN = it; refresh() })
                val p = FInput.parse(fitrPrice) ?: 0.0; val n = FInput.parse(fitrN) ?: 1.0
                out += FW.card(FW.kv(listOf("فطریه‌ی هر نفر (۳ کیلو)" to FT.group((p * 3).roundToLong()) + " تومان", "کل" to FT.group((p * 3 * n).roundToLong()) + " تومان")),
                    FW.note("مقدار فطریه هر نفر یک صاع (حدود ۳ کیلوگرم) از خوراک غالب است. مبلغ رسمی هر سال را دفتر مرجع تقلید اعلام می‌کند."))
            }
            else -> {
                out += FW.card(numField(app, "قیمت یک کیلو خوراک غالب (تومان)", kaffPrice) { kaffPrice = it; refresh() })
                val p = FInput.parse(kaffPrice) ?: 0.0
                out += FW.card(FW.kv(listOf("کفاره‌ی عمد هر روز (اطعام ۶۰ فقیر، هر نفر یک مد ≈ ۷۵۰ گرم)" to FT.group((p * .75 * 60).roundToLong()) + " تومان",
                    "فدیه‌ی هر روز (یک مد ≈ ۷۵۰ گرم)" to FT.group((p * .75).roundToLong()) + " تومان")),
                    FW.note("کفاره‌ی افطار عمدی: ۶۰ روز روزه یا اطعام ۶۰ فقیر (به‌تخییر طبق فتوا). فدیه برای بیمار و سالمند. برای حکم دقیق به رساله رجوع کنید."))
            }
        }
        return out
    }
}


/** Advanced prayer-bead counter (replaces the v2 page): custom dhikrs, Salawat of Imam Reza, per-dhikr totals, daily history, volume-key counting. */
object TasbihPro : FPage() {
    class Z(val key: String, val text: String, val target: Int, val trans: String = "", val long: Boolean = false)
    val SALAWAT_REZA = "اللَّهُمَّ صَلِّ عَلَى عَلِيِّ بْنِ مُوسَى الرِّضَا الْمُرْتَضَى الْإِمَامِ التَّقِيِّ النَّقِيِّ وَ حُجَّتِكَ عَلَى مَنْ فَوْقَ الْأَرْضِ وَ مَنْ تَحْتَ الثَّرَى الصِّدِّيقِ الشَّهِيدِ صَلَاةً كَثِيرَةً تَامَّةً زَاكِيَةً مُتَوَاصِلَةً مُتَوَاتِرَةً مُتَرَادِفَةً كَأَفْضَلِ مَا صَلَّيْتَ عَلَى أَحَدٍ مِنْ أَوْلِيَائِكَ"
    private val base = listOf(
        Z("zahra", "تسبیحات حضرت زهرا (س)", 100, "۳۴ الله اکبر · ۳۳ الحمدلله · ۳۳ سبحان‌الله"),
        Z("salawat", "اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ وَ آلِ مُحَمَّدٍ", 100, "صلوات"),
        Z("salawat-ajjil", "اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ وَ آلِ مُحَمَّدٍ وَ عَجِّلْ فَرَجَهُمْ", 14, "صلوات با تعجیل فرج"),
        Z("reza", "صلوات خاصه‌ی امام رضا (ع)", 14, "بارالها درود فرست بر علی بن موسی الرضا، پیشوای پسندیده، پرهیزکار و پاک، و حجت تو بر هر که روی زمین و زیر خاک است، آن راستگوی شهید؛ درودی بسیار، کامل، پاکیزه، پیوسته و پیاپی، همچون برترین درودی که بر یکی از اولیایت فرستادی.", true),
        Z("subhan", "سُبْحَانَ اللَّهِ", 33, "منزه است خدا"), Z("hamd", "الْحَمْدُ لِلَّهِ", 33, "ستایش از آن خداست"), Z("akbar", "اللَّهُ أَكْبَرُ", 34, "خدا بزرگ‌تر است"),
        Z("tahlil", "لَا إِلَٰهَ إِلَّا اللَّهُ", 100, "ذکر تهلیل"), Z("istighfar", "أَسْتَغْفِرُ اللَّهَ رَبِّي وَ أَتُوبُ إِلَيْهِ", 70, "استغفار"),
        Z("hawqala", "لَا حَوْلَ وَ لَا قُوَّةَ إِلَّا بِاللَّهِ", 100), Z("yunusiyeh", "لَا إِلَٰهَ إِلَّا أَنْتَ سُبْحَانَكَ إِنِّي كُنْتُ مِنَ الظَّالِمِينَ", 40, "ذکر یونسیه"),
        Z("baqiyat", "سُبْحَانَ اللَّهِ وَ الْحَمْدُ لِلَّهِ وَ لَا إِلَٰهَ إِلَّا اللَّهُ وَ اللَّهُ أَكْبَرُ", 100, "باقیات صالحات"),
        Z("ya-ali", "یا علی", 110), Z("ya-hussain", "یا حسین", 0, "شمارش آزاد"), Z("free", "شمارش آزاد", 0, "هر ذکری که دوست دارید"))
    private var app: NojumApp? = null
    private val kv get() = app?.s?.kv
    private fun all(): List<Z> = base + (kv?.str("tasbih.custom", "") ?: "").split('\n').filter { it.contains('|') }.mapIndexed { i, l -> val p = l.split('|'); Z("c$i", p[0], p.getOrNull(1)?.toIntOrNull() ?: 0, "ذکر شما") }
    private var sel: Int get() = kv?.int("tasbih2.sel", 0) ?: 0; set(v) { kv?.put("tasbih2.sel", v) }
    private fun cnt(z: Z) = kv?.int("tasbih2.c.${z.key}", 0) ?: 0
    private fun setCnt(z: Z, v: Int) { kv?.put("tasbih2.c.${z.key}", v) }
    private fun tot(z: Z) = kv?.int("tasbih2.t.${z.key}", 0) ?: 0
    private fun dayKey(j: Int) = "tasbih2.day.$j"
    private var style: Int get() = kv?.int("tasbih.style", 0) ?: 0; set(v) { kv?.put("tasbih.style", v) }
    private var vib: Boolean get() = kv?.bool("tasbih.vib", true) ?: true; set(v) { kv?.put("tasbih.vib", v) }
    private var autoNext: Boolean get() = kv?.bool("tasbih.auto", true) ?: true; set(v) { kv?.put("tasbih.auto", v) }
    var volumeKeys: Boolean get() = kv?.bool("tasbih.vol", true) ?: true; set(v) { kv?.put("tasbih.vol", v) }
    private var goal: Int get() = kv?.int("tasbih.goal", 1000) ?: 1000; set(v) { kv?.put("tasbih.goal", v) }
    /** Last draw time of the counter (volume keys count only while it is on screen). */
    @Volatile @JvmStatic var lastSeen = 0L
    private val pulse = Spring(0f, 300f, 18f); private val spinS = Spring(0f, 120f, 16f)
    private val BEAD = listOf(intArrayOf(0xFF2E7D32.toInt(), 0xFF8BE39A.toInt()), intArrayOf(0xFF6D4C41.toInt(), 0xFFD7B899.toInt()), intArrayOf(0xFF1565C0.toInt(), 0xFF90CAF9.toInt()),
        intArrayOf(0xFF8E24AA.toInt(), 0xFFE1BEE7.toInt()), intArrayOf(0xFFB8860B.toInt(), 0xFFFFE082.toInt()), intArrayOf(0xFF37474F.toInt(), 0xFFECEFF1.toInt()), intArrayOf(0xFFB71C1C.toInt(), 0xFFFF8A80.toInt()))
    private val BNAME = listOf("فیروزه", "تربت", "لاجورد", "یاقوت", "کهربا", "شاه‌مقصود", "عقیق")
    private fun zahraPhase(c: Int) = when { c < 34 -> "اللَّهُ أَكْبَرُ" to 34; c < 67 -> "الْحَمْدُ لِلَّهِ" to 33; else -> "سُبْحَانَ اللَّهِ" to 33 }

    /** Called by the Android shell for volume-up/down while the page is visible. Returns true if consumed. */
    @JvmStatic fun volumeActive(): Boolean = volumeKeys && System.currentTimeMillis() - lastSeen <= 1500
    @JvmStatic fun volumeTap(down: Boolean): Boolean {
        if (!volumeKeys || System.currentTimeMillis() - lastSeen > 1500) return false
        if (down) undo() else tap(); Ui.poke?.invoke(); return true
    }
    fun tap() {
        val l = all(); val z = l[sel.coerceIn(0, l.size - 1)]; val c = cnt(z) + 1; setCnt(z, c); kv?.put("tasbih2.t.${z.key}", tot(z) + 1)
        val j = FT.todayJdn(); kv?.put(dayKey(j), (kv?.int(dayKey(j), 0) ?: 0) + 1)
        pulse.snap(1f); pulse.target = 0f; spinS.target = spinS.target + 1f
        if (z.key == "zahra" && (c == 34 || c == 67)) { Ui.haptic(); Ui.haptic() }
        if (z.target > 0 && c >= z.target) { kv?.put("tasbih2.r.${z.key}", (kv?.int("tasbih2.r.${z.key}", 0) ?: 0) + 1); if (autoNext) setCnt(z, 0); Ui.haptic(); app?.toast("یک دور کامل شد · ${z.text.take(24)}") }
        if (vib) Ui.haptic(); Ui.frame(); refreshAsync()   // review 3-L13: «امروز / کل این ذکر / دورها» follow each tap
    }
    private fun undo() { val l = all(); val z = l[sel.coerceIn(0, l.size - 1)]; val c = cnt(z); if (c > 0) setCnt(z, c - 1); Ui.frame(); refreshAsync() }
    override fun onOpen(app: NojumApp) { this.app = app }
    override fun content(app: NojumApp): List<Node> {
        this.app = app
        val out = ArrayList<Node>(); val l = all(); if (sel >= l.size) sel = 0
        val z = l[sel]; val col = BEAD[style % BEAD.size]
        out += SelChips(l.map { it.text }, sel, col[1]) { sel = it; refresh() }
        if (z.key == "reza") out += FW.card(TashkeelLabel(SALAWAT_REZA, 21f, Theme.TEXT, col[1], 10, 2.0f), FW.note(z.trans), FW.attribution("متن از زیارات امام رضا (ع)، کامل‌الزیارات ابن قولویه؛ مفاتیح‌الجنان."))
        out += GlassCard(Custom(430f, onTap = { tap() }) { g, w, h ->
            lastSeen = System.currentTimeMillis()
            val count = cnt(z); val cx = w / 2; val cy = 205f; val R = 148f
            val p = pulse.step(); val spin = spinS.step()
            g.radial(cx, cy, R + 60f, intArrayOf(C.a(col[1], .22f + .2f * p), C.a(col[1], 0f)))
            val n = 33; val tgt = if (z.target > 0) z.target else 99
            g.strokeCircle(cx, cy, R, 2f, C.a(col[1], .25f)); g.strokeArc(cx, cy, R + 14f, -90f, 360f * (count.toFloat() / tgt).coerceAtMost(1f), 5f, col[1])
            for (i in 0 until n) {
                val a = Math.toRadians((i * 360.0 / n) - 90 + spin * (360.0 / n))
                val bx = cx + (R * cos(a)).toFloat(); val by = cy + (R * sin(a)).toFloat()
                val lit = i < (count % n) || (count > 0 && count % n == 0)
                if (Ui.lite) g.circle(bx, by, 10f, if (lit) col[1] else col[0]) else {
                    g.radial(bx - 3f, by - 3f, 13f, intArrayOf(if (lit) col[1] else C.mix(col[0], -1, .25f), col[0], C.a(col[0], .9f)), floatArrayOf(0f, .6f, 1f)); g.circle(bx - 4f, by - 4f, 3f, 0x88FFFFFF.toInt()) }
            }
            g.radial(cx, cy - R - 26f, 16f, intArrayOf(col[1], col[0])); g.line(cx, cy - R - 12f, cx, cy - R + 2f, 3f, col[0])
            val num = if (Fa.persian && count == 0) "۰" else Fa.d(count)
            g.glowText(num, cx, cy - 8f, (if (count == 0) 80f else 66f) + 10f * p, Theme.TEXT, C.a(col[1], .8f), 18f, 0, 2)
            g.text(if (z.target > 0) "از ${Fa.d(z.target)}" else "شمارش آزاد", cx, cy + 44f, 13f, Theme.TEXT2, 0, 0)
            val label = if (z.key == "zahra") zahraPhase(count).first else if (z.long) "صلوات خاصه" else z.text
            g.text(g.ellip(label, w - 20f, 20f, 2), cx, h - 44f, 20f, col[1], 0, 2)
            g.text("لمس کارت، یا دکمه‌ی صدا بالا (+۱) و پایین (−۱)", cx, h - 14f, 11f, Theme.TEXT3, 0, 0)
            if (p > 0.01f) Ui.frame()
        }, pad = 10f, glow = col[1])
        val j = FT.todayJdn(); val today = kv?.int(dayKey(j), 0) ?: 0
        out += FW.tiles(listOf(Triple("امروز", Fa.d(today), Theme.accent), Triple("کل این ذکر", Fa.d(tot(z)), Theme.accent2),
            Triple("دورها", Fa.d(kv?.int("tasbih2.r.${z.key}", 0) ?: 0), Theme.GREEN)))
        // weekly history bars
        out += GlassCard(Custom(120f) { g, w, h ->
            val vals = (6 downTo 0).map { kv?.int(dayKey(j - it), 0) ?: 0 }; val mx = (vals.maxOrNull() ?: 1).coerceAtLeast(1)
            val bw = (w - 20f) / 7f
            for ((i, v) in vals.withIndex()) { val x = w - 10f - (i + 1) * bw; val bh = (h - 44f) * v / mx
                g.rrect(x + 6f, h - 26f - bh, bw - 12f, bh.coerceAtLeast(2f), 6f, if (i == 6) col[1] else C.a(col[1], .45f))
                g.text(Fa.weekdays[CalMath.weekdaySat0(j - 6 + i)].take(3), x + bw / 2, h - 10f, 10f, Theme.TEXT3, 0, 0)
                if (v > 0) g.text(Fa.d(v), x + bw / 2, h - 34f - bh, 10f, Theme.TEXT2, 0, 1) }
            val pr = (today.toFloat() / goal).coerceIn(0f, 1f)
            g.text("هدف روزانه ${Fa.d(goal)} · ${Fa.d((pr * 100).toInt())}٪", w - 10f, 10f, 11f, Theme.TEXT2, 1, 1)
        }, pad = 12f)
        out += FW.pills(listOf("صفر کردن" to { setCnt(z, 0); refresh() }, "یکی کم" to { undo(); refresh() }, "ذکر جدید" to {
            FInput.edit(app, "متن ذکر (مثلاً: یا حسین|۱۰۰)", "", FInput.FA) { t -> if (t.isNotBlank()) {
                val parts = t.split('|'); val tg = parts.getOrNull(1)?.let { FInput.parse(it)?.toInt() } ?: 0
                val cur = kv?.str("tasbih.custom", "") ?: ""; kv?.put("tasbih.custom", (cur + "\n" + parts[0].trim() + "|" + tg).trim()) } }
        }, "حذف ذکرهای من" to { kv?.let { k -> for (key in k.keys()) if (Regex("tasbih2\\.[ctr]\\.c\\d+").matches(key)) k.put(key, null) }   // review 3-L13: a new custom dhikr no longer inherits old counts
            kv?.put("tasbih.custom", ""); sel = 0; refresh() }))
        out += FW.card(FW.title("جنس دانه‌ها"), SelChips(BNAME, style, col[1]) { style = it; refresh() },
            ListItem("لرزش با هر شمارش", null, "sensor", trailing = Switch(vib) { vib = it }),
            ListItem("شروع خودکار دور بعد", "پس از رسیدن به هدف، شمارنده صفر می‌شود", "star", trailing = Switch(autoNext) { autoNext = it }),
            ListItem("شمارش با دکمه‌ی صدا", "تا وقتی این صفحه باز است", "bell", trailing = Switch(volumeKeys) { volumeKeys = it }),
            FW.stepper("هدف روزانه: ${Fa.d(goal)}", null, { if (goal > 100) goal -= 100; refresh() }, { goal += 100; refresh() }))
        if (z.trans.isNotEmpty() && !z.long) out += FW.note(z.trans)
        return out
    }
}

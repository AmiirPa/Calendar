package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.astro.*
import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.core.Res
import ir.nojum.calendar.gfx.ui.*

/** Persian meanings of astronomical / astrological terms used across the app. */
object Glossary {
    val terms: List<Pair<String, String>> = listOf(
        "زایچه" to "نقشه‌ی آسمان در لحظه‌ی تولد؛ جای خورشید، ماه و سیارات در برج‌ها و خانه‌ها. به آن «طالع‌نامه» یا «هوروسکوپ» هم می‌گویند.",
        "طالع" to "برجی که در لحظه‌ی تولد در افق شرقی در حال طلوع است (Ascendant).", "غارب" to "نقطه‌ی مقابل طالع در افق غربی (Descendant).",
        "وسط‌السماء" to "بالاترین نقطه‌ی دایره‌ی البروج در نصف‌النهار (MC)؛ سرآغاز خانه‌ی دهم.", "وتد" to "چهار خانه‌ی اصلی زایچه: اول، چهارم، هفتم و دهم.",
        "خانه (بیت)" to "زایچه به دوازده بخش تقسیم می‌شود که هر کدام نماد یکی از جنبه‌های زندگی است (جان، مال، خویشان، خانه، فرزند، …).",
        "برج" to "یک‌دوازدهم دایره‌ی البروج (۳۰ درجه): حمل، ثور، جوزا، سرطان، اسد، سنبله، میزان، عقرب، قوس، جدی، دلو، حوت.",
        "دایره‌ی البروج" to "مسیر ظاهری سالانه‌ی خورشید در آسمان (Ecliptic).", "صورت فلکی" to "گروهی از ستارگان با مرز رسمی؛ ۸۸ صورت فلکی رسمی وجود دارد.",
        "قمر در عقرب" to "هنگامی که ماه از برج عقرب می‌گذرد (حدود دو روز و نیم در هر ماه)؛ در احکام سنتی برای کارهای مهم نامبارک شمرده می‌شود.",
        "سعد" to "مبارک و خوش‌یمن در احکام نجوم سنتی. سعد اکبر: مشتری؛ سعد اصغر: زهره.", "نحس" to "نامبارک در احکام سنتی. نحس اکبر: زحل؛ نحس اصغر: مریخ.",
        "ممتزج" to "آمیخته از سعد و نحس (عطارد) یا بسته به همنشینی.", "ساعات کواکب (ساعات سیاره‌ای)" to "تقسیم روز و شب هر کدام به ۱۲ بخش نابرابر که به ترتیب کلدانی به هفت سیاره نسبت داده می‌شوند.",
        "محاق" to "دو سه روز پایانی ماه قمری که ماه دیده نمی‌شود.", "تحت‌الشعاع" to "نزدیکی سیاره یا ماه به خورشید به‌گونه‌ای که در پرتو آن پنهان شود.",
        "رجعت" to "حرکت ظاهری رو به عقب سیاره در آسمان (Retrograde) به دلیل حرکت نسبی زمین.", "مقارنه" to "هم‌جهت شدن دو جرم در آسمان (Conjunction).",
        "مقابله" to "قرار گرفتن دو جرم در دو سوی آسمان با فاصله‌ی ۱۸۰ درجه (Opposition).", "تثلیث" to "زاویه‌ی ۱۲۰ درجه بین دو سیاره؛ نظر سعد.", "تربیع" to "زاویه‌ی ۹۰ درجه؛ نظر نحس.", "تسدیس" to "زاویه‌ی ۶۰ درجه؛ نظر سعد ملایم.",
        "اعتدال" to "لحظه‌ای که خورشید از استوای سماوی می‌گذرد و شب و روز تقریباً برابرند (آغاز بهار و پاییز).", "انقلاب" to "لحظه‌ی بیشترین یا کمترین ارتفاع نیمروزی خورشید (آغاز تابستان و زمستان).",
        "کسوف" to "خورشیدگرفتگی؛ ماه میان زمین و خورشید قرار می‌گیرد.", "خسوف" to "ماه‌گرفتگی؛ ماه در سایه‌ی زمین قرار می‌گیرد.", "هلال" to "نخستین ماه باریک پس از ماه نو که آغاز ماه قمری با دیدن آن است.",
        "بدر" to "ماه کامل (چهاردهم ماه قمری).", "رأس و ذنب (جوزهر)" to "دو نقطه‌ی برخورد مدار ماه با دایره‌ی البروج؛ گرفتگی‌ها نزدیک این نقاط رخ می‌دهند.",
        "واحد نجومی" to "میانگین فاصله‌ی زمین تا خورشید: ۱۴۹٬۵۹۷٬۸۷۰٫۷ کیلومتر.", "سال نوری" to "مسافتی که نور در یک سال می‌پیماید: حدود ۹٫۴۶ تریلیون کیلومتر.",
        "قدر (درخشندگی)" to "معیار روشنایی ستاره؛ عدد کمتر یعنی روشن‌تر. ستاره‌های قدر ۶ مرز دید چشم غیرمسلح‌اند.", "سمت (آزیموت)" to "زاویه‌ی افقی از شمال به‌سوی شرق.",
        "ارتفاع" to "زاویه‌ی جرم آسمانی از افق.", "زمان نجومی (Sidereal)" to "زمان بر پایه‌ی چرخش زمین نسبت به ستارگان؛ هر روز نجومی حدود ۴ دقیقه کوتاه‌تر از روز خورشیدی است.",
        "اسطرلاب" to "ابزار کهن رصد و محاسبه که با تصویر گنجنگاری آسمان روی صفحه کار می‌کند.", "مقنطره" to "دایره‌های هم‌ارتفاع روی صفیحه‌ی اسطرلاب.", "عنکبوت" to "صفحه‌ی گردان اسطرلاب با شاخک ستارگان.",
        "افق" to "دایره‌ای که آسمان را به نیمه‌ی پیدا و ناپیدا تقسیم می‌کند.", "سمت‌الرأس" to "نقطه‌ی درست بالای سر ناظر (Zenith).", "نظیر سمت‌الرأس" to "نقطه‌ی درست زیر پای ناظر (Nadir).",
        "اختیارات" to "گزینش زمان مناسب برای کارها بر پایه‌ی احکام سنتی نجوم.", "مزاج" to "در طب سنتی، کیفیت غالب بدن: گرم و تر (دموی)، گرم و خشک (صفراوی)، سرد و تر (بلغمی)، سرد و خشک (سوداوی).",
        "ابجد" to "نظام نسبت دادن عدد به حروف الفبا (الف=۱، ب=۲، …، غ=۱۰۰۰).", "تقویم جلالی" to "تقویم خورشیدی که به دستور ملکشاه سلجوقی و با همکاری خیام اصلاح شد (۴۵۸ ه‌.ش).",
        "سال کبیسه" to "سالی که یک روز بیشتر دارد تا تقویم با گردش خورشید هماهنگ بماند.", "تحویل سال" to "لحظه‌ی اعتدال بهاری که سال نو خورشیدی آغاز می‌شود.",
        "شهاب" to "ذره‌ی فضایی که در جو زمین می‌سوزد؛ بارش شهابی وقتی رخ می‌دهد که زمین از دنباله‌ی یک دنباله‌دار بگذرد.", "سیاره‌ی درونی" to "عطارد و زهره که مدارشان درون مدار زمین است.",
        "حضیض و اوج" to "نزدیک‌ترین و دورترین نقطه‌ی مدار (برای ماه: Perigee و Apogee).", "ابرماه" to "ماه کامل نزدیک حضیض که کمی بزرگ‌تر و روشن‌تر دیده می‌شود.")
}

object GlossaryPage : FPage() {
    private var q = ""
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        // v12: plain-language switch + every traditional term the app uses, with its plain wording
        out += FW.card(ListItem("اصطلاحات به فارسی ساده", "مثلاً «حوت» ← «برج ماهی»، «احدب» ← «ماه برآمده». اصطلاح اصلی در همین واژه‌نامه می‌ماند.", "abjad",
            trailing = Switch(app.s.kv.bool("ui.plainTerms", true)) { app.s.kv.put("ui.plainTerms", it); ir.nojum.calendar.gfx.data.Terms.on = it; app.host.refreshNotification(); app.restyle() }))
        out += FField("جست‌وجوی واژه", q, FInput.FA, "eye", app) { q = it; refresh() }
        val tl = ir.nojum.calendar.gfx.data.Terms.ALL.filter { !it.term.startsWith("برج ") }.filter { q.isBlank() || it.term.contains(q) || it.plain.contains(q) }
        if (tl.isNotEmpty()) out += FW.card(FW.title("اصطلاح ← فارسی ساده", "${Fa.d(tl.size)} اصطلاح"), Column(tl.map { t ->
            Column(mutableListOf<Node>(Label("${t.term}  ←  ${t.plain}", 14.5f, Theme.TEXT, 2, 1, 1.5f)).also { if (t.why.isNotEmpty()) it += Label(t.why, 12f, Theme.TEXT3, 0, 1, 1.5f) }, gap = 2f) as Node }.toMutableList(), gap = 10f))
        val l = Glossary.terms.filter { q.isBlank() || it.first.contains(q) || it.second.contains(q) }
        for ((t, d) in l) out += FW.card(Label(t, 16f, Theme.accent, 2), Label(d, 13.5f, Theme.TEXT2), gap = 6f)
        return out
    }
}

object StarsPage : FPage() {
    private var tab = 0; private var q = ""
    class Con(val abbr: String, val latin: String, val fa: String, val desc: String, val ar: String)
    val cons: List<Con> by lazy { Res.text("astro/constellations.tsv").lines().drop(1).filter { it.isNotBlank() }.map { val p = it.split('\t') + listOf("", "", "", ""); Con(p[0], p[1], p[2], p[3], p[4]) } }
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += SelChips(listOf("ستارگان نامدار", "۸۸ صورت فلکی", "اکنون در آسمان", "ستاره‌شناسی ایرانی"), tab) { tab = it; refresh() }
        val c = PlaceStore.current; val obs = Observer(c.lat, c.lon, c.elev); val now = Feat.now
        when (tab) {
            0 -> {
                out += FField("جست‌وجو (مثلاً شعرای یمانی یا Vega)", q, FInput.FA, "eye", app) { q = it; refresh() }
                val st = StarCatalog.brighterThan(3.5).filter { it.nameFa.isNotEmpty() || it.name.isNotEmpty() }.filter { q.isBlank() || it.nameFa.contains(q) || it.name.contains(q, true) }.take(150)
                out += FW.card(RowList(st.map { s ->
                    val hz = try { StarCatalog.horizontal(s, now, obs) } catch (_: Throwable) { null }
                    val con = try { Constellations.find(s.raDeg, s.decDeg).let { k -> cons.firstOrNull { it.abbr.equals(k.abbr, true) }?.fa ?: k.abbr } } catch (_: Throwable) { "" }
                    RowList.Row4(s.nameFa.ifEmpty { s.name }, "${s.name}${if (s.nameAr.isNotEmpty()) " · " + s.nameAr else ""} · ${s.designation} · صورت فلکی $con", "قدر ${FT.num(s.mag, 1)}${if (hz != null && hz.altitudeDeg > 0) " · ↑" else ""}", s.rgb or 0xFF000000.toInt(), if (hz != null && hz.altitudeDeg > 0) Theme.GREEN else Theme.TEXT3)
                }, 62f))
            }
            1 -> {
                out += FField("جست‌وجوی صورت فلکی (دب اکبر، Orion…)", q, FInput.FA, "eye", app) { q = it; refresh() }
                val l = cons.filter { q.isBlank() || it.fa.contains(q) || it.latin.contains(q, true) || it.desc.contains(q) || it.ar.contains(q) }
                out += FW.card(RowList(l.map { RowList.Row4("${it.fa}${if (it.desc.isNotEmpty()) " (${it.desc})" else ""}", "${it.latin} · ${it.ar} · ${it.abbr}", null, Theme.accent2) }, 58f))
            }
            2 -> {
                val up = StarCatalog.brighterThan(2.0).filter { it.nameFa.isNotEmpty() }.mapNotNull { s -> try { val h = StarCatalog.horizontal(s, now, obs); if (h.altitudeDeg > 5) s to h else null } catch (_: Throwable) { null } }.sortedByDescending { it.second.altitudeDeg }
                out += FW.note("ستارگان روشنِ بالای افق ${c.name} در همین لحظه (روز هم محاسبه می‌شود ولی دیده نمی‌شوند).", 1)
                out += FW.card(RowList(up.map { (s, h) -> RowList.Row4(s.nameFa, "${s.name} · سمت ${FT.num(h.azimuthDeg, 0)}° ${Geo.dir(h.azimuthDeg)}", "ارتفاع ${FT.num(h.altitudeDeg, 0)}°", s.rgb or 0xFF000000.toInt()) }, 56f))
                out += FW.pills(listOf("آسمان سه‌بعدی" to { app.host.openScene("sky") }))
            }
            else -> out += FW.textCard("ستاره‌شناسی در ایران", listOf(
                "چهار ستاره‌ی شاهی ایران باستان نگهبانان چهار سوی آسمان بودند: تشتر (دبران، نگهبان شرق)، ونند (قلب‌الاسد، نگهبان جنوب)، سدویس (قلب‌العقرب، نگهبان غرب) و هفتورنگ یا هَستورنگ (فم‌الحوت، نگهبان شمال).",
                "«تیشتر» در اوستا ایزد باران است و در سنت بعدی با شعرای یمانی (شباهنگ)، روشن‌ترین ستاره‌ی آسمان، یکی دانسته شده است. جشن تیرگان با این ستاره پیوند دارد.",
                "«هفت‌اورنگ» نام فارسی دب اکبر است و «هفت‌اورنگ کهین» دب اصغر. ستاره‌ی قطبی را «جُدی» می‌گفتند و راهنمای قبله‌یابی و سفر بود.",
                "عبدالرحمن صوفی رازی در «صورالکواکب» (حدود ۳۵۳ ه‌.ق) نخستین گزارش مکتوب از کهکشان آندرومدا را با نام «لطخه‌ی سحابی» آورد؛ بسیاری از نام‌های ستارگان در زبان‌های اروپایی از عربیِ این کتاب گرفته شده‌اند.",
                "رصدخانه‌ی مراغه به همت خواجه نصیرالدین طوسی (۶۵۷ ه‌.ق) و «زیج ایلخانی»، و زیج سمرقند الغ‌بیگ با همکاری غیاث‌الدین جمشید کاشانی، از دستاوردهای بزرگ نجوم ایرانی‌اند.",
                "ابوریحان بیرونی در «التفهیم لاوائل صناعة التنجیم» اصطلاحات نجوم را به فارسی شرح داد و خیام در اصلاح تقویم جلالی سال خورشیدی را با دقت شگفت‌انگیزی سنجید."), badge = false)
        }
        return out
    }
}

object SolarEclipsePage : FPage() {
    private var from = 2000; private var kind = 0
    private val res = Async<ArrayList<RowList.Row4>>()
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += SelChips(listOf("خورشیدگرفتگی", "ماه‌گرفتگی"), kind) { kind = it; refresh() }
        out += FW.stepper("${Fa.d(from)} تا ${Fa.d(from + 24)} میلادی", "هر صفحه ۲۵ سال · از ۱۹۰۰ تا ۲۱۰۰", { if (from > 1900) from -= 25; refresh() }, { if (from < 2075) from += 25; refresh() })
        // #100: 25 years of eclipses + local circumstances are computed on a worker (was ~1–3 s on the UI thread on every open/step)
        val c = PlaceStore.current; val k0 = kind; val f0 = from
        res.load("$k0,$f0,${c.lat},${c.lon}", root = { root }) { val obs = Observer(c.lat, c.lon, c.elev); val now = Feat.now; val kind = k0; val from = f0
            val rows = ArrayList<RowList.Row4>()
            for (y in from until from + 25) try {
                if (kind == 0) for (e in Eclipses.solarEclipses(y)) {
                    val loc = try { Eclipses.solarLocal(e, obs) } catch (_: Throwable) { null }
                    val vis = loc != null && loc.visible
                    rows += RowList.Row4("${e.type.fa} · ${FT.jLong(FT.jdnOf(e.maxMs))}", "${FT.gLong(FT.jdnOf(e.maxMs))} · قدر ${FT.num(e.magnitude, 3)}" + if (vis) " · از ${c.name} دیده می‌شود" else "",
                        if (e.maxMs > now) "آینده" else "گذشته", if (vis) Theme.GREEN else 0xFFFFB84A.toInt(), if (e.maxMs > now) Theme.accent else Theme.TEXT3)
                } else for (e in Eclipses.lunarEclipses(y)) {
                    val loc = try { Eclipses.lunarLocal(e, obs) } catch (_: Throwable) { null }
                    val vis = loc != null && loc.visible
                    rows += RowList.Row4("${e.type.fa} · ${FT.jLong(FT.jdnOf(e.maxMs))}", FT.gLong(FT.jdnOf(e.maxMs)) + if (vis) " · از ${c.name} دیده می‌شود" else "",
                        if (e.maxMs > now) "آینده" else "گذشته", if (vis) Theme.GREEN else 0xFFB0BEC5.toInt(), if (e.maxMs > now) Theme.accent else Theme.TEXT3)
                }
            } catch (_: Throwable) {}

            rows }
        val rows = res.data
        if (rows == null || res.loading) { out += FW.loading("محاسبه‌ی گرفتگی‌ها…", 60f); return out }
        out += FW.card(FW.title("${Fa.d(rows.size)} گرفتگی"), RowList(rows, 60f))
        out += FW.attribution("محاسبه بر پایه‌ی الگوریتم‌های Meeus؛ دیده‌شدن از مکان شما با ارتفاع خورشید/ماه هنگام اوج سنجیده شده است.")
        return out
    }
}

/** Ancient and alternative Iranian calendars derived from the Jalali (Solar Hijri) date. */
object AncientCal {
    val ZMONTH = listOf("فروردین", "اردیبهشت", "خرداد", "تیر", "امرداد", "شهریور", "مهر", "آبان", "آذر", "دی", "بهمن", "سپندارمذ")
    val ZDAY = listOf("اورمزد", "بهمن", "اردیبهشت", "شهریور", "سپندارمذ", "خرداد", "امرداد", "دی‌به‌آذر", "آذر", "آبان", "خور", "ماه", "تیر", "گوش", "دی‌به‌مهر",
        "مهر", "سروش", "رشن", "فروردین", "ورهرام", "رام", "باد", "دی‌به‌دین", "دین", "ارد", "اشتاد", "آسمان", "زامیاد", "مانتره‌سپند", "انارام")
    val GATHA = listOf("اهنود", "اشتود", "سپنتمد", "وهوخشتر", "وهیشتواشت", "اورداد (کبیسه)")
    val JASHN = mapOf(1 to (19 to "فروردینگان"), 2 to (3 to "اردیبهشتگان"), 3 to (6 to "خوردادگان"), 4 to (13 to "تیرگان"), 5 to (7 to "امردادگان"), 6 to (4 to "شهریورگان"),
        7 to (16 to "مهرگان"), 8 to (10 to "آبانگان"), 9 to (9 to "آذرگان"), 10 to (1 to "دیگان (خرم‌روز)"), 11 to (2 to "بهمنگان"), 12 to (5 to "سپندارمذگان (روز زن)"))
    /** Zoroastrian Fasli (Bastani): 12 × 30 days + 5/6 Gatha days, new year at Nowruz. Returns (year, month 1..12 or 0 for Gatha, day). */
    fun fasli(jdn: Int): Triple<Int, Int, Int> {
        val j = Jalali.fromJdn(jdn); val doy = jdn - Jalali.nowruzJdn(j.year) + 1
        val y = j.year + 2359
        return if (doy <= 360) Triple(y, (doy - 1) / 30 + 1, (doy - 1) % 30 + 1) else Triple(y, 0, doy - 360)
    }
}

object AncientCalPage : FPage() {
    private var off = 0
    override fun content(app: NojumApp): List<Node> {
        val jdn = FT.todayJdn() + off; val j = Jalali.fromJdn(jdn); val g = ir.nojum.calendar.cal.CalMath.jdnToGregorian(jdn)
        val out = ArrayList<Node>()
        out += FW.stepper(FT.jLong(jdn), FT.gLong(jdn), { off--; refresh() }, { off++; refresh() })
        val (zy, zm, zd) = AncientCal.fasli(jdn)
        val zText = if (zm == 0) "گاه ${AncientCal.GATHA[(zd - 1).coerceIn(0, 5)]} (پنجه) · سال ${Fa.d(zy)} زرتشتی" else "روز ${AncientCal.ZDAY[zd - 1]} از ماه ${AncientCal.ZMONTH[zm - 1]} · سال ${Fa.d(zy)} زرتشتی"
        val jashn = if (zm != 0 && AncientCal.ZDAY[zd - 1] == AncientCal.ZMONTH[zm - 1].let { if (it == "خرداد") "خرداد" else it }) "جشن ${AncientCal.ZMONTH[zm - 1]}گان (برابری نام روز و ماه)" else null
        out += FW.card(FW.title("گاه‌شماری زرتشتی (فصلی/بهیزکی)"), Label(zText, 16f, Theme.TEXT, 2), Label(jashn ?: "روزها نام ایزدان را دارند؛ پنج روز پایان سال «پنجه» یا «گاه‌ها»ست.", 12.5f, if (jashn != null) Theme.GREEN else Theme.TEXT3))
        val ag = g[0]
        out += FW.card(FW.title("تقویم‌های کهن و گاه‌شماری‌ها"), FW.kv(listOf(
            "هجری خورشیدی" to "${Fa.d(j.year)}",
            "دین زرتشتی (ZRE)" to "${Fa.d(j.year + 2359)}",
            "شاهنشاهی (ایرانی)" to "${Fa.d(j.year + 1180)}",
            "ملکی جلالی (از ۴۵۸ ه‌.ش)" to "${Fa.d(j.year - 457)}",
            "یزدگردی (تقریبی)" to "${Fa.d(ag - 631)}",
            "کردی (ماد)" to "${Fa.d(ag + 700 + if (j.month < 1 || jdn < Jalali.nowruzJdn(j.year)) 0 else 0)}",
            "ایلامی/عیلامی (تخمینی)" to "${Fa.d(j.year + 3821)}",
            "تقویم عبری" to "در «تقویم‌های جهان»",
            "رومی (از بنای رم، AUC)" to "${Fa.d(ag + 753)}",
            "اسکندرانی (سلوکی)" to "${Fa.d(ag + 311)}")))
        val zl = ArrayList<RowList.Row4>()
        for ((m, p) in AncientCal.JASHN.toSortedMap()) { val jj = Jalali.toJdn(if (Jalali.toJdn(j.year, m, p.first) < FT.todayJdn()) j.year + 1 else j.year, m, p.first); zl += RowList.Row4(p.second, "${Fa.d(p.first)} ${Fa.months[m - 1]} · ${FT.jLong(jj)}", "${Fa.d(jj - FT.todayJdn())} روز", 0xFFFFB84A.toInt()) }
        zl += RowList.Row4("نوروز", "۱ فروردین", null, Theme.GREEN); zl += RowList.Row4("سده", "۱۰ بهمن", null, Theme.RED); zl += RowList.Row4("چهارشنبه‌سوری", "شب آخرین چهارشنبه‌ی سال", null, Theme.RED); zl += RowList.Row4("شب یلدا (چله)", "۳۰ آذر", null, 0xFF7C9CFF.toInt())
        out += FW.card(FW.title("جشن‌های ماهانه‌ی ایران باستان"), RowList(zl, 56f))
        out += FW.attribution("مبدأهای تقویم‌های تاریخی و تبدیل‌ها قراردادی‌اند و در منابع گوناگون یکی دو سال اختلاف دارند.")
        return out
    }
}

/** Traditional temperament (mizaj) questionnaire — Iranian traditional medicine; not medical advice. */
object MizajPage : FPage() {
    private val Q = listOf(
        Triple("دمای بدن و دست‌ها معمولاً", "گرم است", "سرد است"), Triple("تحمل هوا", "گرما را سخت تحمل می‌کنم", "سرما را سخت تحمل می‌کنم"),
        Triple("رنگ چهره", "سرخ یا گندمی و روشن", "رنگ‌پریده یا تیره"), Triple("سرعت گفتار و حرکت", "تند و پرانرژی", "آرام و آهسته"),
        Triple("خواب", "کم و سبک", "زیاد و سنگین"), Triple("تشنگی", "زیاد تشنه می‌شوم", "کم تشنه می‌شوم"),
        Triple("پوست", "نرم و مرطوب", "خشک و زبر"), Triple("بدن", "توپُر و گوشتالو", "لاغر و استخوانی"),
        Triple("مو", "پرپشت و زود رشد", "کم‌پشت یا کند رشد"), Triple("خلق‌وخو", "زود عصبانی، زود آرام", "صبور، ولی کینه‌ی ماندگار"),
        Triple("اشتها", "زیاد و تند", "کم یا متوسط"), Triple("حافظه", "زود یاد می‌گیرم، زود فراموش می‌کنم", "دیر یاد می‌گیرم، دیر فراموش می‌کنم"))
    /** first 6 questions → hot/cold axis; rest → wet/dry axis (q7 skin, q8 body, q9 hair, q11 appetite, q12 memory). */
    private val ans = IntArray(Q.size) { -1 }
    override fun content(app: NojumApp): List<Node> {
        val out = ArrayList<Node>()
        out += FW.tradNote("برگرفته از طب سنتی ایرانی؛ جایگزین تشخیص پزشک نیست.")
        for ((i, q) in Q.withIndex()) out += FW.card(Label("${Fa.d(i + 1)}. ${q.first}", 14f, Theme.TEXT, 1), SelChips(listOf(q.second, q.third, "میانه"), if (ans[i] < 0) -1 else ans[i]) { ans[i] = it; refresh() }, gap = 6f)
        if (ans.all { it >= 0 }) {
            fun score(idx: List<Int>) = idx.sumOf { when (ans[it]) { 0 -> 1; 1 -> -1; else -> 0 }.toInt() }
            val hot = score(listOf(0, 1, 2, 3, 5, 9, 10)); val wet = score(listOf(4, 6, 7, 8, 11))
            val name = when { hot >= 0 && wet >= 0 -> "دموی (گرم و تر)"; hot >= 0 -> "صفراوی (گرم و خشک)"; wet >= 0 -> "بلغمی (سرد و تر)"; else -> "سوداوی (سرد و خشک)" }
            val tip = when { hot >= 0 && wet >= 0 -> "معتدل غذا بخورید، از زیاده‌روی در شیرینی و گوشت قرمز بپرهیزید؛ کاسنی، سکنجبین و ورزش منظم سازگارند."
                hot >= 0 -> "غذاهای سرد و تر مانند خیار، کدو، ماست و آب‌میوه‌های خنک سازگارند؛ از تند و شور و قهوه‌ی زیاد بپرهیزید."
                wet >= 0 -> "غذاهای گرم و خشک مانند زنجبیل، عسل، دارچین و گوشت پرنده سازگارند؛ از لبنیات زیاد و غذای سرد بپرهیزید."
                else -> "غذاهای گرم و تر مانند خرما، انجیر، گردو و روغن زیتون سازگارند؛ از بادمجان، عدس و غذای کهنه بپرهیزید؛ شادی و خواب کافی مهم است." }
            out += FW.textCard("مزاج شما: $name", listOf("محور گرمی: ${Fa.d(hot)} · محور تری: ${Fa.d(wet)}", tip))
        } else out += FW.note("به همه‌ی پرسش‌ها پاسخ دهید تا مزاج غالب نمایش داده شود.", 1)
        out += FW.pills(listOf("شروع دوباره" to { java.util.Arrays.fill(ans, -1); refresh() }))
        return out
    }
}

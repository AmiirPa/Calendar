package ir.nojum.calendar.conv.test

import ir.nojum.calendar.conv.*
import java.math.BigDecimal
import java.time.LocalDateTime

var pass = 0; var fail = 0
fun ok(name: String, cond: Boolean, detail: String = "") { if (cond) pass++ else { fail++; println("FAIL $name $detail") } }
fun near(name: String, got: Double, exp: Double, relTol: Double = 1e-9) {
    val err = if (exp == 0.0) Math.abs(got) else Math.abs(got - exp) / Math.abs(exp)
    ok(name, err <= relTol, "got=$got exp=$exp rel=$err")
}
fun eq(name: String, got: Any?, exp: Any?) = ok(name, got == exp, "got=<$got> exp=<$exp>")
fun c(cat: String, v: Double, f: String, t: String) = UnitCatalog.convert(cat, v, f, t)

fun main() {
    // ---------- catalogue integrity
    val cats = UnitCatalog.categories
    ok("catalog loaded", cats.size >= 40, "${cats.size}")
    for (cat in cats) {
        ok("unique ids ${cat.id}", cat.units.map { it.id }.toSet().size == cat.units.size)
        for (u in cat.units) {
            ok("fa name ${u.id}", u.fa.isNotBlank() && !u.fa.contains('ي') && !u.fa.contains('ك'))
            // round trip every unit through base with a few values
            for (x in doubleArrayOf(1.0, 37.5, 1234.5)) {
                val back = u.fromBase(u.toBase(x)); near("roundtrip ${cat.id}.${u.id} $x", back, x, 1e-9)
            }
        }
    }
    // ---------- exact definitional conversions (NIST SP 811 / BIPM SI brochure)
    near("in->cm", c("length", 1.0, "in", "cm"), 2.54)
    near("mi->km", c("length", 1.0, "mi", "km"), 1.609344)
    near("nmi->m", c("length", 1.0, "nmi", "m"), 1852.0)
    near("ly->km", c("length", 1.0, "ly", "km"), 9.4607304725808e12)
    near("pc->ly", c("length", 1.0, "pc", "ly"), 3.261563777, 1e-9)
    near("au->km", c("length", 1.0, "au", "km"), 149597870.7)
    near("acre->m2", c("area", 1.0, "acre", "m2"), 4046.8564224)
    near("ha->acre", c("area", 1.0, "ha", "acre"), 2.4710538146716534)
    near("gal->L", c("volume", 1.0, "gal_us", "l"), 3.785411784)
    near("impgal->L", c("volume", 1.0, "gal_uk", "l"), 4.54609)
    near("bbl->L", c("volume", 1.0, "bbl", "l"), 158.987294928)
    near("lb->kg", c("mass", 1.0, "lb", "kg"), 0.45359237)
    near("ozt->g", c("mass", 1.0, "ozt", "g"), 31.1034768)
    near("st->lb", c("mass", 1.0, "st", "lb"), 14.0)
    near("100C->F", c("temperature", 100.0, "c", "f"), 212.0)
    near("-40C->F", c("temperature", -40.0, "c", "f"), -40.0)
    near("98.6F->C", c("temperature", 98.6, "f", "c"), 37.0)
    near("0C->K", c("temperature", 0.0, "c", "k"), 273.15)
    near("0K->R", c("temperature", 0.0, "k", "r"), 0.0)
    near("100C->Re", c("temperature", 100.0, "c", "re"), 80.0)
    near("100C->De", c("temperature", 100.0, "c", "de"), 0.0, 1e-12)
    near("0C->De", c("temperature", 0.0, "c", "de"), 150.0)
    near("100C->N", c("temperature", 100.0, "c", "n"), 33.0)
    near("100C->Ro", c("temperature", 100.0, "c", "ro"), 60.0)
    near("0C->Ro", c("temperature", 0.0, "c", "ro"), 7.5)
    near("100kmh->mph", c("speed", 100.0, "kmh", "mph"), 62.13711922373339)
    near("1kn->kmh", c("speed", 1.0, "kn", "kmh"), 1.852)
    near("1g->ms2", c("acceleration", 1.0, "g0", "ms2"), 9.80665)
    near("1atm->psi", c("pressure", 1.0, "atm", "psi"), 14.695948775513449)
    near("1atm->mmHg", c("pressure", 1.0, "atm", "mmhg"), 760.0, 1e-6)
    near("1bar->kPa", c("pressure", 1.0, "bar", "kpa"), 100.0)
    near("1kWh->MJ", c("energy", 1.0, "kwh", "mj"), 3.6)
    near("1kcal->kJ", c("energy", 1.0, "kcal", "kj"), 4.184)
    near("1BTU->J", c("energy", 1.0, "btu", "j"), 1055.05585262)
    near("1hp->W", c("power", 1.0, "hp", "w"), 745.69987158227022)
    near("0dBm->mW", c("power", 0.0, "dbm", "mw"), 1.0)
    near("30dBm->W", c("power", 30.0, "dbm", "w"), 1.0)
    near("1W->dBW", c("power", 1.0, "w", "dbw"), 0.0, 1e-12)
    near("1kgf->N", c("force", 1.0, "kgf", "n"), 9.80665)
    near("1lbfft->Nm", c("torque", 1.0, "lbfft", "nm"), 1.3558179483314004)
    near("60rpm->Hz", c("frequency", 60.0, "rpm", "hz"), 1.0)
    near("180deg->rad", c("angle", 180.0, "deg", "rad"), Math.PI)
    near("1turn->grad", c("angle", 1.0, "turn", "grad"), 400.0)
    near("1sign->deg", c("angle", 1.0, "sign", "deg"), 30.0)
    near("1GiB->MiB", c("data", 1.0, "gib", "mib"), 1024.0)
    near("1GB->bytes", c("data", 1.0, "gb", "byte"), 1e9)
    near("1TB->GiB", c("data", 1.0, "tb", "gib"), 931.3225746154785)
    near("100Mbps->MB/s", c("datarate", 100.0, "mbps", "mbs"), 12.5)
    near("8 L/100km->km/L", c("fuel", 8.0, "l100km", "kml"), 12.5)
    near("30mpgUS->L/100km", c("fuel", 30.0, "mpg_us", "l100km"), 7.84048, 1e-5)
    near("30mpgUK->L/100km", c("fuel", 30.0, "mpg_uk", "l100km"), 9.41604, 1e-5)
    near("1 g/cm3->kg/m3", c("density", 1.0, "gcm3", "kgm3"), 1000.0)
    near("1 gpm->L/min", c("flow", 1.0, "gpm", "lmin"), 3.785411784)
    near("1 cP->mPa·s", c("viscosity", 1.0, "cp", "mpas"), 1.0)
    near("1 fc->lx", c("illuminance", 1.0, "fc", "lx"), 10.763910416709722)
    near("1 rem->mSv", c("dose_eq", 1.0, "rem", "msv"), 10.0)
    near("1 Ci->GBq", c("radioactivity", 1.0, "ci", "gbq"), 37.0)
    near("1 R->C/kg", c("exposure", 1.0, "r", "ckg"), 2.58e-4)
    near("1 Ah->C", c("charge", 1.0, "ah", "c"), 3600.0)
    near("1 G->uT", c("magflux_density", 1.0, "g", "ut"), 100.0)
    near("1 Oe->A/m", c("magfield", 1.0, "oe", "am"), 79.57747154594767)
    near("94 dB SPL->Pa", c("sound", 94.0, "dbspl", "pa"), 1.0023744672545445)
    near("1 Pa->dB SPL", c("sound", 1.0, "pa", "dbspl"), 93.97940008672037)
    near("1 W/m2->dB SIL", c("sound_intensity", 1.0, "wm2", "dbsil"), 120.0)
    near("1 Np->dB", c("level", 1.0, "np", "db"), 8.685889638065035)
    near("ratio 100 -> dB", c("level", 100.0, "powratio", "db"), 20.0)
    near("12pt->px", c("typography", 12.0, "pt", "px96"), 16.0)
    near("1 day->s", c("time", 1.0, "d", "s"), 86400.0)
    near("1 yr->d", c("time", 1.0, "yr", "d"), 365.2425)
    // ---------- traditional Iranian units (fa.wikipedia «سیر (یکای جرم)», falakbin.ir, en.wikipedia Jerib)
    near("1 man = 40 sir", c("mass", 1.0, "ir_man", "ir_sir"), 40.0)
    near("1 man = 3 kg", c("mass", 1.0, "ir_man", "kg"), 3.0)
    near("1 kharvar = 100 man", c("mass", 1.0, "ir_kharvar", "ir_man"), 100.0)
    near("1 mesghal = 24 nokhod", c("mass", 1.0, "ir_mesghal", "ir_nokhod"), 24.0)
    near("1 mesghal = 4.608 g", c("mass", 1.0, "ir_mesghal", "g"), 4.608)
    near("1 nokhod = 4 gandom", c("mass", 1.0, "ir_nokhod", "ir_gandom"), 4.0)
    near("1 charak = 10 sir", c("mass", 1.0, "ir_charak", "ir_sir"), 10.0)
    near("1 man-e rey = 4 man", c("mass", 1.0, "ir_man_rey", "ir_man"), 4.0)
    near("1 zar = 16 gereh", c("length", 1.0, "ir_zar", "ir_gereh"), 16.0)
    near("1 farsang = 6 km", c("length", 1.0, "ir_farsang", "km"), 6.0)
    near("1 farsang(old) = 6000 zar", c("length", 1.0, "ir_farsang_old", "ir_zar"), 6000.0)
    near("1 jarib = 1 ha", c("area", 1.0, "ir_jarib", "ha"), 1.0)
    ok("trad units", UnitCatalog.traditionalUnits().size >= 25)
    ok("search مثقال", UnitCatalog.search("مثقال").isNotEmpty())

    // ---------- formatting
    eq("fmt fa", Fa.format(1234567.891, 2), "۱٬۲۳۴٬۵۶۷٫۸۹")
    eq("fmt en", Fa.format(1234567.891, 2, persian = false), "1,234,567.89")
    eq("fmt neg", Fa.format(-0.5, 3, persian = false), "-0.5")
    eq("fmt sig", Fa.format(1.0 / 3.0, 10, 4, false), "0.3333")
    eq("fmt sci big", Fa.format(9.4607304725808e15, 4, 6, false), "9.46073×10¹⁵")
    eq("fmt sci small", Fa.format(1.602176634e-19, 6, 6, false), "1.60218×10⁻¹⁹")
    eq("fmt sci fa", Fa.format(1.602176634e-19, 6, 4, true), "۱٫۶۰۲ × ۱۰⁻¹⁹")
    eq("fmt small fixed", Fa.format(0.0012345, 8, 4, false), "0.001235")
    eq("parse fa", Fa.parseNumber("۱٬۲۳۴٫۵")?.toDouble(), 1234.5)
    eq("parse ar", Fa.parseNumber("٣٫١٤")?.toDouble(), 3.14)
    eq("latin", Fa.toLatinDigits("۱۴۰۵/۰۸/۲۲"), "1405/08/22")
    eq("money", Fa.money(2669000), "۲٬۶۶۹٬۰۰۰")

    // ---------- number words (Persian)
    eq("w0", NumberWords.toWords(0), "صفر")
    eq("w15", NumberWords.toWords(15), "پانزده")
    eq("w21", NumberWords.toWords(21), "بیست و یک")
    eq("w105", NumberWords.toWords(105), "صد و پنج")
    eq("w1000", NumberWords.toWords(1000), "هزار")
    eq("w1405", NumberWords.toWords(1405), "هزار و چهارصد و پنج")
    eq("w2669000", NumberWords.toWords(2669000), "دو میلیون و ششصد و شصت و نه هزار")
    eq("w1e9", NumberWords.toWords(1_000_000_000), "یک میلیارد")
    eq("w big", NumberWords.toWords(2_539_650_000L), "دو میلیارد و پانصد و سی و نه میلیون و ششصد و پنجاه هزار")
    eq("w neg", NumberWords.toWords(-12), "منفی دوازده")
    eq("w dec", NumberWords.toWords(BigDecimal("3.25")), "سه و بیست و پنج صدم")
    eq("w dec2", NumberWords.toWords(BigDecimal("0.5")), "پنج دهم")
    eq("w momayez", NumberWords.toWords(BigDecimal("12.125"), true), "دوازده ممیز صد و بیست و پنج هزارم")
    eq("ord1", NumberWords.ordinal(1), "یکم"); eq("ord1a", NumberWords.ordinal(1, true), "اول")
    eq("ord3", NumberWords.ordinal(3), "سوم"); eq("ord23", NumberWords.ordinal(23), "بیست و سوم")
    eq("ord30", NumberWords.ordinal(30), "سی‌ام"); eq("ord12min", NumberWords.ordinal(12, suffixMin = true), "دوازدهمین")
    for (n in listOf(0L, 7L, 19L, 99L, 100L, 101L, 999L, 1000L, 1001L, 12345L, 1_000_000L, 2_669_000L, 1_234_567_890L, 2_539_650_000L, 999_999_999_999L, 1_000_000_000_000L)) {
        eq("words roundtrip $n", NumberWords.fromWords(NumberWords.toWords(n))?.toLong(), n)
    }
    eq("fromWords colloquial", NumberWords.fromWords("یکصد و بیست")?.toLong(), 120L)
    eq("fromWords digits mix", NumberWords.fromWords("۲ میلیون و پانصد هزار")?.toLong(), 2_500_000L)
    eq("fromWords هزار میلیارد", NumberWords.fromWords("هزار میلیارد")?.toLong(), 1_000_000_000_000L)
    eq("fromWords dec", NumberWords.fromWords("سه و بیست و پنج صدم"), BigDecimal("3.25"))
    eq("fromWords momayez", NumberWords.fromWords("دوازده ممیز صد و بیست و پنج هزارم"), BigDecimal("12.125"))
    eq("fromWords neg", NumberWords.fromWords("منفی چهل و دو")?.toLong(), -42L)
    eq("fromWords arabic yeh", NumberWords.fromWords("سي و يك")?.toLong(), 31L)
    eq("fromWords bad", NumberWords.fromWords("سلام"), null)
    eq("en words", NumberWords.toEnglish(1405), "one thousand four hundred five")
    eq("en words 2", NumberWords.toEnglish(21_000_042), "twenty-one million forty-two")
    eq("rial words toman", NumberWords.rialWords(25_000).second, "دو هزار و پانصد تومان")

    // ---------- number systems
    eq("bin", NumberSystems.convert("255", 10, 2), "11111111")
    eq("hex", NumberSystems.convert("255", 10, 16), "FF")
    eq("hex->dec", NumberSystems.convert("0xFF", 16, 10), "255")
    eq("b36", NumberSystems.convert("zz", 36, 10), "1295")
    eq("frac", NumberSystems.convert("0.1", 2, 10), "0.5")
    eq("frac2", NumberSystems.convert("10.625", 10, 2), "1010.101")
    eq("neg", NumberSystems.convert("-26", 10, 3), "-222")
    eq("persian digits in", NumberSystems.convert("۱۰", 10, 2), "1010")
    eq("bigint", NumberSystems.convert("123456789012345678901234567890", 10, 16), "18EE90FF6C373E0EE4E3F0AD2")
    eq("roman 1405", NumberSystems.toRoman(1405), "MCDV")
    eq("roman 2026", NumberSystems.toRoman(2026), "MMXXVI")
    eq("roman 3999", NumberSystems.toRoman(3999), "MMMCMXCIX")
    eq("roman parse", NumberSystems.fromRoman("mcmxcix"), 1999)
    eq("roman bad", NumberSystems.fromRoman("IIII"), null)
    eq("roman vinculum", NumberSystems.fromRoman(NumberSystems.toRoman(12345)), 12345)
    for (n in 1..3999) if (NumberSystems.fromRoman(NumberSystems.toRoman(n)) != n) { ok("roman rt $n", false); break }
    pass++
    eq("abjad 1403", NumberSystems.toAbjad(1403), "غتج")
    eq("abjad 2000", NumberSystems.toAbjad(2000), "بغ")
    eq("abjad 786", NumberSystems.toAbjad(786), "ذفو")
    eq("abjad parse", NumberSystems.fromAbjad("غتج"), 1403L)
    eq("abjad parse bgh", NumberSystems.fromAbjad("بغ"), 2000L)
    for (n in 1L..5000L) if (NumberSystems.fromAbjad(NumberSystems.toAbjad(n)) != n) { ok("abjad rt $n", false); break }
    pass++
    eq("abjad word sum محمد", NumberSystems.fromAbjad("محمد", false), 92L)   // classic value 92
    eq("abjad علی", NumberSystems.fromAbjad("علی", false), 110L)            // classic value 110
    eq("script arabic", NumberSystems.toScript("2026", NumberSystems.Script.ARABIC), "٢٠٢٦")
    eq("script deva", NumberSystems.toScript("42", NumberSystems.Script.DEVANAGARI), "४२")
    eq("script back", NumberSystems.toLatin("४२ ٢٠ ۱۹"), "42 20 19")
    eq("sexagesimal", NumberSystems.toSexagesimal(12.5125), "12;30,45")

    // ---------- cooking (King Arthur: 1 cup AP flour = 120–125 g; 1 cup sugar = 198–200 g)
    near("1 US cup flour g", Cooking.convert(1.0, "cup_us", "g", "flour"), 125.0, 1e-4)
    near("1 US cup sugar g", Cooking.convert(1.0, "cup_us", "g", "sugar"), 200.0, 1e-4)
    near("100 g butter tbsp", Cooking.convert(100.0, "g", "tbsp_us", "butter"), 7.048, 1e-3)
    near("1 cup water = 16 tbsp", Cooking.convert(1.0, "cup_us", "tbsp_us"), 16.0)
    near("1 pimaneh = 240 ml", Cooking.convert(1.0, "cup_ir", "ml"), 240.0)

    // ---------- sizes
    val sm = Sizes.table("shoe_men")
    eq("shoe EU42 -> US", sm.convert(42.0, "eu", "us"), 8.5)
    eq("shoe US10 -> IR", sm.convert(10.0, "us", "ir"), 44.0)
    eq("shoe nearest", sm.convert(41.7, "eu", "uk"), 7.5)
    eq("women L -> EU", Sizes.table("women_clothing").convert("L", "intl", "eu"), 42.0)
    eq("men 50 -> US", Sizes.table("men_clothing").convert(50.0, "ir", "us"), 40.0)
    eq("ring US7 UK", Sizes.table("ring").convert(7.0, "us", "uk"), "N½")
    near("ring US7 circ", Sizes.table("ring").convert(7.0, "us", "eu") as Double, 54.4, 2e-3)

    // ---------- calculators
    near("20% of 150", Calculators.percentOf(20.0, 150.0), 30.0)
    near("what %", Calculators.whatPercent(30.0, 150.0), 20.0)
    near("change", Calculators.percentChange(80.0, 100.0), 25.0)
    val d = Calculators.discount(1000.0, 20.0, 10.0)
    near("succ discount", d.effectivePercent, 28.0); near("final", d.finalPrice, 720.0)
    val b = Calculators.bmi(70.0, 175.0); near("bmi", b.bmi, 22.857142857142858); eq("bmi class", b.classFa, "طبیعی")
    near("bmr", Calculators.bmr(70.0, 175.0, 30, true), 1648.75)
    // loan: 100,000 at 6%/yr over 360 months = 599.55 (standard textbook example)
    val loan = Calculators.loan(100000.0, 6.0, 360)
    near("loan payment", loan.monthlyPayment, 599.5505251527569, 1e-9)
    near("loan schedule ends 0", loan.schedule.last().balance, 0.0, 1e-9)
    near("loan sum principal", loan.schedule.sumOf { it.principal }, 100000.0, 1e-9)
    near("loan inverse", Calculators.loanPrincipalFor(loan.monthlyPayment, 6.0, 360), 100000.0, 1e-9)
    near("loan 0%", Calculators.loan(1200.0, 0.0, 12).monthlyPayment, 100.0)
    near("tip", Calculators.tip(200.0, 15.0, 2).perPerson, 115.0)
    near("vat add", Calculators.addVat(1000.0).gross, 1100.0)
    near("vat remove", Calculators.removeVat(1100.0).net, 1000.0)
    near("karat 18", Calculators.karatToFineness(18.0), 750.0)
    near("fineness 705", Calculators.finenessToKarat(705.0), 16.92)
    // bazaar check (tgju 1405/08/21): mesghal 1,084,550,000 → gram18 ≈ 250,388,000
    near("mesghal->gram18", Calculators.gram18FromMesghal(1_084_550_000.0), 250_388_000.0, 2e-4)
    val inv = Calculators.goldInvoice(10.0, 100.0, 20.0, 7.0, 10.0)
    near("invoice gold", inv.goldValue, 1000.0); near("invoice wage", inv.wage, 200.0); near("invoice profit", inv.profit, 84.0)
    near("invoice vat", inv.vat, 28.4); near("invoice total", inv.total, 1312.4)
    near("coin intrinsic", Calculators.coinIntrinsic(Calculators.coins[0], 100.0), 8.133 * 100 * 21.6 / 18)

    // ---------- time zones
    val z = TimeZones.convert(LocalDateTime.of(2026, 11, 13, 12, 0), "Asia/Tehran", "America/New_York")
    eq("tz tehran->ny", z.toLocalDateTime(), LocalDateTime.of(2026, 11, 13, 3, 30))
    val z2 = TimeZones.convert(LocalDateTime.of(2026, 7, 1, 12, 0), "Asia/Tehran", "Europe/London")
    eq("tz summer london", z2.toLocalDateTime(), LocalDateTime.of(2026, 7, 1, 9, 30))
    eq("tz diff", TimeZones.differenceSeconds("Asia/Tehran", "Asia/Kabul", java.time.Instant.parse("2026-01-01T00:00:00Z")), 3600)
    ok("tz zones", TimeZones.zones().size > 400, "${TimeZones.zones().size}")
    ok("tz major", TimeZones.zones(majorOnly = true).size > 100)
    ok("tz search", TimeZones.search("تهران").any { it.id == "Asia/Tehran" })
    eq("tz offset", TimeZones.offsetString(12600, true), "UTC+۳:۳۰")
    ok("no DST Tehran 2026", !TimeZones.isDst("Asia/Tehran", java.time.Instant.parse("2026-06-01T00:00:00Z")))

    // ---------- JSON parser
    val j = Json.node("""{"a":[1,2.5,-3e2,null,true],"s":"x\"\u06cc\n","o":{"k":{}}, "e":[]}""")
    eq("json int", j["a"][0].long(), 1L); near("json dbl", j["a"][2].dbl(), -300.0); ok("json null", j["a"][3].isNull)
    eq("json str", j["s"].str(), "x\"ی\n"); ok("json nested", j["o"]["k"].isObject); eq("json empty arr", j["e"].size(), 0)
    eq("json roundtrip", Json.stringify(Json.parse(Json.stringify(j.raw))), Json.stringify(j.raw))
    ok("json error", try { Json.parse("{\"a\":}"); false } catch (e: Json.JsonException) { true })
    ok("json trailing", try { Json.parse("[1] x"); false } catch (e: Json.JsonException) { true })

    // ---------- weather helpers + offline parsing with canned payloads
    eq("wmo 0", WeatherCodes.of(0).fa, "آسمان صاف"); eq("wmo icon night", WeatherCodes.of(1).iconKey(false), "mostly_clear_night")
    eq("wmo 95", WeatherCodes.of(95).icon, "thunderstorm"); eq("wmo unknown", WeatherCodes.of(42).icon, "unknown")
    ok("wmo count", WeatherCodes.all.size == 29)
    eq("wind dir 0", WeatherText.windDirection(0.0), "شمال"); eq("wind dir 225", WeatherText.windDirection(225.0, false), "SW")
    eq("wind dir 350", WeatherText.windDirection(350.0, false), "N")
    eq("beaufort 30", WeatherText.beaufort(30.0).first, 5); eq("uv 7", WeatherText.uvCategory(7.0), "زیاد")
    eq("aqi 160", WeatherText.usAqiCategory(160.0).first, "ناسالم"); eq("moon 0.5", WeatherText.moonPhaseName(0.5), "ماه کامل (بدر)")
    val canned = """{"latitude":35.7,"longitude":51.4,"elevation":1199.0,"utc_offset_seconds":12600,"timezone":"Asia/Tehran",
      "current":{"time":1794560400,"interval":900,"temperature_2m":14.2,"relative_humidity_2m":40,"apparent_temperature":12.1,"is_day":1,
       "precipitation":0.0,"rain":0.0,"snowfall":0.0,"weather_code":2,"cloud_cover":45,"pressure_msl":1018.2,"surface_pressure":880.1,
       "wind_speed_10m":7.9,"wind_direction_10m":225,"wind_gusts_10m":20.5,"uv_index":2.5,"dew_point_2m":1.0,"visibility":24000},
      "hourly":{"time":[1794560400,1794564000],"temperature_2m":[14.2,15.0],"apparent_temperature":[12.1,13.0],"relative_humidity_2m":[40,38],
       "dew_point_2m":[1.0,1.1],"precipitation_probability":[0,5],"precipitation":[0,0],"weather_code":[2,3],"cloud_cover":[45,80],"visibility":[24000,24000],
       "wind_speed_10m":[7.9,8.0],"wind_direction_10m":[225,230],"wind_gusts_10m":[20.5,21],"uv_index":[2.5,2.8],"is_day":[1,1],"pressure_msl":[1018.2,1018.0]},
      "daily":{"time":[1794515400],"weather_code":[3],"temperature_2m_max":[17.0],"temperature_2m_min":[6.0],"apparent_temperature_max":[15.0],
       "apparent_temperature_min":[3.0],"sunrise":[1794541000],"sunset":[1794579000],"daylight_duration":[38000],"sunshine_duration":[30000],
       "uv_index_max":[3.1],"precipitation_sum":[0],"rain_sum":[0],"snowfall_sum":[0],"precipitation_hours":[0],"precipitation_probability_max":[5],
       "wind_speed_10m_max":[15],"wind_gusts_10m_max":[30],"wind_direction_10m_dominant":[220]}}"""
    val rep = OpenMeteo().parseForecast(canned)
    eq("wx tz", rep.timezone, "Asia/Tehran"); near("wx cur T", rep.current!!.temperature, 14.2); eq("wx icon", rep.current!!.icon, "partly_cloudy_day")
    eq("wx hours", rep.hourly.size, 2); eq("wx day date", rep.daily[0].date.toString(), "2026-11-13"); eq("wx day code", rep.daily[0].info.fa, "ابری (پوشیده)")
    // cache fallback: failing HTTP must fall back to stale cache
    val mem = MemoryCache(); var t = 0L
    val okClient = OpenMeteo(HttpClient { canned }, mem, 1000, { t })
    okClient.forecast(35.7, 51.4); t = 10_000
    val failing = OpenMeteo(HttpClient { throw java.io.IOException("offline") }, mem, 1000, { t })
    val f = failing.forecast(35.7, 51.4)
    ok("stale fallback", f.fromCache && f.stale && f.error != null)
    val fresh = OpenMeteo(HttpClient { throw java.io.IOException("should not be called") }, mem, 100_000, { t }).forecast(35.7, 51.4)
    ok("fresh cache hit", fresh.fromCache && !fresh.stale)
    // currency parsing offline
    val fx = CurrencyService().parse("""{"result":"success","base_code":"USD","time_last_update_unix":1,"time_next_update_unix":2,"rates":{"USD":1,"EUR":0.9,"IRR":42000}}""")
    near("fx usd->eur", fx.convert(100.0, "USD", "EUR"), 90.0); near("fx eur->irr", fx.convert(9.0, "EUR", "IRR"), 420000.0)
    eq("currency fa", Currencies.info("EUR").fa, "یورو")
    val mk = IranMarket().parse("""{"current":{"price_dollar_rl":{"p":"2,669,000","h":"2,679,000","l":"2,639,000","d":"0","dp":0,"dt":"","t":"x","ts":"2026-11-12 00:00:00"},
      "price_jpy":{"p":"1,675,830","h":"1","l":"1","d":"0","dp":0,"dt":"","t":"x","ts":"t"}}}""")
    near("market usd", mk.byCode("USD")!!.unitPrice, 2_669_000.0); near("market jpy per 1", mk.byCode("JPY")!!.unitPrice, 16758.3)
    near("market 100 usd -> toman", mk.convert(100.0, "USD", "IRT"), 26_690_000.0)

    println("UNITS: ${cats.size} categories, ${UnitCatalog.unitCount} units (${UnitCatalog.traditionalUnits().size} traditional Iranian)")
    println("Sizes tables: ${Sizes.tables.size}, cooking ingredients: ${Cooking.ingredients.size}, cooking units: ${Cooking.units.size}, currencies: ${Currencies.all.size}, tz Persian names: ${TimeZones.persianNames.size}")
    println("PASS $pass  FAIL $fail")
    if (fail > 0) System.exit(1)
}

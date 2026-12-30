package ir.nojum.calendar.ikh

import ir.nojum.calendar.core.Res

/** Minimal JSON reader (pure Kotlin, no android.*). Objects -> Map, arrays -> List, numbers -> Double. */
internal class MiniJson(private val s: String) {
    private var i = 0
    fun parse(): Any? { val v = value(); ws(); return v }
    private fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }
    private fun value(): Any? {
        ws()
        return when (val c = s[i]) {
            '{' -> obj(); '[' -> arr(); '"' -> str()
            't' -> { i += 4; true }; 'f' -> { i += 5; false }; 'n' -> { i += 4; null }
            else -> if (c == '-' || c.isDigit()) num() else error("bad json at $i")
        }
    }
    private fun obj(): Map<String, Any?> {
        val m = LinkedHashMap<String, Any?>(); i++; ws()
        if (s[i] == '}') { i++; return m }
        while (true) { ws(); val k = str(); ws(); i++ /* : */; m[k] = value(); ws(); if (s[i++] == '}') return m }
    }
    private fun arr(): List<Any?> {
        val l = ArrayList<Any?>(); i++; ws()
        if (s[i] == ']') { i++; return l }
        while (true) { l.add(value()); ws(); if (s[i++] == ']') return l }
    }
    private fun str(): String {
        val sb = StringBuilder(); i++
        while (true) {
            val c = s[i++]
            if (c == '"') return sb.toString()
            if (c == '\\') {
                when (val e = s[i++]) {
                    'n' -> sb.append('\n'); 't' -> sb.append('\t'); 'r' -> sb.append('\r'); 'b' -> sb.append('\b'); 'f' -> sb.append('\u000c')
                    'u' -> { sb.append(s.substring(i, i + 4).toInt(16).toChar()); i += 4 }
                    else -> sb.append(e)
                }
            } else sb.append(c)
        }
    }
    private fun num(): Double {
        val st = i; i++
        while (i < s.length && (s[i].isDigit() || s[i] in ".eE+-")) i++
        return s.substring(st, i).toDouble()
    }
}

@Suppress("UNCHECKED_CAST")
internal object J {
    fun load(path: String): Map<String, Any?> = MiniJson(Res.text(path)).parse() as Map<String, Any?>
    fun m(o: Any?): Map<String, Any?> = o as Map<String, Any?>
    fun l(o: Any?): List<Any?> = o as List<Any?>
    fun s(o: Any?): String = o as String
    fun i(o: Any?): Int = (o as Double).toInt()
    fun d(o: Any?): Double = o as Double
    fun sl(o: Any?): List<String> = (o as List<Any?>).map { it as String }
}

/** Traditional quality of a day / hour / moment. */
enum class Quality(val fa: String) { SAAD("سعد"), NAHS("نحس"), MOMTAZEJ("ممتزج"), VASAT("میانه");
    companion object { fun of(c: String) = when (c) { "S" -> SAAD; "N" -> NAHS; "M" -> MOMTAZEJ; else -> VASAT } }
}

/** Celestial bodies used by interpretations. Longitudes are tropical ecliptic degrees (0..360). */
enum class Body(val fa: String) {
    SUN("خورشید"), MOON("ماه"), MERCURY("عطارد"), VENUS("زهره"), MARS("مریخ"),
    JUPITER("مشتری"), SATURN("زحل"), URANUS("اورانوس"), NEPTUNE("نپتون"), PLUTO("پلوتو");
    companion object { val CLASSICAL = listOf(SATURN, JUPITER, MARS, SUN, VENUS, MERCURY, MOON) }
}

/** Activities for ikhtiyarat scoring. */
enum class Activity(val id: String, val fa: String) {
    MARRIAGE("marriage", "ازدواج و عقد"), PROPOSAL("proposal", "خواستگاری"), TRAVEL("travel", "سفر"),
    BUY_HOUSE("buy_house", "خرید خانه و ملک"), BUY_CAR("buy_car", "خرید خودرو"), START_WORK("start_work", "آغاز کار تازه"),
    TRADE("trade", "معامله و خرید و فروش"), HAIRCUT("haircut", "اصلاح مو"), NAILS("nails", "گرفتن ناخن"),
    HIJAMA("hijama", "حجامت و فصد"), SURGERY("surgery", "جراحی"), PLANTING("planting", "کاشت درخت و زراعت"),
    NEW_CLOTHES("new_clothes", "لباس نو"), MOVING("moving", "اسباب‌کشی"), STUDY("study", "مطالعه و آموختن"),
    MEET_OFFICIALS("meet_officials", "دیدار با بزرگان و مسئولان"), MEDICINE("medicine", "درمان و دارو"),
    LOAN("loan", "قرض و وام"), BUILDING("building", "بنا و ساخت‌وساز"), REQUEST("request", "طلب حاجت"),
    LAWSUIT("lawsuit", "دادخواهی و مرافعه"), PARTNERSHIP("partnership", "شراکت");
    companion object { fun byId(id: String) = values().firstOrNull { it.id == id } }
}

object Zodiac {
    val SIGNS = listOf("حمل", "ثور", "جوزا", "سرطان", "اسد", "سنبله", "میزان", "عقرب", "قوس", "جدی", "دلو", "حوت")
    /** [0, 360): a tiny negative input (−1e−15 % 360 + 360) rounds to exactly 360.0 in floating point — clamped to 0 so sign index ≤ 11. */
    fun norm(x: Double): Double { var a = x % 360.0; if (a < 0) a += 360.0; return if (a >= 360.0) 0.0 else a }
    /** 0 = حمل ... 11 = حوت */
    fun sign(lon: Double): Int = (norm(lon) / 30.0).toInt().coerceIn(0, 11)
    fun degInSign(lon: Double): Double = norm(lon) % 30.0
    /** Smallest angular separation 0..180. */
    fun sep(a: Double, b: Double): Double { val d = Math.abs(norm(a) - norm(b)); return if (d > 180) 360 - d else d }
    fun elem(sign: Int) = sign % 4      // 0 fire 1 earth 2 air 3 water
    fun mode(sign: Int) = sign % 3      // 0 cardinal 1 fixed 2 mutable
    val ELEM_FA = listOf("آتش", "خاک", "باد", "آب")
    /** Persian digits for display. */
    fun faDigits(s: String): String = s.map { if (it in '0'..'9') '۰' + (it - '0') else it }.joinToString("")
}

/** Aspect kinds. */
enum class AspectKind(val key: String, val fa: String, val angle: Double, val nature: String) {
    CONJ("CONJ", "مقارنه", 0.0, "CONJ"), SEXT("SEXT", "تسدیس", 60.0, "HARM"), SQUARE("SQUARE", "تربیع", 90.0, "TENSE"),
    TRINE("TRINE", "تثلیث", 120.0, "HARM"), OPP("OPP", "مقابله", 180.0, "TENSE");
    companion object {
        /** Returns the aspect within [orb] (degrees) or null. */
        fun find(a: Double, b: Double, orb: Double): Pair<AspectKind, Double>? {
            val s = Zodiac.sep(a, b)
            var best: Pair<AspectKind, Double>? = null
            for (k in values()) { val o = Math.abs(s - k.angle); if (o <= orb && (best == null || o < best.second)) best = k to o }
            return best
        }
    }
}

/** Lazily loaded asset bundles of module D. */
object IkhData {
    internal val days by lazy { J.load("ikh/days.json") }
    internal val moon by lazy { J.load("ikh/moon.json") }
    internal val abjad by lazy { J.load("ikh/abjad.json") }
    /** Free memory (e.g. on trim memory). */
    fun activityFa(id: String): String = Activity.byId(id)?.fa ?: (J.m(days["activities"])[id] as? String ?: id)
}

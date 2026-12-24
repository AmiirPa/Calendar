package ir.nojum.calendar.gfx.ui

import kotlin.math.*

/**
 * v13.1.2 app-wide motion system, Settings › «پویانمایی»: a master switch, a level (خاموش / ملایم / کامل) and one switch per
 * area. Everything decorative asks [live] (ambient loops) or [on] (one-shot transitions) before moving.
 *
 * Rules shared by every area:
 *  - off with the phone's «remove animations» / the in-app «کاهش حرکت» ([Ui.reduceMotion]) and with battery saver ([Ui.saver]);
 *  - ambient loops request frames through [Ui.ambient] only (time-based, ≤ 30 fps — 15 fps at «ملایم»), only while the node is
 *    being drawn (the scroll view culls off-screen nodes, the host stops drawing when the activity is paused/hidden), and stop
 *    [IDLE_MS] after the last touch, leaving the still frame (each live painter draws its rest state at phase 0).
 *
 * Storage: «motion.master» (Boolean), «ui.motion» (0 full · 1 soft · 2 off — the key older builds already wrote, so their choice is
 * kept), «motion.area.<id>» (Boolean). The occasion scene keeps its historical key «fx.occasion».
 */
object Motion {
    const val FULL = 0; const val SOFT = 1; const val OFF = 2
    const val IDLE_MS = 20_000L
    /** Area id → Settings row title, subtitle. */
    val AREAS = listOf(
        Triple("home", "صفحه‌ی اول", "موج اوقات شرعی، حرکت خورشید روی کمان، چشمک ستاره‌ها کنار ماه، نماد آب‌وهوا"),
        Triple("enter", "ورود کارت‌ها و شمارش اعداد", "کارت‌ها پشت سر هم ظاهر می‌شوند و عددها تا مقدار خود می‌شمارند"),
        Triple("nav", "نوار پایین", "لغزش نشانگر و باز شدن زبانه‌ی انتخاب‌شده (حدود ۰٫۲ ثانیه)"),
        Triple("transition", "جابه‌جایی صفحه‌ها", "لغزش و محو هنگام باز و بسته شدن صفحه‌ها"),
        Triple("weather", "آب‌وهوا", "باران، برف و ابرهای متحرک"),
        Triple("sky", "آسمان", "چشمک ستاره‌ها و درخشش در صفحه‌ی آسمان"),
        Triple("occasion", "صحنه‌ی مناسبت‌ها", "همان کلید «پویانمایی صفحه‌ی اول» در بخش ظاهر"),
        Triple("background", "پس‌زمینه", "جلوه‌های فصلی و شهاب‌ها در پس‌زمینه"))
    @JvmStatic var master = true
    @JvmStatic var level = FULL
    private val areaOn = HashMap<String, Boolean>()

    fun areaKey(id: String) = if (id == "occasion") "fx.occasion" else "motion.area.$id"
    fun configure(kv: KV) {
        master = kv.bool("motion.master", true)
        level = kv.int("ui.motion", FULL).coerceIn(FULL, OFF)
        for ((id, _, _) in AREAS) areaOn[id] = kv.bool(areaKey(id), true)
    }
    /** Effective level after the master switch, reduce-motion and battery saver. */
    fun effective(): Int = if (!master || Ui.reduceMotion || Ui.saver) OFF else level
    /** One-shot motion (entry, transition, morph, count-up) allowed in [area]. */
    fun on(area: String): Boolean = effective() != OFF && areaOn[area] != false
    /** Ambient loop allowed now in [area]: [on] and the user touched the app in the last [IDLE_MS]. */
    fun live(area: String): Boolean = on(area) && Ui.now - Ui.lastTouch < IDLE_MS
    /** Ambient frame request for a loop that is drawing live in [area]; returns the loop phase in seconds (0 = rest frame). */
    fun tick(area: String): Float { if (!live(area)) return 0f; Ui.needMotion = true; Ui.ambient(); return Ui.sec() }
    /** Amplitude scale of decorative motion: 1 at «کامل», .5 at «ملایم». */
    fun amp(): Float = if (effective() == SOFT) .5f else 1f

    // ---------------------------------------------------------------- count-up (one-shot, 700 ms ease-out, once per key per process)
    private val counted = HashMap<String, Long>()
    /** Value of a number counting up to [target] the first time [key] is shown; [target] at once when «enter» is off. */
    fun countUp(key: String, target: Int, from: Int = 0, durMs: Long = 700L): Int {
        if (!on("enter")) return target
        val t0 = counted.getOrPut("$key|$target") { Ui.now }
        val f = ((Ui.now - t0).toFloat() / durMs).coerceIn(0f, 1f)
        if (f >= 1f) return target
        Ui.frame()
        val e = 1f - (1f - f).pow(3)
        return (from + (target - from) * e).roundToInt()
    }

    // ---------------------------------------------------------------- twinkling stars (deterministic positions, alpha per phase)
    /** [n] stars placed by [seed] inside (x, y, w, h); each twinkles on its own period. [phase] 0 = rest (steady alpha). */
    fun twinkle(g: G2, x: Float, y: Float, w: Float, h: Float, n: Int, seed: Int, phase: Float, color: Int) {
        g.exact { e ->
            var s = seed * 1103515245 + 12345
            fun rnd(): Float { s = s * 1103515245 + 12345; return ((s ushr 8) and 0xFFFF) / 65535f }
            for (i in 0 until n) {
                val px = x + rnd() * w; val py = y + rnd() * h; val r = .8f + rnd() * 1.1f; val per = 1.6f + rnd() * 2.4f; val off = rnd() * 6.28f
                val a = if (phase == 0f) .55f else (.35f + .6f * amp() * (.5f + .5f * sin(phase * 6.2832f / per + off))).coerceIn(.1f, 1f)
                e.circle(px, py, r, C.a(color, a))
            }
        }
    }
}

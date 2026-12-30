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
        Triple("nav", "نوار پایین", "تغییر شکل نماد زبانه‌ی انتخاب‌شده"),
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
    /** 13.2.1 (user request): the app UI has no animation — every area is off (astronomy scenes do not go through [Motion]). */
    fun effective(): Int = OFF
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

    // ---------------------------------------------------------------- v13.1.6 glide (critically damped spring, ~320 ms, interruptible)
    private class Glide(var v: Float, var vel: Float, var lastMs: Long)
    private val glides = HashMap<String, Glide>()
    /** The value of [key] gliding toward [target] (first show glides in from [from]); [target] at once when «enter» motion is off.
     *  A new target mid-flight continues from the current value and velocity (interruptible). Asks for frames only while moving.
     *  13.1.6 fix: the frame time is kept as Long ms — as a Float an epoch-ms value only resolves ~131 s, so dt was 0 and the
     *  glide stalled while still asking for frames. */
    fun glide(key: String, target: Float, from: Float = 0f): Float {
        if (!on("enter")) { glides.remove(key); return target }
        val st = glides.getOrPut(key) { Glide(from, 0f, Ui.now) }
        val dt = ((Ui.now - st.lastMs) / 1000f).coerceIn(0f, .032f); st.lastMs = Ui.now
        val w0 = 24f   // ω: critically damped, within 1 % after ≈ 280–300 ms
        // two half steps (semi-implicit Euler) keep the spring stable at long frames
        repeat(2) { val h = dt / 2f; val x = st.v - target; val a = -w0 * w0 * x - 2f * w0 * st.vel; st.vel += a * h; st.v += st.vel * h }
        if (abs(st.v - target) < .001f && abs(st.vel) < .01f) { st.v = target; st.vel = 0f } else Ui.frame()
        return st.v
    }

    // ---------------------------------------------------------------- v13.1.6 countdown roll (critically damped, ~300 ms, interruptible)
    private class Roll(var cur: String, var prev: String, var at: Long)
    private val rolls = HashMap<String, Roll>()
    private const val ROLL_W = 20f   // ω: 1 − (1 + ωt)·e^(−ωt) reaches 99 % at ≈ 330 ms
    private fun rollOf(key: String, text: String): Roll {
        val r = rolls.getOrPut(key) { Roll(text, text, Long.MIN_VALUE / 2) }   // first show: no roll
        if (r.cur != text) { r.prev = r.cur; r.cur = text; r.at = Ui.now }       // a new value mid-roll starts over from the shown text
        return r
    }
    /** Roll progress 0..1 of [key] (1 = settled); 1 at once when «enter» motion is off (reduce motion, battery saver, motion off). */
    fun rollK(key: String): Float { val r = rolls[key] ?: return 1f; if (!on("enter")) return 1f
        val t = (Ui.now - r.at) / 1000f; if (t >= .34f) return 1f
        return (1f - (1f + ROLL_W * t) * exp(-ROLL_W * t)).coerceIn(0f, 1f) }
    /** Registers [text] as [key]'s value (starting a roll when it changed) and returns the roll progress. */
    fun rollNote(key: String, text: String): Float { rollOf(key, text); return rollK(key) }
    fun rolling(key: String?): Boolean = key != null && rollK(key) < 1f
    /** Changes whenever [key]'s value changes (part of a cached tile's key, so the settled frame is re-rasterised once). */
    fun rollStamp(key: String?): Long = if (key == null) 0L else rolls[key]?.at ?: 0L
    /** Draws [text] (a countdown line) — when it changed, the old line rolls up and out while the new one rolls in from below,
     *  clipped to the line box (textFit arguments). Asks for frames only while rolling. */
    fun rollText(e: G2, key: String, text: String, x: Float, y: Float, maxW: Float, size: Float, color: Int, align: Int, weight: Int, minK: Float) {
        val k = rollNote(key, text); val r = rolls[key]!!
        if (k >= 1f) { e.textFit(text, x, y, maxW, size, color, align, weight, minK); return }
        Ui.frame()
        val lh = size * 1.25f; val x0 = when (align) { 1 -> x - maxW; 0 -> x - maxW / 2; else -> x }
        e.save(); e.clipRect(x0 - 2f, y - lh / 2, maxW + 4f, lh)
        e.save(); e.alphaLayer(1f - k); e.textFit(r.prev, x, y - lh * k, maxW, size, color, align, weight, minK); e.restore()
        e.save(); e.alphaLayer(k); e.textFit(text, x, y + lh * (1f - k), maxW, size, color, align, weight, minK); e.restore()
        e.restore()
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

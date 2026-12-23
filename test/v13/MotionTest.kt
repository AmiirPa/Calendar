package ir.nojum.calendar.test.v13

import ir.nojum.calendar.gfx.ui.*

fun main() {
    var fail = 0; fun ck(n: String, ok: Boolean) { println((if (ok) "ok   " else "FAIL ") + n); if (!ok) fail++ }
    val kv = MemKV()
    fun cfg() { Motion.configure(kv) }
    Ui.reduceMotion = false; Ui.saver = false; Ui.now = 100_000L; Ui.lastTouch = 95_000L
    cfg(); ck("default: every area on", Motion.AREAS.all { Motion.on(it.first) } && Motion.live("home"))
    Ui.lastTouch = 100_000L - 20_001L; ck("ambient stops 20 s after the last touch", !Motion.live("home") && Motion.on("home")); Ui.lastTouch = 95_000L
    ck("tick at rest returns phase and asks an ambient frame", Motion.tick("home") != 0f && Ui.needMotion)
    kv.put("motion.area.home", false); cfg(); ck("area switch off", !Motion.on("home") && Motion.on("enter") && Motion.tick("home") == 0f); kv.put("motion.area.home", true)
    kv.put("fx.occasion", false); cfg(); ck("occasion area = fx.occasion key", !Motion.on("occasion")); kv.put("fx.occasion", true)
    kv.put("ui.motion", Motion.SOFT); cfg(); ck("soft level: on, half amplitude", Motion.on("home") && Motion.amp() == .5f)
    kv.put("ui.motion", Motion.OFF); cfg(); ck("level off", Motion.AREAS.none { Motion.on(it.first) }); kv.put("ui.motion", Motion.FULL)
    kv.put("motion.master", false); cfg(); ck("master off", Motion.AREAS.none { Motion.on(it.first) }); kv.put("motion.master", true); cfg()
    Ui.reduceMotion = true; ck("reduce-motion", !Motion.on("home") && !Motion.on("transition")); Ui.reduceMotion = false
    Ui.saver = true; ck("battery saver", !Motion.on("home") && !Motion.live("weather")); Ui.saver = false
    ck("count-up starts low", Motion.countUp("t", 30, 1) < 30); Ui.now += 800L; ck("count-up reaches target after 700 ms", Motion.countUp("t", 30, 1) == 30)
    kv.put("motion.area.enter", false); cfg(); ck("count-up off with «enter» off", Motion.countUp("u", 17) == 17)
    // v13.1.6 glide (spring, interruptible) and countdown roll — with a real epoch clock (a Float clock froze the glide before)
    kv.put("motion.area.enter", true); cfg(); Ui.now = 1_795_069_800_000L
    run { var v = Motion.glide("g", 1f); var n = 0; var settledAt = -1
        while (n < 40) { Ui.now += 16; Ui.needFrame = false; v = Motion.glide("g", 1f); n++; if (settledAt < 0 && kotlin.math.abs(v - 1f) < .01f) settledAt = n * 16 }
        ck("glide moves on an epoch clock and settles within 350 ms (${settledAt} ms)", settledAt in 120..350)
        Ui.now += 16; Ui.needFrame = false; Motion.glide("g", 1f); ck("settled glide asks no frames", !Ui.needFrame)
        Motion.glide("g", 0f); Ui.now += 48; val mid = Motion.glide("g", 0f); Ui.now += 16; val mid2 = Motion.glide("g", .5f)
        ck("glide is interruptible (continues from where it is)", mid in .05f..0.99f && kotlin.math.abs(mid2 - mid) < .2f) }
    ck("roll: first show does not roll", Motion.rollNote("cd", "۵ دقیقه") >= 1f)
    ck("roll: a new value rolls", Motion.rollNote("cd", "۴ دقیقه") < 1f); Ui.now += 360; ck("roll: settled after ~340 ms", Motion.rollNote("cd", "۴ دقیقه") >= 1f)
    Ui.reduceMotion = true; ck("roll / glide off with reduce motion", Motion.rollNote("cd", "۳ دقیقه") >= 1f && Motion.glide("g2", 1f) == 1f); Ui.reduceMotion = false
    println(if (fail == 0) "MOTION TEST PASS" else "MOTION TEST FAIL ($fail)"); if (fail != 0) System.exit(1)
}

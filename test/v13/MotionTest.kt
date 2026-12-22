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
    println(if (fail == 0) "MOTION TEST PASS" else "MOTION TEST FAIL ($fail)"); if (fail != 0) System.exit(1)
}

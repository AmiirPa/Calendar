package ir.nojum.calendar.test.v13
import ir.nojum.calendar.gfx.ui.*

/** v13.1.2 settings audit (runtime part): each display setting changed at runtime must change the observable theme/UI state at once
 *  (app.liveApply(), the same call every settings row makes) — no restart. Prints a table; exit 1 on any "no". */
object SettingsEffect {
    class Host(override val settings: Settings) : UiHost { override fun toast(s: String) {} }
    @JvmStatic fun main(a: Array<String>) {
        val kv = MemKV(); val host = Host(Settings(kv)); Ui.host = host
        val app = NojumApp(host); app.nowMs = { 1795069800000L }
        var fail = 0
        fun check(key: String, v: Any, label: String, probe: () -> Any?) {
            val before = probe(); kv.put(key, v); app.liveApply(); val after = probe()
            val ok = before != after
            println(String.format("%-20s %-46s %-5s %s → %s", key, label, if (ok) "yes" else "NO", before, after)); if (!ok) fail++
        }
        check("ui.hiContrast", true, "secondary text = primary text (M3 + legacy)") { "${Integer.toHexString(M3.c.onSurfaceVariant)}/${Integer.toHexString(Theme.TEXT2)}" }
        println("   hiContrast onSurfaceVariant vs surface: " + "%.1f".format(C.contrast(M3.c.onSurfaceVariant, M3.c.surface)) + ":1")
        check("ui.density", 0, "card gap scale") { Theme.gapK }
        check("font.scale", 1.3f, "type scale") { Theme.fontScale }
        check("ui.align", 3, "paragraph alignment") { Ui.paraAlign }
        check("ui.mode", 2, "light/dark") { Theme.isLight }
        // v13.1.6 modes
        check("ui.mode", 3, "AMOLED black (M3 background/tile)") { "${Theme.amoled}/${Integer.toHexString(M3.c.background)}/${Integer.toHexString(M3.c.tile)}" }
        fun homeSig() = try { Home13.build(app).joinToString(",") { it.javaClass.simpleName } } catch (e: Throwable) { "ERR ${e.javaClass.simpleName}" }
        println("   home.layout default on a fresh install: " + Home13.layout(host.settings))
        check(Home13.KEY_LAYOUT, "sunarc", "home layout synthesis → sun arc (home nodes)") { homeSig() }
        check(Home13.KEY_LAYOUT, "focus", "home layout sun arc → focus (home nodes)") { homeSig() }
        check(Home13.KEY_LAYOUT, "classic", "home layout focus → classic (home nodes)") { homeSig() }
        check(Home13.KEY_LAYOUT, "synthesis", "home layout classic → synthesis (home nodes)") { homeSig() }
        check(ir.nojum.calendar.gfx.ui.occasion.OccasionFx.KEY_INTENSITY, 1, "hero animation calm (particle k)") { ir.nojum.calendar.gfx.ui.occasion.OccasionFx.particleK }
        check(ir.nojum.calendar.gfx.ui.occasion.OccasionFx.KEY_INTENSITY, 0, "hero animation still (intensity → still frame)") { ir.nojum.calendar.gfx.ui.occasion.OccasionFx.intensity }
        check("widget.alpha", 40, "widget background transparency") { WStyle.alpha(host.settings) }
        check("fx.mode", 2, "seasonal effects off") { SeasonFx.level }
        check("ui.style", 1, "classic style") { Theme.clean }
        check("astral.palette", 1, "classic palette (new ↔ old)") { Theme.persian }
        check("ui.reduceMotion", true, "reduce motion") { Ui.reduceMotion }
        check("ui.saver", 1, "battery saver") { Ui.saver }
        check("ui.simple", true, "Lite mode") { Simple.on }
        check("ui.motion", 1, "ambient fps (low motion)") { Ui.ambientFps }
        check("motion.master", false, "motion master switch (last: it forces reduce motion)") { "${Motion.master}/${Motion.effective()}" }
        println(if (fail == 0) "SETTINGS EFFECT PASS" else "SETTINGS EFFECT FAIL ($fail)"); if (fail != 0) System.exit(1)
    }
}

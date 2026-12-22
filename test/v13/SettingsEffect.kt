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
        check("ui.style", 1, "classic style") { Theme.clean }
        check("astral.palette", 1, "classic palette (new ↔ old)") { Theme.persian }
        check("ui.reduceMotion", true, "reduce motion") { Ui.reduceMotion }
        check("ui.saver", 1, "battery saver") { Ui.saver }
        check("ui.simple", true, "Lite mode") { Simple.on }
        check("ui.motion", 1, "ambient fps (low motion)") { Ui.ambientFps }
        println(if (fail == 0) "SETTINGS EFFECT PASS" else "SETTINGS EFFECT FAIL ($fail)"); if (fail != 0) System.exit(1)
    }
}

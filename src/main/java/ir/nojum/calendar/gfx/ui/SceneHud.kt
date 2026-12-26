package ir.nojum.calendar.gfx.ui

import ir.nojum.calendar.gfx.gl.Label3D
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

/** What the HUD needs from a running 3D scene (implemented on Android by SceneActivity around gl.Scene). */
interface HudModel {
    val title: String
    val info: List<String>
    /** Labels in physical px of the GL surface. */
    val labels: List<Label3D>
    var playing: Boolean
    var rate: Double
    var simMs: Long
    val timeControls: Boolean
    val sensorAvailable: Boolean
    var sensorMode: Boolean
    fun close()
}

/** Glass HUD over the GL surface: back, title, simulated date/time, info card, time machine controls, Persian labels. */
class SceneHud(val m: HudModel, val pxPerDp: () -> Float) : Node(), UiSurface {
    private val router = TouchRouter { this }
    private var top = 24f; private var bottom = 16f
    companion object {
        /** Simulated seconds per real second, index 6 = real time. */
        val rates = doubleArrayOf(-31557600.0, -2629800.0, -86400.0, -3600.0, -60.0, 0.0, 1.0, 60.0, 3600.0, 86400.0, 2629800.0, 31557600.0)
        val rateNames = arrayOf("−۱ سال/ث", "−۱ ماه/ث", "−۱ روز/ث", "−۱ ساعت/ث", "−۱ دقیقه/ث", "توقف", "زمان واقعی", "۱ دقیقه/ث", "۱ ساعت/ث", "۱ روز/ث", "۱ ماه/ث", "۱ سال/ث")
        fun rateIndex(r: Double) = rates.indices.minByOrNull { kotlin.math.abs(rates[it] - r) } ?: 6
    }
    private val backBtn = Custom(48f, { m.close() }) { g, w, h ->
        g.circle(w / 2, h / 2, 22f, 0x99100D1A.toInt()); GlassCard.glass(g, w / 2 - 22f, h / 2 - 22f, 44f, 44f, 22f); Icons.draw(g, "back", w / 2, h / 2, 20f, Theme.TEXT, 2f)
    }
    private val playBtn = Custom(48f, { m.playing = !m.playing }) { g, w, h ->
        g.shadowRRect(w / 2 - 22f, h / 2 - 22f, 44f, 44f, 22f, 12f, C.a(Theme.accent, .6f)); g.circle(w / 2, h / 2, 22f, Theme.accent)
        Icons.draw(g, if (m.playing) "pause" else "play", w / 2, h / 2, 20f, Theme.ON_ACCENT)
    }
    private val nowBtn = Button("اکنون", filled = false, fh = 40f) { m.simMs = System.currentTimeMillis(); m.rate = 1.0; rateSlider.value = 6f; m.playing = true }
    private val sensorBtn = Button("حسگر", "sensor", filled = false, fh = 40f) { m.sensorMode = !m.sensorMode }
    private val rateSlider = Slider(rateIndex(m.rate).toFloat(), 0f, (rates.size - 1).toFloat(), 1f, format = { rateNames[it.roundToInt()] }) { m.rate = rates[it.roundToInt()]; if (it.roundToInt() == 5) m.playing = false else m.playing = true }
    override val kids: List<Node> get() = listOfNotNull(backBtn, if (m.timeControls) playBtn else null, if (m.timeControls) nowBtn else null, if (m.timeControls) rateSlider else null, if (m.sensorAvailable) sensorBtn else null)

    override fun layout(wDp: Float, hDp: Float, top: Float, bottom: Float) {
        w = wDp; h = hDp; this.top = top; this.bottom = bottom
        backBtn.measure(48f); backBtn.x = wDp - 64f; backBtn.y = top + 10f
        sensorBtn.measure(96f); sensorBtn.x = 16f; sensorBtn.y = top + 14f
        val by = hDp - bottom - 70f
        playBtn.measure(48f); playBtn.x = wDp - 70f; playBtn.y = by + 12f
        nowBtn.measure(76f); nowBtn.x = 18f; nowBtn.y = by + 16f
        rateSlider.measure(wDp - 190f); rateSlider.x = 102f; rateSlider.y = by + 14f
    }

    private val lpos = HashMap<String, FloatArray>()
    private var lastShown: Set<String> = emptySet()
    override fun draw(g: G2) {
        // labels (px → dp)
        // v12.0.12 (bug 11): labels no longer jump — each label's screen position is smoothed with a 0.9 dp dead-band
        // (sensor jitter ignored), and collision culling has hysteresis: a label shown last frame keeps its place unless
        // it is >60 % covered, a new one only appears where it overlaps nothing.
        val k = 1f / pxPerDp()
        val placed = ArrayList<FloatArray>(); val shown = HashSet<String>(); val seen = HashSet<String>()
        for (l in m.labels.sortedBy { if ("${it.kind}|${it.text}" in lastShown) 0 else 1 }) {
            val key = "${l.kind}|${l.text}"; seen += key
            val tx = l.x * k; val ty = l.y * k; val p = lpos[key]
            val x: Float; val y: Float
            if (p == null || kotlin.math.abs(tx - p[0]) > 90f || kotlin.math.abs(ty - p[1]) > 90f) { lpos[key] = floatArrayOf(tx, ty); x = tx; y = ty }
            else { val dx = tx - p[0]; val dy = ty - p[1]; if (dx * dx + dy * dy > .81f) { p[0] += dx * .5f; p[1] += dy * .5f }; x = p[0]; y = p[1] }
            val tw = g.textWidth(l.text, l.size, 1) + 16f; val hh = l.size + 10f
            val was = key in lastShown; var ok = true
            for (r in placed) { val ox = minOf(x + tw / 2, r[0] + r[2] / 2) - maxOf(x - tw / 2, r[0] - r[2] / 2); val oy = minOf(y + hh / 2, r[1] + r[3] / 2) - maxOf(y - hh / 2, r[1] - r[3] / 2)
                if (ox > 0f && oy > 0f && (!was || ox * oy / (tw * hh) > .6f)) { ok = false; break } }
            if (!ok) continue
            placed += floatArrayOf(x, y, tw, hh); shown += key
            when (l.kind) {
                2 -> g.text(l.text, x, y, l.size, l.color, 0, 0)
                3 -> g.glowText(l.text, x, y, l.size, l.color, 0xAA000000.toInt(), 6f, 0, 2)
                else -> { g.rrect(x - tw / 2, y - 11f, tw, 22f, 11f, 0x8C0B0914.toInt()); g.text(l.text, x, y, l.size, l.color, 0, 1) }
            }
        }
        lastShown = shown; if (lpos.size > 600) lpos.keys.retainAll(seen)
        // top scrim + title
        g.gradRRect(0f, 0f, w, top + 90f, 0f, 0f, 0f, 0f, top + 90f, intArrayOf(0xB3000000.toInt(), 0x00000000))
        g.glowText(m.title, w - 76f, top + 26f, 22f, Theme.TEXT, C.a(Theme.accent, .5f), 10f, 1, 2)
        val t = Instant.ofEpochMilli(m.simMs).atZone(Settings.primary?.let { WLegacy.zone(it) } ?: ZoneId.systemDefault())
        Settings.primary?.let { Sky3dPref.sync(it.kv) }
        // v13.1.7: the user's own place (it always said «تهران»), Jalali date in the place's zone
        val jl = ir.nojum.calendar.cal.Jalali.fromJdn(ir.nojum.calendar.cal.CalMath.gregorianToJdn(t.year, t.monthValue, t.dayOfMonth))
        val place = Settings.primary?.placeName?.takeIf { it.isNotBlank() }
        g.textFit("${Fa.d(jl.day)} ${Fa.months[jl.month - 1]} ${Fa.d(jl.year)}  ${Fa.time(t.hour, t.minute)}" + (place?.let { " · $it" } ?: ""), w - 76f, top + 52f, w - 92f, 12f, Theme.accent, 1, 1)
        // info card
        if (m.info.isNotEmpty()) {
            val ch = 18f + m.info.size * 22f; val cy = h - bottom - (if (m.timeControls) 84f else 10f) - ch
            g.rrect(16f, cy, w - 32f, ch, 18f, 0x990B0914.toInt()); GlassCard.glass(g, 16f, cy, w - 32f, ch, 18f)
            for ((i, s) in m.info.withIndex()) g.text(s, w - 30f, cy + 20f + i * 22f, 12.5f, if (i == 0) Theme.TEXT else Theme.TEXT2, 1, if (i == 0) 1 else 0)
        }
        if (m.timeControls) {
            val by = h - bottom - 70f
            g.rrect(10f, by, w - 20f, 70f, 35f, 0xB30B0914.toInt()); GlassCard.glass(g, 10f, by, w - 20f, 70f, 35f, Theme.accent)
        }
        for (kd in kids) { g.save(); g.translate(kd.x, kd.y); kd.draw(g); g.restore() }
    }

    override fun touch(e: TouchEvent): Boolean = router.dispatch(e)
    override fun back(): Boolean { m.close(); return true }
}

/** v13.1.7 «نمای روشن» (sky3d.bright): copies the setting into the GL scene (gl cannot read the settings store itself). */
object Sky3dPref { @JvmStatic fun sync(kv: KV): Boolean { ir.nojum.calendar.gfx.gl.Gl3dPrefs.bright = kv.bool("sky3d.bright", true); return ir.nojum.calendar.gfx.gl.Gl3dPrefs.bright } }

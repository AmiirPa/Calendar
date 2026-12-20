package ir.nojum.calendar.app

import ir.nojum.calendar.gfx.data.Providers
import ir.nojum.calendar.gfx.ui.G2
import ir.nojum.calendar.gfx.ui.Settings
import ir.nojum.calendar.gfx.ui.WidgetsV9

/** v9 clean widgets: one provider class per design (each has its own previewImage in the launcher picker). */
abstract class W9(val kind: String) : ArtWidget() {
    private val k = WidgetsV9.KINDS.first { it.id == kind }
    override val defW get() = k.w
    override val defH get() = k.h
    override fun paint(g: G2, w: Float, h: Float, s: Settings) {
        val t = Providers.today.today(System.currentTimeMillis(), s.lat.toDouble(), s.lon.toDouble(), s.kv.str("place.tz", "Asia/Tehran").ifEmpty { "Asia/Tehran" })
        WidgetsV9.paint(kind, g, w, h, s, t, s.kv.str("place.tz", "Asia/Tehran").ifEmpty { "Asia/Tehran" })
    }
    companion object {
        val ALL: List<Class<out ArtWidget>> = listOf(W9Prayer6::class.java, W9Prayer32::class.java, W9Pill::class.java, W9Triple::class.java, W9Month::class.java, W9Day::class.java,
            W9Next::class.java, W9Moon::class.java, W9Zikr::class.java, W9Events::class.java, W9Saad::class.java, W9Week::class.java)
    }
}
class W9Prayer6 : W9("prayer6")
class W9Prayer32 : W9("prayer32")
class W9Pill : W9("pill")
class W9Triple : W9("triple")
class W9Month : W9("month")
class W9Day : W9("day")
class W9Next : W9("next")
class W9Moon : W9("moon")
class W9Zikr : W9("zikr")
class W9Events : W9("events")
class W9Saad : W9("saad")
class W9Week : W9("week")

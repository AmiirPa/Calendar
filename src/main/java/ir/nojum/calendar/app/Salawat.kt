package ir.nojum.calendar.app

import android.content.Context
import ir.nojum.calendar.gfx.ui.NotifTypes
import ir.nojum.calendar.gfx.ui.Settings
import ir.nojum.calendar.gfx.ui.SalawatText

/**
 * v12.0.3 «صلوات خاصه امام رضا (ع)» reminder: two daily times (default 08:00 and 20:00), each editable and switchable
 * (sal.t0/sal.t1 minutes, sal.on0/sal.on1), master switch sal.on. At each time: a notification with the text (SalawatText, source
 * Mafatih al-Jinan) and — if the user picked his own recording («انتخاب فایل صوتی از گوشی») — playback through the alarm stream.
 * No recording is bundled: there is no licensed 320 kbps file and none is faked or upsampled.
 */
object Salawat {
    fun time(s: Settings, slot: Int) = s.kv.int("sal.t$slot", if (slot == 0) 8 * 60 else 20 * 60).coerceIn(0, 1439)
    fun slotOn(s: Settings, slot: Int) = s.kv.bool("sal.on$slot", true)
    /** Next (time, slot) from [now], or null when off. */
    fun next(s: Settings, now: Long): Pair<Long, Int>? {
        if (!s.kv.bool("sal.on", false)) return null
        val z = Alerts.zone(s); val today = ir.nojum.calendar.core.AppTime.localDateTime(System.currentTimeMillis(), z).toLocalDate()
        var best: Pair<Long, Int>? = null
        for (d in 0..1) for (slot in 0..1) { if (!slotOn(s, slot)) continue; val m = time(s, slot)
            val at = today.plusDays(d.toLong()).atTime(m / 60, m % 60).atZone(z).toInstant().toEpochMilli()
            if (at > now + 1000 && (best == null || at < best.first)) best = at to slot }
        return best
    }
    fun fire(ctx: Context, s: Settings, at: Long, slot: Int) {
        if (!s.kv.bool("sal.on", false)) return
        Alerts.postT(ctx, Alerts.ID_SAL, NotifTypes.Msg("salawat", SalawatText.TITLE, "صلوات", "", SalawatText.ARABIC, "", SalawatText.SOURCE_TAG, at))   // 13.2.2: the title already names the Imam
        val f = ir.nojum.calendar.gfx.ui.Notif13.salawatFile(s.kv)
        if (f != null) AdhanService.startFile(ctx, SalawatText.TITLE, "پخش صوت انتخابی شما", f)
    }
}

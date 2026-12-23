package ir.nojum.calendar.gfx.ui

/** v12.0.3 «نوار وضعیت» model shared by the settings page (preview) and the app (StatusItems). */
object StatusBar {
    val NAMES = listOf("روز شمسی", "روز قمری", "روز میلادی", "روز هفته")
    val KEYS = listOf("sb.j", "sb.h", "sb.g", "sb.w")
    /** Enabled items in their fixed order; never empty (شمسی when everything is off — the date notification needs an icon). */
    fun enabled(kv: KV): List<Int> = (0..3).filter { kv.bool(KEYS[it], it == 0) }.ifEmpty { listOf(0) }
    /** v13.1.6 settings gate: the main icon's day number follows «عدد نوار وضعیت» (notif.iconCal 0 Jalali · 1 Hijri · 2 Gregorian),
     *  which used to reach only the retired artwork notification. Unset = Jalali, as before. */
    fun mainKind(kv: KV): Int { val k = enabled(kv).first(); return if (k == 0) kv.int("notif.iconCal", 0).coerceIn(0, 2) else k }
    /** Weekday text icon: the shortest form that stays legible in a 24 dp icon (verified by renders, v12shots/v1203/status_*.png).
     *  The full words («شنبه»، «چهارشنبه») are not legible at status-bar size, so the short forms are always used. */
    // «۱ش» renders like «اش» in Vazirmatn (the Persian one looks like alef at icon size), so the standard one-letter
    // Persian calendar abbreviations are used: ش ی د س چ پ ج
    val WEEK_SHORT = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
    fun weekdayShort(wd: Int) = WEEK_SHORT[wd.coerceIn(0, 6)]
}

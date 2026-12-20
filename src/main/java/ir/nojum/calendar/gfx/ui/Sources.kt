package ir.nojum.calendar.gfx.ui

/**
 * v13.1 «نمایش منبع‌ها»: one global switch plus one per area for the source / attribution lines («مکارم الأخلاق ج۱ ص۴۷۴ · تفسیر
 * سنتی …», «تفسیر سنتی · نجوم احکامی (التفهیم)», «محاسبه‌ی ساعات نابرابر»). Only the DISPLAY is switched — the source data stays.
 * Areas: notif (daily notification, default off — it is a secondary line there), alerts (hour / qamar / sa'd alerts), home, pages.
 */
object Sources {
    val AREAS = listOf("notif" to "اعلان روزانه", "alerts" to "اعلان‌های هشدار (ساعت، قمر در عقرب، سعد و نحس)", "home" to "صفحه‌ی امروز", "pages" to "صفحه‌های ابزار")
    fun def(area: String) = area != "notif"
    fun on(kv: KV, area: String): Boolean = kv.bool("src.show", true) && kv.bool("src.$area", def(area))
    /** The settings host sets this so FW pages can ask without a KV at hand. */
    @Volatile @JvmStatic var kv: KV? = null
    fun on(area: String): Boolean = kv?.let { on(it, area) } ?: def(area)
}

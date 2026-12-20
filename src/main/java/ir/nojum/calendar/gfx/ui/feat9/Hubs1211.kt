package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.*

/** v12.0.11 (bug 28): related tools merged behind one tile each. Every original page stays reachable (same ids, deep links,
 *  search) — the hub only replaces several neighbouring tiles in «ابزارها» with one. */
object Hubs1211 {
    class Hub(val id: String, val title: String, val sub: String, val icon: String, val items: List<Triple<String, String, String>>)
    val hubs = listOf(
        Hub("hub-calendars", "تقویم‌های جهان و کهن", "۱۷ گاه‌شماری، جهان، کهن، کنار هم", "globe", listOf(
            Triple("calviews", "همه‌ی تقویم‌ها", "روز، هفته، ماه، سال، دهه و سده در ۱۷ گاه‌شماری"),
            Triple("sidebyside", "تقویم‌ها کنار هم", "شمسی، قمری و میلادی هم‌زمان"),
            Triple("world-cal", "تقویم‌های جهان", "عبری، چینی، هندی، اتیوپیایی و…"),
            Triple("ancient", "تقویم‌های کهن", "زرتشتی، شاهنشاهی، ملکی، یزدگردی"))),
        Hub("hub-datecalc", "محاسبه‌ی سن و فاصله‌ی تاریخ", "سن دقیق، کبیسه، سه تاریخ، سن‌های قانونی", "calendar", listOf(
            Triple("callab", "سن دقیق، اختلاف تاریخ و کبیسه", "تا ثانیه · حیوان سال · نام ماه‌ها"),
            Triple("diff3", "اختلاف سه تاریخ", "فاصله‌ها با خط زمان"),
            Triple("agecalc", "سن‌های قانونی", "پیش‌دبستانی تا دوازدهم، سربازی، گواهینامه"))),
        Hub("hub-datefmt", "قالب تاریخ و ساعت", "قالب هر تقویم، اعلان، نوار وضعیت و ویجت", "font", listOf(
            Triple("calfmt", "قالب هر تقویم", "نام روزها و ماه‌ها، ۱۲/۲۴ ساعته"),
            Triple("datetpl", "قالب اعلان و ویجت", "اعلان تاریخ، نوار وضعیت و ویجت‌ها با پیش‌نمایش"))),
    )
    fun install() { for (h in hubs) Index9.reg(Index9.F(h.id, h.title, h.sub, h.icon) { HubPage(h).page(it) }) }
    class HubPage(val h: Hub) : FPage() {
        override fun content(app: NojumApp): List<Node> {
            val out = ArrayList<Node>()
            out += FW.hero(h.title, h.sub, h.icon, Theme.accent)
            for ((id, t, sub) in h.items) out += GlassCard(ListItem(t, sub, h.icon, Theme.accent, chevron = true) { app.openFeature(id) }, pad = 8f)
            return out
        }
    }
}

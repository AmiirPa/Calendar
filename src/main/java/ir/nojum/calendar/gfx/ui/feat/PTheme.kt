package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.gfx.ui.*
import kotlin.math.*

/**
 * «ظاهر و خوانایی» (route "theme", formerly the colour studio). Since the minimal pass the app has ONE look, so the old studio
 * (preset skins, HSV accent wheel, nebula colours, star density, Material You) is gone with the designs it chose between. The route
 * stays and holds the appearance settings that still change something real: light / dark / follow the phone, high contrast,
 * bottom-menu look («سبک منوی پایین», eight real BottomNav looks: four opaque, four glass), spacing density, text size and weight — each applied at once and shown in the live preview at the top.
 */
object ThemePage : FPage() {
    override fun content(app: NojumApp): List<Node> {
        val s = app.s; val kv = s.kv; val out = ArrayList<Node>()
        out += FW.card(FW.title("پیش‌نمایش", "همین حالا با تنظیمات زیر"), Custom(132f) { g, w, h ->
            val m = M3.c
            g.exact { e ->
                e.text("۲۸", w - 8f, 44f, M3.T.DISPLAY_L, m.onSurface, 1, 3)
                val x = w - 8f - e.textWidth("۲۸", M3.T.DISPLAY_L, 3) - 16f
                e.text("پنجشنبه ۲۸ آبان ۱۴۰۵", x, 30f, M3.T.TITLE_M, m.onSurface, 1, 3)
                e.text("۹ جمادی‌الثانی ۱۴۴۸", x, 56f, M3.T.BODY_M, m.onSurfaceVariant, 1, 0)
                e.rect(0f, 84f, w, 1f, m.outlineVariant)
                e.text("روز تعطیل", w - 8f, 108f, M3.T.BODY_M, m.holiday, 1, 3)
                e.text("رنگ تأکید", w / 2, 108f, M3.T.BODY_M, m.primary, 0, 3)
                e.text("توضیح", 8f, 108f, M3.T.BODY_M, Theme.TEXT3, -1, 0)
            }
        })
        out += FW.card(FW.title("روشن و تیره"),
            SelChips(listOf("مطابق گوشی", "روشن", "تیره"), kv.int("ui.mode", 0)) { kv.put("ui.mode", it); app.restyle(); app.host.refreshNotification(); refresh() },
            ListItem("کنتراست بالا", "متن‌های کم‌رنگ هم‌رنگ متن اصلی و خط‌ها پررنگ‌تر", "eye", trailing = Switch(kv.bool("ui.hiContrast", false)) { kv.put("ui.hiContrast", it); app.restyle(); app.host.refreshNotification(); refresh() }))
        out += FW.card(FW.title("سبک منوی پایین", "همان زبانه‌ها با همان نماد و نام؛ فقط شکل نوار عوض می‌شود"),
            SelChips(BottomNav.STYLES, s.navStyle) { s.navStyle = it; app.restyle(); refresh() })
        out += FW.card(FW.title("تراکم", "فاصله‌ی میان کارت‌ها و بخش‌ها"),
            SelChips(listOf("فشرده", "معمولی", "باز"), kv.int("ui.density", 1).coerceIn(0, 2)) { kv.put("ui.density", it); app.restyle(); refresh() })
        out += FW.card(FW.title("اندازه‌ی متن"),
            Slider(s.fontScale, 0.8f, 1.5f, 0.05f, format = { Fa.d((it * 100).roundToInt()) + "٪" }) { s.fontScale = it; Theme.fontScale = it; app.restyle(); refresh() },
            FW.title("وزن قلم"),
            SelChips(listOf("نازک‌تر", "معمولی", "پررنگ‌تر"), (s.fontWeightShift + 1).coerceIn(0, 2)) { s.fontWeightShift = it - 1; app.restyle(); refresh() })
        out += FW.note("برنامه یک ظاهر مینیمال دارد: یک رنگ تأکید، رنگ قرمز فقط برای تعطیلی، سطح‌های تخت و خط‌های نازک. پوسته‌ها و رنگ‌های قدیمی حذف شده‌اند.", 1)
        return out
    }
}

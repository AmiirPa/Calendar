package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.cal.Jalali
import ir.nojum.calendar.gfx.ui.*

object CountdownPage : FPage() {
    private var app: NojumApp? by Weak()   // review M6: weak (no Activity leak)
    private val COLS = intArrayOf(0xFF7C9CFF.toInt(), 0xFFFF5C6E.toInt(), 0xFF5CF29A.toInt(), 0xFFFFB84A.toInt(), 0xFFBA68C8.toInt(), 0xFF4FC3F7.toInt())
    private val KIND = listOf("روزشمار", "تولد و سالگرد", "دوره (مثل سربازی)")
    // editor state
    private var editing = false; private var eTitle = ""; private var eKind = 0; private var eStart = 0; private var eTarget = 0; private var eCol = 0
    override fun onOpen(app: NojumApp) { this.app = app }
    override fun content(app: NojumApp): List<Node> {
        this.app = app; val kv = app.s.kv; val today = FT.todayJdn()
        val out = ArrayList<Node>()
        val items = Personal.items(kv).sortedBy { Personal.daysLeft(it, today) }
        if (editing) return editor(app, today)
        out += FW.pills(listOf("روزشمار تازه" to { startEdit(0, today) }, "تولد تازه" to { startEdit(1, today) }, "دوره‌ی تازه" to { startEdit(2, today) }))
        out += FW.card(FW.title("پیشنهادها"), FW.pills(listOf(
            "کنکور" to { add(app, "کنکور سراسری", 0, today, nextJalali(today, 2, 10)) },
            "نوروز" to { add(app, "نوروز", 0, today, Jalali.nowruzJdn(Jalali.fromJdn(today).year + 1)) },
            "یلدا" to { add(app, "شب یلدا", 0, today, nextJalali(today, 9, 30)) },
            "پایان سربازی" to { startEdit(2, today); eTitle = "خدمت سربازی"; eTarget = today + 630; refresh() })))
        if (items.isEmpty()) out += FW.card(FW.note("هنوز روزشماری نساخته‌اید. کنکور، پایان خدمت، تولد عزیزان یا هر تاریخ مهمی را اضافه کنید تا روزهای باقی‌مانده را ببینید و یادآور بگیرید.", 1))
        for (it in items) out += itemCard(app, it, today)
        return out
    }
    private fun nextJalali(today: Int, m: Int, d: Int): Int { var y = Jalali.fromJdn(today).year; var j = Jalali.toJdn(y, m, d); if (j < today) j = Jalali.toJdn(y + 1, m, d); return j }
    private fun add(app: NojumApp, t: String, k: Int, s: Int, e: Int) { val kv = app.s.kv; Personal.saveItems(kv, Personal.items(kv) + Personal.Item(System.currentTimeMillis(), t, k, s, e, COLS[Personal.items(kv).size % COLS.size], true)); app.host.rescheduleAlerts(); refresh() }
    private fun startEdit(k: Int, today: Int) { editing = true; eKind = k; eTitle = ""; eStart = today; eTarget = if (k == 1) today - 365 * 20 else today + 30; eCol = (System.currentTimeMillis() % COLS.size).toInt(); refresh() }
    private fun editor(app: NojumApp, today: Int): List<Node> {
        val js = Jalali.fromJdn(eStart); val jt = Jalali.fromJdn(eTarget)
        return listOf(FW.card(listOfNotNull(
            FW.title("${KIND[eKind]} تازه"),
            SelChips(KIND, eKind) { eKind = it; refresh() },
            FField("عنوان (مثلاً تولد مادر)", eTitle, FInput.FA, "font", app) { eTitle = it },
            if (eKind == 2) FW.field("تاریخ شروع", FT.jLong(eStart), "calendar") { FPick.date(app, "شروع", 0, js.year, js.month, js.day) { y, m, d -> eStart = Jalali.toJdn(y, m, clampDay(d, Jalali.monthLength(y, m))); refresh() } } else null,
            FW.field(if (eKind == 1) "تاریخ تولد" else if (eKind == 2) "تاریخ پایان" else "تاریخ هدف", FT.jLong(eTarget), "calendar", Theme.accent2) {
                FPick.date(app, "تاریخ", 0, jt.year, jt.month, jt.day) { y, m, d -> eTarget = Jalali.toJdn(y, m, clampDay(d, Jalali.monthLength(y, m))); refresh() } },
            SelChips(listOf("آبی", "قرمز", "سبز", "نارنجی", "بنفش", "فیروزه‌ای"), eCol, COLS[eCol]) { eCol = it; refresh() },
            Row(listOf(Button("ذخیره", "check") {
                if (eTitle.isBlank()) { app.toast("یک عنوان بنویسید"); return@Button }
                val kv = app.s.kv; Personal.saveItems(kv, Personal.items(kv) + Personal.Item(System.currentTimeMillis(), eTitle.trim(), eKind, eStart, eTarget, COLS[eCol], true))
                editing = false; app.host.rescheduleAlerts(); refresh() }, Button("انصراف", null, false) { editing = false; refresh() }), gap = 10f))))
    }
    private fun itemCard(app: NojumApp, it: Personal.Item, today: Int): Node {
        val left = Personal.daysLeft(it, today)
        val next = if (it.kind == 1) Personal.nextYearly(it.targetJdn, today) else it.targetJdn
        return GlassCard(Custom(132f, onTap = {
            Feat.showDialog(app, Dialog(it.title, Label("${FT.jLong(next)}", 14f, Theme.TEXT2), listOf(
                (if (it.remind) "خاموش کردن یادآور" else "روشن کردن یادآور") to { val kv = app.s.kv; Personal.saveItems(kv, Personal.items(kv).map { x -> if (x.id == it.id) Personal.Item(x.id, x.title, x.kind, x.startJdn, x.targetJdn, x.color, !x.remind) else x }); app.host.rescheduleAlerts(); refresh() },
                "حذف" to { val kv = app.s.kv; Personal.saveItems(kv, Personal.items(kv).filter { x -> x.id != it.id }); refresh() }, "بستن" to {})))
        }) { g, w, h ->
            val c = it.color
            g.radial(60f, h / 2, 70f, intArrayOf(C.a(c, .3f), C.a(c, 0f)))
            val big = when { left == 0 && it.kind == 1 -> "امروز!"; left < 0 -> "+${Fa.d(-left)}"; else -> Fa.d(left) }
            g.glowText(big, 60f, h / 2 - 10f, if (big.length > 4) 26f else 36f, Theme.TEXT, C.a(c, .8f), 14f, 0, 2)
            g.text(if (left < 0) "روز گذشته" else "روز مانده", 60f, h / 2 + 24f, 11.5f, Theme.TEXT2, 0, 0)
            g.text(it.title, w - 4f, 24f, 17f, Theme.TEXT, 1, 2)
            val sub = when (it.kind) { 1 -> "${FT.jNoYear(next)} · ${Fa.d(Personal.age(it, today))} سالگی · ${Fa.weekdays[Personal.weekday(next)]}"; else -> FT.jLong(it.targetJdn) }
            g.text(sub, w - 4f, 52f, 12f, Theme.TEXT2, 1, 0)
            if (it.kind == 2) {
                val tot = (it.targetJdn - it.startJdn).coerceAtLeast(1); val done = ((today - it.startJdn).toFloat() / tot).coerceIn(0f, 1f)
                g.rrect(130f, 78f, w - 134f, 10f, 5f, 0x22FFFFFF); g.gradRRect(w - 4f - (w - 134f) * done, 78f, (w - 134f) * done, 10f, 5f, w - 4f, 0f, 130f, 0f, intArrayOf(c, C.mix(c, -1, .4f)))
                g.text("${Fa.d((done * 100).toInt())}٪ گذشته · ${Fa.d((today - it.startJdn).coerceAtLeast(0))} از ${Fa.d(tot)} روز", w - 4f, 106f, 11.5f, Theme.TEXT3, 1, 0)
            } else {
                val wk = left / 7; val mo = left / 30
                g.text(if (left > 0) "≈ ${Fa.d(wk)} هفته · ${Fa.d(mo)} ماه · ${FT.group(left.toLong() * 24)} ساعت" else "", w - 4f, 82f, 11.5f, Theme.TEXT3, 1, 0)
                g.text(if (it.remind) "🔔 یادآور روشن" else "یادآور خاموش", w - 4f, 108f, 11f, if (it.remind) c else Theme.TEXT3, 1, 0)
            }
        }, pad = 12f, glow = it.color)
    }
}

object NotesPage : FPage() {
    private var app: NojumApp? by Weak()   // review M6: weak (no Activity leak)
    private var editId = 0L; private var eTitle = ""; private var eBody = ""; private var eCol = 0; private var q = ""
    private val COLS = intArrayOf(0xFF7C9CFF.toInt(), 0xFFFFD54F.toInt(), 0xFF5CF29A.toInt(), 0xFFFF8A65.toInt(), 0xFFBA68C8.toInt(), 0xFFE0E0E0.toInt())
    override fun onOpen(app: NojumApp) { this.app = app }
    override fun content(app: NojumApp): List<Node> {
        this.app = app; val kv = app.s.kv
        val out = ArrayList<Node>()
        if (editId != 0L) {
            out += FW.card(FW.title(if (Personal.notes(kv).any { it.id == editId }) "ویرایش یادداشت" else "یادداشت تازه"),
                FField("عنوان", eTitle, FInput.FA, "font", app) { eTitle = it },
                FField("متن یادداشت…", eBody, FInput.FA, "book", app) { eBody = it; refresh() },
                Label(eBody.ifEmpty { "(متن خالی)" }, 14f, Theme.TEXT2),
                SelChips(listOf("آبی", "زرد", "سبز", "نارنجی", "بنفش", "خاکستری"), eCol, COLS[eCol]) { eCol = it; refresh() },
                Row(listOf(Button("ذخیره", "check") {
                    val l = Personal.notes(kv).filter { it.id != editId }
                    val old = Personal.notes(kv).firstOrNull { it.id == editId }
                    if (eTitle.isNotBlank() || eBody.isNotBlank()) Personal.saveNotes(kv, listOf(Personal.Note(editId, old?.pinned ?: false, COLS[eCol], System.currentTimeMillis(), eTitle.trim(), eBody.trim())) + l)
                    editId = 0L; refresh() }, Button("انصراف", null, false) { editId = 0L; refresh() }), gap = 10f))
            return out
        }
        out += FW.pills(listOf("یادداشت تازه" to { editId = System.currentTimeMillis(); eTitle = ""; eBody = ""; eCol = 0; refresh() }))
        out += FField("جست‌وجو در یادداشت‌ها", q, FInput.FA, "eye", app) { q = it; refresh() }
        val notes = Personal.notes(kv).filter { q.isBlank() || it.title.contains(q) || it.body.contains(q) }.sortedWith(compareBy({ !it.pinned }, { -it.time }))
        if (notes.isEmpty()) out += FW.card(FW.note("یادداشتی نیست. هر چیزی را یادداشت کنید: کارهای روز، ایده‌ها، خرید، نذر و…", 1))
        for (n in notes) {
            val t = FT.zdt(n.time)
            out += GlassCard(Column(arrayListOf(
                Custom(26f) { g, w, h -> g.circle(w - 6f, h / 2, 5f, n.color); g.text((if (n.pinned) "📌 " else "") + n.title.ifEmpty { "بدون عنوان" }, w - 18f, h / 2, 16f, Theme.TEXT, 1, 2)
                    g.text("${FT.jShort(FT.jdnOf(n.time))} ${Fa.time(t.hour, t.minute)}", 0f, h / 2, 10.5f, Theme.TEXT3, -1, 0) },
                Label(n.body, 13.5f, Theme.TEXT2),
                FW.pills(listOf("ویرایش" to { editId = n.id; eTitle = n.title; eBody = n.body; eCol = COLS.indexOf(n.color).coerceAtLeast(0); refresh() },
                    (if (n.pinned) "برداشتن سنجاق" else "سنجاق") to { Personal.saveNotes(kv, Personal.notes(kv).map { if (it.id == n.id) Personal.Note(it.id, !it.pinned, it.color, it.time, it.title, it.body) else it }); refresh() },
                    "حذف" to { Personal.saveNotes(kv, Personal.notes(kv).filter { it.id != n.id }); refresh() }), n.color)), gap = 8f), pad = 14f, glow = n.color)
        }
        return out
    }
}

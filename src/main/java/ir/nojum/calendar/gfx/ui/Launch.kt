package ir.nojum.calendar.gfx.ui

/**
 * v13.1.2: what a cold start may do on its own. The owner asked that NOTHING pops up when the app opens: no «انتقال از نسخه‌ی
 * قبلی» sheet, no «حالت ساده» offer, no place confirmation, no what's-new, no permission request. Those features stay where the
 * user looks for them: «حالت ساده» is the first row of Settings, restore/migration is under Settings › پشتیبان, the place can be
 * confirmed from a quiet card at the top of Settings, and notification permission is requested only when the user turns on a
 * feature that posts notifications.
 *
 * [coldStart] does the silent bookkeeping (marking an inherited automatic place as unconfirmed) and returns
 * the list of dialogs the launch is allowed to show, which is always empty. test/v13/launch_gate.sh checks this for a fresh
 * install and for upgrades from VC 1220 and 1311, and statically checks that MainActivity's start path opens no dialog.
 */
object LaunchPolicy {
    /** [has] = the key exists in storage; [phoneZone] = the phone's time-zone id. Returns the dialogs to show (none). */
    fun coldStart(kv: KV, has: (String) -> Boolean, @Suppress("UNUSED_PARAMETER") phoneZone: String): List<String> {
        if (!kv.bool("first.perms.asked", false)) {
            kv.put("first.perms.asked", true)
            // the launch sheets of 13.1.1 are marked as handled so no later version ever shows them again
            kv.put("migrate.offered", true); kv.put("simple.offered", true)
            // v13.1.5: a fresh install has NO place (no built-in city, no zone written): the calendar day follows the phone's zone and
            // Home / Settings show a quiet, skippable «شهر خود را انتخاب کنید» card (NoCity.firstRunCard) — never a dialog
            kv.put("mig.1311.place", true)
        } else {
            kv.put("migrate.offered", true); kv.put("simple.offered", true)
            if (!kv.bool("mig.1311.place", false)) {
                kv.put("mig.1311.place", true)
                // an upgrade whose place an older version set automatically: never reset silently, never asked with a dialog —
                // the previous place is remembered (place.prev.*) and Settings offers to confirm it or pick another
                if (!kv.bool("place.manual", false) && (has("place.name") || has("place.prev.name") || kv.bool("mig.1310.place", false))) {
                    if (!has("place.prev.name")) {
                        val s = Settings(kv)
                        kv.put("place.prev.name", s.placeName); kv.put("place.prev.lat", s.lat); kv.put("place.prev.lon", s.lon)
                        kv.put("place.prev.tz", kv.str("place.tz", "")); kv.put("place.prev.cc", kv.str("place.cc", "")); kv.put("place.prev.id", kv.str("place.id", "0"))
                    }
                    kv.put("place.unconfirmed", true)
                }
            }
        }
        return emptyList()
    }

    /** Quiet card for the top of Settings while the place is unconfirmed (never a dialog). */
    fun placeCard(app: NojumApp): Node? {
        val kv = app.s.kv
        if (!kv.bool("place.unconfirmed", false) || !app.s.hasPlace) return null
        val name = app.s.placeName; val prev = kv.str("place.prev.name", "")
        val items = arrayListOf<Node>(ListItem("مکان برنامه: $name", "اوقات شرعی، اذان و منطقه‌ی زمانی بر اساس این مکان حساب می‌شوند. اگر درست است تأیید کنید.", "pin", Theme.accent),
            Row(listOf(Button("تأیید «$name»", "check", filled = true) { kv.put("place.manual", true); kv.put("place.unconfirmed", false); app.rebuild() },
                Button("انتخاب مکان", "pin", filled = false) { kv.put("place.unconfirmed", false); openOr(app, "places", "مکان") }), gap = 10f))
        val pLat = kv.float("place.prev.lat", Float.NaN); val pLon = kv.float("place.prev.lon", Float.NaN)
        if (prev.isNotEmpty() && prev != name && !pLat.isNaN() && !pLon.isNaN()) items += Button("بازگرداندن «$prev»", "back", filled = false) {
            kv.put("place.name", prev); kv.put("place.lat", pLat); kv.put("place.lon", pLon)
            kv.put("place.tz", kv.str("place.prev.tz", "")); kv.put("place.cc", kv.str("place.prev.cc", "")); kv.put("place.id", kv.str("place.prev.id", "0"))
            kv.put("place.manual", true); kv.put("place.unconfirmed", false); app.restyle(); app.host.refreshNotification(); app.host.rescheduleAlerts() }
        return GlassCard(Column(items, gap = 10f), pad = 14f)
    }
}

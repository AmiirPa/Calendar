package ir.nojum.calendar.gfx.ui

/**
 * v13.1.5 — no default city (owner: «شهر پیش‌فرض نباشد؛ تهران هیچ‌جا نباشد؛ بعد از اولین اجرا خودم انتخاب می‌کنم»).
 *
 * The app ships with NO place. Until the user picks one ([Settings.hasPlace] false):
 *  - nothing location-based is computed or shown (prayer times, adhan, sunrise/sunset, qibla, weather, rise/set, planetary hours,
 *    local sky): each such view shows the honest empty state [TITLE] with a tap that opens the city picker («places»);
 *  - adhan / astronomical alarms are not scheduled and widgets / the notification show no city name and no location-based value;
 *  - the date, calendars and occasions work normally (their day follows the device time zone).
 * Home and Settings carry a quiet, skippable «شهر خود را انتخاب کنید» card after the first launch (never a dialog — test/v13/launch_gate).
 */
object NoCity {
    const val TITLE = "شهر را انتخاب کنید"
    const val SUB = "این بخش به شهر شما نیاز دارد. تا شهری انتخاب نشود، عددی برای آن نشان داده نمی‌شود."

    @JvmStatic fun has(s: Settings?): Boolean {
        if (s == null) return false
        val lat = s.lat; val lon = s.lon
        return s.placeName.isNotEmpty() && !lat.isNaN() && !lon.isNaN() && lat in -90f..90f && lon in -180f..180f
    }
    @JvmStatic fun has(lat: Double, lon: Double): Boolean = !lat.isNaN() && !lon.isNaN()

    /** Set by the feature layer (PlaceStore.current) when a page reads the place while none is chosen; [NojumApp] then shows the
     *  empty state for that page instead of numbers for a place the user never picked. */
    @Volatile @JvmStatic var touched = false

    /** Feature pages that are about the user's place: they show the empty state while no city is chosen (also detected through
     *  [touched]). */
    val PAGES = setOf("prayer", "qibla", "hours", "weather", "sky", "adhan", "astrolabe", "sunscene", "prayer2", "skyday", "compass6",
        "hourwheel", "natal6", "sea", "planetarium", "shari-exact", "sunmoon-charts", "night-altaz", "shrines", "v121-today",
        "v121-observe", "v121-planner", "v121-iss")
    /** Pages that read the place but handle «no city» themselves (the picker, settings that hold manual coordinates, …). */
    val SELF = setOf("places", "prayerset", "aod", "notifs", "notif6", "online", "worldclock", "settings", "appearance", "diagnostics")

    /** Content of a location page while no city is chosen. */
    fun page(app: NojumApp, what: String): MutableList<Node> = arrayListOf(card(app, what))

    /** Empty-state card: «شهر را انتخاب کنید» + why + one tap to the city picker. */
    fun card(app: NojumApp, what: String = ""): Node = GlassCard(Column(arrayListOf<Node>(
        ListItem(TITLE, if (what.isEmpty()) SUB else "$what به شهر شما نیاز دارد. تا شهری انتخاب نشود، عددی برای آن نشان داده نمی‌شود.", "pin", Theme.accent),
        Button("انتخاب شهر", "pin", filled = true) { openOr(app, "places", "انتخاب مکان") }), gap = 10f), pad = 14f, onTap = { openOr(app, "places", "انتخاب مکان") })

    /** A one-line empty row for compact cards (home prayer strip, settings row). */
    fun row(app: NojumApp, what: String): Node = ListItem(TITLE, "$what پس از انتخاب شهر نمایش داده می‌شود", "pin", Theme.accent, chevron = true) { openOr(app, "places", "انتخاب مکان") }

    /** First-run offer (Home / Settings): search + «مکان من» (GPS, asks for the permission only on that tap) + «بعداً». Never a dialog. */
    fun firstRunCard(app: NojumApp): Node? {
        val kv = app.s.kv
        if (has(app.s) || kv.bool("city.offer.skipped", false)) return null
        return GlassCard(Column(arrayListOf<Node>(
            ListItem("شهر خود را انتخاب کنید", "برای اوقات شرعی، اذان، طلوع و غروب، قبله و آب‌وهوا. تقویم و مناسبت‌ها بدون شهر هم کار می‌کنند.", "pin", Theme.accent),
            Row(listOf(Button("جست‌وجوی شهر", "pin", filled = true) { openOr(app, "places", "انتخاب مکان") },
                Button("مکان من", "pin", filled = false) { app.host.action("askLocation") }), gap = 10f),
            Button("بعداً", null, filled = false, fh = 40f) { kv.put("city.offer.skipped", true); app.rebuild() }), gap = 10f), pad = 14f)
    }

    /** Canvas empty state (widgets, notification art, home cards drawn on a canvas): «شهر را انتخاب کنید», centred in the box. */
    fun paint(g: G2, x: Float, y: Float, w: Float, h: Float, color: Int = Theme.TEXT2, size: Float = 13f) {
        g.text(TITLE, x + w / 2, y + h / 2, size.coerceAtMost(h * .5f).coerceAtLeast(9f), color, 0, 1)
    }
}

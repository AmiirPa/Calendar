package ir.nojum.calendar.gfx.ui

/**
 * v12.0.9 export bridge between the pure-G2 UI and the Android host (app/MainActivity + app/ShareProvider):
 *  shareImage → the host renders [draw] into a Bitmap with AndroidG2 and shares it as PNG (R0273 day as image, R0909 photo-with-text);
 *  sharePdf → android.graphics.pdf.PdfDocument, one A4 page (595×842 pt) per lambda in [pages] (R0273/R1419/R0247);
 *  pickPhoto → ACTION_OPEN_DOCUMENT (any image type), copied to filesDir/phototext.jpg → [photo];
 *  calendarInsert → CalendarContract.Events + Reminders into a writable phone calendar (needs WRITE_CALENDAR; R0823/R1632).
 * The JVM test harness renders the same lambdas with AwtG2 (test/v12/Export1209.kt).
 */
object Export12 {
    class Ev(val title: String, val desc: String, val beginMs: Long, val endMs: Long, val allDay: Boolean, val reminderMin: Int = -1)
    @Volatile var draw: ((G2, Float, Float) -> Unit)? = null
    @Volatile var w = 360f; @Volatile var h = 640f; @Volatile var name = "nojum"
    @Volatile var pages: List<(G2, Float, Float) -> Unit> = emptyList()
    @Volatile var events: List<Ev> = emptyList()
    /** Absolute path of the photo the user picked (empty = none). Set by the host. */
    @Volatile var photo: String = ""
    /** Result line of the last calendar insert, written by the host (shown on the page). */
    @Volatile var calResult: String = ""
    const val A4W = 595f; const val A4H = 842f

    fun shareImage(app: NojumApp, w: Float, h: Float, name: String, d: (G2, Float, Float) -> Unit): Boolean { draw = d; this.w = w; this.h = h; this.name = name; return app.host.action("shareImage", name) }
    fun sharePdf(app: NojumApp, name: String, p: List<(G2, Float, Float) -> Unit>): Boolean { pages = p; this.name = name; return app.host.action("sharePdf", name) }
    fun pickPhoto(app: NojumApp): Boolean = app.host.action("pickPhoto", "")
    fun calendarInsert(app: NojumApp, ev: List<Ev>): Boolean { events = ev; calResult = ""; return app.host.action("calInsert", "") }
}

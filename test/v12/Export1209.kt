package ir.nojum.calendar.test.v12

import ir.nojum.calendar.gfx.ui.feat9.ShareStudio
import ir.nojum.calendar.gfx.ui.feat.PlaceStore
import ir.nojum.calendar.test.f.AwtG2
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** v12.0.9: renders the export lambdas (day image 3 styles, photo-with-text without photo, month PDF pages) with AwtG2 → v12shots/v1209/export/. */
fun main(args: Array<String>) {
    val o = File((System.getenv("NJ_ROOT") ?: ".") + "/v12shots/v1209/export"); o.mkdirs()
    fun out(name: String, w: Float, h: Float, sc: Float, d: (ir.nojum.calendar.gfx.ui.G2, Float, Float) -> Unit) {
        val img = BufferedImage((w * sc).toInt(), (h * sc).toInt(), BufferedImage.TYPE_INT_ARGB); val g = AwtG2(img, sc); d(g, w, h); ImageIO.write(img, "png", File(o, "$name.png")); println("wrote $name") }
    val t = ShareStudio.today(); val place = PlaceStore.current.name
    for (st in 0..2) out("day_style$st", 360f, 640f, 2f, ShareStudio.dayCard(t, place, st))
    out("photo_text", 360f, 450f, 2f, ShareStudio.photoCard(t))
    val j = ir.nojum.calendar.cal.Jalali.fromJdn(ir.nojum.calendar.gfx.ui.feat.FT.todayJdn())
    ShareStudio.monthPdf(j.year, j.month).forEachIndexed { i, p -> out("pdf_p${i + 1}", 595f, 842f, 1.5f, p) }
}

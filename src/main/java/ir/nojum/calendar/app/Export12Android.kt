package ir.nojum.calendar.app

import android.Manifest
import android.app.Activity
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.CalendarContract
import android.provider.OpenableColumns
import android.util.Log
import ir.nojum.calendar.gfx.ui.Export12
import java.io.File

/** Read-only provider for files in cacheDir/share (no AndroidX FileProvider in this Gradle-less build). Authority = "<package>.share". */
class ShareProvider : ContentProvider() {
    override fun onCreate() = true
    private fun file(uri: Uri): File { val dir = File(context!!.cacheDir, "share"); val f = File(dir, uri.lastPathSegment ?: "x"); require(f.canonicalPath.startsWith(dir.canonicalPath)); return f }
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor = ParcelFileDescriptor.open(file(uri), ParcelFileDescriptor.MODE_READ_ONLY)
    override fun getType(uri: Uri): String = if (uri.lastPathSegment?.endsWith(".pdf") == true) "application/pdf" else "image/png"
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val f = file(uri); val c = MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)); c.addRow(arrayOf<Any>(f.name, f.length())); return c }
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}

object Export12Android {
    const val REQ_PHOTO = 71; const val REQ_CAL = 72

    private fun shareFile(a: Activity, f: File, mime: String) {
        val u = Uri.parse("content://${a.packageName}.share/${f.name}")
        a.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "اشتراک / ذخیره"))
    }
    private fun outFile(a: Activity, ext: String): File { val d = File(a.cacheDir, "share"); d.mkdirs(); d.listFiles()?.forEach { it.delete() }
        return File(d, Export12.name.replace(Regex("[^A-Za-z0-9_-]"), "_") + "." + ext) }

    /** PNG at 3× the dp size (1080 px for a 360 dp card). */
    fun shareImage(a: Activity): Boolean {
        val d = Export12.draw ?: return false; val sc = 3f
        val bm = Bitmap.createBitmap((Export12.w * sc).toInt(), (Export12.h * sc).toInt(), Bitmap.Config.ARGB_8888); val cv = Canvas(bm); cv.scale(sc, sc)
        d(AndroidG2(a, cv, sc, Export12.w, Export12.h), Export12.w, Export12.h)
        val f = outFile(a, "png"); f.outputStream().use { bm.compress(Bitmap.CompressFormat.PNG, 100, it) }; bm.recycle()
        shareFile(a, f, "image/png"); return true
    }

    fun sharePdf(a: Activity): Boolean {
        val ps = Export12.pages; if (ps.isEmpty()) return false
        val doc = android.graphics.pdf.PdfDocument()
        ps.forEachIndexed { i, p -> val pg = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(Export12.A4W.toInt(), Export12.A4H.toInt(), i + 1).create())
            p(AndroidG2(a, pg.canvas, 1f, Export12.A4W, Export12.A4H, true), Export12.A4W, Export12.A4H); doc.finishPage(pg) }
        val f = outFile(a, "pdf"); f.outputStream().use { doc.writeTo(it) }; doc.close()
        shareFile(a, f, "application/pdf"); return true
    }

    fun pickPhoto(a: Activity): Boolean { @Suppress("DEPRECATION") a.startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), REQ_PHOTO); return true }
    fun onPhoto(a: Activity, u: Uri) {
        val f = File(a.filesDir, "phototext_${System.currentTimeMillis() % 100000}.img")
        a.filesDir.listFiles()?.filter { it.name.startsWith("phototext_") }?.forEach { it.delete() }
        a.contentResolver.openInputStream(u)?.use { i -> f.outputStream().use { i.copyTo(it) } }
        Export12.photo = f.absolutePath
    }

    /** Inserts [Export12.events] into the first writable, visible phone calendar (primary first), with an alert reminder when reminderMin ≥ 0. */
    fun calInsert(a: Activity): Boolean {
        if (Build.VERSION.SDK_INT >= 23 && a.checkSelfPermission(Manifest.permission.WRITE_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            a.runOnUiThread { a.requestPermissions(arrayOf(Manifest.permission.WRITE_CALENDAR, Manifest.permission.READ_CALENDAR), REQ_CAL) }   // review 1-L8: from the UI thread
            Export12.calResult = "اجازه‌ی تقویم خواسته شد؛ پس از اجازه دوباره بزنید."; return true }
        val cr = a.contentResolver
        var calId = -1L; var calName = ""
        cr.query(CalendarContract.Calendars.CONTENT_URI, arrayOf(CalendarContract.Calendars._ID, CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, CalendarContract.Calendars.IS_PRIMARY),
            "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ? AND ${CalendarContract.Calendars.VISIBLE} = 1", arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString()), null)?.use { c ->
            while (c.moveToNext()) { val prim = c.getInt(2) == 1; if (calId < 0 || prim) { calId = c.getLong(0); calName = c.getString(1) ?: "" }; if (prim) break } }
        if (calId < 0) { Export12.calResult = "هیچ تقویم قابل‌نوشتنی روی گوشی پیدا نشد (یک حساب تقویم اضافه کنید)."; return true }
        var n = 0
        for (e in Export12.events) try {
            val v = ContentValues().apply { put(CalendarContract.Events.CALENDAR_ID, calId); put(CalendarContract.Events.TITLE, e.title); put(CalendarContract.Events.DESCRIPTION, e.desc)
                put(CalendarContract.Events.DTSTART, e.beginMs); put(CalendarContract.Events.DTEND, e.endMs); put(CalendarContract.Events.ALL_DAY, if (e.allDay) 1 else 0)
                put(CalendarContract.Events.EVENT_TIMEZONE, if (e.allDay) "UTC" else java.util.TimeZone.getDefault().id) }
            val id = cr.insert(CalendarContract.Events.CONTENT_URI, v)?.lastPathSegment?.toLongOrNull() ?: continue; n++
            if (e.reminderMin >= 0) cr.insert(CalendarContract.Reminders.CONTENT_URI, ContentValues().apply { put(CalendarContract.Reminders.EVENT_ID, id); put(CalendarContract.Reminders.MINUTES, e.reminderMin); put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT) })
        } catch (t: Throwable) { Log.w(NjApp.TAG, "cal insert", t) }
        Export12.calResult = "${ir.nojum.calendar.gfx.ui.Fa.d(n)} رویداد به تقویم «$calName» افزوده شد."; return true
    }
}

package ir.nojum.calendar.app

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import ir.nojum.calendar.places.SqlBackend
import java.io.File

/**
 * v12: bundled SQLite databases (assets/v12db, .sqlite files). Android cannot open a database inside the APK, so each one is copied once
 * to filesDir/db12 (re-copied when the app's versionCode changes) and opened read-only. The optional full places database
 * (≈ 695 MB) is copied only when the user asks for «همه‌ی آبادی‌های جهان».
 */
class Sql12Android(ctx: Context) : SqlBackend {
    private val app = ctx.applicationContext
    private val dir = File(app.filesDir, "db12").also { it.mkdirs() }
    private val open = HashMap<String, SQLiteDatabase>()
    // v13.2 size: a database may ship NJLZ-packed as «name.lz» (tools/size/njlz_list.txt); it is known and copied under its own name
    private val listed: Set<String> = try { app.assets.list("v12db")?.toSet() ?: emptySet() } catch (_: Throwable) { emptySet() }
    private val shipped: Set<String> = listed.mapTo(HashSet()) { it.removeSuffix(".lz") }
    private val vc: Long = try { val pi = app.packageManager.getPackageInfo(app.packageName, 0); if (android.os.Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong() } catch (_: Throwable) { 0L }
    override fun has(db: String) = db in shipped
    // #91 storage: drop extracted copies of databases this version no longer ships, half-written .part files and SQLite side files
    init { try { if (shipped.isNotEmpty()) dir.listFiles()?.forEach { f -> val base = f.name.removeSuffix(".vc").removeSuffix("-journal").removeSuffix("-wal").removeSuffix("-shm")
        if (f.name.endsWith(".part") || base !in shipped && base != "places.sqlite") f.delete() } } catch (t: Throwable) { Log.w(NjApp.TAG, "db12 cleanup", t) } }
    @Synchronized private fun db(name: String): SQLiteDatabase? {
        open[name]?.let { if (it.isOpen) return it }
        if (name !in shipped) return null
        val f = File(dir, name); val stamp = File(dir, "$name.vc")
        if (!f.exists() || stamp.takeIf { it.exists() }?.readText()?.trim() != vc.toString()) {
            val tmp = File(dir, "$name.part")
            try { (if (name in listed) app.assets.open("v12db/$name") else ir.nojum.calendar.core.Lzma.stream(app.assets.open("v12db/$name.lz")))
                    .use { i -> tmp.outputStream().use { o -> i.copyTo(o, 1 shl 16) } }; f.delete(); tmp.renameTo(f); stamp.writeText(vc.toString()) }
            catch (t: Throwable) { Log.e(NjApp.TAG, "copy $name", t); tmp.delete(); return null }
        }
        return try { SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS).also { open[name] = it } }
        catch (t: Throwable) { Log.e(NjApp.TAG, "open $name", t); null }
    }
    override fun query(db: String, sql: String, args: List<Any?>): List<Array<Any?>> {
        val d = db(db) ?: return emptyList()
        val out = ArrayList<Array<Any?>>()
        try { d.rawQuery(sql, args.map { it?.toString() }.toTypedArray()).use { c ->
            while (c.moveToNext()) out += Array(c.columnCount) { i -> when (c.getType(i)) { Cursor.FIELD_TYPE_NULL -> null; Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i); Cursor.FIELD_TYPE_BLOB -> c.getBlob(i); else -> c.getString(i) } } } }
        catch (t: Throwable) { Log.e(NjApp.TAG, "sql $db", t) }
        return out
    }
}

package ir.nojum.calendar.test.v12

import ir.nojum.calendar.places.SqlBackend
import java.io.File
import java.sql.DriverManager

/** JVM test backend for the bundled SQLite files (sqlite-jdbc), reading straight from nj/assets/v12db. */
class SqlJvm(val dir: String = (System.getenv("NJ_ROOT") ?: ".") + "/assets/v12db") : SqlBackend {
    private val cons = HashMap<String, java.sql.Connection>()
    override fun has(db: String) = File(dir, db).exists()
    @Synchronized override fun query(db: String, sql: String, args: List<Any?>): List<Array<Any?>> {
        val c = cons.getOrPut(db) { DriverManager.getConnection("jdbc:sqlite:file:" + File(dir, db).path + "?mode=ro") }
        c.prepareStatement(sql).use { ps -> args.forEachIndexed { i, a -> ps.setString(i + 1, a?.toString()) }
            ps.executeQuery().use { rs -> val n = rs.metaData.columnCount; val out = ArrayList<Array<Any?>>(); while (rs.next()) out += Array(n) { rs.getObject(it + 1) }; return out } }
    }
}

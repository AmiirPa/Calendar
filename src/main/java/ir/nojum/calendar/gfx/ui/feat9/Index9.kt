package ir.nojum.calendar.gfx.ui.feat9

import ir.nojum.calendar.gfx.ui.NojumApp
import ir.nojum.calendar.gfx.ui.Node

/** v9 feature registry (looked up by the shell before the classic FeatureIndex). byId → [title, sub, build]. */
object Index9 {
    class F(val id: String, val title: String, val sub: String, val icon: String, val build: (NojumApp) -> MutableList<Node>)
    val all = ArrayList<F>()
    fun byId(id: String): Array<Any?>? = all.firstOrNull { it.id == id }?.let { arrayOf(it.title, it.sub, it.build) }
    fun reg(f: F) { all.removeAll { it.id == f.id }; all += f }
    init { Pages9.install(); Pages12.install(); Pages12b.install(); Pages1203.install(); Pages1204.install(); Pages1205.install(); Pages1206.install(); Pages1207.install(); Pages1209.install(); Hubs1211.install(); V121.install() }
}

package ir.nojum.calendar.test.f

import ir.nojum.calendar.gfx.gl.Shaders
import java.io.File

/** Writes every engine shader to <dir>/<name> for glslang validation (check_shaders.mjs). */
object ShaderDump {
    @JvmStatic fun main(args: Array<String>) {
        val d = File(args.getOrElse(0) { "/tmp/njf_shaders" }); d.mkdirs()
        for ((n, stage, src) in Shaders.all) File(d, n).writeText(src)
        File(d, "list.txt").writeText(Shaders.all.joinToString("\n") { it.first + " " + it.second })
        println("dumped ${Shaders.all.size} shaders to $d")
    }
}

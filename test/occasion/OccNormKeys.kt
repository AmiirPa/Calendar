package ir.nojum.calendar.test.occ

/** Reads titles (one per line) on stdin, prints «title\tkey» with cal/OccNorm.key — compared against tools/occ/occnorm.py by occ_dedupe_gate.py. */
object OccNormKeys {
    @JvmStatic fun main(a: Array<String>) {
        val out = StringBuilder()
        System.`in`.bufferedReader(Charsets.UTF_8).forEachLine { out.append(it).append('\t').append(ir.nojum.calendar.cal.OccNorm.key(it)).append('\n') }
        System.out.write(out.toString().toByteArray(Charsets.UTF_8)); System.out.flush()
    }
}

package ir.nojum.calendar.test.v13
import ir.nojum.calendar.gfx.ui.LaunchPolicy
import ir.nojum.calendar.gfx.ui.MemKV

/** v13.1.2: a cold start shows no dialog or sheet — fresh install (Tehran and another zone) and upgrades from VC 1220 and 1311. */
object LaunchTest {
    @JvmStatic fun main(a: Array<String>) {
        var fail = 0
        fun case(name: String, zone: String, seed: (MemKV) -> Unit, starts: Int = 3) {
            val kv = MemKV(); seed(kv)
            for (i in 1..starts) { val d = LaunchPolicy.coldStart(kv, { kv.raw(it) != null || kv.keys().contains(it) }, zone)
                if (d.isNotEmpty()) { fail++; println("FAIL $name start $i: $d") } }
            if (!kv.bool("migrate.offered", false) || !kv.bool("simple.offered", false)) { fail++; println("FAIL $name: launch sheets not marked handled") }
            println("ok   $name (dialogs=0, place.unconfirmed=${kv.bool("place.unconfirmed", false)}, tz=${kv.str("place.tz", "-")})")
        }
        case("fresh install, Tehran zone", "Asia/Tehran", {})
        case("fresh install, other zone", "Europe/Berlin", {})
        case("upgrade from VC 1220 (auto place)", "Asia/Tehran", { it.put("first.perms.asked", true); it.put("place.name", "تبریز"); it.put("place.lat", 38.08f); it.put("place.lon", 46.29f); it.put("place.tz", "Asia/Tehran") })
        case("upgrade from VC 1311 (all migrations run)", "Asia/Tehran", { it.put("first.perms.asked", true); it.put("migrate.offered", true); it.put("mig.1311.place", true); it.put("place.manual", true); it.put("place.name", "مشهد") })
        case("upgrade from VC 1311 (13.1.0 reset to Tehran)", "Asia/Tehran", { it.put("first.perms.asked", true); it.put("mig.1310.place", true) })
        println(if (fail == 0) "LAUNCH GATE PASS" else "LAUNCH GATE FAIL ($fail)"); if (fail != 0) System.exit(1)
    }
}

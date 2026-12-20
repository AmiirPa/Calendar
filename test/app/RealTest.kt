package ir.nojum.calendar.test.app
import ir.nojum.calendar.gfx.data.*
object RealTest { @JvmStatic fun main(a: Array<String>) {
    var t = System.currentTimeMillis()
    Real.install(); Real.warmUp(); println("warm ${System.currentTimeMillis()-t}ms err=${Real.lastError}")
    val now = System.currentTimeMillis()
    t = System.currentTimeMillis(); val d = Providers.today.today(now, 35.6892, 51.389); println("today ${System.currentTimeMillis()-t}ms\n$d")
    val p = Placeholder.today(now, 35.6892, 51.389); println("placeholder: j=${p.jalali} h=${p.hijri} sr=${p.sunrise} ss=${p.sunset} sign=${p.moonSignFa}")
    t = System.currentTimeMillis(); val m = Providers.today.month(d.jalali.y, d.jalali.m); println("month ${System.currentTimeMillis()-t}ms days=${m.days} first=${m.firstWeekday} ev=${m.events.size} hol=${m.holidays.count{it}}")
    t = System.currentTimeMillis(); for (y in 1..12) Providers.today.month(d.jalali.y, y); println("year ${System.currentTimeMillis()-t}ms")
    t = System.currentTimeMillis(); val mo = Providers.moon.moon(now); println("moon ${System.currentTimeMillis()-t}ms $mo")
    t = System.currentTimeMillis(); for (i in 0 until 200) Providers.moon.moon(now + i * 3600_000L); println("200 moons ${System.currentTimeMillis()-t}ms")
    t = System.currentTimeMillis(); println("stars=${Providers.sky.stars.size/4} lines=${Providers.sky.lines.size/2} labels=${Providers.sky.labels.size} ${System.currentTimeMillis()-t}ms ${Providers.sky.labels.take(3)}")
    t = System.currentTimeMillis(); println(Providers.skyBodies.bodies(now).joinToString { "${it.nameFa} ${"%.1f".format(it.mag)}" } + " ${System.currentTimeMillis()-t}ms lst=${Providers.skyBodies.lst(now, 51.4)}")
    println("lastError=${Real.lastError}")
    // edge: polar location, first launch
    println(Providers.today.today(now, 78.0, 15.0).let { "polar sr=${it.sunrise} ss=${it.sunset} ${it.prayer}" })
    println("lastError=${Real.lastError}")
}}

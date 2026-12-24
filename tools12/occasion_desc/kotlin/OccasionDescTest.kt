package ir.nojum.calendar.test.occdesc

import ir.nojum.calendar.places.*

object OccasionDescTest {
    @JvmStatic fun main(a: Array<String>) {
        Sql12.backend = ir.nojum.calendar.test.v12.SqlJvm((System.getenv("NJ_ROOT") ?: ".") + "/assets_v12/texts")
        var fail = 0
        fun check(c: Boolean, m: String) { if (!c) { fail++; println("FAIL $m") } else println("ok   $m") }
        check(OccasionDesc.available(), "db present")
        val ash = OccasionDesc.forEvent(432)!!
        check(ash.hasDescription && ash.articles.first().site == OccasionDesc.Site.WIKISHIA, "Ashura: ${ash.articles.size} articles, first ${ash.articles.first().title}")
        ash.articles.forEach { println("     ${it.siteNameFa} ${it.role} «${it.title}» ${it.bodyChars} chars rev ${it.revid}") }
        val lead = OccasionDesc.lead(ash.articles.first())
        check(lead.startsWith("عاشورا نام روز دهم ماه محرم"), "Ashura lead: ${lead.take(60)}")
        val kb = ash.articles.first { it.title == "واقعه کربلا" }
        val bl = OccasionDesc.blocks(kb.id)
        check(bl.count { it.level > 0 } > 20 && bl.sumOf { it.text.length } > 30000, "واقعه کربلا blocks ${bl.size}, headings ${bl.count { it.level > 0 }}")
        check(ash.articles.first().attribution.contains("ویکی‌شیعه") && ash.articles.first().attribution.contains("fa.wikishia.net"), "attribution ${ash.articles.first().attribution.take(80)}")
        val n = OccasionDesc.forEvent(1)!!
        check(n.articles.first().site == OccasionDesc.Site.WIKIPEDIA && n.articles.first().title == "نوروز", "Nowruz -> ${n.articles.first().title}")
        check(n.articles.first().licenseName == "CC BY-SA 4.0", "wp license")
        val s = OccasionDesc.forShia(2, 5, "شهادت رقیه دختر امام حسین(ع) سال ۶۱ق")
        check(s != null && s.articles.any { it.title.startsWith("رقیه") }, "shia_occ Ruqayya -> ${s?.articles?.map { it.title }}")
        val miss = OccasionDesc.forEvent(35)!!
        check(!miss.hasDescription && miss.articles.isEmpty(), "missing occasion status=${miss.status}")
        // every article inflates and matches its char count
        var all = 0; var bad = 0
        val ids = ir.nojum.calendar.places.Sql12.q(OccasionDesc.DB, "SELECT id, body_chars FROM article")
        val t0 = System.nanoTime()
        for (r in ids) { all++; if (OccasionDesc.text((r[0] as Number).toLong()).length != (r[1] as Number).toInt()) bad++ }
        check(bad == 0, "inflate all $all articles, $bad length mismatches, ${(System.nanoTime() - t0) / 1_000_000} ms total")
        println(if (fail == 0) "ALL PASS" else "$fail FAILED"); if (fail > 0) System.exit(1)
    }
}

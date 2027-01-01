package ir.nojum.calendar.gfx.ui

/**
 * صلوات خاصه امام رضا (ع) — Mafatih al-Jinan (Shaykh Abbas Qummi), باب سوم: زیارات، زیارت امام رضا (ع).
 * The bundled mafatih.sqlite only covers باب اول (pages 12–131), so this text is NOT in it. Text copied verbatim (incl. its
 * vocalisation and Persian letter forms) from gowharin.ir › مفاتیح الجنان › زیارت امام رضا (ع) › صلوات خاصه امام رضا (ع)
 * https://gowharin.ir/gowhar/100011281 (fetched 2026-11-21); its wording matches the search excerpts of amenin.co/mafatih/ziyarat/salavat-imam-reza
 * and erfan.ir (Ansarian edition; pages not opened). Nothing added or reconstructed.
 */
object SalawatText {
    const val TITLE = "صلوات خاصه امام رضا (ع)"
    const val INTRO = "این زیارتی است که ابن قولَویه از بعضی ائمه (علیهم السلام) روایت کرده است که فرمودند: چون به نزد قبر امام رضا (علیه السلام) بروی بگو:"
    const val ARABIC = "اللّهُمَّ صَلِّ عَلَی عَلِی بْنِ مُوسَی الرِّضَا الْمُرْتَضَی الْإِمامِ التَّقِی النَّقِی وَحُجَّتِک عَلَی مَنْ فَوْقَ الْأَرْضِ وَمَنْ تَحْتَ الثَّرَی الصِّدِیقِ الشَّهِیدِ صَلاةً کثِیرَةً تامَّةً زاکیةً مُتَواصِلَةً مُتَواتِرَةً مُتَرادِفَةً کأَفْضَلِ مَا صَلَّیتَ عَلَی أَحَدٍ مِنْ أَوْلِیائِک."
    const val PERSIAN = "خدایا درود فرست بر علی بن موسی الرّضا، امام پسندیده با تقوا بی عیب و حجّتت بر هر که روی زمین و هر که زیر زمین است، آن راستگوی شهید، درودی بسیار و کامل و پاک و به هم پیوسته و پیاپی و در پی هم مانند برترین درودی که بر یکی از اولیایت فرستادی."
    const val SOURCE = "مفاتیح الجنان (شیخ عباس قمی)، باب زیارات، زیارت امام رضا (ع) · متن از گوهرین (gowharin.ir/gowhar/100011281)"
    const val SOURCE_SHORT = "مفاتیح الجنان · زیارت امام رضا (ع)"
    /** 13.2.2: notification tag — the title already names the Imam, so the tag is only the book. */
    const val SOURCE_TAG = "مفاتیح الجنان (شیخ عباس قمی)"
}

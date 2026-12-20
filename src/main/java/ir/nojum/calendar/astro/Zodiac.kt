package ir.nojum.calendar.astro

import kotlin.math.floor

/**
 * Sidereal zodiac offsets. Ayanamsa(t) = value at t0 + general precession in longitude since t0
 * (same model as Swiss Ephemeris "mean" ayanamsa, without nutation; |Δ| vs swisseph < 0.5").
 */
enum class Ayanamsa(val fa: String, internal val t0: Double, internal val value0: Double) {
    /** Tropical zodiac (no ayanamsa). */
    NONE("استوایی (حرکتی)", 0.0, 0.0),
    /** Lahiri / Chitrapaksha (Indian Ephemeris), 23.245524743° at JD 2435553.5 (1956-03-21). */
    LAHIRI("لاهیری", 2435553.5, 23.245524743),
    /** Fagan–Bradley (western sidereal), 24.042044444° at JD 2433282.42346 (1950.0). */
    FAGAN_BRADLEY("فاگان–بردلی", 2433282.42346, 24.042044444);

    /** Ayanamsa in degrees at TT Julian Ephemeris Day. */
    fun degrees(jde: Double): Double =
        if (this == NONE) 0.0 else value0 + EarthFrame.generalPrecessionDeg(jde) - EarthFrame.generalPrecessionDeg(t0)

    fun degreesAt(epochMillis: Long) = degrees(AstroTime.jdeFromJd(AstroTime.jdFromMillis(epochMillis)))
}

/** A zodiacal position: sign index 0 = Aries … 11 = Pisces, degrees within sign 0 ≤ d < 30. */
data class ZodiacPosition(val longitudeDeg: Double, val sign: Int, val degreeInSign: Double) {
    val signFa get() = Zodiac.SIGNS_FA[sign]
    val signEn get() = Zodiac.SIGNS_EN[sign]
    val symbol get() = Zodiac.SYMBOLS[sign]
    /** e.g. «۱۲°۳۴′ عقرب» is left to UI; here: 12°34' Scorpio */
    override fun toString() = "${floor(degreeInSign).toInt()}°${floor((degreeInSign % 1) * 60).toInt().toString().padStart(2, '0')}' $signEn"
}

object Zodiac {
    /** Traditional Persian/Arabic sign names (بروج دوازده‌گانه). */
    val SIGNS_FA = arrayOf("حمل", "ثور", "جوزا", "سرطان", "اسد", "سنبله", "میزان", "عقرب", "قوس", "جدی", "دلو", "حوت")
    /** Persian common names. */
    val SIGNS_FA_COMMON = arrayOf("بره", "گاو", "دوپیکر", "خرچنگ", "شیر", "خوشه", "ترازو", "کژدم", "کمان", "بز", "آبریز", "ماهی")
    val SIGNS_EN = arrayOf("Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo", "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces")
    val SYMBOLS = arrayOf("♈", "♉", "♊", "♋", "♌", "♍", "♎", "♏", "♐", "♑", "♒", "♓")
    /** Element of each sign: 0 fire (آتشی), 1 earth (خاکی), 2 air (بادی), 3 water (آبی). */
    val ELEMENT = intArrayOf(0, 1, 2, 3, 0, 1, 2, 3, 0, 1, 2, 3)
    val ELEMENT_FA = arrayOf("آتشی", "خاکی", "بادی", "آبی")
    /** 0 cardinal (منقلب), 1 fixed (ثابت), 2 mutable (ذوجسدین). */
    val MODALITY = intArrayOf(0, 1, 2, 0, 1, 2, 0, 1, 2, 0, 1, 2)
    val MODALITY_FA = arrayOf("منقلب", "ثابت", "ذوجسدین")
    /** Traditional ruler (صاحب خانه / رب‌البیت). */
    val RULER = arrayOf(Body.MARS, Body.VENUS, Body.MERCURY, Body.MOON, Body.SUN, Body.MERCURY, Body.VENUS, Body.MARS, Body.JUPITER, Body.SATURN, Body.SATURN, Body.JUPITER)

    /** Convert a tropical longitude to a zodiac position under [ayanamsa] at TT jde. */
    fun of(tropicalLonDeg: Double, ayanamsa: Ayanamsa = Ayanamsa.NONE, jde: Double = AstroTime.J2000): ZodiacPosition {
        val l = AMath.norm360(tropicalLonDeg - ayanamsa.degrees(jde))
        val s = floor(l / 30.0).toInt().coerceIn(0, 11)
        return ZodiacPosition(l, s, l - 30.0 * s)
    }

    fun of(p: BodyPosition, ayanamsa: Ayanamsa = Ayanamsa.NONE) = of(p.lonDeg, ayanamsa, p.jde)
}

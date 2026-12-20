package ir.nojum.calendar.places

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Settlement category. Order = importance. */
enum class PlaceKind(val fa: String) {
    CAPITAL("پایتخت"), PROVINCE_CAPITAL("مرکز استان"), COUNTY_SEAT("مرکز شهرستان"), CITY("شهر"),
    VILLAGE("روستا"), HAMLET("آبادی کوچک"), LOCALITY("مکان");
    val isCity: Boolean get() = ordinal <= CITY.ordinal
}

/**
 * One place. For Iran: [province]/[county] are official Statistical-Centre names (1404 divisions); for the world:
 * [province] = first-level admin region, [county] = "".
 * [elevation] metres above sea level (SRTM/GeoNames DEM at the point), null if unknown.
 * [population] census 1395 for Iranian settlements (GeoNames/OSM otherwise), null if unknown/confidential.
 * [approximate] true when no map source located this (officially listed) settlement: coordinates are then the median
 * of located neighbouring villages of the same dehestan (typically within ~5-10 km).
 */
data class Place(
    val id: Long,
    val nameFa: String,
    val nameEn: String,
    val province: String,
    val provinceEn: String,
    val county: String,
    val countyEn: String,
    val country: String,
    val countryEn: String,
    val countryCode: String,
    val lat: Double,
    val lon: Double,
    val elevation: Int?,
    val tz: String,
    val population: Int?,
    val kind: PlaceKind,
    val approximate: Boolean,
    /** v11: foreign place whose Persian name is a transliteration (no exonym in GeoNames/Wikidata). */
    val transliterated: Boolean = false,
) {
    /** Persian name alone (Iran: the official name; abroad: exonym or transliteration). */
    val shortName: String get() = nameFa.ifEmpty { nameEn }
    /**
     * v11 display name. Iran: the Persian name. Abroad: «لندن | London» — each script in its own first-strong isolate
     * (U+2068 FSI … U+2069 PDI) so neither run reorders the other in RTL or LTR text.
     */
    val displayName: String get() = bilingual(nameFa, nameEn, isIran && !transliterated)
    val isIran: Boolean get() = countryCode == "IR"
    /** «روستای X، شهرستان Y، استان Z» style subtitle */
    val subtitleFa: String get() = buildList {
        if (county.isNotEmpty()) add("شهرستان $county")
        if (province.isNotEmpty()) add(if (isIran) "استان $province" else province)
        if (!isIran) add(country.ifEmpty { countryEn })
        if (transliterated) add("آوانگاری")
    }.joinToString("، ")
    fun distanceKm(lat2: Double, lon2: Double): Double = PlaceDb.haversineKm(lat, lon, lat2, lon2)
}

/** «fa | en» with bidi isolates; the Persian name alone when the two are equal or one is missing. */
fun bilingual(fa: String, en: String, persianOnly: Boolean = false): String =
    if (persianOnly || fa.isEmpty() || en.isEmpty() || fa == en) fa.ifEmpty { en } else "\u2068$fa\u2069 | \u2068$en\u2069"

/** Administrative unit: Iran province (level 1) / county (level 2), or world first-level region (level 1). */
class Admin internal constructor(internal val file: PlaceFile, internal val index: Int, val nameFa: String,
                                 val nameEn: String, val level: Int, val countryCode: String) {
    val displayName: String get() = nameFa.ifEmpty { nameEn }
    val parent: Admin? get() = file.adminParent(index)
    override fun toString() = "Admin($nameFa/$nameEn L$level $countryCode)"
    override fun equals(other: Any?) = other is Admin && other.file === file && other.index == index
    override fun hashCode() = index * 31 + System.identityHashCode(file)
}

class Country(val code: String, val nameFa: String, val nameEn: String)

/** A nearest() hit. */
data class NearPlace(val place: Place, val distanceKm: Double)

internal object Geo {
    fun hav(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = Math.PI / 180
        val dLat = (lat2 - lat1) * r; val dLon = (lon2 - lon1) * r
        val a = sin(dLat / 2) * sin(dLat / 2) + cos(lat1 * r) * cos(lat2 * r) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * 6371.0088 * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }
}

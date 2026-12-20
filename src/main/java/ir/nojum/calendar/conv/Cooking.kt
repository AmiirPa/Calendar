package ir.nojum.calendar.conv

import ir.nojum.calendar.core.Res

/** Kitchen converter: cups/spoons ⇄ grams by ingredient density (assets/conv/cooking.json). */
object Cooking {
    data class Ingredient(val id: String, val fa: String, val en: String, val gramsPerMl: Double)
    data class KUnit(val id: String, val fa: String, val en: String, val symbol: String, val amount: Double, val isVolume: Boolean)

    private val root by lazy { Json.node(Res.text("conv/cooking.json")) }
    val ingredients: List<Ingredient> by lazy { root["ingredients"].list().map { Ingredient(it["id"].str(), it["fa"].str(), it["en"].str(), it["gml"].dbl()) } }
    val units: List<KUnit> by lazy {
        root["volume"].list().map { KUnit(it["id"].str(), it["fa"].str(), it["en"].str(), it["sym"].str(), it["ml"].dbl(), true) } +
        root["mass"].list().map { KUnit(it["id"].str(), it["fa"].str(), it["en"].str(), it["sym"].str(), it["g"].dbl(), false) }
    }
    fun ingredient(id: String) = ingredients.first { it.id == id }
    fun unit(id: String) = units.first { it.id == id }

    /** Convert [value] [from] → [to] for [ingredient] (volume↔mass uses density; same kind needs no ingredient). */
    fun convert(value: Double, from: String, to: String, ingredient: String = "water"): Double {
        val f = unit(from); val t = unit(to)
        val d = ingredient(ingredient).gramsPerMl
        val grams = if (f.isVolume) value * f.amount * d else value * f.amount
        return if (t.isVolume) grams / d / t.amount else grams / t.amount
    }
}

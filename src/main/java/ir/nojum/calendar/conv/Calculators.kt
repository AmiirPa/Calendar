package ir.nojum.calendar.conv

import kotlin.math.pow

/** Everyday calculators: percentage, discount, BMI, loan (اقساط), tip, VAT (ارزش افزوده), gold (طلا). */
object Calculators {
    // ---------------- percentage
    fun percentOf(percent: Double, of: Double) = of * percent / 100.0
    fun whatPercent(part: Double, whole: Double) = part / whole * 100.0
    fun percentChange(old: Double, new: Double) = (new - old) / old * 100.0
    fun increaseBy(value: Double, percent: Double) = value * (1 + percent / 100.0)
    fun decreaseBy(value: Double, percent: Double) = value * (1 - percent / 100.0)
    /** Original value before a [percent] change produced [result]. */
    fun reversePercent(result: Double, percent: Double) = result / (1 + percent / 100.0)

    // ---------------- discount
    data class Discount(val original: Double, val finalPrice: Double, val saved: Double, val effectivePercent: Double)
    /** Successive discounts e.g. 20% then 10% (= 28%). */
    fun discount(price: Double, vararg percents: Double): Discount {
        var p = price; for (d in percents) p *= (1 - d / 100.0)
        return Discount(price, p, price - p, (price - p) / price * 100)
    }

    // ---------------- BMI (WHO adult classes)
    data class Bmi(val bmi: Double, val classFa: String, val classEn: String, val healthyMinKg: Double, val healthyMaxKg: Double, val bmiPrime: Double)
    fun bmi(weightKg: Double, heightCm: Double): Bmi {
        val h = heightCm / 100.0
        val b = weightKg / (h * h)
        // review 5-L1: height 0 / NaN input gave Infinity/NaN, classed as «چاقی درجه ۳»
        if (!b.isFinite() || h <= 0 || weightKg <= 0) return Bmi(Double.NaN, "نامعتبر", "Invalid", Double.NaN, Double.NaN, Double.NaN)
        val (fa, en) = when {
            b < 16 -> "لاغری شدید" to "Severe thinness"
            b < 17 -> "لاغری متوسط" to "Moderate thinness"
            b < 18.5 -> "کم‌وزنی" to "Underweight"
            b < 25 -> "طبیعی" to "Normal"
            b < 30 -> "اضافه‌وزن" to "Overweight"
            b < 35 -> "چاقی درجه ۱" to "Obese class I"
            b < 40 -> "چاقی درجه ۲" to "Obese class II"
            else -> "چاقی درجه ۳" to "Obese class III"
        }
        return Bmi(b, fa, en, 18.5 * h * h, 24.9 * h * h, b / 25.0)
    }
    /** Basal metabolic rate, Mifflin–St Jeor (kcal/day). */
    fun bmr(weightKg: Double, heightCm: Double, ageYears: Int, male: Boolean) = 10 * weightKg + 6.25 * heightCm - 5 * ageYears + if (male) 5 else -161

    // ---------------- loan (annuity, as Iranian banks compute monthly installments)
    data class LoanRow(val month: Int, val payment: Double, val interest: Double, val principal: Double, val balance: Double)
    data class Loan(val monthlyPayment: Double, val totalPayment: Double, val totalInterest: Double, val schedule: List<LoanRow>)
    /** @param annualRatePercent nominal yearly rate (e.g. 23 for ۲۳٪), @param months number of installments. */
    fun loan(principal: Double, annualRatePercent: Double, months: Int, withSchedule: Boolean = true): Loan {
        require(months > 0)
        val r = annualRatePercent / 1200.0
        val pay = if (r == 0.0) principal / months else principal * r * (1 + r).pow(months) / ((1 + r).pow(months) - 1)
        val rows = ArrayList<LoanRow>()
        var bal = principal
        if (withSchedule) for (m in 1..months) {
            val i = bal * r; val p = pay - i; bal -= p
            rows.add(LoanRow(m, pay, i, p, if (m == months) 0.0 else bal))
        }
        return Loan(pay, pay * months, pay * months - principal, rows)
    }
    /** Max principal affordable for a given monthly payment. */
    fun loanPrincipalFor(payment: Double, annualRatePercent: Double, months: Int): Double {
        val r = annualRatePercent / 1200.0
        return if (r == 0.0) payment * months else payment * ((1 + r).pow(months) - 1) / (r * (1 + r).pow(months))
    }

    // ---------------- tip
    data class Tip(val tip: Double, val total: Double, val perPerson: Double)
    fun tip(bill: Double, percent: Double, people: Int = 1) = (bill * percent / 100).let { Tip(it, bill + it, (bill + it) / people) }

    // ---------------- VAT (Iran 1405: 10%; Tasnim 1405/02/04)
    const val IRAN_VAT_PERCENT = 10.0
    data class Vat(val net: Double, val vat: Double, val gross: Double)
    fun addVat(net: Double, ratePercent: Double = IRAN_VAT_PERCENT) = Vat(net, net * ratePercent / 100, net * (1 + ratePercent / 100))
    fun removeVat(gross: Double, ratePercent: Double = IRAN_VAT_PERCENT) = (gross / (1 + ratePercent / 100)).let { Vat(it, gross - it, gross) }

    // ---------------- gold (طلا)
    /** 1 mesghal (sayrafi) = 4.608 g. Market "mesghal" quote is for 17-karat (705 fineness) melted gold. */
    const val MESGHAL_G = 4.608
    const val TROY_OZ_G = 31.1034768
    fun karatToFineness(karat: Double) = karat / 24.0 * 1000.0
    fun finenessToKarat(fineness: Double) = fineness / 1000.0 * 24.0
    /** Re-express a price-per-gram at one karat into another (pure-gold content). */
    fun gramPriceAtKarat(pricePerGram: Double, fromKarat: Double, toKarat: Double) = pricePerGram * toKarat / fromKarat
    /** 18k price per gram from the market mesghal (705) quote: mesghal / 4.3318 (Iranian bazaar convention). */
    fun gram18FromMesghal(mesghalPrice: Double) = mesghalPrice / 4.3318
    fun mesghalFromGram18(gram18: Double) = gram18 * 4.3318
    /** World price: 1 gram 24k/18k in USD from ounce price. */
    fun gramFromOunce(ouncePrice: Double, karat: Double = 24.0) = ouncePrice / TROY_OZ_G * karat / 24.0

    data class GoldInvoice(val goldValue: Double, val wage: Double, val profit: Double, val vat: Double, val total: Double)
    /**
     * Iranian jewellery invoice: gold value + wage (اجرت) + seller profit (سود, on gold+wage) + VAT on (wage+profit) only.
     * @param pricePerGram18 price of 1 g 18k gold
     */
    fun goldInvoice(weightG: Double, pricePerGram18: Double, wagePercent: Double, profitPercent: Double = 7.0,
                    vatPercent: Double = IRAN_VAT_PERCENT, karat: Double = 18.0): GoldInvoice {
        val gold = weightG * gramPriceAtKarat(pricePerGram18, 18.0, karat)
        val wage = gold * wagePercent / 100
        val profit = (gold + wage) * profitPercent / 100
        val vat = (wage + profit) * vatPercent / 100
        return GoldInvoice(gold, wage, profit, vat, gold + wage + profit + vat)
    }
    data class Coin(val id: String, val fa: String, val en: String, val grossG: Double, val karat: Double) { val pureG get() = grossG * karat / 24 }
    /** Bank Markazi coin specs (fineness 900 = 21.6 k). */
    val coins = listOf(
        Coin("emami", "سکه امامی (تمام)", "Emami (full)", 8.133, 21.6), Coin("bahar", "سکه بهار آزادی (تمام)", "Bahar Azadi (full)", 8.133, 21.6),
        Coin("half", "نیم سکه", "Half coin", 4.0665, 21.6), Coin("quarter", "ربع سکه", "Quarter coin", 2.03225, 21.6),
        Coin("gerami", "سکه گرمی", "Gerami coin", 1.01, 21.6))
    /** Intrinsic (melt) value of a coin from 18k gram price — difference vs market = حباب سکه. */
    fun coinIntrinsic(coin: Coin, pricePerGram18: Double) = coin.grossG * gramPriceAtKarat(pricePerGram18, 18.0, coin.karat)
    fun coinBubblePercent(marketPrice: Double, coin: Coin, pricePerGram18: Double) = (marketPrice / coinIntrinsic(coin, pricePerGram18) - 1) * 100

    // ---------------- misc
    fun rialToToman(rial: Double) = rial / 10.0
    fun tomanToRial(toman: Double) = toman * 10.0
    /** Average speed / time / distance helper. */
    fun travelTimeHours(distanceKm: Double, speedKmh: Double) = distanceKm / speedKmh
    /** Age-independent unit price: price per kg from price for given grams. */
    fun unitPrice(price: Double, quantity: Double) = price / quantity
}

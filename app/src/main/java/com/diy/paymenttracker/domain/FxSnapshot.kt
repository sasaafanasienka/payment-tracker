package com.diy.paymenttracker.domain

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate

/**
 * One row of a rate response: units of [quote] per 1 [base], published for [date] (INV-5).
 *
 * A rate is a ratio, never a money amount, so it keeps the digits the endpoint printed as a
 * [BigDecimal]; no `Float`/`Double` touches this value or any amount it produces (INV-1).
 */
data class FxRate(
    val base: String,
    val quote: String,
    val rate: BigDecimal,
    val date: LocalDate,
)

/**
 * Every rate the app knows for one base currency, stored with the date the response reported
 * (REQ-27, INV-5). [date] is the latest date among the rows — the date the screens show as
 * "курс на …" (REQ-28, REQ-31).
 */
data class FxSnapshot(
    val base: String,
    val rates: Map<String, FxRate>,
) {
    /** The rate date shown to the user: the newest date in this snapshot. */
    val date: LocalDate?
        get() = rates.values.map { it.date }.maxOrNull()

    /** The quoted currencies the snapshot can convert. */
    val quotes: Set<String>
        get() = rates.keys

    fun rateFor(currency: String): FxRate? = rates[currency.trim().uppercase()]

    /**
     * Converts [amountMinor] of [currency] into this snapshot's base currency (REQ-30).
     *
     * The endpoint quotes units of the payment currency per 1 base, so a payment amount divides by
     * the rate. The result is rounded to the base currency's own minor units with HALF_UP, and is
     * only ever a derived display value — the stored amount is never touched (INV-2).
     *
     * @return the converted amount, or null when no rate exists (REQ-29) or the rate is unusable.
     */
    fun convertToBase(amountMinor: Long, currency: String): Long? {
        val from = currency.trim().uppercase()
        if (from == base.trim().uppercase()) return amountMinor
        val rate = rateFor(from) ?: return null
        if (rate.rate.signum() <= 0) return null
        val fromDigits = Money.fractionDigits(from)
        val baseDigits = Money.fractionDigits(base)
        return runCatching {
            BigDecimal.valueOf(amountMinor, fromDigits)
                .divide(rate.rate, MathContext.DECIMAL128)
                .movePointRight(baseDigits)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        }.getOrNull()
    }
}

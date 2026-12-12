package com.diy.paymenttracker.domain

import java.time.LocalDate

/**
 * One amount as a screen shows it.
 *
 * The original amount and its ISO 4217 code are always here (INV-1, INV-2, REQ-29); the converted
 * figure appears beside them only when a rate exists and the currencies differ (REQ-30). An amount
 * already in the base currency is never converted (REQ-33), so it has no duplicate original.
 */
data class MoneyLine(
    val originalMinor: Long,
    val currency: String,
    val base: String? = null,
    val convertedMinor: Long? = null,
) {
    /** REQ-33: a payment in the base currency is shown as it is. */
    val isConverted: Boolean
        get() = convertedMinor != null && base != null && !base.equals(currency, ignoreCase = true)

    /** "13,99 USD" — the untouched original, in the app's one money format. */
    val originalText: String
        get() = Money.formatWithCurrency(originalMinor, currency)

    /** "42,29 BYN" — the converted value, or null when there is none. */
    val convertedText: String?
        get() {
            val converted = convertedMinor
            val target = base
            return if (isConverted && converted != null && target != null) {
                Money.formatWithCurrency(converted, target)
            } else {
                null
            }
        }

    /** The figure the screen leads with: the converted one when it exists, else the original. */
    val primaryText: String
        get() = convertedText ?: originalText

    /** REQ-30: the untouched original printed beside a converted figure. */
    val secondaryText: String?
        get() = if (isConverted) originalText else null
}

/**
 * The money of a month or of a day (REQ-21 + REQ-30): one line per payment currency, and a single
 * base-currency figure only when every currency of that month converts. A partial sum is never
 * presented as the whole — a missing rate leaves its original visible and names itself instead
 * (REQ-29).
 */
data class MonthMoney(
    val base: String?,
    val lines: List<MoneyLine>,
    val baseTotal: MoneyLine?,
    val annualLines: List<MoneyLine>,
    val annualBaseTotal: MoneyLine?,
    val missing: List<String>,
    val rateDate: LocalDate?,
) {
    val hasBaseTotal: Boolean
        get() = baseTotal != null

    /** "352,99 USD · 399,00 RUB" — the originals under a converted total (REQ-30). */
    val originalsText: String
        get() = lines.joinToString(" · ") { it.originalText }

    /** "1 120,00 BYN" or "339,00 USD" for the hero's "из них годовых" pill. */
    val annualText: String?
        get() = when {
            annualLines.isEmpty() -> null
            annualBaseTotal != null -> annualBaseTotal.primaryText
            else -> annualLines.joinToString(" · ") { it.originalText }
        }
}

/** Turns stored totals into the lines the screens render (REQ-29, REQ-30, REQ-33). */
object DisplayedMoney {

    /** One amount in [currency], converted to [base] when a dated rate allows it. */
    fun line(amountMinor: Long, currency: String, base: String?, snapshot: FxSnapshot?): MoneyLine {
        val target = base?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
        val from = currency.trim().uppercase()
        if (target == null || target == from) return MoneyLine(amountMinor, from, target, null)
        return MoneyLine(amountMinor, from, target, snapshot?.convertToBase(amountMinor, from))
    }

    /**
     * The month's (or the day's) money: per-currency lines with their conversions, plus a single
     * base total when every currency of the period converts.
     */
    fun totals(
        totals: List<MoneyTotal>,
        base: String?,
        snapshot: FxSnapshot?,
        annualTotals: List<MoneyTotal> = emptyList(),
    ): MonthMoney {
        val target = base?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
        val lines = totals.map { line(it.amountMinor, it.currency, target, snapshot) }
        val annualLines = annualTotals.map { line(it.amountMinor, it.currency, target, snapshot) }
        val rateDate = snapshot?.date
        if (target == null) {
            return MonthMoney(
                base = null,
                lines = lines,
                baseTotal = null,
                annualLines = annualLines,
                annualBaseTotal = null,
                missing = emptyList(),
                rateDate = null,
            )
        }
        val missing = lines
            .filter { !it.isConverted && !it.currency.equals(target, ignoreCase = true) }
            .map { it.currency }
        val baseTotal = if (missing.isEmpty()) sumInBase(target, lines) else null
        val annualMissing = annualLines.any { !it.isConverted && !it.currency.equals(target, ignoreCase = true) }
        val annualBaseTotal = if (annualLines.isNotEmpty() && !annualMissing) sumInBase(target, annualLines) else null
        return MonthMoney(
            base = target,
            lines = lines,
            baseTotal = baseTotal,
            annualLines = annualLines,
            annualBaseTotal = annualBaseTotal,
            missing = missing,
            rateDate = rateDate,
        )
    }

    /**
     * Adds the lines' base-currency minor units. A line already in the base currency contributes
     * its original amount; a converted line contributes its derived one. Null when a line has no
     * converted value at all.
     */
    private fun sumInBase(base: String, lines: List<MoneyLine>): MoneyLine? {
        if (lines.any { it.convertedMinor == null && !it.currency.equals(base, ignoreCase = true) }) return null
        val total = lines.sumOf { it.convertedMinor ?: it.originalMinor }
        return MoneyLine(originalMinor = total, currency = base, base = base, convertedMinor = null)
    }
}

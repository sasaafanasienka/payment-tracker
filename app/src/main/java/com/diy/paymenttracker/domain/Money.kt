package com.diy.paymenttracker.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Currency

/**
 * Money as integer minor units plus an ISO 4217 code (INV-1). Nothing here constructs a
 * `Float` or a `Double`: text is parsed with [BigDecimal] and scaled by the currency's own
 * fraction digits, so 13.99 USD becomes 1399 and 1.999 USD is rejected instead of rounded.
 */
object Money {

    private val DECIMAL_TEXT = Regex("""^\d+(?:[.,]\d+)?$""")

    /** ISO 4217 minor-unit exponent for [currencyCode]; 2 when the code is unknown. */
    fun fractionDigits(currencyCode: String): Int =
        runCatching { Currency.getInstance(currencyCode).defaultFractionDigits }
            .getOrNull()
            ?.coerceAtLeast(0)
            ?: 2

    /**
     * Parses user text into integer minor units, or null when the text is not a plain
     * non-negative decimal that fits the currency's fraction digits exactly.
     */
    fun parseMinorUnits(text: String, currencyCode: String): Long? {
        val trimmed = text.trim()
        if (!DECIMAL_TEXT.matches(trimmed)) return null
        val digits = fractionDigits(currencyCode)
        return runCatching {
            BigDecimal(trimmed.replace(',', '.'))
                .setScale(digits, RoundingMode.UNNECESSARY)
                .movePointRight(digits)
                .longValueExact()
        }.getOrNull()
    }

    /**
     * "1399" + "USD" -> "13,99". The decimal separator is the Russian comma the design system and
     * the approved mockups print (`352,99 USD`), while [parseMinorUnits] keeps accepting either.
     */
    fun formatAmount(amountMinor: Long, currencyCode: String): String =
        BigDecimal.valueOf(amountMinor, fractionDigits(currencyCode))
            .toPlainString()
            .replace('.', DECIMAL_SEPARATOR)

    /** "1399" + "USD" -> "13,99 USD". */
    fun formatWithCurrency(amountMinor: Long, currencyCode: String): String =
        "${formatAmount(amountMinor, currencyCode)} $currencyCode"

    private const val DECIMAL_SEPARATOR = ','
}

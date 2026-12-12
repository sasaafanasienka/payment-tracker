package com.diy.paymenttracker.domain

import java.time.LocalDate

/**
 * The record every later story reads: the original amount in integer minor units with its
 * ISO 4217 code (INV-2), the interval as unit plus count (INV-3), and the first payment date.
 */
data class Subscription(
    val id: Long = 0L,
    val name: String,
    val amountMinor: Long,
    val currency: String,
    val intervalUnit: IntervalUnit,
    val intervalCount: Int,
    val firstPaymentDate: LocalDate,
) {
    val intervalPhrase: String
        get() = IntervalPhrase.phrase(intervalUnit, intervalCount)

    val formattedAmount: String
        get() = Money.formatWithCurrency(amountMinor, currency)
}

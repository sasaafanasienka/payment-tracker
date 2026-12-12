package com.diy.paymenttracker.domain

/** A total in one currency: integer minor units plus the ISO 4217 code (INV-1, REQ-21). */
data class MoneyTotal(
    val currency: String,
    val amountMinor: Long,
) {
    /** "352.99" — the app's single money format, settled by story 1. */
    val amountText: String
        get() = Money.formatAmount(amountMinor, currency)

    /** "352.99 USD". */
    val formatted: String
        get() = "$amountText $currency"
}

object Totals {

    /**
     * One [MoneyTotal] per currency, sorted by code so the screen is stable (REQ-21).
     * Currencies are never added together here: conversion is story 3's job.
     */
    fun byCurrency(subscriptions: List<Subscription>): List<MoneyTotal> =
        subscriptions
            .groupBy { it.currency }
            .map { (currency, group) -> MoneyTotal(currency, group.sumOf { it.amountMinor }) }
            .sortedBy { it.currency }
}

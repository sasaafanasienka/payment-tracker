package com.diy.paymenttracker.domain

import java.util.Currency
import java.util.Locale

/**
 * The ISO 4217 currencies offered by the amount field. The list is local and static: no
 * rate lookup happens in this story, so the field only needs the codes to store.
 */
object CurrencyCatalog {

    val commonCodes: List<String> = listOf(
        "USD", "EUR", "RUB", "BYN", "GBP", "PLN", "UAH", "KZT",
        "TRY", "CNY", "JPY", "CHF", "GEL", "AMD", "AED", "CAD",
    )

    /** The device's own currency when the platform knows it, otherwise USD. */
    fun defaultCurrencyCode(): String =
        runCatching { Currency.getInstance(Locale.getDefault()).currencyCode }
            .getOrNull()
            ?.takeIf { it.length == 3 && it.all(Char::isLetter) }
            ?: "USD"

    /** Codes for the picker, with the default always present. */
    fun options(): List<String> = (commonCodes + defaultCurrencyCode()).distinct().sorted()
}

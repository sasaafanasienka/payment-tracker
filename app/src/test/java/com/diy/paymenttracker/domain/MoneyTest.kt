package com.diy.paymenttracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * INV-1: amounts are integer minor units with an ISO 4217 code — never a floating-point value.
 */
class MoneyTest {

    @Test
    fun `parses a decimal amount into minor units of its currency`() {
        assertEquals(1399L, Money.parseMinorUnits("13.99", "USD"))
        assertEquals(1399L, Money.parseMinorUnits("13,99", "USD"))
        assertEquals(33900L, Money.parseMinorUnits("339", "USD"))
        assertEquals(39900L, Money.parseMinorUnits("399", "RUB"))
        assertEquals(39900L, Money.parseMinorUnits("399.00", "RUB"))
        assertEquals(1399L, Money.parseMinorUnits("13.99", "BYN"))
    }

    @Test
    fun `handles currencies without minor units`() {
        assertEquals(500L, Money.parseMinorUnits("500", "JPY"))
        assertNull("JPY has no minor units, so a fraction cannot be represented", Money.parseMinorUnits("500.5", "JPY"))
    }

    @Test
    fun `rejects more decimals than the currency has instead of rounding`() {
        assertNull(Money.parseMinorUnits("1.999", "USD"))
        assertNull(Money.parseMinorUnits("0.001", "EUR"))
    }

    @Test
    fun `rejects text that is not a plain non-negative decimal`() {
        assertNull(Money.parseMinorUnits("", "USD"))
        assertNull(Money.parseMinorUnits("abc", "USD"))
        assertNull(Money.parseMinorUnits("-1.00", "USD"))
        assertNull(Money.parseMinorUnits("1e3", "USD"))
        assertNull(Money.parseMinorUnits("1 399", "USD"))
    }

    @Test
    fun `parses zero so that the form can reject it on its own rule`() {
        assertEquals(0L, Money.parseMinorUnits("0", "USD"))
        assertEquals(0L, Money.parseMinorUnits("0.00", "USD"))
    }

    @Test
    fun `keeps Long precision for large amounts`() {
        assertEquals(Long.MAX_VALUE, Money.parseMinorUnits("92233720368547758.07", "USD"))
    }

    @Test
    fun `formats minor units back to the original amount with its currency`() {
        // The design system and the mockups print a Russian decimal comma: "352,99 USD".
        assertEquals("13,99", Money.formatAmount(1399, "USD"))
        assertEquals("13,99 USD", Money.formatWithCurrency(1399, "USD"))
        assertEquals("339,00 USD", Money.formatWithCurrency(33900, "USD"))
        assertEquals("399,00 RUB", Money.formatWithCurrency(39900, "RUB"))
        assertEquals("500 JPY", Money.formatWithCurrency(500, "JPY"))
        assertEquals("399,00 BYN", Money.formatWithCurrency(39900, "BYN"))
        assertEquals("0,00 BYN", Money.formatWithCurrency(0, "BYN"))
    }

    @Test
    fun `the separator is a comma and the thousand separator is never a thin space`() {
        assertEquals("352,99 USD", Money.formatWithCurrency(35299, "USD"))
        assertEquals("1234,50 USD", Money.formatWithCurrency(123450, "USD"))
        assertEquals("399,00 RUB", Money.formatWithCurrency(39900, "RUB"))
    }

    @Test
    fun `fraction digits come from the currency itself`() {
        assertEquals(2, Money.fractionDigits("USD"))
        assertEquals(0, Money.fractionDigits("JPY"))
    }
}

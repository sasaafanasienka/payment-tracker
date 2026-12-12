package com.diy.paymenttracker.domain

import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * INV-2, INV-4, and REQ-29/REQ-30/REQ-33 as the screens consume them: the converted figure is
 * additive, the original always survives, and an amount in the base currency is never duplicated.
 */
class DisplayedMoneyTest {

    private val date = LocalDate.of(2026, 12, 12)

    private val rates = FxSnapshot(
        base = "BYN",
        rates = mapOf(
            "USD" to FxRate("BYN", "USD", BigDecimal("0.33079"), date),
            "RUB" to FxRate("BYN", "RUB", BigDecimal("27.307"), date),
        ),
    )

    @Test
    fun `a converted line leads with the base figure and keeps the original beside it`() {
        val line = DisplayedMoney.line(1399, "USD", "BYN", rates)

        assertTrue(line.isConverted)
        assertEquals("42,29 BYN", line.primaryText)
        assertEquals("13,99 USD", line.secondaryText)
        assertEquals("13,99 USD", line.originalText)
    }

    @Test
    fun `an amount already in the base currency is shown once, unconverted`() {
        val line = DisplayedMoney.line(39900, "RUB", "RUB", rates)

        assertFalse(line.isConverted)
        assertEquals("399,00 RUB", line.primaryText)
        assertNull(line.secondaryText)
        assertNull(line.convertedText)
    }

    @Test
    fun `a currency without a rate keeps its original and omits only the converted value`() {
        val line = DisplayedMoney.line(999, "EUR", "BYN", rates)

        assertFalse(line.isConverted)
        assertEquals("9,99 EUR", line.primaryText)
        assertNull(line.secondaryText)
    }

    @Test
    fun `without a base currency the originals stay exactly as story 2 showed them`() {
        val line = DisplayedMoney.line(1399, "USD", null, rates)

        assertFalse(line.isConverted)
        assertEquals("13,99 USD", line.primaryText)
        assertNull(line.secondaryText)
    }

    @Test
    fun `a month whose currencies all convert sums the converted totals in the base`() {
        val money = DisplayedMoney.totals(
            totals = listOf(MoneyTotal("USD", 35299), MoneyTotal("RUB", 39900)),
            base = "BYN",
            snapshot = rates,
            annualTotals = listOf(MoneyTotal("USD", 33900)),
        )

        // 352,99 USD -> 1 067,11 BYN and 399,00 RUB -> 14,61 BYN, added as base minor units.
        assertEquals("1081,72 BYN", money.baseTotal?.primaryText)
        assertEquals("352,99 USD · 399,00 RUB", money.originalsText)
        assertEquals("1024,82 BYN", money.annualBaseTotal?.primaryText)
        assertEquals("1024,82 BYN", money.annualText)
        assertEquals(date, money.rateDate)
        assertTrue(money.missing.isEmpty())
    }

    @Test
    fun `a month with one missing rate shows no partial base total and names the currency`() {
        val onlyUsd = FxSnapshot(base = "BYN", rates = mapOf("USD" to rates.rates.getValue("USD")))
        val money = DisplayedMoney.totals(
            totals = listOf(MoneyTotal("USD", 1399), MoneyTotal("RUB", 39900)),
            base = "BYN",
            snapshot = onlyUsd,
        )

        assertNull("a partial sum must never be presented as the month's total", money.baseTotal)
        assertEquals(listOf("RUB"), money.missing)
        assertEquals("399,00 RUB", money.lines.single { it.currency == "RUB" }.primaryText)
        assertEquals("42,29 BYN", money.lines.single { it.currency == "USD" }.primaryText)
    }

    @Test
    fun `an empty month with a base currency shows a labelled zero`() {
        val money = DisplayedMoney.totals(emptyList(), "BYN", rates)

        assertEquals("0,00 BYN", money.baseTotal?.primaryText)
        assertTrue(money.lines.isEmpty())
        assertNull(money.annualText)
    }

    @Test
    fun `without a base currency nothing converts and no rate date is claimed`() {
        val money = DisplayedMoney.totals(listOf(MoneyTotal("USD", 1399)), null, rates)

        assertNull(money.baseTotal)
        assertNull(money.rateDate)
        assertEquals("13,99 USD", money.lines.single().primaryText)
    }

    @Test
    fun `the base is matched case-insensitively so a lowercase code is not converted twice`() {
        val line = DisplayedMoney.line(39900, "rub", "RUB", rates)

        assertFalse(line.isConverted)
        assertEquals("399,00 RUB", line.primaryText)
    }
}

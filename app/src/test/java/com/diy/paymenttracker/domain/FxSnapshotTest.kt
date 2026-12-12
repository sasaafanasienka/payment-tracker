package com.diy.paymenttracker.domain

import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * INV-1 and INV-5 at the arithmetic level: a rate is a dated ratio, a conversion is integer minor
 * units of the base currency, and an amount already in the base currency is not converted at all.
 */
class FxSnapshotTest {

    private val date = LocalDate.of(2026, 12, 12)

    /** The rates the live endpoint returned on 2026-12-12 for base BYN. */
    private val byn = FxSnapshot(
        base = "BYN",
        rates = mapOf(
            "USD" to FxRate(base = "BYN", quote = "USD", rate = BigDecimal("0.33079"), date = date),
            "RUB" to FxRate(base = "BYN", quote = "RUB", rate = BigDecimal("27.307"), date = date),
        ),
    )

    @Test
    fun `a quote amount converts into the base and rounds to the base minor units`() {
        // 13,99 USD / 0,33079 = 42,29 BYN; 399,00 RUB / 27,307 = 14,61 BYN.
        assertEquals(4229L, byn.convertToBase(1399, "USD"))
        assertEquals(1461L, byn.convertToBase(39900, "RUB"))
        assertEquals(106711L, byn.convertToBase(35299, "USD"))
        assertEquals(102482L, byn.convertToBase(33900, "USD"))
    }

    @Test
    fun `half a minor unit rounds away from zero`() {
        // 1 base = 2 USD, so 0,01 USD is 0,005 BYN: HALF_UP gives one minor unit, never zero.
        val halfMinor = FxSnapshot("BYN", mapOf("USD" to usdRate("BYN", "2")))
        assertEquals(1L, halfMinor.convertToBase(1, "USD"))
        val double = FxSnapshot("BYN", mapOf("USD" to usdRate("BYN", "0.5")))
        assertEquals(6L, double.convertToBase(3, "USD"))
    }

    @Test
    fun `the base currency fraction digits are respected`() {
        // JPY has no minor units: 1,00 USD against 0,005 JPY per USD is 200 yen, not 200,00.
        val yen = FxSnapshot("JPY", mapOf("USD" to usdRate("JPY", "0.005")))
        assertEquals(200L, yen.convertToBase(100, "USD"))
        // A quote without minor units works the same way: 500 JPY / 30 JPY per BYN = 16,67 BYN.
        val rubles = FxSnapshot("BYN", mapOf("JPY" to usdRate("BYN", "30")))
        assertEquals(1667L, rubles.convertToBase(500, "JPY"))
    }

    @Test
    fun `an amount already in the base currency is returned untouched`() {
        assertEquals(39900L, byn.convertToBase(39900, "BYN"))
        assertEquals(39900L, byn.convertToBase(39900, "byn"))
    }

    @Test
    fun `a currency with no rate cannot convert, so the original stays`() {
        assertNull(byn.convertToBase(999, "EUR"))
    }

    @Test
    fun `an unusable rate cannot convert`() {
        val broken = FxSnapshot("BYN", mapOf("USD" to usdRate("BYN", "0")))
        assertNull(broken.convertToBase(1399, "USD"))
    }

    @Test
    fun `the snapshot date is the newest date its rows report`() {
        val yesterday = date.minusDays(1)
        val mixed = FxSnapshot(
            "BYN",
            mapOf(
                "USD" to FxRate("BYN", "USD", BigDecimal("0.33"), yesterday),
                "RUB" to FxRate("BYN", "RUB", BigDecimal("27.3"), date),
            ),
        )
        assertEquals(date, mixed.date)
        assertNull(FxSnapshot("BYN", emptyMap()).date)
    }

    @Test
    fun `the snapshot names the currencies it can convert`() {
        assertEquals(setOf("RUB", "USD"), byn.quotes)
        assertEquals(BigDecimal("0.33079"), byn.rateFor("usd")?.rate)
        assertNull(byn.rateFor("EUR"))
    }

    private fun usdRate(base: String, rate: String) =
        FxRate(base = base, quote = "USD", rate = BigDecimal(rate), date = date)
}

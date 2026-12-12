package com.diy.paymenttracker.data.fx

import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The v2 payload as probed on 2026-12-12: an array of dated rows, one per quoted currency, plus the
 * 422 body that names the rejected currency. REQ-26, REQ-27, INV-5, INV-7.
 */
class FrankfurterPayloadTest {

    private val liveBody =
        """[{"date":"2026-12-12","base":"BYN","quote":"RUB","rate":27.307},""" +
            """{"date":"2026-12-12","base":"BYN","quote":"USD","rate":0.33079}]"""

    @Test
    fun `parses the array of dated rows into a snapshot`() {
        val result = FrankfurterPayload.parse(liveBody, "BYN", listOf("RUB", "USD"))

        val snapshot = (result as FxFetch.Success).snapshot
        assertEquals("BYN", snapshot.base)
        assertEquals(LocalDate.of(2026, 12, 12), snapshot.date)
        assertEquals(setOf("RUB", "USD"), snapshot.quotes)
        assertEquals(0, BigDecimal("0.33079").compareTo(snapshot.rateFor("USD")?.rate))
        assertEquals(0, BigDecimal("27.307").compareTo(snapshot.rateFor("RUB")?.rate))
    }

    @Test
    fun `the row keys need not be in a fixed order`() {
        val reordered = """[{"rate":0.5,"quote":"USD","date":"2026-12-12","base":"BYN"}]"""

        val snapshot = (FrankfurterPayload.parse(reordered, "BYN", listOf("USD")) as FxFetch.Success).snapshot

        assertEquals(0, BigDecimal("0.5").compareTo(snapshot.rateFor("USD")?.rate))
    }

    @Test
    fun `a 200 that omits a requested quote is an error, never a partial snapshot`() {
        // This is the exact v1 failure mode: BYN silently dropped from an HTTP 200 answer.
        val onlyRub = """[{"date":"2026-12-12","base":"BYN","quote":"RUB","rate":27.307}]"""

        val result = FrankfurterPayload.parse(onlyRub, "BYN", listOf("RUB", "USD"))

        val failure = (result as FxFetch.Failure)
        assertEquals(FxFailure.MALFORMED, failure.kind)
        assertTrue(failure.message.contains("USD"))
    }

    @Test
    fun `an empty array is an error rather than an empty snapshot`() {
        val failure = FrankfurterPayload.parse("[]", "BYN", listOf("USD")) as FxFetch.Failure

        assertEquals(FxFailure.MALFORMED, failure.kind)
    }

    @Test
    fun `rows for another base are ignored and then counted as missing`() {
        val wrongBase = """[{"date":"2026-12-12","base":"USD","quote":"RUB","rate":27.3}]"""

        val failure = FrankfurterPayload.parse(wrongBase, "BYN", listOf("RUB")) as FxFetch.Failure

        assertEquals(FxFailure.MALFORMED, failure.kind)
    }

    @Test
    fun `the rejected currency message is extracted from the 422 body`() {
        assertEquals(
            "invalid currency: XXX",
            FrankfurterPayload.message("""{"status":422,"message":"invalid currency: XXX"}"""),
        )
        assertEquals(null, FrankfurterPayload.message("""[{"date":"2026-12-12"}]"""))
        assertEquals(null, FrankfurterPayload.message(null))
    }
}

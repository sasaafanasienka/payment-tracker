package com.diy.paymenttracker.data.fx

import com.diy.paymenttracker.testing.StubHttpServer
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * REQ-26, REQ-27, REQ-31 and INV-7 against a local stub of the endpoint: the exact request that
 * leaves the app, the payload it accepts, and every failure it must report instead of hiding.
 */
class FrankfurterFxSourceTest {

    private val liveBody =
        """[{"date":"2026-12-12","base":"BYN","quote":"RUB","rate":27.307},""" +
            """{"date":"2026-12-12","base":"BYN","quote":"USD","rate":0.33079}]"""

    @Test
    fun `sends exactly one GET to the v2 path carrying the base and the sorted quotes`() = runBlocking {
        StubHttpServer(status = 200, body = liveBody).use { server ->
            val result = FrankfurterFxSource(endpoint = server.endpoint).fetch("BYN", listOf("USD", "RUB"))

            assertEquals("GET /v2/rates?base=BYN&quotes=RUB,USD HTTP/1.1", server.awaitRequest())
            assertEquals("one call, no retry", 1, server.requests.size)

            val snapshot = (result as FxFetch.Success).snapshot
            assertEquals("BYN", snapshot.base)
            assertEquals(LocalDate.of(2026, 12, 12), snapshot.date)
            assertEquals(setOf("RUB", "USD"), snapshot.quotes)
        }
    }

    @Test
    fun `an unknown currency 422 is a real error carrying the endpoint's own message`() = runBlocking {
        val body = """{"status":422,"message":"invalid currency: XXX"}"""
        StubHttpServer(status = 422, body = body).use { server ->
            val result = FrankfurterFxSource(endpoint = server.endpoint).fetch("BYN", listOf("XXX"))

            val failure = result as FxFetch.Failure
            assertEquals(FxFailure.REJECTED, failure.kind)
            assertTrue("the endpoint's message must reach the user: ${failure.message}", failure.message.contains("invalid currency: XXX"))
        }
    }

    @Test
    fun `an error status is an endpoint failure that keeps whatever is cached`() = runBlocking {
        StubHttpServer(status = 500, body = """{"error":"boom"}""").use { server ->
            val result = FrankfurterFxSource(endpoint = server.endpoint).fetch("BYN", listOf("USD"))

            val failure = result as FxFetch.Failure
            assertEquals(FxFailure.ENDPOINT, failure.kind)
            assertEquals("HTTP 500", failure.message)
        }
    }

    @Test
    fun `a 200 that drops a requested quote is an error, never a silent partial answer`() = runBlocking {
        val onlyRub = """[{"date":"2026-12-12","base":"BYN","quote":"RUB","rate":27.307}]"""
        StubHttpServer(status = 200, body = onlyRub).use { server ->
            val result = FrankfurterFxSource(endpoint = server.endpoint).fetch("BYN", listOf("RUB", "USD"))

            val failure = result as FxFetch.Failure
            assertEquals(FxFailure.MALFORMED, failure.kind)
            assertTrue(failure.message.contains("USD"))
        }
    }

    @Test
    fun `a body that is not the documented payload is a parse failure, not a crash`() = runBlocking {
        StubHttpServer(status = 200, body = "<html>maintenance</html>").use { server ->
            val result = FrankfurterFxSource(endpoint = server.endpoint).fetch("BYN", listOf("USD"))

            assertEquals(FxFailure.MALFORMED, (result as FxFetch.Failure).kind)
        }
    }

    @Test
    fun `an unreachable endpoint is reported as offline so the cache can answer`() = runBlocking {
        val server = StubHttpServer(status = 200, body = liveBody)
        val endpoint = server.endpoint
        server.close()

        val failure = FrankfurterFxSource(endpoint = endpoint).fetch("BYN", listOf("USD")) as FxFetch.Failure

        assertEquals(FxFailure.OFFLINE, failure.kind)
    }

    @Test
    fun `a code that cannot be an ISO 4217 code never reaches the network`() = runBlocking {
        StubHttpServer(status = 200, body = liveBody).use { server ->
            val result = FrankfurterFxSource(endpoint = server.endpoint).fetch("BYN", listOf("US"))

            assertEquals(FxFailure.REJECTED, (result as FxFetch.Failure).kind)
            assertEquals("no request should have been sent", 0, server.requests.size)
        }
    }

    @Test
    fun `a successful fetch answers a dated snapshot`() = runBlocking {
        StubHttpServer(status = 200, body = liveBody).use { server ->
            val snapshot = (FrankfurterFxSource(endpoint = server.endpoint).fetch("BYN", listOf("USD")) as FxFetch.Success).snapshot

            assertEquals(LocalDate.of(2026, 12, 12), snapshot.date)
            assertEquals(4229L, snapshot.convertToBase(1399, "USD"))
        }
    }
}

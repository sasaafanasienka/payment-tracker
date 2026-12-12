package com.diy.paymenttracker.data.fx

import com.diy.paymenttracker.testing.InMemoryFxSnapshotCache
import com.diy.paymenttracker.testing.RecordingFxSource
import com.diy.paymenttracker.testing.fxSnapshot
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * REQ-27, REQ-28, REQ-31 and REQ-32 through the fetch policy: the cache answers first, a snapshot
 * dated today makes no request, a stale one is refreshed once, and a failure never costs the user
 * the figures they already had.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FxRatesRepositoryTest {

    private val dispatcher = kotlinx.coroutines.test.StandardTestDispatcher()

    private val today = LocalDate.of(2026, 12, 12)
    private val yesterday = today.minusDays(1)
    private val clock: Clock = Clock.fixed(today.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC)

    private val stale = fxSnapshot("BYN", yesterday, "USD" to "0.33")
    private val fresh = fxSnapshot("BYN", today, "USD" to "0.33079")

    @Test
    fun `the cached snapshot is readable before the first request is made`() = runTest(dispatcher) {
        val source = RecordingFxSource(FxFetch.Success(fresh))
        val repository = FxRatesRepository(source, cacheOf(stale), clock, testScope())

        repository.ensureRates("BYN", setOf("USD"))

        // Synchronous: the state already converts, and the request has not run yet (REQ-28).
        assertEquals(stale, repository.state.value.snapshot)
        assertTrue(repository.state.value.isRefreshing)
        assertEquals(0, source.calls.size)

        advanceUntilIdle()
        assertEquals(1, source.calls.size)
        assertEquals(fresh, repository.state.value.snapshot)
        assertEquals(FxStatus.Fresh(today), repository.state.value.status)
    }

    @Test
    fun `a snapshot already dated today makes no request at all`() = runTest(dispatcher) {
        val source = RecordingFxSource(FxFetch.Success(fresh))
        val repository = FxRatesRepository(source, cacheOf(fresh), clock, testScope())

        repository.ensureRates("BYN", setOf("USD"))
        advanceUntilIdle()

        assertEquals(0, source.calls.size)
        assertEquals(today, repository.state.value.rateDate)
    }

    @Test
    fun `a stale snapshot is refreshed once and reports the new rate date`() = runTest(dispatcher) {
        val source = RecordingFxSource(FxFetch.Success(fresh))
        val repository = FxRatesRepository(source, cacheOf(stale), clock, testScope())

        repository.ensureRates("BYN", setOf("USD"))
        advanceUntilIdle()

        assertEquals(listOf("BYN" to listOf("USD")), source.calls)
        assertEquals(today, repository.state.value.rateDate)
    }

    @Test
    fun `a failed request keeps the cached snapshot so the originals and dates stay`() = runTest(dispatcher) {
        val failure = FxFetch.Failure(FxFailure.OFFLINE, "нет сети")
        val repository = FxRatesRepository(RecordingFxSource(failure), cacheOf(stale), clock, testScope())

        repository.ensureRates("BYN", setOf("USD"))
        advanceUntilIdle()

        assertEquals(stale, repository.state.value.snapshot)
        assertEquals(yesterday, repository.state.value.rateDate)
        assertEquals(FxStatus.Failed(failure), repository.state.value.status)
    }

    @Test
    fun `a cached-fallback answer is reported with the date it belongs to`() = runTest(dispatcher) {
        val failure = FxFetch.Failure(FxFailure.ENDPOINT, "HTTP 500")
        val repository = FxRatesRepository(
            RecordingFxSource(FxFetch.Stale(stale, failure)),
            cacheOf(stale),
            clock,
            testScope(),
        )

        repository.ensureRates("BYN", setOf("USD"))
        advanceUntilIdle()

        assertEquals(FxStatus.Cached(yesterday, failure), repository.state.value.status)
        assertEquals(yesterday, repository.state.value.rateDate)
    }

    @Test
    fun `only one request can be in flight, however often the screen asks`() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val calls = mutableListOf<String>()
        val source = object : FxRateSource {
            override suspend fun fetch(base: String, quotes: List<String>): FxFetch {
                calls += base
                gate.await()
                return FxFetch.Success(fresh)
            }
        }
        val repository = FxRatesRepository(source, InMemoryFxSnapshotCache(), clock, testScope())

        repository.ensureRates("BYN", setOf("USD"))
        repository.ensureRates("BYN", setOf("USD"))
        repository.ensureRates("BYN", setOf("USD", "RUB"))
        advanceUntilIdle()

        assertEquals(1, calls.size)
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(fresh, repository.state.value.snapshot)
    }

    @Test
    fun `a base and quote set that failed is not retried on its own`() = runTest(dispatcher) {
        val source = RecordingFxSource(FxFetch.Failure(FxFailure.OFFLINE, "нет сети"))
        val repository = FxRatesRepository(source, InMemoryFxSnapshotCache(), clock, testScope())

        repository.ensureRates("BYN", setOf("USD"))
        advanceUntilIdle()
        repository.ensureRates("BYN", setOf("USD"))
        advanceUntilIdle()

        assertEquals("no retry storm: the user's refresh is the only way back", 1, source.calls.size)
    }

    @Test
    fun `the refresh action issues exactly one request even when today's snapshot exists`() = runTest(dispatcher) {
        val source = RecordingFxSource(FxFetch.Success(fresh))
        val repository = FxRatesRepository(source, cacheOf(fresh), clock, testScope())

        repository.ensureRates("BYN", setOf("USD"))
        advanceUntilIdle()
        assertEquals(0, source.calls.size)

        repository.refresh("BYN", setOf("USD"))
        advanceUntilIdle()

        assertEquals(1, source.calls.size)
        assertEquals(today, repository.state.value.rateDate)
        assertEquals(FxStatus.Fresh(today), repository.state.value.status)
    }

    @Test
    fun `changing the base currency loads that base's own cache`() = runTest(dispatcher) {
        val usdSnapshot = fxSnapshot("USD", yesterday, "EUR" to "0.86")
        val cache = InMemoryFxSnapshotCache(mutableMapOf("BYN" to stale, "USD" to usdSnapshot))
        val repository = FxRatesRepository(RecordingFxSource(), cache, clock, testScope())

        repository.ensureRates("BYN", setOf("USD"))
        assertEquals("BYN", repository.state.value.base)
        assertEquals(stale, repository.state.value.snapshot)

        repository.ensureRates("USD", setOf("EUR"))
        assertEquals("USD", repository.state.value.base)
        assertEquals(usdSnapshot, repository.state.value.snapshot)
        advanceUntilIdle()
    }

    @Test
    fun `a base with nothing cached and no quotes has nothing to ask for`() = runTest(dispatcher) {
        val source = RecordingFxSource(FxFetch.Success(fresh))
        val repository = FxRatesRepository(source, InMemoryFxSnapshotCache(), clock, testScope())

        repository.ensureRates("BYN", setOf("BYN"))
        advanceUntilIdle()

        assertEquals(0, source.calls.size)
        assertNull(repository.state.value.snapshot)
    }

    private fun testScope() = CoroutineScope(dispatcher + SupervisorJob())

    private fun cacheOf(vararg snapshots: com.diy.paymenttracker.domain.FxSnapshot) =
        InMemoryFxSnapshotCache(snapshots.associateBy { it.base }.toMutableMap())
}

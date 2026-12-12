package com.diy.paymenttracker.data.fx

import com.diy.paymenttracker.testing.InMemoryFxSnapshotCache
import com.diy.paymenttracker.testing.RecordingFxSource
import com.diy.paymenttracker.testing.fxSnapshot
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The cached fallback of the research's recommendation 3: a success is stored with its date, and a
 * failure answers from that stored snapshot instead of blanking the screen (REQ-27, REQ-28, REQ-31).
 */
class CachedFxRateSourceTest {

    private val cached = fxSnapshot("BYN", LocalDate.of(2026, 12, 11), "USD" to "0.33")

    @Test
    fun `a fresh answer is cached with the date it reported`() = runBlocking {
        val cache = InMemoryFxSnapshotCache()
        val fresh = fxSnapshot("BYN", LocalDate.of(2026, 12, 12), "USD" to "0.34")
        val source = CachedFxRateSource(RecordingFxSource(FxFetch.Success(fresh)), cache)

        val result = source.fetch("BYN", listOf("USD"))

        assertEquals(fresh, (result as FxFetch.Success).snapshot)
        assertEquals(fresh, cache.read("BYN"))
    }

    @Test
    fun `a failed request is answered from the last dated snapshot`() = runBlocking {
        val cache = InMemoryFxSnapshotCache(mutableMapOf("BYN" to cached))
        val failure = FxFetch.Failure(FxFailure.OFFLINE, "нет сети")
        val source = CachedFxRateSource(RecordingFxSource(failure), cache)

        val stale = source.fetch("BYN", listOf("USD")) as FxFetch.Stale

        assertEquals(cached, stale.snapshot)
        assertEquals(LocalDate.of(2026, 12, 11), stale.snapshot.date)
        assertEquals(failure, stale.failure)
    }

    @Test
    fun `an endpoint rejection also falls back to the cache`() = runBlocking {
        val cache = InMemoryFxSnapshotCache(mutableMapOf("BYN" to cached))
        val rejected = FxFetch.Failure(FxFailure.REJECTED, "invalid currency: XXX")
        val source = CachedFxRateSource(RecordingFxSource(rejected), cache)

        val stale = source.fetch("BYN", listOf("USD")) as FxFetch.Stale

        assertEquals(FxFailure.REJECTED, stale.failure.kind)
        assertEquals(cached, stale.snapshot)
    }

    @Test
    fun `a failure with nothing cached stays a failure so the screen can say why`() = runBlocking {
        val failure = FxFetch.Failure(FxFailure.OFFLINE, "нет сети")
        val source = CachedFxRateSource(RecordingFxSource(failure), InMemoryFxSnapshotCache())

        val result = source.fetch("BYN", listOf("USD"))

        assertTrue(result is FxFetch.Failure)
        assertEquals("нет сети", (result as FxFetch.Failure).message)
    }
}

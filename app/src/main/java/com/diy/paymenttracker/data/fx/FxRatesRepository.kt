package com.diy.paymenttracker.data.fx

import com.diy.paymenttracker.domain.FxSnapshot
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The last outcome of a rate request, in a form the screens can word themselves. */
sealed interface FxStatus {

    /** Fresh rates dated [date] (REQ-32). */
    data class Fresh(val date: LocalDate?) : FxStatus

    /** The cached rates dated [date] answered because the request failed (REQ-28, REQ-31). */
    data class Cached(val date: LocalDate?, val failure: FxFetch.Failure) : FxStatus

    /** No rates at all: the request failed and nothing was cached (REQ-29). */
    data class Failed(val failure: FxFetch.Failure) : FxStatus
}

/**
 * What the app knows about rates right now. The snapshot is the cached one from the first frame
 * onwards, so no screen ever waits on the network to show money (REQ-28).
 */
data class FxRatesState(
    val base: String = "",
    val snapshot: FxSnapshot? = null,
    val isRefreshing: Boolean = false,
    val status: FxStatus? = null,
) {
    /** The date every converted figure belongs to — the date the screens show. */
    val rateDate: LocalDate?
        get() = snapshot?.date
}

/**
 * The seam the screens depend on, so a view-model test can answer without a network or a coroutine.
 */
interface FxRates {

    val state: StateFlow<FxRatesState>

    /** Non-blocking: makes a dated snapshot available for [quotes], fetching only when needed. */
    fun ensureRates(base: String, quotes: Set<String>)

    /** REQ-32: exactly one request for [base] and [quotes], even if a snapshot already exists. */
    fun refresh(base: String, quotes: Set<String>)
}

/**
 * Owns the cached snapshot and the fetch policy.
 *
 * - The cache is read synchronously, so the first frame already converts (REQ-28).
 * - A snapshot dated today is reused and makes no request at all (REQ-27, INV-5).
 * - At most one request is in flight, and a base-and-quotes set that already failed is not retried
 *   automatically — no retry storm; the user's refresh starts a new one (REQ-31, REQ-32).
 */
class FxRatesRepository(
    private val source: FxRateSource,
    private val cache: FxSnapshotCache,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) : FxRates {

    private val _state = MutableStateFlow(FxRatesState())
    override val state: StateFlow<FxRatesState> = _state.asStateFlow()

    private var inFlight: Job? = null
    private var attempted: Attempt? = null

    override fun ensureRates(base: String, quotes: Set<String>) {
        val cleanBase = base.trim().uppercase()
        val needed = cleanQuotes(quotes, cleanBase)
        loadCacheFor(cleanBase)
        if (needed.isEmpty()) return
        val snapshot = _state.value.snapshot
        val today = LocalDate.now(clock)
        if (snapshot != null && snapshot.date == today && snapshot.quotes.containsAll(needed)) {
            attempted = Attempt(cleanBase, needed)
            return
        }
        if (inFlight?.isActive == true) return
        if (attempted == Attempt(cleanBase, needed)) return
        request(cleanBase, needed)
    }

    override fun refresh(base: String, quotes: Set<String>) {
        val cleanBase = base.trim().uppercase()
        val needed = cleanQuotes(quotes, cleanBase)
        loadCacheFor(cleanBase)
        if (inFlight?.isActive == true) return
        request(cleanBase, needed)
    }

    private fun request(base: String, quotes: Set<String>) {
        attempted = Attempt(base, quotes)
        _state.value = _state.value.copy(base = base, isRefreshing = true)
        val job = scope.launch { fetch(base, quotes) }
        inFlight = job
        job.invokeOnCompletion { if (inFlight === job) inFlight = null }
    }

    private suspend fun fetch(base: String, quotes: Set<String>) {
        val outcome = source.fetch(base, quotes.toList())
        // A slow answer for a base the user has already left must not overwrite the new one.
        if (_state.value.base != base) return
        _state.value = when (outcome) {
            is FxFetch.Success -> FxRatesState(
                base = base,
                snapshot = outcome.snapshot,
                isRefreshing = false,
                status = FxStatus.Fresh(outcome.snapshot.date),
            )
            is FxFetch.Stale -> FxRatesState(
                base = base,
                snapshot = outcome.snapshot,
                isRefreshing = false,
                status = FxStatus.Cached(outcome.snapshot.date, outcome.failure),
            )
            is FxFetch.Failure -> _state.value.copy(
                base = base,
                isRefreshing = false,
                status = FxStatus.Failed(outcome),
            )
        }
    }

    /** The cached snapshot answers before the first request, and after a base-currency change. */
    private fun loadCacheFor(base: String) {
        val current = _state.value
        if (current.base == base && current.snapshot != null) return
        val cached = cache.read(base)
        _state.value = if (current.base == base) {
            current.copy(snapshot = cached)
        } else {
            FxRatesState(base = base, snapshot = cached)
        }
    }

    private fun cleanQuotes(quotes: Set<String>, base: String): Set<String> =
        quotes.map { it.trim().uppercase() }
            .filter { it.length == 3 && it != base }
            .toSet()

    private data class Attempt(val base: String, val quotes: Set<String>)
}

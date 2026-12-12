package com.diy.paymenttracker.data.fx

import com.diy.paymenttracker.domain.FxSnapshot

/** Why a rate request produced no fresh snapshot. */
enum class FxFailure {
    /** The device could not reach the endpoint at all (REQ-28). */
    OFFLINE,

    /** The endpoint answered a status that is not 200 (REQ-31). */
    ENDPOINT,

    /** The endpoint rejected a currency code and said why — a 422 (REQ-26). */
    REJECTED,

    /** The body was not the documented v2 payload, or omitted a requested quote. */
    MALFORMED,
}

/**
 * The outcome of one rate request. [Failure.message] is safe to put on screen: our own words, or
 * the endpoint's own message for a rejected currency (REQ-31, REQ-32).
 */
sealed interface FxFetch {

    /** A fresh, dated snapshot (REQ-26, REQ-27). */
    data class Success(val snapshot: FxSnapshot) : FxFetch

    /** No fresh rates; the cached snapshot answers instead (REQ-28, REQ-31). */
    data class Stale(val snapshot: FxSnapshot, val failure: Failure) : FxFetch

    data class Failure(val kind: FxFailure, val message: String) : FxFetch
}

/**
 * The seam the FX research asks for (recommendation 3): the repository and the screens depend on
 * this interface, so the provider is replaceable without touching a call site. `FrankfurterFxSource`
 * is the only implementation that opens a connection; the cached decorator wraps it.
 */
interface FxRateSource {
    suspend fun fetch(base: String, quotes: List<String>): FxFetch
}

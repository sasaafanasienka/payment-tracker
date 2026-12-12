package com.diy.paymenttracker.testing

import com.diy.paymenttracker.data.fx.FxRates
import com.diy.paymenttracker.data.fx.FxRatesState
import com.diy.paymenttracker.domain.FxRate
import com.diy.paymenttracker.domain.FxSnapshot
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The seam's test double: a fixed snapshot and a record of what the screens asked for, with no
 * coroutine and no socket. Used wherever a view model would otherwise need the rate repository.
 */
class InMemoryFxRates(
    val snapshot: FxSnapshot? = null,
    val base: String = snapshot?.base.orEmpty(),
    private val refreshing: Boolean = false,
) : FxRates {

    private val _state = MutableStateFlow(
        FxRatesState(base = base, snapshot = snapshot, isRefreshing = refreshing),
    )
    override val state: StateFlow<FxRatesState> = _state.asStateFlow()

    /** Every `ensureRates` call, in order. */
    val ensured = mutableListOf<Pair<String, Set<String>>>()

    /** Every `refresh` call, in order. */
    val refreshed = mutableListOf<Pair<String, Set<String>>>()

    override fun ensureRates(base: String, quotes: Set<String>) {
        ensured += base.uppercase() to quotes.map { it.uppercase() }.toSet()
    }

    override fun refresh(base: String, quotes: Set<String>) {
        refreshed += base.uppercase() to quotes.map { it.uppercase() }.toSet()
    }

    /** Replaces the state, so a test can act like a finished refresh. */
    fun emit(state: FxRatesState) {
        _state.value = state
    }
}

/** A snapshot built from `quote to rate` pairs, all dated [date]. */
fun fxSnapshot(
    base: String,
    date: LocalDate = LocalDate.of(2026, 12, 12),
    vararg rates: Pair<String, String>,
): FxSnapshot = FxSnapshot(
    base = base,
    rates = rates.associate { (quote, rate) ->
        quote to FxRate(base = base, quote = quote, rate = BigDecimal(rate), date = date)
    },
)

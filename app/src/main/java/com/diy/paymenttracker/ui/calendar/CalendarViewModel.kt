package com.diy.paymenttracker.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diy.paymenttracker.data.SubscriptionRepository
import com.diy.paymenttracker.data.fx.FxRates
import com.diy.paymenttracker.data.settings.SettingsRepository
import com.diy.paymenttracker.domain.CalendarDay
import com.diy.paymenttracker.domain.CalendarMonthModel
import com.diy.paymenttracker.domain.DisplayedMoney
import com.diy.paymenttracker.domain.FxSnapshot
import com.diy.paymenttracker.domain.MonthCalendar
import com.diy.paymenttracker.domain.MonthMoney
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * What the calendar screen draws: one built month, the selected day, today, and the base currency
 * with the dated rates every converted figure comes from (REQ-30).
 */
data class CalendarUiState(
    val month: CalendarMonthModel,
    val selectedDate: LocalDate?,
    val today: LocalDate,
    val hasSubscriptions: Boolean,
    val baseCurrency: String? = null,
    val rates: FxSnapshot? = null,
) {
    /** REQ-20: the payments of the selected day, when the user has selected one. */
    val selectedDay: CalendarDay?
        get() = selectedDate?.let { month.day(it) }

    /** REQ-21 + REQ-30: the month's money, converted when a dated rate allows it. */
    val monthMoney: MonthMoney
        get() = DisplayedMoney.totals(
            totals = month.totals,
            base = baseCurrency,
            snapshot = rates,
            annualTotals = month.annualTotals,
        )

    /** REQ-30: the selected day's money, converted the same way. */
    fun dayMoney(day: CalendarDay): MonthMoney =
        DisplayedMoney.totals(totals = day.totals, base = baseCurrency, snapshot = rates)
}

/**
 * Owns the two pieces of screen state the calendar adds — the shown month and the selected
 * day — and derives the month model from the stored subscriptions (REQ-13…REQ-22), converted into
 * the saved base currency with the cached rates (REQ-25, REQ-28, REQ-30).
 */
class CalendarViewModel(
    repository: SubscriptionRepository,
    clock: Clock = Clock.systemDefaultZone(),
    private val settings: SettingsRepository,
    private val fx: FxRates,
) : ViewModel() {

    private val today: LocalDate = LocalDate.now(clock)
    private val shownMonth = MutableStateFlow(YearMonth.now(clock))
    private val selectedDate = MutableStateFlow<LocalDate?>(today)

    val state: StateFlow<CalendarUiState> =
        combine(
            repository.observeSubscriptions(),
            shownMonth,
            selectedDate,
            settings.baseCurrency,
            fx.state,
        ) { subscriptions, month, selected, base, ratesState ->
            CalendarUiState(
                month = MonthCalendar.build(subscriptions, month),
                selectedDate = selected,
                today = today,
                hasSubscriptions = subscriptions.isNotEmpty(),
                baseCurrency = base,
                // The snapshot belongs to the base it was fetched for; a changed base ignores it.
                rates = ratesState.snapshot?.takeIf { ratesState.base == base },
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = CalendarUiState(
                month = MonthCalendar.build(emptyList(), YearMonth.now(clock)),
                selectedDate = today,
                today = today,
                hasSubscriptions = false,
                baseCurrency = settings.baseCurrency.value,
                rates = null,
            ),
        )

    init {
        // REQ-26: ask for exactly the currencies the saved subscriptions need, once per change.
        viewModelScope.launch {
            combine(repository.observeSubscriptions(), settings.baseCurrency) { subscriptions, base ->
                base to subscriptions.map { it.currency }.toSet()
            }
                .distinctUntilChanged()
                .collect { (base, quotes) -> fx.ensureRates(base, quotes) }
        }
    }

    /** REQ-16: one month back. The previous selection belongs to the month it was made in. */
    fun onPreviousMonth() = moveMonth(-1L)

    /** REQ-16: one month forward. */
    fun onNextMonth() = moveMonth(1L)

    /** REQ-20: tap a day to read its payments. */
    fun onSelectDate(date: LocalDate) {
        selectedDate.value = date
    }

    private fun moveMonth(months: Long) {
        shownMonth.value = shownMonth.value.plusMonths(months)
        selectedDate.value = null
    }
}

package com.diy.paymenttracker.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diy.paymenttracker.data.SubscriptionRepository
import com.diy.paymenttracker.domain.CalendarDay
import com.diy.paymenttracker.domain.CalendarMonthModel
import com.diy.paymenttracker.domain.MonthCalendar
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** What the calendar screen draws: one built month, the selected day, and today. */
data class CalendarUiState(
    val month: CalendarMonthModel,
    val selectedDate: LocalDate?,
    val today: LocalDate,
    val hasSubscriptions: Boolean,
) {
    /** REQ-20: the payments of the selected day, when the user has selected one. */
    val selectedDay: CalendarDay?
        get() = selectedDate?.let { month.day(it) }
}

/**
 * Owns the two pieces of screen state the calendar adds — the shown month and the selected
 * day — and derives the month model from the stored subscriptions (REQ-13…REQ-22).
 */
class CalendarViewModel(
    repository: SubscriptionRepository,
    clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    private val today: LocalDate = LocalDate.now(clock)
    private val shownMonth = MutableStateFlow(YearMonth.now(clock))
    private val selectedDate = MutableStateFlow<LocalDate?>(today)

    val state: StateFlow<CalendarUiState> =
        combine(repository.observeSubscriptions(), shownMonth, selectedDate) { subscriptions, month, selected ->
            CalendarUiState(
                month = MonthCalendar.build(subscriptions, month),
                selectedDate = selected,
                today = today,
                hasSubscriptions = subscriptions.isNotEmpty(),
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = CalendarUiState(
                month = MonthCalendar.build(emptyList(), YearMonth.now(clock)),
                selectedDate = today,
                today = today,
                hasSubscriptions = false,
            ),
        )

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

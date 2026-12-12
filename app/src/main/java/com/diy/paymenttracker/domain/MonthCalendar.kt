package com.diy.paymenttracker.domain

import java.time.LocalDate
import java.time.YearMonth

/** One day of the month with the subscriptions charged on it (REQ-14, REQ-15, REQ-20). */
data class CalendarDay(
    val date: LocalDate,
    val subscriptions: List<Subscription>,
) {
    val hasPayments: Boolean
        get() = subscriptions.isNotEmpty()

    /** REQ-15: an annual payment is marked distinctly from an ordinary one. */
    val hasAnnual: Boolean
        get() = subscriptions.any { it.intervalUnit == IntervalUnit.YEAR }

    val totals: List<MoneyTotal>
        get() = Totals.byCurrency(subscriptions)
}

/**
 * A grid cell. It always names a real date, but only cells inside the shown month carry a
 * [day]: the neighbouring month's days pad the rows and stay unmarked and unselectable,
 * exactly as the approved mockup draws them.
 */
data class CalendarCell(
    val date: LocalDate,
    val inMonth: Boolean,
    val day: CalendarDay?,
) {
    val hasPayments: Boolean
        get() = day?.hasPayments == true

    val hasAnnual: Boolean
        get() = day?.hasAnnual == true
}

/** Everything the calendar screen draws for one month, built once off the stored records. */
data class CalendarMonthModel(
    val month: YearMonth,
    val weeks: List<List<CalendarCell>>,
    /** REQ-21: the month total, one entry per payment currency. */
    val totals: List<MoneyTotal>,
    /** The annual share of [totals], per currency — "из них годовых" in the hero card. */
    val annualTotals: List<MoneyTotal>,
    /** Every occurrence in the month, so a daily interval counts each of its days. */
    val paymentCount: Int,
) {
    val cells: List<CalendarCell>
        get() = weeks.flatten()

    fun cell(date: LocalDate): CalendarCell? = cells.firstOrNull { it.date == date }

    fun day(date: LocalDate): CalendarDay? = cell(date)?.day

    val daysWithPayments: List<CalendarDay>
        get() = cells.mapNotNull { it.day }.filter { it.hasPayments }
}

object MonthCalendar {

    const val COLUMNS = 7

    /** Builds the month's grid and totals from the stored subscriptions (REQ-13…REQ-22). */
    fun build(subscriptions: List<Subscription>, month: YearMonth): CalendarMonthModel {
        // Occurrences, not subscriptions: a daily interval is charged many times in one month.
        val occurrences = subscriptions.flatMap { subscription ->
            PaymentSchedule.occurrencesIn(subscription, month).map { date -> date to subscription }
        }
        val byDate: Map<LocalDate, List<Subscription>> =
            occurrences.groupBy({ it.first }, { it.second })
        val weeks = weeksOf(month).map { week ->
            week.map { date ->
                val inMonth = YearMonth.from(date) == month
                CalendarCell(
                    date = date,
                    inMonth = inMonth,
                    day = if (inMonth) CalendarDay(date, byDate[date].orEmpty()) else null,
                )
            }
        }
        val billed = occurrences.map { it.second }
        return CalendarMonthModel(
            month = month,
            weeks = weeks,
            totals = Totals.byCurrency(billed),
            annualTotals = Totals.byCurrency(billed.filter { it.intervalUnit == IntervalUnit.YEAR }),
            paymentCount = occurrences.size,
        )
    }

    /**
     * Whole Monday-first weeks covering [month], padded with the neighbouring months' days so
     * every row holds exactly seven cells (REQ-13).
     */
    fun weeksOf(month: YearMonth): List<List<LocalDate>> {
        val first = month.atDay(1)
        val leading = first.dayOfWeek.value - 1 // Monday = 1 ... Sunday = 7
        val start = first.minusDays(leading.toLong())
        val length = month.lengthOfMonth()
        val trailing = (COLUMNS - (leading + length) % COLUMNS) % COLUMNS
        val cells = leading + length + trailing
        return (0 until cells step COLUMNS).map { offset ->
            (0 until COLUMNS).map { column -> start.plusDays((offset + column).toLong()) }
        }
    }
}

package com.diy.paymenttracker.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.min

/**
 * Steps a subscription forward from its first payment date by its interval unit and count
 * (REQ-17, INV-3). A month is not a number of days: `MONTH` and `YEAR` advance the calendar
 * month and clamp a missing day to that month's last day (REQ-18), while only `DAY` and `WEEK`
 * take a day step — so "every 30 days" and "every month" never collapse into one another.
 *
 * Occurrence [occurrence] is always derived from the stored anchor, never from a previously
 * clamped date, so a subscription anchored on the 31st returns to the 31st after February.
 */
object PaymentSchedule {

    /** The [index]-th payment, where 0 is the stored first payment date. */
    fun occurrence(subscription: Subscription, index: Long): LocalDate {
        require(index >= 0L) { "occurrence index must not be negative: $index" }
        val count = stepCount(subscription)
        val anchor = subscription.firstPaymentDate
        return when (subscription.intervalUnit) {
            IntervalUnit.DAY -> anchor.plusDays(index * count)
            IntervalUnit.WEEK -> anchor.plusDays(index * count * DAYS_PER_WEEK)
            IntervalUnit.MONTH -> steppedMonth(anchor, index * count)
            IntervalUnit.YEAR -> steppedMonth(anchor, index * count * MONTHS_PER_YEAR)
        }
    }

    /** Every payment due inside [month], in date order (REQ-14, REQ-17). */
    fun occurrencesIn(subscription: Subscription, month: YearMonth): List<LocalDate> {
        val first = month.atDay(1)
        val last = month.atEndOfMonth()
        val dates = mutableListOf<LocalDate>()
        var index = firstIndexOnOrAfter(subscription, first)
        while (true) {
            val date = occurrence(subscription, index)
            if (date.isAfter(last)) return dates
            dates += date
            index += 1L
        }
    }

    /** The first payment on or after [date] — the "next due date" of REQ-23. */
    fun nextDueOnOrAfter(subscription: Subscription, date: LocalDate): LocalDate =
        occurrence(subscription, firstIndexOnOrAfter(subscription, date))

    /** The first occurrence index whose date is not before [date]. */
    fun firstIndexOnOrAfter(subscription: Subscription, date: LocalDate): Long {
        val anchor = subscription.firstPaymentDate
        if (!date.isAfter(anchor)) return 0L
        val count = stepCount(subscription)
        val estimate = when (subscription.intervalUnit) {
            IntervalUnit.DAY -> ceilDiv(ChronoUnit.DAYS.between(anchor, date), count)
            IntervalUnit.WEEK ->
                ceilDiv(ChronoUnit.DAYS.between(anchor, date), count * DAYS_PER_WEEK)
            IntervalUnit.MONTH -> ceilDiv(monthsBetween(anchor, date), count)
            IntervalUnit.YEAR ->
                ceilDiv(monthsBetween(anchor, date), count * MONTHS_PER_YEAR)
        }
        var index = estimate.coerceAtLeast(0L)
        // A clamped month day can sit before the estimate's day-of-month, so settle it exactly.
        while (index > 0L && !occurrence(subscription, index - 1L).isBefore(date)) index -= 1L
        while (occurrence(subscription, index).isBefore(date)) index += 1L
        return index
    }

    /** At least one: a stored count is validated on the way in, and zero would not advance. */
    private fun stepCount(subscription: Subscription): Long =
        subscription.intervalCount.coerceAtLeast(1).toLong()

    /** The anchor's month advanced by [months], with its day clamped to that month's length. */
    private fun steppedMonth(anchor: LocalDate, months: Long): LocalDate {
        val target = YearMonth.from(anchor).plusMonths(months)
        return target.atDay(min(anchor.dayOfMonth, target.lengthOfMonth()))
    }

    private fun monthsBetween(anchor: LocalDate, date: LocalDate): Long =
        ChronoUnit.MONTHS.between(YearMonth.from(anchor), YearMonth.from(date))

    private fun ceilDiv(value: Long, step: Long): Long =
        if (value <= 0L || step <= 0L) 0L else (value + step - 1L) / step

    private const val DAYS_PER_WEEK = 7L
    private const val MONTHS_PER_YEAR = 12L
}

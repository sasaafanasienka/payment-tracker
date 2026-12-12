package com.diy.paymenttracker.domain

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * REQ-17, REQ-18, REQ-19 and REQ-23, and INV-3, on the arithmetic itself: the one place where a
 * wrong number quietly costs the user money.
 */
class PaymentScheduleTest {

    @Test
    fun `a monthly step into a shorter month clamps and the next step returns to the anchor`() {
        val subscription = monthly(LocalDate.of(2026, 1, 31))

        assertEquals(listOf(LocalDate.of(2026, 1, 31)), occurrences(subscription, 2026, 1))
        assertEquals(listOf(LocalDate.of(2026, 2, 28)), occurrences(subscription, 2026, 2))
        assertEquals(listOf(LocalDate.of(2026, 3, 31)), occurrences(subscription, 2026, 3))
        assertEquals(listOf(LocalDate.of(2026, 4, 30)), occurrences(subscription, 2026, 4))
        assertEquals(listOf(LocalDate.of(2026, 5, 31)), occurrences(subscription, 2026, 5))
        // The clamp is derived from the anchor, not from the clamped February date.
        assertEquals(LocalDate.of(2026, 2, 28), PaymentSchedule.occurrence(subscription, 1))
        assertEquals(LocalDate.of(2026, 3, 31), PaymentSchedule.occurrence(subscription, 2))
    }

    @Test
    fun `february keeps the 29th in a leap year and clamps in a common year`() {
        val subscription = monthly(LocalDate.of(2024, 1, 31))

        assertEquals(listOf(LocalDate.of(2024, 2, 29)), occurrences(subscription, 2024, 2))
        assertEquals(listOf(LocalDate.of(2024, 3, 31)), occurrences(subscription, 2024, 3))
        assertEquals(listOf(LocalDate.of(2025, 2, 28)), occurrences(subscription, 2025, 2))
        assertEquals(listOf(LocalDate.of(2028, 2, 29)), occurrences(subscription, 2028, 2))
    }

    @Test
    fun `an annual subscription on 29 february clamps and returns in the next leap year`() {
        val subscription = yearly(LocalDate.of(2024, 2, 29))

        assertEquals(listOf(LocalDate.of(2024, 2, 29)), occurrences(subscription, 2024, 2))
        assertEquals(listOf(LocalDate.of(2025, 2, 28)), occurrences(subscription, 2025, 2))
        assertEquals(listOf(LocalDate.of(2027, 2, 28)), occurrences(subscription, 2027, 2))
        assertEquals(listOf(LocalDate.of(2028, 2, 29)), occurrences(subscription, 2028, 2))
    }

    @Test
    fun `an annual payment lands once in its own month and nowhere else`() {
        val subscription = yearly(LocalDate.of(2026, 10, 20))

        assertEquals(listOf(LocalDate.of(2026, 10, 20)), occurrences(subscription, 2026, 10))
        assertTrue(occurrences(subscription, 2026, 9).isEmpty())
        assertTrue(occurrences(subscription, 2026, 11).isEmpty())
        assertEquals(listOf(LocalDate.of(2027, 10, 20)), occurrences(subscription, 2027, 10))
        assertTrue(occurrences(subscription, 2027, 11).isEmpty())
    }

    @Test
    fun `every 30 days drifts off the monthly dates across month boundaries`() {
        val subscription = everyDays(LocalDate.of(2026, 10, 24), 30)

        assertEquals(listOf(LocalDate.of(2026, 10, 24)), occurrences(subscription, 2026, 10))
        assertEquals(listOf(LocalDate.of(2026, 11, 23)), occurrences(subscription, 2026, 11))
        assertEquals(listOf(LocalDate.of(2026, 12, 23)), occurrences(subscription, 2026, 12))
        assertEquals(listOf(LocalDate.of(2027, 1, 22)), occurrences(subscription, 2027, 1))
        assertEquals(listOf(LocalDate.of(2027, 2, 21)), occurrences(subscription, 2027, 2))
        assertEquals(listOf(LocalDate.of(2027, 3, 23)), occurrences(subscription, 2027, 3))
    }

    @Test
    fun `a month is not 30 days`() {
        val monthly = monthly(LocalDate.of(2026, 10, 24))
        val everyThirtyDays = everyDays(LocalDate.of(2026, 10, 24), 30)

        assertEquals(listOf(LocalDate.of(2026, 11, 24)), occurrences(monthly, 2026, 11))
        assertEquals(listOf(LocalDate.of(2026, 11, 23)), occurrences(everyThirtyDays, 2026, 11))
        assertNotEquals(
            occurrences(monthly, 2026, 11),
            occurrences(everyThirtyDays, 2026, 11),
        )
        // ... and by December the two intervals sit two days apart.
        assertNotEquals(
            occurrences(monthly, 2026, 12),
            occurrences(everyThirtyDays, 2026, 12),
        )
    }

    @Test
    fun `every two weeks steps fourteen days and crosses the month boundary`() {
        val subscription = subscription(IntervalUnit.WEEK, 2, LocalDate.of(2026, 10, 1))

        assertEquals(
            listOf(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 15), LocalDate.of(2026, 10, 29)),
            occurrences(subscription, 2026, 10),
        )
        assertEquals(
            listOf(LocalDate.of(2026, 11, 12), LocalDate.of(2026, 11, 26)),
            occurrences(subscription, 2026, 11),
        )
    }

    @Test
    fun `a daily interval occurs on every day of the month`() {
        val subscription = everyDays(LocalDate.of(2026, 10, 1), 1)

        val dates = occurrences(subscription, 2026, 10)

        assertEquals(31, dates.size)
        assertEquals(LocalDate.of(2026, 10, 1), dates.first())
        assertEquals(LocalDate.of(2026, 10, 31), dates.last())
        assertEquals(28, occurrences(subscription, 2027, 2).size)
    }

    @Test
    fun `a month before the first payment holds no occurrence`() {
        val subscription = monthly(LocalDate.of(2026, 10, 15))

        assertTrue(occurrences(subscription, 2026, 9).isEmpty())
        assertTrue(occurrences(subscription, 2025, 10).isEmpty())
    }

    @Test
    fun `the next due date is the first occurrence on or after the given day`() {
        val netflix = monthly(LocalDate.of(2026, 10, 15))

        assertEquals(LocalDate.of(2026, 12, 15), PaymentSchedule.nextDueOnOrAfter(netflix, LocalDate.of(2026, 12, 12)))
        assertEquals(LocalDate.of(2026, 12, 15), PaymentSchedule.nextDueOnOrAfter(netflix, LocalDate.of(2026, 12, 15)))
        assertEquals(LocalDate.of(2026, 10, 15), PaymentSchedule.nextDueOnOrAfter(netflix, LocalDate.of(2026, 10, 15)))
        assertEquals(LocalDate.of(2026, 10, 15), PaymentSchedule.nextDueOnOrAfter(netflix, LocalDate.of(2020, 1, 1)))
    }

    @Test
    fun `the next due date follows the same drifting arithmetic`() {
        val yandex = everyDays(LocalDate.of(2026, 10, 24), 30)
        val adobe = yearly(LocalDate.of(2026, 10, 20))

        assertEquals(LocalDate.of(2026, 12, 23), PaymentSchedule.nextDueOnOrAfter(yandex, LocalDate.of(2026, 11, 24)))
        assertEquals(LocalDate.of(2027, 10, 20), PaymentSchedule.nextDueOnOrAfter(adobe, LocalDate.of(2026, 11, 1)))
        assertEquals(LocalDate.of(2026, 10, 20), PaymentSchedule.nextDueOnOrAfter(adobe, LocalDate.of(2026, 10, 20)))
    }

    @Test
    fun `the next due date of a clamped month stays inside that month`() {
        val subscription = monthly(LocalDate.of(2026, 1, 31))

        assertEquals(LocalDate.of(2026, 2, 28), PaymentSchedule.nextDueOnOrAfter(subscription, LocalDate.of(2026, 2, 1)))
        assertEquals(LocalDate.of(2026, 3, 31), PaymentSchedule.nextDueOnOrAfter(subscription, LocalDate.of(2026, 3, 1)))
    }

    private fun occurrences(subscription: Subscription, year: Int, month: Int): List<LocalDate> =
        PaymentSchedule.occurrencesIn(subscription, YearMonth.of(year, month))

    private fun monthly(first: LocalDate) = subscription(IntervalUnit.MONTH, 1, first)

    private fun yearly(first: LocalDate) = subscription(IntervalUnit.YEAR, 1, first)

    private fun everyDays(first: LocalDate, count: Int) = subscription(IntervalUnit.DAY, count, first)

    private fun subscription(unit: IntervalUnit, count: Int, first: LocalDate) = Subscription(
        name = "Тест",
        amountMinor = 1399L,
        currency = "USD",
        intervalUnit = unit,
        intervalCount = count,
        firstPaymentDate = first,
    )
}

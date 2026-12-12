package com.diy.paymenttracker.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * REQ-13, REQ-14, REQ-15, REQ-19, REQ-21 and REQ-22 at the month level: the grid edges, the
 * markers, and the per-currency totals.
 */
class MonthCalendarTest {

    @Test
    fun `the grid is monday first and every row holds seven cells`() {
        val weeks = MonthCalendar.weeksOf(YearMonth.of(2026, 10))

        weeks.forEach { week ->
            assertEquals(7, week.size)
            assertEquals(DayOfWeek.MONDAY, week.first().dayOfWeek)
        }
        // 1 October 2026 is a Thursday, so three days of September lead the grid in.
        assertEquals(LocalDate.of(2026, 9, 28), weeks.first().first())
        (1..31).forEach { day ->
            assertEquals(1, weeks.flatten().count { it == LocalDate.of(2026, 10, day) })
        }
    }

    @Test
    fun `a month starting on sunday is led by six cells of the previous month`() {
        val weeks = MonthCalendar.weeksOf(YearMonth.of(2026, 11))

        // 1 November 2026 is a Sunday.
        assertEquals(LocalDate.of(2026, 10, 26), weeks.first().first())
        assertEquals(LocalDate.of(2026, 11, 1), weeks.first().last())
        assertEquals(6, weeks.size)
    }

    @Test
    fun `a month starting on monday needs no leading cells`() {
        val weeks = MonthCalendar.weeksOf(YearMonth.of(2026, 6))

        // 1 June 2026 is a Monday.
        assertEquals(LocalDate.of(2026, 6, 1), weeks.first().first())
        assertEquals(5, weeks.size)
        assertEquals(
            LocalDate.of(2026, 6, 30),
            weeks.flatten().last { YearMonth.from(it) == YearMonth.of(2026, 6) },
        )
    }

    @Test
    fun `a leap february keeps all 29 days in its cells`() {
        val model = MonthCalendar.build(emptyList(), YearMonth.of(2028, 2))

        assertEquals(29, model.cells.count { it.inMonth })
        assertTrue(model.cells.any { it.date == LocalDate.of(2028, 2, 29) && it.inMonth })
    }

    @Test
    fun `the month total groups by currency and counts the annual payment once`() {
        val model = MonthCalendar.build(octoberSubscriptions(), YearMonth.of(2026, 10))

        // Sorted by currency code, and never added together (REQ-21).
        assertEquals(
            listOf(MoneyTotal("RUB", 39900L), MoneyTotal("USD", 35299L)),
            model.totals,
        )
        assertEquals("352,99 USD", model.totals.single { it.currency == "USD" }.formatted)
        assertEquals("399,00 RUB", model.totals.single { it.currency == "RUB" }.formatted)
        assertEquals(listOf(MoneyTotal("USD", 33900L)), model.annualTotals)
        assertEquals(3, model.paymentCount)
    }

    @Test
    fun `the annual payment is marked in its own month only`() {
        val adobe = yearly(LocalDate.of(2026, 10, 20))

        assertEquals(0, MonthCalendar.build(listOf(adobe), YearMonth.of(2026, 11)).paymentCount)
        assertTrue(MonthCalendar.build(listOf(adobe), YearMonth.of(2026, 9)).daysWithPayments.isEmpty())
        assertEquals(1, MonthCalendar.build(listOf(adobe), YearMonth.of(2027, 10)).paymentCount)
    }

    @Test
    fun `every due day is marked and only the annual one carries the annual marker`() {
        val model = MonthCalendar.build(octoberSubscriptions(), YearMonth.of(2026, 10))

        assertEquals(
            listOf(LocalDate.of(2026, 10, 15), LocalDate.of(2026, 10, 20), LocalDate.of(2026, 10, 24)),
            model.daysWithPayments.map { it.date },
        )
        assertTrue(model.day(LocalDate.of(2026, 10, 20))!!.hasAnnual)
        assertFalse(model.day(LocalDate.of(2026, 10, 15))!!.hasAnnual)
        assertFalse(model.day(LocalDate.of(2026, 10, 24))!!.hasAnnual)
        assertTrue(model.cell(LocalDate.of(2026, 10, 15))!!.hasPayments)
        assertFalse(model.cell(LocalDate.of(2026, 10, 16))!!.hasPayments)
    }

    @Test
    fun `a day with several payments sums both and keeps the annual marker`() {
        val netflix = monthly(LocalDate.of(2026, 10, 15))
        val adobe = yearly(LocalDate.of(2026, 10, 15))

        val model = MonthCalendar.build(listOf(netflix, adobe), YearMonth.of(2026, 10))
        val day = requireNotNull(model.day(LocalDate.of(2026, 10, 15)))

        assertEquals(2, day.subscriptions.size)
        assertTrue(day.hasAnnual)
        assertEquals(listOf(MoneyTotal("USD", 35299L)), day.totals)
        assertEquals(1, model.daysWithPayments.size)
        assertEquals(35299L, model.totals.single().amountMinor)
    }

    @Test
    fun `a month without payments has an unmarked grid and no total`() {
        // September 2026 is before every first payment date of the fixture.
        val model = MonthCalendar.build(octoberSubscriptions(), YearMonth.of(2026, 9))

        assertEquals(0, model.paymentCount)
        assertTrue(model.totals.isEmpty())
        assertTrue(model.annualTotals.isEmpty())
        assertFalse(model.cells.any { it.hasPayments })
        assertTrue(model.daysWithPayments.isEmpty())
    }

    @Test
    fun `a daily interval is counted once for every day of the month`() {
        val subscription = everyDays(LocalDate.of(2026, 10, 1), 1)

        val model = MonthCalendar.build(listOf(subscription), YearMonth.of(2026, 10))

        assertEquals(31, model.paymentCount)
        assertEquals(listOf(MoneyTotal("RUB", 31 * 39900L)), model.totals)
        assertEquals(31, model.daysWithPayments.size)
    }

    @Test
    fun `the neighbouring months' days pad the grid but are never marked`() {
        val model = MonthCalendar.build(octoberSubscriptions(), YearMonth.of(2026, 10))

        val outside = model.cells.filter { !it.inMonth }
        assertTrue(outside.isNotEmpty())
        assertTrue(outside.none { it.hasPayments })
        assertTrue(outside.all { it.day == null })
    }

    private fun octoberSubscriptions(): List<Subscription> = listOf(
        monthly(LocalDate.of(2026, 10, 15)),
        yearly(LocalDate.of(2026, 10, 20)),
        everyDays(LocalDate.of(2026, 10, 24), 30),
    )

    private fun monthly(first: LocalDate): Subscription = Subscription(
        name = "Netflix",
        amountMinor = 1399L,
        currency = "USD",
        intervalUnit = IntervalUnit.MONTH,
        intervalCount = 1,
        firstPaymentDate = first,
    )

    private fun yearly(first: LocalDate): Subscription = Subscription(
        name = "Adobe Creative Cloud",
        amountMinor = 33900L,
        currency = "USD",
        intervalUnit = IntervalUnit.YEAR,
        intervalCount = 1,
        firstPaymentDate = first,
    )

    private fun everyDays(first: LocalDate, count: Int): Subscription = Subscription(
        name = "Яндекс Плюс",
        amountMinor = 39900L,
        currency = "RUB",
        intervalUnit = IntervalUnit.DAY,
        intervalCount = count,
        firstPaymentDate = first,
    )
}

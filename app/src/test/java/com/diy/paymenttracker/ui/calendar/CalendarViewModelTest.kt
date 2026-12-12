package com.diy.paymenttracker.ui.calendar

import com.diy.paymenttracker.data.SubscriptionRepository
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.MoneyTotal
import com.diy.paymenttracker.domain.Subscription
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** REQ-13, REQ-16, REQ-20, REQ-21 and REQ-22 through the view model. */
@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val today = LocalDate.of(2026, 12, 12)
    private val clock: Clock =
        Clock.fixed(today.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `it opens on the current month with today selected`() = runTest(dispatcher) {
        val viewModel = CalendarViewModel(FakeRepository(emptyList()), clock)
        advanceUntilIdle()

        assertEquals(YearMonth.of(2026, 12), viewModel.state.value.month.month)
        assertEquals(today, viewModel.state.value.today)
        assertEquals(today, viewModel.state.value.selectedDate)
    }

    @Test
    fun `the arrows move by one month and clear the selection`() = runTest(dispatcher) {
        val viewModel = CalendarViewModel(FakeRepository(emptyList()), clock)
        advanceUntilIdle()

        viewModel.onNextMonth()
        advanceUntilIdle()
        assertEquals(YearMonth.of(2027, 1), viewModel.state.value.month.month)
        assertNull(viewModel.state.value.selectedDate)

        viewModel.onPreviousMonth()
        advanceUntilIdle()
        assertEquals(YearMonth.of(2026, 12), viewModel.state.value.month.month)
    }

    @Test
    fun `the state carries the month total grouped by currency`() = runTest(dispatcher) {
        val viewModel = CalendarViewModel(
            FakeRepository(
                listOf(
                    subscription("Netflix", 1399L, "USD", IntervalUnit.MONTH, 1, LocalDate.of(2026, 10, 15)),
                    subscription("Adobe Creative Cloud", 33900L, "USD", IntervalUnit.YEAR, 1, LocalDate.of(2026, 10, 20)),
                    subscription("Яндекс Плюс", 39900L, "RUB", IntervalUnit.DAY, 30, LocalDate.of(2026, 10, 24)),
                ),
            ),
            clock,
        )
        advanceUntilIdle()

        // December 2026 holds Netflix on the 15th and Яндекс Плюс on the 23rd; Adobe is annual.
        assertEquals(
            listOf(MoneyTotal("RUB", 39900L), MoneyTotal("USD", 1399L)),
            viewModel.state.value.month.totals,
        )
        assertTrue(viewModel.state.value.hasSubscriptions)
    }

    @Test
    fun `selecting a day exposes that day's payments`() = runTest(dispatcher) {
        val viewModel = CalendarViewModel(
            FakeRepository(
                listOf(
                    subscription("Netflix", 1399L, "USD", IntervalUnit.MONTH, 1, LocalDate.of(2026, 10, 15)),
                ),
            ),
            clock,
        )
        advanceUntilIdle()

        viewModel.onSelectDate(LocalDate.of(2026, 12, 15))
        advanceUntilIdle()

        val selected = requireNotNull(viewModel.state.value.selectedDay)
        assertEquals("Netflix", selected.subscriptions.single().name)
        assertEquals(listOf(MoneyTotal("USD", 1399L)), selected.totals)
    }

    @Test
    fun `an install without subscriptions reports a zero month`() = runTest(dispatcher) {
        val viewModel = CalendarViewModel(FakeRepository(emptyList()), clock)
        advanceUntilIdle()

        assertFalse(viewModel.state.value.hasSubscriptions)
        assertTrue(viewModel.state.value.month.totals.isEmpty())
        assertEquals(0, viewModel.state.value.month.paymentCount)
    }

    private fun subscription(
        name: String,
        amountMinor: Long,
        currency: String,
        unit: IntervalUnit,
        count: Int,
        first: LocalDate,
    ) = Subscription(
        name = name,
        amountMinor = amountMinor,
        currency = currency,
        intervalUnit = unit,
        intervalCount = count,
        firstPaymentDate = first,
    )

    private class FakeRepository(
        private val subscriptions: List<Subscription>,
    ) : SubscriptionRepository {

        override fun observeSubscriptions(): Flow<List<Subscription>> = flowOf(subscriptions)

        override suspend fun add(subscription: Subscription): Result<Long> = Result.success(1L)
    }
}

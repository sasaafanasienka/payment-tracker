package com.diy.paymenttracker.ui.calendar

import com.diy.paymenttracker.data.SubscriptionRepository
import com.diy.paymenttracker.data.fx.FxFetch
import com.diy.paymenttracker.data.fx.FxRateSource
import com.diy.paymenttracker.data.fx.FxRates
import com.diy.paymenttracker.data.fx.FxRatesRepository
import com.diy.paymenttracker.data.fx.FxStatus
import com.diy.paymenttracker.data.settings.InMemorySettingsRepository
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.MoneyTotal
import com.diy.paymenttracker.domain.Subscription
import com.diy.paymenttracker.testing.InMemoryFxRates
import com.diy.paymenttracker.testing.InMemoryFxSnapshotCache
import com.diy.paymenttracker.testing.fxSnapshot
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.SupervisorJob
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
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(YearMonth.of(2026, 12), viewModel.state.value.month.month)
        assertEquals(today, viewModel.state.value.today)
        assertEquals(today, viewModel.state.value.selectedDate)
    }

    @Test
    fun `the arrows move by one month and clear the selection`() = runTest(dispatcher) {
        val viewModel = viewModel()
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
        val viewModel = viewModel(
            FakeRepository(
                listOf(
                    subscription("Netflix", 1399L, "USD", IntervalUnit.MONTH, 1, LocalDate.of(2026, 10, 15)),
                    subscription("Adobe Creative Cloud", 33900L, "USD", IntervalUnit.YEAR, 1, LocalDate.of(2026, 10, 20)),
                    subscription("Яндекс Плюс", 39900L, "RUB", IntervalUnit.DAY, 30, LocalDate.of(2026, 10, 24)),
                ),
            ),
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
        val viewModel = viewModel(
            FakeRepository(
                listOf(
                    subscription("Netflix", 1399L, "USD", IntervalUnit.MONTH, 1, LocalDate.of(2026, 10, 15)),
                ),
            ),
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
        val viewModel = viewModel()
        advanceUntilIdle()

        assertFalse(viewModel.state.value.hasSubscriptions)
        assertTrue(viewModel.state.value.month.totals.isEmpty())
        assertEquals(0, viewModel.state.value.month.paymentCount)
    }

    private fun viewModel(
        repository: SubscriptionRepository = FakeRepository(emptyList()),
        baseCurrency: String = "USD",
        fx: FxRates = InMemoryFxRates(),
    ) = CalendarViewModel(
        repository = repository,
        clock = clock,
        settings = InMemorySettingsRepository(baseCurrency),
        fx = fx,
    )

    @Test
    fun `the state carries the base currency and its dated rates, so the month converts`() =
        runTest(dispatcher) {
            val date = LocalDate.of(2026, 12, 12)
            val snapshot = fxSnapshot("BYN", date, "USD" to "0.33079")
            val viewModel = viewModel(
                repository = FakeRepository(
                    listOf(subscription("Netflix", 1399L, "USD", IntervalUnit.MONTH, 1, LocalDate.of(2026, 10, 15))),
                ),
                baseCurrency = "BYN",
                fx = InMemoryFxRates(snapshot),
            )
            advanceUntilIdle()

            assertEquals("BYN", viewModel.state.value.baseCurrency)
            assertEquals(snapshot, viewModel.state.value.rates)
            assertEquals(date, viewModel.state.value.monthMoney.rateDate)
            // December holds Netflix on the 15th: 13,99 USD / 0,33079 = 42,29 BYN.
            assertEquals("42,29 BYN", viewModel.state.value.monthMoney.baseTotal?.primaryText)
        }

    @Test
    fun `rates fetched for another base currency are never used`() = runTest(dispatcher) {
        val viewModel = viewModel(
            baseCurrency = "BYN",
            fx = InMemoryFxRates(fxSnapshot("USD", today, "EUR" to "0.86")),
        )
        advanceUntilIdle()

        assertNull(viewModel.state.value.rates)
        assertEquals("0,00 BYN", viewModel.state.value.monthMoney.baseTotal?.primaryText)
    }

    @Test
    fun `it asks for exactly the currencies the saved subscriptions use`() = runTest(dispatcher) {
        val fx = InMemoryFxRates()
        viewModel(
            repository = FakeRepository(
                listOf(
                    subscription("Netflix", 1399L, "USD", IntervalUnit.MONTH, 1, LocalDate.of(2026, 10, 15)),
                    subscription("Яндекс Плюс", 39900L, "RUB", IntervalUnit.DAY, 30, LocalDate.of(2026, 10, 24)),
                    subscription("Spotify", 999L, "USD", IntervalUnit.MONTH, 1, LocalDate.of(2026, 10, 12)),
                ),
            ),
            baseCurrency = "BYN",
            fx = fx,
        )
        advanceUntilIdle()

        assertEquals(listOf("BYN" to setOf("USD", "RUB")), fx.ensured)
    }

    @Test
    fun `the calendar renders money from the cache while the rate request is still in flight`() =
        runTest(dispatcher) {
            val cached = fxSnapshot("BYN", today.minusDays(1), "USD" to "0.33079")
            val gate = CompletableDeferred<FxFetch>()
            val source = object : FxRateSource {
                override suspend fun fetch(base: String, quotes: List<String>): FxFetch = gate.await()
            }
            val repository = FxRatesRepository(
                source = source,
                cache = InMemoryFxSnapshotCache(mutableMapOf("BYN" to cached)),
                clock = clock,
                scope = CoroutineScope(dispatcher + SupervisorJob()),
            )
            val viewModel = viewModel(
                repository = FakeRepository(
                    listOf(subscription("Netflix", 1399L, "USD", IntervalUnit.MONTH, 1, LocalDate.of(2026, 10, 15))),
                ),
                baseCurrency = "BYN",
                fx = repository,
            )
            advanceUntilIdle()

            // The request has not answered yet, and the month already converts from the cache.
            assertEquals("42,29 BYN", viewModel.state.value.monthMoney.baseTotal?.primaryText)
            assertEquals(today.minusDays(1), viewModel.state.value.monthMoney.rateDate)
            assertNull(repository.state.value.status)

            gate.complete(FxFetch.Success(cached))
            advanceUntilIdle()

            assertTrue(repository.state.value.status is FxStatus.Fresh)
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

        override suspend fun find(id: Long): Subscription? = subscriptions.firstOrNull { it.id == id }

        override suspend fun add(subscription: Subscription): Result<Long> = Result.success(1L)

        override suspend fun update(subscription: Subscription): Result<Unit> = Result.success(Unit)

        override suspend fun delete(id: Long): Result<Unit> = Result.success(Unit)
    }
}

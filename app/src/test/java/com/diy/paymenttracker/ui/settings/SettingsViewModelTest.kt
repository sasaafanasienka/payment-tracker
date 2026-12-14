package com.diy.paymenttracker.ui.settings

import com.diy.paymenttracker.data.SubscriptionRepository
import com.diy.paymenttracker.data.fx.FxFailure
import com.diy.paymenttracker.data.fx.FxFetch
import com.diy.paymenttracker.data.fx.FxRatesState
import com.diy.paymenttracker.data.fx.FxStatus
import com.diy.paymenttracker.data.settings.InMemorySettingsRepository
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.Subscription
import com.diy.paymenttracker.testing.InMemoryFxRates
import com.diy.paymenttracker.testing.fxSnapshot
import java.time.LocalDate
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
import org.junit.Before
import org.junit.Test

/** REQ-25 and REQ-32 through the view model: the chosen currency is stored, and a refresh asks once. */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `the screen reads the base currency from the store`() = runTest(dispatcher) {
        val viewModel = SettingsViewModel(InMemorySettingsRepository("BYN"), InMemoryFxRates(), FakeSubscriptions(emptyList()))
        advanceUntilIdle()

        assertEquals("BYN", viewModel.state.value.baseCurrency)
    }

    @Test
    fun `choosing a currency writes it, so every converted figure follows`() = runTest(dispatcher) {
        val settings = InMemorySettingsRepository("BYN")
        val viewModel = SettingsViewModel(settings, InMemoryFxRates(), FakeSubscriptions(emptyList()))

        viewModel.onBaseCurrencyChange("EUR")
        advanceUntilIdle()

        assertEquals("EUR", settings.baseCurrency.value)
        assertEquals("EUR", viewModel.state.value.baseCurrency)
    }

    @Test
    fun `a refresh asks for the currencies the saved subscriptions use, once`() = runTest(dispatcher) {
        val fx = InMemoryFxRates()
        val viewModel = SettingsViewModel(
            settings = InMemorySettingsRepository("BYN"),
            fx = fx,
            subscriptions = FakeSubscriptions(
                listOf(
                    subscription("Netflix", "USD"),
                    subscription("Яндекс Плюс", "RUB"),
                    subscription("Хостинг", "BYN"),
                ),
            ),
        )

        viewModel.onRefreshRates()
        advanceUntilIdle()

        assertEquals(listOf("BYN" to setOf("USD", "RUB")), fx.refreshed)
    }

    @Test
    fun `the rate date and the failure come from the rates state`() = runTest(dispatcher) {
        val fx = InMemoryFxRates()
        val viewModel = SettingsViewModel(InMemorySettingsRepository("BYN"), fx, FakeSubscriptions(emptyList()))
        advanceUntilIdle()

        val date = LocalDate.of(2026, 12, 12)
        fx.emit(
            FxRatesState(
                base = "BYN",
                snapshot = fxSnapshot("BYN", date, "USD" to "0.33079"),
                status = FxStatus.Cached(date, FxFetch.Failure(FxFailure.OFFLINE, "нет сети")),
            ),
        )
        advanceUntilIdle()

        assertEquals(date, viewModel.state.value.rateDate)
        assertEquals("курс на 12.12.2026", viewModel.state.value.rateCaption)
        assertEquals(
            "Не удалось обновить (нет сети) — показаны курсы на 12.12.2026",
            viewModel.state.value.rateMessage,
        )
    }

    private fun subscription(name: String, currency: String) = Subscription(
        name = name,
        amountMinor = 1000L,
        currency = currency,
        intervalUnit = IntervalUnit.MONTH,
        intervalCount = 1,
        firstPaymentDate = LocalDate.of(2026, 10, 15),
    )

    private class FakeSubscriptions(
        private val subscriptions: List<Subscription>,
    ) : SubscriptionRepository {

        override fun observeSubscriptions(): Flow<List<Subscription>> = flowOf(subscriptions)

        override suspend fun find(id: Long): Subscription? = subscriptions.firstOrNull { it.id == id }

        override suspend fun add(subscription: Subscription): Result<Long> = Result.success(1L)

        override suspend fun update(subscription: Subscription): Result<Unit> = Result.success(Unit)

        override suspend fun delete(id: Long): Result<Unit> = Result.success(Unit)
    }
}

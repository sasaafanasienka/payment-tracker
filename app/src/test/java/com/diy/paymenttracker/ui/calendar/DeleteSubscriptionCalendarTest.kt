package com.diy.paymenttracker.ui.calendar

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.diy.paymenttracker.data.SubscriptionRepository
import com.diy.paymenttracker.data.fx.FxRates
import com.diy.paymenttracker.data.settings.InMemorySettingsRepository
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.Subscription
import com.diy.paymenttracker.testing.InMemoryFxRates
import com.diy.paymenttracker.testing.InMemorySubscriptionRepository
import com.diy.paymenttracker.testing.fxSnapshot
import com.diy.paymenttracker.ui.theme.LedgerTheme
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * REQ-07 and REQ-08 on screen, with the production [CalendarViewModel] fed by the repository flow:
 * once a subscription is deleted, its due days carry no marker and its amount is gone from the
 * month hero, converted total included. Deleting the last subscription shows the calendar's empty
 * state. Only the repository row changes; the view model computes the rest.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class DeleteSubscriptionCalendarTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `deleting the only subscription ends its marker and shows the calendar's empty state`() {
        val repository = InMemorySubscriptionRepository(listOf(netflix()))
        val viewModel = calendarViewModel(repository)
        compose.setContent {
            val state by viewModel.state.collectAsState()
            LedgerTheme {
                CalendarScreen(
                    state = state,
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onSelectDate = {},
                    onAddClick = {},
                )
            }
        }
        compose.waitForIdle()

        // October 15 monthly: the grid carries Netflix's dot.
        compose.onNodeWithTag(paymentDotTestTag(LocalDate.of(2026, 10, 15)), useUnmergedTree = true)
            .assertExists()

        assertTrue(runBlocking { repository.delete(1L) }.isSuccess)
        assertTrue(repository.stored.isEmpty())
        compose.waitForIdle()

        // REQ-07: the dot is gone; the day itself is still a day, it just has no payments.
        compose.onNodeWithTag(paymentDotTestTag(LocalDate.of(2026, 10, 15)), useUnmergedTree = true)
            .assertDoesNotExist()
        compose.onNodeWithTag(dayTestTag(LocalDate.of(2026, 10, 15))).assertExists()

        // REQ-09: the calendar itself reports the empty state and offers the add action.
        compose.onNodeWithText("Пока пусто").assertIsDisplayed()
        compose.onNodeWithText("Добавить подписку").assertIsDisplayed()

        val state = viewModel.state.value
        assertFalse(state.hasSubscriptions)
        assertTrue(state.month.daysWithPayments.isEmpty())
        assertTrue(state.month.totals.isEmpty())
        assertEquals(0, state.month.paymentCount)
    }

    @Test
    fun `deleting a subscription drops its amount from the converted month total`() {
        val repository = InMemorySubscriptionRepository(listOf(netflix(), adobe()))
        val viewModel = calendarViewModel(
            repository = repository,
            baseCurrency = "BYN",
            fx = InMemoryFxRates(
                fxSnapshot("BYN", LocalDate.of(2026, 12, 12), "USD" to "0.33079"),
            ),
        )
        compose.setContent {
            val state by viewModel.state.collectAsState()
            LedgerTheme {
                CalendarScreen(
                    state = state,
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onSelectDate = {},
                    onAddClick = {},
                )
            }
        }
        compose.waitForIdle()

        // October: 13,99 Netflix (monthly) + 339,00 Adobe (yearly) = 352,99 USD -> 1 067,11 BYN.
        compose.onNodeWithText("1067,11 BYN").assertIsDisplayed()

        assertTrue(runBlocking { repository.delete(1L) }.isSuccess)
        compose.waitForIdle()

        // REQ-08: the hero now holds only Adobe's converted amount; the deleted one is gone.
        compose.onNodeWithText("1024,82 BYN").assertIsDisplayed()
        compose.onNodeWithText("1067,11 BYN").assertDoesNotExist()

        val state = viewModel.state.value
        assertEquals("BYN", state.baseCurrency)
        assertEquals(LocalDate.of(2026, 12, 12), state.monthMoney.rateDate)
        assertEquals("1024,82 BYN", state.monthMoney.baseTotal?.primaryText)
        assertEquals(listOf("USD"), state.month.totals.map { it.currency })
        assertEquals(33900L, state.month.totals.single().amountMinor)
    }

    private fun calendarViewModel(
        repository: SubscriptionRepository,
        baseCurrency: String = "USD",
        fx: FxRates = InMemoryFxRates(),
    ) = CalendarViewModel(
        repository = repository,
        clock = Clock.fixed(
            LocalDate.of(2026, 10, 12).atStartOfDay(ZoneOffset.UTC).toInstant(),
            ZoneOffset.UTC,
        ),
        settings = InMemorySettingsRepository(baseCurrency),
        fx = fx,
    )

    private fun netflix() = Subscription(
        id = 1L,
        name = "Netflix",
        amountMinor = 1399L,
        currency = "USD",
        intervalUnit = IntervalUnit.MONTH,
        intervalCount = 1,
        firstPaymentDate = LocalDate.of(2026, 10, 15),
    )

    private fun adobe() = Subscription(
        id = 2L,
        name = "Adobe Creative Cloud",
        amountMinor = 33900L,
        currency = "USD",
        intervalUnit = IntervalUnit.YEAR,
        intervalCount = 1,
        firstPaymentDate = LocalDate.of(2026, 10, 20),
    )
}

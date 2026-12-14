package com.diy.paymenttracker.ui.calendar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.MonthCalendar
import com.diy.paymenttracker.domain.Subscription
import com.diy.paymenttracker.testing.InMemorySubscriptionRepository
import com.diy.paymenttracker.ui.theme.LedgerTheme
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * REQ-07 and REQ-08 on screen: once a subscription is deleted, its due days carry no marker and its
 * amount is gone from the month hero. The state is built exactly the way `CalendarViewModel` builds
 * it — from the stored rows through [MonthCalendar] — so deleting the row is the only change the
 * calendar sees, and the grid proves it recomputed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class DeleteSubscriptionCalendarTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `deleting the only subscription due on a day removes its marker`() {
        val repository = InMemorySubscriptionRepository(listOf(netflix()))
        var shown by mutableStateOf(monthOf(repository.stored, YearMonth.of(2026, 10)))

        compose.setContent {
            LedgerTheme {
                CalendarScreen(
                    state = shown,
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onSelectDate = {},
                    onAddClick = {},
                )
            }
        }

        // October 15 monthly: the grid carries Netflix's dot.
        compose.onNodeWithTag(paymentDotTestTag(LocalDate.of(2026, 10, 15)), useUnmergedTree = true)
            .assertExists()

        assertTrue(runBlocking { repository.delete(1L) }.isSuccess)
        assertTrue(repository.stored.isEmpty())

        shown = monthOf(repository.stored, YearMonth.of(2026, 10))
        compose.waitForIdle()

        // REQ-07: the dot is gone; the day itself is still a day, it just has no payments.
        compose.onNodeWithTag(paymentDotTestTag(LocalDate.of(2026, 10, 15)), useUnmergedTree = true)
            .assertDoesNotExist()
        compose.onNodeWithTag(dayTestTag(LocalDate.of(2026, 10, 15))).assertExists()
        assertTrue(shown.month.daysWithPayments.isEmpty())
    }

    @Test
    fun `deleting a subscription drops its amount from the month total`() {
        val repository = InMemorySubscriptionRepository(listOf(netflix(), adobe()))
        var shown by mutableStateOf(monthOf(repository.stored, YearMonth.of(2026, 10)))

        compose.setContent {
            LedgerTheme {
                CalendarScreen(
                    state = shown,
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onSelectDate = {},
                    onAddClick = {},
                )
            }
        }

        // October: 13,99 Netflix (monthly) + 339,00 Adobe (yearly) = 352,99 USD.
        compose.onNodeWithText("352,99 USD").assertIsDisplayed()

        assertTrue(runBlocking { repository.delete(1L) }.isSuccess)

        shown = monthOf(repository.stored, YearMonth.of(2026, 10))
        compose.waitForIdle()

        // REQ-08: the hero now holds only Adobe's amount; the deleted one is gone from the total.
        compose.onNodeWithText("339,00 USD").assertIsDisplayed()
        compose.onNodeWithText("352,99 USD").assertDoesNotExist()
        assertEquals(listOf("USD"), shown.month.totals.map { it.currency })
        assertEquals(33900L, shown.month.totals.single().amountMinor)
    }

    private fun monthOf(subscriptions: List<Subscription>, month: YearMonth) = CalendarUiState(
        month = MonthCalendar.build(subscriptions, month),
        selectedDate = null,
        today = LocalDate.of(2026, 10, 12),
        hasSubscriptions = subscriptions.isNotEmpty(),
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

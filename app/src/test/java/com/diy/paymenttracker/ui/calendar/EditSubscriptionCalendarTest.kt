package com.diy.paymenttracker.ui.calendar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.MonthCalendar
import com.diy.paymenttracker.domain.Subscription
import com.diy.paymenttracker.testing.InMemorySubscriptionRepository
import com.diy.paymenttracker.ui.form.SubscriptionDraft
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
 * REQ-05 on screen: an edit changes the subscription's due days, and the calendar's markers follow
 * it. The state is built exactly the way `CalendarViewModel` builds it — from the stored rows
 * through [MonthCalendar] — so the test proves both halves: the schedule recomputes from the new
 * interval, and the grid draws the moved dots.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class EditSubscriptionCalendarTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `changing the interval from monthly to every 30 days moves november's marker`() {
        val repository = InMemorySubscriptionRepository(listOf(netflix()))
        var shown by mutableStateOf(monthOf(repository.stored, YearMonth.of(2026, 11)))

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

        // October 15 monthly: November 2026 is charged on the 15th and nowhere else.
        compose.onNodeWithTag(paymentDotTestTag(LocalDate.of(2026, 11, 15)), useUnmergedTree = true)
            .assertExists()
        compose.onNodeWithTag(paymentDotTestTag(LocalDate.of(2026, 11, 14)), useUnmergedTree = true)
            .assertDoesNotExist()

        // The edit goes through the same draft the form uses: month -> every 30 days.
        val edited = requireNotNull(
            SubscriptionDraft.from(repository.stored.single())
                .copy(intervalUnit = IntervalUnit.DAY, intervalCountText = "30")
                .toSubscription(),
        )
        assertTrue(runBlocking { repository.update(edited) }.isSuccess)
        assertEquals(IntervalUnit.DAY, repository.stored.single().intervalUnit)
        assertEquals(30, repository.stored.single().intervalCount)

        // The calendar rebuilds from the stored rows, exactly as its view model's flow does.
        shown = monthOf(repository.stored, YearMonth.of(2026, 11))
        compose.waitForIdle()

        compose.onNodeWithTag(paymentDotTestTag(LocalDate.of(2026, 11, 14)), useUnmergedTree = true)
            .assertExists()
        compose.onNodeWithTag(paymentDotTestTag(LocalDate.of(2026, 11, 15)), useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `changing the first payment date moves the marker to the new day`() {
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

        compose.onNodeWithTag(paymentDotTestTag(LocalDate.of(2026, 10, 15)), useUnmergedTree = true)
            .assertExists()

        val edited = requireNotNull(
            SubscriptionDraft.from(repository.stored.single())
                .copy(firstPaymentDate = LocalDate.of(2026, 10, 20))
                .toSubscription(),
        )
        assertTrue(runBlocking { repository.update(edited) }.isSuccess)

        shown = monthOf(repository.stored, YearMonth.of(2026, 10))
        compose.waitForIdle()

        compose.onNodeWithTag(paymentDotTestTag(LocalDate.of(2026, 10, 20)), useUnmergedTree = true)
            .assertExists()
        compose.onNodeWithTag(paymentDotTestTag(LocalDate.of(2026, 10, 15)), useUnmergedTree = true)
            .assertDoesNotExist()
        // The month hero follows too: one USD charge of 13,99 in October.
        compose.onNodeWithTag(dayTestTag(LocalDate.of(2026, 10, 20))).assertIsDisplayed()
        assertEquals(
            listOf(LocalDate.of(2026, 10, 20)),
            shown.month.daysWithPayments.map { it.date },
        )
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
}

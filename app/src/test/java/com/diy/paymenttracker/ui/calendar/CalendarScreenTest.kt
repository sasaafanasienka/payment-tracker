package com.diy.paymenttracker.ui.calendar

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.MonthCalendar
import com.diy.paymenttracker.domain.Subscription
import com.diy.paymenttracker.ui.theme.LedgerTheme
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * REQ-13…REQ-22 on the real Compose tree: the Monday-first grid, the two markers, the
 * per-currency hero totals, the month arrows, and the selected day's detail.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class CalendarScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 10, 12)

    @Test
    fun `the calendar shows the month as a monday first grid with every day in it`() {
        show(octoberState())

        CalendarWeekdays.forEach { label -> compose.onNodeWithText(label).assertIsDisplayed() }
        // 1 October 2026 is a Thursday, so the grid opens on Monday 28 September.
        compose.onNodeWithTag(dayTestTag(LocalDate.of(2026, 9, 28))).assertExists()
        compose.onNodeWithTag(dayTestTag(LocalDate.of(2026, 10, 1))).assertExists()
        compose.onNodeWithTag(dayTestTag(LocalDate.of(2026, 10, 31))).assertExists()
    }

    @Test
    fun `the hero names the month and shows one total per currency`() {
        show(octoberState())

        compose.onNodeWithText("Октябрь 2026").assertIsDisplayed()
        compose.onNodeWithText("Октябрь").assertIsDisplayed()
        compose.onNodeWithText("352,99 USD").assertIsDisplayed()
        compose.onNodeWithText("399,00 RUB").assertIsDisplayed()
        compose.onNodeWithText("из них годовых 339,00 USD").assertIsDisplayed()
    }

    @Test
    fun `a day with a payment carries a dot and an annual day carries the annual marker`() {
        show(octoberState())

        // The dot lives inside the day's clickable cell, which merges its descendants.
        compose.onNodeWithTag(paymentDotTestTag(LocalDate.of(2026, 10, 15)), useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(paymentDotTestTag(LocalDate.of(2026, 10, 24)), useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(annualDotTestTag(LocalDate.of(2026, 10, 20)), useUnmergedTree = true).assertExists()
        // The annual day carries the annual marker only, and an uncharged day carries nothing.
        compose.onNodeWithTag(paymentDotTestTag(LocalDate.of(2026, 10, 20)), useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag(paymentDotTestTag(LocalDate.of(2026, 10, 16)), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `the month arrows ask for the adjacent month`() {
        var previous = 0
        var next = 0
        show(
            octoberState(),
            onPreviousMonth = { previous += 1 },
            onNextMonth = { next += 1 },
        )

        compose.onNodeWithContentDescription("Следующий месяц").performClick()
        compose.onNodeWithContentDescription("Предыдущий месяц").performClick()

        assertEquals(1, next)
        assertEquals(1, previous)
    }

    @Test
    fun `tapping a day selects it`() {
        var selected: LocalDate? = null
        show(octoberState(), onSelectDate = { selected = it })

        compose.onNodeWithTag(dayTestTag(LocalDate.of(2026, 10, 15))).performClick()

        assertEquals(LocalDate.of(2026, 10, 15), selected)
    }

    @Test
    fun `the selected day shows its services and its total`() {
        show(octoberState(selectedDate = LocalDate.of(2026, 10, 15)))

        compose.onNodeWithText("15 октября 2026").assertIsDisplayed()
        compose.onNodeWithText("Netflix").assertIsDisplayed()
        compose.onNodeWithText("13,99 USD").assertIsDisplayed()
    }

    @Test
    fun `a day with several payments lists them all and sums them`() {
        val netflix = subscription("Netflix", 1399L, "USD", IntervalUnit.MONTH, 1, LocalDate.of(2026, 10, 15))
        val adobe = subscription("Adobe Creative Cloud", 33900L, "USD", IntervalUnit.YEAR, 1, LocalDate.of(2026, 10, 15))
        val spotify = subscription("Spotify Premium", 999L, "USD", IntervalUnit.MONTH, 1, LocalDate.of(2026, 10, 15))
        show(
            CalendarUiState(
                month = MonthCalendar.build(listOf(netflix, adobe, spotify), YearMonth.of(2026, 10)),
                selectedDate = LocalDate.of(2026, 10, 15),
                today = today,
                hasSubscriptions = true,
            ),
        )

        compose.onNodeWithText("15 октября 2026").assertIsDisplayed()
        // Three services on their own line, in full: the row grows instead of clipping one.
        compose.onNodeWithText("Netflix, Adobe Creative Cloud, Spotify Premium").assertIsDisplayed()
        // The hero's month total and the selected day's total are both 362.98 USD here.
        compose.onAllNodesWithText("362,98 USD").assertCountEquals(2)
    }

    @Test
    fun `a month without payments shows no marker and a zero total`() {
        show(
            CalendarUiState(
                month = MonthCalendar.build(emptyList(), YearMonth.of(2026, 10)),
                selectedDate = null,
                today = today,
                hasSubscriptions = true,
            ),
        )

        compose.onNodeWithText("0").assertIsDisplayed()
        compose.onNodeWithText("0 платежей").assertIsDisplayed()
        compose.onNodeWithTag(paymentDotTestTag(LocalDate.of(2026, 10, 15))).assertDoesNotExist()
    }

    @Test
    fun `the calendar without a subscription offers the add action`() {
        var addClicks = 0
        show(
            CalendarUiState(
                month = MonthCalendar.build(emptyList(), YearMonth.of(2026, 10)),
                selectedDate = null,
                today = today,
                hasSubscriptions = false,
            ),
            onAddClick = { addClicks += 1 },
        )

        compose.onNodeWithText("Пока пусто").assertIsDisplayed()
        compose.onNodeWithText("Добавить подписку").performScrollTo().performClick()

        assertEquals(1, addClicks)
    }

    private fun show(
        state: CalendarUiState,
        onPreviousMonth: () -> Unit = {},
        onNextMonth: () -> Unit = {},
        onSelectDate: (LocalDate) -> Unit = {},
        onAddClick: () -> Unit = {},
    ) {
        compose.setContent {
            LedgerTheme {
                CalendarScreen(
                    state = state,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onSelectDate = onSelectDate,
                    onAddClick = onAddClick,
                )
            }
        }
    }

    private fun octoberState(selectedDate: LocalDate? = null): CalendarUiState = CalendarUiState(
        month = MonthCalendar.build(octoberSubscriptions(), YearMonth.of(2026, 10)),
        selectedDate = selectedDate,
        today = today,
        hasSubscriptions = true,
    )

    private fun octoberSubscriptions(): List<Subscription> = listOf(
        subscription("Netflix", 1399L, "USD", IntervalUnit.MONTH, 1, LocalDate.of(2026, 10, 15)),
        subscription("Adobe Creative Cloud", 33900L, "USD", IntervalUnit.YEAR, 1, LocalDate.of(2026, 10, 20)),
        subscription("Яндекс Плюс", 39900L, "RUB", IntervalUnit.DAY, 30, LocalDate.of(2026, 10, 24)),
    )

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
}

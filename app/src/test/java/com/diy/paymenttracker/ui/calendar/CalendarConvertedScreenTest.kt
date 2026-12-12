package com.diy.paymenttracker.ui.calendar

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.diy.paymenttracker.domain.FxSnapshot
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.MonthCalendar
import com.diy.paymenttracker.domain.Subscription
import com.diy.paymenttracker.testing.fxSnapshot
import com.diy.paymenttracker.ui.theme.LedgerTheme
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * REQ-29, REQ-30, REQ-33 and the rate date on the real calendar tree: the base total leads, the
 * originals stay beside it, and a missing rate only drops the converted figure.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class CalendarConvertedScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 10, 12)
    private val rateDate = LocalDate.of(2026, 12, 12)
    private val rates = fxSnapshot("BYN", rateDate, "USD" to "0.33079", "RUB" to "27.307")

    @Test
    fun `the hero leads with one base total and keeps both originals beside it`() {
        show(state())

        // 352,99 USD -> 1 067,11 BYN and 399,00 RUB -> 14,61 BYN, added as BYN minor units.
        compose.onNodeWithText("1081,72 BYN").assertIsDisplayed()
        compose.onNodeWithText("399,00 RUB · 352,99 USD").assertIsDisplayed()
        compose.onNodeWithText("из них годовых 1024,82 BYN").assertIsDisplayed()
        compose.onNodeWithText("курс на 12.12.2026").assertIsDisplayed()
    }

    @Test
    fun `the selected day converts its total and prints the original under the services`() {
        show(state(selectedDate = LocalDate.of(2026, 10, 15)))

        compose.onNodeWithText("15 октября 2026").assertIsDisplayed()
        compose.onNodeWithText("42,29 BYN").assertIsDisplayed()
        compose.onNodeWithText("13,99 USD").assertIsDisplayed()
    }

    @Test
    fun `a currency with no rate keeps its original and the month says which rate is missing`() {
        val onlyUsd: FxSnapshot = fxSnapshot("BYN", rateDate, "USD" to "0.33079")

        show(state(rates = onlyUsd))

        compose.onNodeWithText("нет курса: RUB").assertIsDisplayed()
        compose.onNodeWithText("399,00 RUB").assertIsDisplayed()
        compose.onNodeWithText("352,99 USD").assertIsDisplayed()
        // A partial sum must never be dressed up as the month's total.
        compose.onAllNodesWithText("1081,72 BYN").assertCountEquals(0)
    }

    @Test
    fun `a month already in the base currency is shown once, not converted twice`() {
        val rubOnly = listOf(
            Subscription(
                name = "Яндекс Плюс",
                amountMinor = 39900L,
                currency = "RUB",
                intervalUnit = IntervalUnit.DAY,
                intervalCount = 30,
                firstPaymentDate = LocalDate.of(2026, 10, 24),
            ),
        )

        show(
            CalendarUiState(
                month = MonthCalendar.build(rubOnly, YearMonth.of(2026, 10)),
                selectedDate = null,
                today = today,
                hasSubscriptions = true,
                baseCurrency = "RUB",
                rates = fxSnapshot("RUB", rateDate, "BYN" to "3.02"),
            ),
        )

        compose.onAllNodesWithText("399,00 RUB").assertCountEquals(1)
    }

    @Test
    fun `an empty month with a base currency shows a labelled zero`() {
        show(
            CalendarUiState(
                month = MonthCalendar.build(emptyList(), YearMonth.of(2026, 10)),
                selectedDate = null,
                today = today,
                hasSubscriptions = true,
                baseCurrency = "BYN",
                rates = rates,
            ),
        )

        compose.onNodeWithText("0,00 BYN").assertIsDisplayed()
        compose.onNodeWithText("0 платежей").assertIsDisplayed()
    }

    @Test
    fun `without a base currency the calendar keeps story 2's own figures`() {
        show(state(baseCurrency = null, rates = null))

        compose.onNodeWithText("352,99 USD").assertIsDisplayed()
        compose.onNodeWithText("399,00 RUB").assertIsDisplayed()
        compose.onAllNodesWithText("курс на 12.12.2026").assertCountEquals(0)
    }

    private fun state(
        baseCurrency: String? = "BYN",
        rates: FxSnapshot? = this.rates,
        selectedDate: LocalDate? = null,
    ) = CalendarUiState(
        month = MonthCalendar.build(subscriptions(), YearMonth.of(2026, 10)),
        selectedDate = selectedDate,
        today = today,
        hasSubscriptions = true,
        baseCurrency = baseCurrency,
        rates = rates,
    )

    private fun subscriptions(): List<Subscription> = listOf(
        Subscription(
            name = "Netflix",
            amountMinor = 1399L,
            currency = "USD",
            intervalUnit = IntervalUnit.MONTH,
            intervalCount = 1,
            firstPaymentDate = LocalDate.of(2026, 10, 15),
        ),
        Subscription(
            name = "Adobe Creative Cloud",
            amountMinor = 33900L,
            currency = "USD",
            intervalUnit = IntervalUnit.YEAR,
            intervalCount = 1,
            firstPaymentDate = LocalDate.of(2026, 10, 20),
        ),
        Subscription(
            name = "Яндекс Плюс",
            amountMinor = 39900L,
            currency = "RUB",
            intervalUnit = IntervalUnit.DAY,
            intervalCount = 30,
            firstPaymentDate = LocalDate.of(2026, 10, 24),
        ),
    )

    private fun show(state: CalendarUiState) {
        compose.setContent {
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
    }
}

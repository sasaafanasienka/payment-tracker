package com.diy.paymenttracker.ui.list

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.diy.paymenttracker.domain.FxSnapshot
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.Subscription
import com.diy.paymenttracker.testing.fxSnapshot
import com.diy.paymenttracker.ui.theme.LedgerTheme
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * REQ-29, REQ-30 and REQ-33 on the list: the converted amount leads with the original beneath it,
 * a currency without a rate keeps its original, and an amount in the base currency stays one line.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SubscriptionsConvertedScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 12)
    private val rates = fxSnapshot("BYN", today, "USD" to "0.33079", "RUB" to "27.307")

    @Test
    fun `a foreign amount shows the converted value with the untouched original beneath`() {
        show(listOf(netflix()), baseCurrency = "BYN", rates = rates)

        compose.onNodeWithText("42,29 BYN").assertIsDisplayed()
        compose.onNodeWithText("13,99 USD").assertIsDisplayed()
    }

    @Test
    fun `an amount already in the base currency is a single figure`() {
        val rubles = Subscription(
            name = "Яндекс Плюс",
            amountMinor = 39900L,
            currency = "RUB",
            intervalUnit = IntervalUnit.DAY,
            intervalCount = 30,
            firstPaymentDate = LocalDate.of(2026, 10, 24),
        )

        show(listOf(rubles), baseCurrency = "RUB", rates = fxSnapshot("RUB", today, "BYN" to "3.02"))

        compose.onAllNodesWithText("399,00 RUB").assertCountEquals(1)
    }

    @Test
    fun `a currency without a rate keeps its original and drops only the conversion`() {
        val euros = Subscription(
            name = "Hetzner Cloud",
            amountMinor = 999L,
            currency = "EUR",
            intervalUnit = IntervalUnit.MONTH,
            intervalCount = 1,
            firstPaymentDate = LocalDate.of(2026, 11, 1),
        )
        val onlyUsd: FxSnapshot = fxSnapshot("BYN", today, "USD" to "0.33079")

        show(listOf(euros), baseCurrency = "BYN", rates = onlyUsd)

        compose.onNodeWithText("9,99 EUR").assertIsDisplayed()
    }

    @Test
    fun `without a base currency the row is exactly story 1's single amount`() {
        show(listOf(netflix()))

        compose.onNodeWithText("13,99 USD").assertIsDisplayed()
        compose.onAllNodesWithText("42,29 BYN").assertCountEquals(0)
    }

    private fun netflix() = Subscription(
        name = "Netflix",
        amountMinor = 1399L,
        currency = "USD",
        intervalUnit = IntervalUnit.MONTH,
        intervalCount = 1,
        firstPaymentDate = LocalDate.of(2026, 10, 15),
    )

    private fun show(
        subscriptions: List<Subscription>,
        baseCurrency: String? = null,
        rates: FxSnapshot? = null,
    ) {
        compose.setContent {
            LedgerTheme {
                SubscriptionsScreen(
                    subscriptions = subscriptions,
                    onAddClick = {},
                    today = today,
                    baseCurrency = baseCurrency,
                    rates = rates,
                )
            }
        }
    }
}

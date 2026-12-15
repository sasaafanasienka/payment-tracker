package com.diy.paymenttracker.ui.list

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.Subscription
import com.diy.paymenttracker.ui.RussianDates
import com.diy.paymenttracker.ui.theme.LedgerTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** REQ-10 and REQ-11 on the real Compose tree, under Robolectric instead of an emulator. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SubscriptionsScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `first launch shows the empty state with an add action`() {
        var addClicks = 0
        compose.setContent {
            LedgerTheme {
                SubscriptionsScreen(subscriptions = emptyList(), onAddClick = { addClicks += 1 })
            }
        }

        compose.onNodeWithText("Ни одной подписки").assertIsDisplayed()
        compose.onNodeWithText("Добавить подписку").assertIsDisplayed().performClick()

        assertEquals(1, addClicks)
    }

    @Test
    fun `a saved row shows its name amount interval phrase and first payment date`() {
        val subscription = Subscription(
            name = "Netflix",
            amountMinor = 1399L,
            currency = "USD",
            intervalUnit = IntervalUnit.MONTH,
            intervalCount = 1,
            firstPaymentDate = LocalDate.of(2026, 10, 15),
        )
        compose.setContent {
            LedgerTheme {
                SubscriptionsScreen(subscriptions = listOf(subscription), onAddClick = {})
            }
        }

        compose.onNodeWithText("Netflix").assertIsDisplayed()
        compose.onNodeWithText("13,99 USD").assertIsDisplayed()
        compose.onNodeWithText(
            "раз в месяц · ${RussianDates.short(subscription.firstPaymentDate)}",
        ).assertIsDisplayed()
    }

    @Test
    fun `the header add action opens the form`() {
        var addClicks = 0
        compose.setContent {
            LedgerTheme {
                SubscriptionsScreen(subscriptions = emptyList(), onAddClick = { addClicks += 1 })
            }
        }

        // The header's plus button and the empty state's button both reach the form.
        compose.onNodeWithText("Добавить подписку").performClick()
        assertEquals(1, addClicks)
    }

    @Test
    fun `a row shows the next due date computed from the interval (REQ-23)`() {
        compose.setContent {
            LedgerTheme {
                SubscriptionsScreen(
                    subscriptions = listOf(monthlyNetflix()),
                    onAddClick = {},
                    today = LocalDate.of(2026, 12, 12),
                )
            }
        }

        compose.onNodeWithText(
            "следующий платёж ${RussianDates.short(LocalDate.of(2026, 12, 15))}",
        ).assertIsDisplayed()
    }

    @Test
    fun `tapping a row passes that subscription to the callback`() {
        val netflix = monthlyNetflix()
        var tapped: Subscription? = null
        compose.setContent {
            LedgerTheme {
                SubscriptionsScreen(
                    subscriptions = listOf(netflix),
                    onAddClick = {},
                    onSubscriptionClick = { tapped = it },
                )
            }
        }

        compose.onNodeWithText("Netflix").performClick()

        assertEquals(netflix, tapped)
    }

    @Test
    fun `the next due date of a subscription anchored on the 31st clamps to the short month (REQ-18, REQ-23)`() {
        val anchoredOnThe31st = Subscription(
            name = "Хостинг",
            amountMinor = 612L,
            currency = "EUR",
            intervalUnit = IntervalUnit.MONTH,
            intervalCount = 1,
            firstPaymentDate = LocalDate.of(2026, 1, 31),
        )
        compose.setContent {
            LedgerTheme {
                SubscriptionsScreen(
                    subscriptions = listOf(anchoredOnThe31st),
                    onAddClick = {},
                    today = LocalDate.of(2026, 2, 1),
                )
            }
        }

        compose.onNodeWithText(
            "следующий платёж ${RussianDates.short(LocalDate.of(2026, 2, 28))}",
        ).assertIsDisplayed()
    }

    private fun monthlyNetflix() = Subscription(
        name = "Netflix",
        amountMinor = 1399L,
        currency = "USD",
        intervalUnit = IntervalUnit.MONTH,
        intervalCount = 1,
        firstPaymentDate = LocalDate.of(2026, 10, 15),
    )
}

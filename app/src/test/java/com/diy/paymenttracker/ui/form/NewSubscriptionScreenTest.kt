package com.diy.paymenttracker.ui.form

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.ui.theme.LedgerTheme
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * REQ-02, REQ-05, REQ-06, REQ-07, REQ-08 and REQ-12 on the real Compose tree: every field is
 * present, and the save action is disabled exactly when a validation rule fails.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class NewSubscriptionScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `the form shows name amount currency interval unit count and first payment date`() {
        showForm(NewSubscriptionUiState(draft = validDraft()))

        listOf(
            "Название сервиса",
            "Сумма",
            "Интервал",
            "Количество",
            "Первый платёж",
            "Сохранить подписку",
        ).forEach { label ->
            compose.onNodeWithText(label).assertIsDisplayed()
        }
        compose.onNodeWithText("USD").assertIsDisplayed()
        listOf("День", "Неделя", "Месяц", "Год").forEach { unit ->
            compose.onNodeWithText(unit).assertIsDisplayed()
        }
        compose.onNodeWithText("Раз в").assertIsDisplayed()
        compose.onNodeWithText("15 октября 2026").assertIsDisplayed()
        compose.onNodeWithText("Списывается раз в месяц", substring = true).assertIsDisplayed()
    }

    @Test
    fun `an empty name keeps the save action disabled`() {
        showForm(NewSubscriptionUiState(draft = validDraft().copy(name = "")))

        compose.onNodeWithText("Сохранить подписку").assertIsNotEnabled()
    }

    @Test
    fun `a zero amount keeps the save action disabled`() {
        showForm(NewSubscriptionUiState(draft = validDraft().copy(amountText = "0.00")))

        compose.onNodeWithText("Сохранить подписку").assertIsNotEnabled()
    }

    @Test
    fun `a fractional interval count keeps the save action disabled`() {
        showForm(NewSubscriptionUiState(draft = validDraft().copy(intervalCountText = "1.5")))

        compose.onNodeWithText("Сохранить подписку").assertIsNotEnabled()
    }

    @Test
    fun `a valid draft enables the save action`() {
        showForm(NewSubscriptionUiState(draft = validDraft()))

        compose.onNodeWithText("Сохранить подписку").assertIsEnabled()
    }

    @Test
    fun `the interval phrase follows the unit and count on screen`() {
        showForm(
            NewSubscriptionUiState(
                draft = validDraft().copy(intervalUnit = IntervalUnit.DAY, intervalCountText = "30"),
            ),
        )

        compose.onNodeWithText("Списывается каждые 30 дней", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Каждые").assertIsDisplayed()
    }

    @Test
    fun `a refused write shows the error under the form`() {
        showForm(NewSubscriptionUiState(draft = validDraft(), errorMessage = NewSubscriptionViewModel.SAVE_ERROR))

        compose.onNodeWithText(NewSubscriptionViewModel.SAVE_ERROR).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Сохранить подписку").assertIsDisplayed()
    }

    private fun showForm(state: NewSubscriptionUiState) {
        compose.setContent {
            LedgerTheme {
                NewSubscriptionScreen(
                    state = state,
                    onNameChange = {},
                    onAmountChange = {},
                    onCurrencyChange = {},
                    onUnitChange = {},
                    onCountChange = {},
                    onDateChange = {},
                    onSave = {},
                    onBack = {},
                )
            }
        }
    }

    private fun validDraft() = SubscriptionDraft(
        name = "Netflix",
        amountText = "13.99",
        currency = "USD",
        intervalUnit = IntervalUnit.MONTH,
        intervalCountText = "1",
        firstPaymentDate = LocalDate.of(2026, 10, 15),
    )
}

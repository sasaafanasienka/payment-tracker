package com.diy.paymenttracker.ui.form

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.diy.paymenttracker.data.SubscriptionRepository
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.Subscription
import com.diy.paymenttracker.testing.InMemorySubscriptionRepository
import com.diy.paymenttracker.ui.RussianDates
import com.diy.paymenttracker.ui.list.SubscriptionsScreen
import com.diy.paymenttracker.ui.theme.LedgerTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The whole edit journey on the real Compose tree, wired the way `PaymentTrackerApp` wires it: the
 * Подписки list, the one form, and the real view models over an in-memory repository.
 *
 * REQ-01/REQ-02 — a row tap opens the form filled with that row's six values.
 * REQ-03/REQ-04 — saving rewrites that row, keeps the count and leaves the other rows alone.
 * REQ-07…REQ-09 — the same three disabled-save rules hold in edit mode.
 * REQ-10 — leaving without saving writes nothing.
 * REQ-11 — a refused write keeps the form open with an error.
 * A last case proves the add path still opens an empty form and inserts a new row.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class EditSubscriptionFlowTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `tapping a saved row opens the form filled with that row's values`() {
        show(repository())

        compose.onNodeWithText("Netflix").performClick()
        compose.waitForIdle()

        // REQ-01: the same form, now in edit mode for the tapped row.
        compose.onNodeWithText("Изменить подписку").assertIsDisplayed()

        // REQ-02: all six fields are there …
        listOf("Название сервиса", "Сумма", "Интервал", "Количество", "Первый платёж").forEach { label ->
            compose.onNodeWithText(label).assertIsDisplayed()
        }
        listOf("День", "Неделя", "Месяц", "Год").forEach { unit ->
            compose.onNodeWithText(unit).assertIsDisplayed()
        }

        // … holding this subscription's values, not the defaults.
        compose.onNodeWithText("Netflix").assertIsDisplayed()
        compose.onNodeWithText("13,99").assertIsDisplayed()
        compose.onNodeWithText("USD").assertIsDisplayed()
        compose.onNodeWithText("1").assertIsDisplayed()
        compose.onNodeWithText("15 октября 2026").assertIsDisplayed()
        compose.onNodeWithText("Сохранить изменения").assertIsEnabled()
        compose.onNodeWithText("Списывается раз в месяц", substring = true).assertIsDisplayed()
    }

    @Test
    fun `saving an edit rewrites that row and leaves the other rows untouched`() {
        val repository = repository()
        show(repository)

        compose.onNodeWithText("Netflix").performClick()
        compose.onNodeWithText("13,99").performTextReplacement("14,99")
        compose.onNodeWithText("1").performTextReplacement("2")
        compose.onNodeWithText("Сохранить изменения").performClick()
        compose.waitForIdle()

        // REQ-04: back on the list, the edited row carries the new values.
        compose.onNodeWithText("Изменить подписку").assertDoesNotExist()
        compose.onNodeWithText("Netflix").assertIsDisplayed()
        compose.onNodeWithText("14,99 USD").assertIsDisplayed()
        compose.onNodeWithText("каждые 2 месяца · ${RussianDates.short(LocalDate.of(2026, 10, 15))}")
            .assertIsDisplayed()

        // … and every other row is exactly what it was.
        compose.onNodeWithText("Adobe Creative Cloud").assertIsDisplayed()
        compose.onNodeWithText("339,00 USD").assertIsDisplayed()
        compose.onNodeWithText("раз в год · ${RussianDates.short(LocalDate.of(2026, 10, 20))}")
            .assertIsDisplayed()
        compose.onNodeWithText("Яндекс Плюс").assertIsDisplayed()
        compose.onNodeWithText("399,00 RUB").assertIsDisplayed()
        compose.onNodeWithText("каждые 30 дней · ${RussianDates.short(LocalDate.of(2026, 10, 24))}")
            .assertIsDisplayed()

        // REQ-03: one update, no insert, still three rows with their original ids and other fields.
        assertEquals(1, repository.updateCalls)
        assertEquals(0, repository.addCalls)
        assertEquals(listOf(1L, 2L, 3L), repository.stored.map { it.id })
        assertEquals(adobe(), repository.stored[1])
        assertEquals(yandex(), repository.stored[2])
        assertEquals(1499L, repository.stored[0].amountMinor)
        assertEquals(2, repository.stored[0].intervalCount)
    }

    @Test
    fun `leaving the edit form without saving keeps the stored values`() {
        val repository = repository()
        show(repository)

        compose.onNodeWithText("Netflix").performClick()
        compose.onNodeWithText("Netflix").performTextReplacement("Netflix Premium")
        compose.onNodeWithContentDescription("Назад").performClick()
        compose.waitForIdle()

        // REQ-10: the list still shows the stored row and nothing was written.
        compose.onNodeWithText("Netflix").assertIsDisplayed()
        compose.onNodeWithText("13,99 USD").assertIsDisplayed()
        assertEquals(0, repository.updateCalls)
        assertEquals(0, repository.addCalls)
        assertEquals(netflix(), repository.stored[0])
    }

    @Test
    fun `clearing the name keeps the edited save action disabled`() {
        show(repository())

        compose.onNodeWithText("Netflix").performClick()
        compose.onNodeWithText("Netflix").performTextReplacement("")

        compose.onNodeWithText("Сохранить изменения").assertIsNotEnabled()
    }

    @Test
    fun `a zero amount keeps the edited save action disabled`() {
        show(repository())

        compose.onNodeWithText("Netflix").performClick()
        compose.onNodeWithText("13,99").performTextReplacement("0")

        compose.onNodeWithText("Сохранить изменения").assertIsNotEnabled()
    }

    @Test
    fun `a zero interval count keeps the edited save action disabled`() {
        show(repository())

        compose.onNodeWithText("Netflix").performClick()
        compose.onNodeWithText("1").performTextReplacement("0")

        compose.onNodeWithText("Сохранить изменения").assertIsNotEnabled()
    }

    @Test
    fun `a refused write keeps the edit form open with an error`() {
        val repository = repository().apply { failUpdates = true }
        show(repository)

        compose.onNodeWithText("Netflix").performClick()
        compose.onNodeWithText("13,99").performTextReplacement("14,99")
        compose.onNodeWithText("Сохранить изменения").performClick()
        compose.waitForIdle()

        // REQ-11: the form is still the edit form, the error is visible, and nothing changed.
        compose.onNodeWithText("Изменить подписку").assertIsDisplayed()
        compose.onNodeWithText(NewSubscriptionViewModel.SAVE_ERROR).assertIsDisplayed()
        compose.onNodeWithText("14,99").assertIsDisplayed()
        compose.onNodeWithText("Сохранить изменения").assertIsEnabled()
        assertEquals(1, repository.updateCalls)
        assertEquals(netflix(), repository.stored[0])
    }

    @Test
    fun `the add action still opens an empty form and inserts a new row`() {
        val repository = repository()
        show(repository)

        compose.onNodeWithContentDescription("Добавить подписку").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Новая подписка").assertIsDisplayed()
        compose.onNodeWithText("Сохранить подписку").assertIsNotEnabled()

        compose.onAllNodes(hasSetTextAction())[0].performTextInput("Spotify")
        compose.onAllNodes(hasSetTextAction())[1].performTextInput("9,99")
        compose.onNodeWithText("Сохранить подписку").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Spotify").assertIsDisplayed()
        compose.onNodeWithText("9,99 USD").assertIsDisplayed()
        assertEquals(1, repository.addCalls)
        assertEquals(0, repository.updateCalls)
        assertEquals(4, repository.stored.size)
        assertEquals(listOf(1L, 2L, 3L, 4L), repository.stored.map { it.id })
    }

    private fun show(repository: SubscriptionRepository) {
        compose.setContent {
            LedgerTheme {
                EditFlow(repository = repository)
            }
        }
    }

    private fun repository() = InMemorySubscriptionRepository(listOf(netflix(), adobe(), yandex()))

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

    private fun yandex() = Subscription(
        id = 3L,
        name = "Яндекс Плюс",
        amountMinor = 39900L,
        currency = "RUB",
        intervalUnit = IntervalUnit.DAY,
        intervalCount = 30,
        firstPaymentDate = LocalDate.of(2026, 10, 24),
    )
}

/**
 * The list ⇄ form wiring `PaymentTrackerApp` owns, minus the application container: a row tap sets
 * the editing id and opens the one form, a save returns to the list, and the back arrow leaves
 * without writing.
 */
@Composable
private fun EditFlow(repository: SubscriptionRepository) {
    var showForm by remember { mutableStateOf(false) }
    var editingId by remember { mutableLongStateOf(0L) }
    var formSession by remember { mutableIntStateOf(0) }

    if (showForm) {
        val editing = editingId.takeIf { it != 0L }
        val viewModel = remember(formSession) { NewSubscriptionViewModel(repository, editing) }
        val state by viewModel.state.collectAsState()

        LaunchedEffect(state.isSaved) {
            if (state.isSaved) {
                viewModel.onSavedHandled()
                showForm = false
            }
        }

        NewSubscriptionScreen(
            state = state,
            onNameChange = viewModel::onNameChange,
            onAmountChange = viewModel::onAmountChange,
            onCurrencyChange = viewModel::onCurrencyChange,
            onUnitChange = viewModel::onUnitChange,
            onCountChange = viewModel::onCountChange,
            onDateChange = viewModel::onDateChange,
            onSave = viewModel::save,
            onBack = { showForm = false },
            canLeave = { viewModel.state.value.canLeave },
        )
    } else {
        val subscriptions by repository.observeSubscriptions().collectAsState(initial = emptyList())
        SubscriptionsScreen(
            subscriptions = subscriptions,
            onAddClick = {
                editingId = 0L
                formSession += 1
                showForm = true
            },
            today = LocalDate.of(2026, 10, 12),
            onSubscriptionClick = { subscription ->
                editingId = subscription.id
                formSession += 1
                showForm = true
            },
        )
    }
}

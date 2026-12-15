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
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.diy.paymenttracker.data.SubscriptionRepository
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.Subscription
import com.diy.paymenttracker.testing.InMemorySubscriptionRepository
import com.diy.paymenttracker.ui.list.SubscriptionsScreen
import com.diy.paymenttracker.ui.theme.LedgerTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/**
 * The whole delete journey on the real Compose tree, wired the way `PaymentTrackerApp` wires it: the
 * Подписки list, the one edit form, and the real view model over an in-memory repository.
 *
 * REQ-01 — the delete action belongs to a saved record's form, and the add form has none.
 * REQ-02 — tapping it asks for confirmation naming that service.
 * REQ-03 — declining keeps the record and leaves the form open.
 * REQ-05 — confirming returns to the list without the row.
 * REQ-09 — deleting the last one shows the list's empty state with its add action.
 * REQ-10 — a refused delete keeps the form open with an error and the record stored.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class DeleteSubscriptionFlowTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `the edit form shows the delete action and the add form does not`() {
        show(repository())

        compose.onNodeWithText("Netflix").performClick()
        compose.waitForIdle()

        // REQ-01: a saved record's form carries the action.
        compose.onNodeWithText("Изменить подписку").assertIsDisplayed()
        compose.onNodeWithText("Удалить подписку").assertIsDisplayed()

        compose.onNodeWithContentDescription("Назад").performClick()
        compose.onNodeWithContentDescription("Добавить подписку").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Новая подписка").assertIsDisplayed()
        compose.onNodeWithText("Удалить подписку").assertDoesNotExist()
    }

    @Test
    fun `tapping delete asks for confirmation naming that service`() {
        val repository = repository()
        show(repository)

        compose.onNodeWithText("Netflix").performClick()
        compose.onNodeWithText("Удалить подписку").performClick()
        compose.waitForIdle()

        // REQ-02: the question names the record and warns that it cannot be undone.
        compose.onNodeWithText("Удалить подписку?").assertIsDisplayed()
        compose.onNodeWithText("«Netflix»", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Отмена").assertIsDisplayed()
        // Nothing is written while the dialog is only asked.
        assertEquals(0, repository.deleteCalls)
    }

    @Test
    fun `declining the confirmation keeps the record and the form`() {
        val repository = repository()
        show(repository)

        compose.onNodeWithText("Netflix").performClick()
        compose.onNodeWithText("Удалить подписку").performClick()
        compose.onNodeWithText("Отмена").performClick()
        compose.waitForIdle()

        // REQ-03: back on the untouched form, with the dialog gone and nothing written.
        compose.onNodeWithText("Удалить подписку?").assertDoesNotExist()
        compose.onNodeWithText("Изменить подписку").assertIsDisplayed()
        compose.onNodeWithText("13,99").assertIsDisplayed()
        assertEquals(0, repository.deleteCalls)
        assertEquals(3, repository.stored.size)
        assertEquals(netflix(), repository.stored[0])
    }

    @Test
    fun `dismissing the confirmation outside the cancel button deletes nothing`() {
        val repository = repository()
        show(repository)

        compose.onNodeWithText("Netflix").performClick()
        compose.onNodeWithText("Удалить подписку").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Удалить подписку?").assertIsDisplayed()

        // REQ-03: a back gesture on the dialog drives onDismissRequest, not the confirm button.
        val dialog = requireNotNull(ShadowDialog.getLatestDialog())
        dialog.onBackPressed()
        compose.waitForIdle()

        compose.onNodeWithText("Удалить подписку?").assertDoesNotExist()
        compose.onNodeWithText("Изменить подписку").assertIsDisplayed()
        assertEquals(0, repository.deleteCalls)
        assertEquals(3, repository.stored.size)
        assertEquals(netflix(), repository.stored[0])
    }

    @Test
    fun `confirming removes that row and returns to the list without it`() {
        val repository = repository()
        show(repository)

        compose.onNodeWithText("Netflix").performClick()
        compose.onNodeWithText("Удалить подписку").performClick()
        compose.onNodeWithText("Удалить").performClick()
        compose.waitForIdle()

        // REQ-05: the list is back, without the deleted row and with the other two intact.
        compose.onNodeWithText("Изменить подписку").assertDoesNotExist()
        compose.onNodeWithText("Netflix").assertDoesNotExist()
        compose.onNodeWithText("Adobe Creative Cloud").assertIsDisplayed()
        compose.onNodeWithText("339,00 USD").assertIsDisplayed()
        compose.onNodeWithText("Яндекс Плюс").assertIsDisplayed()
        compose.onNodeWithText("399,00 RUB").assertIsDisplayed()
        assertEquals(1, repository.deleteCalls)
        assertEquals(listOf(2L, 3L), repository.stored.map { it.id })
        assertEquals(adobe(), repository.stored[0])
        assertEquals(yandexPlus(), repository.stored[1])
    }

    @Test
    fun `deleting the last subscription shows the empty state with its add action`() {
        val repository = InMemorySubscriptionRepository(listOf(netflix()))
        show(repository)

        compose.onNodeWithText("Netflix").performClick()
        compose.onNodeWithText("Удалить подписку").performClick()
        compose.onNodeWithText("Удалить").performClick()
        compose.waitForIdle()

        // REQ-09: the list's own empty state, with the action that starts a new subscription.
        compose.onNodeWithText("Изменить подписку").assertDoesNotExist()
        compose.onNodeWithText("Ни одной подписки").assertIsDisplayed()
        compose.onNodeWithText("Добавить подписку").assertIsDisplayed()
        assertTrue(repository.stored.isEmpty())
    }

    @Test
    fun `a refused delete keeps the record and shows an error on the form`() {
        val repository = repository().apply { failDeletes = true }
        show(repository)

        compose.onNodeWithText("Netflix").performClick()
        compose.onNodeWithText("Удалить подписку").performClick()
        compose.onNodeWithText("Удалить").performClick()
        compose.waitForIdle()

        // REQ-10: the form is still the edit form, the error is visible, the record is still there.
        compose.onNodeWithText("Изменить подписку").assertIsDisplayed()
        compose.onNodeWithText(NewSubscriptionViewModel.DELETE_ERROR).assertIsDisplayed()
        compose.onNodeWithText("Удалить подписку").assertIsDisplayed()
        assertEquals(1, repository.deleteCalls)
        assertEquals(3, repository.stored.size)
        assertEquals(netflix(), repository.stored[0])
    }

    @Test
    fun `a refused delete can be retried and the second attempt removes the row`() {
        val repository = repository().apply { failDeletes = true }
        show(repository)

        compose.onNodeWithText("Netflix").performClick()
        compose.onNodeWithText("Удалить подписку").performClick()
        compose.onNodeWithText("Удалить").performClick()
        compose.waitForIdle()

        compose.onNodeWithText(NewSubscriptionViewModel.DELETE_ERROR).assertIsDisplayed()
        assertEquals(3, repository.stored.size)

        // The repository recovers; the action is live again and the retry removes the row.
        repository.failDeletes = false
        compose.onNodeWithText("Удалить подписку").performClick()
        compose.onNodeWithText("Удалить").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Изменить подписку").assertDoesNotExist()
        compose.onNodeWithText("Netflix").assertDoesNotExist()
        assertEquals(2, repository.deleteCalls)
        assertEquals(listOf(2L, 3L), repository.stored.map { it.id })
    }

    private fun show(repository: SubscriptionRepository) {
        compose.setContent {
            LedgerTheme {
                DeleteFlow(repository = repository)
            }
        }
    }

    private fun repository() = InMemorySubscriptionRepository(listOf(netflix(), adobe(), yandexPlus()))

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

    private fun yandexPlus() = Subscription(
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
 * The list ⇄ form wiring `PaymentTrackerApp` owns for the delete story: a row tap opens the form,
 * a confirmed delete closes it, and a declined or refused one leaves it open.
 */
@Composable
private fun DeleteFlow(repository: SubscriptionRepository) {
    var showForm by remember { mutableStateOf(false) }
    var editingId by remember { mutableLongStateOf(0L) }
    var formSession by remember { mutableIntStateOf(0) }

    if (showForm) {
        val editing = editingId.takeIf { it != 0L }
        val viewModel = remember(formSession) { NewSubscriptionViewModel(repository, editing) }
        val state by viewModel.state.collectAsState()

        LaunchedEffect(state.isSaved, state.isDeleted) {
            if (state.isSaved) {
                viewModel.onSavedHandled()
                showForm = false
            } else if (state.isDeleted) {
                viewModel.onDeletedHandled()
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
            onDeleteRequested = viewModel::onDeleteRequested,
            onDeleteDismissed = viewModel::onDeleteDismissed,
            onDeleteConfirm = viewModel::confirmDelete,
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

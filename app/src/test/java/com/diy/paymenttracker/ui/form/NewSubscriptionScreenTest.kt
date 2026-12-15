package com.diy.paymenttracker.ui.form

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.testing.InMemorySubscriptionRepository
import com.diy.paymenttracker.ui.theme.LedgerTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * REQ-02, REQ-05, REQ-06, REQ-07, REQ-08 and REQ-12 on the real Compose tree: every field is
 * present, and the save action is disabled exactly when a validation rule fails. The edit-only
 * surface is covered here too: the title, the save label, the delete action and its dialog, the
 * in-flight delete state, and back being ignored while that delete is being written.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class NewSubscriptionScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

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

    @Test
    fun `the edit mode changes the title the save label and shows the delete action`() {
        showForm(editState())

        compose.onNodeWithText("Изменить подписку").assertIsDisplayed()
        compose.onNodeWithText("Новая подписка").assertDoesNotExist()
        compose.onNodeWithText("Сохранить изменения").assertIsEnabled()
        compose.onNodeWithText("Сохранить подписку").assertDoesNotExist()
        compose.onNodeWithText("Удалить подписку").assertIsDisplayed()
    }

    @Test
    fun `the add form has no delete action`() {
        showForm(NewSubscriptionUiState(draft = validDraft()))

        compose.onNodeWithText("Новая подписка").assertIsDisplayed()
        compose.onNodeWithText("Удалить подписку").assertDoesNotExist()
    }

    @Test
    fun `a vanished row offers no delete action and reports a non-retryable message`() {
        showForm(
            NewSubscriptionUiState(
                draft = SubscriptionDraft(),
                isEditing = true,
                errorMessage = NewSubscriptionViewModel.OPEN_ERROR,
            ),
        )

        compose.onNodeWithText("Удалить подписку").assertDoesNotExist()
        compose.onNodeWithText(NewSubscriptionViewModel.OPEN_ERROR).performScrollTo().assertIsDisplayed()
        assertFalse(
            "the vanished-row message must not invite a retry",
            NewSubscriptionViewModel.OPEN_ERROR.contains("Попробуйте"),
        )
    }

    @Test
    fun `a failed load keeps save disabled and shows the reason`() {
        showForm(
            editState(
                loadFailed = true,
                errorMessage = NewSubscriptionViewModel.LOAD_ERROR,
            ),
        )

        // A filled form must not offer a save that can only repeat the failed read.
        compose.onNodeWithText("Сохранить изменения").assertIsNotEnabled()
        compose.onNodeWithText(NewSubscriptionViewModel.LOAD_ERROR).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `a gone row disables save and removes the delete action`() {
        showForm(
            editState(
                rowGone = true,
                errorMessage = NewSubscriptionViewModel.OPEN_ERROR,
            ),
        )

        // Both controls that could only retry a gone row are gone from the form.
        compose.onNodeWithText("Сохранить изменения").assertIsNotEnabled()
        compose.onNodeWithText("Удалить подписку").assertDoesNotExist()
        compose.onNodeWithText(NewSubscriptionViewModel.OPEN_ERROR).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `the delete confirmation names the stored service and its buttons call back`() {
        var confirms = 0
        var dismisses = 0
        showForm(
            editState(isDeleteDialogVisible = true),
            onDeleteDismissed = { dismisses += 1 },
            onDeleteConfirm = { confirms += 1 },
        )

        compose.onNodeWithText("Удалить подписку?").assertIsDisplayed()
        compose.onNodeWithText("«Netflix»", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Удалить").performClick()
        assertEquals(1, confirms)
        compose.onNodeWithText("Отмена").performClick()
        assertEquals(1, dismisses)
    }

    @Test
    fun `a missing stored name renders the generic confirmation without the draft fallback`() {
        showForm(
            editState(
                draft = editDraft().copy(name = "Draft Name"),
                storedName = null,
                isDeleteDialogVisible = true,
            ),
        )

        // Null stored name is the real fallback trap: the dialog must not name the draft row.
        compose.onNodeWithText("«Draft Name»", substring = true).assertDoesNotExist()
        compose.onNodeWithText("«»", substring = true).assertDoesNotExist()
        compose.onNodeWithText(
            "Подписка исчезнет из списка, календаря и сумм месяца. Отменить это не получится.",
        ).assertIsDisplayed()
    }

    @Test
    fun `a whitespace stored name also renders the generic confirmation`() {
        showForm(
            editState(
                draft = editDraft().copy(name = "Draft Name"),
                storedName = "   ",
                isDeleteDialogVisible = true,
            ),
        )

        compose.onNodeWithText("«Draft Name»", substring = true).assertDoesNotExist()
        compose.onNodeWithText(
            "Подписка исчезнет из списка, календаря и сумм месяца. Отменить это не получится.",
        ).assertIsDisplayed()
    }

    @Test
    fun `a delete in flight disables and relabels the action`() {
        var requests = 0
        showForm(editState(isDeleting = true), onDeleteRequested = { requests += 1 })

        compose.onNodeWithText("Удаление…").assertIsDisplayed()
        compose.onNodeWithText("Удалить подписку").assertDoesNotExist()
        compose.onNodeWithContentDescription("Удаление…")
            .assertIsDisplayed()
            .assertIsNotEnabled()
            .performClick()
        assertEquals(0, requests)
    }

    @Test
    fun `a save in flight disables the delete action`() {
        var requests = 0
        showForm(editState(isSaving = true), onDeleteRequested = { requests += 1 })

        compose.onNodeWithContentDescription("Удалить подписку")
            .assertIsDisplayed()
            .assertIsNotEnabled()
            .performClick()
        assertEquals(0, requests)
    }

    @Test
    fun `the delete action has a description and a 48dp touch target`() {
        showForm(editState())

        compose.onNodeWithContentDescription("Удалить подписку")
            .assertIsDisplayed()
            .assertTouchHeightIsEqualTo(48.dp)
    }

    @Test
    fun `system back leaves the form when no write is in flight`() {
        var backs = 0
        showForm(editState(), onBack = { backs += 1 })

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()

        assertEquals(1, backs)
    }

    @Test
    fun `the back button and system back are ignored while a delete is in flight`() {
        var backs = 0
        var hostBacks = 0
        val state = editState(isDeleting = true)
        compose.setContent {
            LedgerTheme {
                BackHandler { hostBacks += 1 }
                NewSubscriptionScreen(
                    state = state,
                    onNameChange = {},
                    onAmountChange = {},
                    onCurrencyChange = {},
                    onUnitChange = {},
                    onCountChange = {},
                    onDateChange = {},
                    onSave = {},
                    onBack = { backs += 1 },
                )
            }
        }

        compose.onNodeWithContentDescription("Назад")
            .assertIsDisplayed()
            .assertIsNotEnabled()
            .performClick()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()

        assertEquals(0, backs)
        assertEquals(0, hostBacks)
    }

    @Test
    fun `the back button and system back are ignored while a save is in flight`() {
        var backs = 0
        var hostBacks = 0
        val state = editState(isSaving = true)
        compose.setContent {
            LedgerTheme {
                BackHandler { hostBacks += 1 }
                NewSubscriptionScreen(
                    state = state,
                    onNameChange = {},
                    onAmountChange = {},
                    onCurrencyChange = {},
                    onUnitChange = {},
                    onCountChange = {},
                    onDateChange = {},
                    onSave = {},
                    onBack = { backs += 1 },
                )
            }
        }

        compose.onNodeWithContentDescription("Назад")
            .assertIsDisplayed()
            .assertIsNotEnabled()
            .performClick()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()

        assertEquals(0, backs)
        assertEquals(0, hostBacks)
    }

    @Test
    fun `the back button and system back are ignored while the stored row is loading`() {
        var backs = 0
        var hostBacks = 0
        val state = editState(isLoading = true)
        compose.setContent {
            LedgerTheme {
                BackHandler { hostBacks += 1 }
                NewSubscriptionScreen(
                    state = state,
                    onNameChange = {},
                    onAmountChange = {},
                    onCurrencyChange = {},
                    onUnitChange = {},
                    onCountChange = {},
                    onDateChange = {},
                    onSave = {},
                    onBack = { backs += 1 },
                )
            }
        }

        compose.onNodeWithContentDescription("Назад")
            .assertIsDisplayed()
            .assertIsNotEnabled()
            .performClick()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()

        // Leaving during the read would discard LOAD_ERROR before the user could see it.
        assertEquals(0, backs)
        assertEquals(0, hostBacks)
    }

    @Test
    fun `back pressed before the in-flight state recomposes still reads the live leave rule`() {
        var backs = 0
        var canLeave = true
        showForm(editState(), onBack = { backs += 1 }, canLeave = { canLeave })

        // The write started: the view model already says "no", but this composition still holds the
        // pre-write state because no recomposition has been delivered yet.
        canLeave = false
        compose.onNodeWithContentDescription("Назад").performClick()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()

        assertEquals(0, backs)
    }

    @Test
    fun `typing into a failed-load edit form and saving never inserts and shows the error`() {
        val repository = InMemorySubscriptionRepository(emptyList())
        compose.setContent {
            LedgerTheme {
                val viewModel = remember { NewSubscriptionViewModel(repository, editingId = 7L) }
                val state by viewModel.state.collectAsState()
                NewSubscriptionScreen(
                    state = state,
                    onNameChange = viewModel::onNameChange,
                    onAmountChange = viewModel::onAmountChange,
                    onCurrencyChange = viewModel::onCurrencyChange,
                    onUnitChange = viewModel::onUnitChange,
                    onCountChange = viewModel::onCountChange,
                    onDateChange = viewModel::onDateChange,
                    onSave = viewModel::save,
                    onBack = {},
                    onDeleteRequested = viewModel::onDeleteRequested,
                    onDeleteDismissed = viewModel::onDeleteDismissed,
                    onDeleteConfirm = viewModel::confirmDelete,
                )
            }
        }
        compose.waitForIdle()

        // The failed load leaves the edit form with no stored id and its own message.
        compose.onNodeWithText("Изменить подписку").assertIsDisplayed()
        compose.onNodeWithText("Удалить подписку").assertDoesNotExist()
        compose.onNodeWithText(NewSubscriptionViewModel.OPEN_ERROR).performScrollTo().assertIsDisplayed()

        compose.onAllNodes(hasSetTextAction())[0].performTextInput("Ghost")
        compose.onAllNodes(hasSetTextAction())[1].performTextInput("9,99")
        compose.onNodeWithText("Сохранить изменения").performClick()
        compose.waitForIdle()

        // A missing stored id is an error state, never an insert.
        assertEquals(0, repository.addCalls)
        assertEquals(0, repository.updateCalls)
        compose.onNodeWithText(NewSubscriptionViewModel.OPEN_ERROR).performScrollTo().assertIsDisplayed()
    }

    private fun showForm(
        state: NewSubscriptionUiState,
        onBack: () -> Unit = {},
        canLeave: () -> Boolean = { state.canLeave },
        onDeleteRequested: () -> Unit = {},
        onDeleteDismissed: () -> Unit = {},
        onDeleteConfirm: () -> Unit = {},
    ) {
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
                    onBack = onBack,
                    canLeave = canLeave,
                    onDeleteRequested = onDeleteRequested,
                    onDeleteDismissed = onDeleteDismissed,
                    onDeleteConfirm = onDeleteConfirm,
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

    private fun editDraft() = validDraft().copy(subscriptionId = 7L)

    private fun editState(
        draft: SubscriptionDraft = editDraft(),
        storedName: String? = "Netflix",
        isDeleting: Boolean = false,
        isSaving: Boolean = false,
        isLoading: Boolean = false,
        isDeleteDialogVisible: Boolean = false,
        loadFailed: Boolean = false,
        rowGone: Boolean = false,
        errorMessage: String? = null,
    ) = NewSubscriptionUiState(
        draft = draft,
        isEditing = true,
        isSaving = isSaving,
        isLoading = isLoading,
        errorMessage = errorMessage,
        storedName = storedName,
        isDeleteDialogVisible = isDeleteDialogVisible,
        isDeleting = isDeleting,
        loadFailed = loadFailed,
        rowGone = rowGone,
    )
}

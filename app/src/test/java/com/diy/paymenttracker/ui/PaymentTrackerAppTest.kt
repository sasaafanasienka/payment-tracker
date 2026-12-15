package com.diy.paymenttracker.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.diy.paymenttracker.PaymentTrackerApplication
import com.diy.paymenttracker.data.SubscriptionRepository
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.Subscription
import com.diy.paymenttracker.ui.form.NewSubscriptionViewModel
import com.diy.paymenttracker.ui.theme.LedgerTheme
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The production composition end to end: the real [PaymentTrackerApp] over the real application
 * container. This is the wiring EditSubscriptionFlowTest and DeleteSubscriptionFlowTest only
 * imitate — the list, the one form, and the sentinel that decides add vs edit.
 *
 * A row tap opens that row's edit form; back leaves it; the add action must then open a new empty
 * form and insert a fourth row while the previously opened row stays unchanged. A confirmed delete
 * closes the form back to the list.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class PaymentTrackerAppTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val app: PaymentTrackerApplication
        get() = ApplicationProvider.getApplicationContext()

    private val repository: SubscriptionRepository
        get() = app.container.subscriptionRepository

    @Before
    fun seed() {
        // USD rows only: with a USD base the calendar needs no rate request (INV-8: no network).
        app.container.settingsRepository.setBaseCurrency("USD")
        runBlocking {
            repository.observeSubscriptions().first().forEach { repository.delete(it.id) }
            repository.add(netflix()).getOrThrow()
            repository.add(adobe()).getOrThrow()
            repository.add(youtube()).getOrThrow()
        }
    }

    @After
    fun cleanUp() {
        runBlocking {
            repository.observeSubscriptions().first().forEach { repository.delete(it.id) }
        }
    }

    @Test
    fun `back from an edit then add opens a new empty form and inserts a fourth row`() {
        showApp()

        compose.onNodeWithText("Подписки").performClick()
        compose.waitForIdle()

        // Tap a saved row: the edit form opens on that row.
        compose.onNodeWithText("Netflix").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Изменить подписку").assertIsDisplayed()
        compose.onNodeWithText("Удалить подписку").assertIsDisplayed()

        // Change the draft, then leave without saving.
        compose.onNodeWithText("Netflix").performTextReplacement("Netflix Changed")
        compose.onNodeWithContentDescription("Назад").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Netflix Changed").assertDoesNotExist()
        compose.onNodeWithText("Netflix").assertIsDisplayed()

        // The add action after an edit must reset the editing id, not reopen the last row.
        compose.onNodeWithContentDescription("Добавить подписку").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Новая подписка").assertIsDisplayed()
        compose.onNodeWithText("Изменить подписку").assertDoesNotExist()
        compose.onNodeWithText("Сохранить подписку").assertIsNotEnabled()
        compose.onNodeWithText("Удалить подписку").assertDoesNotExist()
        // The add form is empty: the previously opened row is not prefilled.
        compose.onNodeWithText("Netflix").assertDoesNotExist()

        compose.onAllNodes(hasSetTextAction())[0].performTextInput("Spotify")
        compose.onAllNodes(hasSetTextAction())[1].performTextInput("9,99")
        compose.onNodeWithText("Сохранить подписку").performClick()
        compose.waitForIdle()

        // Saving inserted a fourth row and left the previously opened row unchanged.
        compose.onNodeWithText("Spotify").assertIsDisplayed()
        compose.onNodeWithText("9,99 USD").assertIsDisplayed()
        compose.onNodeWithText("Netflix").assertIsDisplayed()
        compose.onNodeWithText("13,99 USD").assertIsDisplayed()
        val stored = runBlocking { repository.observeSubscriptions().first() }
        assertEquals(4, stored.size)
        assertEquals(
            setOf("Netflix", "Adobe Creative Cloud", "YouTube Premium", "Spotify"),
            stored.map { it.name }.toSet(),
        )
        val netflix = stored.single { it.name == "Netflix" }
        assertEquals(1399L, netflix.amountMinor)
        assertEquals("USD", netflix.currency)
        assertEquals(IntervalUnit.MONTH, netflix.intervalUnit)
        assertEquals(1, netflix.intervalCount)
        assertEquals(LocalDate.of(2026, 10, 15), netflix.firstPaymentDate)
    }

    @Test
    fun `a confirmed delete closes the form back to the list`() {
        showApp()

        compose.onNodeWithText("Подписки").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Netflix").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Изменить подписку").assertIsDisplayed()

        compose.onNodeWithText("Удалить подписку").performClick()
        compose.onNodeWithText("Удалить подписку?").assertIsDisplayed()
        compose.onNodeWithText("Удалить").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Изменить подписку").assertDoesNotExist()
        compose.onNodeWithText("Netflix").assertDoesNotExist()
        compose.onNodeWithText("Adobe Creative Cloud").assertIsDisplayed()
        val stored = runBlocking { repository.observeSubscriptions().first() }
        assertEquals(2, stored.size)
        assertTrue(stored.none { it.name == "Netflix" })
    }

    @Test
    fun `a failed delete with a back attempt during it keeps the form open and shows the error`() {
        val gated = GatedFailingRepository(repository)
        showApp(gated)

        compose.onNodeWithText("Подписки").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Netflix").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Изменить подписку").assertIsDisplayed()

        compose.onNodeWithText("Удалить подписку").performClick()
        compose.onNodeWithText("Удалить").performClick()
        // The wrapper suspends until released, so the delete is certainly in flight.
        compose.waitUntil(timeoutMillis = 5_000) { gated.deleteStarted.isCompleted }
        // Wait for the in-flight state to reach the screen before the back attempt.
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("Удаление…").fetchSemanticsNodes().isNotEmpty()
        }

        // Back must not close the form while the write is in flight, or its error is hidden.
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithText("Изменить подписку").assertIsDisplayed()
        compose.onNodeWithText("Удаление…").assertIsDisplayed()

        gated.releaseDelete()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText(NewSubscriptionViewModel.DELETE_ERROR)
                .fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithText("Изменить подписку").assertIsDisplayed()
        compose.onNodeWithText(NewSubscriptionViewModel.DELETE_ERROR).assertIsDisplayed()
        assertTrue(runBlocking { repository.observeSubscriptions().first() }.any { it.name == "Netflix" })
    }

    @Test
    fun `a failed save with a back attempt during it keeps the form open and shows the error`() {
        val gated = GatedFailingSaveRepository(repository)
        showApp(gated)

        compose.onNodeWithText("Подписки").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Netflix").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Изменить подписку").assertIsDisplayed()

        compose.onAllNodes(hasSetTextAction())[1].performTextReplacement("14,99")
        compose.onNodeWithText("Сохранить изменения").performClick()
        // The wrapper suspends until released, so the save is certainly in flight.
        compose.waitUntil(timeoutMillis = 5_000) { gated.updateStarted.isCompleted }

        // Back must not close the form while the write is in flight, or SAVE_ERROR is hidden. The
        // press happens before any recomposition settles, so the screen must ask the view model.
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithText("Изменить подписку").assertIsDisplayed()

        gated.releaseUpdate()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText(NewSubscriptionViewModel.SAVE_ERROR)
                .fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithText("Изменить подписку").assertIsDisplayed()
        compose.onNodeWithText(NewSubscriptionViewModel.SAVE_ERROR).assertIsDisplayed()
        // The refused write changed nothing: the stored row still holds its original amount.
        val stored = runBlocking { repository.observeSubscriptions().first() }
        assertEquals(1399L, stored.single { it.name == "Netflix" }.amountMinor)
    }

    private fun showApp(repositoryOverride: SubscriptionRepository? = null) {
        compose.setContent {
            LedgerTheme {
                PaymentTrackerApp(repository = repositoryOverride)
            }
        }
        compose.waitForIdle()
    }

    /** Delegates to the real repository but lets the delete hang, then fail, on demand. */
    private class GatedFailingRepository(
        private val delegate: SubscriptionRepository,
    ) : SubscriptionRepository by delegate {

        val deleteStarted = CompletableDeferred<Unit>()
        private val release = CompletableDeferred<Unit>()

        override suspend fun delete(id: Long): Result<Unit> {
            deleteStarted.complete(Unit)
            release.await()
            return Result.failure(IllegalStateException("database refused the write"))
        }

        fun releaseDelete() {
            release.complete(Unit)
        }
    }

    /** The save-side twin: the update hangs, then is refused, so a back attempt has a write to wait for. */
    private class GatedFailingSaveRepository(
        private val delegate: SubscriptionRepository,
    ) : SubscriptionRepository by delegate {

        val updateStarted = CompletableDeferred<Unit>()
        private val release = CompletableDeferred<Unit>()

        override suspend fun update(subscription: Subscription): Result<Unit> {
            updateStarted.complete(Unit)
            release.await()
            return Result.failure(IllegalStateException("database refused the write"))
        }

        fun releaseUpdate() {
            release.complete(Unit)
        }
    }

    private fun netflix() = Subscription(
        name = "Netflix",
        amountMinor = 1399L,
        currency = "USD",
        intervalUnit = IntervalUnit.MONTH,
        intervalCount = 1,
        firstPaymentDate = LocalDate.of(2026, 10, 15),
    )

    private fun adobe() = Subscription(
        name = "Adobe Creative Cloud",
        amountMinor = 33900L,
        currency = "USD",
        intervalUnit = IntervalUnit.YEAR,
        intervalCount = 1,
        firstPaymentDate = LocalDate.of(2026, 10, 20),
    )

    private fun youtube() = Subscription(
        name = "YouTube Premium",
        amountMinor = 1199L,
        currency = "USD",
        intervalUnit = IntervalUnit.MONTH,
        intervalCount = 1,
        firstPaymentDate = LocalDate.of(2026, 10, 24),
    )
}

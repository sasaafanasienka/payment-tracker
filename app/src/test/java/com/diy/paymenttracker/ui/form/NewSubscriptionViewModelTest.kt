package com.diy.paymenttracker.ui.form

import com.diy.paymenttracker.data.SubscriptionRepository
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.Subscription
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * REQ-03 and REQ-12 through the view model: a successful save reports the row as saved, and a
 * refused write keeps the form open with an error while nothing is persisted.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NewSubscriptionViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `a successful save hands the settled record shape to the repository`() = runTest(testDispatcher) {
        val repository = RecordingRepository()
        val viewModel = NewSubscriptionViewModel(repository)
        fillValidDraft(viewModel)

        viewModel.save()
        advanceUntilIdle()

        assertEquals(1, repository.attempts)
        val saved = requireNotNull(repository.saved.single())
        assertEquals("Netflix", saved.name)
        assertEquals(1399L, saved.amountMinor)
        assertEquals("USD", saved.currency)
        assertEquals(IntervalUnit.MONTH, saved.intervalUnit)
        assertEquals(1, saved.intervalCount)
        assertEquals(LocalDate.of(2026, 10, 15), saved.firstPaymentDate)

        assertTrue(viewModel.state.value.isSaved)
        assertFalse(viewModel.state.value.isSaving)
        assertNull(viewModel.state.value.errorMessage)
    }

    @Test
    fun `a refused write keeps the form open with an error and saves nothing`() = runTest(testDispatcher) {
        val repository = FailingRepository()
        val viewModel = NewSubscriptionViewModel(repository)
        fillValidDraft(viewModel)

        viewModel.save()
        advanceUntilIdle()

        assertEquals(1, repository.attempts)
        assertEquals(NewSubscriptionViewModel.SAVE_ERROR, viewModel.state.value.errorMessage)
        assertFalse(viewModel.state.value.isSaved)
        assertFalse(viewModel.state.value.isSaving)
        // The draft survives, so the form is still open and retryable (REQ-12).
        assertTrue(viewModel.state.value.canSave)
        assertEquals("Netflix", viewModel.state.value.draft.name)
        assertEquals("13.99", viewModel.state.value.draft.amountText)
    }

    @Test
    fun `editing after a failure clears the error`() = runTest(testDispatcher) {
        val viewModel = NewSubscriptionViewModel(FailingRepository())
        fillValidDraft(viewModel)
        viewModel.save()
        advanceUntilIdle()
        assertTrue(viewModel.state.value.errorMessage != null)

        viewModel.onNameChange("Netflix Premium")

        assertNull(viewModel.state.value.errorMessage)
    }

    @Test
    fun `save does nothing while the draft is invalid`() = runTest(testDispatcher) {
        val repository = RecordingRepository()
        val viewModel = NewSubscriptionViewModel(repository)
        // Blank name, no amount: the disabled save action must not reach the repository.
        viewModel.save()
        advanceUntilIdle()

        assertEquals(0, repository.attempts)
        assertFalse(viewModel.state.value.isSaved)
    }

    @Test
    fun `the save action follows the validation rules`() {
        val viewModel = NewSubscriptionViewModel(RecordingRepository())
        fillValidDraft(viewModel)
        assertTrue(viewModel.state.value.canSave)

        viewModel.onAmountChange("0")
        assertFalse(viewModel.state.value.canSave)

        viewModel.onAmountChange("13.99")
        viewModel.onCountChange("1.5")
        assertFalse(viewModel.state.value.canSave)

        viewModel.onCountChange("12")
        assertTrue(viewModel.state.value.canSave)
        assertEquals("каждые 12 месяцев", viewModel.state.value.draft.intervalPhrase)
    }

    private fun fillValidDraft(viewModel: NewSubscriptionViewModel) {
        viewModel.onNameChange("Netflix")
        viewModel.onAmountChange("13.99")
        viewModel.onCurrencyChange("USD")
        viewModel.onUnitChange(IntervalUnit.MONTH)
        viewModel.onCountChange("1")
        viewModel.onDateChange(LocalDate.of(2026, 10, 15))
    }

    private class RecordingRepository : SubscriptionRepository {
        var attempts = 0
        val saved = mutableListOf<Subscription>()

        override fun observeSubscriptions(): Flow<List<Subscription>> = flowOf(emptyList())

        override suspend fun find(id: Long): Subscription? = null

        override suspend fun add(subscription: Subscription): Result<Long> {
            attempts += 1
            saved += subscription
            return Result.success(1L)
        }

        override suspend fun update(subscription: Subscription): Result<Unit> {
            attempts += 1
            saved += subscription
            return Result.success(Unit)
        }

        override suspend fun delete(id: Long): Result<Unit> = Result.success(Unit)
    }

    private class FailingRepository : SubscriptionRepository {
        var attempts = 0

        override fun observeSubscriptions(): Flow<List<Subscription>> = flowOf(emptyList())

        override suspend fun find(id: Long): Subscription? = null

        override suspend fun add(subscription: Subscription): Result<Long> {
            attempts += 1
            return Result.failure(IllegalStateException("database refused the write"))
        }

        override suspend fun update(subscription: Subscription): Result<Unit> {
            attempts += 1
            return Result.failure(IllegalStateException("database refused the write"))
        }

        override suspend fun delete(id: Long): Result<Unit> =
            Result.failure(IllegalStateException("database refused the write"))
    }
}

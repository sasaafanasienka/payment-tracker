package com.diy.paymenttracker.ui.form

import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.Subscription
import com.diy.paymenttracker.testing.InMemorySubscriptionRepository
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
 * The edit mode of the one form, through the real view model: opening fills the draft from the
 * stored row (REQ-01, REQ-02), saving rewrites that row instead of adding one (REQ-03), a refused
 * write keeps the form open with the add form's error (REQ-11), and leaving writes nothing
 * (REQ-10). The three disabled-save rules are the same ones the add form uses (REQ-07…REQ-09).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EditSubscriptionViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val netflix = Subscription(
        id = 7L,
        name = "Netflix",
        amountMinor = 1399L,
        currency = "USD",
        intervalUnit = IntervalUnit.MONTH,
        intervalCount = 1,
        firstPaymentDate = LocalDate.of(2026, 10, 15),
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `the edit form opens pre-filled from the stored row`() = runTest(testDispatcher) {
        val viewModel = NewSubscriptionViewModel(InMemorySubscriptionRepository(listOf(netflix)), editingId = 7L)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.isEditing)
        assertFalse(state.isLoading)
        assertEquals("Netflix", state.draft.name)
        // REQ-06: the stored 1399 minor units come back as the same editable amount text.
        assertEquals("13,99", state.draft.amountText)
        assertEquals(1399L, state.draft.amountMinor)
        assertEquals("USD", state.draft.currency)
        assertEquals(IntervalUnit.MONTH, state.draft.intervalUnit)
        assertEquals("1", state.draft.intervalCountText)
        assertEquals(LocalDate.of(2026, 10, 15), state.draft.firstPaymentDate)
        assertEquals(7L, state.draft.subscriptionId)
        assertTrue(state.canSave)
    }

    @Test
    fun `saving an edit rewrites the same record and never adds one`() = runTest(testDispatcher) {
        val repository = InMemorySubscriptionRepository(listOf(netflix))
        val viewModel = NewSubscriptionViewModel(repository, editingId = 7L)
        advanceUntilIdle()

        viewModel.onAmountChange("14,99")
        viewModel.onCountChange("2")
        viewModel.save()
        advanceUntilIdle()

        assertTrue(viewModel.state.value.isSaved)
        assertFalse(viewModel.state.value.isSaving)
        assertNull(viewModel.state.value.errorMessage)
        assertEquals(1, repository.updateCalls)
        assertEquals(0, repository.addCalls)

        val stored = repository.stored.single()
        assertEquals(7L, stored.id)
        assertEquals("Netflix", stored.name)
        assertEquals(1499L, stored.amountMinor)
        assertEquals("USD", stored.currency)
        assertEquals(IntervalUnit.MONTH, stored.intervalUnit)
        assertEquals(2, stored.intervalCount)
        assertEquals(LocalDate.of(2026, 10, 15), stored.firstPaymentDate)
    }

    @Test
    fun `a refused edit keeps the form open with the error and changes nothing`() = runTest(testDispatcher) {
        val repository = InMemorySubscriptionRepository(listOf(netflix)).apply { failUpdates = true }
        val viewModel = NewSubscriptionViewModel(repository, editingId = 7L)
        advanceUntilIdle()

        viewModel.onAmountChange("14,99")
        viewModel.save()
        advanceUntilIdle()

        assertEquals(NewSubscriptionViewModel.SAVE_ERROR, viewModel.state.value.errorMessage)
        assertFalse(viewModel.state.value.isSaved)
        assertFalse(viewModel.state.value.isSaving)
        // The form is still open on the edited draft, so a retry needs no retyping (REQ-11).
        assertEquals("14,99", viewModel.state.value.draft.amountText)
        assertTrue(viewModel.state.value.canSave)
        assertEquals(netflix, repository.stored.single())
    }

    @Test
    fun `editing after a failed save clears the error`() = runTest(testDispatcher) {
        val repository = InMemorySubscriptionRepository(listOf(netflix)).apply { failUpdates = true }
        val viewModel = NewSubscriptionViewModel(repository, editingId = 7L)
        advanceUntilIdle()
        viewModel.save()
        advanceUntilIdle()
        assertTrue(viewModel.state.value.errorMessage != null)

        viewModel.onNameChange("Netflix Premium")

        assertNull(viewModel.state.value.errorMessage)
    }

    @Test
    fun `leaving the edit form without saving never writes`() = runTest(testDispatcher) {
        val repository = InMemorySubscriptionRepository(listOf(netflix))
        val viewModel = NewSubscriptionViewModel(repository, editingId = 7L)
        advanceUntilIdle()

        viewModel.onNameChange("Netflix Premium")
        viewModel.onAmountChange("99,00")
        viewModel.onUnitChange(IntervalUnit.YEAR)
        advanceUntilIdle()

        assertEquals(0, repository.updateCalls)
        assertEquals(0, repository.addCalls)
        assertEquals(netflix, repository.stored.single())
    }

    @Test
    fun `a row that is no longer stored reports an error and keeps save disabled`() = runTest(testDispatcher) {
        val viewModel = NewSubscriptionViewModel(InMemorySubscriptionRepository(emptyList()), editingId = 7L)
        advanceUntilIdle()

        assertEquals(NewSubscriptionViewModel.OPEN_ERROR, viewModel.state.value.errorMessage)
        assertFalse(viewModel.state.value.isLoading)
        assertFalse(viewModel.state.value.canSave)
        assertFalse(viewModel.state.value.canDelete)
        assertTrue(viewModel.state.value.rowGone)
        assertNull(viewModel.state.value.draft.subscriptionId)
    }

    @Test
    fun `a throwing load keeps LOAD_ERROR and save writes nothing`() = runTest(testDispatcher) {
        val repository = InMemorySubscriptionRepository(listOf(netflix)).apply { failFinds = true }
        val viewModel = NewSubscriptionViewModel(repository, editingId = 7L)
        advanceUntilIdle()

        assertEquals(NewSubscriptionViewModel.LOAD_ERROR, viewModel.state.value.errorMessage)
        assertFalse(viewModel.state.value.isLoading)
        assertFalse(viewModel.state.value.canSave)
        assertTrue(viewModel.state.value.loadFailed)

        // Naming and pricing the draft must not enable a save that can only re-report the failed
        // read: the load failure stays in the state, so save is disabled and nothing is written.
        viewModel.onNameChange("Ghost")
        viewModel.onAmountChange("9,99")
        assertFalse(viewModel.state.value.canSave)
        assertEquals(NewSubscriptionViewModel.LOAD_ERROR, viewModel.state.value.errorMessage)
        viewModel.save()
        advanceUntilIdle()

        assertEquals(NewSubscriptionViewModel.LOAD_ERROR, viewModel.state.value.errorMessage)
        assertEquals(0, repository.addCalls)
        assertEquals(0, repository.updateCalls)
        assertEquals(0, repository.deleteCalls)
        assertEquals(netflix, repository.stored.single())
    }

    @Test
    fun `a save after the row vanished reports the non-retryable message`() = runTest(testDispatcher) {
        val repository = InMemorySubscriptionRepository(listOf(netflix))
        val viewModel = NewSubscriptionViewModel(repository, editingId = 7L)
        advanceUntilIdle()
        assertTrue(repository.delete(7L).isSuccess)

        viewModel.onNameChange("Ghost")
        viewModel.save()
        advanceUntilIdle()

        assertEquals(NewSubscriptionViewModel.OPEN_ERROR, viewModel.state.value.errorMessage)
        assertFalse(viewModel.state.value.isSaved)
        assertFalse(viewModel.state.value.isSaving)
        assertEquals(0, repository.addCalls)
        assertEquals(1, repository.updateCalls)
        assertTrue(repository.stored.isEmpty())
    }

    @Test
    fun `a vanished row is terminal so a second save writes nothing`() = runTest(testDispatcher) {
        val repository = InMemorySubscriptionRepository(listOf(netflix))
        val viewModel = NewSubscriptionViewModel(repository, editingId = 7L)
        advanceUntilIdle()
        assertTrue(repository.delete(7L).isSuccess)

        viewModel.onNameChange("Ghost")
        viewModel.save()
        advanceUntilIdle()

        // The first attempt discovered the row was gone; both controls are now terminal.
        assertTrue(viewModel.state.value.rowGone)
        assertFalse(viewModel.state.value.canSave)
        assertFalse(viewModel.state.value.canDelete)
        assertEquals(NewSubscriptionViewModel.OPEN_ERROR, viewModel.state.value.errorMessage)
        assertEquals(1, repository.updateCalls)

        // A second save, even with a still-valid draft, must not write again.
        viewModel.onAmountChange("9,99")
        viewModel.save()
        advanceUntilIdle()

        assertEquals(1, repository.updateCalls)
        assertEquals(0, repository.addCalls)
        // Only the test's own setup delete ran; the form never tried to delete either.
        assertEquals(1, repository.deleteCalls)
        assertTrue(repository.stored.isEmpty())
    }

    @Test
    fun `the edit mode keeps the same three save rules`() = runTest(testDispatcher) {
        val viewModel = NewSubscriptionViewModel(InMemorySubscriptionRepository(listOf(netflix)), editingId = 7L)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.canSave)

        viewModel.onNameChange("")
        assertFalse("empty name", viewModel.state.value.canSave)
        viewModel.onNameChange("Netflix")

        viewModel.onAmountChange("0")
        assertFalse("zero amount", viewModel.state.value.canSave)
        viewModel.onAmountChange("0.00")
        assertFalse("zero amount with decimals", viewModel.state.value.canSave)
        viewModel.onAmountChange("-1.00")
        assertFalse("negative amount", viewModel.state.value.canSave)
        viewModel.onAmountChange("13,99")

        viewModel.onCountChange("0")
        assertFalse("zero count", viewModel.state.value.canSave)
        viewModel.onCountChange("1.5")
        assertFalse("fractional count", viewModel.state.value.canSave)
        viewModel.onCountChange("1")
        assertTrue(viewModel.state.value.canSave)
    }

    @Test
    fun `a save while the stored row is still loading is ignored`() = runTest(testDispatcher) {
        val repository = InMemorySubscriptionRepository(listOf(netflix))
        val viewModel = NewSubscriptionViewModel(repository, editingId = 7L)
        // No advanceUntilIdle: the load has not run, so the draft is still the empty one.
        assertFalse(viewModel.state.value.canSave)

        viewModel.save()
        advanceUntilIdle()

        assertEquals(0, repository.updateCalls)
        assertEquals(0, repository.addCalls)
    }

    @Test
    fun `a zero-decimal currency round-trips through the form unchanged`() = runTest(testDispatcher) {
        val jpy = Subscription(
            id = 9L,
            name = "Manga",
            amountMinor = 1500L,
            currency = "JPY",
            intervalUnit = IntervalUnit.MONTH,
            intervalCount = 1,
            firstPaymentDate = LocalDate.of(2026, 10, 15),
        )
        val repository = InMemorySubscriptionRepository(listOf(jpy))
        val viewModel = NewSubscriptionViewModel(repository, editingId = 9L)
        advanceUntilIdle()

        // INV-1: JPY has no minor-unit fraction, so 1500 is prefilled and parsed back as 1500.
        assertEquals("1500", viewModel.state.value.draft.amountText)
        assertEquals(1500L, viewModel.state.value.draft.amountMinor)
        assertTrue(viewModel.state.value.canSave)

        viewModel.save()
        advanceUntilIdle()

        assertEquals(1, repository.updateCalls)
        assertEquals(0, repository.addCalls)
        assertEquals(jpy, repository.stored.single())
    }

    @Test
    fun `the add mode stays an insert with no id`() = runTest(testDispatcher) {
        val repository = InMemorySubscriptionRepository()
        val viewModel = NewSubscriptionViewModel(repository)
        advanceUntilIdle()
        assertFalse(viewModel.state.value.isEditing)
        assertNull(viewModel.state.value.draft.subscriptionId)

        viewModel.onNameChange("Spotify")
        viewModel.onAmountChange("9,99")
        viewModel.onCurrencyChange("USD")
        viewModel.save()
        advanceUntilIdle()

        assertEquals(1, repository.addCalls)
        assertEquals(0, repository.updateCalls)
        assertEquals(1L, repository.stored.single().id)
    }
}

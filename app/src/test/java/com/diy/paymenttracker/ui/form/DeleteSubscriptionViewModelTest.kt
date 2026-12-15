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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The delete path through the real view model: asking for the confirmation names the stored record
 * (REQ-01, REQ-02), declining writes nothing and keeps the form (REQ-03), confirming removes exactly
 * that record (REQ-04, REQ-06), and a refused delete keeps it with an error (REQ-10). The add form
 * has no delete path at all.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DeleteSubscriptionViewModelTest {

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
    fun `the edit form offers the delete action and asking for it names the stored record`() =
        runTest(testDispatcher) {
            val repository = repository()
            val viewModel = NewSubscriptionViewModel(repository, editingId = 2L)
            advanceUntilIdle()

            // REQ-01: the form holds a stored row, which is what makes deleting possible.
            assertTrue(viewModel.state.value.isEditing)
            assertEquals("Adobe Creative Cloud", viewModel.state.value.storedName)
            assertEquals(0, repository.deleteCalls)

            viewModel.onDeleteRequested()

            // REQ-02: the confirmation is asked for, and nothing has been written yet.
            assertTrue(viewModel.state.value.isDeleteDialogVisible)
            assertFalse(viewModel.state.value.isDeleted)
            assertEquals(0, repository.deleteCalls)
            assertEquals(3, repository.stored.size)
        }

    @Test
    fun `an unsaved rename does not change the record the confirmation names`() = runTest(testDispatcher) {
        val viewModel = NewSubscriptionViewModel(repository(), editingId = 2L)
        advanceUntilIdle()

        // The user typed a new name but has not saved it; the dialog must still name the stored row.
        viewModel.onNameChange("Adobe Acrobat")
        viewModel.onDeleteRequested()

        assertEquals("Adobe Acrobat", viewModel.state.value.draft.name)
        assertEquals("Adobe Creative Cloud", viewModel.state.value.storedName)
    }

    @Test
    fun `declining the confirmation keeps the record and the form`() = runTest(testDispatcher) {
        val repository = repository()
        val viewModel = NewSubscriptionViewModel(repository, editingId = 2L)
        advanceUntilIdle()
        val before = repository.stored

        viewModel.onDeleteRequested()
        viewModel.onDeleteDismissed()
        advanceUntilIdle()

        // REQ-03: nothing written, nothing removed, the form still holds the same row.
        assertFalse(viewModel.state.value.isDeleteDialogVisible)
        assertFalse(viewModel.state.value.isDeleted)
        assertTrue(viewModel.state.value.isEditing)
        assertEquals("Adobe Creative Cloud", viewModel.state.value.draft.name)
        assertEquals(0, repository.deleteCalls)
        assertEquals(before, repository.stored)
    }

    @Test
    fun `confirming removes exactly that record and reports it`() = runTest(testDispatcher) {
        val repository = repository()
        val viewModel = NewSubscriptionViewModel(repository, editingId = 2L)
        advanceUntilIdle()

        viewModel.onDeleteRequested()
        viewModel.confirmDelete()
        advanceUntilIdle()

        // REQ-04, REQ-06: one delete, the middle row gone, the other two untouched.
        assertTrue(viewModel.state.value.isDeleted)
        assertFalse(viewModel.state.value.isDeleting)
        assertFalse(viewModel.state.value.isDeleteDialogVisible)
        assertEquals(1, repository.deleteCalls)
        assertEquals(listOf(1L, 3L), repository.stored.map { it.id })
        assertEquals(listOf("Netflix", "Яндекс Плюс"), repository.stored.map { it.name })
        assertEquals(netflix(), repository.stored[0])
        assertEquals(yandexPlus(), repository.stored[1])
    }

    @Test
    fun `a refused delete keeps the record and shows an error`() = runTest(testDispatcher) {
        val repository = repository().apply { failDeletes = true }
        val viewModel = NewSubscriptionViewModel(repository, editingId = 2L)
        advanceUntilIdle()
        val before = repository.stored

        viewModel.onDeleteRequested()
        viewModel.confirmDelete()
        advanceUntilIdle()

        // REQ-10: the form stays open with the message, and the record is still there.
        assertFalse(viewModel.state.value.isDeleted)
        assertFalse(viewModel.state.value.isDeleting)
        assertEquals(NewSubscriptionViewModel.DELETE_ERROR, viewModel.state.value.errorMessage)
        assertTrue(viewModel.state.value.isEditing)
        assertEquals(1, repository.deleteCalls)
        assertEquals(before, repository.stored)
    }

    @Test
    fun `a row that vanished under the form fails visibly instead of reporting a delete`() =
        runTest(testDispatcher) {
            val repository = repository()
            val viewModel = NewSubscriptionViewModel(repository, editingId = 2L)
            advanceUntilIdle()

            // Something removed the row after the form opened it.
            assertTrue(repository.delete(2L).isSuccess)
            viewModel.onDeleteRequested()
            viewModel.confirmDelete()
            advanceUntilIdle()

            assertFalse(viewModel.state.value.isDeleted)
            assertEquals(NewSubscriptionViewModel.OPEN_ERROR, viewModel.state.value.errorMessage)
            assertEquals(listOf(1L, 3L), repository.stored.map { it.id })
        }

    @Test
    fun `a vanished row is terminal so a second delete writes nothing`() = runTest(testDispatcher) {
        val repository = repository()
        val viewModel = NewSubscriptionViewModel(repository, editingId = 2L)
        advanceUntilIdle()

        // The row is removed behind the form's back; the first delete reports the gone row.
        assertTrue(repository.delete(2L).isSuccess)
        viewModel.onDeleteRequested()
        viewModel.confirmDelete()
        advanceUntilIdle()

        assertTrue(viewModel.state.value.rowGone)
        assertFalse(viewModel.state.value.canDelete)
        assertFalse(viewModel.state.value.canSave)
        assertEquals(NewSubscriptionViewModel.OPEN_ERROR, viewModel.state.value.errorMessage)
        assertEquals(2, repository.deleteCalls)

        // Neither control can retry the gone row: asking again opens nothing, confirming writes nothing.
        viewModel.onDeleteRequested()
        assertFalse(viewModel.state.value.isDeleteDialogVisible)
        viewModel.confirmDelete()
        advanceUntilIdle()

        assertEquals(2, repository.deleteCalls)
        assertEquals(0, repository.updateCalls)
        assertEquals(0, repository.addCalls)
        assertEquals(listOf(1L, 3L), repository.stored.map { it.id })
    }

    @Test
    fun `the add form has no delete path`() = runTest(testDispatcher) {
        val repository = repository()
        val viewModel = NewSubscriptionViewModel(repository)
        advanceUntilIdle()
        viewModel.onNameChange("Spotify")
        viewModel.onAmountChange("9,99")

        viewModel.onDeleteRequested()
        viewModel.confirmDelete()
        advanceUntilIdle()

        // REQ-01: only a stored row can be deleted, so nothing is asked and nothing is written.
        assertFalse(viewModel.state.value.isEditing)
        assertFalse(viewModel.state.value.isDeleteDialogVisible)
        assertFalse(viewModel.state.value.isDeleted)
        assertEquals(0, repository.deleteCalls)
        assertEquals(3, repository.stored.size)
    }

    @Test
    fun `a save during an in-flight delete is ignored`() = runTest(testDispatcher) {
        val repository = repository()
        val viewModel = NewSubscriptionViewModel(repository, editingId = 2L)
        advanceUntilIdle()

        viewModel.onDeleteRequested()
        viewModel.confirmDelete()
        assertTrue(viewModel.state.value.isDeleting)

        // The delete owns the row until it settles: the form cannot save over it meanwhile.
        viewModel.onNameChange("Adobe Acrobat")
        viewModel.onAmountChange("99,99")
        assertFalse(viewModel.state.value.canSave)
        viewModel.save()
        advanceUntilIdle()

        assertEquals(0, repository.updateCalls)
        assertEquals(0, repository.addCalls)
        assertEquals(1, repository.deleteCalls)
        assertTrue(viewModel.state.value.isDeleted)
    }

    @Test
    fun `a delete request during an in-flight save is ignored`() = runTest(testDispatcher) {
        val repository = repository()
        val viewModel = NewSubscriptionViewModel(repository, editingId = 2L)
        advanceUntilIdle()

        viewModel.onAmountChange("99,99")
        viewModel.save()
        assertTrue(viewModel.state.value.isSaving)

        viewModel.onDeleteRequested()

        assertFalse(viewModel.state.value.isDeleteDialogVisible)
        advanceUntilIdle()
        assertEquals(1, repository.updateCalls)
        assertEquals(0, repository.deleteCalls)
        assertEquals(3, repository.stored.size)
        assertTrue(viewModel.state.value.isSaved)
    }

    @Test
    fun `confirming a delete during an in-flight save is ignored`() = runTest(testDispatcher) {
        val repository = repository()
        val viewModel = NewSubscriptionViewModel(repository, editingId = 2L)
        advanceUntilIdle()

        viewModel.onDeleteRequested()
        assertTrue(viewModel.state.value.isDeleteDialogVisible)
        viewModel.onAmountChange("99,99")
        viewModel.save()
        assertTrue(viewModel.state.value.isSaving)

        viewModel.confirmDelete()
        advanceUntilIdle()

        assertEquals(1, repository.updateCalls)
        assertEquals(0, repository.deleteCalls)
        assertEquals(3, repository.stored.size)
        assertEquals(9999L, repository.stored[1].amountMinor)
        assertFalse(viewModel.state.value.isDeleted)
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

package com.diy.paymenttracker.ui.form

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diy.paymenttracker.data.SubscriptionGoneException
import com.diy.paymenttracker.data.SubscriptionRepository
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.Subscription
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One form, three jobs. With [editingId] null it adds a subscription; with an id it opens that
 * stored row pre-filled and rewrites it in place, or removes it after a confirmation (REQ-01,
 * REQ-03, REQ-04). The validation, the save failure handling and the screen are the same in both
 * modes, so an edit can never take a looser path than an add.
 */
class NewSubscriptionViewModel(
    private val repository: SubscriptionRepository,
    private val editingId: Long? = null,
) : ViewModel() {

    private val _state = MutableStateFlow(
        NewSubscriptionUiState(
            isEditing = editingId != null,
            isLoading = editingId != null,
        ),
    )
    val state: StateFlow<NewSubscriptionUiState> = _state.asStateFlow()

    init {
        // Reading the id rather than a passed-in record keeps the form filled after a process
        // restart, when the screen is recreated before the list has emitted anything (REQ-12).
        editingId?.let(::load)
    }

    fun onNameChange(value: String) = edit { it.copy(name = value) }

    fun onAmountChange(value: String) = edit { it.copy(amountText = value) }

    fun onCurrencyChange(value: String) = edit { it.copy(currency = value) }

    fun onUnitChange(value: IntervalUnit) = edit { it.copy(intervalUnit = value) }

    fun onCountChange(value: String) = edit { it.copy(intervalCountText = value) }

    fun onDateChange(value: LocalDate) = edit { it.copy(firstPaymentDate = value) }

    fun onSavedHandled() = _state.update { it.copy(isSaved = false) }

    /**
     * REQ-03 save in place, and REQ-11: on failure the form stays open with a message and the
     * stored row keeps its previous values.
     */
    fun save() {
        val current = _state.value
        if (!current.canSave) return
        val subscription = current.draft.toSubscription() ?: return
        _state.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            // The same outcome type either way: an edit rewrites, an add inserts a new row.
            val outcome: Result<Unit> =
                if (editingId != null) repository.update(subscription) else repository.add(subscription).map { Unit }
            outcome
                .onSuccess { _state.update { state -> state.copy(isSaving = false, isSaved = true) } }
                .onFailure { error ->
                    _state.update { state ->
                        state.copy(
                            isSaving = false,
                            // A gone row is terminal: the next tap must not rewrite a row that
                            // no longer exists, so both save and delete stay disabled.
                            rowGone = state.rowGone || error is SubscriptionGoneException,
                            errorMessage = writeFailure(error, SAVE_ERROR),
                        )
                    }
                }
        }
    }

    private fun load(id: Long) {
        viewModelScope.launch {
            val result: Result<Subscription?> = try {
                Result.success(repository.find(id))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Result.failure(error)
            }
            _state.update { current ->
                when {
                    result.isFailure -> current.copy(
                        isLoading = false,
                        loadFailed = true,
                        errorMessage = LOAD_ERROR,
                    )
                    result.getOrNull() == null -> current.copy(
                        isLoading = false,
                        // The row is gone: keep the form open on an invalid draft, say why, and
                        // record the terminal outcome so save and delete cannot retry it.
                        rowGone = true,
                        errorMessage = OPEN_ERROR,
                    )
                    else -> {
                        val stored = requireNotNull(result.getOrNull())
                        // REQ-02: the stored name is what the delete confirmation names, not an
                        // unsaved edit of the field.
                        current.copy(
                            isLoading = false,
                            draft = SubscriptionDraft.from(stored),
                            storedName = stored.name,
                        )
                    }
                }
            }
        }
    }

    /**
     * REQ-01, REQ-02: only a form holding a stored row can delete, and asking is all this does —
     * nothing is written until [confirmDelete].
     */
    fun onDeleteRequested() {
        val current = _state.value
        // A gone row has nothing left to delete, so asking again can only fail.
        if (current.rowGone || current.loadFailed) return
        if (current.draft.subscriptionId == null || current.isDeleting || current.isSaving) return
        _state.update { it.copy(isDeleteDialogVisible = true, errorMessage = null) }
    }

    /** REQ-03: declining writes nothing and leaves the form exactly as it was. */
    fun onDeleteDismissed() = _state.update { it.copy(isDeleteDialogVisible = false) }

    /**
     * REQ-04…REQ-06: removes exactly the stored row this form holds. REQ-10: a refused or vanished
     * row keeps the form open with a message and the record untouched.
     */
    fun confirmDelete() {
        val current = _state.value
        val id = current.draft.subscriptionId ?: return
        if (current.rowGone) return
        if (!current.isDeleteDialogVisible || current.isDeleting || current.isSaving) return
        _state.update { it.copy(isDeleteDialogVisible = false, isDeleting = true, errorMessage = null) }
        viewModelScope.launch {
            repository.delete(id)
                .onSuccess {
                    _state.update { state -> state.copy(isDeleting = false, isDeleted = true) }
                }
                .onFailure { error ->
                    _state.update { state ->
                        state.copy(
                            isDeleting = false,
                            // REQ-10: a vanished row is terminal, not an invitation to retry.
                            rowGone = state.rowGone || error is SubscriptionGoneException,
                            errorMessage = writeFailure(error, DELETE_ERROR),
                        )
                    }
                }
        }
    }

    /** The screen has left for the list, so the finished flag must not fire again. */
    fun onDeletedHandled() = _state.update { it.copy(isDeleted = false) }

    private fun edit(transform: (SubscriptionDraft) -> SubscriptionDraft) {
        _state.update { current ->
            current.copy(
                draft = transform(current.draft),
                // Typing cannot clear a failure that is about the stored record: a failed read
                // keeps LOAD_ERROR and a gone row keeps its non-retryable message.
                errorMessage = when {
                    current.loadFailed -> LOAD_ERROR
                    current.rowGone -> OPEN_ERROR
                    else -> null
                },
            )
        }
    }

    /** A row that vanished must not invite a retry; only a refused write uses the generic copy. */
    private fun writeFailure(error: Throwable, fallback: String): String =
        if (error is SubscriptionGoneException) OPEN_ERROR else fallback

    companion object {
        const val SAVE_ERROR = "Не удалось сохранить подписку. Попробуйте ещё раз."
        const val OPEN_ERROR = "Подписка не найдена. Возможно, её уже удалили."
        const val LOAD_ERROR = "Не удалось открыть подписку. Попробуйте ещё раз."
        const val DELETE_ERROR = "Не удалось удалить подписку. Попробуйте ещё раз."
    }
}

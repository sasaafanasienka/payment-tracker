package com.diy.paymenttracker.ui.form

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diy.paymenttracker.data.SubscriptionRepository
import com.diy.paymenttracker.domain.IntervalUnit
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One form, two jobs. With [editingId] null it adds a subscription; with an id it opens that stored
 * row pre-filled and rewrites it in place (REQ-01, REQ-03). The validation, the save failure
 * handling and the screen are the same in both modes, so an edit can never take a looser path than
 * an add.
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
        val editing = current.draft.subscriptionId != null
        _state.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            // The same outcome type either way: an edit rewrites, an add inserts a new row.
            val outcome: Result<Unit> =
                if (editing) repository.update(subscription) else repository.add(subscription).map { Unit }
            outcome
                .onSuccess { _state.update { state -> state.copy(isSaving = false, isSaved = true) } }
                .onFailure {
                    _state.update { state ->
                        state.copy(isSaving = false, errorMessage = SAVE_ERROR)
                    }
                }
        }
    }

    private fun load(id: Long) {
        viewModelScope.launch {
            val stored = try {
                repository.find(id)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                null
            }
            _state.update { current ->
                if (stored == null) {
                    // The row is gone: keep the form open on an invalid draft so save stays
                    // disabled, and say why.
                    current.copy(isLoading = false, errorMessage = OPEN_ERROR)
                } else {
                    current.copy(isLoading = false, draft = SubscriptionDraft.from(stored))
                }
            }
        }
    }

    private fun edit(transform: (SubscriptionDraft) -> SubscriptionDraft) {
        _state.update { current -> current.copy(draft = transform(current.draft), errorMessage = null) }
    }

    companion object {
        const val SAVE_ERROR = "Не удалось сохранить подписку. Попробуйте ещё раз."
        const val OPEN_ERROR = "Не удалось открыть подписку. Попробуйте ещё раз."
    }
}

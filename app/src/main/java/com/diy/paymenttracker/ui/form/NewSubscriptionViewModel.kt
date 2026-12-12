package com.diy.paymenttracker.ui.form

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diy.paymenttracker.data.SubscriptionRepository
import com.diy.paymenttracker.domain.IntervalUnit
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class NewSubscriptionViewModel(
    private val repository: SubscriptionRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(NewSubscriptionUiState())
    val state: StateFlow<NewSubscriptionUiState> = _state.asStateFlow()

    fun onNameChange(value: String) = edit { it.copy(name = value) }

    fun onAmountChange(value: String) = edit { it.copy(amountText = value) }

    fun onCurrencyChange(value: String) = edit { it.copy(currency = value) }

    fun onUnitChange(value: IntervalUnit) = edit { it.copy(intervalUnit = value) }

    fun onCountChange(value: String) = edit { it.copy(intervalCountText = value) }

    fun onDateChange(value: LocalDate) = edit { it.copy(firstPaymentDate = value) }

    fun onSavedHandled() = _state.update { it.copy(isSaved = false) }

    /** REQ-03 save, and REQ-12: on failure the form stays open with a message and no row is added. */
    fun save() {
        val current = _state.value
        if (!current.canSave) return
        val subscription = current.draft.toSubscription() ?: return
        _state.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            repository.add(subscription)
                .onSuccess { _state.update { state -> state.copy(isSaving = false, isSaved = true) } }
                .onFailure {
                    _state.update { state ->
                        state.copy(isSaving = false, errorMessage = SAVE_ERROR)
                    }
                }
        }
    }

    private fun edit(transform: (SubscriptionDraft) -> SubscriptionDraft) {
        _state.update { current -> current.copy(draft = transform(current.draft), errorMessage = null) }
    }

    companion object {
        const val SAVE_ERROR = "Не удалось сохранить подписку. Попробуйте ещё раз."
    }
}

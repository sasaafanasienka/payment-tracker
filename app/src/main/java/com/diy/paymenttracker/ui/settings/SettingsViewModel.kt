package com.diy.paymenttracker.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diy.paymenttracker.data.SubscriptionRepository
import com.diy.paymenttracker.data.fx.FxRates
import com.diy.paymenttracker.data.fx.FxStatus
import com.diy.paymenttracker.data.settings.SettingsRepository
import com.diy.paymenttracker.ui.RussianDates
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The Настройки screen's state: the base currency (REQ-25, REQ-34), the rate date the app holds
 * (REQ-28), and the last request's outcome (REQ-31, REQ-32).
 */
data class SettingsUiState(
    val baseCurrency: String = "USD",
    val rateDate: LocalDate? = null,
    val isRefreshing: Boolean = false,
    val status: FxStatus? = null,
) {
    /** `обновление…` / `курс на 12.12.2026` / `ещё не загружены`. */
    val rateCaption: String
        get() = when {
            isRefreshing -> "обновление…"
            rateDate != null -> "курс на ${RussianDates.numeric(rateDate)}"
            status is FxStatus.Failed -> "курсы не загружены"
            else -> "ещё не загружены"
        }

    /** The failure line under the row: what failed and which date is still on screen. */
    val rateMessage: String?
        get() = when (val current = status) {
            is FxStatus.Failed -> "Не удалось получить курсы: ${current.failure.message}"
            is FxStatus.Cached -> "Не удалось обновить (${current.failure.message}) — показаны курсы на " +
                (current.date?.let(RussianDates::numeric) ?: "прошлую дату")
            else -> null
        }

    /** The refresh action's own words (REQ-32). */
    val refreshLabel: String
        get() = if (isRefreshing) "Обновление…" else "Обновить"
}

/**
 * REQ-25: the base currency the user chooses is written straight to the settings store, so every
 * screen that converts reads the same value. REQ-32: the refresh asks for one request covering
 * every currency the saved subscriptions use.
 */
class SettingsViewModel(
    private val settings: SettingsRepository,
    private val fx: FxRates,
    private val subscriptions: SubscriptionRepository,
) : ViewModel() {

    val state: StateFlow<SettingsUiState> =
        combine(settings.baseCurrency, fx.state) { base, rates ->
            SettingsUiState(
                baseCurrency = base,
                rateDate = rates.rateDate,
                isRefreshing = rates.isRefreshing,
                status = rates.status,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = SettingsUiState(baseCurrency = settings.baseCurrency.value),
        )

    fun onBaseCurrencyChange(code: String) {
        settings.setBaseCurrency(code)
    }

    fun onRefreshRates() {
        viewModelScope.launch {
            val base = settings.baseCurrency.value
            // REQ-26: the base currency needs no quote of its own.
            val quotes = subscriptions.observeSubscriptions().first()
                .map { it.currency.trim().uppercase() }
                .filter { it.isNotEmpty() && it != base }
                .toSet()
            fx.refresh(base = base, quotes = quotes)
        }
    }
}

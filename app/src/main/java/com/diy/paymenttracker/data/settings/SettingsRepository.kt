package com.diy.paymenttracker.data.settings

import android.content.SharedPreferences
import com.diy.paymenttracker.domain.CurrencyCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The one setting this story adds (REQ-25): the currency every converted figure is expressed in.
 * Until the user picks one, it is the device's own currency (REQ-34).
 */
interface SettingsRepository {

    val baseCurrency: StateFlow<String>

    fun setBaseCurrency(code: String)
}

/**
 * Stored in `SharedPreferences` beside the rate cache, so the Room schema and its version-1 export
 * stay untouched and this story needs no migration.
 */
class SharedPreferencesSettingsRepository(
    private val preferences: SharedPreferences,
    deviceCurrency: () -> String = CurrencyCatalog::defaultCurrencyCode,
) : SettingsRepository {

    private val stored = MutableStateFlow(readBaseCurrency() ?: deviceCurrency())
    override val baseCurrency: StateFlow<String> = stored.asStateFlow()

    override fun setBaseCurrency(code: String) {
        val clean = code.trim().uppercase()
        if (!ISO_CODE.matches(clean)) return
        preferences.edit().putString(BASE_CURRENCY_KEY, clean).apply()
        stored.value = clean
    }

    private fun readBaseCurrency(): String? =
        preferences.getString(BASE_CURRENCY_KEY, null)?.trim()?.uppercase()?.takeIf { ISO_CODE.matches(it) }

    companion object {
        const val BASE_CURRENCY_KEY = "base_currency"
        private val ISO_CODE = Regex("^[A-Z]{3}$")
    }
}

/** Deterministic settings for tests and previews: no disk, no device locale. */
class InMemorySettingsRepository(
    initial: String = "USD",
) : SettingsRepository {

    private val stored = MutableStateFlow(initial.trim().uppercase())
    override val baseCurrency: StateFlow<String> = stored.asStateFlow()

    override fun setBaseCurrency(code: String) {
        val clean = code.trim().uppercase()
        if (clean.length == 3) stored.value = clean
    }
}

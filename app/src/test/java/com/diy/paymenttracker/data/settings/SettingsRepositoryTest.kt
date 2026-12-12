package com.diy.paymenttracker.data.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * REQ-25 and REQ-34: the base currency defaults to the device's own, and a choice the user makes
 * survives a restart of the process.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsRepositoryTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private lateinit var preferences: SharedPreferences

    @Before
    fun setUp() {
        preferences = context.getSharedPreferences("settings-test", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
    }

    @Test
    fun `with nothing saved the device currency is the base`() {
        val repository = SharedPreferencesSettingsRepository(preferences) { "BYN" }

        assertEquals("BYN", repository.baseCurrency.value)
        assertEquals("nothing was written", null, preferences.getString("base_currency", null))
    }

    @Test
    fun `the saved base currency is the one every screen reads, also after a restart`() {
        SharedPreferencesSettingsRepository(preferences) { "BYN" }.setBaseCurrency("eur")

        // A second instance stands in for the next process start: it reads the stored value.
        assertEquals("EUR", SharedPreferencesSettingsRepository(preferences) { "BYN" }.baseCurrency.value)
    }

    @Test
    fun `a code that is not an ISO 4217 code is ignored`() {
        val repository = SharedPreferencesSettingsRepository(preferences) { "BYN" }

        repository.setBaseCurrency("XX")
        assertEquals("BYN", repository.baseCurrency.value)

        repository.setBaseCurrency("by")
        assertEquals("BYN", repository.baseCurrency.value)
    }

    @Test
    fun `the in-memory store used by tests and previews keeps the same contract`() {
        val settings = InMemorySettingsRepository("USD")

        settings.setBaseCurrency("byn")

        assertEquals("BYN", settings.baseCurrency.value)
    }
}

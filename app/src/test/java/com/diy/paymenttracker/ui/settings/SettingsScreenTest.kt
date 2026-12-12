package com.diy.paymenttracker.ui.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.diy.paymenttracker.data.fx.FxFailure
import com.diy.paymenttracker.data.fx.FxFetch
import com.diy.paymenttracker.data.fx.FxStatus
import com.diy.paymenttracker.ui.theme.LedgerTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * REQ-25, REQ-28, REQ-31 and REQ-32 on the real Настройки tree: the chosen base currency, the rate
 * date the app holds, the refresh action, and the failure it must report instead of hiding.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val rateDate = LocalDate.of(2026, 12, 12)

    @Test
    fun `the screen shows the base currency, the rate date and the refresh action`() {
        show(SettingsUiState(baseCurrency = "BYN", rateDate = rateDate))

        compose.onNodeWithText("Настройки").assertIsDisplayed()
        compose.onNodeWithText("Базовая валюта").assertIsDisplayed()
        compose.onNodeWithText("BYN").assertIsDisplayed()
        compose.onNodeWithText("Курсы валют").assertIsDisplayed()
        compose.onNodeWithText("курс на 12.12.2026").assertIsDisplayed()
        compose.onNodeWithText("Обновить").assertIsDisplayed()
        compose.onNodeWithText("Данные только на устройстве").assertIsDisplayed()
    }

    @Test
    fun `picking another currency reports it to the settings store`() {
        var picked: String? = null
        show(SettingsUiState(baseCurrency = "BYN"), onBaseCurrencyChange = { picked = it })

        compose.onNodeWithContentDescription("Базовая валюта").performClick()
        compose.onNodeWithText("EUR").performClick()

        assertEquals("EUR", picked)
    }

    @Test
    fun `tapping the rates row asks for exactly one refresh`() {
        var refreshes = 0
        show(SettingsUiState(baseCurrency = "BYN"), onRefreshRates = { refreshes += 1 })

        compose.onNodeWithContentDescription("Обновить курсы").performClick()

        assertEquals(1, refreshes)
    }

    @Test
    fun `with nothing loaded yet the rates row says so`() {
        show(SettingsUiState(baseCurrency = "USD"))

        compose.onNodeWithText("ещё не загружены").assertIsDisplayed()
    }

    @Test
    fun `a cached fallback keeps the old date and names the failure`() {
        show(
            SettingsUiState(
                baseCurrency = "BYN",
                rateDate = rateDate.minusDays(1),
                status = FxStatus.Cached(rateDate.minusDays(1), FxFetch.Failure(FxFailure.OFFLINE, "нет сети")),
            ),
        )

        compose.onNodeWithText("курс на 11.12.2026").assertIsDisplayed()
        compose.onNodeWithText("Не удалось обновить (нет сети) — показаны курсы на 11.12.2026").assertIsDisplayed()
    }

    @Test
    fun `a rejected currency is surfaced as a real error with the endpoint's message`() {
        show(
            SettingsUiState(
                baseCurrency = "BYN",
                status = FxStatus.Failed(FxFetch.Failure(FxFailure.REJECTED, "invalid currency: XXX")),
            ),
        )

        compose.onNodeWithText("Не удалось получить курсы: invalid currency: XXX").assertIsDisplayed()
    }

    @Test
    fun `a request in flight reads as a refresh in progress`() {
        show(SettingsUiState(baseCurrency = "BYN", isRefreshing = true))

        compose.onNodeWithText("обновление…").assertIsDisplayed()
        compose.onNodeWithText("Обновление…").assertIsDisplayed()
    }

    private fun show(
        state: SettingsUiState,
        onBaseCurrencyChange: (String) -> Unit = {},
        onRefreshRates: () -> Unit = {},
    ) {
        compose.setContent {
            LedgerTheme {
                SettingsScreen(
                    state = state,
                    onBaseCurrencyChange = onBaseCurrencyChange,
                    onRefreshRates = onRefreshRates,
                )
            }
        }
    }
}

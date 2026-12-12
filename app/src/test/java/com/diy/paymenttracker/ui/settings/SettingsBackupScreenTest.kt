package com.diy.paymenttracker.ui.settings

import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.diy.paymenttracker.domain.Backup
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.Subscription
import com.diy.paymenttracker.ui.theme.LedgerTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Story 4 on the real Настройки tree: the mockup's two file rows, the picker callbacks, the
 * confirmation that says the current data will be replaced (REQ-39), and the report or error line
 * that follows (REQ-38, REQ-42, REQ-45).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsBackupScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `the export and import rows carry the mockup's words`() {
        show()

        compose.onNodeWithText("Экспорт в JSON").assertIsDisplayed()
        compose.onNodeWithText("все подписки и настройки одним файлом").assertIsDisplayed()
        compose.onNodeWithText("Импорт из JSON").assertIsDisplayed()
        compose.onNodeWithText("заменит текущие данные после подтверждения").assertIsDisplayed()
    }

    @Test
    fun `tapping the export row asks for a destination`() {
        var exports = 0
        show(onExportClick = { exports += 1 })

        compose.onNodeWithContentDescription("Экспорт в JSON").performClick()

        assertEquals(1, exports)
    }

    @Test
    fun `tapping the import row opens the picker`() {
        var imports = 0
        show(onImportClick = { imports += 1 })

        compose.onNodeWithContentDescription("Импорт из JSON").performClick()

        assertEquals(1, imports)
    }

    @Test
    fun `the rows do nothing while a file operation is in flight`() {
        show(backup = BackupUiState(isBusy = true))

        compose.onNodeWithText("Экспорт в JSON").assertHasNoClickAction()
        compose.onNodeWithText("Импорт из JSON").assertHasNoClickAction()
    }

    @Test
    fun `a picked file asks for confirmation and names what the file holds`() {
        show(backup = BackupUiState(pendingImport = PendingImport(sampleBackup())))

        compose.onNodeWithText(
            "Импорт заменит все подписки и настройки: в файле 2 подписки. " +
                "Вернуть прежние данные будет нельзя.",
        ).assertIsDisplayed()
    }

    @Test
    fun `confirming the dialog reports the choice`() {
        var confirms = 0
        show(
            backup = BackupUiState(pendingImport = PendingImport(sampleBackup())),
            onImportConfirm = { confirms += 1 },
        )

        compose.onNodeWithText("Импортировать").performClick()

        assertEquals(1, confirms)
    }

    @Test
    fun `cancelling the dialog reports the choice`() {
        var cancels = 0
        show(
            backup = BackupUiState(pendingImport = PendingImport(sampleBackup())),
            onImportCancel = { cancels += 1 },
        )

        compose.onNodeWithText("Отмена").performClick()

        assertEquals(1, cancels)
    }

    @Test
    fun `a finished import reports how many subscriptions it loaded`() {
        show(backup = BackupUiState(message = "Импортировано 2 подписки"))

        compose.onNodeWithText("Импортировано 2 подписки").assertIsDisplayed()
    }

    @Test
    fun `a rejected file shows the reason instead of a dialog`() {
        show(
            backup = BackupUiState(
                message = "Подписка 1: сумма (amountMinor) должна быть целым числом минорных единиц",
                isError = true,
            ),
        )

        compose.onNodeWithText(
            "Подписка 1: сумма (amountMinor) должна быть целым числом минорных единиц",
        ).assertIsDisplayed()
    }

    private fun show(
        backup: BackupUiState = BackupUiState(),
        onExportClick: () -> Unit = {},
        onImportClick: () -> Unit = {},
        onImportConfirm: () -> Unit = {},
        onImportCancel: () -> Unit = {},
    ) {
        compose.setContent {
            LedgerTheme {
                SettingsScreen(
                    state = SettingsUiState(baseCurrency = "BYN"),
                    onBaseCurrencyChange = {},
                    onRefreshRates = {},
                    backup = backup,
                    onExportClick = onExportClick,
                    onImportClick = onImportClick,
                    onImportConfirm = onImportConfirm,
                    onImportCancel = onImportCancel,
                )
            }
        }
    }

    private fun sampleBackup() = Backup(
        baseCurrency = "BYN",
        subscriptions = listOf(
            Subscription(
                name = "Netflix",
                amountMinor = 1399L,
                currency = "USD",
                intervalUnit = IntervalUnit.MONTH,
                intervalCount = 1,
                firstPaymentDate = LocalDate.of(2026, 10, 15),
            ),
            Subscription(
                name = "Яндекс Плюс",
                amountMinor = 39900L,
                currency = "RUB",
                intervalUnit = IntervalUnit.DAY,
                intervalCount = 30,
                firstPaymentDate = LocalDate.of(2026, 10, 24),
            ),
        ),
    )
}

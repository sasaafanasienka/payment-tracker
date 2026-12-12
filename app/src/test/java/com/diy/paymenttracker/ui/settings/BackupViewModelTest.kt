package com.diy.paymenttracker.ui.settings

import com.diy.paymenttracker.data.settings.InMemorySettingsRepository
import com.diy.paymenttracker.data.transfer.BackupJson
import com.diy.paymenttracker.data.transfer.DefaultBackupRepository
import com.diy.paymenttracker.data.transfer.JsonFileStore
import com.diy.paymenttracker.data.transfer.SubscriptionTransfer
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.Subscription
import java.io.IOException
import java.time.Instant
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The Настройки file flow through the view model (REQ-38…REQ-45): export writes the document,
 * import reads and parses, and only the confirmation replaces anything. The store and the table are
 * fakes, so every failure path is exercised without a device. Robolectric is needed only because the
 * document is encoded and decoded with the platform's `org.json`, as on the device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@OptIn(ExperimentalCoroutinesApi::class)
class BackupViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val exportedAt = Instant.parse("2026-12-12T21:05:03Z")

    private lateinit var transfer: FakeTransfer
    private lateinit var files: FakeFiles
    private lateinit var settings: InMemorySettingsRepository
    private lateinit var viewModel: BackupViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        transfer = FakeTransfer(listOf(netflix(), yandexPlus()))
        files = FakeFiles()
        settings = InMemorySettingsRepository("BYN")
        viewModel = BackupViewModel(
            backup = DefaultBackupRepository(transfer, settings, clock = { exportedAt }),
            files = files,
            today = { LocalDate.of(2026, 12, 12) },
            io = dispatcher,
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `the suggested file name is the documented default`() {
        assertEquals("payment-tracker-backup-2026-12-12.json", viewModel.suggestedFileName())
    }

    @Test
    fun `export writes the whole document and reports how much it holds`() = runTest(dispatcher) {
        viewModel.exportTo("content://downloads/backup.json")
        advanceUntilIdle()

        val (uri, text) = files.written.single()
        assertEquals("content://downloads/backup.json", uri)
        val document = BackupJson.decode(text).getOrThrow()
        assertEquals("BYN", document.baseCurrency)
        assertEquals(listOf("Netflix", "Яндекс Плюс"), document.subscriptions.map { it.name })
        assertEquals("Экспортировано 2 подписки", viewModel.state.value.message)
        assertFalse(viewModel.state.value.isError)
        assertFalse(viewModel.state.value.isBusy)
    }

    @Test
    fun `an unwritable destination is reported and changes no data`() = runTest(dispatcher) {
        files.writeError = IOException("нет доступа к файлу")

        viewModel.exportTo("content://downloads/backup.json")
        advanceUntilIdle()

        assertTrue(viewModel.state.value.isError)
        assertEquals("Не удалось записать файл: нет доступа к файлу", viewModel.state.value.message)
        assertEquals(listOf("Netflix", "Яндекс Плюс"), transfer.rows.map { it.name })
        assertEquals(0, transfer.replaceCalls)
    }

    @Test
    fun `picking a valid file asks for confirmation and writes nothing yet`() = runTest(dispatcher) {
        files.content = exportedDocument()

        viewModel.importFrom("content://downloads/backup.json")
        advanceUntilIdle()

        val pending = viewModel.state.value.pendingImport
        assertNotNull(pending)
        assertEquals(2, pending?.subscriptionCount)
        assertTrue(pending?.question.orEmpty().contains("Импорт заменит все подписки и настройки"))
        assertTrue(pending?.question.orEmpty().contains("2 подписки"))
        // REQ-39: nothing has been replaced before the user says yes.
        assertEquals(0, transfer.replaceCalls)
        assertEquals(listOf("Netflix", "Яндекс Плюс"), transfer.rows.map { it.name })
        assertNull(viewModel.state.value.message)
    }

    @Test
    fun `cancelling the confirmation leaves everything unchanged`() = runTest(dispatcher) {
        files.content = exportedDocument()
        viewModel.importFrom("content://downloads/backup.json")
        advanceUntilIdle()

        viewModel.cancelImport()
        advanceUntilIdle()

        assertNull(viewModel.state.value.pendingImport)
        assertEquals(0, transfer.replaceCalls)
        assertEquals(listOf("Netflix", "Яндекс Плюс"), transfer.rows.map { it.name })
        assertEquals("Импорт отменён", viewModel.state.value.message)
        assertFalse(viewModel.state.value.isError)
    }

    @Test
    fun `confirming replaces every row and the base currency, and reports the count`() =
        runTest(dispatcher) {
            files.content = BackupJson.encode(
                baseCurrency = "EUR",
                subscriptions = listOf(yandexPlus()),
                exportedAt = exportedAt,
            )
            viewModel.importFrom("content://downloads/backup.json")
            advanceUntilIdle()

            viewModel.confirmImport()
            advanceUntilIdle()

            assertEquals(1, transfer.replaceCalls)
            assertEquals(listOf("Яндекс Плюс"), transfer.rows.map { it.name })
            assertEquals(IntervalUnit.DAY, transfer.rows.single().intervalUnit)
            assertEquals(30, transfer.rows.single().intervalCount)
            assertEquals("EUR", settings.baseCurrency.value)
            assertEquals("Импортировано 1 подписка", viewModel.state.value.message)
            assertFalse(viewModel.state.value.isError)
            assertNull(viewModel.state.value.pendingImport)
        }

    @Test
    fun `a five subscription import reads in the many form`() = runTest(dispatcher) {
        files.content = BackupJson.encode(
            baseCurrency = "BYN",
            subscriptions = List(5) { netflix().copy(name = "Сервис $it") },
            exportedAt = exportedAt,
        )
        viewModel.importFrom("content://downloads/backup.json")
        advanceUntilIdle()

        viewModel.confirmImport()
        advanceUntilIdle()

        assertEquals("Импортировано 5 подписок", viewModel.state.value.message)
    }

    @Test
    fun `a malformed file never reaches the confirmation`() = runTest(dispatcher) {
        files.content = """{"schemaVersion":1,"subscriptions":"""

        viewModel.importFrom("content://downloads/backup.json")
        advanceUntilIdle()

        assertNull(viewModel.state.value.pendingImport)
        assertTrue(viewModel.state.value.isError)
        assertTrue(viewModel.state.value.message.orEmpty().contains("не удалось прочитать JSON"))
        assertEquals(0, transfer.replaceCalls)
    }

    @Test
    fun `an unknown interval unit is rejected with a human message`() = runTest(dispatcher) {
        files.content = """{"schemaVersion":1,"settings":{"baseCurrency":"BYN"},"subscriptions":[""" +
            """{"name":"X","amountMinor":100,"currency":"USD",""" +
            """"interval":{"unit":"MONTHLY","count":1},"firstPaymentDate":"2026-10-15"}]}"""

        viewModel.importFrom("content://downloads/backup.json")
        advanceUntilIdle()

        assertNull(viewModel.state.value.pendingImport)
        assertTrue(viewModel.state.value.message.orEmpty().contains("неизвестная единица интервала"))
        assertEquals(0, transfer.replaceCalls)
    }

    @Test
    fun `a file that cannot be read is reported`() = runTest(dispatcher) {
        files.readError = IOException("нет доступа к файлу")

        viewModel.importFrom("content://downloads/backup.json")
        advanceUntilIdle()

        assertTrue(viewModel.state.value.isError)
        assertEquals("Не удалось прочитать файл: нет доступа к файлу", viewModel.state.value.message)
        assertNull(viewModel.state.value.pendingImport)
    }

    @Test
    fun `a refused write during import keeps the old rows and reports the failure`() = runTest(dispatcher) {
        files.content = exportedDocument()
        transfer.replaceError = IOException("disk I/O error")
        viewModel.importFrom("content://downloads/backup.json")
        advanceUntilIdle()

        viewModel.confirmImport()
        advanceUntilIdle()

        assertEquals(1, transfer.replaceCalls)
        assertEquals(listOf("Netflix", "Яндекс Плюс"), transfer.rows.map { it.name })
        assertEquals("BYN", settings.baseCurrency.value)
        assertTrue(viewModel.state.value.isError)
        assertEquals(
            "Не удалось заменить данные: disk I/O error",
            viewModel.state.value.message,
        )
    }

    private fun exportedDocument(): String = BackupJson.encode(
        baseCurrency = "EUR",
        subscriptions = listOf(netflix(), yandexPlus()),
        exportedAt = exportedAt,
    )

    private fun netflix() = Subscription(
        name = "Netflix",
        amountMinor = 1399L,
        currency = "USD",
        intervalUnit = IntervalUnit.MONTH,
        intervalCount = 1,
        firstPaymentDate = LocalDate.of(2026, 10, 15),
    )

    private fun yandexPlus() = Subscription(
        name = "Яндекс Плюс",
        amountMinor = 39900L,
        currency = "RUB",
        intervalUnit = IntervalUnit.DAY,
        intervalCount = 30,
        firstPaymentDate = LocalDate.of(2026, 10, 24),
    )

    private class FakeFiles(
        var content: String = "",
        var readError: Exception? = null,
        var writeError: Exception? = null,
    ) : JsonFileStore {

        val written = mutableListOf<Pair<String, String>>()

        override fun read(uri: String): Result<String> =
            readError?.let { Result.failure(it) } ?: Result.success(content)

        override fun write(uri: String, text: String): Result<Unit> {
            writeError?.let { return Result.failure(it) }
            written += uri to text
            return Result.success(Unit)
        }
    }

    private class FakeTransfer(
        var rows: List<Subscription> = emptyList(),
        var replaceError: Exception? = null,
    ) : SubscriptionTransfer {

        var replaceCalls = 0

        override suspend fun readAll(): List<Subscription> = rows

        override suspend fun replaceAll(subscriptions: List<Subscription>): Result<Unit> {
            replaceCalls += 1
            replaceError?.let { return Result.failure(it) }
            rows = subscriptions
            return Result.success(Unit)
        }
    }
}

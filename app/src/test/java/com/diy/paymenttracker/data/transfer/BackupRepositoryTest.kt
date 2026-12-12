package com.diy.paymenttracker.data.transfer

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.diy.paymenttracker.data.AppDatabase
import com.diy.paymenttracker.data.SubscriptionEntity
import com.diy.paymenttracker.data.settings.InMemorySettingsRepository
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.PaymentSchedule
import com.diy.paymenttracker.domain.Subscription
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Export and import against real Room databases (REQ-41, REQ-42, REQ-44): the round trip into a
 * fresh install, the replacement of everything that was there, a rejected file that changes nothing,
 * and a write that fails after the delete and rolls back. Robolectric supplies the Android SQLite
 * stack, so the rollback is the database's own, not a mock's.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupRepositoryTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var database: AppDatabase
    private lateinit var settings: InMemorySettingsRepository
    private lateinit var transfer: RoomSubscriptionTransfer
    private lateinit var repository: DefaultBackupRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        settings = InMemorySettingsRepository("USD")
        transfer = RoomSubscriptionTransfer(database, database.subscriptionTransferDao())
        repository = DefaultBackupRepository(
            transfer = transfer,
            settings = settings,
            clock = { exportedAt },
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `export then import into a fresh install restores every field, the currency and the due dates`() =
        runBlocking {
            val original = listOf(netflix(), adobe(), yandexPlus(), yen())
            transfer.replaceAll(original).getOrThrow()
            settings.setBaseCurrency("BYN")

            val exported = repository.export().getOrThrow()
            assertEquals(original.size, exported.subscriptionCount)
            assertEquals("BYN", exported.baseCurrency)

            // A second in-memory database stands in for "the app's data was cleared".
            val fresh = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
            try {
                val freshSettings = InMemorySettingsRepository("USD")
                val freshRepository = DefaultBackupRepository(
                    transfer = RoomSubscriptionTransfer(fresh, fresh.subscriptionTransferDao()),
                    settings = freshSettings,
                )

                val parsed = freshRepository.parse(exported.json).getOrThrow()
                assertEquals("BYN", parsed.baseCurrency)
                assertEquals(4, freshRepository.replace(parsed).getOrThrow())

                val restored = RoomSubscriptionTransfer(fresh, fresh.subscriptionTransferDao())
                    .readAll()
                    .sortedBy { it.firstPaymentDate }
                assertEquals(original.sortedBy { it.firstPaymentDate }, withoutIds(restored))
                // REQ-25/REQ-35: the base currency came back with the rows.
                assertEquals("BYN", freshSettings.baseCurrency.value)

                val asOf = LocalDate.of(2026, 12, 12)
                restored.forEach { after ->
                    val before = original.single { it.name == after.name }
                    assertEquals(
                        PaymentSchedule.nextDueOnOrAfter(before, asOf),
                        PaymentSchedule.nextDueOnOrAfter(after, asOf),
                    )
                }
                val yandex = restored.single { it.name == "Яндекс Плюс" }
                assertEquals(IntervalUnit.DAY, yandex.intervalUnit)
                assertEquals(30, yandex.intervalCount)
            } finally {
                fresh.close()
            }
        }

    @Test
    fun `an import replaces every previous row and the base currency`() = runBlocking {
        transfer.replaceAll(listOf(netflix(), adobe())).getOrThrow()
        settings.setBaseCurrency("USD")

        // A file with one subscription and a different base currency: everything else must go.
        val single = repository.export().getOrThrow().let { exported ->
            BackupJson.decode(exported.json).getOrThrow()
                .copy(subscriptions = listOf(yandexPlus()), baseCurrency = "BYN")
        }

        val count = repository.replace(single).getOrThrow()

        val rows = transfer.readAll()
        assertEquals(1, count)
        assertEquals(listOf("Яндекс Плюс"), rows.map { it.name })
        assertEquals("RUB", rows.single().currency)
        assertEquals("BYN", settings.baseCurrency.value)
    }

    @Test
    fun `a file that does not parse leaves the rows and the currency untouched`() = runBlocking {
        transfer.replaceAll(listOf(netflix(), adobe())).getOrThrow()
        settings.setBaseCurrency("USD")

        val malformed = repository.parse("""{"schemaVersion":1,"subscriptions":""")
        val unknownUnit = repository.parse(
            """{"schemaVersion":1,"settings":{"baseCurrency":"BYN"},"subscriptions":[""" +
                """{"name":"X","amountMinor":100,"currency":"USD",""" +
                """"interval":{"unit":"MONTHLY","count":1},"firstPaymentDate":"2026-10-15"}]}""",
        )

        assertTrue(malformed.isFailure)
        assertTrue(unknownUnit.isFailure)
        assertEquals(listOf("Adobe Creative Cloud", "Netflix"), transfer.readAll().map { it.name }.sorted())
        assertEquals("USD", settings.baseCurrency.value)
    }

    @Test
    fun `a write that fails after the delete rolls back and keeps the previous rows`() = runBlocking {
        transfer.replaceAll(listOf(netflix(), adobe())).getOrThrow()
        settings.setBaseCurrency("USD")
        val failing = DefaultBackupRepository(
            transfer = RoomSubscriptionTransfer(database, FailingInsertDao(database.subscriptionTransferDao())),
            settings = settings,
        )
        val incoming = com.diy.paymenttracker.domain.Backup(
            baseCurrency = "BYN",
            subscriptions = listOf(yandexPlus()),
        )

        val result = failing.replace(incoming)

        assertTrue(result.isFailure)
        // The delete ran inside the same transaction, so its rollback restored both rows.
        assertEquals(listOf("Adobe Creative Cloud", "Netflix"), transfer.readAll().map { it.name }.sorted())
        // The base currency is written only after the rows commit, so it too is untouched.
        assertEquals("USD", settings.baseCurrency.value)
    }

    @Test
    fun `an empty install exports an empty list and imports back to empty`() = runBlocking {
        val exported = repository.export().getOrThrow()
        assertEquals(0, exported.subscriptionCount)

        assertEquals(0, repository.replace(repository.parse(exported.json).getOrThrow()).getOrThrow())
        assertTrue(transfer.readAll().isEmpty())
    }

    @Test
    fun `the exported document is the documented JSON text`() = runBlocking {
        transfer.replaceAll(listOf(yandexPlus())).getOrThrow()
        settings.setBaseCurrency("BYN")

        val json = repository.export().getOrThrow().json

        assertTrue(json.contains("\"schemaVersion\": 1"))
        assertTrue(json.contains("\"baseCurrency\": \"BYN\""))
        assertTrue(json.contains("\"amountMinor\": 39900"))
        assertTrue(json.contains("\"unit\": \"DAY\""))
        assertTrue(json.contains("\"count\": 30"))
        assertTrue(json.contains("\"firstPaymentDate\": \"2026-10-24\""))
        // The writer's clock, truncated to the second, as the documented ISO instant.
        assertTrue(json.contains("\"exportedAt\": \"2026-12-12T21:05:03Z\""))
    }

    @Test
    fun `a duplicate primary key inside the batch rolls the whole transaction back`() = runBlocking {
        transfer.replaceAll(listOf(netflix(), adobe())).getOrThrow()
        val dao = database.subscriptionTransferDao()
        val repeated = SubscriptionEntity(
            id = 7L,
            name = "Первый",
            amountMinor = 100L,
            currency = "USD",
            intervalUnit = "MONTH",
            intervalCount = 1,
            firstPaymentDate = "2026-10-15",
        )

        // The delete runs, then the second row of the batch violates the primary key.
        val failed = runCatching {
            database.withTransaction {
                dao.deleteAll()
                dao.insertAll(listOf(repeated, repeated.copy(name = "Второй")))
            }
        }.isFailure

        assertTrue(failed)
        // SQLite's own rollback restored the two rows the delete had removed.
        assertEquals(listOf("Adobe Creative Cloud", "Netflix"), transfer.readAll().map { it.name }.sorted())
    }

    private fun withoutIds(rows: List<Subscription>): List<Subscription> = rows.map { it.copy(id = 0L) }

    private class FailingInsertDao(
        private val delegate: SubscriptionTransferDao,
    ) : SubscriptionTransferDao {

        override suspend fun getAll(): List<SubscriptionEntity> = delegate.getAll()

        override suspend fun deleteAll() {
            delegate.deleteAll()
        }

        override suspend fun insertAll(rows: List<SubscriptionEntity>) {
            throw SQLiteException("disk I/O error")
        }
    }

    private fun netflix() = Subscription(
        name = "Netflix",
        amountMinor = 1399L,
        currency = "USD",
        intervalUnit = IntervalUnit.MONTH,
        intervalCount = 1,
        firstPaymentDate = LocalDate.of(2026, 10, 15),
    )

    private fun adobe() = Subscription(
        name = "Adobe Creative Cloud",
        amountMinor = 33900L,
        currency = "USD",
        intervalUnit = IntervalUnit.YEAR,
        intervalCount = 1,
        firstPaymentDate = LocalDate.of(2026, 10, 20),
    )

    private fun yandexPlus() = Subscription(
        name = "Яндекс Плюс",
        amountMinor = 39900L,
        currency = "RUB",
        intervalUnit = IntervalUnit.DAY,
        intervalCount = 30,
        firstPaymentDate = LocalDate.of(2026, 10, 24),
    )

    private fun yen() = Subscription(
        name = "Приложение",
        amountMinor = 1200L,
        currency = "JPY",
        intervalUnit = IntervalUnit.MONTH,
        intervalCount = 1,
        firstPaymentDate = LocalDate.of(2026, 11, 1),
    )

    private companion object {
        val exportedAt: Instant = Instant.parse("2026-12-12T21:05:03Z")
    }
}

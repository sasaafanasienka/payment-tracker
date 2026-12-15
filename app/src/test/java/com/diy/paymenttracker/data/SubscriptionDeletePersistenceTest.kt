package com.diy.paymenttracker.data

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.diy.paymenttracker.data.settings.InMemorySettingsRepository
import com.diy.paymenttracker.data.transfer.DefaultBackupRepository
import com.diy.paymenttracker.data.transfer.RoomSubscriptionTransfer
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.MonthCalendar
import com.diy.paymenttracker.domain.Subscription
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * REQ-04, REQ-06, REQ-07, REQ-08, REQ-10, REQ-11 and REQ-12 at the real Room layer. Robolectric
 * supplies the Android SQLite stack, so the delete runs through the repository against real rows:
 * one row goes, the others keep every column byte for byte, the calendar and the month totals
 * recompute from what is left, the deletion survives reopening the database, and the exported JSON
 * omits it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SubscriptionDeletePersistenceTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @After
    fun cleanUp() {
        context.deleteDatabase(RESTART_DB)
        context.deleteDatabase(SCHEMA_DB)
    }

    @Test
    fun `deleting one of three removes only that row and leaves the others byte-identical`() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = RoomSubscriptionRepository(database.subscriptionDao())
            val netflixId = repository.add(netflix()).getOrThrow()
            val adobeId = repository.add(adobe()).getOrThrow()
            val yandexId = repository.add(yandexPlus()).getOrThrow()
            val before = rawRows(database)
            assertEquals(3, database.subscriptionDao().count())

            assertTrue(repository.delete(adobeId).isSuccess)

            // REQ-06: exactly one row fewer, no insert and no second delete.
            assertEquals(2, database.subscriptionDao().count())
            assertEquals(2, repository.observeSubscriptions().first().size)

            val after = rawRows(database)
            // REQ-04: the deleted id is gone and every column of the survivors is unchanged.
            assertEquals(before.keys - adobeId, after.keys)
            assertFalse(after.containsKey(adobeId))
            listOf(netflixId, yandexId).forEach { id ->
                assertEquals("row $id changed", before[id], after[id])
            }
            assertEquals(listOf("Netflix", "Яндекс Плюс"), repository.observeSubscriptions().first().map { it.name })
            assertNull(repository.find(adobeId))
        } finally {
            database.close()
        }
    }

    @Test
    fun `the calendar loses the deleted subscription's days`() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = RoomSubscriptionRepository(database.subscriptionDao())
            val netflixId = repository.add(netflix()).getOrThrow()
            repository.add(adobe()).getOrThrow()

            val before = MonthCalendar.build(repository.observeSubscriptions().first(), YearMonth.of(2026, 10))
            assertTrue(before.daysWithPayments.any { it.date == LocalDate.of(2026, 10, 15) })

            assertTrue(repository.delete(netflixId).isSuccess)

            // REQ-07: October 15 carried Netflix's marker and now carries nothing; Adobe's day stays.
            val after = MonthCalendar.build(repository.observeSubscriptions().first(), YearMonth.of(2026, 10))
            assertEquals(listOf(LocalDate.of(2026, 10, 20)), after.daysWithPayments.map { it.date })
            assertTrue(
                MonthCalendar.build(repository.observeSubscriptions().first(), YearMonth.of(2026, 11))
                    .daysWithPayments.isEmpty(),
            )
        } finally {
            database.close()
        }
    }

    @Test
    fun `the month total drops the deleted subscription's amount`() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = RoomSubscriptionRepository(database.subscriptionDao())
            val netflixId = repository.add(netflix()).getOrThrow()
            repository.add(adobe()).getOrThrow()

            val before = MonthCalendar.build(repository.observeSubscriptions().first(), YearMonth.of(2026, 10))
            assertEquals(listOf("USD"), before.totals.map { it.currency })
            // 13,99 (Netflix, monthly) + 339,00 (Adobe, yearly) = 352,99 USD.
            assertEquals(35299L, before.totals.single().amountMinor)
            assertEquals("352,99 USD", before.totals.single().formatted)

            assertTrue(repository.delete(netflixId).isSuccess)

            // REQ-08: the month now holds Adobe's amount and nothing else.
            val after = MonthCalendar.build(repository.observeSubscriptions().first(), YearMonth.of(2026, 10))
            assertEquals(33900L, after.totals.single().amountMinor)
            assertEquals("339,00 USD", after.totals.single().formatted)
            assertEquals(1, after.paymentCount)
        } finally {
            database.close()
        }
    }

    @Test
    fun `deleting an annual and a foreign-currency subscription drops each from the month totals`() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = RoomSubscriptionRepository(database.subscriptionDao())
            repository.add(netflix()).getOrThrow()
            val adobeId = repository.add(adobe()).getOrThrow()
            val yandexId = repository.add(yandexPlus()).getOrThrow()

            val before = MonthCalendar.build(repository.observeSubscriptions().first(), YearMonth.of(2026, 10))
            assertEquals(
                mapOf("USD" to 35299L, "RUB" to 39900L),
                before.totals.associate { it.currency to it.amountMinor },
            )
            assertEquals(3, before.paymentCount)
            // Pin the annual share before the delete, so the empty list after is not vacuous.
            assertEquals(listOf("USD"), before.annualTotals.map { it.currency })
            assertEquals(33900L, before.annualTotals.single().amountMinor)

            // The annual USD row leaves: only its yearly amount disappears from the totals.
            assertTrue(repository.delete(adobeId).isSuccess)
            val withoutAnnual = MonthCalendar.build(repository.observeSubscriptions().first(), YearMonth.of(2026, 10))
            assertEquals(
                mapOf("USD" to 1399L, "RUB" to 39900L),
                withoutAnnual.totals.associate { it.currency to it.amountMinor },
            )
            assertTrue(withoutAnnual.annualTotals.isEmpty())
            assertEquals(2, withoutAnnual.paymentCount)

            // The RUB row leaves: its foreign-currency total disappears with it.
            assertTrue(repository.delete(yandexId).isSuccess)
            val withoutForeign = MonthCalendar.build(repository.observeSubscriptions().first(), YearMonth.of(2026, 10))
            assertEquals(
                mapOf("USD" to 1399L),
                withoutForeign.totals.associate { it.currency to it.amountMinor },
            )
            assertEquals(1, withoutForeign.paymentCount)
        } finally {
            database.close()
        }
    }

    @Test
    fun `deleting a row that is already gone fails and removes nothing`() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = RoomSubscriptionRepository(database.subscriptionDao())
            repository.add(netflix()).getOrThrow()
            repository.add(adobe()).getOrThrow()
            val before = rawRows(database)

            val result = repository.delete(999L)

            // REQ-10: a vanished row is a visible failure, never a silent "deleted".
            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is SubscriptionGoneException)
            assertEquals(2, database.subscriptionDao().count())
            assertEquals(before, rawRows(database))
        } finally {
            database.close()
        }
    }

    @Test
    fun `a refused delete comes back as a failure and leaves the table as it was`() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val reader = database.subscriptionDao()
            val id = RoomSubscriptionRepository(reader).add(netflix()).getOrThrow()
            val before = rawRows(database)
            val refusingDao = object : SubscriptionDao by reader {
                override suspend fun delete(id: Long): Int = throw SQLiteException("disk I/O error")
            }

            val result = RoomSubscriptionRepository(refusingDao).delete(id)

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is SQLiteException)
            assertEquals(1399L, RoomSubscriptionRepository(reader).find(id)!!.amountMinor)
            assertEquals(before, rawRows(database))
        } finally {
            database.close()
        }
    }

    @Test
    fun `the deletion survives closing and reopening the database`() = runBlocking {
        context.deleteDatabase(RESTART_DB)

        val first = AppDatabase.build(context, RESTART_DB)
        val deletedId = RoomSubscriptionRepository(first.subscriptionDao()).run {
            add(netflix()).getOrThrow()
            val adobeId = add(adobe()).getOrThrow()
            add(yandexPlus()).getOrThrow()
            assertTrue(delete(adobeId).isSuccess)
            adobeId
        }
        // Closing the database stands in for the process being killed: nothing is cached (REQ-11).
        first.close()

        val second = AppDatabase.build(context, RESTART_DB)
        try {
            val repository = RoomSubscriptionRepository(second.subscriptionDao())
            val rows = repository.observeSubscriptions().first()
            assertEquals(listOf("Netflix", "Яндекс Плюс"), rows.map { it.name })
            assertTrue(rows.none { it.id == deletedId })
            assertNull(second.subscriptionDao().find(deletedId))
            assertEquals(2, second.subscriptionDao().count())
        } finally {
            second.close()
        }
    }

    @Test
    fun `an export after the deletion holds the remaining subscriptions only`() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = RoomSubscriptionRepository(database.subscriptionDao())
            repository.add(netflix()).getOrThrow()
            val adobeId = repository.add(adobe()).getOrThrow()
            repository.add(yandexPlus()).getOrThrow()
            val backup = DefaultBackupRepository(
                transfer = RoomSubscriptionTransfer(database, database.subscriptionTransferDao()),
                settings = InMemorySettingsRepository("USD"),
                clock = { EXPORTED_AT },
            )

            assertTrue(repository.delete(adobeId).isSuccess)
            val exported = backup.export().getOrThrow()

            // REQ-12: two subscriptions in the file, and the deleted one is nowhere in it.
            assertEquals(2, exported.subscriptionCount)
            assertFalse(exported.json.contains("Adobe Creative Cloud"))
            assertTrue(exported.json.contains("Netflix"))
            assertTrue(exported.json.contains("Яндекс Плюс"))
            val parsed = backup.parse(exported.json).getOrThrow()
            assertEquals(
                listOf("Netflix", "Яндекс Плюс"),
                parsed.subscriptions.map { it.name }.sorted(),
            )
        } finally {
            database.close()
        }
    }

    @Test
    fun `the database stays at schema version 1 and reopens file-backed without a migration`() = runBlocking {
        context.deleteDatabase(SCHEMA_DB)
        val first = AppDatabase.build(context, SCHEMA_DB)
        val seededId = try {
            // A real file opened with the production builder and no migration callback: Room
            // creates and validates the version-1 schema on its own.
            val sqlite = first.openHelper.writableDatabase
            assertEquals("AppDatabase must still be version 1", 1, sqlite.version)

            val identity = sqlite
                .query("SELECT identity_hash FROM room_master_table WHERE id = 42")
                .use { cursor ->
                    assertTrue("room_master_table must hold the schema identity", cursor.moveToFirst())
                    cursor.getString(0)
                }
            val schema = schemaFile().readText()
            assertTrue(
                "the exported schema must declare version 1",
                Regex(""""version"\s*:\s*1\b""").containsMatchIn(schema),
            )
            assertTrue(
                "the opened database must match app/schemas/…/1.json",
                schema.contains(identity),
            )

            val repository = RoomSubscriptionRepository(first.subscriptionDao())
            val id = repository.add(netflix()).getOrThrow()
            assertEquals(1, repository.observeSubscriptions().first().size)
            id
        } finally {
            first.close()
        }

        // Reopen the same file with the same production builder: no migration is registered, so a
        // version bump or a schema drift would fail here, and the seeded row must survive.
        val second = AppDatabase.build(context, SCHEMA_DB)
        try {
            val sqlite = second.openHelper.writableDatabase
            assertEquals("the reopened database must stay at version 1", 1, sqlite.version)
            val rows = RoomSubscriptionRepository(second.subscriptionDao()).observeSubscriptions().first()
            assertEquals(1, rows.size)
            // The whole record must survive: currency, interval unit/count and date cannot drift.
            assertEquals(netflix().copy(id = seededId), rows.single())
        } finally {
            second.close()
        }
    }

    private fun schemaFile(): File {
        val candidates = listOf(
            File("schemas/com.diy.paymenttracker.data.AppDatabase/1.json"),
            File("app/schemas/com.diy.paymenttracker.data.AppDatabase/1.json"),
        )
        val found = candidates.firstOrNull { it.isFile }
        assertTrue(
            "expected the exported Room schema at ${candidates.joinToString(" or ")}",
            found != null,
        )
        return requireNotNull(found)
    }

    /** Every column of every row, as SQLite returns it — the "byte-identical" comparison. */
    private fun rawRows(database: AppDatabase): Map<Long, List<String>> {
        val cursor = database.openHelper.readableDatabase.query("SELECT * FROM subscriptions ORDER BY id")
        cursor.use {
            val rows = linkedMapOf<Long, List<String>>()
            while (it.moveToNext()) {
                val id = it.getLong(it.getColumnIndexOrThrow("id"))
                rows[id] = (0 until it.columnCount).map { column -> it.getString(column).orEmpty() }
            }
            return rows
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

    private companion object {
        const val RESTART_DB = "delete-restart-test.db"
        const val SCHEMA_DB = "schema-version-test.db"
        val EXPORTED_AT: Instant = Instant.parse("2026-12-14T10:00:00Z")
    }
}

package com.diy.paymenttracker.data

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.MonthCalendar
import com.diy.paymenttracker.domain.Subscription
import com.diy.paymenttracker.ui.form.SubscriptionDraft
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * REQ-03, REQ-04, REQ-05, REQ-06 and REQ-12 at the real Room layer. Robolectric supplies the
 * Android SQLite stack, so the whole edit path runs on the JVM: the update goes through the
 * repository, the schema stays version 1, and the stored columns keep the money and interval
 * shapes INV-1…INV-3 demand.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SubscriptionEditPersistenceTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @After
    fun cleanUp() {
        context.deleteDatabase(RESTART_DB)
    }

    @Test
    fun `an edit rewrites one row and leaves the count and every other row untouched`() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = RoomSubscriptionRepository(database.subscriptionDao())
            val netflixId = repository.add(netflix()).getOrThrow()
            repository.add(adobe()).getOrThrow()
            repository.add(yandexPlus()).getOrThrow()
            val before = rawRows(database)
            val countBefore = database.subscriptionDao().count()

            val edited = repository.find(netflixId)!!.let {
                it.copy(
                    name = "Netflix Premium",
                    amountMinor = 1499L,
                    intervalUnit = IntervalUnit.DAY,
                    intervalCount = 30,
                )
            }
            assertTrue(repository.update(edited).isSuccess)

            // REQ-03: still three subscriptions; the update never inserted or deleted one.
            assertEquals(countBefore, database.subscriptionDao().count())
            assertEquals(3, repository.observeSubscriptions().first().size)

            val after = rawRows(database)
            assertEquals(before.keys, after.keys)
            // REQ-04: every column of the other two rows is byte-identical.
            before.keys.filter { it != netflixId }.forEach { id ->
                assertEquals("row $id changed", before[id], after[id])
            }
            assertNotEquals(before[netflixId], after[netflixId])

            val stored = repository.find(netflixId)!!
            assertEquals(netflixId, stored.id)
            assertEquals("Netflix Premium", stored.name)
            assertEquals(1499L, stored.amountMinor)
            assertEquals(IntervalUnit.DAY, stored.intervalUnit)
            assertEquals(30, stored.intervalCount)
        } finally {
            database.close()
        }
    }

    @Test
    fun `12,34 typed into the edit form is stored as 1234 minor units with the currency code`() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = RoomSubscriptionRepository(database.subscriptionDao())
            val id = repository.add(netflix()).getOrThrow()

            // REQ-06: the same draft path the form uses, starting from the stored row.
            val draft = SubscriptionDraft.from(repository.find(id)!!).copy(amountText = "12,34")
            val edited = requireNotNull(draft.toSubscription())
            assertTrue(repository.update(edited).isSuccess)

            val entity = database.subscriptionDao().find(id)!!
            assertEquals(1234L, entity.amountMinor)
            assertEquals("USD", entity.currency)
            // The stored column is an INTEGER of minor units, never the typed decimal (INV-1).
            assertEquals("INTEGER", columnTypes(database).getValue("amount_minor"))
        } finally {
            database.close()
        }
    }

    @Test
    fun `an edited interval moves the calendar markers to the new schedule`() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = RoomSubscriptionRepository(database.subscriptionDao())
            val id = repository.add(netflix()).getOrThrow()

            val before = repository.observeSubscriptions().first()
            assertEquals(
                listOf(LocalDate.of(2026, 11, 15)),
                MonthCalendar.build(before, YearMonth.of(2026, 11)).daysWithPayments.map { it.date },
            )

            // REQ-05: month -> every 30 days. November's occurrence slides from the 15th to the 14th.
            val edited = repository.find(id)!!.copy(
                intervalUnit = IntervalUnit.DAY,
                intervalCount = 30,
            )
            assertTrue(repository.update(edited).isSuccess)

            val after = repository.observeSubscriptions().first()
            assertEquals(
                listOf(LocalDate.of(2026, 11, 14)),
                MonthCalendar.build(after, YearMonth.of(2026, 11)).daysWithPayments.map { it.date },
            )
            // October still holds one occurrence: the anchor day itself.
            assertEquals(
                listOf(LocalDate.of(2026, 10, 15)),
                MonthCalendar.build(after, YearMonth.of(2026, 10)).daysWithPayments.map { it.date },
            )
        } finally {
            database.close()
        }
    }

    @Test
    fun `an edited first payment date recomputes the markers from the new day`() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = RoomSubscriptionRepository(database.subscriptionDao())
            val id = repository.add(netflix()).getOrThrow()

            assertTrue(repository.update(repository.find(id)!!.copy(firstPaymentDate = LocalDate.of(2026, 10, 20))).isSuccess)

            val after = repository.observeSubscriptions().first()
            // The approved decision: the schedule is rebuilt from the saved date, past months too.
            assertEquals(
                listOf(LocalDate.of(2026, 10, 20)),
                MonthCalendar.build(after, YearMonth.of(2026, 10)).daysWithPayments.map { it.date },
            )
            assertEquals(
                listOf(LocalDate.of(2026, 11, 20)),
                MonthCalendar.build(after, YearMonth.of(2026, 11)).daysWithPayments.map { it.date },
            )
        } finally {
            database.close()
        }
    }

    @Test
    fun `the edited values survive closing and reopening the database`() = runBlocking {
        context.deleteDatabase(RESTART_DB)

        val first = AppDatabase.build(context, RESTART_DB)
        val id = RoomSubscriptionRepository(first.subscriptionDao()).run {
            val added = add(netflix()).getOrThrow()
            assertTrue(
                update(find(added)!!.copy(name = "Netflix Premium", amountMinor = 1499L, intervalCount = 2))
                    .isSuccess,
            )
            added
        }
        // Closing the database stands in for the process being killed: nothing is cached (REQ-12).
        first.close()

        val second = AppDatabase.build(context, RESTART_DB)
        try {
            val rows = RoomSubscriptionRepository(second.subscriptionDao()).observeSubscriptions().first()
            val stored = rows.single()
            assertEquals(id, stored.id)
            assertEquals("Netflix Premium", stored.name)
            assertEquals(1499L, stored.amountMinor)
            assertEquals("USD", stored.currency)
            assertEquals(IntervalUnit.MONTH, stored.intervalUnit)
            assertEquals(2, stored.intervalCount)
            assertEquals(LocalDate.of(2026, 10, 15), stored.firstPaymentDate)
            assertEquals("14,99 USD", stored.formattedAmount)
            assertEquals("каждые 2 месяца", stored.intervalPhrase)
        } finally {
            second.close()
        }
    }

    @Test
    fun `the flow emits the edited row so the list and the calendar follow the change`() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = RoomSubscriptionRepository(database.subscriptionDao())
            val id = repository.add(netflix()).getOrThrow()
            assertEquals(1399L, repository.observeSubscriptions().first().single().amountMinor)

            assertTrue(repository.update(repository.find(id)!!.copy(amountMinor = 1499L)).isSuccess)

            assertEquals(1499L, repository.observeSubscriptions().first().single().amountMinor)
        } finally {
            database.close()
        }
    }

    @Test
    fun `updating a row that is gone fails and inserts nothing`() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = RoomSubscriptionRepository(database.subscriptionDao())
            repository.add(netflix()).getOrThrow()

            val result = repository.update(netflix().copy(id = 999L, name = "Ghost"))

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is SubscriptionGoneException)
            assertEquals(1, database.subscriptionDao().count())
            assertEquals("Netflix", repository.observeSubscriptions().first().single().name)
        } finally {
            database.close()
        }
    }

    @Test
    fun `a refused update comes back as a failure and leaves the stored row as it was`() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val reader = database.subscriptionDao()
            val id = RoomSubscriptionRepository(reader).add(netflix()).getOrThrow()
            val before = rawRows(database)
            val refusingDao = object : SubscriptionDao by reader {
                override suspend fun update(subscription: SubscriptionEntity): Int =
                    throw SQLiteException("disk I/O error")
            }

            val result = RoomSubscriptionRepository(refusingDao).update(
                netflix().copy(id = id, amountMinor = 1499L),
            )

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is SQLiteException)
            assertEquals(1399L, RoomSubscriptionRepository(reader).find(id)!!.amountMinor)
            assertEquals(before, rawRows(database))
        } finally {
            database.close()
        }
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

    /** Column name to declared type, so a test can prove minor units are still an INTEGER. */
    private fun columnTypes(database: AppDatabase): Map<String, String> {
        val cursor = database.openHelper.writableDatabase.query("PRAGMA table_info(subscriptions)")
        cursor.use {
            val types = linkedMapOf<String, String>()
            while (it.moveToNext()) {
                types[it.getString(it.getColumnIndexOrThrow("name"))] =
                    it.getString(it.getColumnIndexOrThrow("type")).orEmpty().uppercase()
            }
            return types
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
        const val RESTART_DB = "edit-restart-test.db"
    }
}

package com.diy.paymenttracker.data

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.Subscription
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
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
 * REQ-04, REQ-09 and INV-1/INV-2/INV-3 at the real Room layer. Robolectric supplies the
 * Android SQLite stack, so this runs on the JVM without an emulator.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SubscriptionPersistenceTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @After
    fun cleanUp() {
        context.deleteDatabase(RESTART_DB)
    }

    @Test
    fun `stored row keeps minor units the currency code and the interval parts`() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = RoomSubscriptionRepository(database.subscriptionDao())
            val id = repository.add(netflix()).getOrThrow()
            assertNotEquals(0L, id)

            val stored = repository.observeSubscriptions().first().single()
            // REQ-04: 13.99 USD is stored as 1399 and "USD", never as a decimal.
            assertEquals(1399L, stored.amountMinor)
            assertEquals("USD", stored.currency)
            assertEquals("Netflix", stored.name)
            assertEquals(IntervalUnit.MONTH, stored.intervalUnit)
            assertEquals(1, stored.intervalCount)
            assertEquals(LocalDate.of(2026, 10, 15), stored.firstPaymentDate)
            assertEquals("13,99 USD", stored.formattedAmount)
            assertEquals("раз в месяц", stored.intervalPhrase)
        } finally {
            database.close()
        }
    }

    @Test
    fun `column types are integer minor units text currency and a unit plus count`() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val types = columnTypes(database)
            assertEquals("INTEGER", types["amount_minor"])
            assertEquals("TEXT", types["currency"])
            assertEquals("TEXT", types["interval_unit"])
            assertEquals("INTEGER", types["interval_count"])
            assertEquals("TEXT", types["first_payment_date"])
            assertEquals("TEXT", types["name"])
        } finally {
            database.close()
        }
    }

    @Test
    fun `every saved row survives closing and reopening the database`() = runBlocking {
        context.deleteDatabase(RESTART_DB)

        val first = AppDatabase.build(context, RESTART_DB)
        val writer = RoomSubscriptionRepository(first.subscriptionDao())
        writer.add(netflix()).getOrThrow()
        writer.add(adobe()).getOrThrow()
        writer.add(yandexPlus()).getOrThrow()
        // Closing the database stands in for the process being killed: nothing is cached.
        first.close()

        val second = AppDatabase.build(context, RESTART_DB)
        try {
            val rows = RoomSubscriptionRepository(second.subscriptionDao()).observeSubscriptions().first()
            assertEquals(3, rows.size)
            assertEquals(listOf("Netflix", "Adobe Creative Cloud", "Яндекс Плюс"), rows.map { it.name })

            val netflix = rows.single { it.name == "Netflix" }
            assertEquals(1399L, netflix.amountMinor)
            assertEquals("USD", netflix.currency)
            assertEquals(IntervalUnit.MONTH, netflix.intervalUnit)
            assertEquals(1, netflix.intervalCount)
            assertEquals(LocalDate.of(2026, 10, 15), netflix.firstPaymentDate)

            val adobe = rows.single { it.name == "Adobe Creative Cloud" }
            assertEquals(33900L, adobe.amountMinor)
            assertEquals("USD", adobe.currency)
            assertEquals(IntervalUnit.YEAR, adobe.intervalUnit)
            assertEquals(1, adobe.intervalCount)
            assertEquals(LocalDate.of(2026, 10, 20), adobe.firstPaymentDate)

            val yandex = rows.single { it.name == "Яндекс Плюс" }
            assertEquals(39900L, yandex.amountMinor)
            assertEquals("RUB", yandex.currency)
            assertEquals(IntervalUnit.DAY, yandex.intervalUnit)
            assertEquals(30, yandex.intervalCount)
            assertEquals(LocalDate.of(2026, 10, 24), yandex.firstPaymentDate)
        } finally {
            second.close()
        }
    }

    @Test
    fun `a refused write comes back as a failure and adds no row`() = runBlocking {
        val refusingDao = object : SubscriptionDao {
            override fun observeAll(): Flow<List<SubscriptionEntity>> = flowOf(emptyList())
            override suspend fun getAll(): List<SubscriptionEntity> = emptyList()
            override suspend fun find(id: Long): SubscriptionEntity? = null
            override suspend fun count(): Int = 0
            override suspend fun insert(subscription: SubscriptionEntity): Long =
                throw SQLiteException("disk I/O error")
            override suspend fun update(subscription: SubscriptionEntity): Int =
                throw SQLiteException("disk I/O error")
            override suspend fun delete(id: Long): Int =
                throw SQLiteException("disk I/O error")
        }

        val result = RoomSubscriptionRepository(refusingDao).add(netflix())

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is SQLiteException)
    }

    @Test
    fun `the flow emits the new row after an insert`() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = RoomSubscriptionRepository(database.subscriptionDao())
            assertTrue(repository.observeSubscriptions().first().isEmpty())

            repository.add(netflix()).getOrThrow()

            val rows = repository.observeSubscriptions().first()
            assertEquals(1, rows.size)
            assertEquals("Netflix", rows.single().name)
        } finally {
            database.close()
        }
    }

    private fun columnTypes(database: AppDatabase): Map<String, String> {
        val cursor = database.openHelper.writableDatabase.query("PRAGMA table_info(subscriptions)")
        cursor.use {
            val nameIndex = it.getColumnIndexOrThrow("name")
            val typeIndex = it.getColumnIndexOrThrow("type")
            val types = mutableMapOf<String, String>()
            while (it.moveToNext()) {
                types[it.getString(nameIndex)] = it.getString(typeIndex).orEmpty().uppercase()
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
        const val RESTART_DB = "restart-test.db"
    }
}

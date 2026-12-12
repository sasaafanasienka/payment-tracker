package com.diy.paymenttracker.data.fx

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.diy.paymenttracker.testing.fxSnapshot
import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * REQ-27 and INV-5 at the storage layer: each rate is written with the date the response reported,
 * keyed per base currency, and read back with the digits it was printed with.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FxSnapshotCacheTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private lateinit var preferences: android.content.SharedPreferences

    @Before
    fun setUp() {
        preferences = context.getSharedPreferences("fx-cache-test", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
    }

    @Test
    fun `a written snapshot reads back with the date and the rate digits it had`() {
        val cache = SharedPreferencesFxSnapshotCache(preferences)
        val date = LocalDate.of(2026, 12, 12)
        val snapshot = fxSnapshot("BYN", date, "USD" to "0.33079", "RUB" to "27.307")

        cache.write(snapshot)
        val restored = requireNotNull(cache.read("BYN"))

        assertEquals("BYN", restored.base)
        assertEquals(date, restored.date)
        assertEquals(setOf("RUB", "USD"), restored.quotes)
        assertEquals(0, BigDecimal("0.33079").compareTo(restored.rateFor("USD")?.rate))
        assertEquals(0, BigDecimal("27.307").compareTo(restored.rateFor("RUB")?.rate))
    }

    @Test
    fun `each base currency keeps its own snapshot`() {
        val cache = SharedPreferencesFxSnapshotCache(preferences)
        cache.write(fxSnapshot("BYN", LocalDate.of(2026, 12, 12), "USD" to "0.33079"))
        cache.write(fxSnapshot("USD", LocalDate.of(2026, 12, 11), "EUR" to "0.86"))

        assertEquals(LocalDate.of(2026, 12, 12), cache.read("BYN")?.date)
        assertEquals(LocalDate.of(2026, 12, 11), cache.read("USD")?.date)
        assertEquals("EUR", cache.read("USD")?.quotes?.single())
    }

    @Test
    fun `a base that was never fetched reads as nothing`() {
        assertNull(SharedPreferencesFxSnapshotCache(preferences).read("PLN"))
    }

    @Test
    fun `a corrupted document reads as nothing instead of crashing`() {
        preferences.edit().putString("snapshot_BYN", "{not json").commit()

        assertNull(SharedPreferencesFxSnapshotCache(preferences).read("BYN"))
    }

    @Test
    fun `the stored document keeps every row's own date`() {
        val cache = SharedPreferencesFxSnapshotCache(preferences)
        val older = LocalDate.of(2026, 12, 11)
        val newer = LocalDate.of(2026, 12, 12)
        val mixed = com.diy.paymenttracker.domain.FxSnapshot(
            "BYN",
            mapOf(
                "USD" to com.diy.paymenttracker.domain.FxRate("BYN", "USD", BigDecimal("0.33"), older),
                "RUB" to com.diy.paymenttracker.domain.FxRate("BYN", "RUB", BigDecimal("27.3"), newer),
            ),
        )

        cache.write(mixed)
        val restored = requireNotNull(cache.read("BYN"))

        assertEquals(older, restored.rateFor("USD")?.date)
        assertEquals(newer, restored.rateFor("RUB")?.date)
        assertEquals(newer, restored.date)
    }
}

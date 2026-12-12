package com.diy.paymenttracker.data.transfer

import com.diy.paymenttracker.domain.BackupFormatException
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.Subscription
import java.time.Instant
import java.time.LocalDate
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The user-facing file format (REQ-37, REQ-42, REQ-43, REQ-44, INV-1, INV-3): what the writer emits,
 * what the reader accepts, and every shape it must refuse with a human sentence. Runs on Robolectric
 * because the codec uses the platform's `org.json`, the same implementation the device runs.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupJsonTest {

    private val exportedAt = Instant.parse("2026-12-12T21:05:03Z")

    @Test
    fun `the document is the documented envelope with an integer amount and a unit plus count`() {
        val json = BackupJson.encode("BYN", listOf(yandexPlus()), exportedAt)
        val document = JSONObject(json)

        assertEquals(1, document.getInt("schemaVersion"))
        assertEquals("payment-tracker", document.getString("app"))
        assertEquals("2026-12-12T21:05:03Z", document.getString("exportedAt"))
        assertEquals("BYN", document.getJSONObject("settings").getString("baseCurrency"))

        val row = document.getJSONArray("subscriptions").getJSONObject(0)
        assertEquals("Яндекс Плюс", row.getString("name"))
        // INV-1: a JSON integer, never 399.00 and never "39900".
        assertEquals(39900, row.getInt("amountMinor"))
        assertEquals("RUB", row.getString("currency"))
        // INV-3: "every 30 days" is not "every month".
        assertEquals("DAY", row.getJSONObject("interval").getString("unit"))
        assertEquals(30, row.getJSONObject("interval").getInt("count"))
        assertEquals("2026-10-24", row.getString("firstPaymentDate"))
        assertFalse(json.contains("39900.0"))
    }

    @Test
    fun `round trip keeps every field, including a thirty day interval and a zero decimal currency`() {
        val original = listOf(netflix(), adobe(), yandexPlus(), jpy())

        val decoded = BackupJson.decode(BackupJson.encode("BYN", original, exportedAt)).getOrThrow()

        assertEquals("BYN", decoded.baseCurrency)
        assertEquals(original.size, decoded.subscriptions.size)
        original.zip(decoded.subscriptions).forEach { (before, after) ->
            assertEquals(before.name, after.name)
            assertEquals(before.amountMinor, after.amountMinor)
            assertEquals(before.currency, after.currency)
            assertEquals(before.intervalUnit, after.intervalUnit)
            assertEquals(before.intervalCount, after.intervalCount)
            assertEquals(before.firstPaymentDate, after.firstPaymentDate)
        }
        val yandex = decoded.subscriptions.single { it.name == "Яндекс Плюс" }
        assertEquals(IntervalUnit.DAY, yandex.intervalUnit)
        assertEquals(30, yandex.intervalCount)
        // JPY has no minor unit: 1200 stays 1200 and is displayed as ¥1200, not as 12,00.
        val yen = decoded.subscriptions.single { it.name == "Приложение" }
        assertEquals(1200L, yen.amountMinor)
        assertEquals("JPY", yen.currency)
        assertEquals(0, com.diy.paymenttracker.domain.Money.fractionDigits("JPY"))
    }

    @Test
    fun `an empty backup is a valid document`() {
        val json = BackupJson.encode("USD", emptyList(), exportedAt)

        val decoded = BackupJson.decode(json).getOrThrow()

        assertEquals("USD", decoded.baseCurrency)
        assertTrue(decoded.subscriptions.isEmpty())
        assertEquals(0, JSONObject(json).getJSONArray("subscriptions").length())
    }

    @Test
    fun `keys the reader does not know are ignored`() {
        val json = """{"schemaVersion":1,"settings":{"baseCurrency":"BYN","theme":"dark"},""" +
            """"notes":"hand-made","subscriptions":[${row()}]}"""

        val decoded = BackupJson.decode(json).getOrThrow()

        assertEquals(1, decoded.subscriptions.size)
        assertEquals("BYN", decoded.baseCurrency)
    }

    @Test
    fun `an unknown unit is accepted only when it names one of the four units`() {
        // The writer's own vocabulary is round-tripped by name.
        IntervalUnit.entries.forEach { unit ->
            val json = document(row(unit = unit.name))
            assertEquals(unit, BackupJson.decode(json).getOrThrow().subscriptions.single().intervalUnit)
        }
    }

    @Test
    fun `malformed JSON is rejected and changes nothing`() {
        assertRejected("""{"schemaVersion":1,"settings":""", "не удалось прочитать JSON")
        assertRejected("не json вовсе", "не удалось прочитать JSON")
        assertRejected("""[{"schemaVersion":1}]""", "не удалось прочитать JSON")
        assertRejected("", "не удалось прочитать JSON")
    }

    @Test
    fun `a missing, mistyped or newer version is rejected with the version it found`() {
        assertRejected(
            """{"settings":{"baseCurrency":"BYN"},"subscriptions":[]}""",
            "нет версии формата (schemaVersion)",
        )
        assertRejected(
            """{"schemaVersion":"1","settings":{"baseCurrency":"BYN"},"subscriptions":[]}""",
            "должна быть целым числом",
        )
        assertRejected(
            """{"schemaVersion":2,"settings":{"baseCurrency":"BYN"},"subscriptions":[]}""",
            "версией формата 2",
        )
        assertRejected(
            """{"schemaVersion":0,"settings":{"baseCurrency":"BYN"},"subscriptions":[]}""",
            "версией формата 0",
        )
    }

    @Test
    fun `missing settings or a bad base currency is rejected`() {
        assertRejected("""{"schemaVersion":1,"subscriptions":[]}""", "нет настроек или базовой валюты")
        assertRejected(
            """{"schemaVersion":1,"settings":{},"subscriptions":[]}""",
            "нет настроек или базовой валюты",
        )
        assertRejected(
            """{"schemaVersion":1,"settings":{"baseCurrency":"by"},"subscriptions":[]}""",
            "нет настроек или базовой валюты",
        )
    }

    @Test
    fun `a missing subscription list is rejected`() {
        assertRejected("""{"schemaVersion":1,"settings":{"baseCurrency":"BYN"}}""", "нет списка подписок")
        assertRejected(
            """{"schemaVersion":1,"settings":{"baseCurrency":"BYN"},"subscriptions":{}}""",
            "нет списка подписок",
        )
    }

    @Test
    fun `a row that is not an object is rejected with its position`() {
        assertRejected(document("""42"""), "Подписка 1: ожидался объект")
        assertRejected(document("null"), "Подписка 1: ожидался объект")
    }

    @Test
    fun `a missing or blank name is rejected`() {
        assertRejected(document(row(name = null)), "Подписка 1: нет названия")
        assertRejected(document(row(name = """ "  " """)), "Подписка 1: нет названия")
    }

    @Test
    fun `a non-integer or non-positive amount is rejected`() {
        // REQ-43: 13.99 is a rejection, not a rounding.
        assertRejected(document(row(amount = "13.99")), "целым числом минорных единиц")
        assertRejected(document(row(amount = "1399.0")), "целым числом минорных единиц")
        assertRejected(document(row(amount = "\"1399\"")), "целым числом минорных единиц")
        assertRejected(document(row(amount = "\"1399 RUB\"")), "целым числом минорных единиц")
        assertRejected(document(row(amount = null)), "нет суммы")
        assertRejected(document(row(amount = "0")), "сумма должна быть больше нуля")
        assertRejected(document(row(amount = "-100")), "сумма должна быть больше нуля")
    }

    @Test
    fun `a bad currency code is rejected`() {
        assertRejected(document(row(currency = "\"usd\"")), "код валюты")
        assertRejected(document(row(currency = "\"US\"")), "код валюты")
        assertRejected(document(row(currency = "\"123\"")), "код валюты")
        assertRejected(document(row(currency = null)), "код валюты")
    }

    @Test
    fun `an unknown interval unit is rejected and the four good ones are named`() {
        assertRejected(document(row(unit = "\"MONTHLY\"")), "неизвестная единица интервала")
        assertRejected(document(row(unit = "\"DAYS\"")), "неизвестная единица интервала")
        assertRejected(document(row(unit = "\"\"")), "неизвестная единица интервала")
        // …but the casing of a real unit is forgiven.
        assertEquals(
            IntervalUnit.DAY,
            BackupJson.decode(document(row(unit = "\"day\""))).getOrThrow()
                .subscriptions.single().intervalUnit,
        )
    }

    @Test
    fun `a missing, fractional or non-positive count is rejected`() {
        assertRejected(document(row(count = null)), "нет количества интервала")
        assertRejected(document(row(count = "0")), "целое число от 1")
        assertRejected(document(row(count = "-3")), "целое число от 1")
        assertRejected(document(row(count = "1.5")), "целое число от 1")
    }

    @Test
    fun `a missing interval or unit is rejected`() {
        assertRejected(document(row(interval = false)), "нет интервала")
        assertRejected(document(row(unit = null)), "нет единицы интервала")
    }

    @Test
    fun `a missing or unparseable date is rejected`() {
        assertRejected(document(row(date = null)), "нет даты первого платежа")
        assertRejected(document(row(date = "20261024")), "нет даты первого платежа")
        assertRejected(document(row(date = "\"2026-02-30\"")), "ГГГГ-ММ-ДД")
        assertRejected(document(row(date = "\"24.10.2026\"")), "ГГГГ-ММ-ДД")
    }

    @Test
    fun `the second row's position is named, not the first`() {
        val json = document("${row()},${row(name = null)}")

        val failure = BackupJson.decode(json).exceptionOrNull()

        assertTrue(failure is BackupFormatException)
        assertTrue(failure?.message.orEmpty().startsWith("Подписка 2:"))
    }

    @Test
    fun `a rejected file yields no document at all`() {
        assertNull(BackupJson.decode("""{"schemaVersion":1}""").getOrNull())
        assertNull(BackupJson.decode("nonsense").getOrNull())
    }

    private fun assertRejected(json: String, fragment: String) {
        val result = BackupJson.decode(json)
        val failure = result.exceptionOrNull()
        assertTrue("expected a rejection for: $json", failure is BackupFormatException)
        assertTrue(
            "expected «$fragment» in «${failure?.message}»",
            failure?.message.orEmpty().contains(fragment, ignoreCase = true),
        )
        assertNull(result.getOrNull())
    }

    private fun document(rows: String) =
        """{"schemaVersion":1,"app":"payment-tracker","exportedAt":"2026-12-12T21:05:03Z",""" +
            """"settings":{"baseCurrency":"BYN"},"subscriptions":[$rows]}"""

    private fun row(
        name: String? = "\"Яндекс Плюс\"",
        amount: String? = "39900",
        currency: String? = "\"RUB\"",
        unit: String? = "\"DAY\"",
        count: String? = "30",
        date: String? = "\"2026-10-24\"",
        interval: Boolean = true,
    ): String {
        val fields = mutableListOf<String>()
        name?.let { fields += "\"name\":$it" }
        amount?.let { fields += "\"amountMinor\":$it" }
        currency?.let { fields += "\"currency\":$it" }
        if (interval) {
            val inner = mutableListOf<String>()
            unit?.let { inner += "\"unit\":$it" }
            count?.let { inner += "\"count\":$it" }
            fields += "\"interval\":{${inner.joinToString(",")}}"
        }
        date?.let { fields += "\"firstPaymentDate\":$it" }
        return "{${fields.joinToString(",")}}"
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

    private fun jpy() = Subscription(
        name = "Приложение",
        amountMinor = 1200L,
        currency = "JPY",
        intervalUnit = IntervalUnit.MONTH,
        intervalCount = 1,
        firstPaymentDate = LocalDate.of(2026, 11, 1),
    )
}

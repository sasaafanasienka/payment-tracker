package com.diy.paymenttracker.data.transfer

import com.diy.paymenttracker.domain.Backup
import com.diy.paymenttracker.domain.BackupFormatException
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.Subscription
import java.math.BigInteger
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import org.json.JSONArray
import org.json.JSONObject

/**
 * The user-facing backup file: one JSON object, UTF-8, indented by two spaces so a person can read
 * and diff it.
 *
 * ```
 * {
 *   "schemaVersion": 1,
 *   "app": "payment-tracker",
 *   "exportedAt": "2026-12-12T21:05:03Z",
 *   "settings": { "baseCurrency": "BYN" },
 *   "subscriptions": [
 *     {
 *       "name": "Яндекс Плюс",
 *       "amountMinor": 39900,
 *       "currency": "RUB",
 *       "interval": { "unit": "DAY", "count": 30 },
 *       "firstPaymentDate": "2026-10-24"
 *     }
 *   ]
 * }
 * ```
 *
 * INV-1: an amount is an integer number of minor units plus an ISO 4217 code — a decimal literal
 * such as `13.99` is a rejection, never a rounding. INV-3: an interval is `{unit, count}` with the
 * unit in `DAY|WEEK|MONTH|YEAR`, so `{DAY, 30}` and `{MONTH, 1}` stay different rows.
 *
 * The writer is strict about what it emits; the reader is strict about every key it knows and
 * tolerant of keys it does not, so a later version can add fields without breaking this one.
 */
object BackupJson {

    /** The only format version this app writes and understands. */
    const val SCHEMA_VERSION: Int = 1

    const val APP_NAME: String = "payment-tracker"

    private val CURRENCY_CODE = Regex("^[A-Z]{3}$")
    private val ISO_DATE = DateTimeFormatter.ISO_LOCAL_DATE

    /** The whole document as text (REQ-35, REQ-37). */
    fun encode(
        baseCurrency: String,
        subscriptions: List<Subscription>,
        exportedAt: Instant,
    ): String {
        val settings = JSONObject().put("baseCurrency", baseCurrency.trim().uppercase())
        val rows = JSONArray()
        subscriptions.forEach { subscription ->
            // INV-1: an integer, so no amount can ever be written as 13.99.
            rows.put(
                JSONObject()
                    .put("name", subscription.name)
                    .put("amountMinor", subscription.amountMinor)
                    .put("currency", subscription.currency.trim().uppercase())
                    .put(
                        "interval",
                        JSONObject()
                            .put("unit", subscription.intervalUnit.name)
                            .put("count", subscription.intervalCount),
                    )
                    .put("firstPaymentDate", subscription.firstPaymentDate.format(ISO_DATE)),
            )
        }
        return JSONObject()
            .put("schemaVersion", SCHEMA_VERSION)
            .put("app", APP_NAME)
            .put("exportedAt", DateTimeFormatter.ISO_INSTANT.format(exportedAt.truncatedTo(ChronoUnit.SECONDS)))
            .put("settings", settings)
            .put("subscriptions", rows)
            .toString(INDENT_SPACES)
    }

    /** Parses [text] into a [Backup], or fails with a sentence that names the defect (REQ-42). */
    fun decode(text: String): Result<Backup> = try {
        Result.success(parse(text))
    } catch (malformed: BackupFormatException) {
        Result.failure(malformed)
    }

    private fun parse(text: String): Backup {
        val document = try {
            JSONObject(text.removePrefix(BOM).trim())
        } catch (error: Exception) {
            throw BackupFormatException(NOT_JSON)
        }

        requireVersion(document)
        val settings = document.opt("settings") as? JSONObject ?: throw BackupFormatException(NO_SETTINGS)
        val baseCurrency = (settings.opt("baseCurrency") as? String)
            ?.trim()
            ?.uppercase()
            ?.takeIf(CURRENCY_CODE::matches)
            ?: throw BackupFormatException(NO_SETTINGS)
        val rows = document.opt("subscriptions") as? JSONArray
            ?: throw BackupFormatException(NO_SUBSCRIPTIONS)

        val subscriptions = (0 until rows.length()).map { index ->
            parseSubscription(rows.opt(index), index + 1)
        }
        return Backup(baseCurrency = baseCurrency, subscriptions = subscriptions)
    }

    private fun requireVersion(document: JSONObject) {
        val raw = document.opt("schemaVersion")
        if (raw == null || raw == JSONObject.NULL) throw BackupFormatException(NO_VERSION)
        val version = integralNumber(raw) ?: throw BackupFormatException(VERSION_NOT_INTEGER)
        if (version != SCHEMA_VERSION.toLong()) {
            throw BackupFormatException(
                "Файл создан версией формата $version — эта версия понимает только $SCHEMA_VERSION",
            )
        }
    }

    private fun parseSubscription(raw: Any?, position: Int): Subscription {
        val prefix = "Подписка $position"
        val row = raw as? JSONObject ?: throw BackupFormatException("$prefix: ожидался объект")

        val name = (row.opt("name") as? String)?.takeIf { it.isNotBlank() }
            ?: throw BackupFormatException("$prefix: нет названия (name)")

        // REQ-43: an integer literal in minor units, never a decimal and never a numeric string.
        val amountMinor = when (val value = row.opt("amountMinor")) {
            null, JSONObject.NULL -> throw BackupFormatException("$prefix: нет суммы (amountMinor)")
            else -> integralNumber(value) ?: throw BackupFormatException(
                "$prefix: сумма (amountMinor) должна быть целым числом минорных единиц — " +
                    "13.99 недопустимо, 1399 допустимо",
            )
        }
        if (amountMinor <= 0L) throw BackupFormatException("$prefix: сумма должна быть больше нуля")

        val currency = (row.opt("currency") as? String)?.takeIf(CURRENCY_CODE::matches)
            ?: throw BackupFormatException("$prefix: код валюты (currency) — три заглавные латинские буквы")

        val interval = row.opt("interval") as? JSONObject
            ?: throw BackupFormatException("$prefix: нет интервала (interval)")
        val rawUnit = (interval.opt("unit") as? String)?.trim() ?: throw BackupFormatException(
            "$prefix: нет единицы интервала (interval.unit)",
        )
        val unit = IntervalUnit.entries.firstOrNull { it.name == rawUnit.uppercase() }
            ?: throw BackupFormatException(
                "$prefix: неизвестная единица интервала «$rawUnit» — допустимы " +
                    IntervalUnit.entries.joinToString(", ") { it.name },
            )
        val count = when (val value = interval.opt("count")) {
            null, JSONObject.NULL -> throw BackupFormatException("$prefix: нет количества интервала (interval.count)")
            else -> integralNumber(value) ?: throw BackupFormatException(
                "$prefix: количество интервала (interval.count) — целое число от 1",
            )
        }
        if (count < 1L || count > Int.MAX_VALUE) {
            throw BackupFormatException("$prefix: количество интервала (interval.count) — целое число от 1")
        }

        val rawDate = row.opt("firstPaymentDate") as? String
            ?: throw BackupFormatException("$prefix: нет даты первого платежа (firstPaymentDate)")
        val firstPaymentDate = try {
            LocalDate.parse(rawDate, ISO_DATE)
        } catch (error: Exception) {
            throw BackupFormatException("$prefix: дата первого платежа (firstPaymentDate) — ГГГГ-ММ-ДД")
        }

        return Subscription(
            name = name,
            amountMinor = amountMinor,
            currency = currency,
            intervalUnit = unit,
            intervalCount = count.toInt(),
            firstPaymentDate = firstPaymentDate,
        )
    }

    /**
     * An integer literal as a `Long`, or null.
     *
     * `Double`, `Float` and `BigDecimal` are refused on purpose: they only appear when the JSON
     * carried a decimal point (or a literal too large for 63 bits), and a money amount with a
     * decimal point is exactly what REQ-43 rejects. Nothing here ever holds an amount as a float.
     */
    private fun integralNumber(value: Any?): Long? = when (value) {
        is Int -> value.toLong()
        is Long -> value
        is Short -> value.toLong()
        is Byte -> value.toLong()
        is BigInteger -> if (value.bitLength() <= 63) value.toLong() else null
        else -> null
    }

    private const val INDENT_SPACES = 2
    private const val BOM = "\uFEFF"

    private const val NOT_JSON = "Файл не похож на экспорт Payment Tracker: не удалось прочитать JSON"
    private const val NO_VERSION = "В файле нет версии формата (schemaVersion)"
    private const val VERSION_NOT_INTEGER = "Версия формата (schemaVersion) должна быть целым числом"
    private const val NO_SETTINGS = "В файле нет настроек или базовой валюты (settings.baseCurrency)"
    private const val NO_SUBSCRIPTIONS = "В файле нет списка подписок (subscriptions)"
}

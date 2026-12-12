package com.diy.paymenttracker.data.fx

import com.diy.paymenttracker.domain.FxRate
import com.diy.paymenttracker.domain.FxSnapshot
import java.io.IOException
import java.math.BigDecimal
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * INV-7: the only endpoint this app may ever call.
 *
 * The older v1 host is banned: it has no BYN and drops a requested BYN quote silently inside an
 * HTTP 200, which would show a blank or wrong converted amount with no error. The version therefore
 * lives in this one constant, and nothing else in the app builds a rate URL.
 */
object FrankfurterV2 {
    const val RATES_URL: String = "https://api.frankfurter.dev/v2/rates"
}

/**
 * Builds the one request URL (REQ-26) so its exact shape is testable without a socket:
 * `https://api.frankfurter.dev/v2/rates?base=BYN&quotes=RUB,USD`.
 */object FrankfurterRequest {

    private val CODE = Regex("^[A-Z]{3}$")

    /** The request URL, or null when a currency code is not a plain ISO 4217 code. */
    fun url(base: String, quotes: List<String>, endpoint: String = FrankfurterV2.RATES_URL): String? {
        val cleanBase = base.trim().uppercase()
        val cleanQuotes = quotes.map { it.trim().uppercase() }.filter { it.isNotEmpty() }.distinct().sorted()
        if (!CODE.matches(cleanBase)) return null
        if (cleanQuotes.any { !CODE.matches(it) }) return null
        return buildString {
            append(endpoint)
            append("?base=").append(cleanBase)
            if (cleanQuotes.isNotEmpty()) append("&quotes=").append(cleanQuotes.joinToString(","))
        }
    }
}

/**
 * Reads the v2 answer: an array of `{date, base, quote, rate}` rows, e.g.
 * `[{"date":"2026-12-12","base":"BYN","quote":"RUB","rate":27.307}, …]`, and the 422 body
 * `{"status":422,"message":"invalid currency: XXX"}`.
 */
object FrankfurterPayload {

    private val ROW = Regex("""\{[^{}]*\}""")
    private val DATE = Regex(""""date"\s*:\s*"(\d{4}-\d{2}-\d{2})"""")
    private val BASE = Regex(""""base"\s*:\s*"([A-Za-z]{3})"""")
    private val QUOTE = Regex(""""quote"\s*:\s*"([A-Za-z]{3})"""")
    private val RATE = Regex(""""rate"\s*:\s*(-?\d+(?:\.\d+)?(?:[eE][-+]?\d+)?)""")
    private val MESSAGE = Regex(""""message"\s*:\s*"([^"]*)"""")

    /** The endpoint's own explanation from a 422 body, when it printed one. */
    fun message(body: String?): String? = body?.let { MESSAGE.find(it)?.groupValues?.get(1) }

    /**
     * Parses [body] into a snapshot for [base]. A 200 that answers fewer quotes than were asked
     * for is an error, never a partial snapshot: that is exactly the v1 silent-drop failure mode
     * this project bans, so the client refuses to be quiet about it (INV-7).
     */
    fun parse(body: String, base: String, quotes: List<String>): FxFetch {
        val cleanBase = base.trim().uppercase()
        val rates = LinkedHashMap<String, FxRate>()
        ROW.findAll(body).forEach { match ->
            val row = match.value
            val date = DATE.find(row)?.groupValues?.get(1)
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: return@forEach
            val quote = QUOTE.find(row)?.groupValues?.get(1)?.uppercase() ?: return@forEach
            val rowBase = BASE.find(row)?.groupValues?.get(1)?.uppercase() ?: cleanBase
            val rate = RATE.find(row)?.groupValues?.get(1)
                ?.let { runCatching { BigDecimal(it) }.getOrNull() }
                ?: return@forEach
            if (rowBase != cleanBase) return@forEach
            rates[quote] = FxRate(base = cleanBase, quote = quote, rate = rate, date = date)
        }
        if (rates.isEmpty()) {
            return FxFetch.Failure(FxFailure.MALFORMED, message(body) ?: "пустой ответ курсов")
        }
        val missing = quotes.map { it.trim().uppercase() }
            .filter { it.isNotEmpty() && it != cleanBase && !rates.containsKey(it) }
        if (missing.isNotEmpty()) {
            return FxFetch.Failure(FxFailure.MALFORMED, "нет курса: ${missing.joinToString(", ")}")
        }
        return FxFetch.Success(FxSnapshot(base = cleanBase, rates = rates))
    }
}

/**
 * The Frankfurter v2 client: one GET, no key, no auth header, no retry (INV-6, REQ-26).
 *
 * Every failure is a value, not an exception, so the caller always has a message to show and can
 * fall back to the dated cache (REQ-28, REQ-31).
 */
class FrankfurterFxSource(
    private val endpoint: String = FrankfurterV2.RATES_URL,
    private val connectTimeoutMillis: Int = CONNECT_TIMEOUT_MILLIS,
    private val readTimeoutMillis: Int = READ_TIMEOUT_MILLIS,
    /** One line per request, so the single-endpoint rule is observable on a device (INV-6, INV-7). */
    private val log: (String) -> Unit = {},
) : FxRateSource {

    override suspend fun fetch(base: String, quotes: List<String>): FxFetch = withContext(Dispatchers.IO) {
        val requestUrl = FrankfurterRequest.url(base, quotes, endpoint)
            ?: return@withContext FxFetch.Failure(
                FxFailure.REJECTED,
                "недопустимый код валюты: ${base.trim()}",
            )
        log("GET $requestUrl")
        try {
            val connection = URL(requestUrl).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = connectTimeoutMillis
            connection.readTimeout = readTimeoutMillis
            connection.setRequestProperty("Accept", "application/json")
            try {
                when (val status = connection.responseCode) {
                    HTTP_OK -> {
                        log("GET $requestUrl -> 200")
                        val body = connection.inputStream.bufferedReader().use { it.readText() }
                        FrankfurterPayload.parse(body, base, quotes)
                    }
                    HTTP_UNPROCESSABLE -> {
                        log("GET $requestUrl -> 422")
                        FxFetch.Failure(
                            FxFailure.REJECTED,
                            FrankfurterPayload.message(connection.errorStream?.bufferedReader()?.use { it.readText() })
                                ?: "недопустимая валюта",
                        )
                    }
                    else -> {
                        log("GET $requestUrl -> $status")
                        FxFetch.Failure(FxFailure.ENDPOINT, "HTTP $status")
                    }
                }
            } finally {
                connection.disconnect()
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (offline: IOException) {
            log("GET $requestUrl -> offline")
            FxFetch.Failure(FxFailure.OFFLINE, "нет сети")
        } catch (error: Exception) {
            FxFetch.Failure(FxFailure.ENDPOINT, error.message ?: "сеть недоступна")
        }
    }

    private companion object {
        const val HTTP_OK = 200
        const val HTTP_UNPROCESSABLE = 422
        const val CONNECT_TIMEOUT_MILLIS = 5_000
        const val READ_TIMEOUT_MILLIS = 5_000
    }
}

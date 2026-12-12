package com.diy.paymenttracker.data.fx

import android.content.SharedPreferences
import com.diy.paymenttracker.domain.FxRate
import com.diy.paymenttracker.domain.FxSnapshot
import java.math.BigDecimal
import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject

/**
 * The dated rate cache (REQ-27, INV-5). It lives outside Room on purpose: the base currency and
 * the rates are the only state this story adds, and keeping them in `SharedPreferences` leaves the
 * `subscriptions` schema and its version-1 export untouched, so no migration is needed.
 */
interface FxSnapshotCache {

    /** The last snapshot stored for [base], or null when that base was never fetched. */
    fun read(base: String): FxSnapshot?

    /** Stores [snapshot] under its own base, keeping each row's rate date. */
    fun write(snapshot: FxSnapshot)
}

/**
 * One JSON document per base: `{"base":"BYN","rates":[{"date":"…","quote":"USD","rate":"0.33079"}]}`.
 * The rate is stored as a string so the digits the endpoint printed survive the round trip; reading
 * a document that cannot be parsed yields null and a fresh request rather than a crash.
 */
class SharedPreferencesFxSnapshotCache(
    private val preferences: SharedPreferences,
) : FxSnapshotCache {

    override fun read(base: String): FxSnapshot? {
        val raw = preferences.getString(key(base), null) ?: return null
        return runCatching { decode(raw) }.getOrNull()
    }

    override fun write(snapshot: FxSnapshot) {
        preferences.edit().putString(key(snapshot.base), encode(snapshot)).apply()
    }

    private fun key(base: String): String = "$KEY_PREFIX${base.trim().uppercase()}"

    private fun encode(snapshot: FxSnapshot): String {
        val rows = JSONArray()
        snapshot.rates.values.sortedBy { it.quote }.forEach { rate ->
            rows.put(
                JSONObject()
                    .put("date", rate.date.toString())
                    .put("quote", rate.quote)
                    .put("rate", rate.rate.toPlainString()),
            )
        }
        return JSONObject().put("base", snapshot.base).put("rates", rows).toString()
    }

    private fun decode(raw: String): FxSnapshot {
        val document = JSONObject(raw)
        val base = document.getString("base")
        val rows = document.getJSONArray("rates")
        val rates = LinkedHashMap<String, FxRate>()
        for (index in 0 until rows.length()) {
            val row = rows.getJSONObject(index)
            val quote = row.getString("quote")
            rates[quote] = FxRate(
                base = base,
                quote = quote,
                rate = BigDecimal(row.getString("rate")),
                date = LocalDate.parse(row.getString("date")),
            )
        }
        return FxSnapshot(base = base, rates = rates)
    }

    private companion object {
        const val KEY_PREFIX = "snapshot_"
    }
}

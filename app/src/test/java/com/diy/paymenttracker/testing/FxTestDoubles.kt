package com.diy.paymenttracker.testing

import com.diy.paymenttracker.data.fx.FxFetch
import com.diy.paymenttracker.data.fx.FxRateSource
import com.diy.paymenttracker.data.fx.FxSnapshotCache
import com.diy.paymenttracker.domain.FxSnapshot
import java.util.Collections

/** A rate source that records its calls and replays queued answers (or fails when the queue dries). */
class RecordingFxSource(
    vararg responses: FxFetch,
) : FxRateSource {

    private val answers = responses.toMutableList()

    /** Every `(base, quotes)` the app asked for, in order. */
    val calls: MutableList<Pair<String, List<String>>> = Collections.synchronizedList(mutableListOf())

    override suspend fun fetch(base: String, quotes: List<String>): FxFetch {
        calls += base to quotes
        return answers.removeFirstOrNull()
            ?: FxFetch.Failure(com.diy.paymenttracker.data.fx.FxFailure.OFFLINE, "нет сети")
    }
}

/** The cache the repository tests need: a map in memory, keyed by base like the real one. */
class InMemoryFxSnapshotCache(
    private val stored: MutableMap<String, FxSnapshot> = mutableMapOf(),
) : FxSnapshotCache {

    override fun read(base: String): FxSnapshot? = stored[base.trim().uppercase()]

    override fun write(snapshot: FxSnapshot) {
        stored[snapshot.base.trim().uppercase()] = snapshot
    }

    /** How many snapshots were written, so a test can prove the cache decorator stores a success. */
    val writes: Int
        get() = stored.size
}

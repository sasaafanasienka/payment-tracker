package com.diy.paymenttracker.data.fx

/**
 * The cached fallback behind the seam (research recommendation 3).
 *
 * A fresh answer is written to the dated cache; a failed one is answered from the last stored
 * snapshot instead of blanking the screen, so the user keeps the figures they had and sees which
 * date they belong to (REQ-27, REQ-28, REQ-31).
 */
class CachedFxRateSource(
    private val remote: FxRateSource,
    private val cache: FxSnapshotCache,
) : FxRateSource {

    override suspend fun fetch(base: String, quotes: List<String>): FxFetch =
        when (val fetched = remote.fetch(base, quotes)) {
            is FxFetch.Success -> {
                cache.write(fetched.snapshot)
                fetched
            }
            is FxFetch.Failure -> {
                val cached = cache.read(base)
                if (cached != null) FxFetch.Stale(cached, fetched) else fetched
            }
            is FxFetch.Stale -> fetched
        }
}

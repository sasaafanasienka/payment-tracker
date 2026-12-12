---
title: 'Technical research: free FX rate API without a key'
type: 'technical'
topic: 'Free FX rates API callable without an API key for an Android subscription tracker'
decision: 'Which free, anonymously callable FX rates API payment-tracker should use as its single external network call — no account, no key, current rates only'
source: 'bmad-deep-recon standard run, 2026-12-12'
status: complete
preset: 'standard'
validation: 'normal'
created: '2026-12-12'
updated: '2026-12-12'
claims_verified: 12
claims_unverified: 2
---

# Technical research: free FX rate API without a key

**Decision this research serves:** Which free, anonymously callable FX rates API payment-tracker should use as its single external network call — no account, no key, current rates only.

## Executive summary

**Use Frankfurter v2** — `https://api.frankfurter.dev/v2/rates?base=BYN&quotes=USD,EUR,RUB` — as the one FX call, with a thin `FxRateSource` seam so `open.er-api.com` can take over if it ever fails.

Three findings drive that:

1. **Frankfurter passes every hard gate, including the one nobody else passes cleanly: BYN.** The v2 endpoint returns BYN as base and as quote (`USD→BYN 3.0231`, `BYN→USD 0.33079`), and BYN is listed as an active currency [2][3]. It is free for commercial use in paid products, needs no attribution, sets no quotas, and logs no IP addresses [1].
2. **The other keyless options each carry a defect the maintainer would later pay for.** `open.er-api.com` is a commercial vendor's loss-leader whose terms could not be read [5][7]; `fawazahmed0` is one individual's repo, unlicensed, last pushed 2025-07-29, and its own README tells integrators to build a mirror fallback [8][9]; NBRB and CBR are durable and official but publish only their own national currency, so every cross-rate needs triangulation the app must write itself [11][12].
3. **The single most dangerous fact is not any provider's quality — it is that Frankfurter ships two APIs with different currency universes, and the deprecated one fails silently.** On v1, `base=BYN` is a 404 and BYN requested as a *quote* is quietly dropped with HTTP 200 [4]. An agent or developer who copies the abundant `api.frankfurter.app/latest` tutorials gets a blank or stale converted amount with no error at all — the worst possible failure for a money screen.

Biggest caveat: **web search was unavailable for this entire run** (the search provider returned HTTP 402, insufficient balance). Everything here rests on direct HTTP probes of live endpoints, operator documentation, and GitHub API metadata. That is strong for endpoint facts and weak for one thing only — field reports of breakage in 2026. See Open questions.

## Dimension 1 — Candidate field and terms

The credible keyless field, verified by live unauthenticated calls on 2026-12-12:

| API | BYN | RUB | key | free & legal | cut |
|---|---|---|---|---|---|
| **Frankfurter v2** | yes [2] | yes [2] | none [1] | yes, commercial ok, no attribution [1] | — |
| open.er-api.com | yes 3.0333 [5] | yes 82.578 [5] | none | free yes; terms unread [7] | — |
| NBRB | native [11] | yes [11] | none | official; reuse terms unverified | — |
| CBR | yes 27.378 [12] | native [12] | none | official; reuse terms unverified | — |
| fawazahmed0 currency-api | yes, as base [8] | yes [8] | none | free yes; **no license at all** [9] | — |
| Frankfurter **v1** | **no** [4] | silently dropped [4] | none | — | superseded by v2 |
| NBP | no — 404 "Brak danych" [14] | yes | none | — | gate (a): BYN |
| exchangerate.host | — | — | **required** [13] | free tier non-commercial, 100 req/mo [13] | gates (b), (c) |

The precedent that matters for the field: **exchangerate.host moved from keyless to keyed** and now sits inside APILayer's suite alongside Fixer, currencylayer and coinlayer [13]. The date of that transition could not be verified this run. The surviving keyless doors are of exactly two kinds — a vendor's funnel (`open.er-api.com`, whose paid product is the same data [5]) and a gift (`Frankfurter`, `fawazahmed0`) — and both kinds can close.

## Dimension 2 — Integration reality

All five probes agree on semantics: **rate = units of quote per 1 base, mid-market or official reference, quoted for a date, not a live tick** [2][5][11][12]. A three-publisher cross-check confirms it: NBRB `USD 3.0228` ÷ CBR `USD 82.7937` = 0.036518, against CBR's own BYN leg `1/27.3780` = 0.036526.

| API | endpoint | base | payload | unknown/unsupported |
|---|---|---|---|---|
| Frankfurter v2 | `/v2/rates?base=&quotes=` | selectable | ~190 B filtered | **422 with a JSON message** [1] |
| open.er-api | `/v6/latest/{BASE}` | path | ~4.5 KB, 161 ccys | `result:"error"` (inferred, not probed) |
| fawazahmed0 | `/{code}.json` | path, lowercase | ~12 KB, ~600 keys [10] | likely 404 (inferred) |
| NBRB | `/exrates/rates?periodicity=0` | **BYN only** | ~5 KB | currency simply absent |
| CBR | `/XML_daily.asp` | **RUB only** | ~11 KB, cp1251 | currency absent |

Traps an integrator will actually hit:

- **Frankfurter v1 is a silent-wrong-number machine for BYN** [4]. v2 fails loudly with 422, v1 does not fail at all. This is the difference between a bug report and a support email from someone who under-budgeted their month.
- **NBRB `Cur_Scale` and CBR `<Nominal>` are not always 1** — AMD on NBRB is quoted per 1000, and forgetting the divisor yields 100× or 1000× errors that still look like plausible money [11][12].
- **CBR is windows-1251 with comma decimals and non-ISO dates**; `"53,7662".toDouble()` throws in every locale [12].
- **National-bank feeds give no cross-pairs.** A USD→EUR conversion through BYN is triangulation you write yourself, with compounding rounding — and because those are policy rates, ECB/NBRB implied EUR/USD sits about 0.6–0.7% away from the market feed [11][12].
- **"Date != today" is normal.** Every probe returned data dated 2026-12-12 on a Saturday; none 404'd. Treat a one-day-old rate as success, not failure.

## Dimension 3 — Durability and exit cost

| API | operated by | type | free-access history | longevity signal | 5-year risk |
|---|---|---|---|---|---|
| Frankfurter | Line of Flight (org since 2018) | small studio, open source | none evidenced; v1 kept "indefinitely" [1] | last push 2026-12-11, MIT, status page, Docker self-host [15] | low–medium |
| open.er-api | ExchangeRate-API | commercial vendor | none evidenced for this endpoint | daily updates; no public status or commit trail | medium |
| fawazahmed0 | one individual | personal project + CDNs | none evidenced | repo last push 2025-07-29, no license [9] | medium–high |
| NBRB | National Bank of Belarus | central bank | n/a | current | low shutdown, high geopolitical risk |
| CBR | Bank of Russia | central bank | n/a | current | low shutdown, high sanctions risk |

Frankfurter's anti-sunset posture is unusually explicit for a free service: v1 declared deprecated but permanent, a public status page, and an MIT-licensed Docker image [1][15]. That converts "the maintainer walks away" from an outage into a rebuild. The others have no such hatch: `open.er-api.com`'s keyless door is a funnel for a paid product [5], and `fawazahmed0`'s own README instructs you to build the fallback it knows it needs [8].

## Cross-dimension insights

1. **Coverage and failure semantics collide in exactly one place, and it is the place that matters.** Dimension 1 says Frankfurter now covers BYN; dimension 2 says the *deprecated* Frankfurter surface covers it silently not-at-all. Both are true, and the gap between them is where a shipped app quietly shows wrong money. Any decision here must name the version, not just the vendor.
2. **Durability and integration simplicity are inversely correlated in this field — with one exception.** Central banks are the most durable and the least convenient (no cross-rates, scaled units, encodings). Hobby projects are the most convenient and the least durable. Frankfurter is the only candidate that scores high on both, because it aggregates 112 official sources and normalizes them — it buys durability from banks and convenience from the software layer [1].
3. **The keyless door is closing industry-wide, so the pick should be judged by its exit, not only its entry.** The only keyless endpoint with a self-host escape hatch is Frankfurter [1][15], and that is worth more than a marginally cleaner JSON shape.

## Recommendations

**1. Call Frankfurter v2 as the primary source.**
`GET https://api.frankfurter.dev/v2/rates?base={base}&quotes={needed}` — filtered response of a few hundred bytes, no key, no quota, explicit 422 on a bad currency [1][2]. Confidence: high (primary probe plus primary docs).

**2. Never touch v1, and never write `api.frankfurter.app` into the app.**
v1 lacks BYN and omits it silently with HTTP 200 [4]. A one-line constant is the difference between an error and a wrong number. Confidence: high (probed both surfaces).

**3. Put the call behind a one-interface seam and make the fallback explicit.**
`interface FxRateSource { suspend fun rates(base: String, quotes: List<String>): FxSnapshot }` with `FrankfurterSource`, `OpenErApiSource`, `CachedSource`. Switch on HTTP error, empty result, or parse failure — never on "a better vendor appeared". Confidence: high; also the cheapest reversibility hedge available, since every candidate returns the same base-plus-rates shape.

**4. Add `open.er-api.com` as fallback #1 and NBRB as the BYN sanity check, not as a competitor.**
open.er-api is drop-in on shape [5]; NBRB is the BYN-native official series that can confirm or contradict a converted total [11]. Its unread terms are precisely why it is fallback and not primary. Confidence: medium — `open.er-api.com`'s terms (attribution, continuation) remain unverified [6][7].

**5. Cache by the rate's own date, not by request time.**
Every source returns an explicit `date`; store it, show it, and reuse the snapshot until the date changes. This satisfies the offline requirement, removes the "date != today" false alarm, and makes the app work with no network at all. Confidence: high [1][2].

**Weighted matrix** (5 = best; weights in the header):

| | licence clarity 25% | durability 25% | integration 20% | rate semantics 15% | privacy 15% | total |
|---|---|---|---|---|---|---|
| Frankfurter v2 | 5 | 4 | 5 | 4 | 5 | **4.60** |
| NBRB | 3 | 5 | 2 | 5 | 4 | **3.75** |
| open.er-api | 2 | 3 | 4 | 4 | 3 | **3.10** |
| fawazahmed0 | 1 | 2 | 3 | 3 | 3 | **2.25** |

**Runner-up and when it wins:** NBRB wins if the product later needs official Belarusian rates for compliance or tax display, or if the maintainer prefers zero third parties over convenience. **Strongest argument against the pick:** Frankfurter has no revenue model and no SLA [1]; a one-person studio can stop pushing, and the app then depends on a self-host the maintainer must actually remember to run.

## Open questions

- **Field reports of 2026 breakage on any of these five** — unanswerable this run, search was down (HTTP 402). Route: rerun Refresh with search restored, or check GitHub issues and status pages directly.
- **`open.er-api.com` terms of use** — page truncated on two fetches; attribution obligation and any "we may discontinue open access" clause remain unknown. Route: read `exchangerate-api.com/terms` fully in a browser.
- **Licence for `fawazahmed0/currency-api`** — no license file [9]; unlicensed redistribution is a real constraint if it is ever a fallback. Route: ask the maintainer, or use it only as a dev-time mirror.
- **Reuse terms for NBRB and CBR feeds** — unverified for both; using a central bank's numbers in a commercial app needs a proper read of their publication terms.
- **Do `cbr.ru` and `api.nbrb.by` reject non-browser User-Agents from mobile or datacenter IPs?** Untested, and it is the one remaining integration risk for a Minsk/Moscow user base.
- **The exact date `exchangerate.host` went keyed** — believed ~2023, but that is recollection, not evidence; the dated announcement was unreachable.

## Source appendix

| # | Supports | Publisher | Pub date | Accessed | Confidence |
|---|---|---|---|---|---|
| [1] | free/legal/attribution/quota/privacy terms, v1-forever, 219 currencies, 422 errors | [frankfurter.dev](https://frankfurter.dev/) — Line of Flight | undated page | 2026-12-12 | high |
| [2] | v2 serves BYN as base and quote | [api.frankfurter.dev/v2/rates?base=BYN](https://api.frankfurter.dev/v2/rates?base=BYN&quotes=USD,EUR,RUB) | 2026-12-12 | 2026-12-12 | high |
| [3] | BYN active in v2 currency list | [api.frankfurter.dev/v2/currencies](https://api.frankfurter.dev/v2/currencies) | 2026-12-12 | 2026-12-12 | high |
| [4] | v1 lacks BYN; silent drop as quote | [api.frankfurter.dev/v1/latest?base=BYN](https://api.frankfurter.dev/v1/latest?base=BYN&symbols=RUB,USD,EUR) | 2026-12-12 | 2026-12-12 | high |
| [5] | keyless snapshot, BYN/RUB/EUR values, 161 currencies | [open.er-api.com/v6/latest/USD](https://open.er-api.com/v6/latest/USD) | 2026-12-12 | 2026-12-12 | high |
| [6] | operator documents the open endpoint as keyless | [exchangerate-api.com/docs/free](https://www.exchangerate-api.com/docs/free) | undated | 2026-12-12 | medium |
| [7] | terms of use — **unread, truncated** | [exchangerate-api.com/terms](https://www.exchangerate-api.com/terms) | undated | 2026-12-12 | low |
| [8] | free, no rate limits, mirror-fallback warning, BYN base works | [fawazahmed0 README](https://raw.githubusercontent.com/fawazahmed0/exchange-api/main/README.md) | undated | 2026-12-12 | high |
| [9] | individual maintainer, no license, last push 2025-07-29 | [GitHub API: fawazahmed0/currency-api](https://api.github.com/repos/fawazahmed0/currency-api) | 2026-12 | 2026-12-12 | high |
| [10] | ~12 KB full payload, mutable `@latest`, crypto/obsolete keys | [jsDelivr usd.json](https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/usd.json) | 2026-12-11 | 2026-12-12 | high |
| [11] | BYN-native keyless JSON, Cur_Scale, USD 3.0228 | [api.nbrb.by/exrates/rates](https://api.nbrb.by/exrates/rates?periodicity=0) | 2026-12-12 | 2026-12-12 | high |
| [12] | RUB-native cp1251 XML, Nominal/VunitRate, BYN 27.378 | [cbr.ru/scripts/XML_daily.asp](https://www.cbr.ru/scripts/XML_daily.asp) | 2026-12-12 | 2026-12-12 | high |
| [13] | key-gated, 100 req/mo free, APILayer suite | [exchangerate.host/pricing](https://exchangerate.host/pricing) | ©2026 | 2026-12-12 | high |
| [14] | no BYN — 404 "Brak danych" | [api.nbp.pl BYN](https://api.nbp.pl/api/exchangerates/rates/A/BYN/?format=json) | — | 2026-12-12 | high |
| [15] | MIT, org-owned since 2018, last push 2026-12-11 | [GitHub API: lineofflight/frankfurter](https://api.github.com/repos/lineofflight/frankfurter) | 2026-12 | 2026-12-12 | high |

## Staleness map

Computed from the claims ledger with the technical pack's windows (terms/coverage/availability/endpoint/limits 6 months, longevity/semantics 12 months): **nothing is stale today; the earliest re-check is 2027-06-01.**

Re-check first, in this order — they age fastest and a change in any one invalidates the pick:

- Frankfurter's terms and keyless access (2027-06-01). If the FAQ stops saying "no key" or "free for commercial use", the decision reopens.
- `open.er-api.com` availability and terms (2027-06-01).
- `exchangerate.host` status as the precedent case (2027-06-01).
- NBRB/CBR coverage and reuse terms (2027-06-01).
- Operator durability facts for Frankfurter and `fawazahmed0` (2027-12-01).

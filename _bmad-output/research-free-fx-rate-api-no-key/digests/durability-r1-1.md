# Digest — Durability, backing and exit cost (round 1, assistant 3)
_Research assistant fx-durability, returned 2026-12-12. Raw digest as returned; lead corrections appended._

## Findings

- Frankfurter's public API is keyless, has **no quotas**, permits commercial use, and requires no attribution; it offers no SLA and tells production users to cache. — source: https://frankfurter.dev/ (frankfurter.dev, undated page, accessed 2026-12-12), confidence: high, class: backing
- Operated by **Line of Flight** (site footer "© 2018–2026", a one-person-studio-scale GitHub *organization* `lineofflight`). Repo created 2018-03-08, last push 2026-12-11, MIT, 2.2k stars, 2 open issues. — sources: https://frankfurter.dev/ and https://api.github.com/repos/lineofflight/frankfurter (accessed 2026-12-12), confidence: high, class: longevity
- Frankfurter migrated v1→v2 while stating v1 is "deprecated… but remains available indefinitely", publishes a status page (frankfurter.instatus.com), and ships a Docker self-host path — strong anti-sunset signals. — source: https://frankfurter.dev/, confidence: high, class: longevity
- `open.er-api.com` answered anonymously just now: `base_code` + `rates` map (161 currencies), last update 2026-12-12 00:02 UTC, `provider: exchangerate-api.com`, `time_eol_unix: 0`. — source: https://open.er-api.com/v6/latest/USD (accessed 2026-12-12), confidence: high, class: exit
- ExchangeRate-API's corporate identity, funding, and any commitment to keep the keyless endpoint are **not evidenced** (terms page truncated at fetch). It is a commercial vendor whose paid product is the same data. — source: https://www.exchangerate-api.com/terms (truncated, accessed 2026-12-12), confidence: low, class: backing
- `fawazahmed0` is a GitHub **User** account (individual, id 20347013); repo created 2024-03-03, last push 2025-07-29, 95 stars, 0 open issues, no license, not archived; the CDN endpoint is live with data dated 2026-12-11 (daily cadence). Repo push date lags the data, so publishing likely happens off-repo. — sources: https://api.github.com/repos/fawazahmed0/currency-api and https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/usd.json (accessed 2026-12-12), confidence: high (facts), class: longevity
- NBRB is the official Belarusian central bank; it publishes BYN rates including USD 3.0228 and EUR 3.2848. Implied EUR/USD = 1.0867. — source: https://api.nbrb.by/exrates/rates?periodicity=0 (accessed 2026-12-12), confidence: high, class: backing
- CBR publishes RUB rates (USD 82.7937, EUR 89.8726) in windows-1251 XML. Implied EUR/USD = 1.0855 vs 1.0793 from the market feed — **~0.6% off**; NBRB is ~0.7% off. Cross-rates derived from a national bank are arithmetically possible (two published rates) but are policy rates, not market rates. — source: https://www.cbr.ru/scripts/XML_daily.asp (accessed 2026-12-12), confidence: high, class: backing

## Provider risk table

| API | operated by | type | history of closing free access | activity/longevity signal | 5-year risk |
|---|---|---|---|---|---|
| Frankfurter | Line of Flight (org, since 2018) | independent small studio, open source | none evidenced; v1 kept indefinitely | pushes 2026-12-11; 8-yr history; status page; self-host | Low–medium (no visible revenue model, but MIT self-host caps damage) |
| open.er-api.com | ExchangeRate-API | commercial vendor, keyless loss-leader | none evidenced for this endpoint; keyed paid tier exists | daily updates; live 2026-12-12; no public status/commit trail found | Medium (free endpoint is a funnel for the paid product) |
| fawazahmed0 currency-api | Fawaz Ahmed (individual) | individual + CDN mirror | none evidenced | data live daily; repo last push 2025-07-29; no license; single maintainer | Medium–high (abandonment SPOF) but trivially forkable |
| NBRB | National Bank of Belarus | central bank | n/a (official publication) | official, current | Low shutdown risk, high geopolitical/semantic risk |
| CBR.ru | Central Bank of Russia | central bank | n/a | official, current | Low shutdown risk, high sanctions/semantic risk |

## Precedent: free tier → keyed

- **exchangerate.host** — now requires an API key: free tier is 100 requests/month, paid from $14.99/mo, and the site is branded as an **APILayer GmbH (Vienna)** product alongside Fixer, currencylayer, and coinlayer. — source: https://exchangerate.host/ (accessed 2026-12-12). The *date* of the keyless→keyed transition is **not verified in this run**; my recollection that it happened around 2023 is a belief, not evidence.
- Consolidation pattern evidenced on that same page: APILayer markets a unified suite absorbing formerly independent FX APIs — this is the concrete precedent for "free keyless endpoint becomes a paid acquisition channel".

## Leads worth chasing

- `blog.apilayer.com` (fetch failed on cross-origin redirect) — likely holds the dated exchangerate.host announcement.
- Wayback Machine CDX for exchangerate.host 2022–2023 (429 on this run) to date the key requirement.
- ExchangeRate-API `/docs/free` and `/terms` full text — attribution obligation and any "we may discontinue open access" clause.
- fawazahmed0's npm publish history / other repos (repo pushes lag data → find the real pipeline).

## What I looked for and could not find

No dated primary announcement for any free-tier closure this run (search backend returned HTTP 402 billing error; Wayback 429; APILayer blog blocked). No evidence of Frankfurter's funding or of any ExchangeRate-API legal entity. No commit-graph data for fawazahmed0 beyond repo metadata. Two-source confirmation therefore exists only for operator identities (site + GitHub), not for terms changes.

## Lead corrections (2026-12-12)

- The Frankfurter terms cited above were independently re-read at the primary source and hold: "Is the API free for commercial use? Yes, including in paid products"; "Do I need to credit Frankfurter? No, but it's appreciated"; "There are no quotas… rate-limited to prevent abuse"; "The API doesn't collect or log personal data, IP addresses, or request URLs"; "requests qualify as Data Not Collected under Apple and Google Play guidelines". This last point matters disproportionately for a local-only app: the FX call does not force a privacy-label disclosure.
- Risk for fawazahmed0 stands and is corroborated by its own README, which instructs integrators to implement a mirror fallback.

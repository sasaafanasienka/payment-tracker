---
topic: Free FX rates API callable without an API key
type: technical
decision: Pick the anonymous free FX API for payment-tracker
preset: standard
created: 2026-12-12T16:43
---

- (decision) Plan approved: technical/select, 3 dimensions (candidate field+terms, integration reality, durability+exit), breadth-first, 3 subagents, 8 sources/dimension, depth 2, validation normal
- (decision) Requirements agreed: no API key/account at all; BYN+RUB+USD+EUR; current rates only, no historical; daily freshness; free and legal for shipped Android app
- (decision) Consequence of no-key gate: keyed free tiers (exchangerate.host, currencyapi.com, exchangerate-api.com, Fixer) are cut at screening regardless of quality
- (source) batch1: frankfurter.dev docs+FAQ, api.frankfurter.dev v2/rates probes (base=BYN, USD->BYN), v2/currencies, v1 BYN 404 probe
- (source) batch2: open.er-api.com/v6/latest/USD probe, exchangerate-api.com/docs/free, exchangerate-api.com/terms (truncated)
- (source) batch3: fawazahmed0 README + GitHub repo metadata + jsDelivr endpoint, api.nbrb.by/exrates, cbr.ru XML_daily, api.nbp.pl BYN 404, exchangerate.host pricing
- (claim) ref=[1] status=verified class=terms pub=2026-12 — Frankfurter is free for commercial use in paid products, requires no attribution, sets no quotas, and logs no IPs
- (claim) ref=[2] status=verified class=coverage pub=2026-12 — Frankfurter v2 serves BYN as base and quote (USD->BYN 3.0231, BYN->USD 0.33079)
- (claim) ref=[3] status=verified class=coverage pub=2026-12 — BYN is an active currency in Frankfurter v2 /currencies (iso 933, start 2016-07-01)
- (claim) ref=[4] status=verified class=coverage pub=2026-12 — Frankfurter v1 lacks BYN entirely: base=BYN returns 404, and as a quote it is silently dropped with HTTP 200
- (claim) ref=[5] status=verified class=availability pub=2026-12 — open.er-api.com answers anonymously with BYN 3.0333, RUB 82.578, EUR 0.9265 in one daily snapshot
- (claim) ref=[8] status=verified class=reliability pub=2026-12 — fawazahmed0 README itself instructs integrators to add a jsDelivr->pages.dev fallback
- (claim) ref=[9] status=verified class=longevity pub=2026-12 — fawazahmed0 currency-api is a single individual's repo, last push 2025-07-29, no license file
- (claim) ref=[11] status=verified class=coverage pub=2026-12 — NBRB api.nbrb.by returns keyless JSON, BYN-native, USD 3.0228 EUR 3.2848, scaled per Cur_Scale
- (claim) ref=[12] status=verified class=coverage pub=2026-12 — CBR XML_daily is keyless, RUB-native, cp1251, carries BYN 27.378
- (claim) ref=[13] status=verified class=availability pub=2026-12 — exchangerate.host is now key-gated (free tier 100 req/mo, non-commercial) under APILayer
- (claim) ref=[14] status=verified class=coverage pub=2026-12 — NBP publishes no BYN (404 Brak danych)
- (claim) ref=[15] status=verified class=longevity pub=2026-12 — Frankfurter is MIT, org-owned since 2018, last push 2026-12-11, with status page and Docker self-host
- (claim) ref=[6] status=unverified class=terms pub=2026-12 — open.er-api.com is documented by its operator as keyless; no independent confirmation, terms unread
- (claim) ref=[7] status=unverified class=terms pub=2026-12 — ExchangeRate-API terms of use could not be read (page truncated); attribution and continuation clauses unknown
- (event) Report assembled: Frankfurter v2 selected (4.60 weighted), NBRB runner-up (3.75); 12 verified / 2 unverified claims; citation check clean
- (event) Contradiction resolved by lead probe: fx-field claimed Frankfurter lacks BYN (true of v1 only); v2 returns BYN as base and quote
- (event) Caveat carried into report: web_search unavailable all run (HTTP 402), so reliability field reports are absent by construction

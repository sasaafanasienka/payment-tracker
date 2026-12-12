# Digest — Candidate field and terms (round 1, assistant 1)
_Research assistant fx-field, returned 2026-12-12. Raw digest as returned; lead corrections appended at the end._

## Findings

- **open.er-api.com works with no key.** Live call returned HTTP 200 with no credentials and a full USD-based table including `BYN 3.033291`, `RUB 82.578154`, `EUR 0.926505`; payload timestamps `2026-12-12 00:02 UTC` → `2026-12-13` (daily). — source: https://open.er-api.com/v6/latest/USD (ExchangeRate-API, accessed 2026-12-12), confidence: high, class: availability+coverage+format
- **Same operator documents the open endpoint as keyless**: page title "Open Access, No Key Required". This is operator-published, not an independent second party. — source: https://www.exchangerate-api.com/docs/free (ExchangeRate-API, accessed 2026-12-12), confidence: high (behaviour) / medium (terms), class: availability
- **fawazahmed0 currency-api serves BYN as base**: `byn.json` 200 with `usd 0.33008757`, `eur 0.30556258`, `rub 27.33470011`, dated `2026-12-11`. README: free, "No Rate limits", 200+ currencies, daily updates, jsDelivr + Cloudflare Pages fallback. — sources: https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/byn.json and https://raw.githubusercontent.com/fawazahmed0/exchange-api/main/README.md (accessed 2026-12-12), confidence: high (availability/coverage), low (licence), class: availability+coverage
- **CBR.ru XML is keyless and carries BYN**: HTTP 200, `Date="12.12.2026"`, `BYN 27,3780`, `USD 82,7937`, `EUR 89,8726`, windows-1251 XML. No key, no account. — source: https://www.cbr.ru/scripts/XML_daily.asp (Bank of Russia, accessed 2026-12-12), confidence: high (availability/coverage), low (reuse terms), class: availability+coverage+format
- **Frankfurter has no BYN**: `base=BYN` → HTTP 404. Since Frankfurter republishes ECB reference rates, the ECB-derived set lacks BYN. — source: https://api.frankfurter.dev/v1/latest?base=BYN&symbols=RUB,USD,EUR (accessed 2026-12-12), confidence: high, class: coverage
- **NBP has no BYN**: `/exchangerates/rates/A/BYN/` → 404 "Brak danych". — source: https://api.nbp.pl/api/exchangerates/rates/A/BYN/?format=json (NBP, accessed 2026-12-12), confidence: high, class: coverage
- **exchangerate.host is now key-gated**: APILayer product; free tier is 100 req/mo, non-commercial, behind "Get Free API Key". — source: https://exchangerate.host/pricing (APILayer, ©2026, accessed 2026-12-12), confidence: high, class: availability+terms

## Finalist table
| API | base/quote support | BYN? | RUB? | key? | free & legal? | notes |
|---|---|---|---|---|---|---|
| open.er-api.com | USD base verified; BYN/RUB/EUR as quotes | yes (3.0333) | yes (82.58) | no | free yes; terms not fully read | 160+ ccys, daily 00:00Z; cache once/day |
| fawazahmed0 currency-api | any base; BYN base verified | yes | yes | no | free yes; **licence unstated** | 200+ ccys, daily, two mirrors; community-sourced values |
| CBR.ru XML | RUB base only | yes (27.378) | base | no | free yes; reuse terms unverified | official rates, windows-1251 XML, business days |
| NBRB (api.nbrb.by) | BYN base expected | unverified | unverified | unverified | unverified | not a finalist — see below |

## Cuts
- **Frankfurter** — gate (a): BYN 404 (api.frankfurter.dev).
- **NBP** — gate (a): BYN 404 (api.nbp.pl).
- **ECB reference rates** — gate (a) by proxy: the ECB-derived Frankfurter set has no BYN; ECB direct page not fetched.
- **exchangerate.host** — gates (b) and (c): key required; free tier non-commercial.
- **NBRB** — not cut on merit but **excluded for lack of evidence**: two fetches of `api.nbrb.by/API/ExRates/...` failed with "unsupported content type", so I could not verify keyless access or coverage. Do not ship on hearsay.

## Leads worth chasing
- **NBRB by hand** (browser/curl): a BYN-native keyless JSON feed would be the most semantically correct source and a natural fourth finalist.
- **exchangerate-api.com/terms** and **currency-api licence file**: the two open questions that actually gate shipping are attribution/rate-cap language and a stated licence.
- **currencyapi.com, Fixer, OpenExchangeRates**: presumed keyed, but I spent no source verifying that today — verify before citing as cuts.

## What I looked for and could not find
- An independent (non-operator) confirmation of any "no key" claim; every keyless finding rests on a live unauthenticated response or the operator's own docs.
- Any explicit licence or ToS for fawazahmed0 currency-api, and any reuse terms for CBR/NBRB.
- Documented rate limits/attribution requirements for the open.er-api.com endpoint (docs page truncated before that section).
- A working NBRB response through this fetcher.

## Lead corrections (2026-12-12, after independent probe)

- **OVERTURNED — "Frankfurter has no BYN".** False as stated: it is true of **v1 only**. The probe above used `/v1/latest?base=BYN` (the deprecated ECB-backed surface). `/v2/rates?base=BYN&quotes=USD,EUR,RUB` returns HTTP 200 with `0.33079 USD`, `0.30566 EUR`, `27.307 RUB`, and `BYN` appears in `/v2/currencies` as `{"iso_code":"BYN","iso_numeric":"933","name":"Belarusian Ruble","type":"currency","start_date":"2016-07-01","end_date":"2026-12-12"}`. Frankfurter therefore returns to the field as a **finalist**, and the cut recorded above is withdrawn.
- **NBRB is reachable** — `https://api.nbrb.by/exrates/rates?periodicity=0` returned JSON (USD 3.0228, EUR 3.2848). The "unsupported content type" failure was a fetcher artifact, not an API property. Coverage of BYN is native; RUB is also published.
- **Consequence for the screen:** the by-BYN cut list shrinks to NBP and ECB-direct. Frankfurter v2 and NBRB join open.er-api.com and fawazahmed0 as keyless BYN-capable candidates.

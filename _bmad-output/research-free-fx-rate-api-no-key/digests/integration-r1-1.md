# Digest — Integration reality (round 1, assistant 1)
_Research assistant fx-integration, returned 2026-12-12. Raw digest as returned; lead edits only in the appended Lead notes._

## Findings

- **Frankfurter now has two live versions with different currency universes.** v2 is the documented API (`/v2/rates`, param `quotes`, 219 currencies + 39 assets from 112 central banks); v1 is "deprecated in favor of v2, but remains available indefinitely" — source: https://frankfurter.dev/ (Line of Flight, accessed 2026-12-12), confidence: high, class: endpoint
- **v1 silently drops unsupported currencies, v2 fails loudly.** Probed `v1/latest?base=USD&symbols=EUR,GBP,JPY,BYN,RUB` → HTTP 200 with only EUR/GBP/JPY (BYN, RUB gone, no warning). Probed `v2/rates?base=USD&quotes=EUR,BYN,RUB,XXX` → HTTP 422 `{"status":422,"message":"invalid currency: XXX"}`. This is the single most important integration fact of the set — v1 would have rendered a wrong/blank conversion with no error. confidence: high, class: semantics
- **v2 carries BYN and RUB, v1 (ECB-only) does not.** `v2/rates?base=USD&quotes=EUR,BYN,RUB` → `[{"date":"2026-12-12","base":"USD","quote":"BYN","rate":3.0231},{...EUR 0.92404},{...RUB 82.55}]` — 190-byte array of flat objects. confidence: high, class: endpoint
- **Rates are mid-market, quote-per-1-base, no quotas, Cloudflare-fronted, no IP logging.** FAQ states "The API returns middle rates"; "There are no quotas… rate-limited to prevent abuse"; "no SLA"; requests "qualify as Data Not Collected under Apple and Google Play guidelines" — source: https://frankfurter.dev/ (accessed 2026-12-12), confidence: high, class: limits
- **open.er-api.com returns one ~4.5 KB daily snapshot, base selectable by path.** `GET /v6/latest/USD` → `{result, provider, time_last_update_utc:"Sat, 12 Dec 2026 00:02:32 +0000", time_next_update_utc, time_eol_unix:0, base_code, rates{≈160}}`, includes BYN 3.0333 and RUB 82.578. Confidence: high (probe), class: endpoint
- **open.er-api rates are exchangerate-api's blended market rates, not official central-bank rates** — BYN 3.033291 vs NBRB official 3.0228 (~0.3% apart). confidence: medium, class: semantics
- **fawazahmed0 documents its own fragility.** README carries a **Warning** to implement a jsdelivr→`currency-api.pages.dev` fallback and links issue #90 — source: https://raw.githubusercontent.com/fawazahmed0/exchange-api/main/README.md (accessed 2026-12-12), confidence: high (that the warning exists), class: reliability
- **fawazahmed0 responses are large and `@latest` is mutable.** `@latest/v1/currencies/usd.json` returned ~600 keys (crypto, metals, obsolete codes like BYR/ZMK) ≈ 12 KB, `"date":"2026-12-11"` — one day staler than CBR/NBRB/Frankfurter-v2. Date-pinned `@2026-12-11/...` URLs are immutable; `.min.json` available. confidence: high, class: endpoint
- **NBRB fixes the base to BYN and scales per currency.** `GET /exrates/rates?periodicity=0` → 31 objects `{Cur_ID, Cur_Code, Date:"2026-12-12T00:00:00", Cur_Abbreviation, Cur_Scale, Cur_Name(RU), Cur_OfficialRate}`, ~5 KB. `Cur_Scale` is 1/10/100/1000/100000: AMD is 8.4255 **per 1000 AMD**. confidence: high, class: semantics
- **Cross-check confirms everyone is quote-per-1-base.** NBRB USD 3.0228 ÷ CBR USD 82.7937 = 0.036518; CBR's own BYN leg 1/27.3780 = 0.036526. Three independent publishers agree. confidence: high, class: semantics
- **CBR XML has four parser traps.** windows-1251 declaration, `Date="12.12.2026"` (non-ISO), comma decimals (`53,7662`), and `<Nominal>` scaling with `VunitRate` spared as the per-1-unit field; IRR `VunitRate` is `4,14341E-05` (comma **and** exponent). ~11 KB. confidence: high, class: semantics

## Integration table

| API | endpoint pattern | base selectable? | format+size | rate semantics | failure on unknown pair | key/UA? |
|---|---|---|---|---|---|---|
| Frankfurter v2 | `/v2/rates?base=&quotes=` | yes | JSON array, ~190 B filtered | mid, quote/1 base | HTTP 422 JSON message | no/no |
| Frankfurter v1 | `/v1/latest?base=&symbols=` | yes | JSON object, ~200 B | mid, quote/1 base | **200 + silent drop** | no/no |
| open.er-api | `/v6/latest/{BASE}` | yes (path) | JSON object, ~4.5 KB | market blend, quote/1 base | `result:"error"` (unverified) | no/no |
| fawazahmed0 | `@jsdelivr/v1/currencies/{code}.json` | yes (path, lowercase) | JSON, ~12 KB full | quote/1 base | unknown code → likely 404 (unverified) | no/no |
| NBRB | `/exrates/rates?periodicity=0` | **no, BYN-fixed** | JSON array, ~5 KB | official, BYN/Cur_Scale | currency simply absent | no/no |
| CBR | `/scripts/XML_daily.asp` | **no, RUB-fixed** | XML cp1251, ~11 KB | official, RUB/Nominal | currency absent | no/no |

## Traps an integrator will hit

1. Copying a tutorial's `api.frankfurter.app/latest` — an older host/shape; the live docs are `api.frankfurter.dev` and v2. If BYN matters, v1 is disqualifying: it returns HTTP 200 and *omits* the currency, so you show a stale or blank converted amount instead of an error.
2. `Cur_Scale` (NBRB) and `<Nominal>` (CBR) are not always 1 — forgetting the divisor gives 100× or 1000× errors that look plausible.
3. CBR: `"53,7662".toDouble()` throws in every locale; do a `,`→`.` replace before parsing, and decode bytes as windows-1251.
4. NBRB/CBR give no cross-pairs — a USD→EUR conversion needs a BYN or RUB leg through a triangulation you write yourself, and errors compound.
5. Weekend/holiday: all five returned data dated Sat 2026-12-12 (Frankfurter v1 stopped at Fri 2026-12-11); none 404'd. Do not treat "date != today" as failure — treat it as the normal case.
6. `@latest` on fawazahmed0 is mutable: cache keyed by the returned `date`, never by request time.

## Leads worth chasing

- fawazahmed0 issue #90 (fallback mechanism) and recent CI status on `run.yml` — is `latest` currently publishing daily?
- Frankfurter status page (frankfurter.instatus.com) and CHANGELOG for the v1→v2 cutover date and any 2026 breakage.
- Whether cbr.ru/nbrb.by reject empty or non-browser User-Agents from mobile/datacenter IPs — untested; the only real remaining risk for a Moscow/Minsk user base.

## What I looked for and could not find

`web_search` failed for the whole run (provider returned HTTP 402, insufficient balance), so **no** GitHub-issue, StackOverflow, or forum reliability evidence was retrievable beyond README/docs text. Consequently: open.er-api's terms and rate limits (docs page truncated) are unverified; unknown-base/unknown-code behavior for open.er-api and fawazahmed0 is inferred, not probed; and the two-independent-source rule is unmet for most endpoint claims — what I have instead is primary probes plus operator docs. That is my main caveat: pick Frankfurter **v2** on the strength of its explicit 422 and no-quota/no-log statements, but have someone with search access confirm no 2026 breakage reports and CBR/NBRB UA behavior before shipping.

## Lead notes

- Search availability caveat confirmed independently by the lead on 2026-12-12; see `claims.md` event entry.
- Everything in the integration table rests on direct HTTP probes of live endpoints plus operator docs — for this dimension that is stronger than secondary reporting, but it means reliability/forum evidence is genuinely absent, not merely thin.

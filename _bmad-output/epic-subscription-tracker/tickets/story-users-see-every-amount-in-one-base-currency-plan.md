---
title: 'Story 3 — Users see every amount in one base currency'
type: feature
ticket: '3'
created: '2026-12-12'
status: built
baseline_revision: '5045b4835321dd66d5ed071363b04872087bf20c'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: []
review_loop_iteration: 0
context: ['AGENTS.md', 'DESIGN.md', '_bmad-output/design/key-screens.html', '_bmad-output/research-free-fx-rate-api-no-key/research-free-fx-rate-api-no-key.md', '_bmad-output/epic-subscription-tracker/tickets/story-users-see-every-amount-in-one-base-currency.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** REQ-25, REQ-26, REQ-27, REQ-28, REQ-29, REQ-30, REQ-31, REQ-32, REQ-33, REQ-34; INV-1, INV-2, INV-4, INV-5, INV-6, INV-7; OKR-1

**Problem:** The calendar and the list answer in as many currencies as the user pays in, so a Russian-ruble payer with USD and RUB subscriptions cannot read one monthly figure. Nothing in the app has ever made a network call or stored a rate.

**Approach:** A base currency chosen in a new Настройки tab (device currency until one is saved), one Frankfurter v2 request behind an `FxRateSource` seam with a dated `SharedPreferences` cache, `BigDecimal` conversion into base minor units, and additive display: converted figures beside untouched originals on the month hero, the list rows and the day detail, with the rate date and an offline path that never blocks a frame.

## Boundaries & Constraints

**Always:** INV-7 — only `https://api.frankfurter.dev/v2/rates`, never `api.frankfurter.app` and never a `/v1/` path (v1 drops BYN with HTTP 200); INV-6 — that request is the app's only network call, so one client class and one URL constant; INV-5 — every rate stored with the response's own `date`, a snapshot dated today reused with no request; INV-4 — a missing rate hides only the converted figure; INV-2/INV-1 — the original amount and currency stay on screen and in storage, conversion is derived, integer minor units, no `Float`/`Double`; INV-8 — nothing but the rate request leaves the device.

**Never:** export and import (story 4); editing or deleting subscriptions; categories, reminders, search, filter chips, the Отчёты tab; a second FX host (`open.er-api.com`, NBRB) — the epic and `AGENTS.md` forbid it, so the seam carries only the dated cache as fallback; a Room schema change or a migration; a retry loop; a network call on the main thread; a conversion that replaces the original.

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| REQ-25 | HAPPY_PATH | User picks BYN in Настройки, app restarted | BYN is the base everywhere a converted figure appears | No error expected |
| REQ-26 | HAPPY_PATH | Base BYN, payments in USD and RUB | One `GET …/v2/rates?base=BYN&quotes=RUB,USD` | No error expected |
| REQ-27 | HAPPY_PATH | 200 dated 2026-12-12 | Snapshot stored with that date; no second request that day | No error expected |
| REQ-28 | HAPPY_PATH | Airplane mode, cache dated yesterday | Converted totals from cache, old date shown | Failure is quiet, cache used |
| REQ-29 | ERROR_CASE | Payment currency absent from the snapshot | Original amount and currency shown, no converted figure | No crash, no blank |
| REQ-30 | HAPPY_PATH | Base BYN, 13.99 USD + 399.00 RUB in a month | `42,29 BYN` primary with `13,99 USD` beside it | No error expected |
| REQ-31 | ERROR_CASE | Endpoint answers 500 or 422 | Cached rates kept, last rate date shown, message reported | Failure surfaced in Настройки |
| REQ-32 | HAPPY_PATH | Tap "Обновить" | Exactly one request; the resulting rate date reported | Failure reason reported |
| REQ-33 | HAPPY_PATH | BYN payment with base BYN | Amount shown once, no conversion | No error expected |
| REQ-34 | HAPPY_PATH | Fresh install, nothing saved | Base equals the device currency | No error expected |
| INV-7 | EDGE | A 200 whose rows omit a requested quote | Treated as an error, never a partial snapshot (the v1 silent drop) | Error, cache kept |
| EDGE | EDGE | 13.99 USD at 0.33079 USD per BYN | 4229 BYN minor units; half a minor unit rounds HALF_UP | No error expected |

</frozen-after-approval>

## Code Map

Reuse, do not restructure: `domain/Money.kt` (`formatAmount`, `formatWithCurrency` — the one money format, now with the Russian comma; `fractionDigits`), `domain/CurrencyCatalog.kt` (`options()`, `defaultCurrencyCode()`), `domain/Subscription.kt`, `domain/MonthTotals.kt` (`MoneyTotal`, `Totals.byCurrency`), `domain/MonthCalendar.kt` (`CalendarMonthModel.totals/annualTotals`, `CalendarDay.totals`), `data/SubscriptionRepository.kt`, `ui/components/{LedgerComponents,LedgerIcons,LedgerBottomNav}.kt`, `ui/theme/*`, `ui/RussianDates.kt`, `PaymentTrackerApplication.kt` (`AppContainer`), `ui/PaymentTrackerApp.kt`.

New: `domain/FxSnapshot.kt` (`FxRate`, `FxSnapshot`, conversion), `domain/DisplayedMoney.kt` (`MoneyLine`, `MonthMoney`), `data/fx/{FxRateSource,FrankfurterFxSource,FxSnapshotCache,CachedFxRateSource,FxRatesRepository}.kt`, `data/settings/SettingsRepository.kt`, `ui/settings/{SettingsScreen,SettingsViewModel}.kt`, tests under `app/src/test/java/com/diy/paymenttracker/{domain,data,ui}`.

Do not change: `SubscriptionEntity`, `SubscriptionDao`, `AppDatabase` (version 1, `app/schemas/**/1.json` untouched), `SubscriptionDraft`, `PaymentSchedule`, `MonthCalendar`'s occurrence arithmetic, the form's validation.

## Tasks & Acceptance

**Execution:**
- [x] `domain/FxSnapshot.kt` — dated rate rows, `BigDecimal` conversion into base minor units with HALF_UP — REQ-27, INV-1, INV-5
- [x] `domain/DisplayedMoney.kt` — one money line (primary + original beside it), a month total in base only when every currency converts — REQ-29, REQ-30, REQ-33, INV-2, INV-4
- [x] `domain/Money.kt` — decimal comma in `formatAmount`/`formatWithCurrency` — the design's `352,99 USD`
- [x] `data/fx/FxRateSource.kt`, `data/fx/FrankfurterFxSource.kt` — the seam, the single v2 constant, `HttpURLConnection`, 422 message mapping, silent-drop guard — REQ-26, INV-6, INV-7
- [x] `data/fx/FxSnapshotCache.kt`, `data/fx/CachedFxRateSource.kt` — dated per-base cache behind the seam — REQ-27, REQ-28, REQ-31
- [x] `data/settings/SettingsRepository.kt` — base currency in `SharedPreferences`, device currency until saved — REQ-25, REQ-34
- [x] `data/fx/FxRatesRepository.kt` — cached state first, one in-flight request, today's snapshot skips the call, refresh forces one — REQ-27, REQ-28, REQ-32, REQ-31
- [x] `ui/settings/SettingsScreen.kt`, `ui/settings/SettingsViewModel.kt` — base-currency row and picker, rate date, "Обновить" — REQ-25, REQ-31, REQ-32
- [x] `ui/calendar/CalendarScreen.kt`, `ui/calendar/CalendarViewModel.kt` — base hero total above the per-currency originals, converted day total, rate date — REQ-28, REQ-30
- [x] `ui/list/SubscriptionsScreen.kt` — converted amount with the original beneath — REQ-30, REQ-33
- [x] `ui/components/LedgerBottomNav.kt`, `ui/PaymentTrackerApp.kt`, `PaymentTrackerApplication.kt` — a third tab and the wiring — REQ-25 front door
- [x] `src/main/AndroidManifest.xml` — `INTERNET`, `allowBackup="false"` kept — REQ-26
- [x] `app/src/test/**` — the matrix rows, the arithmetic, the client against a local stub server, the offline path — every row

**Acceptance Criteria:**
- REQ-25: WHEN the user picks a base currency, the system shall persist it and use it for every converted total.
- REQ-26: WHEN rates are needed, the system shall issue one request to `https://api.frankfurter.dev/v2/rates` carrying the base and the needed quotes.
- REQ-27: WHEN a response arrives, the system shall store each rate with the response's date and make no request while that date is today.
- REQ-28: IF the network is unavailable, THEN the system shall convert from the cache and show the cached date.
- REQ-29: IF a currency has no rate, THEN the system shall render its original amount and currency and omit only the converted value.
- REQ-30: WHEN a payment's currency differs from the base, the system shall render the converted figure with the original beside it.
- REQ-31: IF the endpoint returns an error, THEN the system shall keep the cached rates and show the last rate date with the failure reason.
- REQ-32: WHEN the user taps refresh, the system shall issue one request and report the resulting rate date or the failure.
- REQ-33: IF a payment's currency is the base currency, THEN the system shall render its amount without a conversion.
- REQ-34: WHEN no base currency is saved, the system shall use the device's currency.

## Implementation Notes

- Route `full`, `risk: medium` from the ticket and confirmed by the investigation: wrong conversion arithmetic would show wrong money, but it is a derived display beside an untouched original, storage is unaffected, and no schema or migration is involved.
- CHECKPOINT 1 could not be requested: this session is a delegated, non-interactive build with no human attached. The plan is written, its decisions are recorded in the story file's Notes, and the frozen block is left as approved-by-default with that caveat reported to the lead.
- Built as planned. No Room schema change (`app/schemas/**/1.json` untouched, database stays version 1), no new Gradle dependency (the HTTP client is `HttpURLConnection`, the JSON reader is a small scanner for the documented v2 payload, the cache uses `org.json` from the platform), and no change to `AGENTS.md`, `DESIGN.md`, the epic, or another story's file.
- The live probe settled the payload shape before any code: the v2 answer is an **array of dated rows**, not the object-with-a-`rates`-map the first draft assumed. `FrankfurterPayload` reads flat objects by key, keeps each row's own date, and `FxSnapshot.date` reports the newest of them.
- `INTERNET` is now the only permission (merged and granted on the device; `allowBackup="false"` unchanged). The single-endpoint rule is structural: one URL constant, one class that opens a connection, and `FrankfurterRequestTest` scans `src/main` for `frankfurter.app` or `/v1/` so a copy-pasted v1 tutorial fails the suite.
- `FxRatesRepository` gained a stale-base guard found while writing the repository test: a slow answer for a base the user has already left is discarded instead of overwriting the new base's state.
- `SettingsViewModel` filters the base currency out of the quoted set it hands to `refresh`; `FxRatesRepository.cleanQuotes` filters again, so a base code can never be requested as its own quote.
- `CalendarScreen` prints the per-currency originals under the base total only when at least one line actually converted, so a month whose payments are all in the base currency shows one figure, not a duplicated one (REQ-33).
- Test-harness trap met and fixed: `kotlinx-coroutines-test` 1.10.2 does **not** run `TestScope.backgroundScope` work on `advanceUntilIdle()`. The repository and calendar tests therefore launch into a plain `CoroutineScope(dispatcher + SupervisorJob())` built on the same `StandardTestDispatcher` as `runTest`, which does advance. A throwaway experiment confirmed the difference before the suite was changed.
- `FrankfurterFxSource` takes an injectable `log: (String) -> Unit`; `AppContainer` passes `Log.i("FxRates", …)`, so the client keeps no Android dependency for the tests and the single-endpoint rule is observable in logcat: `FxRates: GET https://api.frankfurter.dev/v2/rates?base=BYN&quotes=RUB,USD -> 200`.
- Device walkthrough on `emulator-5554` (945x2185): a fresh install came up with `0,00 USD` (device currency, REQ-34); Настройки switched the base to BYN and the preferences file held `base_currency=BYN`; Netflix 13.99 USD, Yandex Plus 399 RUB every 30 days and Hosting 50 BYN were added through the form; two requests were made, one per distinct quote set (`?base=BYN&quotes=USD`, then `?base=BYN&quotes=RUB,USD`), and adding the BYN subscription made none; the list showed `42,29 BYN / 13,99 USD`, `14,61 BYN / 399,00 RUB` and `50,00 BYN` alone; the calendar hero read `106,90 BYN` with `50,00 BYN · 399,00 RUB · 13,99 USD` and `курс на 12.12.2026`; tapping Обновить issued exactly one request; with airplane mode on and after `am force-stop`, the relaunched calendar and Настройки rendered the same figures and date with no request at all, and a refresh while offline kept the rates and printed `Не удалось обновить (нет сети) — показаны курсы на 12.12.2026`.
- Oddity of the device, not the app: `adb shell input text` drops everything after a space unless the space is sent as `%s`, and the emulator's floating IME toolbar swallows taps until BACK hides it; the walkthrough types `%s` and checks `mInputShown` before tapping a button.

## Plan Change Log

- No plan-level loopback occurred; the plan was implemented as written.

## Review Triage Log

- Pass 1 — self-review only. No review subagent is available (delegation depth 1 of a maximum 1), so the lenses were not launched; the lead should run `bmad-code-review` on the working tree.
  - verdict counts: high 0 / medium 0 / low 0 / false 0 / maybe-false 0; no reviewer findings to triage.
  - self-checks against the diff, the 170 unit tests and the device walkthrough: REQ-25/REQ-34 (settings-store tests, the picker test, `base_currency=BYN` in the device preferences, fresh install `0,00 USD`); REQ-26/INV-6/INV-7 (exact-URL test, stub-server request line `GET /v2/rates?base=BYN&quotes=RUB,USD HTTP/1.1`, the `src/main` scan for `frankfurter.app` and `/v1/`, logcat lines showing only `api.frankfurter.dev/v2/rates`); REQ-27/INV-5 (dated cache round trip, "today's snapshot makes no request", the device showing `курс на 12.12.2026` with no request after restart); REQ-28 (cache-first state test, hanging-source view-model test, offline restart on the device); REQ-29/INV-4 (missing-rate tests on the model and both screens, `нет курса: RUB` on the calendar); REQ-30 (converted-beside-original on the hero, the day detail, the list rows, and three device rows); REQ-31 (500, 422 and offline paths, the cached message on the settings screen and on the device); REQ-32 (one-request refresh in the repository test and on the device); REQ-33 (base-currency month and row shown once, the `50,00 BYN` device row); INV-1/INV-2 (no `Float`/`Double` in any money path, conversions derived only); INV-8 (`allowBackup="false"`, settings and rates on-device, no analytics).
  - known gaps left for later stories, not defects of this change: the mockup's "обновлены 12.12.2026, 08:40" prints a time the API does not report, so the app shows the date alone; the export must include the base currency now that it lives in `SharedPreferences` (noted on ticket 4); an unsupported payment currency makes the whole request a 422, which is surfaced as an error and keeps the cache rather than being silently dropped — a per-currency retry would be a second call, which INV-6 forbids.

## Design Notes

- **Payload is an array, not a map.** The live v2 answer (probed 2026-12-12) is `[{"date":"2026-12-12","base":"BYN","quote":"RUB","rate":27.307},{"date":"2026-12-12","base":"BYN","quote":"USD","rate":0.33079}]`, one row per quote, each with its own date; a 422 is `{"status":422,"message":"invalid currency: XXX"}`. The parser reads flat objects by key, not by position, and parses each `rate` token straight into `BigDecimal`.
- **Conversion direction.** `rate` is units of quote per 1 base, so `baseMinor = amountMinor / 10^fd(currency) ÷ rate × 10^fd(base)`, rounded `HALF_UP`. 13.99 USD at 0.33079 → 4229 BYN minor units; 399.00 RUB at 27.307 → 1461.
- **Three storage keys, no migration.** `SharedPreferences`: `base_currency`, and `snapshot_<BASE>` holding `{"base":"BYN","rates":[{"date":"…","quote":"USD","rate":"0.33079"}]}`. The Room database stays version 1.
- **The seam carries the cache, not a second host.** `FxRateSource.fetch` returns `Success` or `Failure(kind, message)`; `CachedFxRateSource` decorates the Frankfurter client, writes a success to the cache and answers a failure from the cache as `Stale`, so the UI always has the last known figures and their date.
- **One request per base and quote set per run.** `FxRatesRepository` keeps the cached snapshot in a `StateFlow` (so the first frame is synchronous), skips the call when the snapshot's date is today, and refuses a second automatic call while one is in flight or after one failed attempt for the same base and quotes; the user's refresh clears that and issues exactly one.
- **Additive totals.** `MonthMoney.baseTotal` exists only when every currency of the month converts; otherwise the hero keeps the per-currency figures and says which currency has no rate, so a partial sum is never labelled as the month's total.

## Verification

**Commands:**
- `.\gradlew.bat assembleDebug testDebugUnitTest --no-daemon --console=plain` — `BUILD SUCCESSFUL`; `app/build/test-results/testDebugUnitTest/` reports **170 tests in 25 classes, 0 failures, 0 errors** (the 84 existing story-1/2 tests plus 86 new ones).
- Emulator `emulator-5554`: base BYN in Настройки, three subscriptions added through the form (USD, RUB, BYN), converted totals beside originals on the calendar and the list, one request per quote set logged by `FxRates`, then airplane mode + `am force-stop` + relaunch showing the same figures from the cache, and a refresh while offline keeping the cache and naming the failure. Screenshots in `%TEMP%\payment-tracker-story3-evidence\`:
  - `00-fresh-calendar.png` — fresh install, device currency USD is the base (`0,00 USD`).
  - `01-settings-default-usd.png`, `02-currency-menu.png`, `03-settings-base-byn.png` — the picker and the saved BYN.
  - `04-add-form.png`, `05a-typing-name.png`, `05b-form-typed.png`, `05c-ime-dismissed.png`, `05d-back-once.png`, `05e-amount-fixed.png` — the add form before the first save.
  - `06-first-subscription.png` — one row: `42,29 BYN` over `13,99 USD`.
  - `07-b-currency-menu.png`, `07-c-rub-form.png`, `07-d-byn-menu.png` — the RUB and BYN entries being created.
  - `08-list-two-currencies.png` — two rows, each converted with its original.
  - `09-list-three-subscriptions.png` — three rows; the BYN row stays a single `50,00 BYN`.
  - `10-calendar-converted.png` — hero `106,90 BYN`, `50,00 BYN · 399,00 RUB · 13,99 USD`, `курс на 12.12.2026`, the day's converted detail.
  - `11-settings-rates-loaded.png` — `курс на 12.12.2026` with the refresh action.
  - `12-settings-after-refresh.png` — after one refresh request, the same rate date.
  - `13-offline-calendar-from-cache.png` — airplane mode, force-stop, relaunch: identical figures and date, no request.
  - `14-offline-settings-after-restart.png` — airplane mode, settings: BYN and the cached rate date.
  - `15-offline-refresh-keeps-cache.png` — an offline refresh keeps the rates and prints `Не удалось обновить (нет сети) — показаны курсы на 12.12.2026`.
- Logcat evidence of the single endpoint (`adb logcat -s FxRates:I`): `GET https://api.frankfurter.dev/v2/rates?base=BYN&quotes=USD -> 200`, `GET https://api.frankfurter.dev/v2/rates?base=BYN&quotes=RUB,USD -> 200`, `GET https://api.frankfurter.dev/v2/rates?base=BYN&quotes=RUB,USD -> offline`; no other host and no retry line appears.


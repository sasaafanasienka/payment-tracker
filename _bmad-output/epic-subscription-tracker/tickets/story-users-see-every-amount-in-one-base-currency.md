---
id: 3
type: story
title: "Users see every amount in one base currency"
parent: epic-subscription-tracker
covers: [REQ-25, REQ-26, REQ-27, REQ-28, REQ-29, REQ-30, REQ-31, REQ-32, REQ-33, REQ-34]
okrs: [OKR-1]
invariants: [INV-1, INV-2, INV-4, INV-5, INV-6, INV-7]
context: [AGENTS.md, DESIGN.md, _bmad-output/design/key-screens.html, _bmad-output/research-free-fx-rate-api-no-key/research-free-fx-rate-api-no-key.md]
after: [2]
refined: true
hitl: false
risk: medium
---

# Users see every amount in one base currency

## Description

Story 2 answers "when, and how much in each currency". This story answers "how much in the money I
actually think in". The user picks a base currency in Настройки — Belarusian rubles by default on a
device whose currency is BYN — and every converted figure appears beside the payment's untouched
original: the month hero gets one base-currency total, each list row gets the converted amount with
the original beneath it, and the selected day's total converts the same way. The rates come from the
single allowed call, `https://api.frankfurter.dev/v2/rates`, are stored with the date the response
itself reports, and are reused offline. When a rate is missing or the device is offline, nothing
disappears: the original amount and its currency stay on screen and only the converted figure is
omitted (INV-4). The story also fixes the decimal separator of the app's one money format to the
Russian comma the design and the mockups use (`352,99 USD`), because every new converted figure now
sits beside an original in the same format.

## Requirements

- **REQ-25 — Base currency saved:** WHEN the user picks a base currency in settings, the app shall save it and use it for every converted total.
- **REQ-26 — Rates request:** WHEN the app needs rates, the app shall request the base and needed quote currencies from https://api.frankfurter.dev/v2/rates.
- **REQ-27 — Cache by rate date:** WHEN a rate response arrives, the app shall store each rate with the response's date and reuse it while that date holds.
- **REQ-28 — Offline conversion:** IF the network is unavailable, THEN the app shall convert with cached rates and show the cached rate date.
- **REQ-29 — Missing rate keeps the original:** IF no rate exists for a payment's currency, THEN the app shall show the original amount and omit only the converted value.
- **REQ-30 — Original beside converted:** WHEN a payment's currency differs from the base currency, the app shall show the original amount and currency beside the converted amount.
- **REQ-31 — Endpoint error keeps cache:** IF the rate endpoint returns an error status, THEN the app shall keep cached rates and show the last rate date.
- **REQ-32 — Refresh action:** WHEN the user taps refresh rates, the app shall request rates and report the resulting rate date.
- **REQ-33 — Same currency:** IF a payment's currency is the base currency, THEN the app shall show its amount without a conversion.
- **REQ-34 — Default base currency:** WHEN no base currency is saved, the app shall use the device's default currency.

## Invariants & Boundaries

- Binding invariants: `INV-5` (every stored rate carries its own date, and a snapshot dated today is reused without a call), `INV-7` (`api.frankfurter.dev` v2 only — v1 drops BYN with HTTP 200 and is banned), `INV-6` (that request is the only network call in the app), `INV-4` (a missing rate never hides the original), `INV-1`/`INV-2` (amounts stay integer minor units plus ISO 4217; a converted value is derived for display and never written back).
- Inherited and not to be violated: the stored `Subscription` record, its Room table and its columns; the original amount and currency of every payment (`REQ-10`); the calendar's occurrence arithmetic (`REQ-17`…`REQ-19`); the add form's validation and the interval phrase.
- Must not change: the Room schema — no migration. The base currency and the rate cache live in `SharedPreferences`, outside the database, so `AppDatabase` stays version 1 and `app/schemas/…/1.json` is untouched.
- Add: the `INTERNET` permission in `src/main/AndroidManifest.xml` — the merged manifest gains its first permission because the epic's single FX call needs it; `allowBackup="false"` stays. One client class and one base-URL constant make the single-endpoint rule structural: nothing else in the app opens a connection.
- Out of scope: export and import (story 4); editing and deleting subscriptions; categories, reminders, search, filter chips, the Отчёты tab; any FX provider other than Frankfurter v2, including `open.er-api.com` and NBRB (the epic's Boundaries and `AGENTS.md` both forbid a second endpoint, so the research's fallback is realised as the dated cache behind the seam, not as a second host); a rate for a past payment date (the app converts with the snapshot it holds — the mockup's "по курсу на день оплаты" wording is a later refinement, not this story's rule).
- Never: a `Float`/`Double` for a money amount or a converted total; a conversion that replaces the original; a request to `api.frankfurter.app` or to any `/v1/` path; a retry loop on a failed request; a network call on the main thread.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| REQ-25 | Pick BYN in Настройки, reopen the app | The settings row still reads BYN and every converted figure uses BYN | Unit test on the settings store plus UI test plus device walkthrough |
| REQ-26 | Rates needed for base BYN and quotes USD, RUB | Exactly one request: `GET https://api.frankfurter.dev/v2/rates?base=BYN&quotes=USD,RUB` | Request log captured by a local stub server in a unit test, plus a logcat line on the device |
| REQ-27 | A 200 response dated 2026-12-12 | The snapshot is stored with date 2026-12-12 and a second open that day makes no request | Unit test on the cache and on the fetch policy |
| REQ-28 | Airplane mode on, cache dated 2026-12-12 | Converted totals still render from the cache and the rate date is shown | Unit test on the offline path plus device walkthrough with a force-stop |
| REQ-29 | A payment in a currency the snapshot does not know | The original amount and currency are shown, no converted figure, no crash | Unit test on the display model plus a screen test |
| REQ-30 | Base BYN with 13.99 USD and 399.00 RUB payments | The converted BYN figures appear with `13,99 USD` and `399,00 RUB` beside them | Unit test on the display model plus screen tests |
| REQ-31 | The endpoint answers 500 or 422 | Cached rates stay in use and the last rate date is shown with the error message | Unit test on the cached-fallback source and on the settings state |
| REQ-32 | Tap "Обновить" | One request is made and the resulting rate date is reported, or the failure reason | Unit test on the refresh path plus UI test |
| REQ-33 | A BYN payment with base BYN | The amount is shown once, with no conversion and no duplicate original | Unit test plus screen test |
| REQ-34 | A fresh install with no saved base currency | The base currency equals the device's currency | Unit test on the settings store with a pinned device currency |
| EDGE — rounding | 13.99 USD at 0.33079 USD per BYN, and a half-minor case | 4229 BYN minor units; a 0.5-minor remainder rounds away from zero (HALF_UP) | Unit tests on the conversion arithmetic |
| EDGE — no rate at all | Cache empty, network off, first launch | The calendar renders originals and a clear message, never an empty screen | Unit test on the offline path |
| EDGE — same-day cache | Cache dated today | No request is made at all | Unit test on the fetch policy |
| EDGE — stale cache | Cache dated yesterday, network off | Originals plus yesterday's converted figures and that date | Unit test plus device walkthrough |
| EDGE — malformed payload | A 200 with a body that is not the v2 array | A loud parse failure, the cache kept, no crash | Unit test on the client |
| EDGE — silent drop guard | A 200 whose `rates` omit a requested quote | Treated as an error, never a partial snapshot — the exact v1 failure mode | Unit test on the client |
| EDGE — bad currency code | base `XXX` | The endpoint's own 422 message is surfaced as a real error, cache kept | Unit test on the client |
| EDGE — UI never waits | A source that never answers | The month, the totals and the cached conversions render immediately | View-model test with a suspending source |
| EDGE — comma separator | Every money surface | `13,99 USD`, `352,99 USD`, `0,00 BYN` — the Russian comma, not the dot | Updated formatter tests plus every screen test that asserts an amount |

Verify: with the base currency BYN and the dataset of the epic's Notes (Netflix 13.99 USD every month
from 15 October 2026, Adobe 339.00 USD every year from 20 October 2026, Яндекс Плюс 399.00 RUB every
30 days from 24 October 2026), opening October 2026 shows a base total in BYN, `352,99 USD` and
`399,00 RUB` beneath it, `13,99 USD` beside its converted value on the selected day, and the rate
date; turning airplane mode on, force-stopping and relaunching the app shows the same figures from
the cache; the settings screen shows BYN, the rate date, and a refresh that reports either a new rate
date or why it failed.

## Done when

- The base currency is chosen in Настройки, defaults to the device's currency, survives a restart, and drives every converted total (REQ-25, REQ-34).
- Exactly one request leaves the device — `GET https://api.frankfurter.dev/v2/rates?base=…&quotes=…` — with no key and no other host, and a test plus a captured request line prove the URL (REQ-26, INV-6, INV-7).
- Each rate is stored with the date the response reports, and a snapshot already dated today makes no request (REQ-27, INV-5).
- With the network off, converted totals and the rate date still render from the cache after a force-stop (REQ-28).
- A missing rate leaves the original amount and currency on screen and omits only the converted figure (REQ-29, INV-4).
- Every foreign-currency amount shows its original beside the converted value, and an amount already in the base currency is not converted at all (REQ-30, REQ-33).
- An endpoint error or a 422 keeps the cached rates, shows the last rate date and reports the failure instead of blanking a figure (REQ-31).
- The refresh action reports the resulting rate date or the failure reason (REQ-32).
- Every money surface prints the Russian decimal comma, and the formatter's tests assert it.
- `.\gradlew.bat assembleDebug testDebugUnitTest --no-daemon --console=plain` finishes BUILD SUCCESSFUL with the 84 existing tests still green, and the unit tests cover the conversion arithmetic with minor-unit rounding, the cache keyed by rate date, the stale cache, the missing rate, the 422 unknown currency, and an offline path that never blocks the UI.

## References

- parent — _bmad-output/epic-subscription-tracker/epic-subscription-tracker.md, section Requirements (REQ-25…REQ-34) and Invariants
- research — _bmad-output/research-free-fx-rate-api-no-key/research-free-fx-rate-api-no-key.md, sections Recommendations (1–5) and Dimension 2
- policy — AGENTS.md, sections Policy and Conventions that differ from defaults; DESIGN.md, section Components (Строка платежа)
- design — _bmad-output/design/key-screens.html, screens Настройки and Календарь
- after — _bmad-output/epic-subscription-tracker/tickets/story-users-read-their-month-on-a-payment-calendar.md (the calendar and the list this story converts)

## Notes

- Decision: 2026-12-12 — the v2 payload is an array of rows, one per quoted currency, each carrying its own `date`, `base`, `quote`, and `rate`: `[{"date":"2026-12-12","base":"BYN","quote":"RUB","rate":27.307},{"date":"2026-12-12","base":"BYN","quote":"USD","rate":0.33079}]` (probed 2026-12-12, HTTP 200, 128 bytes). Each row's date is stored, and the snapshot's date is the latest of them, which is the date the screens show (INV-5).
- Decision: 2026-12-12 — an unknown currency is a 422 with the endpoint's own JSON message (`{"status":422,"message":"invalid currency: XXX"}`, probed), so the client maps 422 to a real error that names the message; any other non-2xx is an endpoint error and keeps the cache.
- Decision: 2026-12-12 — the rate is quoted as units of quote per 1 base, so converting a payment in a quote currency divides by the rate: `amount ÷ rate`, then rounds to the base currency's minor units with HALF_UP. The whole conversion is `BigDecimal`; a rate is a ratio, never a money amount, and no `Float`/`Double` touches an amount.
- Decision: 2026-12-12 — a 200 that omits a requested quote is an error, not a partial snapshot. That is precisely the v1 failure mode this project bans (BYN silently dropped with HTTP 200), and staying loud here keeps the ban honest even if the server ever regresses.
- Decision: 2026-12-12 — the base currency and the dated snapshots live in `SharedPreferences` (keyed per base), so the Room schema and its version-1 export stay untouched; no migration is needed or written.
- Decision: 2026-12-12 — the calendar keeps story 2's per-currency totals and adds the base total above them: conversion is additive (`AGENTS.md`, INV-2). The hero shows one base figure when every currency of the month is convertible, and keeps the per-currency figures (with a "нет курса" note) when one is not, so a partial sum is never presented as the month's total.
- Decision: 2026-12-12 — at most one automatic request per base-and-quotes set per app run, and none at all when the cached snapshot is already dated today (REQ-27, "no retries storm"); the user's refresh action always issues exactly one request.
- Assumption: the default base currency is read through `CurrencyCatalog.defaultCurrencyCode()`, which story 1 already used for the add form's default — one rule for "the device's currency", not two.
- Assumption: "the cached rate date" shown to the user is the snapshot's own date, printed as `12.12.2026` (the mockup's `обновлены 12.12.2026`); the time of day the mockup also prints is not stored, because a rate is a day's rate and the response carries no time.
- Interpretation: the research's recommendation 4 (open.er-api.com as fallback #1, NBRB as a BYN sanity check) cannot be wired without breaking the epic's "Out of scope: any FX provider other than Frankfurter v2" and `AGENTS.md`'s "другой сети в приложении нет". Recommendation 3's seam is built as asked (`FxRateSource` plus a cached fallback decorator), so another provider is a class away, but the app still ships exactly one host. This conflict is reported rather than silently resolved in the code.
- Interpretation: the export/import rows in the Настройки mockup stay out — the settings shell needed here is the base currency, the rates row with its date and refresh, and the "данные только на устройстве" note; story 4 owns the file rows.
- Interpretation: the money format is one format for the whole app (story 1's rule), so the decimal comma arrives everywhere at once — the hero, the list, the day detail, the form's preview — and every existing assertion that spells an amount is updated with it.

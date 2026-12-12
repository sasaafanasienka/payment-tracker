---
tracker_id: ""
type: epic
title: "A user tracks every subscription payment in one local calendar"
okrs: ["OKR-1"]
invariants: ["INV-1", "INV-2", "INV-3", "INV-4", "INV-5", "INV-6", "INV-7", "INV-8"]
sources: ["AGENTS.md", "_bmad-output/research-free-fx-rate-api-no-key/research-free-fx-rate-api-no-key.md"]
companions: ["DESIGN.md", "_bmad-output/design/key-screens.html"]
after: []
refined: true
risk: high
---

# A user tracks every subscription payment in one local calendar

## Description

When this epic ships, an Android user records a subscription once — service name, amount with its currency, an interval unit and count, and a first payment date — and reads from a local calendar which days are charged and what each month costs. The four journeys build one app: a walking skeleton that persists subscriptions, a payment calendar with month totals, multi-currency totals from Frankfurter v2 in a date-keyed offline cache, and JSON export and import. `AGENTS.md` settles the stack, the local-only policy, the integer-minor-unit money rule, the interval unit-plus-count rule, and the single FX endpoint; the Ledger design system and its approved mockups settle the surfaces; the FX research report settles the provider.

## Outcome

A phone user records each service once and, with no network, sees which payments fall on which day and what each month costs in one base currency.

## OKRs

| ID | Measure | Baseline | Passable | Good | Excellent | How Measured | Owning Stories |
| --- | --- | --- | --- | --- | --- | --- | --- |
| OKR-1 | A user answers "what do I pay this month, and when" from the calendar of a device with the network off | No app exists | Every entered payment is marked on its day and the month shows a total | With three services in two currencies the month total matches a hand-computed sum, and an annual payment lands in its own month | The same answers hold after a cold start with the network off, and export then import restores every amount unchanged | Manual device walkthrough on the dataset in Notes; no telemetry, because `AGENTS.md` forbids analytics | S1, S2, S3, S4 |

## Invariants

- **INV-1 — Money as integer minor units:** The app shall store every amount as integer minor units with an ISO 4217 currency code.
- **INV-2 — Original retained:** The app shall retain each payment's original amount and currency beside any converted value.
- **INV-3 — Interval unit and count:** The app shall represent every payment interval as a unit and a positive count, never as a day total.
- **INV-4 — Missing rate never hides the original:** IF no rate is available, THEN the app shall still show the payment's original amount and currency.
- **INV-5 — Rates cached with their date:** The app shall store each exchange rate with its rate date and convert from that cache when offline.
- **INV-6 — One external call:** The app shall make no network request other than the exchange-rate request.
- **INV-7 — Frankfurter v2 only:** IF the app requests exchange rates, THEN it shall call api.frankfurter.dev v2 and never api.frankfurter.app.
- **INV-8 — Data stays on the device:** The app shall keep every subscription and setting on the device.

## Requirements

- **REQ-01 — Gradle build runs:** WHEN a developer runs the project's Gradle build task, the app shall assemble and install on an Android emulator.
- **REQ-02 — Add form fields:** WHEN the user opens the add form, the app shall show name, amount, currency, interval unit, interval count, and first payment date fields.
- **REQ-03 — Save stores and lists:** WHEN the user saves a valid entry, the app shall store the subscription and show it in the list.
- **REQ-04 — Amount as minor units:** WHEN the app stores a subscription, the app shall store the amount as integer minor units and the currency as its ISO 4217 code.
- **REQ-05 — Empty name blocks save:** IF the service name is empty, THEN the app shall keep the save action disabled.
- **REQ-06 — Non-positive amount blocks save:** IF the amount is zero or negative, THEN the app shall keep the save action disabled.
- **REQ-07 — Bad interval count blocks save:** IF the interval count is not a whole number of one or more, THEN the app shall keep the save action disabled.
- **REQ-08 — Interval phrase:** WHEN the user sets an interval unit and count, the app shall show the interval as a phrase such as "every 30 days".
- **REQ-09 — Survives a restart:** WHEN the user restarts the app, the app shall show every subscription saved before the restart.
- **REQ-10 — List row content:** WHEN the list shows a subscription, the app shall show its name, original amount with currency, interval phrase, and first payment date.
- **REQ-11 — Empty list:** IF no subscription is saved, THEN the list shall show an empty state with an add action.
- **REQ-12 — Save failure:** IF the app cannot write the subscription, THEN the app shall keep the form open and show an error message.
- **REQ-13 — Calendar month grid:** WHEN the calendar opens, the app shall show the current month as a Monday-first grid with one cell per day.
- **REQ-14 — Payment marker:** WHEN a day holds at least one due payment, the app shall mark that day's cell with a payment dot.
- **REQ-15 — Annual marker:** WHEN a marked day holds an annual payment, the app shall mark that day with a distinct annual marker.
- **REQ-16 — Month navigation:** WHEN the user taps the previous or next month control, the app shall show the adjacent month.
- **REQ-17 — Occurrences by unit and count:** WHEN the app renders a month, the app shall step each subscription from its first payment date by its interval unit and count.
- **REQ-18 — Month-end clamp:** IF a step lands on a day the target month lacks, THEN the app shall place that occurrence on the month's last day.
- **REQ-19 — Annual in its own month:** WHEN a subscription uses a yearly interval, the app shall record its payment once, in the month of its date.
- **REQ-20 — Selected day detail:** WHEN the user selects a day with payments, the app shall show that day's total and the services paying it.
- **REQ-21 — Month total by currency:** WHEN the user opens a month, the app shall show that month's total grouped by the currencies of its payments.
- **REQ-22 — Empty month:** IF a month holds no payments, THEN the app shall show an unmarked grid and a zero total.
- **REQ-23 — Next due date in the list:** WHEN the list shows a subscription, the app shall show its next due date computed from the interval.
- **REQ-24 (OKR-1) — Offline month answer:** WHEN the network is off and the user opens the calendar, the app shall show each due payment and its month total.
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
- **REQ-35 — Export file:** WHEN the user taps export, the app shall write one JSON file containing every subscription and every setting.
- **REQ-36 — Export location:** WHEN the user taps export, the app shall let the user choose the file location in the system file picker.
- **REQ-37 — Export fields:** WHEN the app writes the export, the app shall write each amount in minor units with its currency, interval unit, count, and first payment date.
- **REQ-38 — Export failure:** IF the chosen location cannot be written, THEN the app shall show an error and keep the current data.
- **REQ-39 — Import asks confirmation:** WHEN the user picks an import file, the app shall ask for confirmation before replacing data.
- **REQ-40 — Import cancelled:** IF the user cancels the confirmation, THEN the app shall leave subscriptions and settings unchanged.
- **REQ-41 — Import replaces all:** WHEN the user confirms the import, the app shall replace every subscription and setting with the file's contents.
- **REQ-42 — Invalid file rejected:** IF the file is not a valid export, THEN the app shall keep the current data and show an error.
- **REQ-43 — Non-integer amount rejected:** IF an imported amount is not an integer number of minor units, THEN the app shall reject the whole file.
- **REQ-44 — Round trip identical:** WHEN the user imports a file the app exported, the app shall restore every subscription with identical amounts, currencies, intervals, and dates.
- **REQ-45 — Import report:** WHEN an import completes, the app shall show how many subscriptions it loaded.

## Story Coverage Matrix

| Story | Chunky Vertical Slice | Requirements Covered | Binding Invariants | OKRs Moved |
| --- | --- | --- | --- | --- |
| **S1** | User adds a subscription, the app keeps it, and the list shows it after a restart; the build, Compose, and Room skeleton arrives with it | REQ-01, REQ-02, REQ-03, REQ-04, REQ-05, REQ-06, REQ-07, REQ-08, REQ-09, REQ-10, REQ-11, REQ-12 | INV-1, INV-2, INV-3, INV-8 | OKR-1 |
| **S2** | User navigates months on a calendar, sees a marker on every charged day, and reads the month total and a selected day's payments | REQ-13, REQ-14, REQ-15, REQ-16, REQ-17, REQ-18, REQ-19, REQ-20, REQ-21, REQ-22, REQ-23, REQ-24 | INV-3 | OKR-1 |
| **S3** | User sets a base currency and sees converted totals beside untouched originals, from rates cached by their own date and reused offline | REQ-25, REQ-26, REQ-27, REQ-28, REQ-29, REQ-30, REQ-31, REQ-32, REQ-33, REQ-34 | INV-1, INV-2, INV-4, INV-5, INV-6, INV-7 | OKR-1 |
| **S4** | User exports every subscription and setting to one JSON file and imports it back after confirming, replacing current data | REQ-35, REQ-36, REQ-37, REQ-38, REQ-39, REQ-40, REQ-41, REQ-42, REQ-43, REQ-44, REQ-45 | INV-1, INV-3, INV-8 | OKR-1 |

## Done when

- A clean checkout builds with the project's Gradle task and installs on an emulator, and the app opens on the subscription list (REQ-01).
- Three hand-entered subscriptions — one monthly, one every 30 days, one annual — are still listed with their own currencies after a restart (REQ-09, REQ-10).
- The month holding the annual payment marks it on its own day and counts it once in that month's total, while the neighbouring months do not (REQ-19, REQ-21).
- With the network off, the calendar still shows every due payment, each month total in the base currency, and the original amount of every foreign-currency payment (REQ-24, REQ-28, REQ-30).
- Export followed by import on a second install restores every subscription with identical amounts, currencies, intervals, and dates (REQ-44).
- No request leaves the device except calls to `api.frankfurter.dev/v2/rates`, checked by recording emulator traffic for one full walkthrough (INV-6, INV-7).

## Boundaries

- Non-goal: categories, reminders and notifications, the Отчёты tab, search, the paid/upcoming/annual filter chips, and editing or deleting a subscription — the mockups show them, the approved four journeys do not need them.
- Non-goal: accounts, sync, analytics, crash reporting (the `AGENTS.md` policy).
- Non-goal: detecting subscriptions from bank or email data; every subscription is entered by hand.
- Out of scope: any FX provider other than Frankfurter v2, including Frankfurter v1.
- Out of scope: a home-screen widget, tablet layout, and localization beyond the Russian surfaces in the mockups.
- Touch point: Frankfurter v2 rate API — the only external call, consumed by S3; owner: this epic.

## References

- policy — AGENTS.md, sections Policy and Conventions that differ from defaults
- research — _bmad-output/research-free-fx-rate-api-no-key/research-free-fx-rate-api-no-key.md, sections Recommendations and Dimension 2
- design — DESIGN.md, sections Components and Colors
- design — _bmad-output/design/key-screens.html, screens Календарь, Подписки, Новая подписка, Настройки

## Notes

- Decision: 2026-12-12 — Four journeys only: add and list, calendar and month totals, multi-currency, JSON export and import. Categories, reminders, reports, search, and filters stay out, because the approved product description names only name, amount with currency, interval unit and count, and first payment date.
- Decision: 2026-12-12 — No epic PRD and no UX companion: the brief settles behaviour, `AGENTS.md` settles the rules, and the design system with its approved mockups settles the surfaces; stakes are personal use, so no specialist pass is recommended.
- Decision: 2026-12-12 — OKR-1 walkthrough dataset: Netflix 13.99 USD every 1 month from 15 October 2026, Adobe 339.00 USD every 1 year from 20 October 2026, Яндекс Плюс 399 RUB every 30 days from 24 October 2026, base currency BYN.
- Decision: 2026-12-12 — S2 groups each month total by currency, and conversion into one base currency arrives in S3. This keeps S2 verifiable with no rates and no network.
- Decision: 2026-12-12 — Order is S1, S2, S3, S4: the calendar needs saved subscriptions, converted totals need the calendar's totals, and the export includes the settings S3 introduces.
- Assumption: a step that lands on a day the target month lacks moves to that month's last day (REQ-18). Confirm or replace before S2 is built.
- Assumption: the base currency defaults to the device's default currency when none is saved (REQ-34).
- Assumption: export and import go through the Android system file picker (REQ-36) rather than a fixed app folder.
- Parked: categories, reminders, reports, search, and filter chips — visible in the approved mockups, outside this epic's journeys.
- Source conflict: the mockup's add form shows a Категория field and its settings show a Напоминания toggle, while the approved journey list has neither; the scope decision above keeps them out rather than adding unplanned work.

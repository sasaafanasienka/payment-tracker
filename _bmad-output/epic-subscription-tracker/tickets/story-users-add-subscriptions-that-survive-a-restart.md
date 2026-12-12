---
id: 1
type: story
title: "Users add subscriptions that survive a restart"
parent: epic-subscription-tracker
covers: [REQ-01, REQ-02, REQ-03, REQ-04, REQ-05, REQ-06, REQ-07, REQ-08, REQ-09, REQ-10, REQ-11, REQ-12]
okrs: [OKR-1]
invariants: [INV-1, INV-2, INV-3, INV-8]
context: [AGENTS.md, DESIGN.md, _bmad-output/design/key-screens.html]
after: []
refined: true
hitl: false
risk: medium
---

# Users add subscriptions that survive a restart

## Description

This story turns an empty repository into an app a user can operate: it builds and installs, offers the add form, keeps each subscription in local storage, and lists what was saved. Every later story reads the records this one writes, so the record shape settled here — minor units, currency code, interval unit and count, first payment date — is what the calendar, conversion, and export reuse.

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

## Invariants & Boundaries

- Binding invariants: `INV-1` (money as integer minor units), `INV-2` (original amount and currency retained), `INV-3` (interval is a unit plus a positive count), `INV-8` (data stays on the device).
- Must not change: nothing exists yet. Later stories extend the stored record and the list; none may re-express the amount as a decimal value, collapse the interval to a day duration, or move subscription data off the device.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| REQ-01 | Clean checkout; run the project's Gradle build task | The build finishes and the debug package installs on an emulator that opens the list | Build command plus emulator install |
| REQ-02 | Tap the add action on an empty list | The form shows name, amount, currency, interval unit, interval count, and first payment date | UI check |
| REQ-03 | Name "Netflix", 13.99 USD, month with count 1, first payment 15 October 2026, save | The form closes and one "Netflix" row appears in the list | UI check |
| REQ-04 | After the save above, read the stored record | The amount reads 1399 and the currency reads "USD" | Instrumented database test |
| REQ-05 | Leave the name empty and fill every other field | The save action stays disabled | UI check |
| REQ-06 | Enter 0.00, then -1.00 | The save action stays disabled for both | UI check |
| REQ-07 | Enter the interval count 0, then 1.5, then -3 | The save action stays disabled for each | UI check |
| REQ-08 | Set month with count 1, then day with count 30 | The form reads "every month", then "every 30 days" | UI check |
| REQ-09 | Save three subscriptions, force-stop the app, reopen it | All three rows are listed with their own values | Manual walkthrough or adb restart |
| REQ-10 | Inspect one saved row | Name, "13.99 USD", "every month", and "15 October 2026" all appear | UI check |
| REQ-11 | First launch with no saved subscription | The list shows an empty state with an add action | UI check |
| REQ-12 | Make the write fail, then save | The form stays open with an error message and no row is added | Instrumented test with a failing database |

Verify: From a clean checkout, build and install the app, add Netflix / 13.99 USD / every 1 month / first payment 15 October 2026, force-stop the app, reopen it, and confirm the list still shows 13.99 USD with "every month" and 15 October 2026.

## References

- parent — _bmad-output/epic-subscription-tracker/epic-subscription-tracker.md, section Requirements
- design — DESIGN.md, sections Components and Layout & Spacing
- design — _bmad-output/design/key-screens.html, screens Новая подписка and Подписки
- policy — AGENTS.md, section Conventions that differ from defaults

## Notes

- Decision: 2026-12-12 — this story owns the project scaffold (Gradle KTS, Kotlin, Compose, Room), so no separate setup story exists.
- Assumption: the currency field starts at the device's default currency and the user can change it in the same field.
- Assumption: the interval starts at month with count 1.
- Assumption: the row shows the first payment date as saved; the computed next due date arrives with the calendar story (REQ-23).

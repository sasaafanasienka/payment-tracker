---
id: 2
type: story
title: "Users read their month on a payment calendar"
parent: epic-subscription-tracker
covers: [REQ-13, REQ-14, REQ-15, REQ-16, REQ-17, REQ-18, REQ-19, REQ-20, REQ-21, REQ-22, REQ-23, REQ-24]
okrs: [OKR-1]
invariants: [INV-3]
context: [AGENTS.md, DESIGN.md, _bmad-output/design/key-screens.html]
after: [1]
refined: true
hitl: false
risk: high
---

# Users read their month on a payment calendar

## Description

This story turns the saved subscriptions into an answer: which days of a month are charged and what the month costs. It steps every subscription forward from its first payment date by its interval unit and count, lays out the month as a Monday-first grid, marks the days that carry a payment (annual ones distinctly), shows the month total grouped by currency, shows the payments of a selected day, and adds each subscription's next due date to the list. It needs no network and no rates: every number comes from what story 1 stored.

## Requirements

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

## Invariants & Boundaries

- Binding invariants: `INV-3` (an interval is a unit plus a positive count, never a day total) — the stepping arithmetic reads `intervalUnit` and `intervalCount` and never converts a month into days.
- Inherited and not to be violated: `INV-1` and `INV-2` (the amounts the calendar sums and shows stay integer minor units with their original ISO 4217 code), `INV-8` (nothing here leaves the device).
- Must not change: the `subscriptions` Room table and its columns (story 1's record shape is enough — the calendar derives every occurrence from `firstPaymentDate`, `intervalUnit`, and `intervalCount`, so no migration is needed); the list's existing row content (name, original amount with currency, interval phrase, first payment date); the add form and its validation.
- Out of scope: FX rates and a base-currency hero total (story 3), export and import (story 4), editing and deleting subscriptions, categories, reminders, search, the filter chips, the Отчёты and Настройки tabs, and any network call — this story is verifiable with the network off.
- Never: a `Float`/`Double` in any money or total path; an occurrence computed by adding a fixed number of days for a month interval; a month total that converts currencies.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| REQ-13 | Open the calendar | The current month renders as seven Monday-first columns, with one cell per day of the month, padded to whole weeks | Unit test on the grid arithmetic plus UI check |
| REQ-14 | A monthly subscription due on the 15th, month open | The 15th is the only marked day | UI check plus unit test on the occurrence list |
| REQ-15 | An annual subscription due on 20 October, October open | The 20th carries the annual marker, visually distinct from an ordinary dot | UI check plus unit test on the day model |
| REQ-16 | Tap next, then previous | November follows October, then October returns | UI check |
| REQ-17 | Monthly / every 30 days / every 2 weeks / annual subscriptions | Each date matches the unit-and-count step from its first payment date | Unit tests |
| REQ-18 | Monthly subscription from 31 January | February shows the 28th (29th in a leap year) and March shows the 31st again | Unit tests |
| REQ-19 | Annual subscription from 20 October 2026 | 20 October 2026 is marked in October 2026, no day in November 2026 is marked by it, and 20 October 2027 is marked in October 2027 | Unit tests |
| REQ-20 | Tap the 15th, which holds Netflix and Adobe | The day detail shows both services and the day total (1399 + 33900 = 35299 USD) | UI check plus unit test |
| REQ-21 | October holding 13.99 USD and 399.00 RUB payments | October shows two totals: 352.99 USD and 399.00 RUB, never one mixed number | Unit test plus UI check |
| REQ-22 | A month with no payment, and a device with no subscription | The grid has no marker and the month total reads zero | UI check plus unit test |
| REQ-23 | Monthly subscription from 15 October, today 12 December 2026 | The list row shows 15 December 2026 as the next due date | UI check plus unit test |
| REQ-24 | Airplane mode on, calendar opened | Every due day is marked and the month total is shown | Manual walkthrough with the network off |
| EDGE — leap February | Monthly from 29 February 2024 | 29 February 2024, then 29 March 2024, then 28 February 2025 | Unit test |
| EDGE — clamp keeps the anchor | Monthly from 31 January 2026 | 31 Jan, 28 Feb, 31 Mar, 30 Apr, 31 May — the 31st returns after every short month | Unit test |
| EDGE — 30 days is not a month | Every 30 days from 24 October 2026 | 24 Oct, 23 Nov, 23 Dec, 22 Jan 2027 — the date drifts off the 24th | Unit test |
| EDGE — several payments on one day | Netflix and Adobe both due on 20 October | The day is marked once and its total counts both, the annual marker taking precedence | Unit test |
| EDGE — Monday-first edges | A month starting on Sunday, and one starting on Monday | The first cell is a Monday in both; a Sunday start pads six leading cells, a Monday start pads none; every row holds seven cells | Unit test |
| EDGE — a day repeated by a daily interval | Every 1 day from 1 October 2026 | 31 occurrences in October, and October's total counts the amount 31 times | Unit test |

Verify: with a monthly (Netflix, 13.99 USD, every 1 month, first payment 15 October 2026), an every-30-days (Яндекс Плюс, 399 RUB, every 30 days, first payment 24 October 2026) and an annual (Adobe, 339.00 USD, every 1 year, first payment 20 October 2026) subscription saved, open October 2026: 15, 20 and 24 are marked, 20 carries the annual marker, the month totals read 352.99 USD and 399.00 RUB, tapping 20 October shows Adobe and 339.00 USD, November shows 15 and 23 marked and no Adobe, and the list shows each subscription's next due date.

## Done when

- The calendar opens on the current month as a Monday-first grid with one cell per day, and the previous and next controls move it by one month (REQ-13, REQ-16).
- Every day that holds a due payment is marked, annual payments carry a distinct marker, and a day with several payments still shows one marker with the annual one taking precedence (REQ-14, REQ-15).
- Occurrences come from stepping `firstPaymentDate` by `intervalUnit` and `intervalCount`: "every 30 days" visibly drifts off the monthly dates, a step into a shorter month lands on its last day and the next step returns to the anchor day, and 29 February is handled in and out of leap years (REQ-17, REQ-18, INV-3).
- An annual payment is marked once, in the month of its date, in every year, and is counted once in that month's total (REQ-19).
- The month total is grouped by currency — one figure per currency, never a converted single number — and a day shows its total and the services paying it (REQ-20, REQ-21).
- A month with no payments shows an unmarked grid and a zero total (REQ-22).
- Each list row shows the next due date computed from the interval, beside the record story 1 already showed (REQ-23).
- With the network off, the calendar and its totals are unchanged (REQ-24).
- `.\gradlew.bat assembleDebug testDebugUnitTest --no-daemon --console=plain` finishes BUILD SUCCESSFUL, and the unit tests cover the leap-year February, the month-end clamp, the every-30-days drift, the annual month, several payments on one day, and the Monday-first grid edges.

## References

- parent — _bmad-output/epic-subscription-tracker/epic-subscription-tracker.md, section Requirements (REQ-13…REQ-24) and Invariants
- design — DESIGN.md, sections Components (Hero-карточка месяца, Календарь, Строка платежа) and Colors
- design — _bmad-output/design/key-screens.html, screen Календарь
- policy — AGENTS.md, section Conventions that differ from defaults
- after — _bmad-output/epic-subscription-tracker/tickets/story-users-add-subscriptions-that-survive-a-restart.md (the stored record this story reads)

## Notes

- Decision: 2026-12-12 — the month total is grouped by currency in this story. Conversion into one base currency, and the single hero total, arrive with story 3; adding rates here would make the calendar unverifiable offline, which REQ-24 forbids.
- Decision: 2026-12-12 — one occurrence per month per subscription is not assumed. A daily interval can occur many times in a month, so both the marker and the totals count every occurrence, not every subscription.
- Decision: 2026-12-12 — the annual marker takes precedence on a day that holds an annual payment beside an ordinary one: the design system gives gold to annual payments because they break the monthly budget, and a day can carry only one dot (REQ-15, DESIGN.md section Colors).
- Decision: 2026-12-12 — the events the calendar shows are the payments due in the month, not the payments already made. Nothing records a paid state, so a month sums every occurrence in it whether the date is in the past or the future.
- Assumption: a step that lands on a day the target month lacks moves to that month's last day (REQ-18), and the following occurrence is computed again from the original anchor day — not from the clamped date — so a subscription anchored on the 31st returns to the 31st after February (31 Jan → 28 Feb → 31 Mar). The epic records this assumption for confirmation; this story adopts it.
- Assumption: a "yearly" interval means the same month and day in every following year, so an annual payment never lands in a neighbouring month; 29 February clamps to 28 February in non-leap years (REQ-18, REQ-19).
- Assumption: the next due date (REQ-23) is the first occurrence on or after today, so a due-today payment is still "next"; a subscription whose first payment date is in the future reports that date.
- Assumption: the zero total of an empty month (REQ-22) is shown as a plain `0`, because no payment's currency exists yet to label it with; the base currency of story 3 will replace it.
- Interpretation: the epic's verification table writes month names and phrases in English while DESIGN.md and the approved mockups fix the surfaces in Russian; the app keeps the Russian surfaces ("Октябрь 2026", "4 платежа", "из них годовых"), as story 1 settled for the interval phrase.
- Interpretation: the list row keeps everything story 1 showed (name, original amount with currency, interval phrase, first payment date) and gains the next due date on its own line, so both REQ-10 and REQ-23 hold.
- Interpretation: no Room migration. Every occurrence derives from `firstPaymentDate`, `intervalUnit`, and `intervalCount`, which story 1 already stores.
- Deferred to story 3: the base-currency hero total and the "из них годовых" figure in a base currency; this story shows the annual subtotal per currency instead.

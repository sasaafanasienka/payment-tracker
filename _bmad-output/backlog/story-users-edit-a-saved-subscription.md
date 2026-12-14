---
tracker_id: ""
id: 0
type: story
title: "Users edit a saved subscription"
okrs: []
invariants: ["INV-1", "INV-2", "INV-3", "INV-8"]
context: ["AGENTS.md", "DESIGN.md", "_bmad-output/design/key-screens.html"]
after: []
refined: true
hitl: false
risk: medium
---

# Users edit a saved subscription

## Description

A user corrects a subscription already in the list — a typo in the name, a new price, a changed interval — instead of deleting it and entering it again. The corrected values are written to the same record, so the list row, the calendar markers and the month totals agree with them.

## Requirements

- **REQ-01 — Edit action on a row:** WHEN the user opens a saved subscription from the list, the app shall show the edit form holding that subscription's current values.
- **REQ-02 — Same fields as add:** WHEN the edit form opens, the app shall show name, amount, currency, interval unit, interval count, and first payment date fields.
- **REQ-03 — Saved in place:** WHEN the user saves valid changes, the app shall store them on that subscription and leave the number of subscriptions unchanged.
- **REQ-04 — List shows the change:** WHEN the user returns to the list, the app shall show the edited values on that row and leave every other row unchanged.
- **REQ-05 — Calendar follows the change:** WHEN the saved interval or first payment date differs from the previous one, the app shall recompute that subscription's due days from the new values.
- **REQ-06 — Money rules hold:** WHEN the app stores an edited amount, the app shall store integer minor units and the ISO 4217 currency code.
- **REQ-07 — Empty name blocks save:** IF the edited name is empty, THEN the app shall keep the save action disabled.
- **REQ-08 — Non-positive amount blocks save:** IF the edited amount is zero or negative, THEN the app shall keep the save action disabled.
- **REQ-09 — Bad interval count blocks save:** IF the edited interval count is not a whole number of one or more, THEN the app shall keep the save action disabled.
- **REQ-10 — Leaving without saving:** IF the user leaves the edit form without saving, THEN the app shall keep the stored subscription unchanged.
- **REQ-11 — Save failure keeps the form:** IF the app cannot write the edited subscription, THEN the app shall keep the form open and show an error message.
- **REQ-12 — Survives a restart:** WHEN the user restarts the app after an edit, the app shall show the edited values.

## Invariants & Boundaries

- Binding invariants: `INV-1` (money as integer minor units), `INV-2` (original amount and currency retained), `INV-3` (interval as unit and count), `INV-8` (data stays on the device).
- Must not change: adding a subscription, the calendar's occurrence maths, month totals, FX conversion, the export and import JSON shape, and the single external call.
- Out of scope: deleting a subscription, duplicating one, and keeping a history of past paid amounts.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| [REQ-01] | Tap a saved row | Form opens filled with that subscription's values | Instrumented / Robolectric UI test |
| [REQ-02] | Form opens | All six fields present | UI test |
| [REQ-03] | Change the amount and save | Same record updated; list still holds the same number of rows | Room test on a reopen |
| [REQ-04] | Return to the list after an edit | Edited row changed, others byte-identical | UI test |
| [REQ-05] | Change interval from month to 30 days and save | Calendar markers move to the new schedule | Domain + UI test |
| [REQ-06] | Save 12,34 as an edited amount | Stored as integer 1234 plus the currency code | Room test |
| [REQ-07] | Clear the name | Save stays disabled | UI test |
| [REQ-08] | Set the amount to 0 | Save stays disabled | UI test |
| [REQ-09] | Set the count to 0 | Save stays disabled | UI test |
| [REQ-10] | Open the form, change a field, leave | Stored values unchanged | UI + Room test |
| [REQ-11] | Repository refuses the write | Form stays open with an error message | ViewModel test |
| [REQ-12] | Edit, kill the process, relaunch | Edited values shown | Room reopen test |

Verify: on the device, edit one subscription's amount and interval, restart the app, and confirm the list row and the calendar agree with the new values while the number of subscriptions is unchanged; then export and confirm the file carries the edited values.

## References

- source — _bmad-output/epic-subscription-tracker/epic-subscription-tracker.md, section Boundaries (editing recorded there as a non-goal on 2026-12-12)
- policy — AGENTS.md, sections Policy and Conventions that differ from defaults
- design — DESIGN.md, section Components
- design — _bmad-output/design/key-screens.html, screens Подписки, Новая подписка

## Notes

- Decision: 2026-12-14 — A standalone backlog story rather than a new epic: one bounded capability that reuses the existing add form. The closed epic excluded editing in its Boundaries, and this story supersedes that line for editing only; deleting stays a non-goal.
- Decision: 2026-12-14 — Editing recomputes the schedule from the saved first payment date, so markers in past months move too. The app stores no paid-payment history, so there is nothing to preserve; approved on the way into build.
- Open question: whether editing should also be reachable from the calendar's selected-day detail. The story keeps it list-only until asked.

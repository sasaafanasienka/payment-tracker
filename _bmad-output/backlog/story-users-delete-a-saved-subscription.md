---
tracker_id: ""
id: 1
type: story
title: "Users delete a subscription they no longer pay for"
okrs: []
invariants: ["INV-8"]
context: ["AGENTS.md", "DESIGN.md", "_bmad-output/design/key-screens.html"]
after: [0]
refined: false
hitl: false
risk: high
---

# Users delete a subscription they no longer pay for

## Description

A user cancels a service and removes it from the app. The subscription disappears from the list, the calendar and the month totals, and the remaining subscriptions are left exactly as they were.

## Requirements

- **REQ-01 — Delete action on a saved subscription:** WHEN the user opens a saved subscription for editing, the app shall show a delete action for that subscription.
- **REQ-02 — Confirmation names the service:** WHEN the user taps the delete action, the app shall ask for confirmation and name the subscription being deleted.
- **REQ-03 — Cancel keeps the record:** IF the user declines the confirmation, THEN the app shall keep the subscription unchanged and return to the form.
- **REQ-04 — Only that record goes:** WHEN the user confirms, the app shall remove that subscription and leave every other subscription unchanged.
- **REQ-05 — Returns to the list without the row:** WHEN the deletion completes, the app shall show the list without that subscription.
- **REQ-06 — Count drops by one:** WHEN the deletion completes, the app shall reduce the number of subscriptions by exactly one.
- **REQ-07 — Calendar drops its days:** WHEN the deletion completes, the app shall recompute the calendar without that subscription's due days.
- **REQ-08 — Month totals drop its amount:** WHEN the deletion completes, the app shall recompute month totals without that subscription's amounts.
- **REQ-09 — Deleting the last one:** WHEN the user deletes the only saved subscription, the app shall show the list's empty state with its add action.
- **REQ-10 — Write failure keeps it:** IF the app cannot delete the subscription, THEN the app shall keep it and show an error message.
- **REQ-11 — Survives a restart:** WHEN the user restarts the app after a deletion, the app shall not show the deleted subscription.
- **REQ-12 — Export leaves it out:** WHEN the user exports after a deletion, the app shall write a file without that subscription.

## Invariants & Boundaries

- Binding invariants: `INV-8` (data stays on the device) — nothing here reaches the network.
- Must not change: adding a subscription, editing one, the calendar's occurrence maths, FX conversion, and the export and import file shape.
- Out of scope: an undo, a trash folder, a bulk delete, and delete by swipe gesture.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| [REQ-01] | Open a saved subscription | A delete action is visible | UI test |
| [REQ-02] | Tap delete | Confirmation dialog naming that service | UI test |
| [REQ-03] | Decline the confirmation | Record still stored; form still open | UI + Room test |
| [REQ-04] | Confirm with three subscriptions stored | That record gone; the other two byte-identical | Room test on raw rows |
| [REQ-05] | Confirm deletion | List shown without that row | UI test |
| [REQ-06] | Confirm with three stored | Count becomes two | Room test |
| [REQ-07] | Delete the only subscription due on a day | That day carries no marker | Domain + UI test |
| [REQ-08] | Delete a subscription due this month | Month total drops its amount | Domain + UI test |
| [REQ-09] | Delete the only stored subscription | Empty state with the add action | UI test |
| [REQ-10] | Repository refuses the delete | Record still stored; error message shown | ViewModel test |
| [REQ-11] | Delete, kill the process, relaunch | Deleted subscription absent | Room reopen test |
| [REQ-12] | Delete, then export | Export holds the remaining subscriptions only | JSON test + device |

Verify: on the device with three subscriptions, export first, delete the middle one after confirming, restart the app, and confirm the list, the calendar and the month total no longer carry it while the other two are unchanged; then export again and compare the two files.

## References

- policy — AGENTS.md, sections Policy and Conventions that differ from defaults
- design — DESIGN.md, section Components
- design — _bmad-output/design/key-screens.html, screens Подписки, Новая подписка

## Notes

- Decision: 2026-12-14 — Delete lives inside the edit form the previous story introduced, not on a swipe gesture: one path the user already knows, and no new affordance the mockups never showed.
- Decision: 2026-12-14 — No undo and no trash. The record is removable by re-adding it, and the JSON export is the backup route; an undo would need a deletion log the app does not keep.
- Risk: high — a confirmed delete is irreversible for a user who has not exported, so the extra check beyond the table is the two-export comparison in `Verify:`.

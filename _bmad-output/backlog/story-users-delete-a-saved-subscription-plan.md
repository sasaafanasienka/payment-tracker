---
title: 'Users delete a subscription they no longer pay for'
type: feature
ticket: story-users-delete-a-saved-subscription
created: '2026-12-14'
status: built
baseline_revision: '20c4856bb7a93f8d63f72b595c308ea1e36c9354'
route: full
route_source: auto
risk: high
review: ''
review_source: ''
lenses_ran: []
review_loop_iteration: 0
context: ["AGENTS.md", "DESIGN.md", "_bmad-output/design/key-screens.html"]
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** REQ-01, REQ-02, REQ-03, REQ-04, REQ-05, REQ-06, REQ-07, REQ-08, REQ-09, REQ-10, REQ-11, REQ-12; INV-8

**Problem:** A service the user cancelled stays in the list, the calendar and the month totals for ever: the edit form opens a stored row but offers no way to remove it, and clearing the whole app's data is not a way to drop one subscription.

**Approach:** The one edit form gains one delete action. It asks for confirmation naming the stored service; confirming calls a new repository delete for exactly that id and returns to the list, whose existing repository flow already makes the calendar and the month totals recompute. Declining writes nothing.

## Boundaries & Constraints

**Always:** INV-8 — every byte stays in the on-device database; nothing in this change reaches the network. The Room schema stays version 1 with `app/schemas/…/1.json` unchanged; no migration. Money stays integer minor units plus the ISO 4217 code, the interval stays a unit plus a positive count. A delete that affected zero rows is a failure, never a silent success.

**Never:** an undo, a trash folder, a bulk delete, delete by swipe, a delete entry point on the list row or the calendar, a second confirmation screen, or any change to adding, editing, the occurrence maths, FX conversion, and the export and import JSON shape.

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| REQ-01 | HAPPY_PATH | a saved subscription open in the edit form | "Удалить подписку" is visible; the add form shows no such action | No error expected |
| REQ-02 | HAPPY_PATH | tap the delete action | dialog asks for confirmation and names that stored service | No error expected |
| REQ-03 | HAPPY_PATH | decline the confirmation | form still open, record still stored, no write issued | No error expected |
| REQ-04 | HAPPY_PATH | confirm with three stored | that row gone, the other two byte-identical | No error expected |
| REQ-05 | HAPPY_PATH | confirm | the list is shown without that row | No error expected |
| REQ-06 | HAPPY_PATH | confirm with three stored | stored count is exactly one lower | No error expected |
| REQ-07 | HAPPY_PATH | delete the only subscription due on a day | that day carries no payment marker | No error expected |
| REQ-08 | MONEY | delete a subscription due this month | the month total drops that amount | No error expected |
| REQ-09 | EMPTY | delete the only stored subscription | the list's empty state with its add action | No error expected |
| REQ-10 | ERROR_CASE | repository refuses the delete, or the row has vanished | form stays open, error shown, record still stored | error text under the form, delete retryable |
| REQ-11 | RESTART | delete, kill the process, relaunch | the deleted subscription is absent | No error expected |
| REQ-12 | EXPORT | delete, then export | the JSON carries the remaining subscriptions only | No error expected |

</frozen-after-approval>

## Code Map

- `app/src/main/java/com/diy/paymenttracker/data/SubscriptionDao.kt` — has `observeAll`, `getAll`, `find`, `count`, `@Insert`, `@Update`. Add one delete query that takes the id and returns the affected row count.
- `app/src/main/java/com/diy/paymenttracker/data/SubscriptionRepository.kt` — `delete(id)` on the interface; `RoomSubscriptionRepository` mirrors `update`'s shape (0 rows → `Result.failure(NoSuchElementException)`, `CancellationException` rethrown, other errors as failure).
- `app/src/main/java/com/diy/paymenttracker/ui/form/SubscriptionDraft.kt` — `NewSubscriptionUiState` gains `storedName`, `isDeleteDialogVisible`, `isDeleting`, `isDeleted`. `SubscriptionDraft` is untouched: the delete needs only `subscriptionId`.
- `app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionViewModel.kt` — `onDeleteRequested()`, `onDeleteDismissed()`, `confirmDelete()`, `onDeletedHandled()`, a `DELETE_ERROR` constant; `load()` also records `storedName`.
- `app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionScreen.kt` — a delete text action only while `state.isEditing`, and the Material3 `AlertDialog` while `state.isDeleteDialogVisible`, styled like the import dialog in `SettingsScreen.kt` (lines 219–241).
- `app/src/main/java/com/diy/paymenttracker/ui/PaymentTrackerApp.kt` — the `LaunchedEffect` on `formState.isSaved` also closes the form on `isDeleted`; `onDeletedHandled` resets the flag. No other navigation change.
- Read-only: `ui/list/SubscriptionsScreen.kt` (its empty state and `Добавить подписку` already exist), `ui/list/SubscriptionsViewModel.kt`, `ui/calendar/CalendarViewModel.kt`, `domain/MonthCalendar.kt`, `domain/MonthTotals.kt` — all recompute from `observeSubscriptions()`.
- `app/src/test/java/com/diy/paymenttracker/testing/InMemorySubscriptionRepository.kt` plus the fakes in `ui/calendar/CalendarViewModelTest.kt`, `ui/form/NewSubscriptionViewModelTest.kt`, `ui/settings/SettingsViewModelTest.kt` — they implement the interface, so each needs the new member. Extend, never relax an assertion.

## Tasks & Acceptance

**Execution:**
- [x] `app/src/main/java/com/diy/paymenttracker/data/SubscriptionDao.kt` — add the id-based delete returning the affected count — a vanished row must report 0.
- [x] `app/src/main/java/com/diy/paymenttracker/data/SubscriptionRepository.kt` — add `delete` with the refused/vanished failure path — REQ-10.
- [x] `app/src/main/java/com/diy/paymenttracker/ui/form/SubscriptionDraft.kt` — the four new state fields — REQ-02, REQ-05, REQ-10.
- [x] `app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionViewModel.kt` — request/dismiss/confirm/handle, storing `storedName` on load — REQ-01…REQ-06, REQ-10.
- [x] `app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionScreen.kt` — delete action and the confirming dialog — REQ-01, REQ-02, REQ-03.
- [x] `app/src/main/java/com/diy/paymenttracker/ui/PaymentTrackerApp.kt` — close the form once the delete succeeds — REQ-05.
- [x] extend the four test doubles with `delete`, then add the four test classes named in **Verification** — one case per matrix row.

**Acceptance Criteria:**
- REQ-01: WHEN a saved subscription is open for editing, the app shall show a delete action for it, and shall not show one while adding.
- REQ-02: WHEN the user taps the delete action, the app shall ask for confirmation and name the stored service.
- REQ-03: IF the user declines the confirmation, THEN the app shall keep the subscription unchanged, issue no delete, and return to the form.
- REQ-04: WHEN the user confirms, the app shall remove that subscription and leave every other row byte-identical.
- REQ-05: WHEN the deletion completes, the app shall show the list without that subscription.
- REQ-06: WHEN the deletion completes, the app shall reduce the number of subscriptions by exactly one.
- REQ-07: WHEN the deletion completes, the app shall show no payment marker on that subscription's due days.
- REQ-08: WHEN the deletion completes, the app shall recompute the month total without that subscription's amount.
- REQ-09: WHEN the user deletes the only saved subscription, the app shall show the list's empty state with its add action.
- REQ-10: IF the app cannot delete the subscription, THEN the app shall keep it stored, keep the form open and show an error message.
- REQ-11: WHEN the user restarts the app after a deletion, the app shall not show the deleted subscription.
- REQ-12: WHEN the user exports after a deletion, the app shall write a file without that subscription.

## Implementation Notes

- Implemented directly from this plan: this session runs at a delegation depth that allows no subagents.
- Parent-agent delegation is the approval for CHECKPOINT 1: no human is reachable from this session, the story, its decisions and `DESIGN.md` settle every open choice, and no Open Questions remained.
- **`SubscriptionDao`**: `delete(id)` is a `@Query("DELETE FROM subscriptions WHERE id = :id")` returning `Int`, not a `@Delete` on the entity. It takes just the id (no need to read the whole row first), returns the affected count in the same statement, and its 0 is the vanished-row signal the story asks for. Room generates it as one `DELETE`, and `app/schemas/…/1.json` is untouched (`AppDatabase` stays version 1, no migration).
- **`RoomSubscriptionRepository.delete`** mirrors `update`: 0 affected rows becomes `NoSuchElementException`, `CancellationException` is rethrown, any other exception becomes a failure.
- **`NewSubscriptionUiState`** gained `storedName`, `isDeleteDialogVisible`, `isDeleting`, `isDeleted`. `SubscriptionDraft` is untouched beyond that: the delete needs only its `subscriptionId`.
- **`NewSubscriptionViewModel`**: `onDeleteRequested()` refuses when the draft carries no stored id (so the add form can never delete) and while a delete is in flight; `onDeleteDismissed()` only closes the dialog; `confirmDelete()` requires the visible dialog and re-checks `isDeleting`; `onDeletedHandled()` clears the finished flag. `load()` now also records `storedName`.
- **`NewSubscriptionScreen`**: the delete action is a 44dp full-width text action in `LedgerColors.Coral` under the save button and its footnote, present only while `state.isEditing`. The confirmation is a Material3 `AlertDialog` matching the import one: raised surface, `Удалить подписку?` heading, a body naming the stored service, `Удалить` in coral and `Отмена` in `InkSecondary`. The new parameters default to no-ops so the existing call sites keep compiling; `PaymentTrackerApp` wires all three.
- **`PaymentTrackerApp`**: the `LaunchedEffect` now also closes the form when `formState.isDeleted`, so a confirmed delete lands on the list the same way a save does.
- **No schema change, no network**: no new dependency, no `Repository` write outside Room, nothing in this change touches the network (INV-8).
- **Tests added (22)**: `DeleteSubscriptionViewModelTest` (7), `DeleteSubscriptionFlowTest` (6), `SubscriptionDeletePersistenceTest` (7), `DeleteSubscriptionCalendarTest` (2). The four test doubles (`InMemorySubscriptionRepository` plus the three in-class fakes) gained `delete`; no existing assertion changed.

## Plan Change Log

## Review Triage Log

## Design Notes

- **One form, one destructive action, no new surface.** The delete action is a full-width text action under the save button and its footnote, present only while `state.isEditing`; the add form keeps the exact layout the story shipped. It is not in the header: the header's action slot is the mockup's "плюс/поиск" affordance, and a destructive icon there invites the accidental tap the confirmation exists to prevent.
- **The dialog follows the import dialog already in the app**, not a new language: `AlertDialog`, `containerColor = LedgerColors.Raised`, heading in `LedgerText.Heading`, body in `InkSecondary`, dismiss in `InkSecondary`. The confirm label uses `LedgerColors.Coral`, the palette's existing "this money/record goes away" accent that the form's error line already uses; no new colour is invented, and the filled 52dp button stays indigo — coral never becomes a button fill (DESIGN.md, Colors).
- **The dialog names the stored record, not the draft.** `storedName` is captured in `load()` from the row the form opened, so editing the name field and then deleting still asks about "Netflix" — the record that is about to go — instead of a value that was never saved.
- **`isDeleting` guards the confirmation** against a second tap while the write is in flight, and `confirmDelete()` reads the id from `draft.subscriptionId`, so the add path can never delete anything.
- **Failure keeps everything visible**: `DELETE_ERROR` under the form, dialog closed, `isDeleted` false, so the user can retry or leave. The row is untouched because the repository only reports success on a non-zero affected count.
- **No schema change**: the table already has the id the delete names, so `AppDatabase` stays at version 1 and `app/schemas/…/1.json` is untouched.

## Verification

**Commands:**
- `.\gradlew.bat assembleDebug testDebugUnitTest --no-daemon --console=plain` -- BUILD SUCCESSFUL; 269 unit tests, 0 failures, 0 errors, 0 skipped (the 247 that existed before stay green, 22 are new), 38 test classes.
- `adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk` -- installs the debug APK for the two-export walkthrough.

**Matrix coverage (each row has a test that ran and passed):**

| Row | Covering test |
| --- | --- |
| REQ-01 | `DeleteSubscriptionFlowTest.the edit form shows the delete action and the add form does not`; `DeleteSubscriptionViewModelTest.the edit form offers the delete action…`, `…the add form has no delete path` |
| REQ-02 | `DeleteSubscriptionFlowTest.tapping delete asks for confirmation naming that service`; `DeleteSubscriptionViewModelTest.an unsaved rename does not change the record the confirmation names` |
| REQ-03 | `DeleteSubscriptionFlowTest.declining the confirmation keeps the record and the form`; `DeleteSubscriptionViewModelTest.declining the confirmation keeps the record and the form` |
| REQ-04 | `SubscriptionDeletePersistenceTest.deleting one of three removes only that row and leaves the others byte-identical` (raw `SELECT *` dump comparison) |
| REQ-05 | `DeleteSubscriptionFlowTest.confirming removes that row and returns to the list without it` |
| REQ-06 | `SubscriptionDeletePersistenceTest.deleting one of three…` (count 3 → 2) and `DeleteSubscriptionViewModelTest.confirming removes exactly that record and reports it` |
| REQ-07 | `SubscriptionDeletePersistenceTest.the calendar loses the deleted subscription's days`; `DeleteSubscriptionCalendarTest.deleting the only subscription due on a day removes its marker` |
| REQ-08 | `SubscriptionDeletePersistenceTest.the month total drops the deleted subscription's amount`; `DeleteSubscriptionCalendarTest.deleting a subscription drops its amount from the month total` |
| REQ-09 | `DeleteSubscriptionFlowTest.deleting the last subscription shows the empty state with its add action` |
| REQ-10 | `DeleteSubscriptionFlowTest.a refused delete keeps the record and shows an error on the form`; `DeleteSubscriptionViewModelTest.a refused delete…`, `…a row that vanished under the form fails visibly…`; `SubscriptionDeletePersistenceTest.a refused delete…`, `…deleting a row that is already gone fails…` |
| REQ-11 | `SubscriptionDeletePersistenceTest.the deletion survives closing and reopening the database`; the emulator force-stop/relaunch below |
| REQ-12 | `SubscriptionDeletePersistenceTest.an export after the deletion holds the remaining subscriptions only`; the two-export comparison below |

**Manual checks (emulator-5554):** seeded three USD subscriptions through the app's own form — YouTube 199,00 monthly from 10 Dec 2026, Netflix 13,99 monthly from 15 Dec 2026, Adobe 339,00 yearly from 20 Dec 2026; the calendar read 551,99 USD, «3 платежа», markers on 10, 15 and 20. Exported first (SAF picker, `/sdcard/Download/payment-tracker-backup-2026-12-14 (1).json`, «Экспортировано 3 подписки»), opened Netflix, saw «Удалить подписку», declined once (form untouched) and then confirmed; the list came back with YouTube and Adobe only, the calendar read 538,00 USD, «2 платежа» with markers only on 10 and 20, and 15 December said «платежей нет». After `am force-stop` + relaunch both screens still showed the same. Exported again (`…(2).json`, «Экспортировано 2 подписки») and diffed the two files: only `exportedAt` changed and the Netflix entry was removed; the YouTube and Adobe entries were unchanged context lines. Evidence and the diff are in `%TEMP%\payment-tracker-delete-evidence\` (see its `README.md`).

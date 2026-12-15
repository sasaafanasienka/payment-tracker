---
title: 'Users delete a subscription they no longer pay for'
type: feature
ticket: story-users-delete-a-saved-subscription
created: '2026-12-14'
status: done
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

<frozen-after-approval reason="human-owned intent вЂ” do not modify unless human renegotiates">

## Intent

**Traces:** REQ-01, REQ-02, REQ-03, REQ-04, REQ-05, REQ-06, REQ-07, REQ-08, REQ-09, REQ-10, REQ-11, REQ-12; INV-8

**Problem:** A service the user cancelled stays in the list, the calendar and the month totals for ever: the edit form opens a stored row but offers no way to remove it, and clearing the whole app's data is not a way to drop one subscription.

**Approach:** The one edit form gains one delete action. It asks for confirmation naming the stored service; confirming calls a new repository delete for exactly that id and returns to the list, whose existing repository flow already makes the calendar and the month totals recompute. Declining writes nothing.

## Boundaries & Constraints

**Always:** INV-8 вЂ” every byte stays in the on-device database; nothing in this change reaches the network. The Room schema stays version 1 with `app/schemas/вЂ¦/1.json` unchanged; no migration. Money stays integer minor units plus the ISO 4217 code, the interval stays a unit plus a positive count. A delete that affected zero rows is a failure, never a silent success.

**Never:** an undo, a trash folder, a bulk delete, delete by swipe, a delete entry point on the list row or the calendar, a second confirmation screen, or any change to adding, editing, the occurrence maths, FX conversion, and the export and import JSON shape.

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| REQ-01 | HAPPY_PATH | a saved subscription open in the edit form | "РЈРґР°Р»РёС‚СЊ РїРѕРґРїРёСЃРєСѓ" is visible; the add form shows no such action | No error expected |
| REQ-02 | HAPPY_PATH | tap the delete action | dialog asks for confirmation and names that stored service | No error expected |
| REQ-03 | HAPPY_PATH | decline the confirmation | form still open, record still stored, no write issued | No error expected |
| REQ-04 | HAPPY_PATH | confirm with three stored | that row gone, the other two byte-identical | No error expected |
| REQ-05 | HAPPY_PATH | confirm | the list is shown without that row | No error expected |
| REQ-06 | HAPPY_PATH | confirm with three stored | stored count is exactly one lower | No error expected |
| REQ-07 | HAPPY_PATH | delete the only subscription due on a day | that day carries no payment marker | No error expected |
| REQ-08 | MONEY | delete a subscription due this month | the month total drops that amount | No error expected |
| REQ-09 | EMPTY | delete the only stored subscription | the list's empty state with its add action | No error expected |
| REQ-10 | ERROR_CASE | repository refuses the delete, or the row has vanished | form stays open, error shown, record still stored | error text under the form; a refused delete is retryable, a vanished row is terminal |
| REQ-11 | RESTART | delete, kill the process, relaunch | the deleted subscription is absent | No error expected |
| REQ-12 | EXPORT | delete, then export | the JSON carries the remaining subscriptions only | No error expected |

</frozen-after-approval>

## Code Map

- `app/src/main/java/com/diy/paymenttracker/data/SubscriptionDao.kt` вЂ” has `observeAll`, `getAll`, `find`, `count`, `@Insert`, `@Update`. Add one delete query that takes the id and returns the affected row count.
- `app/src/main/java/com/diy/paymenttracker/data/SubscriptionRepository.kt` вЂ” `delete(id)` on the interface; `RoomSubscriptionRepository` mirrors `update`'s shape (0 rows в†’ `Result.failure(SubscriptionGoneException)`, `CancellationException` rethrown, other errors as failure).
- `app/src/main/java/com/diy/paymenttracker/ui/form/SubscriptionDraft.kt` вЂ” `NewSubscriptionUiState` gains `storedName`, `isDeleteDialogVisible`, `isDeleting`, `isDeleted`. `SubscriptionDraft` is untouched: the delete needs only `subscriptionId`.
- `app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionViewModel.kt` вЂ” `onDeleteRequested()`, `onDeleteDismissed()`, `confirmDelete()`, `onDeletedHandled()`, a `DELETE_ERROR` constant; `load()` also records `storedName`.
- `app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionScreen.kt` вЂ” a delete text action only while `state.isEditing` and `draft.subscriptionId != null`, and the Material3 `AlertDialog` while `state.isDeleteDialogVisible`, styled like the import dialog in `SettingsScreen.kt` (lines 219вЂ“241).
- `app/src/main/java/com/diy/paymenttracker/ui/PaymentTrackerApp.kt` вЂ” the `LaunchedEffect` on `formState.isSaved` also closes the form on `isDeleted`; `onDeletedHandled` resets the flag. No other navigation change.
- Read-only: `ui/list/SubscriptionsScreen.kt` (its empty state and `Р”РѕР±Р°РІРёС‚СЊ РїРѕРґРїРёСЃРєСѓ` already exist), `ui/list/SubscriptionsViewModel.kt`, `ui/calendar/CalendarViewModel.kt`, `domain/MonthCalendar.kt`, `domain/MonthTotals.kt` вЂ” all recompute from `observeSubscriptions()`.
- `app/src/test/java/com/diy/paymenttracker/testing/InMemorySubscriptionRepository.kt` plus the fakes in `ui/calendar/CalendarViewModelTest.kt`, `ui/form/NewSubscriptionViewModelTest.kt`, `ui/settings/SettingsViewModelTest.kt` вЂ” they implement the interface, so each needs the new member. Extend, never relax an assertion.

## Tasks & Acceptance

**Execution:**
- [x] `app/src/main/java/com/diy/paymenttracker/data/SubscriptionDao.kt` вЂ” add the id-based delete returning the affected count вЂ” a vanished row must report 0.
- [x] `app/src/main/java/com/diy/paymenttracker/data/SubscriptionRepository.kt` вЂ” add `delete` with the refused/vanished failure path вЂ” REQ-10.
- [x] `app/src/main/java/com/diy/paymenttracker/ui/form/SubscriptionDraft.kt` вЂ” the four new state fields вЂ” REQ-02, REQ-05, REQ-10.
- [x] `app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionViewModel.kt` вЂ” request/dismiss/confirm/handle, storing `storedName` on load вЂ” REQ-01вЂ¦REQ-06, REQ-10.
- [x] `app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionScreen.kt` вЂ” delete action and the confirming dialog вЂ” REQ-01, REQ-02, REQ-03.
- [x] `app/src/main/java/com/diy/paymenttracker/ui/PaymentTrackerApp.kt` вЂ” close the form once the delete succeeds вЂ” REQ-05.
- [x] extend the four test doubles with `delete`, then add the four test classes named in **Verification** вЂ” one case per matrix row.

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
- **`SubscriptionDao`**: `delete(id)` is a `@Query("DELETE FROM subscriptions WHERE id = :id")` returning `Int`, not a `@Delete` on the entity. It takes just the id (no need to read the whole row first), returns the affected count in the same statement, and its 0 is the vanished-row signal the story asks for. Room generates it as one `DELETE`, and `app/schemas/вЂ¦/1.json` is untouched (`AppDatabase` stays version 1, no migration).
- **`RoomSubscriptionRepository.delete`** mirrors `update`: 0 affected rows becomes `SubscriptionGoneException`, `CancellationException` is rethrown, any other exception becomes a failure.
- **`NewSubscriptionUiState`** gained `storedName`, `isDeleteDialogVisible`, `isDeleting`, `isDeleted`. `SubscriptionDraft` is untouched beyond that: the delete needs only its `subscriptionId`. After the third review pass the state also carries `loadFailed` and the terminal `rowGone` flag, so a vanished row disables both save and delete.
- **`NewSubscriptionViewModel`**: `onDeleteRequested()` refuses when the draft carries no stored id (so the add form can never delete) and while a delete is in flight; `onDeleteDismissed()` only closes the dialog; `confirmDelete()` requires the visible dialog and re-checks `isDeleting`; `onDeletedHandled()` clears the finished flag. `load()` now also records `storedName`.
- **`NewSubscriptionScreen`**: the delete action is a 44dp full-width text action in `LedgerColors.Coral` under the save button and its footnote, present only while `state.isEditing` and `draft.subscriptionId != null`. The confirmation is a Material3 `AlertDialog` matching the import one: raised surface, `РЈРґР°Р»РёС‚СЊ РїРѕРґРїРёСЃРєСѓ?` heading, a body naming the stored service, `РЈРґР°Р»РёС‚СЊ` in coral and `РћС‚РјРµРЅР°` in `InkSecondary`. The new parameters default to no-ops so the existing call sites keep compiling; `PaymentTrackerApp` wires all three.
- **`PaymentTrackerApp`**: the `LaunchedEffect` now also closes the form when `formState.isDeleted`, so a confirmed delete lands on the list the same way a save does.
- **No schema change, no network**: no new dependency, no `Repository` write outside Room, nothing in this change touches the network (INV-8).
- **Tests added (22)**: `DeleteSubscriptionViewModelTest` (7), `DeleteSubscriptionFlowTest` (6), `SubscriptionDeletePersistenceTest` (7), `DeleteSubscriptionCalendarTest` (2). The four test doubles (`InMemorySubscriptionRepository` plus the three in-class fakes) gained `delete`; no existing assertion changed.

## Plan Change Log

### 2026-12-15 — third review pass
- Leave rule: back (system and the header arrow) waits for the initial read, an in-flight save and an in-flight delete. The screen asks the view model's current state at press time, so a press just after a write starts no longer closes the form, and the header icon carries the same enabled/disabled semantics.
- A row reported gone by `find`, `update` or `delete` is terminal (`rowGone`): save and delete stay disabled and a second attempt writes nothing. A failed load disables save instead of re-reporting the error, and its reason lives in `NewSubscriptionUiState.loadFailed` rather than a mutable field.
- Stale notes corrected: `SubscriptionGoneException` replaces `NoSuchElementException`; a vanished delete is non-retryable; the delete action needs a stored id, not `isEditing` alone.

## Review Triage Log

## Design Notes

- **One form, one destructive action, no new surface.** The delete action is a full-width text action under the save button and its footnote, present only while `state.isEditing` and `draft.subscriptionId != null`; the add form keeps the exact layout the story shipped. It is not in the header: the header's action slot is the mockup's "РїР»СЋСЃ/РїРѕРёСЃРє" affordance, and a destructive icon there invites the accidental tap the confirmation exists to prevent.
- **The dialog follows the import dialog already in the app**, not a new language: `AlertDialog`, `containerColor = LedgerColors.Raised`, heading in `LedgerText.Heading`, body in `InkSecondary`, dismiss in `InkSecondary`. The confirm label uses `LedgerColors.Coral`, the palette's existing "this money/record goes away" accent that the form's error line already uses; no new colour is invented, and the filled 52dp button stays indigo вЂ” coral never becomes a button fill (DESIGN.md, Colors).
- **The dialog names the stored record, not the draft.** `storedName` is captured in `load()` from the row the form opened, so editing the name field and then deleting still asks about "Netflix" вЂ” the record that is about to go вЂ” instead of a value that was never saved.
- **`isDeleting` guards the confirmation** against a second tap while the write is in flight, and `confirmDelete()` reads the id from `draft.subscriptionId`, so the add path can never delete anything.
- **Failure keeps everything visible**: `DELETE_ERROR` under the form, dialog closed, `isDeleted` false, so a refused write can be retried or left. A row that vanished (`SubscriptionGoneException` from the read, the update or the delete) is different: it sets the terminal `rowGone` flag, shows `OPEN_ERROR`, and leaves both save and delete disabled because no retry can bring the record back. The row itself is untouched either way, because the repository only reports success on a non-zero affected count.
- **No schema change**: the table already has the id the delete names, so `AppDatabase` stays at version 1 and `app/schemas/вЂ¦/1.json` is untouched.

## Verification

**Commands:**
- `.\gradlew.bat assembleDebug testDebugUnitTest --no-daemon --console=plain` -- BUILD SUCCESSFUL; 269 unit tests, 0 failures, 0 errors, 0 skipped (the 247 that existed before stay green, 22 are new), 38 test classes.
- `adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk` -- installs the debug APK for the two-export walkthrough.

**Matrix coverage (each row has a test that ran and passed):**

| Row | Covering test |
| --- | --- |
| REQ-01 | `DeleteSubscriptionFlowTest.the edit form shows the delete action and the add form does not`; `DeleteSubscriptionViewModelTest.the edit form offers the delete actionвЂ¦`, `вЂ¦the add form has no delete path` |
| REQ-02 | `DeleteSubscriptionFlowTest.tapping delete asks for confirmation naming that service`; `DeleteSubscriptionViewModelTest.an unsaved rename does not change the record the confirmation names` |
| REQ-03 | `DeleteSubscriptionFlowTest.declining the confirmation keeps the record and the form`; `DeleteSubscriptionViewModelTest.declining the confirmation keeps the record and the form` |
| REQ-04 | `SubscriptionDeletePersistenceTest.deleting one of three removes only that row and leaves the others byte-identical` (raw `SELECT *` dump comparison) |
| REQ-05 | `DeleteSubscriptionFlowTest.confirming removes that row and returns to the list without it` |
| REQ-06 | `SubscriptionDeletePersistenceTest.deleting one of threeвЂ¦` (count 3 в†’ 2) and `DeleteSubscriptionViewModelTest.confirming removes exactly that record and reports it` |
| REQ-07 | `SubscriptionDeletePersistenceTest.the calendar loses the deleted subscription's days`; `DeleteSubscriptionCalendarTest.deleting the only subscription due on a day removes its marker` |
| REQ-08 | `SubscriptionDeletePersistenceTest.the month total drops the deleted subscription's amount`; `DeleteSubscriptionCalendarTest.deleting a subscription drops its amount from the month total` |
| REQ-09 | `DeleteSubscriptionFlowTest.deleting the last subscription shows the empty state with its add action` |
| REQ-10 | `DeleteSubscriptionFlowTest.a refused delete keeps the record and shows an error on the form`; `DeleteSubscriptionViewModelTest.a refused deleteвЂ¦`, `вЂ¦a row that vanished under the form fails visiblyвЂ¦`; `SubscriptionDeletePersistenceTest.a refused deleteвЂ¦`, `вЂ¦deleting a row that is already gone failsвЂ¦` |
| REQ-11 | `SubscriptionDeletePersistenceTest.the deletion survives closing and reopening the database`; the emulator force-stop/relaunch below |
| REQ-12 | `SubscriptionDeletePersistenceTest.an export after the deletion holds the remaining subscriptions only`; the two-export comparison below |

**Manual checks (emulator-5554):** seeded three USD subscriptions through the app's own form вЂ” YouTube 199,00 monthly from 10 Dec 2026, Netflix 13,99 monthly from 15 Dec 2026, Adobe 339,00 yearly from 20 Dec 2026; the calendar read 551,99 USD, В«3 РїР»Р°С‚РµР¶Р°В», markers on 10, 15 and 20. Exported first (SAF picker, `/sdcard/Download/payment-tracker-backup-2026-12-14 (1).json`, В«Р­РєСЃРїРѕСЂС‚РёСЂРѕРІР°РЅРѕ 3 РїРѕРґРїРёСЃРєРёВ»), opened Netflix, saw В«РЈРґР°Р»РёС‚СЊ РїРѕРґРїРёСЃРєСѓВ», declined once (form untouched) and then confirmed; the list came back with YouTube and Adobe only, the calendar read 538,00 USD, В«2 РїР»Р°С‚РµР¶Р°В» with markers only on 10 and 20, and 15 December said В«РїР»Р°С‚РµР¶РµР№ РЅРµС‚В». After `am force-stop` + relaunch both screens still showed the same. Exported again (`вЂ¦(2).json`, В«Р­РєСЃРїРѕСЂС‚РёСЂРѕРІР°РЅРѕ 2 РїРѕРґРїРёСЃРєРёВ») and diffed the two files: only `exportedAt` changed and the Netflix entry was removed; the YouTube and Adobe entries were unchanged context lines. Evidence and the diff are in `%TEMP%\payment-tracker-delete-evidence\` (see its `README.md`).

## Code Review

### 2026-12-14

**Summary:** 0 decision-needed, 15 patch, 0 defer, 3 rejected. Four lenses (blind hunter, edge cases, verification gaps, intent alignment) reviewed the edit + delete change; the first is high.

- [x] [Review][Patch] Edit form inserts a new row whenever the save has no subscription id вЂ” branch the save on the form's mode (editingId), not on draft.subscriptionId; a missing id is an error state, never an insert [app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionViewModel.kt:62]
- [x] [Review][Patch] Save and delete can interleave on one row вЂ” add !isDeleting to canSave and an isSaving guard to onDeleteRequested/confirmDelete [app/src/main/java/com/diy/paymenttracker/ui/form/SubscriptionDraft.kt:113]
- [x] [Review][Patch] The production composition is unexercised; EditFlow/DeleteFlow duplicate PaymentTrackerApp's wiring вЂ” add a Robolectric test over the real composable: edit, back, add, and confirmed delete back to the list [app/src/main/java/com/diy/paymenttracker/ui/PaymentTrackerApp.kt:100]
- [x] [Review][Patch] Calendar recompute is asserted against hand-built state, bypassing CalendarViewModel вЂ” route both checks through the real view model, including converted totals and the empty state [app/src/test/java/com/diy/paymenttracker/ui/calendar/DeleteSubscriptionCalendarTest.kt:105]
- [x] [Review][Patch] A failed delete reports nothing once the form is closed вЂ” keep the form open while a delete is in flight so REQ-10's message can appear [app/src/main/java/com/diy/paymenttracker/ui/PaymentTrackerApp.kt:132]
- [x] [Review][Patch] Delete is offered where there is nothing to delete, and a vanished row is presented as retryable вЂ” show the action only with a stored id and give that state its own message [app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionScreen.kt:180]
- [x] [Review][Patch] No in-flight or success state for the delete write вЂ” disable and relabel the action while deleting [app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionScreen.kt:203]
- [x] [Review][Patch] Pre-fill round-trip is proven only for two-decimal currencies вЂ” add a zero-decimal (JPY) round trip through the form [app/src/test/java/com/diy/paymenttracker/ui/form/EditSubscriptionViewModelTest.kt]
- [x] [Review][Patch] The new modes and entry points are missing from their own screen tests вЂ” extend NewSubscriptionScreenTest and SubscriptionsScreenTest [app/src/test/java/com/diy/paymenttracker/ui/form/NewSubscriptionScreenTest.kt]
- [x] [Review][Patch] Delete is verified on one currency and one interval вЂ” cover an annual and a foreign-currency delete in the totals tests [app/src/test/java/com/diy/paymenttracker/data/SubscriptionDeletePersistenceTest.kt]
- [x] [Review][Patch] Dialog dismissal outside the cancel button is untested вЂ” drive onDismissRequest [app/src/test/java/com/diy/paymenttracker/ui/form/DeleteSubscriptionFlowTest.kt]
- [x] [Review][Patch] The new delete control fails basic accessibility вЂ” description, 48 dp target, distinguishable disabled state [app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionScreen.kt:203]
- [x] [Review][Patch] Stale KDoc describing the edit-mode surface вЂ” it says only the title and save label change [app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionScreen.kt:276]
- [x] [Review][Patch] Dead storedName fallback and an unhandled blank stored name вЂ” drop the unreachable fallback, render a blank name safely [app/src/main/java/com/diy/paymenttracker/ui/form/SubscriptionDraft.kt:101]
- [x] [Review][Patch] Nothing guards the schema staying at version 1 вЂ” assert the version and a migration-free open [app/src/test/java/com/diy/paymenttracker/data/SubscriptionDeletePersistenceTest.kt]

**Rejected**

- false вЂ” "B-REQ-12 write a file is proven as text only": the SAF/JsonFileStore path is unchanged by this diff; the payload it carries is the changed part and is tested.
- low, not worth fixing вЂ” "typing before the load completes is overwritten": the window is the load duration and no data is lost permanently; a fix adds UI states beyond a direct correction.
- low, not worth fixing вЂ” "transient empty-draft render in edit mode": a sub-second flash with save already disabled.

### 2026-12-15 (re-review of the fixes)

**Summary:** 0 decision-needed, 11 patch, 0 defer, 2 rejected. Second pass over the fixes themselves; no high finding, the original defect is gone. The remaining issues are one misreported error state, two dead-or-hidden controls, and test gaps.

- [x] [Review][Patch] The retryable load failure is unpinned and reported as a deletion — give the fake a failing find, and have save report the load failure rather than the vanished-row message [app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionViewModel.kt:62]
- [x] [Review][Patch] The delete action stays live during an in-flight save — disable it on isSaving as well [app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionScreen.kt:188]
- [x] [Review][Patch] An in-flight save can be abandoned, hiding SAVE_ERROR — apply the same leave policy as the delete [app/src/main/java/com/diy/paymenttracker/ui/PaymentTrackerApp.kt:113]
- [x] [Review][Patch] The real-app test does not exercise the guards it was written for — cover a failed delete with a back attempt during it [app/src/test/java/com/diy/paymenttracker/ui/PaymentTrackerAppTest.kt]
- [x] [Review][Patch] The blank-name test cannot detect the fallback's return — use storedName = null with a distinct draft name and assert the draft name's absence [app/src/test/java/com/diy/paymenttracker/ui/form/NewSubscriptionScreenTest.kt:171]
- [x] [Review][Patch] A row that vanishes after load is invited to retry — carry a row-gone reason through update/delete failures [app/src/main/java/com/diy/paymenttracker/data/SubscriptionRepository.kt]
- [x] [Review][Patch] The schema test proves fresh creation, not a migration-free reopen — reopen the same file and assert the seeded row survives [app/src/test/java/com/diy/paymenttracker/data/SubscriptionDeletePersistenceTest.kt]
- [x] [Review][Patch] schemaFile() fails opaquely — assert with both candidate paths in the message [app/src/test/java/com/diy/paymenttracker/data/SubscriptionDeletePersistenceTest.kt:396]
- [x] [Review][Patch] The annual totals assertion can pass vacuously — assert the pre-delete annual total first [app/src/test/java/com/diy/paymenttracker/data/SubscriptionDeletePersistenceTest.kt:326]
- [x] [Review][Patch] Back blocking lives in three places — collapse to one source of truth [app/src/main/java/com/diy/paymenttracker/ui/PaymentTrackerApp.kt:68]
- [x] [Review][Patch] No retry-after-refusal coverage — flip the repository from failing to succeeding and confirm the retry removes the row [app/src/test/java/com/diy/paymenttracker/ui/form/DeleteSubscriptionFlowTest.kt]

**Rejected**

- low, not worth fixing — "the error text can sit off-screen in the scrollable form": a persistent error area is a UI change beyond a direct correction, and the forms are short enough to keep it visible.
- low, not worth fixing — "LOAD_ERROR promises a retry with no control": leaving the form and reopening the row is the retry, and changing only the copy is cosmetic.

### 2026-12-15 (third pass, over the second round)

**Summary:** 0 decision-needed, 10 patch, 0 defer, 0 rejected. Verification lens found no gaps this time. What is left is the unfinished half of the previous round's fixes and documentation drift; nothing high, nothing that loses data.

- [x] [Review][Patch] A vanished row still offers controls that can only fail — after `SubscriptionGoneException` the draft keeps its id, `canSave` stays true and the delete action stays enabled, so both retry a row that is gone. Make the gone outcome terminal in state and disable both [app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionViewModel.kt:81]
- [x] [Review][Patch] A failed load turns the primary button into a no-op — `canSave` ignores the failed load, so the user fills the form and pressing save only re-reports the error. Disable save while the load has failed, or retry the read from it [app/src/main/java/com/diy/paymenttracker/ui/form/SubscriptionDraft.kt:116]
- [x] [Review][Patch] `canLeave` omits `isLoading` — back during the initial read leaves and discards `LOAD_ERROR` [app/src/main/java/com/diy/paymenttracker/ui/form/SubscriptionDraft.kt:120]
- [x] [Review][Patch] The back guard reads state delivered to composition, so a press just after starting a write still closes the form — decide against the view model's current state and test that window [app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionScreen.kt:98]
- [x] [Review][Patch] The header back button has no disabled state, so it announces an actionable "Назад" that does nothing during a write [app/src/main/java/com/diy/paymenttracker/ui/components/LedgerComponents.kt:92]
- [x] [Review][Patch] The enable rule is expressed twice inside `DeleteAction` — the caller passes `canLeave`, which already excludes `isDeleting`, and the widget re-derives it [app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionScreen.kt:190]
- [x] [Review][Patch] No app-level coverage for the save side of the leave policy — add the save analogue of the failed-delete back test [app/src/test/java/com/diy/paymenttracker/data/../ui/PaymentTrackerAppTest.kt]
- [x] [Review][Patch] The schema reopen test asserts three fields of the seeded row — assert the whole `Subscription` so currency, interval and date cannot drift [app/src/test/java/com/diy/paymenttracker/data/SubscriptionDeletePersistenceTest.kt:311]
- [x] [Review][Patch] `loadFailed` is a mutable field assigned inside reducer lambdas — carry the reason in the state instead [app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionViewModel.kt:37]
- [x] [Review][Patch] The story plans still describe the old behaviour — `NoSuchElementException`, a retryable vanished delete, and an action shown on `isEditing` alone [app/_bmad-output plans:47, :59, :94]

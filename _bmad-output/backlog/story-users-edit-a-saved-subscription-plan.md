---
title: 'Users edit a saved subscription'
type: feature
ticket: story-users-edit-a-saved-subscription
created: '2026-12-14'
status: done
baseline_revision: 'faf52502afc186dd715a10e9e16306bca2f80fd7'
route: full
route_source: auto
risk: medium
review: ''
review_source: ''
lenses_ran: []
review_loop_iteration: 0
context: ["AGENTS.md", "DESIGN.md", "_bmad-output/design/key-screens.html"]
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** REQ-01, REQ-02, REQ-03, REQ-04, REQ-05, REQ-06, REQ-07, REQ-08, REQ-09, REQ-10, REQ-11, REQ-12; INV-1, INV-2, INV-3, INV-8

**Problem:** A saved subscription can only be deleted and re-entered: a typo in the name, a new price or a changed interval has no in-place correction, so the user loses the row identity and retypes everything. The add form already validates and stores exactly the six fields an edit needs.

**Approach:** One record, one form. A tap on a Подписки row opens the existing `NewSubscriptionScreen` in edit mode, pre-filled from the stored row; saving rewrites that row's columns through a new `UPDATE` path and never inserts. The list and the calendar already read `observeSubscriptions()`, so both follow the write with no extra plumbing. Reuses `SubscriptionDraft` for validation, `NewSubscriptionViewModel` for save/error handling, and the screen's own layout and Ledger styling untouched.

## Boundaries & Constraints

**Always:** INV-1 — store the edited amount as integer minor units plus the ISO 4217 code, never a decimal. INV-2 — keep the payment's original amount and currency as entered. INV-3 — keep the interval as a unit plus a positive count, never a day total. INV-8 — every byte stays in the on-device database; no network call anywhere in this change. The Room schema stays version 1 with `app/schemas/…/1.json` unchanged.

**Never:** delete a subscription, duplicate one, keep a history of past paid amounts, add a second form screen, add an edit entry point on the calendar, change the add path's behaviour, the occurrence maths, month totals, FX conversion, or the export/import JSON shape.

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| REQ-01 | HAPPY_PATH | tap a saved row | the form opens holding that row's six values | No error expected |
| REQ-02 | HAPPY_PATH | edit form open | name, amount, currency, interval unit, interval count, first payment date fields | No error expected |
| REQ-03 | HAPPY_PATH | change the amount, save | the same row is rewritten; row count unchanged | No error expected |
| REQ-04 | HAPPY_PATH | back to the list | edited row shows new values; every other row identical | No error expected |
| REQ-05 | HAPPY_PATH | interval month → 30 days, save | that subscription's calendar days follow the new schedule | No error expected |
| REQ-06 | MONEY | save "12,34" in USD | stored as `1234` minor units + `USD` | No error expected |
| REQ-07 | VALIDATION | cleared name | save stays disabled | No error expected |
| REQ-08 | VALIDATION | amount 0 | save stays disabled | No error expected |
| REQ-09 | VALIDATION | interval count 0 | save stays disabled | No error expected |
| REQ-10 | EDGE_CASE | change a field, leave the form | stored row unchanged, no write issued | No error expected |
| REQ-11 | ERROR_CASE | repository refuses the update | form stays open, error message shown, nothing written | error text under the form; a refused write is retryable, a vanished row is terminal |
| REQ-12 | RESTART | edit, kill the process, relaunch | edited values are shown | No error expected |

</frozen-after-approval>

## Code Map

- `app/src/main/java/com/diy/paymenttracker/data/SubscriptionDao.kt` — `@Insert` only today; add `@Update` (row count) and a `find(id)` query. Keep `observeAll`/`getAll`/`count` untouched.
- `app/src/main/java/com/diy/paymenttracker/data/SubscriptionRepository.kt` — the seam the form already calls; add `find(id)` and `update(subscription)`; the Room impl mirrors `add`'s `CancellationException` rethrow and turns 0 affected rows into a failure.
- `app/src/main/java/com/diy/paymenttracker/data/SubscriptionMappings.kt` — `toEntity()`/`toDomain()` already carry `id`; reuse, do not touch.
- `app/src/main/java/com/diy/paymenttracker/ui/form/SubscriptionDraft.kt` — holds every validation rule; add `subscriptionId`, a `from(subscription)` factory (`Money.formatAmount` for the text), and `isEditing`/`isLoading` on `NewSubscriptionUiState`.
- `app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionViewModel.kt` — add an `editingId` constructor argument, load the row on init, and dispatch add vs update in `save()`.
- `app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionScreen.kt` — reuse whole; only the header title and the save label come from `state.isEditing`. Do not restyle anything.
- `app/src/main/java/com/diy/paymenttracker/ui/list/SubscriptionsScreen.kt` — add `onSubscriptionClick: (Subscription) -> Unit = {}` and make the row clickable; the row's visuals stay byte-identical to the mockup.
- `app/src/main/java/com/diy/paymenttracker/ui/PaymentTrackerApp.kt` — remember the editing id beside `showForm`, open the form from a row, and key the form ViewModel per session.
- `app/src/test/java/com/diy/paymenttracker/ui/settings/SettingsViewModelTest.kt`, `.../ui/calendar/CalendarViewModelTest.kt`, `.../ui/form/NewSubscriptionViewModelTest.kt` — their `SubscriptionRepository` fakes need the two new members. Extend, never relax an assertion.
- `app/src/main/java/com/diy/paymenttracker/ui/calendar/CalendarViewModel.kt`, `domain/MonthCalendar.kt`, `domain/PaymentSchedule.kt` — read-only: the calendar already recomputes from the repository flow.

## Tasks & Acceptance

**Execution:**
- [x] `app/src/main/java/com/diy/paymenttracker/data/SubscriptionDao.kt` — add `@Update` and `find(id)` — the only writer Room needs for an in-place edit.
- [x] `app/src/main/java/com/diy/paymenttracker/data/SubscriptionRepository.kt` — add `find`/`update` with a `Result` failure for a refused write and for a vanished row — REQ-11.
- [x] `app/src/main/java/com/diy/paymenttracker/ui/form/SubscriptionDraft.kt` — `subscriptionId`, `from(subscription)`, `isEditing`, `isLoading` — REQ-01, REQ-02, REQ-06.
- [x] `app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionViewModel.kt` — load on open, update on save, same error path — REQ-01, REQ-03, REQ-11.
- [x] `app/src/main/java/com/diy/paymenttracker/ui/form/NewSubscriptionScreen.kt` — title and button label follow `isEditing` — REQ-01.
- [x] `app/src/main/java/com/diy/paymenttracker/ui/list/SubscriptionsScreen.kt` — row tap callback — REQ-01.
- [x] `app/src/main/java/com/diy/paymenttracker/ui/PaymentTrackerApp.kt` — wire list → form → back, one ViewModel per open — REQ-01, REQ-04, REQ-10.
- [x] update the three existing test fakes, then add `EditSubscriptionFlowTest`, `EditSubscriptionViewModelTest`, `EditSubscriptionPersistenceTest`, `EditSubscriptionCalendarTest` — one case per verification-table row.

**Acceptance Criteria:**
- REQ-01: WHEN the user taps a saved row, the app shall open the form holding that subscription's current values.
- REQ-02: WHEN the edit form opens, the app shall show all six fields.
- REQ-03: WHEN the user saves valid changes, the app shall rewrite that record and leave the subscription count unchanged.
- REQ-04: WHEN the user returns to the list, the app shall show the edited values on that row and leave every other row unchanged.
- REQ-05: WHEN the saved interval or first payment date changes, the app shall recompute that subscription's due days from the new values.
- REQ-06: WHEN the app stores an edited amount, the app shall store integer minor units plus the ISO 4217 code.
- REQ-07: IF the edited name is empty, THEN the app shall keep the save action disabled.
- REQ-08: IF the edited amount is zero or negative, THEN the app shall keep the save action disabled.
- REQ-09: IF the edited interval count is not a whole number of one or more, THEN the app shall keep the save action disabled.
- REQ-10: IF the user leaves the edit form without saving, THEN the app shall keep the stored subscription unchanged.
- REQ-11: IF the app cannot write the edited subscription, THEN the app shall keep the form open and show an error message.
- REQ-12: WHEN the user restarts the app after an edit, the app shall show the edited values.

## Implementation Notes

- Implemented directly from this plan (no subagent was available at this delegation depth).
- **`SubscriptionDao`**: added `find(id)` and `@Update update(entity): Int`. `@Update` returns the affected row count, so a vanished row is visible instead of silently "succeeding".
- **`SubscriptionRepository`**: added `find` and `update`; `RoomSubscriptionRepository.update` maps 0 rows to `Result.failure(SubscriptionGoneException)`, and mirrors `add`'s `CancellationException` rethrow.
- **`SubscriptionDraft`**: gained `subscriptionId: Long? = null` (last parameter, so no existing call site moved), `SubscriptionDraft.from(subscription)` for the pre-fill, and `toSubscription()` now sets `id = subscriptionId ?: 0L`. `NewSubscriptionUiState` gained `isEditing` and `isLoading`; `canSave` also waits for the load.
- **`NewSubscriptionViewModel`**: new optional `editingId` constructor argument. `init` reads the row through `repository.find` (not a passed-in record, so a recreated ViewModel after process death still fills the form); a missing row sets `OPEN_ERROR`, records the terminal `rowGone` state and leaves the draft invalid. `save()` picks `repository.update` when `draft.subscriptionId != null`, otherwise `repository.add`, and keeps the add path's `SAVE_ERROR`; an update that reports `SubscriptionGoneException` also sets `rowGone`, so a second save writes nothing.
- **`NewSubscriptionScreen`**: unchanged layout; the header reads `Изменить подписку` and the button `Сохранить изменения` when `state.isEditing`. Added `contentDescription = "Назад"` to the icon-only back button (matches the mockup's `aria-label="Назад"` and makes the surface reachable from a test). No colors, spacing or shapes touched.
- **`SubscriptionsScreen`**: `onSubscriptionClick` (default no-op) and `Modifier.clickable` on the row; the row's visuals are untouched, as the mockup has no edit affordance. The header plus button gained `contentDescription = "Добавить подписку"`.
- **`PaymentTrackerApp`**: `editingId` is `rememberSaveable` (`0` means "adding", Room ids start at 1), the form ViewModel is keyed per `formSession` and constructed with the editing id, and `BackHandler` leaving the form writes nothing.
- **No schema change**: `AppDatabase` stays at version 1; `app/schemas/…/1.json` untouched. No network call was added (INV-8).
- **Test doubles**: the three existing `SubscriptionRepository` fakes gained `find`/`update` without relaxing a single assertion; a shared `testing/InMemorySubscriptionRepository` backs the new view-model, flow and calendar tests.
- **Tests added (27)**: `EditSubscriptionViewModelTest` (9), `EditSubscriptionFlowTest` (8), `SubscriptionEditPersistenceTest` (8), `EditSubscriptionCalendarTest` (2).
- **Deliberate interpretation**: `amountText` in the pre-filled draft uses `Money.formatAmount`, so a USD row shows `13,99` (the app's own display format) and still parses back to 1399. On the emulator the edited amount was typed as `14.99` with a dot because `adb shell input text` cannot type a comma reliably; the form accepts both separators and the list/export show the canonical `14,99`.
- Step-04 review was left to the lead, as instructed.
- After the walkthrough, the APK was rebuilt from the final sources and reinstalled; the edited record (Netflix 1499 / DAY 30, Adobe untouched) was still there after a force-stop, so the evidence and the final binary agree.

## Plan Change Log

### 2026-12-15 — third review pass
- Leave rule: the form's back (system and header arrow) waits for the initial read and for either write, and the screen asks the view model's current state at press time rather than the state delivered to composition. The header icon now carries an enabled/disabled state.
- A failed load keeps `canSave == false` (its reason lives in `NewSubscriptionUiState.loadFailed`), and a row reported gone by `find` or `update` is terminal (`rowGone`), so save stays disabled and a second attempt writes nothing.
- Stale notes corrected: `SubscriptionGoneException` replaces `NoSuchElementException`; a vanished row is not a retryable write failure.

## Review Triage Log

## Design Notes

- **One form, two modes.** `NewSubscriptionScreen` keeps its layout and gains no visual variant: `state.isEditing` only swaps the header text (`Новая подписка` → `Изменить подписку`) and the button label (`Сохранить подписку` → `Сохранить изменения`). The Ledger fields, spacing, preview box and error text stay exactly as built, which is what "looks like the existing form" means here.
- **Identity, not a new row.** The draft carries `subscriptionId`; `toSubscription()` puts it into `Subscription.id`, and the repository writes with Room's `@Update` on that primary key. Nothing deletes and re-inserts, so the row id (and therefore the list position among equal dates) does not move. `save()` picks the branch by `draft.subscriptionId != null`, so the add path is untouched (`id = 0` → `@Insert`).
- **Prefill text uses the app's own money format.** `Money.formatAmount(1399, "USD")` → `"13,99"`, which `Money.parseMinorUnits` reads back as `1399`; a zero-decimal currency such as JPY round-trips as `"1200"`.
- **Loading the row.** The ViewModel takes the id (not the whole record) and reads it through `repository.find(id)`, so a recreated ViewModel after process death still fills the form; a missing row leaves the draft invalid, save disabled, and the open error shown.
- **Zero affected rows is a failure.** `@Update` returns 0 when the row vanished; that must surface as REQ-11's error rather than a silent "saved". The form treats it as terminal (`rowGone`), so a second save cannot rewrite a row that is no longer stored.
- **No schema change.** The columns already hold exactly what an edit writes, so `AppDatabase` stays at version 1 and `app/schemas/…/1.json` is untouched.

## Verification

**Commands:**
- `.\gradlew.bat assembleDebug testDebugUnitTest --no-daemon --console=plain` -- BUILD SUCCESSFUL; 247 unit tests, 0 failures, 0 skipped (the 220 that existed before stay green, 27 are new).
- `adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk` -- installs the debug APK for the walkthrough.

**Matrix coverage (each row has a test that ran and passed):**

| Row | Covering test |
| --- | --- |
| REQ-01 | `EditSubscriptionFlowTest.tapping a saved row opens the form filled with that row's values`; `EditSubscriptionViewModelTest.the edit form opens pre-filled from the stored row` |
| REQ-02 | `EditSubscriptionFlowTest.tapping a saved row opens the form filled with that row's values` |
| REQ-03 | `SubscriptionEditPersistenceTest.an edit rewrites one row and leaves the count and every other row untouched`; `EditSubscriptionFlowTest.saving an edit rewrites that row and leaves the other rows untouched` |
| REQ-04 | `SubscriptionEditPersistenceTest.an edit rewrites one row…` (raw `SELECT *` dump comparison) and the flow test above |
| REQ-05 | `SubscriptionEditPersistenceTest.an edited interval moves the calendar markers…`, `…first payment date recomputes…`; `EditSubscriptionCalendarTest` (2 cases, rendered dots) |
| REQ-06 | `SubscriptionEditPersistenceTest.12,34 typed into the edit form is stored as 1234 minor units with the currency code` |
| REQ-07 | `EditSubscriptionFlowTest.clearing the name keeps the edited save action disabled`; `EditSubscriptionViewModelTest.the edit mode keeps the same three save rules` |
| REQ-08 | `EditSubscriptionFlowTest.a zero amount keeps the edited save action disabled`; same VM test |
| REQ-09 | `EditSubscriptionFlowTest.a zero interval count keeps the edited save action disabled`; same VM test |
| REQ-10 | `EditSubscriptionFlowTest.leaving the edit form without saving keeps the stored values`; `EditSubscriptionViewModelTest.leaving the edit form without saving never writes` |
| REQ-11 | `EditSubscriptionFlowTest.a refused write keeps the edit form open with an error`; `EditSubscriptionViewModelTest.a refused edit keeps the form open…`; `SubscriptionEditPersistenceTest.a refused update…` |
| REQ-12 | `SubscriptionEditPersistenceTest.the edited values survive closing and reopening the database`; the emulator force-stop/relaunch below |

**Manual checks (done on emulator-5554):** seeded Netflix (13,99 USD, monthly) and Adobe (339,00 USD, yearly); opened Netflix, saw the pre-filled edit form, changed the amount to 14,99 and the interval to every 30 days, saved; the list kept two rows with Adobe untouched, December's total moved 352,99 → 353,99 USD, January's marker moved from the 14th to the 13th and the old day went to "платежей нет"; force-stopped and relaunched with both screens still edited; exported through the SAF picker and the JSON carried `amountMinor: 1499` and `interval: {unit: DAY, count: 30}`. Evidence in `%TEMP%\payment-tracker-edit-evidence\`.

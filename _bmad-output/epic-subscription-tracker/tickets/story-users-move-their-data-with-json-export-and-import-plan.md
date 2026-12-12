---
title: 'Story 4 — Users move their data with JSON export and import'
type: feature
ticket: '4'
created: '2026-12-12'
status: built
baseline_revision: '6b3253a94b1210c7788fd6ca89f9e872862599d3'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: []
review_loop_iteration: 0
context: ['AGENTS.md', 'DESIGN.md', '_bmad-output/design/key-screens.html', '_bmad-output/epic-subscription-tracker/tickets/story-users-move-their-data-with-json-export-and-import.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** REQ-35, REQ-36, REQ-37, REQ-38, REQ-39, REQ-40, REQ-41, REQ-42, REQ-43, REQ-44, REQ-45; INV-1, INV-3, INV-8; OKR-1

**Problem:** Every subscription and every setting live on one phone: a lost device or a reinstall loses the whole calendar. Nothing in the app can write or read a file, and the base currency story 3 introduced sits outside Room, so a naive export would restore subscriptions but silently lose the currency they are converted into.

**Approach:** Two Настройки rows wired to the SAF pickers (`CreateDocument` for export, `OpenDocument` for import) over one versioned JSON document — `schemaVersion: 1`, integer `amountMinor` with `currency`, `interval: {unit, count}`, ISO `firstPaymentDate`, and `settings.baseCurrency`. Export encodes a snapshot of the repository plus the base currency; import reads the whole file, validates every field strictly before writing anything, asks for confirmation, then replaces all rows in one Room transaction and writes the base currency only after it commits.

## Boundaries & Constraints

**Always:** INV-1 — money in the file is an integer number of minor units plus an ISO 4217 code, and no `Float`/`Double` appears in the format, the parser or the writer (a JSON `13.99` is a rejection, not a rounding). INV-3 — the interval is `{unit, count}` with `unit` in `DAY|WEEK|MONTH|YEAR`, so `{DAY, 30}` stays 30 days. INV-8 — the app writes only where the picker points and reads only what the picker returns; no network, no upload, no new permission, `allowBackup="false"` unchanged. REQ-42/REQ-43 — an invalid document changes nothing: validation runs before any write, and the replacement itself is a single Room transaction.

**Never:** a Room schema change or a migration (`AppDatabase` stays version 1, `app/schemas/…/1.json` byte-identical); the rate cache in the file (refetchable, per the ticket's note); ids in the format; a partial import; a base-currency write before the subscriptions commit; hand-built JSON strings; a storage permission; a second network call; editing or deleting subscriptions, categories, reminders, search, filter chips, the Отчёты tab.

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| REQ-35 | HAPPY_PATH | Tap «Экспорт в JSON», pick a destination | One file holding every subscription and `settings.baseCurrency` | — |
| REQ-36 | HAPPY_PATH | Tap «Экспорт в JSON» | `CreateDocument("application/json")` opens with `payment-tracker-backup-YYYY-MM-DD.json` | Picker dismissed → nothing happens |
| REQ-37 | HAPPY_PATH | A saved 13.99 USD monthly subscription | `"amountMinor": 1399`, `"currency": "USD"`, `"interval": {"unit":"MONTH","count":1}`, `"firstPaymentDate":"2026-10-15"` | — |
| REQ-38 | ERROR_CASE | The destination URI cannot be opened for writing | An error message in Настройки; subscriptions and settings unchanged | Message, no crash, no state change |
| REQ-39 | HAPPY_PATH | Pick a valid file | Dialog naming the file's subscription count and saying current data will be replaced; no write yet | — |
| REQ-40 | ERROR_CASE | Cancel the dialog | No replace call; rows and base currency unchanged | «Импорт отменён» |
| REQ-41 | HAPPY_PATH | Confirm the dialog | Previous rows gone, the file's rows and base currency in place | — |
| REQ-42 | ERROR_CASE | Malformed JSON / missing key / unknown unit / zero count | One error message naming the problem; existing rows intact | Message, no dialog, no write |
| REQ-43 | ERROR_CASE | `"amountMinor": 13.99` or `"1399"` | Whole file rejected, message names the amount | Message, no write |
| REQ-44 | HAPPY_PATH | Export → wipe → import, incl. `{DAY, 30}` and 1200 JPY | Identical rows, intervals, dates, next-due dates and base currency | — |
| REQ-45 | HAPPY_PATH | A successful import of N rows | «Импортировано N подписок» in the Russian plural | — |
| INV-3 | EDGE | `{DAY, 30}` in the file | Restored as `IntervalUnit.DAY` × 30, never `MONTH` × 1 | — |
| EDGE | EDGE | `schemaVersion: 2` / missing / `"1"` | Rejected; the message names the version found | Message |
| EDGE | EDGE | Unknown extra key, e.g. `"notes"` | Accepted, ignored | — |
| EDGE | EDGE | `"subscriptions": []` | Written and imported as an empty state | — |
| EDGE | EDGE | Cyrillic name `Яндекс Плюс` | Round-trips unchanged through UTF-8 | — |
| EDGE | EDGE | A duplicate primary key inside the replace batch | The Room transaction rolls back; the previous rows survive | Failure returned, data intact |

</frozen-after-approval>

## Code Map

Reuse, do not restructure: `domain/Subscription.kt` (id/name/`amountMinor`/`currency`/`intervalUnit`/`intervalCount`/`firstPaymentDate`), `domain/IntervalUnit.kt` (`DAY|WEEK|MONTH|YEAR` — the file's unit vocabulary), `domain/Money.kt` (`fractionDigits` — JPY is 0, so 1200 minor units is ¥1200), `data/SubscriptionDao.kt` (`getAll`, ordered by `first_payment_date, id`), `data/SubscriptionMappings.kt` (`toDomain`/`toEntity`, both `internal` in `com.diy.paymenttracker.data`), `data/settings/SettingsRepository.kt` (`baseCurrency`, `setBaseCurrency`, `InMemorySettingsRepository` for tests), `data/AppDatabase.kt` (add one `abstract fun` for the transfer DAO; version 1 untouched), `PaymentTrackerApplication.kt` (`AppContainer` — the only place to wire a `ContentResolver`), `ui/settings/SettingsScreen.kt` (`SettingsCard`/`SettingsRow`, `DropdownMenu`, the `state.rateMessage` pattern for an error line), `ui/components/LedgerIcons.kt` (canvas glyphs: add an export and an import arrow), `ui/PaymentTrackerApp.kt` (where the SAF launchers can live: it is inside `ComponentActivity`'s composition), `ui/RussianPlurals.kt` for «N подписок».

New: `domain/Backup.kt` (`Backup(baseCurrency, subscriptions)`, `BackupFormatException`), `data/transfer/BackupJson.kt` (encode/decode, strict reader, human Russian messages), `data/transfer/SubscriptionTransfer.kt` + `SubscriptionTransferDao.kt` (read all / delete all / insert all, `database.withTransaction`), `data/transfer/BackupRepository.kt` (`export`, `parse`, `replace`), `data/transfer/JsonFileStore.kt` (`interface` + `AndroidJsonFileStore` over `ContentResolver`), `ui/settings/BackupViewModel.kt` (`BackupUiState`, `PendingImport`), tests under `app/src/test/java/com/diy/paymenttracker/{data/transfer,ui/settings}`.

Do not change: `SubscriptionEntity`, `SubscriptionDao`, the existing `RoomSubscriptionRepository`, `SubscriptionDraft`, `PaymentSchedule`, `MonthCalendar`, `Money`'s formatting, `FxRatesRepository`, `SettingsViewModel`, `SettingsUiState`, `app/schemas/**/1.json`, `AndroidManifest.xml`.

## Tasks & Acceptance

**Execution:**
- [x] `app/src/test/java/com/diy/paymenttracker/data/SubscriptionPersistenceTest.kt` — leave untouched; the new DAO is separate, so no existing fake changes.
- [x] `domain/Backup.kt` — the parsed document plus the one exception type that carries a human message — REQ-42
- [x] `data/transfer/BackupJson.kt` — `encode(baseCurrency, subscriptions, exportedAt)` to indented UTF-8 JSON; `decode(text)` strict on every known key, tolerant of unknown ones, integer-only amounts and counts, ISO dates, unit vocabulary, 1-based row numbers in messages — REQ-37, REQ-42, REQ-43, REQ-44, INV-1, INV-3
- [x] `data/transfer/SubscriptionTransferDao.kt`, `data/transfer/SubscriptionTransfer.kt` — `getAll`/`deleteAll`/`insertAll` and a `replaceAll` wrapped in `RoomDatabase.withTransaction` — REQ-41, REQ-42
- [x] `data/transfer/BackupRepository.kt` — `export()` reads rows plus base currency and encodes; `parse(text)`; `replace(backup)` replaces rows then writes the base currency — REQ-35, REQ-41, REQ-44
- [x] `data/transfer/JsonFileStore.kt` — `read`/`write` over `ContentResolver` (`openOutputStream(uri, "wt")`), a 5 MB read cap, failures as `Result` — REQ-36, REQ-38
- [x] `data/AppDatabase.kt`, `PaymentTrackerApplication.kt` — the transfer DAO accessor and the container wiring — REQ-41
- [x] `ui/settings/BackupViewModel.kt` — export writes the encoded text and reports the count; import reads, parses, holds a `PendingImport`, and only `onImportConfirmed()` replaces; message text for every failure and the Russian plural report — REQ-38, REQ-39, REQ-40, REQ-42, REQ-45
- [x] `ui/settings/SettingsScreen.kt` — the two mockup rows in their own card, the message line, and the confirmation `AlertDialog` — REQ-36, REQ-39, REQ-45
- [x] `ui/components/LedgerIcons.kt` — `ExportIcon` and `ImportIcon` in the design's stroke and radius — DESIGN Components
- [x] `ui/PaymentTrackerApp.kt` — `rememberLauncherForActivityResult` for `CreateDocument`/`OpenDocument` and the wiring to the new view model — REQ-36
- [x] `app/src/test/java/com/diy/paymenttracker/data/transfer/BackupJsonTest.kt` — 19 tests: round trip incl. `{DAY, 30}` and JPY, the skeleton, and every rejection row — REQ-37, REQ-42, REQ-43, REQ-44, INV-1, INV-3
- [x] `app/src/test/java/com/diy/paymenttracker/data/transfer/BackupRepositoryTest.kt` — 7 tests on real Room: export→import into a fresh database, next-due equality, old rows gone, base currency restored, invalid file leaves rows intact, both rollback paths — REQ-41, REQ-42, REQ-44
- [x] `app/src/test/java/com/diy/paymenttracker/data/transfer/AndroidJsonFileStoreTest.kt` — 4 tests: the picked document is read as UTF-8, an oversized document is refused, unreadable and unwritable URIs are failures — REQ-36, REQ-38
- [x] `app/src/test/java/com/diy/paymenttracker/ui/settings/BackupViewModelTest.kt` — 11 tests: export success/failure, import confirm/cancel, invalid file, plural report, default file name — REQ-38, REQ-39, REQ-40, REQ-45
- [x] `app/src/test/java/com/diy/paymenttracker/ui/settings/SettingsBackupScreenTest.kt` — 9 tests: rows, click wiring, dialog text, message line — REQ-36, REQ-39, REQ-45

**Acceptance Criteria:**
- REQ-35: WHEN the user taps export and picks a destination, the system shall write one JSON file containing every subscription and the saved base currency.
- REQ-36: WHEN the user taps export, the system shall open the Android document picker in create mode with a dated default file name.
- REQ-37: WHEN the export is written, the system shall write each amount as an integer number of minor units with its ISO 4217 code, the interval as `{unit, count}`, and the first payment date as `YYYY-MM-DD`.
- REQ-38: IF the destination cannot be written, THEN the system shall report an error and change neither subscriptions nor settings.
- REQ-39: WHEN a file is picked, the system shall show a confirmation naming the subscription count and stating that current data will be replaced, and shall not write anything before the user confirms.
- REQ-40: IF the user cancels the confirmation, THEN the system shall leave subscriptions and the base currency unchanged.
- REQ-41: WHEN the user confirms, the system shall replace every subscription and the base currency with the file's contents in one transaction.
- REQ-42: IF the file is not a valid export, THEN the system shall keep current data and show a message naming the defect.
- REQ-43: IF an imported amount is not an integer number of minor units, THEN the system shall reject the whole file.
- REQ-44: WHEN a file the app exported is imported, the system shall restore identical amounts, currencies, intervals and first payment dates.
- REQ-45: WHEN an import completes, the system shall report how many subscriptions it loaded, in the Russian plural.
- INV-1: WHEN money crosses the file boundary, the system shall keep it as integer minor units with an ISO 4217 code and shall never parse or write it as a floating-point number.
- INV-3: WHEN an interval crosses the file boundary, the system shall preserve it as a unit plus a count, so `{DAY, 30}` returns as every 30 days.

## Implementation Notes

- Route `full`; implemented directly, because this session is a delegated build at delegation depth 1 of a maximum 1 — no coding subagent can be launched. CHECKPOINT 1 could not be requested either (no human attached): the plan was written, `status` moved `ready-for-dev` → `in-progress` → `in-review` → `built`, and all decisions live in the story file's Notes and this plan's Design Notes. That caveat is reported to the lead.
- No Room schema change: the import surface is a second DAO (`SubscriptionTransferDao`) with `SELECT`/`DELETE`/`INSERT` over the existing `subscriptions` table, so `AppDatabase` stays version 1 and `app/schemas/…/1.json` is untouched (verified: `git status` shows no schema change). No migration was written, because none is needed.
- No new Gradle dependency: the JSON codec uses the platform's `org.json`, and the pickers use `androidx.activity.compose.rememberLauncherForActivityResult`, already on the classpath via `activity-compose`. `AndroidManifest.xml` is unchanged — SAF grants the picked URI, so no storage permission.
- The transaction is `RoomDatabase.withTransaction { deleteAll(); insertAll(rows) }` inside `RoomSubscriptionTransfer`, not a `@Transaction` DAO default method: one well-known suspend API, and the rollback is proven twice in `BackupRepositoryTest` — once by a DAO wrapper that throws on `insertAll` after the delete has run, once by inserting two entities with the same primary key inside the batch.
- Validation is structurally ahead of any write: `BackupRepository.parse` returns `Result<Backup>` and only a `Backup` can reach `replace`, so a rejected file cannot touch the database. `PendingImport` holds that validated document, which is what `confirmImport` writes — the file is never re-read after confirmation, so it cannot change under the user's feet.
- `JsonFileStore.read` caps the document at 5 MB. Without the cap, picking a large video through a permissive picker would pull it into memory and crash the app — the "reject instead of crash" rule of REQ-42 applied to the file boundary. `AndroidJsonFileStoreTest` pins the refusal message.
- The export message is «Экспортировано N подписки» and the import report is «Импортировано N подписок», both through `RussianPlurals.subscriptions`, the existing plural rule extended by one noun.
- The picker proposes `payment-tracker-backup-YYYY-MM-DD.json` and the import picker filters `application/json`, `text/plain` and `application/octet-stream` — the last two because a file manager may label a `.json` document as plain text. DocumentsUI de-duplicates a repeated export name itself (`… (1).json`), which the walkthrough confirmed.
- Test-harness note: `BackupViewModelTest` needs the Robolectric runner even though it only drives a view model, because the document is encoded and decoded with the platform `org.json`; under plain JUnit that class is a "not mocked" stub.
- Robolectric API note: `ShadowContentResolver.registerInputStream` is an instance method in 4.18, so the file-store test calls it through `Shadows.shadowOf(context.contentResolver)`.

## Plan Change Log

- No plan-level loopback occurred; the plan was implemented as written, with two additions found during self-review and recorded in the Design Notes: the 5 MB read cap in `JsonFileStore` (a picked non-backup could otherwise crash the app) and the duplicate-key rollback test the matrix row asks for.

## Review Triage Log

- Pass 1 — self-review only. No review subagent is available (delegation depth 1 of a maximum 1), so the lenses were not launched; the lead should run `bmad-code-review` on the working tree.
  - verdict counts: high 0 / medium 0 / low 0 / false 0 / maybe-false 0; no reviewer findings to triage.
  - self-checks against the diff, the 220 unit tests and the device walkthrough: REQ-35/REQ-37 (codec envelope test, `the exported document is the documented JSON text`, the pulled device file); REQ-36 (default-name test, the picker screenshot with `payment-tracker-backup-2026-12-12.json`, the open-picker screenshot listing the exported file); REQ-38 (view-model write-failure test, the unwritable-URI file-store test); REQ-39 (view-model and screen dialog tests, the device dialog naming «2 подписки»); REQ-40 (cancel tests, the device «Импорт отменён» with the prefs file still absent); REQ-41/REQ-44 (repository round trip with next-due equality, the device export → `pm clear` → import cycle restoring both rows, BYN, both intervals and the year-month totals); REQ-42/REQ-43 (codec rejection tests for every malformed shape, the repository test that the old rows survive, the device rejection of a `13.99` file with the rows intact); REQ-45 (plural tests, the device «Импортировано 2 подписки»); INV-1 (integer-only parsing and writing, no `Float`/`Double` in any money path); INV-3 (`{DAY, 30}` round trip on both codec and device); INV-8 (no permission, no network; the offline export/import cycle with `svc wifi/data disable` and a failed `ping`).
  - known limits left for the lead, not defects of this change: the rate cache is deliberately not in the file (the ticket's note); an interrupted export can leave a partial file at the destination because SAF offers no atomic rename inside the picked document, while the import side is atomic; sub-second ordering of relative output names is DocumentsUI's business, not the app's.

## Design Notes

- **Three seams, each testable without Android.** `BackupJson` is pure text↔`Backup`. `SubscriptionTransfer` hides Room and owns the one transaction. `JsonFileStore` hides `ContentResolver`. The view model composes them, so every rejection and every rollback is a JVM unit test; only the SAF dialog needs the emulator.
- **The transaction is `RoomDatabase.withTransaction { deleteAll(); insertAll(rows) }`**, not a `@Transaction` DAO default method: one well-known suspend API, and the duplicate-key test proves the rollback by inserting two entities with the same id inside the batch after the delete has run.
- **Validation before any write.** `parse` returns `Result<Backup>`; only a `Backup` can reach `replace`, so a `REQ-42` rejection is structurally incapable of touching the database. The dialog is shown from the *parsed* document, whose count is what the user is about to get.
- **Message vocabulary** (all Russian, each naming the defect and the row): `Файл не похож на экспорт Payment Tracker: не удалось прочитать JSON`; `В файле нет версии формата (schemaVersion)`; `Файл создан версией формата 2 — эта версия понимает только 1`; `В файле нет списка подписок (subscriptions)`; `Подписка 1: нет названия (name)`; `Подписка 1: сумма (amountMinor) должна быть целым числом минорных единиц — 13.99 недопустимо, 1399 допустимо`; `Подписка 1: сумма должна быть больше нуля`; `Подписка 1: код валюты (currency) — три заглавные латинские буквы`; `Подписка 1: нет интервала (interval)`; `Подписка 1: неизвестная единица интервала «MONTHLY» — допустимы DAY, WEEK, MONTH, YEAR`; `Подписка 1: количество интервала (interval.count) — целое число от 1`; `Подписка 1: дата первого платежа (firstPaymentDate) — ГГГГ-ММ-ДД`; `В файле нет настроек или базовой валюты (settings.baseCurrency)`.
- **Round-trip equality means the whole record**: the repository test exports from a database holding `{DAY, 30}` RUB, `{MONTH, 1}` USD and `{YEAR, 1}` JPY (1200 minor units), imports into a second in-memory database, and compares the domain records field by field plus `PaymentSchedule.nextDueOnOrAfter` on a fixed date.
- **Empty is valid, ids are not exported**: re-importing assigns fresh autoincrement ids; nothing in the format depends on them.
- **`org.json` over a hand-rolled scanner**, unlike story 3's FX payload reader: a backup carries arbitrary service names, so string escaping matters and a real writer/reader is safer than a regex. The cost is that the codec tests must run under Robolectric, which is where the platform implementation lives.

## Verification

**Commands:**
- `.\gradlew.bat assembleDebug testDebugUnitTest --no-daemon --console=plain` — `BUILD SUCCESSFUL`; `app/build/test-results/testDebugUnitTest/` reports **220 tests in 30 classes, 0 failures, 0 errors** (the 170 story-1/2/3 tests all still green plus 50 new).
- `adb -s emulator-5554` walkthrough: base BYN, Netflix 13.99 USD monthly and Yandex Plus 399.00 RUB every 30 days added through the form, exported through the real DocumentsUI picker to `/sdcard/Download/payment-tracker-backup-2026-12-12.json`, `pm clear`, import of the same file through the picker with the confirmation, and the same rows, amounts, intervals, dates, month total `56,90 BYN` and base BYN back; screenshots in `%TEMP%\payment-tracker-story4-evidence\`.
- Offline pass: `svc wifi disable` + `svc data disable`, `ping api.frankfurter.dev` → `unknown host`, then export and import the same backup with no request in `logcat -s FxRates:I` (the last line is from 18:20, before the offline cycle).

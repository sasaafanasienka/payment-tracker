---
title: 'Story 1 — Users add subscriptions that survive a restart'
type: feature
ticket: '1'
created: '2026-12-12'
status: built
baseline_revision: 'c37e235a305bc5964fa2c0a846d69169235d6c0f'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: []
review_loop_iteration: 0
context: ['AGENTS.md', 'DESIGN.md', '_bmad-output/design/key-screens.html']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** REQ-01, REQ-02, REQ-03, REQ-04, REQ-05, REQ-06, REQ-07, REQ-08, REQ-09, REQ-10, REQ-11, REQ-12; INV-1, INV-2, INV-3, INV-8; OKR-1

**Problem:** The repository holds planning documents only. There is no Android project, so no subscription can be entered, stored, or read back, and every later story (calendar, FX, export) depends on the record shape written here.

**Approach:** Create one Gradle-KTS Android module (Compose + Room + KSP) as the walking skeleton: a `subscriptions` Room table storing `amountMinor: Long` + ISO-4217 `currency` + interval `unit`/`count` + first payment date, a list screen that reads it, and an add form that validates, saves, and returns to the list.

## Boundaries & Constraints

**Always:** INV-1 — amounts are integer minor units (`Long`) plus an ISO 4217 code, never `Float`/`Double`; INV-2 — the original amount and currency are stored as entered and are the only amount shown in this story; INV-3 — the interval is a unit (`DAY|WEEK|MONTH|YEAR`) plus a positive `Int` count and is never collapsed into a day total; INV-8 — no network permission, no analytics, no sync: the only persistence is a device-local Room database.

**Never:** REQ-13…REQ-45 (calendar, FX, export/import) and the epic's non-goals — categories, reminders, the Отчёты tab, search, filter chips, editing, deleting; no Retrofit/OkHttp/FX code; no `Double`/`Float` anywhere in money paths; no data leaving the device.

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| REQ-02 | HAPPY_PATH | Add action tapped | Form shows name, amount, currency, interval unit, interval count, first payment date | No error expected |
| REQ-03 | HAPPY_PATH | Name "Netflix", 13.99 USD, MONTH/1, 2026-10-15, save | Form closes; one "Netflix" row appears in the list | No error expected |
| REQ-04 | HAPPY_PATH | Read the stored row after that save | `amountMinor = 1399`, `currency = "USD"` | No error expected |
| REQ-05 | VALIDATION | Name empty or whitespace, all else valid | Save action stays disabled | Save cannot be invoked |
| REQ-06 | VALIDATION | Amount "0.00", then "-1.00" | Save action stays disabled | Save cannot be invoked |
| REQ-07 | VALIDATION | Interval count "0", "1.5", "-3" | Save action stays disabled | Save cannot be invoked |
| REQ-08 | HAPPY_PATH | MONTH/1, then DAY/30 | Phrase reads "раз в месяц", then "каждые 30 дней" | No error expected |
| REQ-09 | EDGE | Three rows saved, process killed, database reopened | All three rows read back with their own values | No error expected |
| REQ-10 | HAPPY_PATH | One saved row rendered | Name, "13.99 USD", interval phrase, "15 октября 2026" all present | No error expected |
| REQ-11 | EDGE | First launch, no rows | Empty state with an add action | No error expected |
| REQ-12 | ERROR_CASE | Write throws `SQLiteException` | Form stays open, error text shown, no row added | Error text shown under the save button |
| INV-1 | ERROR_CASE | Amount "1.999" USD (more decimals than the currency has) | Save action stays disabled; no minor-unit rounding | Save cannot be invoked |
| INV-3 | VALIDATION | Interval count not a whole number ≥ 1 | Row is rejected by validation, never persisted as a day total | Save cannot be invoked |

</frozen-after-approval>

## Code Map

Environment facts that decide the toolchain (verified on this machine):

- `JAVA_HOME=C:\Program Files\Android\Android Studio\jbr` → OpenJDK 21.0.10; `java` is not on PATH.
- SDK platforms installed: `android-36`, `android-36.1`, `android-37.0`; build-tools `35.0.0`, `36.0.0`, `36.1.0`, `37.0.0`; `ANDROID_HOME` set. Pin `compileSdk = 36`, `targetSdk = 36`, `buildToolsVersion = "36.0.0"`, `minSdk = 26`. `local.properties` carries `sdk.dir` (git-ignored).
- Gradle distributions already cached under `~/.gradle/wrapper/dists`: `8.14.3-bin`, `9.4.1-bin`, `9.8.1-bin`; no `gradlew` exists yet. Use the cached 8.14.3 distribution's `gradle.bat` once to generate the wrapper, pinned to 8.14.3.
- Pinned versions: AGP `8.13.2`, Kotlin `2.2.21` (+ `org.jetbrains.kotlin.plugin.compose` 2.2.21), KSP `2.2.21-2.0.5`, Compose BOM `2026.06.01`, activity-compose `1.12.4`, lifecycle `2.10.0`, Room `2.8.5`, Robolectric `4.18.1`, JUnit `4.13.2`, coroutines-test `1.10.2`, androidx.test:core `1.7.0`, kotlinx-coroutines `1.10.2`.

New files (all created by this story; nothing pre-exists to reuse or avoid):

- `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `local.properties`, `.gitignore`, `gradle/libs.versions.toml`, `gradlew`, `gradlew.bat`, `gradle/wrapper/*` — build scaffold.
- `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/{strings,themes}.xml` — Android module; no `INTERNET` permission (INV-8).
- `app/src/main/java/com/diy/paymenttracker/domain/` — `IntervalUnit.kt` (enum, `phraseLabel`), `IntervalPhrase.kt` (`phrase(unit, count)` with Russian plurals), `Money.kt` (parse decimal text → `Long` minor units by ISO-4217 fraction digits; format back), `CurrencyCatalog.kt` (selectable ISO codes for the picker), `Subscription.kt` (domain model).
- `app/src/main/java/com/diy/paymenttracker/data/` — `SubscriptionEntity.kt` (`@Entity(tableName = "subscriptions")`), `SubscriptionDao.kt`, `AppDatabase.kt` (+ `LocalDate`↔`String` converter), `SubscriptionRepository.kt` (interface), `RoomSubscriptionRepository.kt` (`add` returns `Result<Long>`, maps `SQLiteException` → failure).
- `app/src/main/java/com/diy/paymenttracker/ui/theme/` — `Color.kt`, `Type.kt`, `Shape.kt`, `Theme.kt` from DESIGN.md tokens.
- `app/src/main/java/com/diy/paymenttracker/ui/` — `PaymentTrackerApp.kt` (list↔form state), `components/LedgerHeader.kt`, `components/LedgerTextField.kt`, `list/SubscriptionsScreen.kt`, `list/SubscriptionsViewModel.kt`, `form/NewSubscriptionScreen.kt`, `form/NewSubscriptionViewModel.kt`, `form/SubscriptionDraft.kt` (pure form state + validation).
- `app/src/main/java/com/diy/paymenttracker/MainActivity.kt`, `PaymentTrackerApplication.kt` (database + repository container).
- `app/src/test/java/com/diy/paymenttracker/` — `MoneyTest.kt`, `IntervalPhraseTest.kt`, `SubscriptionDraftTest.kt`, `data/SubscriptionPersistenceTest.kt` (Robolectric: file-backed Room DB, close, reopen), `form/NewSubscriptionViewModelTest.kt` (failing repository → REQ-12).

## Tasks & Acceptance

**Execution:**
- [x] `gradle/wrapper/*`, `gradlew.bat`, `settings.gradle.kts`, `gradle/libs.versions.toml`, `app/build.gradle.kts`, `local.properties`, `.gitignore` -- scaffold Gradle 8.14.3 + AGP 8.13.2 + Compose + Room/KSP pinned to the installed SDK -- REQ-01
- [x] `domain/*` -- money-as-minor-units, ISO currency, unit+count interval and Russian phrase formatter -- INV-1, INV-3, REQ-08
- [x] `data/*` -- Room entity/DAO/database with the settled column types and a repository that reports write failures -- REQ-03, REQ-04, REQ-12
- [x] `ui/theme/*` -- Ledger tokens (indigo/coral/teal/gold, radii 10/16/20/28/full, 4–32 spacing) -- DESIGN.md compliance
- [x] `ui/list/*` -- list screen with 64dp rows, empty state with add action, `+` header action -- REQ-10, REQ-11
- [x] `ui/form/*` -- form with six fields, live validation, interval phrase preview, date picker, save/error -- REQ-02, REQ-05, REQ-06, REQ-07, REQ-08, REQ-12
- [x] `MainActivity.kt`, `PaymentTrackerApplication.kt` -- Compose host and manual DI container -- REQ-01, REQ-09
- [x] `app/src/test/**` -- unit tests for money, phrase, validation, Room persistence across reopen, save failure -- REQ-04, REQ-09, REQ-12, INV-1, INV-3

**Acceptance Criteria:**
- REQ-01: WHEN `gradlew.bat assembleDebug` runs from a clean checkout, the system shall produce `app/build/outputs/apk/debug/app-debug.apk`.
- REQ-02: WHEN the add action is tapped, the system shall render name, amount, currency, interval unit, interval count, and first payment date controls.
- REQ-03: WHEN a valid draft is saved, the system shall persist it and return to the list showing that row.
- REQ-04: WHEN a row is persisted, the system shall store `amountMinor` as `INTEGER` `Long` and `currency` as the ISO 4217 `TEXT` code.
- REQ-05: IF the service name is blank, THEN the system shall keep the save action disabled.
- REQ-06: IF the amount is zero, negative, or not exactly representable in the currency's minor units, THEN the system shall keep the save action disabled.
- REQ-07: IF the interval count is not a whole number ≥ 1, THEN the system shall keep the save action disabled.
- REQ-08: WHEN the unit and count change, the system shall show the interval as a phrase built from that unit and count.
- REQ-09: WHEN the database is closed and reopened, the system shall return every row saved before.
- REQ-10: WHEN a row renders, it shall show name, original amount with currency, interval phrase, and first payment date.
- REQ-11: IF no row is stored, THEN the system shall show an empty state with an add action.
- REQ-12: IF the write fails, THEN the system shall keep the form open, show an error message, and add no row.
- INV-1 / INV-3: WHEN a draft is validated, THEN no `Float`/`Double` and no day-total interval shall be produced.

## Implementation Notes

- No subagent is available at this delegation depth, so the plan's implementer role is executed directly in this session (step-03's direct-implementation branch); `route: full` is kept because the change is far larger than the oneshot threshold.
- Checkpoint 1 approval could not be requested: this session is a delegated, non-interactive build. The plan is left as written; findings and interpretations are reported to the lead.
- Toolchain as pinned worked unchanged: AGP 8.13.2 + Kotlin 2.2.21 + KSP 2.2.21-2.0.5 + Compose BOM 2026.06.01 + Room 2.8.5 on the cached Gradle 8.14.3 distribution, `compileSdk`/`targetSdk` 36, build-tools 36.0.0, `minSdk` 26, JDK 21.
- Two test-harness problems were met and fixed, both environmental: (1) Robolectric resolves its `android-all` runtime under `~/.m2`, and this machine's home path contains a space that Robolectric re-encodes as `%20`, so the native runtime failed to load; the build now stages the jar into a space-free `build/robolectric-dependencies` directory (`prepareRobolectricRuntime` task, copied from the local Maven cache or downloaded) and runs tests with `robolectric.dependency.dir` + `robolectric.offline`. (2) Robolectric's default test display is 320x470dp, so form nodes below the fold were "not displayed"; the Compose tests pin `qualifiers = "w411dp-h891dp-xxhdpi"`.
- `isReturnDefaultValues` was dropped from `testOptions` so a non-Robolectric test that touches the Android framework fails loudly instead of receiving a stub default.
- On-device verification on the already-running `emulator-5554` (Pixel_9, 1080x2424, override 945x2185): `adb install -r app-debug.apk` succeeded, the app launched, the empty state's "Добавить подписку" action opened the form, Netflix 13.99 USD every month and Adobe Creative Cloud 339.00 USD every year were saved, `adb shell am force-stop` + relaunch showed both rows again, and the pulled `/data/data/com.diy.paymenttracker/databases/payment-tracker.db` read back `(1,'Netflix',1399,'USD','MONTH',1,'2026-12-12')` and `(2,'Adobe Creative Cloud',33900,'USD','YEAR',1,'2026-12-12')` with `amount_minor INTEGER`, `currency TEXT`, `interval_unit TEXT`, `interval_count INTEGER`, `first_payment_date TEXT`.
- Interpretation recorded while implementing: the count field's prefix is "Раз в" when the count is 1 and "Каждые" otherwise, so the default screen reads "Раз в 1 месяц" rather than the ungrammatical "Каждые 1 месяц"; the preview line below still renders the canonical phrase.
- Evidence screenshots from the device walkthrough live outside the repository in `%TEMP%\payment-tracker-story1-evidence\` (empty list, empty form, filled form, one-row list, two-row list, list after cold restart, pulled database).

## Plan Change Log

- No plan-level loopback occurred; the plan was implemented as written.

## Review Triage Log

- Pass 1 — self-review only. No review subagent is available at this delegation depth (delegation depth 0), so the quick/edge-case/verification-gap lenses were not launched; the lead should run `bmad-code-review` on the working tree.
  - verdict counts: high 0 / medium 0 / low 0 / false 0 / maybe-false 0; no reviewer findings to triage.
  - self-checks performed against the diff and the device walkthrough: REQ-01 (clean `assembleDebug` produced the APK and it installed on `emulator-5554`), REQ-02/05/06/07/08/12 (Compose tests plus `NewSubscriptionViewModelTest` and `SubscriptionDraftTest`), REQ-03/09/10/11 (Robolectric reopen test, device force-stop/relaunch, screenshots), REQ-04 (pulled device database: `amount_minor INTEGER` 1399/33900, `currency TEXT`, `interval_unit TEXT`, `interval_count INTEGER`), INV-1 (no `Double`/`Float` in money paths, `Long` precision test), INV-2 (original amount and currency are the only amount stored or shown), INV-3 (unit+count columns and a phrase built from them), INV-8 (no `INTERNET` permission in the merged manifest, `allowBackup=false`, no network code).
  - known gaps left for later stories, not defects of this change: icon-only buttons have no `contentDescription`; the platform `DatePickerDialog` follows the device locale rather than the app's Russian surfaces.

## Design Notes

- **Column types (settled record shape).** `id INTEGER PK autoincrement`, `name TEXT NOT NULL`, `amountMinor INTEGER NOT NULL` (`Long`), `currency TEXT NOT NULL` (uppercase ISO 4217), `intervalUnit TEXT NOT NULL` (`DAY|WEEK|MONTH|YEAR` via `IntervalUnit.name`), `intervalCount INTEGER NOT NULL`, `firstPaymentDate TEXT NOT NULL` (ISO `yyyy-MM-dd`, converted to/from `LocalDate`). Date as ISO text keeps it timezone-free and identical to the export shape REQ-37 will need.
- **Money parsing.** Decimal text → `BigDecimal` (accept `,` or `.`), scale checked against `java.util.Currency.getDefaultFractionDigits`; `setScale(digits, UNNECESSARY).movePointRight(digits).longValueExact()`. `1.999` USD fails rather than rounding. No `Double` is constructed anywhere.
- **Interval phrase table (Russian, matching the mockups).** `раз в день/неделю/месяц/год` for count 1; otherwise `каждые N <plural>` with Russian plural forms: 2 дня / 5 дней / 21 день; 2 недели / 5 недель; 2 месяца / 5 месяцев; 2 года / 5 лет.
- **Surfaces follow the mockups in Russian.** Header indigo `#3628B6` with 28dp bottom corners and a 44dp headline; sheet overlaps the header by 28dp; fields 56dp with 16dp radius and hairline border, focus indigo 1.5dp; segment buttons 40dp full-radius; preview box `primary-soft`; primary button 52dp full-radius (disabled `primary-soft` + `ink-disabled`); list row 64dp with 44dp/14dp tile, `coral` amount right-aligned with tabular figures.
- **Interpretation — REQ-08 wording.** The verification table writes the phrase in English ("every month", "every 30 days") while DESIGN.md and the approved mockups fix the app's surfaces in Russian ("раз в месяц", "каждые 30 дней") and the epic declares localization beyond those Russian surfaces out of scope. The app renders the Russian phrase; the phrase is still derived from unit + count, and tests assert both the shape and the exact Russian strings.
- **Interpretation — REQ-12 surface.** The story's check method says "instrumented test with a failing database". This build runs no instrumented tests (the verification command set is `assembleDebug` + `testDebugUnitTest`), so the failure path is covered by a JVM ViewModel test against a repository fake that throws `SQLiteException`, plus a Robolectric test that the real Room repository turns a refused write into a failure.
- **Omitted on purpose (visible in the mockups, out of story scope):** filter chips, "Итого в месяц" summary card, the Категория field, the search action (the header `+` action replaces it), and the four-item bottom navigation (a single-destination app would ship three dead tabs).
- **Adaptations made to stay inside the design system.** The mockups tint each row tile by category glyph (music, film, cloud); categories are out of scope, so every tile carries one neutral repeating-payment glyph and the tile color comes from the design's five token pairs, cycling by row index. The date field opens the platform `DatePickerDialog`, which needs no extra dependency but follows the device locale rather than the Russian surfaces. Icon-only buttons (`+`, back, calendar) draw on a canvas at the design's 1.8dp stroke instead of pulling an icon library, and they carry no `contentDescription` yet — an accessibility gap for a later pass.
- **`Раз в` vs `Каждые`.** The count field's prefix follows the value (`Раз в` at 1, `Каждые` otherwise) so the default state does not read "Каждые 1 месяц"; the preview line below always renders the canonical phrase from `IntervalPhrase`.

## Verification

**Commands:**
- `.\gradlew.bat assembleDebug --no-daemon --console=plain` -- expected: `BUILD SUCCESSFUL`, APK at `app/build/outputs/apk/debug/app-debug.apk`.
- `.\gradlew.bat testDebugUnitTest --no-daemon --console=plain` -- expected: `BUILD SUCCESSFUL`; JUnit XML under `app/build/test-results/testDebugUnitTest/` reports 0 failures/errors and the persistence + view-model + money + interval tests present.

**Manual checks (if no CLI):**
- `adb install -r app/build/outputs/apk/debug/app-debug.apk` on a device/emulator, add Netflix 13.99 USD every month from 15.10.2026, force-stop, relaunch, confirm the row and its phrase survive.

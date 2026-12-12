---
id: 4
type: story
title: "Users move their data with JSON export and import"
parent: epic-subscription-tracker
covers: [REQ-35, REQ-36, REQ-37, REQ-38, REQ-39, REQ-40, REQ-41, REQ-42, REQ-43, REQ-44, REQ-45]
okrs: [OKR-1]
invariants: [INV-1, INV-3, INV-8]
context: [AGENTS.md, DESIGN.md, _bmad-output/design/key-screens.html]
after: [3]
refined: true
hitl: false
risk: medium
---

# Users move their data with JSON export and import

## Description

The app's data has lived only on one phone. This last story of the epic makes it portable: the user
taps «Экспорт в JSON» in Настройки, the Android system file picker asks where to put the file, and the
app writes one JSON document holding every subscription and the settings that matter (the base
currency — the ticket's note, since story 3 keeps it in `SharedPreferences` rather than in Room). On
this or any other install the user taps «Импорт из JSON», picks the file, is told plainly that the
current data will be replaced, and only after confirming does the app replace everything — all
subscriptions and the base currency — in one atomic step, so a failure part-way leaves the existing
data exactly as it was. A file that is not a valid export is rejected with a sentence a human can act
on, never a crash and never a half-import.

The file is the contract. It is versioned (`schemaVersion: 1`), it keeps money as **integer minor
units plus an ISO 4217 code** — never a decimal — and it keeps an interval as `{unit, count}`, so
«раз в 30 дней» comes back as 30 days and not as a month (`INV-1`, `INV-3`). Export → wipe → import
must reproduce the same subscriptions, the same amounts, the same currencies, the same intervals, the
same first payment dates (and therefore the same next-due dates and the same calendar), and the same
base currency. Nothing in this story touches the network: export and import work with the radio off.

## The file format

One JSON object, UTF-8, written indented with two spaces (a backup a human can read and diff). Keys
are fixed; the reader ignores keys it does not know, and every key it does know is required.

```json
{
  "schemaVersion": 1,
  "app": "payment-tracker",
  "exportedAt": "2026-12-12T21:05:03Z",
  "settings": {
    "baseCurrency": "BYN"
  },
  "subscriptions": [
    {
      "name": "Яндекс Плюс",
      "amountMinor": 39900,
      "currency": "RUB",
      "interval": {
        "unit": "DAY",
        "count": 30
      },
      "firstPaymentDate": "2026-10-24"
    }
  ]
}
```

| Key | Type | Meaning | On import |
| --- | --- | --- | --- |
| `schemaVersion` | integer | Format version. This app writes and reads `1`. | Required; any other value rejects the file with the version it found. |
| `app` | string | Writer's name, `payment-tracker`. Informational. | Ignored. |
| `exportedAt` | string | ISO-8601 instant, UTC, seconds precision. Informational. | Ignored. |
| `settings.baseCurrency` | string | ISO 4217 code the app converts into (`REQ-25`). | Required; becomes the saved base currency. |
| `subscriptions` | array | Every subscription. May be empty (an empty state is a valid backup). | Required. |
| `subscriptions[].name` | string | Service name as typed. | Required, must not be blank. |
| `subscriptions[].amountMinor` | integer | The original amount in the currency's minor units (`1399` is `13.99 USD`; `1200` is `1200 JPY`, because JPY has no minor unit). | Required, an integral JSON number greater than zero. `13.99`, `"1399"` and `-5` all reject the whole file. |
| `subscriptions[].currency` | string | ISO 4217 code of the original amount. | Required, exactly three uppercase Latin letters. |
| `subscriptions[].interval.unit` | string | `DAY`, `WEEK`, `MONTH` or `YEAR` (`INV-3`; read case-insensitively). | Required; any other value rejects the file. |
| `subscriptions[].interval.count` | integer | Positive count of that unit: `{DAY, 30}` is «раз в 30 дней», never a month. | Required, integral and at least 1. |
| `subscriptions[].firstPaymentDate` | string | `YYYY-MM-DD`, no time and no zone — the same shape Room stores. | Required and parseable as an ISO date. |

Rows carry no database id: ids are a storage detail, not part of the contract, and an import assigns
fresh ones because it replaces the table.

## Requirements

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

## Invariants & Boundaries

- Binding invariants: `INV-1` (amounts stay integer minor units plus ISO 4217 in the file as in the database — never a float), `INV-3` (the interval is a unit plus a positive count; `{DAY, 30}` never becomes `{MONTH, 1}`), `INV-8` (the file is written where the user points the picker and read from where the user picks it; nothing is uploaded, and the network is not touched).
- Inherited and not to be violated: the stored `Subscription` record and its Room table; the base currency and its `SharedPreferences` key from story 3 (`REQ-25`, `REQ-34`); the calendar's occurrence arithmetic (`REQ-17`…`REQ-19`) and the list's next-due date (`REQ-23`), both derived from the stored first payment date; the form's validation rules (`REQ-05`…`REQ-07`), which is why a file with an empty name or a non-positive amount is rejected rather than stored.
- Must not change: the Room schema — no migration. The import's new reads and writes are DAO queries over the existing `subscriptions` table, so `AppDatabase` stays version 1 and `app/schemas/…/1.json` is untouched.
- Add: the SAF launchers in Compose (`ActivityResultContracts.CreateDocument` for export, `OpenDocument` for import), a JSON codec, one file-store seam over `ContentResolver`, one backup repository, and the two Настройки rows the mockup already draws.
- Out of scope: the rate cache in the file (it is refetchable — the ticket's note), autosave or background backup, sharing a file through an intent other than the picker, editing or deleting subscriptions, categories, reminders, search, filter chips, the Отчёты tab, and any new network call.
- Never: a `Float`/`Double` for a money amount anywhere in the file or in memory; a partial import that leaves some rows from the file and some from before; a replacement of the base currency before the subscriptions are safely written; a hand-rolled JSON string built by concatenation instead of a real writer; a file-to-`SharedPreferences` direct write that bypasses `SettingsRepository`.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| REQ-35 | Tap «Экспорт в JSON» and save | One file whose `subscriptions` array holds every saved subscription and whose `settings.baseCurrency` holds the chosen base currency | Unit test on the codec plus device walkthrough with the real picker |
| REQ-36 | Tap «Экспорт в JSON» | The Android system file picker (`CreateDocument`) opens with a default name `payment-tracker-backup-YYYY-MM-DD.json` | Screen test on the click wiring plus device walkthrough |
| REQ-37 | A saved subscription | Its row in the file has `amountMinor` as an integer, `currency`, `interval.unit`, `interval.count`, `firstPaymentDate` | Unit test on the encoder |
| REQ-38 | A destination the app cannot write (a read-only or vanished URI) | An error message in Настройки, the subscriptions and settings unchanged, no crash | Unit test on the write path plus the view-model test |
| REQ-39 | Pick a valid file | A confirmation dialog naming how many subscriptions the file holds and saying the current data will be replaced; nothing is written yet | View-model test plus screen test |
| REQ-40 | Cancel the dialog | No replace call, subscriptions and base currency unchanged | View-model test plus screen test |
| REQ-41 | Confirm the dialog | Every previous subscription is gone and the file's subscriptions and base currency are in place | Repository test on a real Room database plus device walkthrough |
| REQ-42 | Malformed JSON, a missing key, an unknown unit, a zero count | An error message that names the problem, the existing data intact, no crash, no dialog | Codec tests for each malformed shape plus a repository test that asserts the old rows survive |
| REQ-43 | `"amountMinor": 13.99` | The whole file is rejected and its error names the amount | Codec test |
| REQ-44 | Export → clear the app's data → import the same file | Identical amounts, currencies, intervals (including `{DAY, 30}`), first payment dates, next-due dates and base currency | Repository round-trip test plus device walkthrough |
| REQ-45 | A successful import of N subscriptions | «Импортировано N подписок» (with the Russian plural for 1, 2–4 and 5+) | View-model test plus screen test |
| EDGE — zero-decimal currency | A JPY subscription of 1200 minor units | The file holds `1200` and `"JPY"`; the import restores 1200 JPY, not 12.00 | Codec and repository round-trip tests |
| EDGE — empty backup | Export with no subscriptions | `"subscriptions": []`; importing it yields an empty list, which is a valid state | Codec test |
| EDGE — unknown future version | `schemaVersion: 2` | The file is rejected and the message names the version | Codec test |
| EDGE — unknown extra keys | A file with an extra `notes` key | Accepted; unknown keys are ignored | Codec test |
| EDGE — Cyrillic names | `Яндекс Плюс` | Round-trips byte-for-byte through UTF-8 | Codec and repository tests |
| EDGE — failing write part-way | The insert fails after the delete inside the replace | The transaction rolls back and the previous rows are still there | Repository test with a duplicate primary key inside the batch |

Verify: on `emulator-5554`, add a USD and a RUB subscription, set the base currency to BYN, export
through the picker and note the file path; then clear the app's data, relaunch to an empty list,
import the same file, and see the same two subscriptions with the same amounts, currencies,
intervals and first payment dates, the base currency back to BYN, and the calendar's next-due dates
unchanged. Pull the file and read its skeleton.

## Done when

- «Экспорт в JSON» opens the system file picker with a dated default name and writes one JSON file holding every subscription and the base currency (REQ-35, REQ-36, REQ-37).
- The written document is the versioned envelope above: `schemaVersion: 1`, integer `amountMinor` with `currency`, `interval` as `{unit, count}`, and `firstPaymentDate` as `YYYY-MM-DD` (REQ-37, INV-1, INV-3).
- A destination that cannot be written produces an error message and changes nothing (REQ-38).
- «Импорт из JSON» opens the picker, and a picked file produces a confirmation that says plainly that the current data will be replaced, naming how many subscriptions the file holds (REQ-39).
- Cancelling the confirmation changes nothing at all (REQ-40).
- Confirming replaces every subscription and the base currency, and reports how many subscriptions were loaded (REQ-41, REQ-45).
- A malformed file, a missing required key, an unknown interval unit, a non-integral or negative amount, and a zero or negative count are each rejected with a human message and leave the data intact (REQ-42, REQ-43).
- Export → wipe → import reproduces the same amounts, currencies, intervals (a 30-day interval stays 30 days), first payment dates, next-due dates and base currency (REQ-44).
- The replacement is one Room transaction: a write that fails part-way rolls back and the previous rows survive.
- `.\\gradlew.bat assembleDebug testDebugUnitTest --no-daemon --console=plain` finishes BUILD SUCCESSFUL with the 170 existing tests still green, and new unit tests cover the codec's round trip, every rejection case, the version handling, the replace, the rollback, the file-store failures and the view model's export/import flow.

## References

- parent — _bmad-output/epic-subscription-tracker/epic-subscription-tracker.md, section Requirements (REQ-35…REQ-45), Invariants and Done when
- policy — AGENTS.md, sections Policy (local-only data, the single FX endpoint) and Conventions that differ from defaults (integer minor units, interval unit plus count)
- design — _bmad-output/design/key-screens.html, screen Настройки (`Экспорт в JSON` / `Импорт из JSON` rows and their subtitles); DESIGN.md, section Components (card, list row, icon tile, button)
- after — _bmad-output/epic-subscription-tracker/tickets/story-users-see-every-amount-in-one-base-currency.md (the Настройки shell and the `SharedPreferences` base currency this story exports)

## Notes

- Decision: 2026-12-12 — the envelope is `schemaVersion`/`app`/`exportedAt`/`settings`/`subscriptions`, and the reader is strict about every key it knows and tolerant of keys it does not: a future version can add fields without breaking today's app, but a missing or mistyped field is never guessed.
- Decision: 2026-12-12 — amounts are integers in minor units (`amountMinor`), never a decimal string: `13.99` in a file is a rejection, not a rounding opportunity (`REQ-43`, `INV-1`). A zero-decimal currency such as JPY therefore stores `1200` for ¥1200, and the currency code is what tells the app how many fraction digits the number implies.
- Decision: 2026-12-12 — the interval is an object `{unit, count}` with `unit` from `DAY`, `WEEK`, `MONTH`, `YEAR`. There is deliberately no `"intervalDays"` shorthand: «раз в 30 дней» and «раз в месяц» must stay different rows (`INV-3`, `AGENTS.md`).
- Decision: 2026-12-12 — the export carries the base currency because story 3 put it in `SharedPreferences`, outside Room; the dated rate cache stays out of the file because it is refetchable, as the ticket's note says.
- Decision: 2026-12-12 — import validates the whole document before touching the database, then replaces rows inside one Room transaction and writes the base currency only after that transaction succeeds. A failure therefore leaves the previous subscriptions and the previous base currency in place.
- Decision: 2026-12-12 — subscription ids are not exported. They are an autoincrement storage detail with no meaning across installs; ordering is derived from `first_payment_date`, which is exported.
- Decision: 2026-12-12 — the file is UTF-8 and indented by two spaces, so a user can open it in a text editor, read it and diff two backups; the app writes it through `ContentResolver.openOutputStream(uri, "wt")`, truncating a file the user picked over.
- Assumption: an import of an empty `subscriptions` array is a valid restore of an empty state, not an error; the confirmation names 0 subscriptions so the user sees what they are about to get.
- Assumption: the SAF picker is the only file surface (`REQ-36`): the app never writes to a fixed folder and never asks for a storage permission, so `AndroidManifest.xml` gains no permission and `allowBackup="false"` stays.
- Trade-off: an export interrupted mid-write can leave a partial file at the destination, because SAF offers no atomic rename inside the picked document; the app's own data is untouched and the error is shown (`REQ-38`). The import side has no such gap: it reads the file fully, validates, and replaces atomically.
- Out of scope by the epic's Boundaries: editing and deleting subscriptions, categories, reminders, search, filters, the Отчёты tab; the export/import rows are the last Настройки rows this epic adds.

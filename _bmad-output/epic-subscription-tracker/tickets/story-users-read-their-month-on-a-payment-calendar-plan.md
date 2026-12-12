---
title: 'Story 2 — Users read their month on a payment calendar'
type: feature
ticket: '2'
created: '2026-12-12'
status: built
baseline_revision: 'd266602de565887f43dcfe491e11f8e7984f8908'
route: full
route_source: auto
risk: high
review: quick
review_source: auto
lenses_ran: []
review_loop_iteration: 0
context: ['AGENTS.md', 'DESIGN.md', '_bmad-output/design/key-screens.html', '_bmad-output/epic-subscription-tracker/tickets/story-users-read-their-month-on-a-payment-calendar.md']
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** REQ-13, REQ-14, REQ-15, REQ-16, REQ-17, REQ-18, REQ-19, REQ-20, REQ-21, REQ-22, REQ-23, REQ-24; INV-3; OKR-1

**Problem:** Story 1 stores subscriptions but nothing reads their future: a user cannot see which days are charged or what a month costs, so the saved records answer no question on their own.

**Approach:** A pure occurrence calculator steps each subscription from `firstPaymentDate` by interval unit and count (month-end clamped), a month model turns those dates into a Monday-first grid, per-currency month and day totals, and a Compose calendar screen with month navigation and day selection puts it on the device; the list additionally shows each subscription's next due date.

## Boundaries & Constraints

**Always:** INV-3 — step by `intervalUnit` + `intervalCount`, never by a day total, so "every 30 days" stays distinct from "every month"; INV-1/INV-2 — sums and displayed amounts stay integer minor units plus their original ISO 4217 code, no `Float`/`Double`; INV-8 — no network call, the whole story is verifiable offline; month-end clamp computes each occurrence from the original anchor day.

**Never:** FX rates, a base currency, or a converted hero total (story 3); export/import (story 4); editing or deleting subscriptions, categories, reminders, search, filter chips, the Отчёты and Настройки tabs; any change to the `subscriptions` Room schema or a migration; any network API.

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| REQ-13 | HAPPY_PATH | Calendar opened | Current month, Monday-first, every day of the month in a cell, padded to whole weeks | No error expected |
| REQ-14 | HAPPY_PATH | Monthly, 15 Oct 2026 | 15 October carries a payment dot, no other day does | No error expected |
| REQ-15 | HAPPY_PATH | Annual 20 Oct 2026 | 20 October carries the annual marker | No error expected |
| REQ-16 | HAPPY_PATH | Next tapped, then previous | November 2026, then October 2026 | No error expected |
| REQ-17 | HAPPY_PATH | DAY/30 from 24 Oct 2026 | 24 Oct, 23 Nov, 23 Dec, 22 Jan 2027 | No error expected |
| REQ-18 | EDGE | MONTH/1 from 31 Jan 2026 | 31 Jan, 28 Feb, 31 Mar, 30 Apr, 31 May | No error expected |
| REQ-19 | HAPPY_PATH | YEAR/1 from 20 Oct 2026 | Marked in October 2026 and October 2027, never in November | No error expected |
| REQ-20 | HAPPY_PATH | Day 20 with Netflix 1399 USD and Adobe 33900 USD | Day detail lists both services and 352.99 USD | No error expected |
| REQ-21 | HAPPY_PATH | October with 1399 USD and 39900 RUB | Totals 352.99 USD and 399.00 RUB, separately | No error expected |
| REQ-22 | EDGE | Month with no occurrence; no subscription at all | Unmarked grid, total reads `0` | No error expected |
| REQ-23 | HAPPY_PATH | MONTH/1 from 15 Oct 2026, today 12 Dec 2026 | List shows next due 15 December 2026 | No error expected |
| REQ-24 | HAPPY_PATH | Network off | Same marks and totals | No error expected |
| INV-3 | EDGE | MONTH/1 vs DAY/30 anchored on the same date | Different occurrence lists in every following month | No error expected |
| EDGE | EDGE | MONTH/1 from 29 Feb 2024 | 29 Feb 2024, 29 Mar 2024, 28 Feb 2025, 29 Feb 2028 | Clamp, never an exception |

</frozen-after-approval>

## Code Map

Reuse from story 1 (do not restructure): `app/src/main/java/com/diy/paymenttracker/domain/Subscription.kt` (`amountMinor`, `currency`, `intervalUnit`, `intervalCount`, `firstPaymentDate`), `domain/Money.kt` (`formatAmount`, `formatWithCurrency`), `domain/IntervalUnit.kt`, `domain/IntervalPhrase.kt` (plural rule to share), `data/SubscriptionRepository.kt` (`observeSubscriptions()`), `ui/theme/{Color,Type,Shape}.kt`, `ui/components/LedgerComponents.kt` (`LedgerHeader`, `LedgerIconButton`), `ui/components/LedgerIcons.kt` (`CalendarIcon`, `ListIcon`, `RecurringIcon`), `ui/RussianDates.kt`, `ui/PaymentTrackerApp.kt` (tab state), `ui/list/SubscriptionsScreen.kt` (row gains a next-due line).

New: `domain/PaymentSchedule.kt` (occurrence + next due), `domain/MonthCalendar.kt` (grid, day, month model), `domain/MonthTotals.kt` (`MoneyTotal`, `Totals.byCurrency`), `domain/RussianPlurals.kt`, `ui/calendar/CalendarViewModel.kt`, `ui/calendar/CalendarScreen.kt`, `ui/components/LedgerBottomNav.kt`, tests under `app/src/test/java/com/diy/paymenttracker/{domain,ui/calendar}`.

Do not change: `SubscriptionEntity`, `SubscriptionDao`, `AppDatabase` (version 1 stays), the add form and `SubscriptionDraft`, `SubscriptionsScreenTest`'s asserted row text.

## Tasks & Acceptance

**Execution:**
- [x] `domain/PaymentSchedule.kt` -- occurrence-at-index, occurrences-in-month, next-due-on-or-after; unit+count stepping with month-end clamp -- REQ-17, REQ-18, REQ-19, REQ-23, INV-3
- [x] `domain/MonthCalendar.kt`, `domain/MonthTotals.kt`, `domain/RussianPlurals.kt` -- Monday-first padded grid, per-day payments, per-currency month/annual/day totals -- REQ-13, REQ-14, REQ-15, REQ-20, REQ-21, REQ-22
- [x] `ui/calendar/CalendarViewModel.kt` -- displayed month, selection, subscription flow combined into the month model -- REQ-13, REQ-16
- [x] `ui/calendar/CalendarScreen.kt` -- hero card with per-currency totals and month arrows, calendar card with weekday row and marked cells, day detail, empty month -- REQ-13…REQ-22
- [x] `ui/components/LedgerBottomNav.kt` -- two-tab pill navigation (Календарь, Подписки) -- REQ-13 reachability, REQ-23 surface
- [x] `ui/PaymentTrackerApp.kt` -- calendar as home, list as the second tab, form unchanged -- REQ-13, REQ-23
- [x] `ui/list/SubscriptionsScreen.kt` -- next due line per row from `PaymentSchedule.nextDueOnOrAfter` -- REQ-23
- [x] `app/src/test/**` -- occurrence/totals/grid arithmetic and the calendar screen under Robolectric -- every matrix row

**Acceptance Criteria:**
- REQ-13: WHEN the calendar opens, the system shall render the current month Monday-first with one cell per day of that month and whole seven-cell rows.
- REQ-14: WHEN a day holds at least one occurrence, the system shall render a payment dot in that cell.
- REQ-15: WHEN a marked day holds an annual occurrence, the system shall render the annual marker instead of the ordinary dot.
- REQ-16: WHEN the previous or next control is tapped, the system shall render the adjacent month.
- REQ-17: WHEN a month renders, the system shall place each occurrence at `firstPaymentDate` stepped by count × unit.
- REQ-18: IF a monthly or yearly step lands on a missing day, THEN the system shall place it on that month's last day and keep the anchor day for the next step.
- REQ-19: WHEN a yearly subscription renders any month, the system shall mark it only in its own month, once per year.
- REQ-20: WHEN a day with occurrences is selected, the system shall show that day's per-currency total and the paying services.
- REQ-21: WHEN a month renders, the system shall show one total per payment currency and no converted figure.
- REQ-22: IF a month holds no occurrence, THEN the system shall render no marker and a zero total.
- REQ-23: WHEN a list row renders, the system shall show the first occurrence on or after today.
- REQ-24: WHEN the network is off, the system shall render the same marks and totals.

## Implementation Notes

- Route `full` and `risk: high`, inherited from the ticket and confirmed by the investigation: wrong occurrence arithmetic silently shows the wrong money, and the change spans domain, view model, and two screens.
- CHECKPOINT 1 could not be requested: this session is a delegated, non-interactive build with no human attached. The plan is written, its decisions are recorded in the story file's Notes, and the frozen block is left as approved-by-default with that caveat reported to the lead.
- Built as planned: no Room schema change (`app/schemas/.../1.json` untouched, database stays version 1), no new dependency in `app/build.gradle.kts`, no change to `AGENTS.md`, `DESIGN.md`, the epic, or any other story's file.
- `IntervalPhrase`'s private plural rule moved to `domain/RussianPlurals.kt` and now delegates, so the interval phrase and the calendar's "4 платежа" share one rule; story 1's `IntervalPhraseTest` still passes unchanged.
- `SubscriptionsScreen` gained `today: LocalDate = LocalDate.now()` (default keeps story 1's call sites) and lost the `navigationBarsPadding()` calls from its scroll content: the bottom navigation bar, not the screen, now consumes the system navigation inset.
- Two test-harness traps met and fixed: (1) a Compose `testTag` on the payment dot is invisible in the merged tree because the day cell is `clickable` and merges its descendants — the dot assertions use `useUnmergedTree = true`; (2) a `CalendarUiState` from `stateIn` only reflects a selection after `advanceUntilIdle()`, so the view-model test advances the test dispatcher before reading it.
- Lead review found one visual defect: in the selected-day state the detail row ran under the bottom navigation and its second line was cut mid-word. Root cause was layout, not text style: the sheet's content area is 28 dp taller than its visible box (the `offset(y = -28.dp)` overlap trick), the day detail was appended below the fold with no scroll adjustment, and the old one-line row squeezed the service names beside the amount so Compose ellipsized inside a word. Fix: compacted the sheet's vertical rhythm (hero paddings 18/16 → 14/12 and spacers 14/12 → 10, card padding 12 → 10, head spacer 10 → 8, weekday padding 6 → 4, week-row padding 4 → 3, detail divider 8/10 → 6/8, item gap 16 → 12) so the dataset's month fits without scrolling; the selected day's block is now a `BringIntoViewRequester` target revealed after layout on every selection change, so a taller row scrolls itself into view instead of being clipped; the day detail splits into a date + amount row (amount one line, right-aligned, `softWrap = false`) over a full-width service line that wraps on word boundaries, capped at three names plus "и ещё N" so truncation can never fall inside a word.
- Second device pass after that fix: one payment on 20 October (`12-calendar-october-one-payment.png`) and three payments that day (`13-calendar-october-three-payments.png`, dataset extended with Spotify Premium 9.99 USD and YouTube Premium 11.99 USD, both monthly from 20 October), plus a max-scroll check (`14-calendar-scrolled-to-bottom.png`); in all three the date row, the service line and the amount sit fully above the navigation bar.
- Emulator walkthrough on `emulator-5554` (945x2185 logical): the calendar opens on December 2026, two arrows move to October 2026, 15/20/24 October carry dots with 20 in gold, the hero reads `399.00 RUB` / `352.99 USD` and `из них годовых 339.00 USD`, selecting 20 October shows `20 октября 2026` with `339.00 USD` and the services below, November shows only 15 and 23 (no Adobe, and the 30-day subscription on the 23rd, not the 24th), the list shows next due 15 дек 2026 / 20 окт 2027 / 23 дек 2026, and after `adb shell cmd connectivity airplane-mode enable` plus a force-stop the calendar renders the same marks and totals.
- Walkthrough dataset note: the third subscription is named `Yandex Plus` rather than `Яндекс Плюс` because `adb shell input text` cannot send Cyrillic without an auxiliary IME; everything the story checks (unit, count, amount, currency, drift) is unaffected, and Cyrillic names are covered by the Robolectric and domain tests.
- Also met: `adb shell input text` leaves the field in an IME composition, so a later tap on a chip or the date field can commit a truncated value (the last typed character is lost). The walkthrough presses BACK after typing to commit before tapping elsewhere; this is a device-automation quirk, not app behaviour.

## Plan Change Log

- No plan-level loopback occurred; the plan was implemented as written.

## Review Triage Log

- Pass 1 — self-review only. No review subagent is available (delegation depth 1 of a maximum 1), so the quick/edge-case/verification-gap lenses were not launched; the lead should run `bmad-code-review` on the working tree.
  - verdict counts: high 0 / medium 0 / low 0 / false 0 / maybe-false 0; no reviewer findings to triage.
  - self-checks performed against the diff, the 84 unit tests and the device walkthrough: REQ-13 (grid arithmetic test + screenshots of October and November), REQ-14/REQ-15 (dot tags in the Compose test; gold dot on 20 October on the device), REQ-16 (view-model test + two arrow taps to October), REQ-17/REQ-18/REQ-19 (12 payment-schedule tests: leap February, 31 Jan → 28 Feb → 31 Mar, 29 February annual, every-30-days drift), REQ-20 (day-detail test and the device's `20 октября 2026 · Adobe Creative Cloud / 339.00 USD`), REQ-21 (per-currency totals in the model test and on screen), REQ-22 (unmarked grid and `0` on the fresh install screenshot), REQ-23 (two list tests plus three device rows), REQ-24 (airplane-mode walkthrough), INV-3 (`a month is not 30 days` test), INV-8 (merged manifest still requests no network permission).
  - known gaps left for later stories, not defects of this change: the hero shows totals in the app's `13.99 USD` format rather than the mockup's `13,99`, because story 1 settled one money format for every surface; icon-only controls (the day cells, the bottom-nav tabs) carry no `contentDescription` beyond the month arrows; the `Отчёты` and `Настройки` tabs are absent by design until stories 3 and 4.

## Design Notes

- **Occurrence algorithm (three lines).** Occurrence `i` (0 = the first payment) is `anchor.plusDays(i×count)` for DAY, `anchor.plusDays(i×count×7)` for WEEK, and for MONTH/YEAR `YearMonth.from(anchor).plusMonths(i×count)` (×12 for YEAR) with the day clamped to `min(anchor.dayOfMonth, lengthOfMonth())`. A month asks for the first index whose date is ≥ the 1st and collects while the date is ≤ the month's last day. Clamping always derives from the stored anchor, never from a previous clamped date — so 31 Jan → 28 Feb → 31 Mar.
- **Why no day-total arithmetic.** A single `days` column would fold "every month" and "every 30 days" together (INV-3, AGENTS.md). `occurrencesIn` never converts a month to days; only DAY and WEEK take a day step.
- **Totals count occurrences, not subscriptions.** A DAY/1 subscription occurs 28–31 times a month, so `MonthCalendar` flattens occurrences to (date, subscription) pairs and sums those. `Totals.byCurrency` groups by `currency` and sums `amountMinor` as `Long`, sorted by code for a stable screen.
- **Zero total.** No payment means no currency to label a total with, so the hero renders `0`; the base-currency zero arrives with story 3.
- **Annual marker precedence.** A cell has one dot: gold (annual) when any occurrence that day is yearly, coral otherwise — DESIGN.md gives gold to annual payments and the mockup shows one dot per day.
- **Next due date.** `nextDueOnOrAfter(today)` from the same occurrence function, so the list and calendar cannot disagree; the row keeps story 1's exact subtitle and gains a second meta line, which keeps REQ-10 and REQ-23 both true and `SubscriptionsScreenTest` green.
- **Navigation adaptation.** The mockup's four-item bottom nav becomes two items (Календарь, Подписки): the Отчёты tab is a non-goal of the epic and Настройки belongs to story 3, and the list has to stay reachable because REQ-23 is asserted there. Same pill styling, no dead tabs.
- **Hero.** Indigo gradient per DESIGN.md `card-hero`; the month name and two round arrows sit on top, then "К оплате в этом месяце" and one amount line per currency (`Money.formatAmount` + code, the app's single money format from story 1), then one pill per currency that has annual payments ("из них годовых …").
- **Grid geometry.** Seven weighted columns with 4dp gaps, 41dp cells at `sm` radius, weekday row Пн…Вс at 10sp in `ink-3` (the design's own muted tone), adjacent-month cells rendered muted and non-selectable as the mockup does, today ringed indigo, the selected day filled indigo.

## Verification

**Commands:**
- `.\gradlew.bat assembleDebug testDebugUnitTest --no-daemon --console=plain` -- expected: `BUILD SUCCESSFUL`; the JUnit XML under `app/build/test-results/testDebugUnitTest/` reports every story-1 test plus the new occurrence, totals, grid, view-model, and screen tests with 0 failures.
- Emulator walkthrough on `emulator-5554`: install, add a monthly, an every-30-days and an annual subscription, open October 2026, confirm the marks, the annual marker, the per-currency totals and the day detail, navigate to November and back, and check the list's next due dates; screenshots to `%TEMP%\payment-tracker-story2-evidence\`.

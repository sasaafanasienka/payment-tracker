<!-- bmad:context -->
<!-- Verified 2026-12-14 against 656802c. Managed by bmad-project-context; edits inside this block are replaced on refresh. Keep anything you want preserved outside the markers. -->

## payment-tracker

Android-приложение для учёта подписок: пользователь вручную заводит сервис, сумму и интервал, приложение показывает календарь платежей по дням и суммы по месяцам, включая годовые платежи, которые попадают в свой месяц. Стек: Kotlin, Jetpack Compose, Room, Gradle KTS. Планирование и тикеты — в `_bmad-output/`.

## Policy

- Не пушить в `main` напрямую — только через PR.
- Пользовательские данные живут только на устройстве: никакой синхронизации, аккаунтов, аналитики и crash-репортинга без явного согласования.
- Секреты, `local.properties` и keystore не коммитятся.
- Единственный внешний сетевой вызов — `https://api.frankfurter.dev/v2/rates` (курсы валют); другой сети в приложении нет.

## Where things are

- Планировочные документы и тикеты: `_bmad-output/`
- Выбор FX-API и его обоснование: `_bmad-output/research-free-fx-rate-api-no-key/research-free-fx-rate-api-no-key.md`
- Кастомизации BMAD: `_bmad/custom/`; `.agents/skills/` и `.claude/skills/` вручную не редактировать — обновляются через `npx bmad-method update`.

## Running and verifying

- `.\gradlew.bat testDebugUnitTest` — 220 юнит-тестов; гонять перед каждым PR.
- `.\gradlew.bat assembleDebug` — debug APK. `assembleRelease` подписывается только при наличии `keystore.properties` (в git не лежит), иначе APK выходит неподписанным.
- Релиз = тег `vX.Y.Z`: GitHub Actions (`.github/workflows/release.yml`) гоняет тесты, собирает и подписывает APK, публикует его в GitHub Release для Obtainium. `versionCode` вычисляется из тега, руками не правится.
- Подпись постоянная: смена ключа ломает обновления у всех, у кого приложение уже стоит.

## Conventions that differ from defaults

- Суммы — целые минорные единицы плюс код ISO 4217 (`amountMinor: Long`, `currency: String`), никогда не `Float`/`Double`.
- Оригинальная сумма и валюта платежа хранятся всегда; сумма в базовой валюте — производное значение для отображения, не замена оригинала.
- Интервал платежа — не enum, а единица (день, неделя, месяц, год) плюс количество: месяц ≠ 30 дней, «раз в 30 суток» должно оставаться отдельным случаем.
- Курсы валют кешируются с датой и используются офлайн; отсутствие курса не должно блокировать показ суммы в оригинальной валюте.
- Курсы — только Frankfurter **v2**. v1 (`api.frankfurter.app`) не использовать: BYN в нём отсутствует и молча выпадает из ответа при HTTP 200, ошибки не будет.

<!-- /bmad:context -->

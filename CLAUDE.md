# Приложение «Дела» (Android)

Клиент личного сервера задач. Сервер, API (`infra/tasks-api`) и замысел продукта
(`app/PRODUCT.md`) — в приватном репозитории `svladimir-cloud/harness-app`: читать
его перед изменениями поведения. Этот репозиторий публичный — никаких личных данных,
адресов, токенов и ключей; тестовые данные — вымышленные.

Владелец оценивает удобство, разработку ведёт Claude.

# Проверки

- Локально Android не собирается (нет SDK и Google Maven) — только GitHub Actions.
- Итог сборки ветки: `git fetch origin ci-status && git show origin/ci-status:<ветка, / → ->/README.md`;
  скриншоты экранов — PNG в той же папке (`git show origin/ci-status:<папка>/01-now-busy.png > /tmp/x.png`
  и открыть). Работа не готова, пока там не `success` и скриншоты не просмотрены.
- Скриншоты: `app/src/test/.../ScreenshotTest.kt` (Roborazzi), юнит-тесты — `ParseTest.kt`;
  в CI всё это — `recordRoborazziDebug`.
  Новый экран или состояние — новый скриншот.

# Правила

- Работа — в ветке и pull request; `main` (релиз для Obtainium) сливает владелец.
- Коммиты на русском: что и зачем.
- Экраны — без сети и `Prefs` внутри (`NowContent`, `IdeasContent`, `AppFrame`): данные
  и действия снаружи, иначе их не снять на скриншот.
- Статистика (`Usage.log`) — только имя события и короткие свойства, без текстов дел.
- Модель на сервере вызывается только вводом (`/capture`); экраны и виджет — без неё.

# Подводные камни

- `HttpURLConnection` не умеет PATCH: POST с `X-HTTP-Method-Override: PATCH`.
- Виджет (Glance) в другом процессе: только кэш `Prefs.cachedNow` и `updateAll`; по
  расписанию — не чаще 15 минут.
- В Robolectric нет Keystore: `Prefs` (EncryptedSharedPreferences) в тестах не трогать.

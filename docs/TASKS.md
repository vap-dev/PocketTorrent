# TASKS.md — PocketTorrent

## 1. Назначение

Разбивка итераций 0–7 из `SPEC.md` на задачи размером ≤ 1 день (≤ 8 часов). Формат подходит для Trello/Linear/GitHub Issues.

Правила:

- Задача считается выполненной, только если пройден её критерий готовности.
- Задачи с зависимостями не начинаются до закрытия зависимостей.
- Если задача ссылается на `LIBS_VERIFY.md`, соответствующая проверка должна быть закрыта до реализации.
- Если фактический API libtorrent4j отличается от `CONTRACTS.md`, сначала правится контракт, потом код.

Обозначения:

- `[ ]` — не выполнено.
- `[x]` — выполнено.
- `P0` — блокирует итерацию.
- `P1` — нужно к концу итерации.
- `P2` — можно перенести на полировку.
- `~Nh` — оценка в часах.
- `dep:` — зависимости.

---

## 2. Итерация 0 — Каркас проекта и зависимости

Цель: собираемый APK с libtorrent4j и корректным Manifest.

### 0.1. Gradle-каркас

- [ ] `P0` `~2h` Создать проект `app`, `compileSdk 34`, `minSdk 26`, `targetSdk 34`.
- [ ] `P0` `~1h` Подключить Compose BOM, Material 3, Navigation Compose.
- [ ] `P0` `~1h` Подключить Room + KSP.
- [ ] `P0` `~0.5h` Подключить DataStore Preferences.
- [ ] `P0` `~1h` Подключить `libtorrent4j`, `libtorrent4j-android-arm64`, `libtorrent4j-android-arm`.
- [ ] `P0` `~1h` Настроить `abiFilters = ["arm64-v8a", "armeabi-v7a"]`.
- [ ] `P1` `~0.5h` Настроить `packaging.jniLibs.useLegacyPackaging = false`.
- [ ] `P1` `~1h` Настроить release: `isMinifyEnabled`, `isShrinkResources`, `proguard-rules.pro`.
- [ ] `P1` `~0.5h` Вынести версии в `gradle/libs.versions.toml`.
- **Готово, если:** `./gradlew :app:assembleDebug` собирается, APK содержит `libtorrent4j` под оба ABI.

### 0.2. Manifest и ресурсы

- [ ] `P0` `~1h` Добавить разрешения из `SPEC.md` 5.1.
- [ ] `P0` `~0.5h` Добавить `WRITE_EXTERNAL_STORAGE` с `maxSdkVersion="28"`.
- [ ] `P0` `~1h` Добавить `TorrentForegroundService` с `foregroundServiceType="dataSync"`.
- [ ] `P0` `~1h` Добавить `FileProvider` и `res/xml/file_paths.xml`.
- [ ] `P0` `~1h` Добавить intent-filter для `magnet:` и `application/x-bittorrent`.
- [ ] `P1` `~0.5h` Настроить `POST_NOTIFICATIONS` запрос в UI на Android 13+.
- **Готово, если:** `AndroidManifest.xml` валиден, приложение запускается, `FileProvider` доступен.

### 0.3. Проверка libtorrent4j

- [ ] `P0` `~2h` Распаковать AAR, просмотреть классы через `javap` / Android Studio.
- [ ] `P0` `~1h` Заполнить разделы 3–10 `LIBS_VERIFY.md`.
- [ ] `P0` `~1h` Создать минимальный `SessionManager`, старт и стоп без `UnsatisfiedLinkError`.
- [ ] `P1` `~0.5h` Зафиксировать фактические сигнатуры в журнале решений `LIBS_VERIFY.md`.
- **Готово, если:** на Redmi Note 8T сессия стартует и останавливается, приложение не падает.

---

## 3. Итерация 1 — Слой данных и SettingsRepository

Цель: Room и DataStore работают, `AppContainer` собирает зависимости.

### 1.1. Room

- [ ] `P0` `~2h` `TorrentEntity` по `CONTRACTS.md` 10.1.
- [ ] `P0` `~2h` `TorrentDao` по `CONTRACTS.md` 10.2.
- [ ] `P0` `~1h` `AppDatabase`.
- [ ] `P1` `~1h` `TorrentRepository`.
- [ ] `P1` `~0.5h` Миграции/`fallbackToDestructiveMigration` для debug.
- **Готово, если:** insert/upsert/delete/observeAll работают в unit/instrumented-тесте.

### 1.2. DataStore

- [ ] `P0` `~1h` `SettingsKeys` по `CONTRACTS.md` 6.1.
- [ ] `P0` `~1h` `UserSettings` по `CONTRACTS.md` 6.2.
- [ ] `P0` `~2h` `SettingsRepository`: чтение/запись, дефолты, Flow.
- [ ] `P1` `~1h` Валидация: `batteryThreshold` 5..50, лимиты ≥ 0, `ratioLimit` ≥ 0.
- [ ] `P1` `~0.5h` Unit-тест на дефолты и маппинг.
- **Готово, если:** настройки читаются/пишутся, `Flow<UserSettings>` эмитит изменения.

### 1.3. AppContainer и App

- [ ] `P0` `~1h` `App` + `AppContainer` по `SPEC.md` 8.1.
- [ ] `P0` `~0.5h` `useFakeEngine` флаг в `BuildConfig`.
- [ ] `P1` `~1h` Провайдеры `SettingsRepository`, `TorrentRepository`, `TorrentEngineApi`.
- **Готово, если:** `App.container` доступен из Activity/Service/ViewModel.

---

## 4. Итерация 2 — TorrentEngine и TorrentForegroundService

Цель: magnet скачивается в фоне, после перезапуска продолжается без пересчёта хэша.

### 2.1. Модели

- [ ] `P0` `~0.5h` `TorrentUiStatus`, `PauseReason`, `FilePriorityUi` по `CONTRACTS.md` 3.
- [ ] `P0` `~1h` `TorrentStateUi`, `SessionStatsUi` по `CONTRACTS.md` 4.
- [ ] `P0` `~1h` `PreviewState`, `PreviewFile` по `CONTRACTS.md` 4.3.
- [ ] `P1` `~1h` `TorrentDetailUi`, `FileStateUi`, `TrackerUi`, `PeerUi`.
- **Готово, если:** модели компилируются и не зависят от libtorrent4j.

### 2.2. TorrentEngineApi и FakeTorrentEngine

- [ ] `P0` `~1h` `TorrentEngineApi` по `CONTRACTS.md` 7.
- [ ] `P0` `~3h` `FakeTorrentEngine`: 3–4 торрента, прогресс раз в секунду, `PauseReason`.
- [ ] `P1` `~1h` `FakeTorrentEngine`: `PreviewState`, `confirmPreview`, `setFilePriority`.
- [ ] `P1` `~1h` `FakeTorrentEngine`: `pauseActiveByPolicy` / `resumePolicyPaused`.
- **Готово, если:** UI можно верстать без libtorrent4j.

### 2.3. TorrentEngine

- [ ] `P0` `dep: 0.3` `~1h` `SessionManager` + `SettingsPack` с `cache_size = 1024`.
- [ ] `P0` `~2h` `AlertListener` на `ADD_TORRENT`, `METADATA_RECEIVED`, `TORRENT_FINISHED`, `SAVE_RESUME_DATA`, `TORRENT_ERROR`.
- [ ] `P0` `~2h` `FastResumeStorage`: сохранение `.torrent` и `.resume`, атомарная запись, `Mutex`.
- [ ] `P0` `~2h` `restoreSavedTorrents` при старте: чтение `.resume` и добавление без recheck.
- [ ] `P0` `~1h` `addMagnet(magnet, saveDir, paused = true)`.
- [ ] `P0` `~1h` `confirmPreview`: приоритеты + `resume`.
- [ ] `P0` `~1h` `pauseTorrent` / `resumeTorrent` с `PauseReason`.
- [ ] `P0` `~1h` `pauseActiveByPolicy` / `resumePolicyPaused`.
- [ ] `P0` `~2h` `updateTorrents` и `_totalStats` раз в 1 секунду.
- [ ] `P0` `~2h` `stopGracefully` с ожиданием `SAVE_RESUME_DATA` и таймаутом 3 с.
- [ ] `P0` `~1h` `removeTorrent(deleteFiles)`.
- [ ] `P0` `~1h` `forceRecheck`, `setFilePriority`, `addTracker`.
- [ ] `P0` `~2h` `observeDetail(hash)`.
- [ ] `P0` `~1h` `openFile(hash, index)` через `FileProvider` / `MediaStore`.
- [ ] `P0` `~1h` `applyUserSettings(settings)`.
- **Готово, если:** magnet скачивается, статусы и скорости обновляются, fastresume сохраняется и восстанавливается.

### 2.4. TorrentForegroundService

- [ ] `P0` `dep: 2.3` `~1h` `ServiceCompat.startForeground(..., FOREGROUND_SERVICE_TYPE_DATA_SYNC)`.
- [ ] `P0` `~1h` Канал уведомления, `NotificationCompat.Builder`.
- [ ] `P0` `~1h` Наблюдение `totalStats`, обновление уведомления со скоростями и количеством активных.
- [ ] `P0` `~1h` Динамические действия: «Пауза / Возобновить» и «Выход».
- [ ] `P0` `~1h` `ACTION_PAUSE_ALL` → `pauseActiveByPolicy(USER)`, `ACTION_RESUME_ALL` → `resumePolicyPaused(USER)`, `ACTION_STOP` → `stopGracefully`.
- [ ] `P0` `~1h` Условие остановки сервиса по `SPEC.md` 3.3.
- [ ] `P0` `~1h` WakeLock по наличию активных задач.
- [ ] `P1` `~1h` `NetworkMonitor` с начальной проверкой и `onLost`.
- [ ] `P1` `~1h` `BatteryMonitor` с порогом и гистерезисом +5%.
- **Готово, если:** сервис держит процесс, уведомление обновляется, остановка корректна.

### 2.5. Приёмка итерации

- [ ] `P0` `~2h` Ручной тест: magnet → download → пауза → перезапуск приложения → продолжение с того же процента.
- [ ] `P0` `~1h` Проверить отсутствие пересчёта хэша после перезапуска.
- [ ] `P1` `~1h` Проверить `stopGracefully` на заблокированном экране.
- [ ] `P1` `~0.5h` Зафиксировать результаты в `QA_CHECKLIST.md`.

---

## 5. Итерация 3 — Экран «Торренты», навигация, вкладка «Добавить»

Цель: список, фильтры, меню `⋮`, диалог удаления, переход на «Новый торрент».

### 3.1. Тема и форматирование

- [ ] `P0` `~1h` `PocketTheme.kt` по цветам из `SPEC.md` 6.1 и `pockettorrent_board.svg`.
- [ ] `P0` `~1h` `Formatters.kt` по `CONTRACTS.md` 12.
- [ ] `P1` `~0.5h` Типографика: Roboto, размеры 10–17 sp.
- **Готово, если:** ru/en форматирование соответствует SPEC.

### 3.2. Навигация

- [ ] `P0` `~1h` `AppNavHost.kt` с маршрутами `downloads`, `add`, `detail/{hash}`, `settings`.
- [ ] `P0` `~1h` Нижняя навигация из трёх вкладок: «Торренты», «Добавить», «Настройки».
- [ ] `P1` `~1h` Deep links для `magnet:` и `application/x-bittorrent`.
- **Готово, если:** переключение вкладок работает, deep link открывает `add`.

### 3.3. DownloadsViewModel

- [ ] `P0` `~1h` `DownloadsUiState`, `DownloadsFilter`, `DownloadsEvent` по `CONTRACTS.md` 13.1.
- [ ] `P0` `~1h` Подписка на `engine.torrents`, `engine.totalStats`.
- [ ] `P0` `~1h` Локальная фильтрация без перезагрузки списка.
- [ ] `P1` `~0.5h` Индикатор сети из `NetworkMonitor`.
- **Готово, если:** фильтры работают, UI получает обновления.

### 3.4. Экран «Торренты»

- [ ] `P0` `~2h` Шапка: иконка, заголовок, индикатор сети.
- [ ] `P0` `~1h` Строка суммарной статистики.
- [ ] `P0` `~1h` Чипы «Все / Загрузки / Завершённые».
- [ ] `P0` `~2h` Карточка: название, статус, `⋮`, прогресс, скачано/всего, процент, скорости, ETA, пиры.
- [ ] `P0` `~1h` Статус «Раздача» (не «Раздаётся»), цвета по `CONTRACTS.md` 3.1.
- [ ] `P0` `~1h` Меню `⋮`: «Пауза / Возобновить», «Пересчитать хэш», «Удалить…».
- [ ] `P0` `~1h` `DeleteTorrentDialog` с двумя опциями.
- [ ] `P1` `~1h` Пустое состояние: «Нет загрузок» + кнопка «Добавить торрент».
- [ ] `P1` `~0.5h` `contentDescription` для иконок.
- **Готово, если:** можно добавить раздачу, ставить на паузу, возобновлять, удалять с файлами и без.

### 3.5. Вкладка «Добавить»

- [ ] `P0` `~1h` Экран/шит выбора источника: magnet или `.torrent`.
- [ ] `P0` `~1h` Поле magnet с авточтением из буфера.
- [ ] `P0` `~1h` `ActivityResultContracts.OpenDocument` для `.torrent`.
- [ ] `P0` `~0.5h` Переход на `add` с предзаполненным источником.
- **Готово, если:** оба источника доходят до экрана «Новый торрент».

### 3.6. Приёмка итерации

- [ ] `P0` `~1h` Ручной тест: добавить magnet, пауза, возобновление, удаление с файлами.
- [ ] `P1` `~0.5h` Проверить фильтры: «Загрузки» и «Завершённые».
- [ ] `P1` `~0.5h` Проверить меню `⋮` на всех статусах.

---

## 6. Итерация 4 — Экран «Новый торрент»

Цель: предпросмотр, выбор папки и файлов до старта.

### 4.1. AddTorrentViewModel

- [ ] `P0` `~1h` `AddTorrentUiState`, `AddSource` по `CONTRACTS.md` 13.2.
- [ ] `P0` `~1h` Подписка на `engine.preview`.
- [ ] `P0` `~1h` Расчёт `canStart` по `CONTRACTS.md` 13.2.
- [ ] `P1` `~0.5h` Таймаут метаданных 30–60 с и переход в `Error`.
- **Готово, если:** `canStart` корректен для всех состояний.

### 4.2. Экран «Новый торрент»

- [ ] `P0` `~1h` Верхняя панель: назад, «Новый торрент», шаг `3/4`.
- [ ] `P0` `~1h` Сводная карточка: название, размер, файлов, свободно, сиды/пиры.
- [ ] `P0` `~1h` Карточка папки: путь, пояснение `app-specific / SAF`, chevron.
- [ ] `P0` `~1h` Выбор папки через SAF или app-specific по умолчанию.
- [ ] `P0` `~2h` Карточка файлов: switch, имя, размер, пересчёт выбранного объёма.
- [ ] `P0` `~1h` `Priority.IGNORE` для выключенных файлов.
- [ ] `P0` `~1h` Кнопка «Начать загрузку» и вызов `confirmPreview`.
- [ ] `P1` `~1h` Состояние «Получение метаданных...».
- [ ] `P1` `~1h` Состояние `Error` с кнопкой «Повторить».
- **Готово, если:** отмеченные файлы скачиваются, снятые получают `IGNORE` и не занимают место.

### 4.3. Приёмка итерации

- [ ] `P0` `~1h` Magnet: `ADDING_METADATA → PREVIEW → DOWNLOADING`.
- [ ] `P0` `~1h` `.torrent`: парсинг и предпросмотр.
- [ ] `P1` `~0.5h` Проверить, что снятые файлы не появляются на диске.

---

## 7. Итерация 5 — Экран «Детали раздачи»

Цель: обзор, файлы, трекеры и пиры, открытие файла.

### 5.1. DetailViewModel

- [ ] `P0` `~1h` `DetailUiState`, `DetailTab` по `CONTRACTS.md` 13.3.
- [ ] `P0` `~1h` Подписка на `engine.observeDetail(hash)`.
- [ ] `P1` `~0.5h` Обработка ошибок.
- **Готово, если:** экран получает `TorrentDetailUi`.

### 5.2. Вкладка «Обзор»

- [ ] `P0` `~1h` Карточки `Ratio`, `Сиды`, `Пиры` (подключено/всего).
- [ ] `P0` `~1h` `InfoHash` с кнопкой копирования.
- [ ] `P0` `~0.5h` Путь, время загрузки, ETA.
- [ ] `P0` `~1h` `Recheck` → `forceRecheck`.
- [ ] `P0` `~1h` «Прогресс файлов» с индивидуальным прогрессом.
- [ ] `P0` `~1h` Кнопка «Открыть» по правилам `SPEC.md` 2.4.
- **Готово, если:** все поля заполняются и обновляются.

### 5.3. Вкладка «Файлы»

- [ ] `P0` `~1h` Список файлов с прогрессом.
- [ ] `P0` `~1h` Смена приоритета на лету.
- [ ] `P0` `~1h` «Открыть» для завершённого файла через `FileProvider` / `MediaStore`.
- **Готово, если:** приоритеты меняются без перезапуска загрузки.

### 5.4. Вкладка «Трекеры»

- [ ] `P0` `~1h` Список трекеров и статусов.
- [ ] `P0` `~1h` Ручное добавление трекера.
- [ ] `P0` `~1h` Активные пиры.
- **Готово, если:** добавление трекера влияет на сессию.

### 5.5. Приёмка итерации

- [ ] `P0` `~1h` Открытие готового файла системным приложением.
- [ ] `P1` `~0.5h` Проверка `Recheck`.
- [ ] `P1` `~0.5h` Проверка добавления трекера.

---

## 8. Итерация 6 — Настройки, «Только Wi-Fi», батарея

Цель: экран настроек, `NetworkMonitor`, `BatteryMonitor`, лимиты, автостоп раздачи.

### 6.1. SettingsViewModel и экран

- [ ] `P0` `~1h` `SettingsUiState` по `CONTRACTS.md` 13.4.
- [ ] `P0` `~2h` Экран «Настройки» со скроллом и секциями:
  - «Сеть и питание»;
  - «Лимиты скорости»;
  - «BitTorrent»;
  - «Загрузки».
- [ ] `P0` `~1h` Сохранение в DataStore и вызов `engine.applyUserSettings`.
- [ ] `P1` `~1h` Валидация: порог 5..50, лимиты ≥ 0.
- **Готово, если:** все настройки читаются/пишутся и применяются к сессии.

### 6.2. NetworkMonitor

- [ ] `P0` `~2h` `NetworkMonitor` по `CONTRACTS.md` 9.1.
- [ ] `P0` `~1h` Начальная проверка сети.
- [ ] `P0` `~1h` `pauseActiveByPolicy(WIFI_POLICY)`.
- [ ] `P0` `~1h` `resumePolicyPaused(WIFI_POLICY)`.
- [ ] `P0` `~0.5h` Ручная пауза не снимается.
- **Готово, если:** на мобильной сети активные задачи → «Ожидание Wi-Fi», возврат Wi-Fi → возобновление только policy-пауз.

### 6.3. BatteryMonitor

- [ ] `P0` `~2h` `BatteryMonitor` по `CONTRACTS.md` 9.2.
- [ ] `P0` `~1h` Порог 20% и гистерезис +5%.
- [ ] `P0` `~1h` «Только от зарядного устройства».
- [ ] `P0` `~1h` `pauseActiveByPolicy(BATTERY_POLICY)` / `resumePolicyPaused(BATTERY_POLICY)`.
- **Готово, если:** при низком заряде задачи → «Ожидание зарядки», при восстановлении — возобновляются.

### 6.4. Автостоп раздачи и Ratio

- [ ] `P0` `~1h` `TORRENT_FINISHED` → `pauseTorrent(hash, SEEDING_STOP)` при `autoStopSeeding`.
- [ ] `P0` `~1h` Stats-loop: `ratioLimit > 0 && isSeeding && ratio >= limit` → `SEEDING_STOP`.
- [ ] `P1` `~0.5h` Сохранение fastresume после автостопа.
- **Готово, если:** раздача останавливается при 100% и при достижении Ratio.

### 6.5. Приёмка итерации

- [ ] `P0` `~1h` Wi-Fi → мобильная → Wi-Fi: policy-паузы и возобновления.
- [ ] `P0` `~1h` Ручная пауза не снимается возвратом Wi-Fi.
- [ ] `P1` `~0.5h` Батарея: порог и гистерезис.
- [ ] `P1` `~0.5h` Автостоп раздачи.

---

## 9. Итерация 7 — Полировка и приёмка на Redmi Note 8T

Цель: пройти приёмочные сценарии из `SPEC.md` 12.

### 7.1. Сценарии

- [ ] `P0` `~1h` Перехват `magnet:` из мобильного браузера.
- [ ] `P0` `~1h` Перехват `.torrent` из мессенджера/проводника.
- [ ] `P0` `~2h` 3–5 одновременных загрузок: ОЗУ, отсутствие выгрузки MIUI.
- [ ] `P0` `~1h` `stopGracefully` и восстановление fastresume.
- [ ] `P0` `~1h` Уведомление и `dataSync` на Android 13/14.
- [ ] `P0` `~0.5h` Пустые/ошибочные состояния.
- [ ] `P0` `~0.5h` Форматирование чисел ru/en.
- [ ] `P1` `~0.5h` Тёмная/светлая тема.
- **Готово, если:** все пункты `SPEC.md` 12 пройдены.

### 7.2. Сборка и релиз

- [ ] `P0` `~1h` Debug APK.
- [ ] `P0` `~1h` Release AAB с ABI-сплитами.
- [ ] `P0` `~0.5h` Проверить per-ABI размер ≤ 15 МБ.
- [ ] `P1` `~0.5h` Проверить R8/ProGuard: libtorrent4j не вырезан.
- [ ] `P1` `~0.5h` Обновить `QA_CHECKLIST.md` по итогам.

---

## 10. Критический путь

```text
0.1 → 0.2 → 0.3 → 1.1 → 1.2 → 1.3
                         ↓
                       2.1 → 2.2 → 2.3 → 2.4 → 2.5
                                     ↓
                       3.1 → 3.2 → 3.3 → 3.4 → 3.5 → 3.6
                                     ↓
                       4.1 → 4.2 → 4.3
                                     ↓
                       5.1 → 5.2 → 5.3 → 5.4 → 5.5
                                     ↓
                       6.1 → 6.2 → 6.3 → 6.4 → 6.5
                                     ↓
                             7.1 → 7.2
```

Параллельно можно вести:

- `3.1`, `3.2` и `FakeTorrentEngine` (2.2) — до завершения `2.3`.
- `6.1` — после `1.2`, не дожидаясь `2.4`.
- `5.x` — на `FakeTorrentEngine`, затем переключить на реальный движок.

---

## 11. Что можно ускорить

- Вести UI на `FakeTorrentEngine`, пока `2.3` в работе.
- Писать unit-тесты на `Formatters`, `UserSettings`, `DownloadsFilter` без Android.
- Собрать `QA_CHECKLIST.md` до итерации 2, чтобы приёмка шла по готовому списку.
- Заранее подготовить `libs.versions.toml`, `AndroidManifest.xml`, `file_paths.xml`, `proguard-rules.pro` из `SPEC.md` 9.

---

## 12. Definition of Done для итерации

Итерация считается закрытой, если:

- все `P0` задачи закрыты;
- `P1` задачи закрыты или явно перенесены с причиной;
- приёмочные сценарии итерации пройдены на Redmi Note 8T;
- `SPEC.md`, `CONTRACTS.md`, `LIBS_VERIFY.md` не противоречат коду;
- новые факты по libtorrent4j внесены в `LIBS_VERIFY.md`;
- изменения в поведении внесены в `SPEC.md` или `CONTRACTS.md`.
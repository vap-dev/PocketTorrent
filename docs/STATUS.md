# STATUS.md — PocketTorrent

**Дата обновления:** 2026-12-29  
**Репозиторий:** `/home/vap/harness/android/apps/PocketTorrent`  
**GitHub:** `https://github.com/vap-dev/PocketTorrent`  
**Целевое устройство:** Redmi Note 8T (`13c208c0`), Android 10+ / MIUI, 4 ГБ ОЗУ

---

## 1. Текущее состояние (сводка)

- **Итерация 0 (каркас и зависимости):** закрыта.
- **Итерация 1 (Room, DataStore, тесты):** закрыта.
- **Сверка libtorrent4j 2.1.0-39:** закрыта (`docs/LIBS_VERIFY.md` заполнен, `CONTRACTS.md` и `SPEC.md` синхронизированы).
- **Итерация 2.3 (TorrentEngine, AlertDispatcher, FastResumeStorage):** реализована, сборка и unit-тесты зелёные.
- **Итерация 2.4 (TorrentForegroundService, NetworkMonitor, BatteryMonitor, манифест):** следующая, ещё не начата.
- **`FAKE_ENGINE`:** `true` (в `app/build.gradle.kts`). Переключать в `false` только после приёмки реального движка на устройстве.
- **Модуль `:engine`:** отсутствует; в `settings.gradle.kts` только `:app`.
- **Битый черновик:** `_backup_iteration2/SessionEngine.kt.broken` (не трогать; в `.gitignore`).

---

## 2. Git

Последние коммиты:

```text
70614b0 feat: implement libtorrent4j TorrentEngine with alert dispatcher and fastresume storage
7744cef docs: verify libtorrent4j 2.1.0-39 signatures and sync contracts
8ecc538 chore: gitignore temp artifacts (_lt4j_tmp, smoke screenshots, ALL_SIGNATURES.txt)
1623e26 Iteration 1.1/1.2: minimal tests (TorrentDao instrumented, UserSettings normalized) + androidx.test:runner
5520fb0 Iteration 0–1: scaffold, Room, DataStore, FakeTorrentEngine
0822240 Initial commit from base-compose
```

Правила git:
- `_backup_*/`, `_backup_leftover/`, `_lt4j_tmp/`, `_smoke_*.png`, `ALL_SIGNATURES.txt` — в `.gitignore`.
- `docs/TASKS.md` без явной просьбы не менять.
- `docs/SPEC.md` и `docs/CONTRACTS.md` менять только по явной просьбе или при синхронизации сигнатур, не меняя поведение верхнего уровня.
- Не коммитить `local.properties`, `*.keystore`, `*.jks`.

---

## 3. Реализовано в коде

### 3.1. Сборка и манифест
- `compileSdk 34`, `targetSdk 34`, `minSdk 26`, JDK 17, Kotlin 2.0.21, KSP.
- Compose BOM, Material 3, Navigation Compose, Room 2.6.1, DataStore Preferences, coroutines.
- `libtorrent4j 2.1.0-39` + `libtorrent4j-android-arm64` + `libtorrent4j-android-arm`.
- ABI: `arm64-v8a`, `armeabi-v7a`; `useLegacyPackaging = false`.
- Release: R8/ProGuard keep rules для `org.libtorrent4j.**`.
- Манифест: разрешения (`INTERNET`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`, `POST_NOTIFICATIONS`, `WAKE_LOCK`, `WRITE_EXTERNAL_STORAGE` maxSdk=28), `FileProvider` (`${applicationId}.fileprovider`), intent-filter `magnet:` и `application/x-bittorrent`.
- `TorrentForegroundService` в манифесте пока закомментирован (включается в итерации 2.4).
- Ресурсы: `themes.xml` (`Theme.PocketTorrent`), `colors.xml`, `strings.xml`, adaptive icon (`ic_launcher`, `ic_launcher_round`, `ic_launcher_foreground`).

### 3.2. Слой данных
- Room:
  - `data/db/TorrentEntity.kt`
  - `data/db/TorrentDao.kt`
  - `data/db/AppDatabase.kt` (`fallbackToDestructiveMigration` для debug)
  - `data/TorrentRepository.kt`
- DataStore:
  - `data/prefs/SettingsKeys.kt`
  - `data/prefs/UserSettings.kt` (18 полей, `normalized()`)
  - `data/prefs/SettingsRepository.kt`
- DI:
  - `App.kt` + `AppContainer.kt` (`settingsRepository`, `torrentRepository`, `torrentEngine`)
  - `BuildConfig.FAKE_ENGINE`

### 3.3. P2P-слой
- `p2p/model/Models.kt`: `TorrentUiStatus`, `PauseReason`, `FilePriorityUi`, `TorrentStateUi`, `SessionStatsUi`, `PreviewState`, `PreviewFile`, `FileStateUi`, `TrackerUi`, `PeerUi`, `TorrentDetailUi`.
- `p2p/TorrentEngineApi.kt`.
- `p2p/FakeTorrentEngine.kt`: демо-торренты, тик раз в секунду, policy-паузы, preview.
- **Реальный движок (2.3):**
  - `p2p/TorrentEngine.kt` (~42 KB): реализация `TorrentEngineApi` поверх libtorrent4j 2.1.0-39;
  - `p2p/AlertDispatcher.kt`: фильтрация и преобразование алертов в `EngineEvent`;
  - `p2p/FastResumeStorage.kt`: атомарная запись `filesDir/torrents/<hash>.resume|.torrent`, `Mutex`;
  - `AppContainer.kt`: `else`-ветка создаёт `TorrentEngine`, `FAKE_ENGINE` остаётся `true`.

### 3.4. UI
- `ui/theme/PocketTheme.kt` (`PocketColors`, тёмная/светлая схема, типографика).
- `ui/format/Formatters.kt` (ru/en: байты, скорости, проценты, ETA, ratio).
- `ui/nav/AppNavHost.kt`:
  - маршруты `downloads`, `add`, `settings`, `detail/{infoHash}`;
  - нижняя навигация: **Торренты / Добавить / Настройки** (FAB не используется);
  - заглушки экранов.
- `MainActivity.kt`.
- На экране «Настройки» — отладочный блок с версией, номером сборки и `BUILD_TIME` (по просьбе пользователя; секции настроек из SPEC §6.5 — в итерации 6).

### 3.5. Тесты
- `app/src/androidTest/.../TorrentDaoTest.kt` — in-memory Room: insert/upsert/delete/observeAll — **5/5 OK**.
- `app/src/test/.../UserSettingsTest.kt` — `UserSettings.normalized()` — **6/6 OK**.
- В `libs.versions.toml`: `junit`, `androidx.test.ext:junit`, `androidx.test:runner:1.5.2`, `room-testing`, `kotlinx-coroutines-test`.

---

## 4. Проверка на устройстве

- Итерации 0–1: APK собран и установлен на `13c208c0`, запуск через `monkey`, crash/ANR отсутствуют, все три вкладки переключаются (`uiautomator dump` + тапы).
- Итерация 2.3: `assembleDebug` и `testDebugUnitTest` — BUILD SUCCESSFUL; проверка реального движка на устройстве (magnet → download → пауза → перезапуск → продолжение) **ещё не проводилась**.

---

## 5. Фактические сигнатуры libtorrent4j 2.1.0-39 (ключевые DIFF)

Подробности — в `docs/LIBS_VERIFY.md` и `docs/CONTRACTS.md`:

- `AlertListener` — пакет **`org.libtorrent4j`**, не `org.libtorrent4j.alerts`.
- `SessionManager.start(SessionParams)`.
- `TorrentStatus`:
  - нет `hasError()`, `isPaused()`, `isChecking()`, `eta()`, `ratio()`;
  - используется `state(): TorrentStatusState` и доступные поля (`totalDownload()`, `progressPpm()`, `hasMetadata()` и т.д.).
- `saveResumeData` принимает `resume_data_flags_t`, а не `int`.
- `torrentFile()` возвращает `TorrentInfo`, а не `ByteArray`.
- вместо `swig().torrents()` — `get_torrents()`.
- вместо `set_settings` — `applySettings`.
- в `SettingsPack` нет `cache_size` и `enable_pex`.
- `torrent_flags_t` — SWIG-класс, не набор констант.
- `PeerUi.endpoint` — только IP (порта в `PeerInfo` нет).
- у трекеров доступен только `isVerified()` (message/peers недоступны).
- PEX управляется per-torrent флагом `DISABLE_PEX`.

---

## 6. Harness и команды

Родительские правила: `/home/vap/harness/android/AGENTS.md`.

Сборка (обязательно с `ANDROID_USER_HOME`):
```bash
cd /home/vap/harness/android/apps/PocketTorrent
ANDROID_USER_HOME=/home/vap/harness/android/.android ./gradlew :app:assembleDebug --stacktrace
```

Тесты:
```bash
ANDROID_USER_HOME=/home/vap/harness/android/.android ./gradlew :app:testDebugUnitTest :app:connectedDebugAndroidTest --stacktrace
```

Деплой:
```bash
../../scripts/deploy.sh
# или
../../scripts/adb_install.sh app/build/outputs/apk/debug/app-debug.apk com.vap.pockettorrent
```

Полезное на устройстве:
```bash
adb shell pm list packages | grep pockettorrent
adb shell monkey -p com.vap.pockettorrent -c android.intent.category.LAUNCHER 1
adb logcat -d -s AndroidRuntime:E | tail -50
```

Ограничения песочницы DSH:
- `debug.keystore`: `/home/vap/harness/android/.android/debug.keystore` — не удалять.
- Если `bwrap` падает на отсутствующих кэш-каталогах, создать на хосте:
  `~/.cache/go-build ~/go/pkg/mod ~/.cache/pip ~/.npm ~/.bun/install/cache`
- `sandboxRoots` для DSH: `/home/vap/harness/android/.gradle-cache`, `/home/vap/harness/android/.android`.

---

## 7. Правила работы для новых сессий

1. **Одна крупная задача / итерация — одна новая сессия.** Не тащить старый контекст.
2. **Не выводить в чат большие файлы и дампы** (`javap`, `uiautomator XML`, полные таблицы). Использовать `grep`/`sed`/`head`.
3. **Перед изменениями читать** `AGENTS.md`, `docs/CONTRACTS.md`, нужный раздел `docs/TASKS.md` / `docs/SPEC.md`, сверять сигнатуры по `docs/LIBS_VERIFY.md`.
4. **`docs/TASKS.md` не менять.** `docs/SPEC.md`/`CONTRACTS.md` — только по явной просьбе или при синхронизации сигнатур.
5. **`FAKE_ENGINE = true`**, пока реальный движок не проверен на устройстве.
6. **Не выдумывать модули** — в проекте только `:app`.
7. **Статус раздачи — «Раздача»**, не «Раздаётся».
8. **PauseReason**: `USER`, `WIFI_POLICY`, `BATTERY_POLICY`, `SEEDING_STOP`.
9. **Fastresume**: атомарная запись, debounce, не на каждый `STATE_CHANGED`.
10. **Сервис**: `ServiceCompat.startForeground(..., FOREGROUND_SERVICE_TYPE_DATA_SYNC)`; не создаёт собственный `TorrentEngine`.

---

## 8. Следующий шаг — Итерация 2.4

По `docs/TASKS.md`:

1. `policy/NetworkMonitor.kt`:
   - `ConnectivityManager.NetworkCallback`;
   - начальная проверка сети при старте;
   - `onLost` пересчитывает по `activeNetwork`;
   - при `wifiOnly`: `pauseActiveByPolicy(PauseReason.WIFI_POLICY)` / `resumePolicyPaused(PauseReason.WIFI_POLICY)`.
2. `policy/BatteryMonitor.kt`:
   - `BatteryManager.isCharging`, `BATTERY_PROPERTY_CAPACITY`, `ACTION_BATTERY_CHANGED`;
   - порог из `UserSettings.batteryThreshold`, гистерезис +5%;
   - `chargingOnly && !isCharging` → `BATTERY_POLICY`;
   - `batteryPct < threshold` → `BATTERY_POLICY`;
   - `batteryPct >= threshold + 5` → `resumePolicyPaused(BATTERY_POLICY)`;
   - ручная пауза `USER` не снимается.
3. `service/TorrentForegroundService.kt`:
   - движок из `AppContainer` (singleton);
   - `ServiceCompat.startForeground(..., FOREGROUND_SERVICE_TYPE_DATA_SYNC)`;
   - канал уведомления, обновление скоростей и активных задач из `totalStats`;
   - динамические действия «Пауза / Возобновить» и «Выход»;
   - `ACTION_PAUSE_ALL` → `pauseActiveByPolicy(USER)`, `ACTION_RESUME_ALL` → `resumePolicyPaused(USER)`, `ACTION_STOP` → `stopGracefully`;
   - `WakeLock` только при наличии активных задач;
   - условие остановки сервиса по `SPEC.md` §3.3 (с учётом policy-пауз).
4. `AndroidManifest.xml`: раскомментировать `<service>` с `foregroundServiceType="dataSync"`.
5. Запрос `POST_NOTIFICATIONS` в UI на Android 13+ (минимально).
6. `FAKE_ENGINE` оставить `true`.
7. Сборка: `ANDROID_USER_HOME=/home/vap/harness/android/.android ./gradlew :app:assembleDebug --stacktrace`.
8. Коммит отдельный: `feat: TorrentForegroundService, NetworkMonitor, BatteryMonitor`.

---

## 9. После 2.4 — приёмка реального движка на устройстве

1. Временно переключить `FAKE_ENGINE = false` (или debug-переключатель).
2. Собрать, установить на `13c208c0`.
3. Сценарий: magnet → `METADATA_RECEIVED` → скачивание → пауза → перезапуск приложения → продолжение без пересчёта хэша.
4. Проверить logcat на ошибки `AlertDispatcher` / `saveResumeData` / `torrentFile()`.
5. Если всё ок — зафиксировать `FAKE_ENGINE = false` коммитом и переходить к итерации 3.
6. Если нет — откатить и чинить точечно в отдельной сессии.

---

## 10. Что осталось по итерациям 3–7

- **Итерация 3:** экран «Торренты», фильтры «Все / Загрузки / Завершённые», карточки с ETA/пирами, меню `⋮`, `DeleteTorrentDialog`, вкладка «Добавить» (magnet/.torrent, авточтение буфера).
- **Итерация 4:** экран «Новый торрент» — предпросмотр, выбор папки, переключатели файлов, `Priority.IGNORE`.
- **Итерация 5:** «Детали раздачи» — обзор (`Ratio`, `InfoHash`, `Recheck`), файлы (приоритеты, открытие через `FileProvider`), трекеры и пиры.
- **Итерация 6:** «Настройки» (секции SPEC §6.5), лимиты скорости, DHT/PEX/LPD/uTP/шифрование, автостоп раздачи, ratio, батарея.
- **Итерация 7:** полировка, перехват `magnet:`/`.torrent`, 3–5 одновременных загрузок, release AAB с ABI-сплитами (per-ABI ≤ 15 МБ).
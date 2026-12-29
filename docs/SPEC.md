# SPEC.md — PocketTorrent

## 1. Общие сведения

- **Рабочее название:** PocketTorrent.
- **Платформа:** Android, `minSdk 26` / Android 8.0, `targetSdk 34`.
- **Язык разработки:** Kotlin.
- **Назначение:** лёгкий P2P-загрузчик BitTorrent для скачивания по magnet-ссылкам и `.torrent`-файлам с выбором папки, выбором отдельных файлов, контролем сети «Только Wi-Fi», контролем батареи и минимальной нагрузкой на память.
- **Целевое устройство для приёмки:** Redmi Note 8T, Android 10+ / MIUI, 4 ГБ ОЗУ.
- **Языки интерфейса:** русский и английский.
- **Визуальный референс:** `pockettorrent_board.svg` — доска из четырёх экранов: «Торренты», «Новый торрент», «Детали раздачи», «Настройки».

---

## 2. Функциональные требования

### 2.1. Добавление и запуск загрузок

Источники добавления:

- выбор `.torrent` через системный проводник:
  `ActivityResultContracts.OpenDocument`;
- вставка `magnet:?xt=...` вручную;
- автоматическое чтение magnet-ссылки из буфера обмена при открытии экрана добавления;
- перехват системных ссылок и файлов через `ACTION_VIEW`:
  - `magnet:`;
  - `application/x-bittorrent`.

Поток добавления `.torrent`:

1. Пользователь выбирает `.torrent`.
2. Приложение парсит `TorrentInfo`.
3. Открывается экран предпросмотра: название, общий размер, список файлов, свободное место, сиды/пиры.
4. Пользователь выбирает папку и файлы.
5. Загрузка добавляется в сессию.

Поток добавления magnet:

1. Пользователь вставляет или захватывает magnet.
2. Движок добавляет торрент **на паузе**:
   ```kotlin
   params.flags = params.flags.or_(TorrentFlags.PAUSED)
   ```
3. Ожидается алерт `METADATA_RECEIVED` с таймаутом 30–60 секунд.
4. После получения метаданных сохраняется `.torrent` в:
   ```text
   filesDir/torrents/<infoHash>.torrent
   ```
5. UI получает `PreviewState.Ready`: название, размер, список файлов, сиды/пиры, свободное место.
6. Пользователь выбирает файлы и папку.
7. Применяются приоритеты файлов:
   ```kotlin
   handle.prioritizeFiles(priorities)
   ```
8. Торрент возобновляется.

Состояния добавления:

```text
ADDING_METADATA → PREVIEW → DOWNLOADING
```

При таймауте метаданных:

```text
ADDING_METADATA → ERROR
```

Ошибка должна позволять повторить добавление.

Экран предпросмотра «Новый торрент»:

- название раздачи;
- общий размер;
- количество файлов;
- свободное место на накопителе;
- сиды и пиры;
- выбор папки назначения;
- чекбоксы/переключатели отдельных файлов;
- возможность не скачивать ненужные файлы;
- кнопка «Начать загрузку» disabled, если не выбран ни один файл или не хватает места.

### 2.2. Хранение файлов и scoped storage

На Android 11+ при `targetSdk 34` нельзя рассчитывать на прямую запись в публичную `Download/` через `File`. `Environment.getExternalStoragePublicDirectory()` считается deprecated, а `MANAGE_EXTERNAL_STORAGE` не должен быть основным сценарием.

Правила:

- **Активные загрузки по умолчанию** выполняются в app-specific external directory:
  ```kotlin
  context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
  ```
  или в `filesDir`.
- Это не требует разрешений на хранение, но файлы удаляются при удалении приложения.
- **Экспорт завершённых загрузок** в публичную `Download/PocketTorrent` выполняется через `MediaStore.Downloads` на Android 10+.
- **Пользовательская папка** выбирается через SAF (`OpenDocumentTree`).
- libtorrent работает только с POSIX-путями, поэтому для SAF-папки допускается копирование завершённых файлов из app-specific directory в выбранную папку.
- Для Android 8–9 при прямой записи в публичную папку допускается:
  ```xml
  <uses-permission
      android:name="android.permission.WRITE_EXTERNAL_STORAGE"
      android:maxSdkVersion="28" />
  ```
- `.torrent`-метаданные хранятся в:
  ```text
  filesDir/torrents/
  ```
- resume/fastresume-данные хранятся в:
  ```text
  filesDir/resume/
  ```
- В UI путь `Download/Torrents` является отображаемым путём. Если фактическая запись идёт в app-specific directory или SAF, это должно быть явно пояснено подписью.

### 2.3. Управление очередью загрузок

Главный экран «Торренты»:

- шапка:
  - иконка приложения;
  - заголовок `PocketTorrent`;
  - индикатор сети: `Wi-Fi`, `Моб. сеть`, `Нет сети`;
- строка суммарной статистики:
  - суммарная скорость ↓;
  - суммарная скорость ↑;
  - количество раздач;
- фильтры-чипы:
  - «Все»;
  - «Загрузки»;
  - «Завершённые»;
- список карточек раздач;
- нижняя навигация из трёх вкладок:
  - «Торренты»;
  - «Добавить»;
  - «Настройки».

FAB не используется. Переход к добавлению выполняется через нижнюю вкладку «Добавить» и экран/шит добавления.

Карточка раздачи:

- название в одну строку с ellipsize;
- статус:
  - `Загрузка` — синий;
  - `Раздача` — зелёный;
  - `Пауза` — серый;
  - `Ожидание Wi-Fi` — серый/жёлтый;
  - `Ожидание зарядки` / `Низкий заряд` — серый/жёлтый;
  - `Проверка` — жёлтый;
  - `Ошибка` — красный;
  - `Завершено` — зелёный/серый;
- прогресс-бар;
- `скачано / всего`;
- процент;
- строка скоростей `↓ ... | ↑ ...`;
- ETA;
- число пиров;
- меню `⋮`:
  - «Пауза / Возобновить»;
  - «Пересчитать хэш»;
  - «Удалить…».

Статус «Раздаётся» не используется. Унифицированный статус — **«Раздача»**.

Тап по карточке открывает «Детали раздачи».

Диалог удаления:

- «Удалить только задачу»;
- «Удалить задачу и скачанные файлы».

Пустой экран:

- текст «Нет загрузок»;
- кнопка «Добавить торрент», ведущая на вкладку «Добавить».

### 2.4. Детальная информация о раздаче

Экран «Детали раздачи»:

Верхняя панель:

- назад;
- заголовок «Детали раздачи»;
- меню `⋮`: «Пересчитать хэш», «Открыть папку», «Удалить».

Вкладки:

- «Обзор»;
- «Файлы»;
- «Трекеры» — внутри два блока: «Трекеры» и «Активные пиры».

Вкладка «Обзор»:

- карточки статистики:
  - `Ratio`;
  - `Сиды: подключено (всего)`;
  - `Пиры: подключено (всего)`;
- карточка `InfoHash` с кнопкой копирования;
- путь сохранения;
- общее время загрузки;
- ETA;
- кнопка/ссылка `Recheck` — Force Recheck;
- блок «Прогресс файлов»:
  - общий процент;
  - список файлов с индивидуальным прогрессом;
  - при большом числе файлов — первые N и кнопка «Все файлы»;
- кнопка «Открыть».

Поведение кнопки «Открыть»:

- если раздача завершена и файл один — открыть файл через `FileProvider`;
- если файлов несколько — открыть папку или показать выбор файла;
- если раздача не завершена — кнопка активна только при наличии завершённых файлов; иначе disabled с подсказкой «Файл ещё не скачан».

Вкладка «Файлы»:

- список файлов;
- индивидуальный прогресс;
- изменение приоритета:
  - `Пропустить`;
  - `Обычный`;
  - `Высокий`;
- кнопка «Открыть» для завершённого файла через `FileProvider` или `MediaStore`.

Вкладка «Трекеры»:

- список трекеров и их статус;
- ручное добавление трекера;
- список активных пиров.

### 2.5. Сетевые настройки, папки и экономия трафика

Выбор папок:

- папка загрузки по умолчанию;
- автоматическое перемещение завершённых загрузок в отдельную папку.

Режим «Только Wi-Fi»:

- при переключении на мобильный интернет активные загрузки и раздачи ставятся на паузу с причиной `WIFI_POLICY`;
- при возврате на Wi-Fi возобновляются только задачи, остановленные `WIFI_POLICY`;
- ручная пауза пользователя не отменяется.

Контроль питания:

- автоматическая остановка раздачи после завершения скачивания;
- остановка раздачи по достижении заданного Ratio;
- пауза загрузок при низком заряде батареи ниже порога, по умолчанию 20%;
- опция «Только от зарядного устройства»;
- гистерезис батареи: возобновлять при `threshold + 5%`, чтобы избежать частых переключений.

Параметры BitTorrent:

- ограничение скорости загрузки и отдачи;
- лимит одновременно активных загрузок;
- лимит активных раздач;
- включение/выключение:
  - DHT;
  - PEX;
  - Local Peer Discovery;
  - uTP;
  - шифрование протокола.

### 2.6. Причины паузы

Глобальные `pauseAll()` / `resumeAll()` недостаточны: они ломают ручную паузу пользователя и паузу по политике.

Модель причин паузы:

```kotlin
enum class PauseReason {
    USER,
    WIFI_POLICY,
    BATTERY_POLICY,
    SEEDING_STOP
}
```

API движка:

```kotlin
fun pauseTorrent(hash: String, reason: PauseReason)
fun resumeTorrent(hash: String, expectedReason: PauseReason? = null)
fun pauseActiveByPolicy(reason: PauseReason)
fun resumePolicyPaused(reason: PauseReason)
```

Правило:

> Пауза по политике не отменяет ручную паузу. При возврате Wi-Fi или зарядки возобновляются только задачи, остановленные соответствующей политикой.

---

## 3. Архитектура и работа в фоне

### 3.1. Основной принцип

`TorrentEngine` — **singleton в `AppContainer`**, живёт на application-scope.

`TorrentForegroundService`:

- удерживает процесс от выгрузки;
- показывает уведомление;
- наблюдает `totalStats`;
- обрабатывает действия «Пауза всех» / «Остановить»;
- содержит `NetworkMonitor` и `BatteryMonitor`;
- **не создаёт новый `TorrentEngine`**.

Сервис получает движок так:

```kotlin
private val engine: TorrentEngine
    get() = (application as App).container.torrentEngine
```

Остановка сервиса не должна уничтожать движок, пока есть активные задачи. При полной остановке сервис вызывает:

```kotlin
engine.stopGracefully()
```

### 3.2. Схема взаимодействия слоёв

```text
Compose UI: Торренты / Новый торрент / Детали / Настройки
        │
        ▼
ViewModels
        │ StateFlow
        ▼
TorrentEngine singleton в AppContainer
        │
        ├── SessionManager (libtorrent4j)
        ├── AlertListener
        ├── FastResumeStorage: filesDir/torrents, filesDir/resume
        ├── NetworkMonitor
        └── BatteryMonitor
        │
        ├── StateFlow<List<TorrentStateUi>> → ViewModels
        └── StateFlow<SessionStatsUi> → TorrentForegroundService
                                        │
                                        ▼
                                  Notification

Room + DataStore Preferences
        │
        ├── ViewModels
        └── TorrentEngine
```

Ключевое:

- `SessionManager` живёт внутри `TorrentEngine`.
- `AlertListener` — часть движка.
- `FastResumeStorage` — отдельный компонент.
- `NetworkMonitor` и `BatteryMonitor` вызывают policy-методы движка.
- `TorrentForegroundService` — только lifecycle и notification.

### 3.3. Условие остановки сервиса

Сервис останавливается, когда:

```kotlin
val hasActive = torrents.any {
    it.status in setOf(DOWNLOADING, CHECKING, SEEDING)
}

val hasPolicyPaused = torrents.any {
    it.pauseReason in setOf(WIFI_POLICY, BATTERY_POLICY)
}

val allUserPausedOrDone = torrents.all {
    (it.status == PAUSED && it.pauseReason == USER) ||
        it.status == COMPLETED
}
```

Остановка:

```kotlin
if (!hasActive && !hasPolicyPaused && allUserPausedOrDone) {
    stopForeground(STOP_FOREGROUND_REMOVE)
    stopSelf()
}
```

Если есть `hasPolicyPaused`, сервис остаётся в режиме ожидания с низкоприоритетным уведомлением и возобновляет задачи при восстановлении условий.

### 3.4. ForegroundService на Android 14+

Использовать `ServiceCompat.startForeground` с типом `FOREGROUND_SERVICE_TYPE_DATA_SYNC`:

```kotlin
override fun onCreate() {
    super.onCreate()
    createNotificationChannel()

    ServiceCompat.startForeground(
        this,
        NOTIFICATION_ID,
        buildNotification("Запуск P2P-сессии..."),
        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
    )

    engine.start()
    registerNetworkMonitor()
    observeStatsForNotification()
}
```

В манифесте:

```xml
<service
    android:name=".service.TorrentForegroundService"
    android:exported="false"
    android:foregroundServiceType="dataSync" />
```

Дополнительно:

- запросить `POST_NOTIFICATIONS` в UI на Android 13+;
- проверять текущую сеть сразу при старте сервиса, не ждать только `onCapabilitiesChanged`;
- в уведомлении показывать скорость, прогресс/количество активных задач;
- действие «Пауза/Возобновить» должно быть динамическим;
- добавить действие «Выход».

### 3.5. NetworkMonitor

Нужна начальная проверка сети и обработка `onLost`.

```kotlin
private var isWifiActive: Boolean? = null

private fun registerNetworkMonitor() {
    val cm = getSystemService(ConnectivityManager::class.java)
    val request = NetworkRequest.Builder()
        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        .build()

    cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            updateNetworkPolicy(caps)
        }

        override fun onLost(network: Network) {
            updateNetworkPolicy(cm.getNetworkCapabilities(cm.activeNetwork))
        }
    })

    updateNetworkPolicy(cm.getNetworkCapabilities(cm.activeNetwork))
}

private fun updateNetworkPolicy(caps: NetworkCapabilities?) {
    val onWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
        caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true

    if (isWifiActive == onWifi) return
    isWifiActive = onWifi

    if (!settingsRepository.wifiOnly) return

    if (onWifi) {
        engine.resumePolicyPaused(PauseReason.WIFI_POLICY)
    } else {
        engine.pauseActiveByPolicy(PauseReason.WIFI_POLICY)
    }
}
```

Для режима «Только Wi-Fi» допустимо использовать `TRANSPORT_WIFI | TRANSPORT_ETHERNET`. Если требуется «только безлимитная сеть», использовать `NET_CAPABILITY_NOT_METERED`.

### 3.6. BatteryMonitor

Использовать:

- `BatteryManager.isCharging`;
- `BatteryManager.BATTERY_PROPERTY_CAPACITY`;
- `Intent.ACTION_BATTERY_CHANGED`.

Политика:

```text
chargingOnly && !isCharging
    → pauseActiveByPolicy(BATTERY_POLICY)

batteryPct < threshold
    → pauseActiveByPolicy(BATTERY_POLICY)

batteryPct >= threshold + 5
    → resumePolicyPaused(BATTERY_POLICY)
```

Порог по умолчанию — 20%. Гистерезис 5% обязателен.

---

## 4. Стек технологий

| Компонент | Технология |
|---|---|
| UI | Kotlin, Jetpack Compose, Material 3, Navigation Compose |
| Архитектура | MVVM: ViewModel + StateFlow, ручной DI через `AppContainer` |
| P2P-ядро | `org.libtorrent4j:libtorrent4j` + Android ABI-артефакты |
| ABI | `arm64-v8a`, `armeabi-v7a` |
| БД | Room: список задач, история, пути |
| Настройки | DataStore Preferences: лимиты, флаг «Только Wi-Fi», батарея, ratio |
| Асинхронность | Kotlin Coroutines, Flow |
| Фоновый режим | Foreground Service, `foregroundServiceType="dataSync"` |

---

## 5. Нефункциональные требования

### 5.1. Разрешения

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_DATA_SYNC" />
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
<uses-permission android:name="android.permission.WAKE_LOCK" />

<!-- только если пишем в публичный Download на Android 8–9 -->
<uses-permission
    android:name="android.permission.WRITE_EXTERNAL_STORAGE"
    android:maxSdkVersion="28" />
```

`ACCESS_WIFI_STATE` не обязателен, если используется `NetworkCapabilities`.

### 5.2. Оптимизация памяти

- Дисковый кэш libtorrent: ключа `cache_size` в `2.1.0-39` нет (диск-кэш удалён в
  libtorrent 2.x); `cacheSizeBlocks` сохраняется в настройках, но в `SettingsPack`
  не применяется. Исторически: 1024 блока по 16 КиБ = 16 МиБ, диапазон 16–24 МиБ.
- Не подключать ExoPlayer/FFmpeg.
- Целевой размер: per-ABI APK/AAB delivery ≤ 15 МБ.
- Универсальный APK не является целевым; основной формат поставки — AAB с ABI-сплитами.

### 5.3. WakeLock

`WAKE_LOCK` активен только при наличии активных загрузок/раздач:

```kotlin
private var wakeLock: PowerManager.WakeLock? = null

private fun updateWakeLock(hasActive: Boolean) {
    if (hasActive) {
        if (wakeLock == null) {
            wakeLock = (getSystemService(POWER_SERVICE) as PowerManager)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PocketTorrent:download")
                .apply {
                    setReferenceCounted(false)
                    acquire()
                }
        }
    } else {
        wakeLock?.release()
        wakeLock = null
    }
}
```

Вызывать при изменении количества активных торрентов.

### 5.4. Языки

- русский;
- английский.

---

## 6. UI-спецификация и референсы

### 6.1. Общие правила

Референс: `pockettorrent_board.svg`.

Правила:

- Тёмная тема, Material 3, синий акцент, зелёный для раздачи, жёлтый для проверки/ожидания, красный для ошибок и удаления.
- Скриншоты/доска задают визуальный стиль и компоновку, но текстовые требования ниже приоритетны.
- Поддерживаются тёмная и светлая темы; референс показывает тёмную.
- Основная навигация — нижняя панель из трёх вкладок: «Торренты», «Добавить», «Настройки».
- FAB не используется.
- Минимальная зона нажатия — 48 dp.
- У иконок должны быть `contentDescription`.
- Числа и единицы форматируются по локали:
  - ru: `5,8 ГБ`, `14,8 МБ/с`, `74 %`;
  - en: `5.8 GB`, `14.8 MB/s`, `74%`.
- Десятичный разделитель не должен смешиваться в одном языке.
- Скорости: `X.Y МБ/с` или `X КБ/с`; размеры: `X.Y ГБ` / `X.Y МБ`; проценты — целые.
- Все экраны имеют состояния: `loading`, `empty`, `content`, `error`.

### 6.2. Экран «Торренты»

- Верхняя панель: иконка, `PocketTorrent`, индикатор сети.
- Индикатор сети отражает текущий транспорт; нажатие открывает «Настройки → Сеть и питание».
- Строка суммарной статистики: ↓, ↑, количество раздач.
- Чипы фильтров: «Все», «Загрузки», «Завершённые».
- Карточка:
  - название;
  - статус;
  - меню `⋮`;
  - прогресс-бар;
  - скачано / всего;
  - процент;
  - скорости ↓ / ↑;
  - ETA;
  - пиры.
- Действия `⋮`: «Пауза / Возобновить», «Пересчитать хэш», «Удалить…».
- Диалог удаления: «Удалить только задачу» / «Удалить задачу и скачанные файлы».
- Пустое состояние: «Нет загрузок» + кнопка «Добавить торрент».

### 6.3. Экран «Новый торрент» — предпросмотр

- Верхняя панель: назад, заголовок «Новый торрент», индикатор шага `3/4`.
- Сводная карточка:
  - название;
  - `Размер: ...`;
  - `Файлов: N`;
  - `Свободно на диске: ...`;
  - `Сиды: N · Пиры: M`.
- Карточка папки:
  - `Папка сохранения`;
  - отображаемый путь;
  - поясняющая подпись `app-specific / SAF`;
  - chevron открывает выбор папки.
- Карточка файлов:
  - заголовок `Файлы раздачи` и общий размер;
  - строки файлов: switch, имя, размер;
  - выключенный файл отображается серым и получает `Priority.IGNORE`;
  - при выключении файла пересчитывать выбранный объём;
  - если ничего не выбрано — кнопка запуска disabled.
- Кнопка «Начать загрузку»: применить приоритеты, возобновить торрент, перейти к списку.
- Состояния:
  - «Получение метаданных...»;
  - таймаут 30–60 секунд;
  - ошибка с кнопкой «Повторить».

### 6.4. Экран «Детали раздачи»

- Верхняя панель: назад, «Детали раздачи», меню `⋮`.
- Вкладки: «Обзор», «Файлы», «Трекеры».
- «Обзор»:
  - карточки `Ratio`, `Сиды`, `Пиры`;
  - `InfoHash` с копированием;
  - путь;
  - время загрузки;
  - ETA;
  - `Recheck`;
  - «Прогресс файлов»;
  - кнопка «Открыть».
- «Файлы»: индивидуальный прогресс, приоритеты, открытие завершённого файла.
- «Трекеры»: список трекеров, ручное добавление, активные пиры.

### 6.5. Экран «Настройки»

Экран скроллируемый.

Секция «Сеть и питание»:

- «Только Wi-Fi» — «Блокировать мобильную сеть»;
- «Автоостановка раздачи после скачивания» — «Завершать при 100 %»;
- «Пауза при низком заряде батареи» — порог 20%, гистерезис +5%;
- «Только от зарядного устройства»;
- «Ratio-лимит», 0 — выключен.

Секция «Лимиты скорости»:

- `↓ Загрузка`;
- `↑ Отдача`;
- 0 означает «без лимита».

Секция «BitTorrent»:

- DHT;
- PEX;
- Local Peer Discovery;
- uTP;
- шифрование протокола;
- максимум активных загрузок/раздач.

Секция «Загрузки»:

- папка по умолчанию;
- автоматическое перемещение завершённых;
- максимум одновременно активных загрузок;
- максимум активных раздач.

---

## 7. Контракты данных и настроек

### 7.1. Основные enum и UI-модели

```kotlin
enum class TorrentUiStatus {
    DOWNLOADING,
    SEEDING,
    PAUSED,
    WAITING_WIFI,
    WAITING_BATTERY,
    CHECKING,
    COMPLETED,
    ERROR
}

enum class PauseReason {
    USER,
    WIFI_POLICY,
    BATTERY_POLICY,
    SEEDING_STOP
}

data class TorrentStateUi(
    val infoHash: String,
    val name: String,
    val status: TorrentUiStatus,
    val pauseReason: PauseReason? = null,
    val progress: Float,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val downloadRate: Long,
    val uploadRate: Long,
    val etaSeconds: Long,
    val peers: Int,
    val seeds: Int,
    val ratio: Double
)

data class SessionStatsUi(
    val downloadRate: Long = 0,
    val uploadRate: Long = 0,
    val activeCount: Int = 0,
    val totalCount: Int = 0
)

sealed interface PreviewState {
    data object LoadingMetadata : PreviewState
    data class Ready(
        val infoHash: String,
        val name: String,
        val totalSize: Long,
        val files: List<PreviewFile>,
        val seeds: Int,
        val peers: Int
    ) : PreviewState
    data class Error(val message: String) : PreviewState
}
```

### 7.2. Таблица настроек

| Настройка | DataStore | libtorrent | По умолчанию |
|---|---|---|---|
| Только Wi-Fi | `wifiOnly` | — | `true` |
| Макс. активных загрузок | `maxActiveDownloads` | `active_downloads` | 3 |
| Макс. активных раздач | `maxActiveSeeds` | `active_seeds` | 2 |
| Лимит ↓ | `downloadLimitBytes` | `download_rate_limit` | 0 |
| Лимит ↑ | `uploadLimitBytes` | `upload_rate_limit` | 0 |
| DHT | `dht` | `enable_dht` | true |
| PEX | `pex` | `TorrentFlags.DISABLE_PEX` (per-torrent; ключа `enable_pex` нет) | true |
| LPD | `lpd` | `enable_lsd` | true |
| uTP | `utp` | `enable_outgoing_utp`, `enable_incoming_utp` | true |
| Шифрование | `encryption` | `out_enc_policy`, `in_enc_policy` | enabled |
| Автостоп раздачи | `autoStopSeeding` | — | true |
| Ratio-лимит | `ratioLimit` | — | 0, выкл. |
| Порог батареи | `batteryThreshold` | — | 20% |
| Только от зарядки | `chargingOnly` | — | false |
| Автоперемещение | `autoMoveCompleted` | — | false |
| Кэш | `cacheSizeBlocks` | не применяется: ключа `cache_size` нет в `2.1.0-39` | 1024 блока = 16 МиБ |

### 7.3. Применение настроек к libtorrent

```kotlin
fun applyUserSettings(s: UserSettings) {
    val pack = SettingsPack()

    pack.setInteger(
        settings_pack.int_types.active_downloads.swigValue(),
        s.maxActiveDownloads
    )
    pack.setInteger(
        settings_pack.int_types.active_seeds.swigValue(),
        s.maxActiveSeeds
    )
    pack.setInteger(
        settings_pack.int_types.download_rate_limit.swigValue(),
        s.downloadLimitBytes
    )
    pack.setInteger(
        settings_pack.int_types.upload_rate_limit.swigValue(),
        s.uploadLimitBytes
    )
    pack.setBoolean(
        settings_pack.bool_types.enable_dht.swigValue(),
        s.dht
    )
    pack.setBoolean(
        settings_pack.bool_types.enable_lsd.swigValue(),
        s.lpd
    )
    pack.setBoolean(
        settings_pack.bool_types.enable_outgoing_utp.swigValue(),
        s.utp
    )
    pack.setBoolean(
        settings_pack.bool_types.enable_incoming_utp.swigValue(),
        s.utp
    )

    val enc = if (s.encryption) {
        settings_pack.enc_policy.pe_enabled.swigValue()
    } else {
        settings_pack.enc_policy.pe_disabled.swigValue()
    }

    pack.setInteger(settings_pack.int_types.out_enc_policy.swigValue(), enc)
    pack.setInteger(settings_pack.int_types.in_enc_policy.swigValue(), enc)

    session.applySettings(pack)

    // enable_pex отсутствует: PEX управляется per-torrent флагом.
    session.swig().get_torrents().forEach { swigHandle ->
        val handle = TorrentHandle(swigHandle)
        if (s.pex) handle.unsetFlags(TorrentFlags.DISABLE_PEX)
        else handle.setFlags(TorrentFlags.DISABLE_PEX)
    }
}
```

Фактически в `2.1.0-39` есть `settings_pack.int_types.active_downloads`,
`active_seeds`, `download_rate_limit`, `upload_rate_limit`,
`out_enc_policy`, `in_enc_policy` (все со `swigValue()`), а также
`bool_types.enable_dht`, `enable_lsd`, `enable_outgoing_utp`,
`enable_incoming_utp`. Ключей `enable_pex` и `cache_size` нет: PEX задаётся
флагом `TorrentFlags.DISABLE_PEX` на каждом handle, `cacheSizeBlocks` в
`SettingsPack` не маппится. Подробнее — `LIBS_VERIFY.md` §7.

---

## 8. Ключевые технические решения и исправления

### 8.1. Singleton `TorrentEngine`

`TorrentEngine` создаётся один раз в `AppContainer`. Сервис не создаёт новый движок.

```kotlin
class App : Application() {
    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

class AppContainer(context: Context) {
    val settingsRepository = SettingsRepository(context)
    val torrentRepository = TorrentRepository(context)

    val torrentEngine: TorrentEngine by lazy {
        TorrentEngine(context.applicationContext).also { it.start() }
    }
}
```

### 8.2. Предпросмотр magnet

```kotlin
AlertType.METADATA_RECEIVED -> {
    val alert = alert as MetadataReceivedAlert
    val handle = alert.handle()

    if (handle.isValid) {
        val hash = handle.infoHash().toHex()
        val info = handle.torrentFile() // TorrentInfo, не ByteArray
        val files = info?.files()?.let { fs ->
            (0 until fs.numFiles()).map { i ->
                PreviewFile(index = i, path = fs.filePath(i), size = fs.fileSize(i))
            }
        } ?: emptyList()

        _previewState.value = PreviewState.Ready(
            infoHash = hash,
            name = handle.status().name(),
            totalSize = handle.status().total(),
            files = files,
            seeds = handle.status().numSeeds(),
            peers = handle.status().numPeers()
        )
    }
}
```

После выбора файлов:

```kotlin
fun applyFilePriorities(hash: String, priorities: Array<Priority>) {
    val handle = session.find(Sha1Hash.parseHex(hash)) ?: return
    handle.prioritizeFiles(priorities)
    resumeTorrent(hash)
}
```

### 8.3. Fastresume: debounce и атомарная запись

Не сохранять fastresume на каждый `STATE_CHANGED`.

Сохранять:

- при паузе;
- при завершении;
- при ошибке;
- периодически с debounce 30–60 секунд, если состояние изменилось;
- при остановке сервиса/приложения.

```kotlin
private val resumeDebounce = mutableMapOf<String, Job>()
private val resumeMutex = Mutex()

private fun scheduleResumeSave(handle: TorrentHandle, delayMs: Long = 60_000) {
    val hash = handle.infoHash().toHex()

    resumeDebounce[hash]?.cancel()
    resumeDebounce[hash] = scope.launch {
        delay(delayMs)

        if (handle.isValid) {
            if (handle.status().hasMetadata()) {
                handle.saveResumeData(TorrentHandle.SAVE_INFO_DICT)
            } else {
                handle.saveResumeData()
            }
        }
    }
}

private fun writeResumeAtomic(hash: String, bytes: ByteArray) {
    scope.launch {
        resumeMutex.withLock {
            val tmp = File(resumeDir, "$hash.resume.tmp")
            val dst = File(resumeDir, "$hash.resume")

            tmp.writeBytes(bytes)

            if (!tmp.renameTo(dst)) {
                dst.delete()
                tmp.renameTo(dst)
            }
        }
    }
}
```

`TorrentHandle.SAVE_INFO_DICT` имеет тип `swig.resume_data_flags_t`; версии
`saveResumeData(int)` нет. Bytes для записи берутся из
`AddTorrentParams.writeResumeDataBuf(alert.params())` в обработчике
`SAVE_RESUME_DATA`.

Обрабатывать `SAVE_RESUME_DATA_FAILED`: логировать и не блокировать остановку.

### 8.4. Корректный `stopGracefully`

```kotlin
suspend fun stopGracefully() {
    statsJob?.cancel()

    val pending = mutableSetOf<String>()
    val handles = session.swig().get_torrents().map { TorrentHandle(it) }

    handles.forEach { h ->
        if (h.isValid) {
            pending += h.infoHash().toHex()

            if (h.status().hasMetadata()) {
                h.saveResumeData(TorrentHandle.SAVE_INFO_DICT)
            } else {
                h.saveResumeData()
            }
        }
    }

    withTimeoutOrNull(3000) {
        while (pending.isNotEmpty()) {
            delay(50)
        }
    }

    session.removeListener(alertListener)
    session.stop()
}
```

В `SAVE_RESUME_DATA` удалять hash из `pending`.

### 8.5. Обновление списка торрентов

```kotlin
private fun updateTorrents() {
    val handles = session.swig().get_torrents().map { TorrentHandle(it) }

    _torrents.value = handles.mapNotNull { handle ->
        if (!handle.isValid) return@mapNotNull null

        val st = handle.status()
        val hash = handle.infoHash().toHex()
        val rate = st.downloadRate().toLong()
        val remaining = (st.totalWanted() - st.totalWantedDone()).coerceAtLeast(0)
        val ratio = if (st.totalDownload() > 0) {
            st.totalUpload().toDouble() / st.totalDownload()
        } else {
            0.0
        }

        TorrentStateUi(
            infoHash = hash,
            name = st.name(),
            status = st.toUiStatus(pauseReasons[hash]),
            progress = st.progress(),
            downloadedBytes = st.totalDone(),
            totalBytes = st.total(),
            downloadRate = st.downloadRate(),
            uploadRate = st.uploadRate(),
            peers = st.numPeers(),
            seeds = st.numSeeds(),
            etaSeconds = if (rate > 0) remaining / rate else -1,
            ratio = ratio
        )
    }
}
```

Маппинг статуса из `TorrentStatus` (фактические методы `2.1.0-39`):

```kotlin
fun TorrentStatus.toUiStatus(reason: PauseReason?): TorrentUiStatus = when {
    errorCode().isError() -> TorrentUiStatus.ERROR
    flags().and_(TorrentFlags.PAUSED).non_zero() ->
        when (reason) {
            PauseReason.WIFI_POLICY -> TorrentUiStatus.WAITING_WIFI
            PauseReason.BATTERY_POLICY -> TorrentUiStatus.WAITING_BATTERY
            else -> TorrentUiStatus.PAUSED
        }
    state() == TorrentStatus.State.CHECKING_FILES ||
        state() == TorrentStatus.State.CHECKING_RESUME_DATA -> TorrentUiStatus.CHECKING
    isSeeding() -> TorrentUiStatus.SEEDING
    isFinished() -> TorrentUiStatus.COMPLETED
    else -> TorrentUiStatus.DOWNLOADING
}
```

Методов `hasError()`, `isPaused()`, `isChecking()`, `eta()`, `ratio()` в
`TorrentStatus` нет (см. `LIBS_VERIFY.md` §6). `state()` дополнительно отдаёт
`DOWNLOADING_METADATA`, который отображается в `DOWNLOADING`.

Вызывать в stats-loop раз в 1 секунду.

### 8.6. Автоостановка раздачи и Ratio

В `TORRENT_FINISHED`:

- если `autoStopSeeding == true`, вызвать:
  ```kotlin
  pauseTorrent(hash, PauseReason.SEEDING_STOP)
  ```
- если `ratioLimit > 0`, в stats-loop проверять:
  ```kotlin
  val ratio = if (status.totalDownload() > 0) {
      status.totalUpload().toDouble() / status.totalDownload()
  } else {
      0.0
  }
  if (status.isSeeding && ratio >= ratioLimit) {
      pauseTorrent(hash, PauseReason.SEEDING_STOP)
  }
  ```
- после паузы сохранять fastresume.

---

## 9. Manifest и Gradle

### 9.1. AndroidManifest.xml

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_DATA_SYNC" />
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
<uses-permission android:name="android.permission.WAKE_LOCK" />

<uses-permission
    android:name="android.permission.WRITE_EXTERNAL_STORAGE"
    android:maxSdkVersion="28" />

<service
    android:name=".service.TorrentForegroundService"
    android:exported="false"
    android:foregroundServiceType="dataSync" />

<provider
    android:name="androidx.core.content.FileProvider"
    android:authorities="${applicationId}.fileprovider"
    android:exported="false"
    android:grantUriPermissions="true">
    <meta-data
        android:name="android.support.FILE_PROVIDER_PATHS"
        android:resource="@xml/file_paths" />
</provider>
```

`file_paths.xml`:

```xml
<paths>
    <external-files-path name="downloads" path="Download/" />
    <files-path name="internal" path="." />
</paths>
```

Intent-filter для magnet и `.torrent`:

```xml
<activity
    android:name=".MainActivity"
    android:exported="true">

    <intent-filter>
        <action android:name="android.intent.action.VIEW" />
        <category android:name="android.intent.category.DEFAULT" />
        <category android:name="android.intent.category.BROWSABLE" />
        <data android:scheme="magnet" />
    </intent-filter>

    <intent-filter>
        <action android:name="android.intent.action.VIEW" />
        <category android:name="android.intent.category.DEFAULT" />
        <data android:mimeType="application/x-bittorrent" />
    </intent-filter>
</activity>
```

### 9.2. Gradle

```kotlin
android {
    defaultConfig {
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
}

dependencies {
    val ltVersion = "2.1.0-39" // проверить актуальную версию
    implementation("org.libtorrent4j:libtorrent4j:$ltVersion")
    implementation("org.libtorrent4j:libtorrent4j-android-arm64:$ltVersion")
    implementation("org.libtorrent4j:libtorrent4j-android-arm:$ltVersion")
}
```

`proguard-rules.pro`:

```proguard
-keep class org.libtorrent4j.** { *; }
-keepclassmembers class org.libtorrent4j.** { *; }
-dontwarn org.libtorrent4j.**
```

---

## 10. Пошаговый план реализации по итерациям

### Итерация 0 — Каркас проекта и зависимости

- Gradle-модуль `app`, `compileSdk 34`, `minSdk 26`, `targetSdk 34`.
- Подключение:
  - Compose BOM;
  - Material 3;
  - Navigation Compose;
  - Room + KSP;
  - DataStore Preferences;
  - libtorrent4j + `arm64-v8a`, `armeabi-v7a`.
- `AndroidManifest.xml`:
  - разрешения `INTERNET`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`, `POST_NOTIFICATIONS`, `WAKE_LOCK`;
  - `FileProvider`;
  - intent-filter для `magnet:` и `.torrent`;
  - `foregroundServiceType="dataSync"`.
- **Готово, если:** APK собирается под `arm64-v8a`, запускается на Redmi Note 8T, нативная библиотека libtorrent4j инициализируется без `UnsatisfiedLinkError`.

### Итерация 1 — Слой данных и SettingsRepository

- `TorrentEntity`, `TorrentDao`, `AppDatabase`, `TorrentRepository`.
- `SettingsRepository` на DataStore.
- `AppContainer`.
- **Готово, если:** настройки читаются и пишутся в DataStore, задачи сохраняются и удаляются в Room.

### Итерация 2 — TorrentEngine и TorrentForegroundService

- `TorrentEngine`:
  - `SessionManager`;
  - кэш 16 МиБ;
  - `AlertListener`;
  - `FastResumeStorage`;
  - `PauseReason`;
  - обновление `_torrents` и `_totalStats`.
- `TorrentForegroundService`:
  - singleton-движок из `AppContainer`;
  - `ServiceCompat.startForeground(..., FOREGROUND_SERVICE_TYPE_DATA_SYNC)`;
  - уведомление со скоростями и активными задачами;
  - динамические кнопки «Пауза/Возобновить» и «Выход»;
  - WakeLock по наличию активных задач;
  - начальная проверка сети.
- **Готово, если:** тестовая magnet-ссылка скачивается в app-specific Download при заблокированном экране, после перезапуска приложения загрузка продолжается с того же процента без пересчёта хэша.

### Итерация 3 — Экран «Торренты», нижняя навигация и вкладка «Добавить»

- Нижняя навигация: «Торренты», «Добавить», «Настройки». FAB не используется.
- Главный экран:
  - список торрентов;
  - фильтры-чипы «Все / Загрузки / Завершённые»;
  - карточки с прогрессом, скоростями, ETA и пирами;
  - меню `⋮`: «Пауза / Возобновить», «Пересчитать хэш», «Удалить…»;
  - `DeleteTorrentDialog` с выбором «только задача» / «задача и файлы».
- Вкладка «Добавить»:
  - выбор источника: magnet или `.torrent`;
  - авточтение magnet из буфера;
  - переход на экран «Новый торрент».
- **Готово, если:** можно добавить раздачу, ставить на паузу, возобновлять и удалять с файлами или без; фильтры работают без перезагрузки списка.

### Итерация 4 — Экран «Новый торрент»: предпросмотр, папки, выбор файлов

- Получение метаданных:
  - `METADATA_RECEIVED`;
  - парсинг `.torrent`.
- Таймаут метаданных 30–60 секунд.
- Экран `3/4`:
  - сводная карточка;
  - сиды/пиры;
  - выбор папки;
  - пояснение `app-specific / SAF`;
  - переключатели файлов;
  - `Priority.IGNORE` для выключенных файлов;
  - пересчёт выбранного объёма.
- **Готово, если:** отмеченные файлы скачиваются в выбранную директорию, а снятые переключатели получают `Priority.IGNORE` и не занимают место на диске.

### Итерация 5 — Экран «Детали раздачи»

- Вкладка «Обзор»:
  - `Ratio`, сиды, пиры;
  - `InfoHash` с копированием;
  - путь;
  - время загрузки;
  - ETA;
  - `Recheck`;
  - прогресс файлов;
  - кнопка «Открыть».
- Вкладка «Файлы»:
  - смена приоритетов на лету;
  - открытие готового файла через `FileProvider` или `MediaStore`.
- Вкладка «Трекеры»:
  - список трекеров;
  - добавление трекера;
  - активные пиры.
- **Готово, если:** готовый файл открывается системным приложением, приоритеты меняются без перезапуска загрузки.

### Итерация 6 — SettingsScreen, «Только Wi-Fi» и контроль батареи

- Экран настроек с сохранением в DataStore:
  - «Сеть и питание»;
  - «Лимиты скорости»;
  - «BitTorrent»;
  - «Загрузки».
- Применение лимитов скорости, DHT, PEX, LPD, uTP, шифрования.
- `NetworkMonitor`:
  - начальная проверка сети;
  - policy-пауза `WIFI_POLICY`;
  - возобновление только policy-пауз.
- Автоостановка раздачи после завершения.
- Ratio-лимит.
- `BatteryMonitor`:
  - порог 20%;
  - гистерезис +5%;
  - «только от зарядки».
- **Готово, если:** при отключении Wi-Fi все активные загрузки автоматически переходят в «Ожидание Wi-Fi» и возобновляются при включении Wi-Fi; ручная пауза не снимается.

### Итерация 7 — Полировка и приёмка на Redmi Note 8T

- Проверка перехвата `magnet:`-ссылок из мобильного браузера.
- Проверка потребления ОЗУ при 3–5 одновременных загрузках, отсутствие выгрузки MIUI.
- Проверка `stopGracefully` и восстановления fastresume после перезапуска.
- Проверка уведомления и `dataSync` на Android 13/14.
- Проверка пустых/ошибочных состояний и форматирования чисел.
- Сборка debug и release AAB/APK с ABI-сплитами.
- **Готово, если:** сценарии приёмки пройдены, per-ABI размер ≤ 15 МБ, нет `UnsatisfiedLinkError`, нет потери прогресса после перезапуска.

---

## 11. Проверки API libtorrent4j перед итерацией 2

Перед реализацией движка обязательно сверить в выбранной версии:

- `AlertType.METADATA_RECEIVED` и класс алерта;
- `TorrentHandle.torrentFile()` — наличие и сигнатуру;
- `TorrentStatus` — фактические методы `2.1.0-39`:
  - `errorCode().isError()` (вместо `hasError()`);
  - `state()` (`CHECKING_FILES` / `CHECKING_RESUME_DATA`);
  - `isSeeding()`;
  - `isFinished()`;
  - `totalUpload()` / `totalDownload()` (для `ratio`);
  - `totalWanted()` / `totalWantedDone()` (для `eta`);
  - `numPeers()`, `numSeeds()`, `numComplete()`;
- `settings_pack.bool_types.enable_outgoing_utp`;
- `settings_pack.bool_types.enable_incoming_utp`;
- `settings_pack.int_types.out_enc_policy`;
- `settings_pack.int_types.in_enc_policy`;
- `SessionManager.swig().get_torrents()` — `swig.torrent_handle_vector`;
- `TorrentHandle.SAVE_INFO_DICT`.

---

## 12. Критерии приёмки

1. magnet и `.torrent` добавляются из UI и через `ACTION_VIEW`.
2. Magnet проходит `ADDING_METADATA → PREVIEW → DOWNLOADING`.
3. Снятые файлы получают `Priority.IGNORE`.
4. Активные загрузки идут в app-specific directory; экспорт в `Download/` работает через MediaStore.
5. `TorrentForegroundService` использует `FOREGROUND_SERVICE_TYPE_DATA_SYNC`.
6. Сервис не создаёт новый `TorrentEngine`.
7. Главный экран содержит фильтры «Все / Загрузки / Завершённые».
8. Карточка содержит ETA, пиры и меню `⋮`.
9. Статус раздачи отображается как «Раздача», а не «Раздаётся».
10. Диалог удаления предлагает «только задачу» и «задачу и файлы».
11. При отключении Wi-Fi задачи получают `WIFI_POLICY`; ручная пауза сохраняется.
12. При низком заряде задачи получают `BATTERY_POLICY`; возобновление с гистерезисом +5%.
13. Fastresume сохраняется атомарно и восстанавливается без пересчёта хэша.
14. `stopGracefully()` дожидается `SAVE_RESUME_DATA` с таймаутом.
15. `_torrents` обновляется в stats-loop.
16. Настройки из DataStore применяются к `SettingsPack`.
17. Автостоп раздачи и Ratio-лимит работают.
18. Готовый файл открывается через `FileProvider`/`MediaStore`.
19. Release-сборка с `arm64-v8a` и `armeabi-v7a` проходит R8/ProGuard.
20. UI соответствует `pockettorrent_board.svg` и разделу 6.

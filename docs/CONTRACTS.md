# CONTRACTS.md — PocketTorrent

## 1. Назначение

Документ фиксирует контракты между слоями:

- UI ↔ ViewModel;
- ViewModel ↔ TorrentEngine;
- TorrentEngine ↔ libtorrent4j;
- TorrentEngine ↔ Room / DataStore;
- Service ↔ TorrentEngine;
- NetworkMonitor / BatteryMonitor ↔ TorrentEngine.

Правило: если код и этот файл расходятся — правится либо код, либо контракт, но не допускается двоякое поведение. Текстовые требования `SPEC.md` приоритетны над примерами кода.

---

## 2. Структура пакетов

```text
com.vap.pockettorrent
├── App.kt
├── AppContainer.kt
├── MainActivity.kt
├── data
│   ├── db
│   │   ├── AppDatabase.kt
│   │   ├── TorrentDao.kt
│   │   └── TorrentEntity.kt
│   ├── prefs
│   │   ├── SettingsKeys.kt
│   │   └── SettingsRepository.kt
│   └── TorrentRepository.kt
├── p2p
│   ├── TorrentEngine.kt
│   ├── TorrentEngineApi.kt
│   ├── FakeTorrentEngine.kt
│   ├── FastResumeStorage.kt
│   ├── AlertDispatcher.kt
│   └── model
│       └── Models.kt
├── policy
│   ├── NetworkMonitor.kt
│   └── BatteryMonitor.kt
├── service
│   └── TorrentForegroundService.kt
└── ui
    ├── theme/PocketTheme.kt
    ├── format/Formatters.kt
    ├── nav/AppNavHost.kt
    ├── downloads/
    ├── add/
    ├── detail/
    └── settings/
```

---

## 3. Enums

### 3.1. `TorrentUiStatus`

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
```

Правила отображения:

| Enum | Текст ru | Цвет |
|---|---|---|
| `DOWNLOADING` | `Загрузка` | синий `#7EB6FF` |
| `SEEDING` | `Раздача` | зелёный `#7DD87D` |
| `PAUSED` | `Пауза` | серый `#6B7280` |
| `WAITING_WIFI` | `Ожидание Wi-Fi` | жёлтый `#FBBF24` |
| `WAITING_BATTERY` | `Ожидание зарядки` | жёлтый `#FBBF24` |
| `CHECKING` | `Проверка` | жёлтый `#FBBF24` |
| `COMPLETED` | `Завершено` | зелёный/серый |
| `ERROR` | `Ошибка` | красный `#EF4444` |

Статус `Раздаётся` запрещён. Используется только `Раздача`.

### 3.2. `PauseReason`

```kotlin
enum class PauseReason {
    USER,
    WIFI_POLICY,
    BATTERY_POLICY,
    SEEDING_STOP
}
```

Правила:

- `USER` — ручная пауза. Не снимается политиками.
- `WIFI_POLICY` — снимается только при возврате Wi-Fi/ethernet, если `wifiOnly == true`.
- `BATTERY_POLICY` — снимается при восстановлении заряда/зарядки с гистерезисом +5%.
- `SEEDING_STOP` — автостоп раздачи. Не снимается автоматически.

### 3.3. `FilePriorityUi`

```kotlin
enum class FilePriorityUi {
    SKIP,
    NORMAL,
    HIGH
}
```

Маппинг в libtorrent4j:

| UI | libtorrent4j |
|---|---|
| `SKIP` | `Priority.IGNORE` |
| `NORMAL` | `Priority.DEFAULT` |
| `HIGH` | `Priority.TOP_PRIORITY` |

---

## 4. UI-модели

### 4.1. `TorrentStateUi`

```kotlin
data class TorrentStateUi(
    val infoHash: String,
    val name: String,
    val status: TorrentUiStatus,
    val pauseReason: PauseReason? = null,
    val progress: Float,              // 0f..1f
    val downloadedBytes: Long,
    val totalBytes: Long,
    val downloadRate: Long,           // bytes/sec
    val uploadRate: Long,             // bytes/sec
    val etaSeconds: Long,             // -1 = неизвестно
    val peers: Int,
    val seeds: Int,
    val ratio: Double,
    val savePath: String,
    val addedAt: Long,
    val completedAt: Long? = null
)
```

### 4.2. `SessionStatsUi`

```kotlin
data class SessionStatsUi(
    val downloadRate: Long = 0,
    val uploadRate: Long = 0,
    val activeCount: Int = 0,
    val totalCount: Int = 0
)
```

### 4.3. `PreviewState`

```kotlin
sealed interface PreviewState {
    data object Idle : PreviewState
    data object LoadingMetadata : PreviewState
    data class Ready(
        val infoHash: String,
        val name: String,
        val totalSize: Long,
        val files: List<PreviewFile>,
        val seeds: Int,
        val peers: Int,
        val freeSpaceBytes: Long,
        val savePath: String
    ) : PreviewState
    data class Error(
        val message: String,
        val retryable: Boolean
    ) : PreviewState
}

data class PreviewFile(
    val index: Int,
    val path: String,
    val size: Long,
    val selected: Boolean = true,
    val priority: FilePriorityUi = FilePriorityUi.NORMAL
)
```

### 4.4. `FileStateUi`

```kotlin
data class FileStateUi(
    val index: Int,
    val path: String,
    val size: Long,
    val downloadedBytes: Long,
    val progress: Float,              // 0f..1f
    val priority: FilePriorityUi,
    val openable: Boolean             // true, если файл завершён
)
```

### 4.5. `TrackerUi`

```kotlin
data class TrackerUi(
    val url: String,
    val status: TrackerStatusUi,
    val message: String? = null,
    val peers: Int = 0
)

enum class TrackerStatusUi {
    WORKING,
    UPDATING,
    NOT_WORKING,
    UNKNOWN
}
```

### 4.6. `PeerUi`

```kotlin
data class PeerUi(
    val endpoint: String,             // ip:port
    val client: String,
    val downloadRate: Long,
    val uploadRate: Long,
    val progress: Float,
    val flags: String
)
```

### 4.7. `TorrentDetailUi`

```kotlin
data class TorrentDetailUi(
    val state: TorrentStateUi,
    val infoHash: String,
    val savePath: String,
    val totalTimeMs: Long,
    val ratio: Double,
    val seedsConnected: Int,
    val seedsTotal: Int,
    val peersConnected: Int,
    val peersTotal: Int,
    val files: List<FileStateUi>,
    val trackers: List<TrackerUi>,
    val peersList: List<PeerUi>
)
```

---

## 5. Таблица переходов статусов

| Событие | Из | В | PauseReason |
|---|---|---|---|
| Добавлен magnet | — | `CHECKING` / `DOWNLOADING` | `null` |
| `METADATA_RECEIVED` | `CHECKING` | `PAUSED` (preview) | `USER` |
| Пользователь нажал «Начать загрузку» | `PAUSED` (preview) | `DOWNLOADING` | `null` |
| `isChecking` | любой | `CHECKING` | `null` |
| `isSeeding` | `DOWNLOADING` | `SEEDING` | `null` |
| `isFinished` и `autoStopSeeding` | `SEEDING` | `PAUSED` | `SEEDING_STOP` |
| Ratio достигнут | `SEEDING` | `PAUSED` | `SEEDING_STOP` |
| Ручная пауза | активный | `PAUSED` | `USER` |
| Ручное возобновление | `PAUSED USER` | активный | `null` |
| Потеря Wi-Fi и `wifiOnly` | активный | `WAITING_WIFI` | `WIFI_POLICY` |
| Возврат Wi-Fi | `WAITING_WIFI` | активный | `null` |
| Низкий заряд/не на зарядке | активный | `WAITING_BATTERY` | `BATTERY_POLICY` |
| Заряд восстановлен | `WAITING_BATTERY` | активный | `null` |
| Ошибка торрента | любой | `ERROR` | `null` |
| Завершено и раздача выключена | `SEEDING` | `COMPLETED` | `null` |

Правила:

- `PAUSED USER` не переводится в `WAITING_WIFI` / `WAITING_BATTERY`.
- Политики применяются только к активным статусам.
- `SEEDING_STOP` не снимается политиками.
- После `ERROR` допускается ручной retry.

---

## 6. Настройки

### 6.1. `SettingsKeys`

```kotlin
object SettingsKeys {
    val WIFI_ONLY = booleanPreferencesKey("wifi_only")
    val AUTO_STOP_SEEDING = booleanPreferencesKey("auto_stop_seeding")
    val BATTERY_THRESHOLD = intPreferencesKey("battery_threshold")
    val CHARGING_ONLY = booleanPreferencesKey("charging_only")
    val RATIO_LIMIT = doublePreferencesKey("ratio_limit")
    val MAX_ACTIVE_DOWNLOADS = intPreferencesKey("max_active_downloads")
    val MAX_ACTIVE_SEEDS = intPreferencesKey("max_active_seeds")
    val DOWNLOAD_LIMIT_BYTES = longPreferencesKey("download_limit_bytes")
    val UPLOAD_LIMIT_BYTES = longPreferencesKey("upload_limit_bytes")
    val DHT = booleanPreferencesKey("dht")
    val PEX = booleanPreferencesKey("pex")
    val LPD = booleanPreferencesKey("lpd")
    val UTP = booleanPreferencesKey("utp")
    val ENCRYPTION = booleanPreferencesKey("encryption")
    val AUTO_MOVE_COMPLETED = booleanPreferencesKey("auto_move_completed")
    val DEFAULT_SAVE_PATH = stringPreferencesKey("default_save_path")
    val COMPLETED_MOVE_PATH = stringPreferencesKey("completed_move_path")
    val CACHE_SIZE_BLOCKS = intPreferencesKey("cache_size_blocks")
}
```

### 6.2. `UserSettings`

```kotlin
data class UserSettings(
    val wifiOnly: Boolean = true,
    val autoStopSeeding: Boolean = true,
    val batteryThreshold: Int = 20,
    val chargingOnly: Boolean = false,
    val ratioLimit: Double = 0.0,
    val maxActiveDownloads: Int = 3,
    val maxActiveSeeds: Int = 2,
    val downloadLimitBytes: Long = 0,
    val uploadLimitBytes: Long = 0,
    val dht: Boolean = true,
    val pex: Boolean = true,
    val lpd: Boolean = true,
    val utp: Boolean = true,
    val encryption: Boolean = true,
    val autoMoveCompleted: Boolean = false,
    val defaultSavePath: String = "",
    val completedMovePath: String = "",
    val cacheSizeBlocks: Int = 1024
)
```

Правила:

- `batteryThreshold` в диапазоне 5..50.
- `ratioLimit == 0.0` означает «выключено».
- `downloadLimitBytes == 0` и `uploadLimitBytes == 0` означают «без лимита».
- `cacheSizeBlocks` по умолчанию 1024 = 16 МиБ.

### 6.3. Маппинг в `SettingsPack`

| Поле | Ключ libtorrent |
|---|---|
| `maxActiveDownloads` | `active_downloads` |
| `maxActiveSeeds` | `active_seeds` |
| `downloadLimitBytes` | `download_rate_limit` |
| `uploadLimitBytes` | `upload_rate_limit` |
| `dht` | `enable_dht` |
| `pex` | `TorrentFlags.DISABLE_PEX` (per-torrent; ключа `enable_pex` нет) |
| `lpd` | `enable_lsd` |
| `utp` | `enable_outgoing_utp`, `enable_incoming_utp` |
| `encryption` | `out_enc_policy`, `in_enc_policy` |
| `cacheSizeBlocks` | не применяется (ключа `cache_size` нет в `2.1.0-39`) |

Фактические ключи сверены в `LIBS_VERIFY.md` §7.

---

## 7. `TorrentEngineApi`

```kotlin
interface TorrentEngineApi {
    val torrents: StateFlow<List<TorrentStateUi>>
    val totalStats: StateFlow<SessionStatsUi>
    val preview: StateFlow<PreviewState>

    fun start()
    suspend fun stopGracefully()

    fun addMagnet(
        magnetUri: String,
        saveDir: File,
        paused: Boolean = true
    )

    fun addTorrentFile(
        torrentBytes: ByteArray,
        saveDir: File,
        paused: Boolean = true
    )

    fun confirmPreview(
        infoHash: String,
        selectedFiles: Map<Int, FilePriorityUi>,
        saveDir: File
    )

    fun cancelPreview(infoHash: String)

    fun pauseTorrent(hash: String, reason: PauseReason)
    fun resumeTorrent(hash: String, expectedReason: PauseReason = PauseReason.USER)
    fun pauseActiveByPolicy(reason: PauseReason)
    fun resumePolicyPaused(reason: PauseReason)

    fun removeTorrent(hash: String, deleteFiles: Boolean)

    fun forceRecheck(hash: String)
    fun setFilePriority(hash: String, fileIndex: Int, priority: FilePriorityUi)
    fun addTracker(hash: String, url: String)

    fun observeDetail(hash: String): Flow<TorrentDetailUi>
    fun openFile(hash: String, fileIndex: Int): Uri

    fun applyUserSettings(settings: UserSettings)
}
```

Правила:

- `addMagnet` и `addTorrentFile` с `paused = true` обязательны для сценария предпросмотра.
- `confirmPreview` применяет приоритеты и возобновляет торрент.
- `pauseTorrent` / `resumeTorrent` работают только с указанной причиной.
- `removeTorrent(deleteFiles = true)` удаляет только файлы внутри savePath торрента, не всю папку.
- `openFile` возвращает `content://` URI через `FileProvider` или `MediaStore`.

### 7.1. `FakeTorrentEngine`

Для UI-разработки без libtorrent4j:

- эмулирует 3–4 торрента;
- меняет прогресс раз в секунду;
- поддерживает `PauseReason`;
- поддерживает `PreviewState`;
- поддерживает `NetworkMonitor` / `BatteryMonitor` policy-вызовы;
- не требует нативной библиотеки.

Выбор реализации:

```kotlin
class AppContainer(context: Context) {
    val useFakeEngine: Boolean = BuildConfig.DEBUG && BuildConfig.FAKE_ENGINE

    val torrentEngine: TorrentEngineApi by lazy {
        if (useFakeEngine) FakeTorrentEngine()
        else TorrentEngine(context.applicationContext).also { it.start() }
    }
}
```

### 7.2. Реализация на libtorrent4j `2.1.0-39`

Фактические сигнатуры сверены в `LIBS_VERIFY.md`. `TorrentEngine` находится в
пакете `com.vap.pockettorrent.p2p` и использует:

- `SessionManager.start(SessionParams(SettingsPack))`, `find(Sha1Hash)`,
  `swig().get_torrents()` (`swig.torrent_handle_vector` →
  `TorrentHandle(swigHandle)`), `swig().async_add_torrent(params.swig())`,
  `applySettings(SettingsPack)`;
- паузу через флаг `TorrentFlags.PAUSED`
  (`params.flags.or_(...)`, `status.flags().and_(...).non_zero()`);
- маппинг статуса: `errorCode().isError()`, `state()`
  (`CHECKING_FILES` / `CHECKING_RESUME_DATA`), `isSeeding()`, `isFinished()`;
  `eta` и `ratio` вычисляются из
  `totalWanted/totalWantedDone/downloadRate` и `totalUpload/totalDownload`;
- resume: `saveResumeData(TorrentHandle.SAVE_INFO_DICT)` / `saveResumeData()`;
  запись — `AddTorrentParams.writeResumeDataBuf(params)`;
  восстановление — `swig.libtorrent.read_resume_data_ex(...)` →
  `AddTorrentParams(...)`;
- `.torrent` — `write_torrent_file_buf_ex(params.swig())`;
- файлы — `TorrentInfo(byte[])`, `torrentFile(): TorrentInfo`,
  `files().filePath/fileSize/numFiles`;
  приоритеты — `prioritizeFiles(Priority[])`, `filePriority(int, Priority)`;
- трекеры — `trackers(): List<AnnounceEntry>`,
  `addTracker(AnnounceEntry(url))`; `message`/`fails` недоступны, поэтому
  `TrackerUi.status` = `WORKING` при `isVerified()` и `UNKNOWN` иначе;
- пиры — `peerInfo(): List<PeerInfo>`; порт не отдаётся, `endpoint = ip`;
- PEX — per-torrent `TorrentFlags.DISABLE_PEX` (ключа `enable_pex` нет);
- `cache_size` отсутствует в `2.1.0-39` и в `SettingsPack` не маппится;
- `openFile` возвращает `FileProvider`-URI для файла внутри `savePath`.

Поведение методов `TorrentEngineApi` при этом не меняется.

---

## 8. Service-контракт

```kotlin
object ServiceContract {
    const val CHANNEL_ID = "torrent_download_channel"
    const val NOTIFICATION_ID = 1001

    const val ACTION_PAUSE_ALL = "com.vap.pockettorrent.PAUSE_ALL"
    const val ACTION_RESUME_ALL = "com.vap.pockettorrent.RESUME_ALL"
    const val ACTION_STOP = "com.vap.pockettorrent.STOP"
}
```

Правила:

- Сервис получает движок только из `AppContainer`.
- `startForeground` только через:
  ```kotlin
  ServiceCompat.startForeground(
      this,
      NOTIFICATION_ID,
      notification,
      ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
  )
  ```
- Сервис не создаёт `TorrentEngine`.
- Сервис не вызывает `pauseAll()` / `resumeAll()` без причины.
- Действие «Пауза» использует `PauseReason.USER`.
- Действие «Возобновить» снимает только `USER`.
- Остановка сервиса вызывает `engine.stopGracefully()`.

Константы и правила сервиса не меняются; сервис получает движок только из
`AppContainer` и не создаёт его.

---

## 9. Policy-контракт

### 9.1. `NetworkMonitor`

```kotlin
interface NetworkMonitor {
    val isWifiOrEthernet: StateFlow<Boolean?>
    fun start()
    fun stop()
}
```

Правила:

- Начальная проверка выполняется сразу при `start()`.
- `onLost` вызывает пересчёт по `activeNetwork`.
- При `wifiOnly == false` монитор не вызывает policy-методы.
- При переходе на мобильную сеть:
  ```kotlin
  engine.pauseActiveByPolicy(PauseReason.WIFI_POLICY)
  ```
- При возврате Wi-Fi:
  ```kotlin
  engine.resumePolicyPaused(PauseReason.WIFI_POLICY)
  ```

### 9.2. `BatteryMonitor`

```kotlin
interface BatteryMonitor {
    val batteryPercent: StateFlow<Int?>
    val isCharging: StateFlow<Boolean?>
    fun start()
    fun stop()
}
```

Правила:

- Порог из `UserSettings.batteryThreshold`.
- Гистерезис +5%.
- `chargingOnly && !isCharging` → `pauseActiveByPolicy(BATTERY_POLICY)`.
- `batteryPercent < threshold` → `pauseActiveByPolicy(BATTERY_POLICY)`.
- `batteryPercent >= threshold + 5` → `resumePolicyPaused(BATTERY_POLICY)`.
- Ручная пауза `USER` не снимается.

---

## 10. Room-контракт

### 10.1. `TorrentEntity`

```kotlin
@Entity(tableName = "torrents")
data class TorrentEntity(
    @PrimaryKey val infoHash: String,
    val name: String,
    val savePath: String,
    val totalBytes: Long,
    val addedAt: Long,
    val completedAt: Long? = null,
    val lastStatus: String,
    val pauseReason: String? = null
)
```

### 10.2. `TorrentDao`

```kotlin
@Dao
interface TorrentDao {
    @Query("SELECT * FROM torrents ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<TorrentEntity>>

    @Query("SELECT * FROM torrents WHERE infoHash = :hash")
    suspend fun find(hash: String): TorrentEntity?

    @Upsert
    suspend fun upsert(entity: TorrentEntity)

    @Query("DELETE FROM torrents WHERE infoHash = :hash")
    suspend fun delete(hash: String)

    @Query("DELETE FROM torrents")
    suspend fun clear()
}
```

Правила:

- Room хранит метаданные задач и историю.
- Актуальный прогресс и скорости приходят из `TorrentEngine`, а не из Room.
- После `stopGracefully` и повторного старта Room + fastresume дают согласованное состояние.

---

## 11. Навигация

```kotlin
object Routes {
    const val DOWNLOADS = "downloads"
    const val ADD = "add"
    const val DETAIL = "detail/{infoHash}"
    const val SETTINGS = "settings"

    fun detail(infoHash: String) = "detail/$infoHash"
}
```

Правила:

- Нижняя навигация: `DOWNLOADS`, `ADD`, `SETTINGS`.
- `DETAIL` открывается из карточки и не является вкладкой.
- Deep links:
  - `magnet:?xt=...` → `ADD` с предзаполненным magnet;
  - `content://...` / `file://...` с `application/x-bittorrent` → `ADD` с `.torrent`.

---

## 12. Форматирование

```kotlin
object Formatters {
    fun formatBytes(bytes: Long): String
    fun formatSpeed(bytesPerSec: Long): String
    fun formatPercent(progress: Float): String
    fun formatEta(seconds: Long): String
    fun formatRatio(ratio: Double): String
}
```

Правила:

- Локаль из `Locale.getDefault()`.
- ru:
  - `5,8 ГБ`;
  - `14,8 МБ/с`;
  - `74 %`;
  - `1 мин 40 с`.
- en:
  - `5.8 GB`;
  - `14.8 MB/s`;
  - `74%`;
  - `1m 40s`.
- `etaSeconds < 0` → `—`.
- `ratio` → два знака после разделителя, например `1,84`.

---

## 13. ViewModel-контракты

### 13.1. `DownloadsViewModel`

```kotlin
data class DownloadsUiState(
    val filter: DownloadsFilter = DownloadsFilter.ALL,
    val torrents: List<TorrentStateUi> = emptyList(),
    val stats: SessionStatsUi = SessionStatsUi(),
    val networkLabel: String = "—",
    val isLoading: Boolean = false
)

enum class DownloadsFilter { ALL, DOWNLOADING, COMPLETED }
```

События:

```kotlin
sealed interface DownloadsEvent {
    data class SetFilter(val filter: DownloadsFilter) : DownloadsEvent
    data class Pause(val hash: String) : DownloadsEvent
    data class Resume(val hash: String) : DownloadsEvent
    data class Delete(val hash: String, val deleteFiles: Boolean) : DownloadsEvent
    data class Recheck(val hash: String) : DownloadsEvent
}
```

Правила фильтра:

- `ALL` — все.
- `DOWNLOADING` — `DOWNLOADING`, `CHECKING`, `SEEDING`.
- `COMPLETED` — `COMPLETED`, `PAUSED` с `SEEDING_STOP`.

### 13.2. `AddTorrentViewModel`

```kotlin
data class AddTorrentUiState(
    val source: AddSource = AddSource.Empty,
    val preview: PreviewState = PreviewState.Idle,
    val selectedFiles: Map<Int, Boolean> = emptyMap(),
    val selectedPriorities: Map<Int, FilePriorityUi> = emptyMap(),
    val savePath: String = "",
    val canStart: Boolean = false
)

sealed interface AddSource {
    data object Empty : AddSource
    data class Magnet(val uri: String) : AddSource
    data class TorrentFile(val bytes: ByteArray, val name: String) : AddSource
}
```

Правила:

- `canStart == true`, только если:
  - `preview is PreviewState.Ready`;
  - выбран хотя бы один файл;
  - выбранный объём ≤ свободного места;
  - `savePath` не пуст.

### 13.3. `DetailViewModel`

```kotlin
data class DetailUiState(
    val tab: DetailTab = DetailTab.OVERVIEW,
    val detail: TorrentDetailUi? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

enum class DetailTab { OVERVIEW, FILES, TRACKERS }
```

### 13.4. `SettingsViewModel`

```kotlin
data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val isSaving: Boolean = false
)
```

---

## 14. Ошибки и сообщения

| Код | Ситуация | Сообщение ru |
|---|---|---|
| `METADATA_TIMEOUT` | magnet не получил метаданные за 30–60 с | `Не удалось получить метаданные. Попробуйте ещё раз.` |
| `NO_FILES_SELECTED` | сняты все файлы | `Выберите хотя бы один файл.` |
| `NOT_ENOUGH_SPACE` | выбранный объём > свободного места | `Недостаточно места на диске.` |
| `TORRENT_ERROR` | ошибка libtorrent | `Ошибка загрузки: <detail>` |
| `FILE_NOT_READY` | попытка открыть незавершённый файл | `Файл ещё не скачан.` |
| `STORAGE_PERMISSION` | нет доступа к SAF-папке | `Нет доступа к выбранной папке.` |

Ошибки не должны ронять сервис и не должны менять `PauseReason` без явного действия пользователя.

---

## 15. Потоки и жизненный цикл

- `TorrentEngine` создаётся в `AppContainer` один раз.
- `TorrentEngine` работает на `Dispatchers.IO`.
- UI-модели обновляются через `StateFlow`.
- Stats-loop обновляет `_torrents` и `_totalStats` раз в 1 секунду.
- Fastresume:
  - сохраняется при паузе, завершении, ошибке, остановке;
  - debounce 30–60 секунд для периодического сохранения;
  - запись атомарная через `.tmp` + `renameTo`;
  - сериализация записей через `Mutex` по `infoHash`.
- `stopGracefully`:
  - вызывает `saveResumeData` для всех валидных handle;
  - ждёт `SAVE_RESUME_DATA` с таймаутом 3 секунды;
  - затем `session.stop()`.
- WakeLock:
  - берётся при наличии активных задач;
  - освобождается при отсутствии активных задач;
  - не удерживается при `PAUSED USER`, `WAITING_WIFI`, `WAITING_BATTERY`.

---

## 16. Запреты

- Нельзя создавать новый `TorrentEngine` в `TorrentForegroundService`.
- Нельзя использовать `pauseAll()` / `resumeAll()` без `PauseReason`.
- Нельзя сохранять fastresume на каждый `STATE_CHANGED`.
- Нельзя писать напрямую в публичный `Download/` через `File` на Android 11+.
- Нельзя показывать статус «Раздаётся».
- Нельзя открывать файл по прямому `file://` URI без `FileProvider`.
- Нельзя смешивать десятичные разделители в одном языке.
- Нельзя показывать `Download/Torrents` без пояснения, если фактическая запись идёт в app-specific или SAF.

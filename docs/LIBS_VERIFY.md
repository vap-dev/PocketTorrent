# LIBS_VERIFY.md — PocketTorrent

## 1. Назначение

Перед началом итерации 2 (TorrentEngine + ForegroundService) необходимо сверить фактические сигнатуры libtorrent4j в выбранной версии. Документ — это чек-лист и журнал решений.

Правила:

- Всё, что не сверено, не считается контрактом и не должно попадать в рабочий код движка.
- Каждый пункт фиксируется: `OK` / `DIFF` / `MISSING` + что используем.
- Если пункт `MISSING` — выбирается fallback из раздела «Fallback-стратегии» и фиксируется в журнале.
- После сверки `LIBS_VERIFY.md` дополняется фактическими сигнатурами и ссылками на исходники/декомпиляцию.

---

## 2. Версия и источники

Зафиксировать в проекте:

| Параметр | Значение |
|---|---|
| `libtorrent4j` версия | `2.1.0-39` (зафиксирована в `gradle/libs.versions.toml`) |
| Android артефакты | `libtorrent4j-android-arm64`, `libtorrent4j-android-arm` |
| Коммит/релиз libtorrent-rasterbar | 2.0.x, поставляется внутри `2.1.0-39` |
| Источник проверки | `javap -classpath libtorrent4j-2.1.0-39.jar` (дампы в `ALL_SIGNATURES.txt`) |

Команда для быстрой проверки JAR/AAR:

```bash
./gradlew :app:dependencies --configuration debugRuntimeClasspath | grep libtorrent4j
```

Распаковка AAR и просмотр классов:

```bash
unzip -o libtorrent4j-<ver>.aar -d /tmp/lt4j
javap -classpath /tmp/lt4j/classes.jar org.libtorrent4j.TorrentHandle
javap -classpath /tmp/lt4j/classes.jar org.libtorrent4j.SessionManager
javap -classpath /tmp/lt4j/classes.jar org.libtorrent4j.alerts.AlertType
```

Фактический дамп для этой сверки: `libtorrent4j-2.1.0-39.jar` из Gradle-кэша,
`ALL_SIGNATURES.txt` в корне проекта. В дамп дополнительно включены
`TorrentFlags`, `Priority`, `TorrentStatus$State`, `swig.torrent_flags_t`,
`swig.settings_pack$int_types|$bool_types|$enc_policy`, `swig.session`,
`swig.session_handle`, `swig.libtorrent`, `swig.resume_data_flags_t`,
`swig.remove_flags_t`, `AnnounceEntry`, `AnnounceEndpoint`, `PeerInfo`,
`SessionStats`, `alerts.TorrentAlert`, `alerts.Alert`,
`alerts.SaveResumeDataFailedAlert`, `InfoHash`, `swig.error_code`.

---

## 3. AlertType и классы алертов

Цель: убедиться, что нужные алерты существуют, имеют корректные имена и классы.

| Проверка | Ожидание | Статус | Факт |
|---|---|---|---|
| `AlertType.ADD_TORRENT` | есть | OK | `public static final AlertType ADD_TORRENT` |
| `AlertType.METADATA_RECEIVED` | есть | OK | `public static final AlertType METADATA_RECEIVED` |
| `AlertType.TORRENT_FINISHED` | есть | OK | `public static final AlertType TORRENT_FINISHED` |
| `AlertType.STATE_CHANGED` | есть | OK | `public static final AlertType STATE_CHANGED` |
| `AlertType.SAVE_RESUME_DATA` | есть | OK | `public static final AlertType SAVE_RESUME_DATA` |
| `AlertType.SAVE_RESUME_DATA_FAILED` | есть | OK | `public static final AlertType SAVE_RESUME_DATA_FAILED` |
| `AlertType.TORRENT_ERROR` | есть | OK | `public static final AlertType TORRENT_ERROR` |
| `AddTorrentAlert` | есть | OK | `params(): AddTorrentParams`, `error(): ErrorCode` |
| `MetadataReceivedAlert` | есть | OK | класс есть; данных сверх `TorrentAlert.handle()` нет |
| `TorrentFinishedAlert` | есть | OK | класс есть; данных сверх `TorrentAlert.handle()` нет |
| `StateChangedAlert` | есть | OK | `getState(): TorrentStatus.State`, `getPrevState(): TorrentStatus.State` |
| `SaveResumeDataAlert` | есть | OK | `params(): AddTorrentParams` |
| `TorrentErrorAlert` | есть | OK | `error(): ErrorCode`, `filename(): String` |
| `AlertListener.types(): IntArray` | есть | OK | `int[] types()` |
| `AlertListener.alert(Alert<*>)` | есть | OK | `void alert(Alert<?>)` |
| `AlertType.swig()` | есть | OK | `public int swig()`; также `fromSwig(int)` |

Fallback не требуется: все семь alert-типов и классы присутствуют.
`SaveResumeDataFailedAlert` также есть: `error(): ErrorCode`.

---

## 4. `SessionManager` и `SessionParams`

Цель: понять, как стартовать сессию, добавлять торренты и получать handles.

| Проверка | Ожидание | Статус | Факт |
|---|---|---|---|
| `SessionManager()` | конструктор без аргументов | OK | `public SessionManager()`, также `SessionManager(boolean)` |
| `SessionManager.isRunning` | свойство/метод | OK | `public boolean isRunning()` |
| `SessionManager.start(SessionParams)` | есть | OK | `public void start(SessionParams)`; также `start()` |
| `SessionManager.stop()` | есть | OK | `public void stop()`; также `restart()` |
| `SessionManager.pause()` / `resume()` | есть | OK | `pause()`, `resume()`, `isPaused()` |
| `SessionManager.stats()` | возвращает stats | OK | `SessionStats stats()` |
| `SessionManager.swig()` | доступ к SWIG-объекту | OK | `swig.session swig()` |
| `SessionManager.addListener(AlertListener)` | есть | OK | `void addListener(AlertListener)` |
| `SessionManager.removeListener(AlertListener)` | есть | OK | `void removeListener(AlertListener)` |
| `SessionManager.find(TorrentInfo)` | есть | MISSING | метода нет; есть только `find(Sha1Hash): TorrentHandle` |
| `SessionManager.find(Sha1Hash)` | есть | OK | `public TorrentHandle find(Sha1Hash)` |
| `SessionManager.swig().torrents()` | тип списка | MISSING | `swig.session` (наследник `session_handle`) имеет `get_torrents(): swig.torrent_handle_vector`; `torrents()` нет |
| `SessionManager.swig().async_add_torrent(...)` | принимает `add_torrent_params` | OK | `session_handle.async_add_torrent(swig.add_torrent_params)` |
| `SessionManager.swig().set_settings(...)` | принимает `settings_pack` | MISSING | метода нет; есть `session_handle.apply_settings(swig.settings_pack)` и `get_settings()`; на обёртке — `SessionManager.applySettings(SettingsPack)` |
| `SessionParams(SettingsPack)` | конструктор | OK | `public SessionParams(SettingsPack)` |

Отдельно:

- **Как получить `TorrentHandle` по `infoHash`**: `session.find(Sha1Hash.parseHex(hash))`
  возвращает Java-обёртку `TorrentHandle` (или невалидный handle).
- **Все handles**: `session.swig().get_torrents()` возвращает
  `swig.torrent_handle_vector` (наследник `AbstractList<swig.torrent_handle>`);
  каждый элемент оборачивается `TorrentHandle(swigHandle)`.
- **Тип элементов**: `org.libtorrent4j.swig.torrent_handle`, не Java-обёртка.
- Готовый `find(hash)` есть (см. выше), собственный `MutableMap` не обязателен;
  движок использует `find` и `get_torrents`.

Fallback: `find(TorrentInfo)` → `find(infoHash)`; `swig().torrents()` →
`swig().get_torrents()`; `swig().set_settings(...)` → `apply_settings(...)`.

---

## 5. `TorrentHandle`

Цель: убедиться в наличии методов управления и чтения метаданных.

| Проверка | Ожидание | Статус | Факт |
|---|---|---|---|
| `TorrentHandle.isValid` | свойство | OK | `public boolean isValid()` (в Kotlin — `isValid`) |
| `TorrentHandle.infoHash()` | `Sha1Hash` | OK | `public Sha1Hash infoHash()` |
| `Sha1Hash.toHex()` | есть | OK | `public String toHex()`; также `parseHex(String)` |
| `TorrentHandle.status()` | `TorrentStatus` | OK | `status()`, `status(boolean)`, `status(status_flags_t)` |
| `TorrentHandle.resume()` | есть | OK | `public void resume()` |
| `TorrentHandle.pause()` | есть | OK | `public void pause()` |
| `TorrentHandle.saveResumeData(int flags)` | есть | DIFF | перегрузки `saveResumeData(swig.resume_data_flags_t)` и `saveResumeData()`; `int`-версии нет |
| `TorrentHandle.SAVE_INFO_DICT` | константа | OK | `public static final swig.resume_data_flags_t SAVE_INFO_DICT` |
| `TorrentHandle.filePriorities(Priority[])` | есть | DIFF | сеттера с таким именем нет; есть `prioritizeFiles(Priority[])` и `filePriority(int, Priority)`; геттер `filePriorities(): Priority[]` |
| `TorrentHandle.addTracker(String)` | есть | DIFF | есть `addTracker(AnnounceEntry)`; использовать `AnnounceEntry(url)` |
| `TorrentHandle.forceRecheck()` | есть | OK | `public void forceRecheck()` |
| `TorrentHandle.torrentFile()` | возвращает `ByteArray` | DIFF | возвращает `TorrentInfo`, не `ByteArray` |
| `TorrentHandle.torrentFile()` nullability | может быть null | DIFF | тип `TorrentInfo`; поведение без метаданных не проверено (runtime). В коде вызывается только при `status().hasMetadata()` и в `runCatching` |
| `TorrentHandle.info()` / `TorrentInfo` | доступ к `TorrentInfo` | DIFF | метода `info()` нет; `TorrentInfo` берётся из `torrentFile()` |
| `TorrentHandle.trackers()` | список трекеров | OK | `java.util.List<AnnounceEntry> trackers()` |
| `TorrentHandle.getPeerInfo()` | список пиров | DIFF | метод называется `peerInfo(): java.util.List<PeerInfo>` |

Отдельно:

- **Статус трекера**: `AnnounceEntry` даёт `url()`, `trackerId()`, `tier()`,
  `failLimit()`, `source()`, `isVerified()`, `endpoints()`.
  `AnnounceEndpoint` даёт только `localEndpoint()`, `enabled()`, `infohashV1()`,
  `infohashV2()`. Полей `message`, `fails`, `peers` в API нет →
  `TrackerUi.status`: `isVerified()` → `WORKING`, иначе `UNKNOWN`;
  `message = null`, `peers = 0`.
- **Пиры**: `handle.peerInfo()` → `PeerInfo` с `client()`, `ip()`,
  `downSpeed()`, `upSpeed()`, `progress()`, `flags()`, `connectionType()`.
  Порт в `PeerInfo` не отдаётся → `PeerUi.endpoint` = `ip()`.
- **`saveResumeData` без метаданных**: поведение не проверено на устройстве.
  В коде этот вызов выполняется только при `status().hasMetadata()`
  (флаги `SAVE_INFO_DICT`), иначе — `saveResumeData()` без флагов.

Fallback: `SAVE_INFO_DICT` есть; для `.torrent` использовать
`swig.libtorrent.write_torrent_file_buf_ex(params.swig())` из
`SaveResumeDataAlert.params()` либо исходные bytes `.torrent`-файла.

---

## 6. `TorrentStatus`

Цель: зафиксировать точные имена методов для маппинга в `TorrentUiStatus`.

| Проверка | Ожидание | Статус | Факт |
|---|---|---|---|
| `hasError()` | bool | MISSING | метода нет; `errorCode(): ErrorCode`, проверка `errorCode().isError()` |
| `isPaused` / `isPaused()` | есть | MISSING | метода нет; флаг: `flags().and_(TorrentFlags.PAUSED).non_zero()` (`swig.torrent_flags_t`) |
| `isChecking` / `isChecking()` | есть | MISSING | метода нет; `state() == CHECKING_FILES \|\| state() == CHECKING_RESUME_DATA` |
| `isSeeding` / `isSeeding()` | есть | OK | `public boolean isSeeding()` |
| `isFinished` / `isFinished()` | есть | OK | `public boolean isFinished()` |
| `progress()` | float 0..1 | OK | `public float progress()` |
| `totalDone()` | long | OK | `public long totalDone()` |
| `total()` | long | OK | `public long total()` |
| `downloadRate()` | int/long | OK | `public int downloadRate()` |
| `uploadRate()` | int/long | OK | `public int uploadRate()` |
| `numPeers()` | int | OK | `public int numPeers()` |
| `numSeeds()` | int | OK | `public int numSeeds()` |
| `numComplete()` | int | OK | `public int numComplete()` |
| `eta()` | long, -1 = unknown | MISSING | метода нет; вычисляется: `(totalWanted() - totalWantedDone()) / downloadRate()`, при `downloadRate() <= 0` → `-1` |
| `ratio()` | float/int | MISSING | метода нет; вычисляется: `totalUpload() / totalDownload()`, при `totalDownload() == 0` → `0.0` |
| `name()` | string | OK | `public String name()` |
| `hasMetadata()` | bool | OK | `public boolean hasMetadata()` |

Дополнительно доступно: `state(): TorrentStatus.State` (`CHECKING_FILES`,
`DOWNLOADING_METADATA`, `DOWNLOADING`, `FINISHED`, `SEEDING`,
`CHECKING_RESUME_DATA`, `UNKNOWN`), `totalWanted()`, `totalWantedDone()`,
`addedTime()`, `completedTime()`, `activeDuration()`, `errorCode()`, `flags()`.

Правило маппинга (фактическое, с учётом отсутствующих методов):

```kotlin
fun TorrentStatus.toUiStatus(pauseReason: PauseReason?): TorrentUiStatus = when {
    errorCode().isError() -> TorrentUiStatus.ERROR
    flags().and_(TorrentFlags.PAUSED).non_zero() -> pauseReason?.toUiStatus() ?: TorrentUiStatus.PAUSED
    state() == TorrentStatus.State.CHECKING_FILES ||
        state() == TorrentStatus.State.CHECKING_RESUME_DATA -> TorrentUiStatus.CHECKING
    isSeeding() -> TorrentUiStatus.SEEDING
    isFinished() -> TorrentUiStatus.COMPLETED
    else -> TorrentUiStatus.DOWNLOADING
}
```

`DOWNLOADING_METADATA` попадает в `DOWNLOADING` (нет отдельного статуса).
`numComplete()` есть; «всего сидов» = `numComplete()`, «подключено» = `numSeeds()`.

---

## 7. `settings_pack`

Цель: зафиксировать ключи, которые реально есть в используемой версии.

| Ключ | Ожидание | Статус | Факт |
|---|---|---|---|
| `int_types.active_downloads` | есть | OK | `settings_pack.int_types.active_downloads` |
| `int_types.active_seeds` | есть | OK | `settings_pack.int_types.active_seeds` |
| `int_types.download_rate_limit` | есть | OK | `settings_pack.int_types.download_rate_limit` |
| `int_types.upload_rate_limit` | есть | OK | `settings_pack.int_types.upload_rate_limit` |
| `int_types.cache_size` | есть | MISSING | ключа нет в `settings_pack.int_types` версии 2.1.0-39 |
| `int_types.out_enc_policy` | есть | OK | `settings_pack.int_types.out_enc_policy` |
| `int_types.in_enc_policy` | есть | OK | `settings_pack.int_types.in_enc_policy` |
| `bool_types.enable_dht` | есть | OK | `settings_pack.bool_types.enable_dht` |
| `bool_types.enable_pex` | есть | MISSING | ключа нет в `settings_pack.bool_types` версии 2.1.0-39 |
| `bool_types.enable_lsd` | есть | OK | `settings_pack.bool_types.enable_lsd` |
| `bool_types.enable_outgoing_utp` | есть | OK | `settings_pack.bool_types.enable_outgoing_utp` |
| `bool_types.enable_incoming_utp` | есть | OK | `settings_pack.bool_types.enable_incoming_utp` |
| `enc_policy.enabled` | есть | DIFF | значение называется `settings_pack.enc_policy.pe_enabled` |
| `enc_policy.disabled` | есть | DIFF | значение называется `settings_pack.enc_policy.pe_disabled` (также `pe_forced`) |
| `settings_pack.int_types.*.swigValue()` | есть | OK | `public final int swigValue()` у `int_types` |
| `settings_pack.bool_types.*.swigValue()` | есть | OK | `public final int swigValue()` у `bool_types` |
| `settings_pack.enc_policy.*.swigValue()` | есть | OK | `public final int swigValue()` у `enc_policy` |

Отдельно:

- `SettingsPack` собирается как `SettingsPack()` или `SettingsPack.defaultSettings()`;
  есть `setInteger(int, int)`, `setBoolean(int, boolean)`, `setString(int, String)`,
  `swig()` (наследуется от `SwigObject`).
- Применение: `SessionManager.applySettings(SettingsPack)` или
  `session.swig().apply_settings(pack.swig())`. Применяется к работающей сессии,
  пересоздавать её не нужно (`apply_settings` объединяет изменённые ключи).
- `SessionParams(SettingsPack)` принимает собранный пакет при старте.

Fallback:

- `cache_size` отсутствует → **не применяется**. Поле `cacheSizeBlocks` в
  `UserSettings` сохраняется (UI-контракт), но в `SettingsPack` не маппится.
  Причина: в libtorrent 2.x диск-кэш удалён; ключа нет в `2.1.0-39`.
- `enable_pex` отсутствует → PEX управляется per-torrent флагом
  `TorrentFlags.DISABLE_PEX`: для каждого handle `setFlags(DISABLE_PEX)` при
  `pex = false` и `unsetFlags(DISABLE_PEX)` при `pex = true`. Для новых
  `AddTorrentParams` флаг добавляется/снимается до `async_add_torrent`.
  Значение по умолчанию (флаг не выставлен) = PEX включён.

---

## 8. `AddTorrentParams` и `Priority`

Цель: убедиться в корректном добавлении magnet и применении приоритетов.

| Проверка | Ожидание | Статус | Факт |
|---|---|---|---|
| `AddTorrentParams.parseMagnetUri(String)` | static | OK | `public static AddTorrentParams parseMagnetUri(String)` |
| `AddTorrentParams.savePath(String)` | setter | OK | `setSavePath(String)` / `getSavePath()`; в Kotlin — свойство `savePath` |
| `AddTorrentParams.filePriorities(Priority[])` | setter | OK | `void filePriorities(Priority[])`; геттер `Priority[] filePriorities()` |
| `AddTorrentParams.paused(boolean)` | setter | MISSING | метода нет; пауза задаётся флагом: `flags = flags.or_(TorrentFlags.PAUSED)` |
| `AddTorrentParams.swig()` | есть | OK | `swig.add_torrent_params swig()` (наследуется от `SwigObject`) |
| `AddTorrentParams` из `.torrent` bytes | конструктор/статик | OK | `TorrentInfo(byte[])` + `setTorrentInfo(TorrentInfo)` |
| `Priority.IGNORE` | есть | OK | `Priority.IGNORE` |
| `Priority.DEFAULT` | есть | OK | `Priority.DEFAULT` |
| `Priority.TOP_PRIORITY` | есть | OK | `Priority.TOP_PRIORITY` |
| `Priority.LOW` | есть | OK | `Priority.LOW` |

Дополнительно: `Priority` содержит `IGNORE, LOW, TWO, THREE, DEFAULT, FIVE,
SIX, TOP_PRIORITY`; `AddTorrentParams.setFlags(swig.torrent_flags_t)`,
`getFlags()`, `getTorrentInfo()`, `setTorrentInfo(TorrentInfo)`,
`getInfoHashes()`, `writeResumeDataBuf(AddTorrentParams)`.

Как добавлять `.torrent` из bytes: `TorrentInfo(bytes)` (даёт `infoHash`,
`files`, `totalSize`) → `AddTorrentParams().apply { torrentInfo = ti; savePath = ... }`
→ `session.swig().async_add_torrent(params.swig())`.

Fallback:

- `paused(true)` нет → `params.flags = params.flags.or_(TorrentFlags.PAUSED)`
  (флаг `PAUSED` из `TorrentFlags`, тип `swig.torrent_flags_t`).
- `filePriorities` до метаданных: в `AddTorrentParams` сеттер есть; в
  `confirmPreview` дополнительно применяется `handle.prioritizeFiles(Priority[])`
  до `resume()`.

---

## 9. `Vectors` и `libtorrent` static API

Цель: сохранить и восстановить fastresume.

| Проверка | Ожидание | Статус | Факт |
|---|---|---|---|
| `Vectors.byte_vector2bytes(...)` | есть | OK | `static byte[] byte_vector2bytes(swig.byte_vector)` |
| `Vectors.bytes2byte_vector(...)` | есть | OK | `static swig.byte_vector bytes2byte_vector(byte[])` |
| `libtorrent.write_resume_data_buf(add_torrent_params)` | есть | MISSING | в `swig.libtorrent` есть `write_resume_data_buf_ex(add_torrent_params): byte_vector`; Java-обёртка — `AddTorrentParams.writeResumeDataBuf(AddTorrentParams): byte[]` |
| `libtorrent.read_resume_data(byte_vector, ErrorCode)` | есть | DIFF | `swig.libtorrent.read_resume_data_ex(swig.byte_vector, swig.error_code): swig.add_torrent_params`; результат оборачивается `AddTorrentParams(...)` |
| `ErrorCode` | есть | OK | `public final class ErrorCode` |
| `ErrorCode.failed()` | есть | DIFF | Java-обёртка: `isError()`; у `swig.error_code` есть `failed()` / `to_bool()` |
| `SaveResumeDataAlert.params().swig()` | есть | OK | `params(): AddTorrentParams`, `swig()` от `SwigObject` |

Fallback: для записи resume использовать
`AddTorrentParams.writeResumeDataBuf(params)`; для чтения —
`AddTorrentParams(swig.libtorrent.read_resume_data_ex(Vectors.bytes2byte_vector(bytes), swig.error_code()))`.
Также доступно `swig.libtorrent.write_torrent_file_buf_ex(params.swig())` для
получения bytes `.torrent` из `SaveResumeDataAlert.params()`.

---

## 10. `TorrentInfo` и парсинг `.torrent`

Цель: показать файлы и общий размер до старта.

| Проверка | Ожидание | Статус | Факт |
|---|---|---|---|
| `TorrentInfo(ByteBuffer)` | конструктор | DIFF | есть `TorrentInfo(byte[])`, `TorrentInfo(File)`, `TorrentInfo(MappedByteBuffer)`; обычного `ByteBuffer` нет |
| `TorrentInfo.files()` | список/итератор | OK | `public FileStorage files()` |
| `FileStorage.numFiles()` | есть | OK | `public int numFiles()` |
| `FileStorage.fileAt(int)` | `FileEntry` | MISSING | метода и класса нет; есть `fileName(int)`, `filePath(int)`, `fileSize(int)` |
| `FileEntry.path` | String | MISSING | `FileEntry` в API нет; `filePath(int)` / `fileName(int)` |
| `FileEntry.size` | long | MISSING | `fileSize(int)` |
| `TorrentInfo.totalSize()` | long | OK | `public long totalSize()` |
| `TorrentInfo.infoHash()` | `Sha1Hash` | OK | `public Sha1Hash infoHash()`; также `infoHashes(): InfoHash` |
| `TorrentInfo.name()` | string | OK | `public String name()` |
| `TorrentInfo.numPieces()` | int | OK | `public int numPieces()` |

Дополнительно: `TorrentInfo(byte[])`, `static bdecode(byte[])`,
`FileStorage.filePath(int, String)`, `fileOffset(int)`, `isValid()`,
`isPrivate()`, `pieceLength()`, `numFiles()` на `TorrentInfo`.

Fallback: `files()` отсутствует не требуется (есть); вместо `FileEntry` —
обход индексов `0 until files.numFiles()` с `fileName/filePath/fileSize`.

---

## 11. Безопасность и потоки

Проверено по API:

- `AlertListener.alert(Alert<*>)` вызывается из потока алертов libtorrent
  (внутренний поток `SessionManager`), не из main. В движке callback только
  кладёт алерт в `Channel`, без блокировки.
- `SessionManager`/`TorrentHandle` — Java-обёртки SWIG; методы не помечены как
  потокобезопасные. В движке все вызовы `session`/`handle` сериализуются одним
  `Mutex` на `Dispatchers.IO`.
- `saveResumeData` и `async_add_torrent` вызываются только из корутин на
  `Dispatchers.IO` под тем же `Mutex`.
- `session.swig()` используется под `Mutex`; конкурентных вызовов нет.
- `UnsatisfiedLinkError`: в APK входят `arm64-v8a/libtorrent4j.so` и
  `armeabi-v7a/libtorrent4j.so` (ABI-фильтр в `app/build.gradle.kts`).
  Проверка на Redmi Note 8T — в приёмке итерации 2.

Правило проекта: все вызовы libtorrent — только из `Dispatchers.IO` и через
`Mutex` при изменениях `session` / `handle`.

---

## 12. Fallback-стратегии (сводка)

| Проблема | Факт / fallback |
|---|---|
| Нет `METADATA_RECEIVED` | есть, fallback не нужен |
| Нет `SAVE_RESUME_DATA_FAILED` | есть, используется; таймаут в `stopGracefully` — дополнительная защита |
| Нет `torrentFile()` (ByteArray) | возвращает `TorrentInfo`; bytes `.torrent` берём из `write_torrent_file_buf_ex(params.swig())` или из исходного `.torrent` |
| Нет `find(hash)` | `find(Sha1Hash)` есть |
| Нет `enable_incoming_utp` / `enable_outgoing_utp` | оба ключа есть |
| Нет `paused(true)` в `AddTorrentParams` | `flags.or_(TorrentFlags.PAUSED)` |
| Нет `filePriorities` до метаданных | применять в `confirmPreview` через `handle.prioritizeFiles(Priority[])` |
| Нет `write_resume_data_buf` | `AddTorrentParams.writeResumeDataBuf(params)` |
| Нет `numComplete()` | есть |
| Нет `cache_size` | не применяется (libtorrent 2.x); поле настройки остаётся в UI |
| Нет `enable_pex` | per-torrent `TorrentFlags.DISABLE_PEX` (`setFlags`/`unsetFlags`) |
| Нет `eta()` / `ratio()` | вычисляются из `totalWanted/totalWantedDone/downloadRate` и `totalUpload/totalDownload` |
| Нет `hasError()` / `isPaused` / `isChecking` | `errorCode().isError()`, `flags().and_(PAUSED).non_zero()`, `state()` |
| Нет `find(TorrentInfo)` | `find(infoHash)` |
| Нет `swig().torrents()` | `swig().get_torrents()` + `TorrentHandle(swigHandle)` |
| Нет `swig().set_settings(...)` | `apply_settings(pack.swig())` / `SessionManager.applySettings(SettingsPack)` |
| Нет `TorrentHandle.info()` | `torrentFile(): TorrentInfo` (под `hasMetadata()`) |
| Нет `getPeerInfo()` | `peerInfo()` |
| Нет `addTracker(String)` | `addTracker(AnnounceEntry(url))` |
| Нет `filePriorities(Priority[])` в handle | `prioritizeFiles(Priority[])` |
| Нет `saveResumeData(int)` | `saveResumeData(resume_data_flags_t)` / `saveResumeData()` |
| Нет порта в `PeerInfo` | `PeerUi.endpoint = ip()` |
| Нет `message`/`fails` у трекера | `TrackerUi.status` по `isVerified()`; `message = null`, `peers = 0` |

Любой fallback отражён в `CONTRACTS.md` и/или `SPEC.md`.

---

## 13. Чек-лист перед итерацией 2

- [x] Зафиксирована версия libtorrent4j в `libs.versions.toml` (`2.1.0-39`).
- [x] Проанализированы классы через `javap` (`ALL_SIGNATURES.txt`).
- [x] Заполнены все таблицы выше статусами `OK` / `DIFF` / `MISSING`.
- [x] Все `MISSING` закрыты fallback-стратегиями.
- [x] Фактические сигнатуры перенесены в `CONTRACTS.md` и `SPEC.md`.
- [ ] Собран минимальный `TorrentEngine`-прототип: старт сессии, добавление
      magnet, `METADATA_RECEIVED`, `saveResumeData`, `stopGracefully` без
      `UnsatisfiedLinkError` и без падений на Android 13/14.
- [ ] Проверено на Redmi Note 8T: 1 magnet-ссылка, пауза, возобновление,
      перезапуск приложения, продолжение без пересчёта хэша.

---

## 14. Журнал решений

Заполняется по мере сверки.

| Дата | Пункт | Статус | Решение |
|---|---|---|---|
| 2026-12-29 | §3 AlertType | OK | Используем `AlertType.swig()` в `AlertDispatcher.types()`; все 7 типов и классы есть |
| 2026-12-29 | §4 `swig().torrents()` | MISSING | Используем `get_torrents(): swig.torrent_handle_vector` + `TorrentHandle(swigHandle)` |
| 2026-12-29 | §4 `swig().set_settings()` | MISSING | Используем `SessionManager.applySettings(SettingsPack)` / `apply_settings(pack.swig())` |
| 2026-12-29 | §5 `saveResumeData(int)` | DIFF | Используем `saveResumeData(SAVE_INFO_DICT)` и `saveResumeData()` |
| 2026-12-29 | §5 `filePriorities` | DIFF | Используем `prioritizeFiles(Priority[])` / `filePriority(int, Priority)` |
| 2026-12-29 | §5 `addTracker(String)` | DIFF | Используем `AnnounceEntry(url)` |
| 2026-12-29 | §5 `torrentFile()` | DIFF | Возвращает `TorrentInfo`; bytes `.torrent` — через `write_torrent_file_buf_ex` |
| 2026-12-29 | §5 `getPeerInfo()` | DIFF | Используем `peerInfo()`; порт недоступен |
| 2026-12-29 | §5 трекеры | MISSING message/fails | `TrackerUi`: `isVerified()` → `WORKING`/`UNKNOWN`, `message=null`, `peers=0` |
| 2026-12-29 | §6 `hasError()` | MISSING | `errorCode().isError()` |
| 2026-12-29 | §6 `isPaused` | MISSING | `flags().and_(TorrentFlags.PAUSED).non_zero()` |
| 2026-12-29 | §6 `isChecking` | MISSING | `state() == CHECKING_FILES \|\| CHECKING_RESUME_DATA` |
| 2026-12-29 | §6 `eta()` / `ratio()` | MISSING | Вычисляются в движке; см. §6 |
| 2026-12-29 | §7 `cache_size` | MISSING | Не применяем; поле `cacheSizeBlocks` остаётся в настройках, в `SettingsPack` не маппится |
| 2026-12-29 | §7 `enable_pex` | MISSING | Per-torrent `TorrentFlags.DISABLE_PEX` |
| 2026-12-29 | §7 `enc_policy.enabled/disabled` | DIFF | Используем `pe_enabled` / `pe_disabled` |
| 2026-12-29 | §8 `paused(boolean)` | MISSING | `flags = flags.or_(TorrentFlags.PAUSED)` |
| 2026-12-29 | §9 `write_resume_data_buf` | MISSING | `AddTorrentParams.writeResumeDataBuf(params)` |
| 2026-12-29 | §9 `read_resume_data(byte_vector, ErrorCode)` | DIFF | `read_resume_data_ex(byte_vector, swig.error_code)` + `AddTorrentParams(...)` |
| 2026-12-29 | §9 `ErrorCode.failed()` | DIFF | `ErrorCode.isError()` |
| 2026-12-29 | §10 `FileEntry` | MISSING | `FileStorage.fileName/filePath/fileSize(int)` |
| 2026-12-29 | §10 `TorrentInfo(ByteBuffer)` | DIFF | `TorrentInfo(byte[])` |
| 2026-12-29 | Сборка | OK | `:app:assembleDebug` зелёный после реализации `TorrentEngine`, `AlertDispatcher`, `FastResumeStorage`; runtime-проверка и приёмка на устройстве — в 2.5 |

---

## 15. Следующий шаг

Итерация 2.4 — `TorrentForegroundService`, `NetworkMonitor`, `BatteryMonitor`,
манифест; затем приёмка 2.5 на Redmi Note 8T (magnet → скачивание → пауза →
перезапуск → продолжение без пересчёта хэша).

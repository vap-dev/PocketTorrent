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
| `libtorrent4j` версия | `2.1.0-39` (проверить актуальную на Maven Central) |
| Android артефакты | `libtorrent4j-android-arm64`, `libtorrent4j-android-arm` |
| Коммит/релиз libtorrent-rasterbar | по версии в артефакте |
| Источник проверки | `javap` / Android Studio decompile / исходники на GitHub `aldenml/libtorrent4j` |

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

---

## 3. AlertType и классы алертов

Цель: убедиться, что нужные алерты существуют, имеют корректные имена и классы.

| Проверка | Ожидание | Статус | Факт |
|---|---|---|---|
| `AlertType.ADD_TORRENT` | есть | ⬜ | |
| `AlertType.METADATA_RECEIVED` | есть | ⬜ | |
| `AlertType.TORRENT_FINISHED` | есть | ⬜ | |
| `AlertType.STATE_CHANGED` | есть | ⬜ | |
| `AlertType.SAVE_RESUME_DATA` | есть | ⬜ | |
| `AlertType.SAVE_RESUME_DATA_FAILED` | есть | ⬜ | |
| `AlertType.TORRENT_ERROR` | есть | ⬜ | |
| `AddTorrentAlert` | есть | ⬜ | |
| `MetadataReceivedAlert` | есть | ⬜ | |
| `TorrentFinishedAlert` | есть | ⬜ | |
| `StateChangedAlert` | есть | ⬜ | |
| `SaveResumeDataAlert` | есть | ⬜ | |
| `TorrentErrorAlert` | есть | ⬜ | |
| `AlertListener.types(): IntArray` | есть | ⬜ | |
| `AlertListener.alert(Alert<*>)` | есть | ⬜ | |
| `AlertType.swig()` | есть | ⬜ | |

Если `SAVE_RESUME_DATA_FAILED` отсутствует — fallback: ориентироваться только на `SAVE_RESUME_DATA` + таймаут в `stopGracefully`.

Если `METADATA_RECEIVED` отсутствует — fallback: polling `handle.status().hasMetadata()` раз в 500 мс до таймаута.

---

## 4. `SessionManager` и `SessionParams`

Цель: понять, как стартовать сессию, добавлять торренты и получать handles.

| Проверка | Ожидание | Статус | Факт |
|---|---|---|---|
| `SessionManager()` | конструктор без аргументов | ⬜ | |
| `SessionManager.isRunning` | свойство/метод | ⬜ | |
| `SessionManager.start(SessionParams)` | есть | ⬜ | |
| `SessionManager.stop()` | есть | ⬜ | |
| `SessionManager.pause()` / `resume()` | есть | ⬜ | |
| `SessionManager.stats()` | возвращает stats | ⬜ | |
| `SessionManager.swig()` | доступ к SWIG-объекту | ⬜ | |
| `SessionManager.addListener(AlertListener)` | есть | ⬜ | |
| `SessionManager.removeListener(AlertListener)` | есть | ⬜ | |
| `SessionManager.find(TorrentInfo)` | есть | ⬜ | |
| `SessionManager.find(Sha1Hash)` | есть | ⬜ | |
| `SessionManager.swig().torrents()` | тип списка | ⬜ | |
| `SessionManager.swig().async_add_torrent(...)` | принимает `add_torrent_params` | ⬜ | |
| `SessionManager.swig().set_settings(...)` | принимает `settings_pack` | ⬜ | |
| `SessionParams(SettingsPack)` | конструктор | ⬜ | |

Отдельно зафиксировать:

- как получить `TorrentHandle` по `infoHash` из UI/движка;
- тип элементов `session.swig().torrents()` — `torrent_handle` SWIG или Java-обёртка;
- есть ли готовый `session.find(hash)` или нужно конвертировать через `TorrentHandle(swigHandle)`.

Fallback: если `find` нет, держать в `TorrentEngine` собственный `MutableMap<String, TorrentHandle>` и обновлять его по `ADD_TORRENT`.

---

## 5. `TorrentHandle`

Цель: убедиться в наличии методов управления и чтения метаданных.

| Проверка | Ожидание | Статус | Факт |
|---|---|---|---|
| `TorrentHandle.isValid` | свойство | ⬜ | |
| `TorrentHandle.infoHash()` | `Sha1Hash` | ⬜ | |
| `Sha1Hash.toHex()` | есть | ⬜ | |
| `TorrentHandle.status()` | `TorrentStatus` | ⬜ | |
| `TorrentHandle.resume()` | есть | ⬜ | |
| `TorrentHandle.pause()` | есть | ⬜ | |
| `TorrentHandle.saveResumeData(int flags)` | есть | ⬜ | |
| `TorrentHandle.SAVE_INFO_DICT` | константа | ⬜ | |
| `TorrentHandle.filePriorities(Priority[])` | есть | ⬜ | |
| `TorrentHandle.addTracker(String)` | есть | ⬜ | |
| `TorrentHandle.forceRecheck()` | есть | ⬜ | |
| `TorrentHandle.torrentFile()` | возвращает `ByteArray` | ⬜ | |
| `TorrentHandle.torrentFile()` nullability | может быть null | ⬜ | |
| `TorrentHandle.info()` / `TorrentInfo` | доступ к `TorrentInfo` | ⬜ | |
| `TorrentHandle.trackers()` | список трекеров | ⬜ | |
| `TorrentHandle.getPeerInfo()` | список пиров | ⬜ | |

Отдельно проверить:

- метод(ы) чтения статуса трекера: `announce_entry`, `verify_ok`, `message`, `fails`;
- как получить peer list: `getPeerInfo()` или иной API;
- поведение `saveResumeData` при отсутствии метаданных — возвращает ли ошибку или молча игнорирует.

Fallback:

- если `torrentFile()` отсутствует или возвращает `null` до `METADATA_RECEIVED` — хранить `.torrent` только после `METADATA_RECEIVED`, а для `.torrent`-файла парсить исходные bytes.
- если `TorrentHandle.SAVE_INFO_DICT` отсутствует — использовать `0` и сохранять только resume, а `.torrent` хранить отдельно через `torrentFile()`.

---

## 6. `TorrentStatus`

Цель: зафиксировать точные имена методов для маппинга в `TorrentUiStatus`.

| Проверка | Ожидание | Статус | Факт |
|---|---|---|---|
| `hasError()` | bool | ⬜ | |
| `isPaused` / `isPaused()` | есть | ⬜ | |
| `isChecking` / `isChecking()` | есть | ⬜ | |
| `isSeeding` / `isSeeding()` | есть | ⬜ | |
| `isFinished` / `isFinished()` | есть | ⬜ | |
| `progress()` | float 0..1 | ⬜ | |
| `totalDone()` | long | ⬜ | |
| `total()` | long | ⬜ | |
| `downloadRate()` | int/long | ⬜ | |
| `uploadRate()` | int/long | ⬜ | |
| `numPeers()` | int | ⬜ | |
| `numSeeds()` | int | ⬜ | |
| `numComplete()` | int | ⬜ | |
| `eta()` | long, -1 = unknown | ⬜ | |
| `ratio()` | float/int | ⬜ | |
| `name()` | string | ⬜ | |
| `hasMetadata()` | bool | ⬜ | |

Правило маппинга из SPEC:

```kotlin
fun TorrentStatus.toUiStatus(): TorrentUiStatus = when {
    hasError() -> TorrentUiStatus.ERROR
    isPaused -> TorrentUiStatus.PAUSED
    isChecking -> TorrentUiStatus.CHECKING
    isSeeding -> TorrentUiStatus.SEEDING
    isFinished -> TorrentUiStatus.COMPLETED
    else -> TorrentUiStatus.DOWNLOADING
}
```

Если имена отличаются (`isPaused` vs `isPaused()`), зафиксировать фактические.

Если `numComplete()` отсутствует — использовать `numSeeds()` как «сиды подключённые», а «всего» получать из tracker/status иначе, либо показывать только подключённые.

---

## 7. `settings_pack`

Цель: зафиксировать ключи, которые реально есть в используемой версии.

| Ключ | Ожидание | Статус | Факт |
|---|---|---|---|
| `int_types.active_downloads` | есть | ⬜ | |
| `int_types.active_seeds` | есть | ⬜ | |
| `int_types.download_rate_limit` | есть | ⬜ | |
| `int_types.upload_rate_limit` | есть | ⬜ | |
| `int_types.cache_size` | есть | ⬜ | |
| `int_types.out_enc_policy` | есть | ⬜ | |
| `int_types.in_enc_policy` | есть | ⬜ | |
| `bool_types.enable_dht` | есть | ⬜ | |
| `bool_types.enable_pex` | есть | ⬜ | |
| `bool_types.enable_lsd` | есть | ⬜ | |
| `bool_types.enable_outgoing_utp` | есть | ⬜ | |
| `bool_types.enable_incoming_utp` | есть | ⬜ | |
| `enc_policy.enabled` | есть | ⬜ | |
| `enc_policy.disabled` | есть | ⬜ | |
| `settings_pack.int_types.*.swigValue()` | есть | ⬜ | |
| `settings_pack.bool_types.*.swigValue()` | есть | ⬜ | |
| `settings_pack.enc_policy.*.swigValue()` | есть | ⬜ | |

Отдельно проверить:

- как формируется `SettingsPack` из `settings_pack`;
- есть ли `SettingsPack.setInteger(...)`, `setBoolean(...)`;
- нужен ли `SettingsPack` собирать каждый раз или можно дозаписывать поверх текущей сессии.

Fallback:

- если `enable_outgoing_utp` / `enable_incoming_utp` отсутствуют — использовать общий ключ `enable_utp`, если он есть; иначе зафиксировать, что uTP управляется версией libtorrent и скрыть/задизейблить переключатель в UI с пояснением.
- если `cache_size` в блоках — 1024 = 16 МиБ; если в байтах — пересчитать.

---

## 8. `AddTorrentParams` и `Priority`

Цель: убедиться в корректном добавлении magnet и применении приоритетов.

| Проверка | Ожидание | Статус | Факт |
|---|---|---|---|
| `AddTorrentParams.parseMagnetUri(String)` | static | ⬜ | |
| `AddTorrentParams.savePath(String)` | setter | ⬜ | |
| `AddTorrentParams.filePriorities(Priority[])` | setter | ⬜ | |
| `AddTorrentParams.paused(boolean)` | setter | ⬜ | |
| `AddTorrentParams.swig()` | есть | ⬜ | |
| `AddTorrentParams` из `.torrent` bytes | конструктор/статик | ⬜ | |
| `Priority.IGNORE` | есть | ⬜ | |
| `Priority.DEFAULT` | есть | ⬜ | |
| `Priority.TOP_PRIORITY` | есть | ⬜ | |
| `Priority.LOW` | есть | ⬜ | |

Отдельно проверить, как добавлять `.torrent` из bytes:

- через `TorrentInfo(ByteBuffer)` + `AddTorrentParams` или `async_add_torrent(TorrentInfo, File)`.

Fallback:

- если `AddTorrentParams` не умеет `paused(true)` — добавлять без паузы и сразу вызывать `handle.pause()`, затем дожидаться метаданных.
- если `filePriorities` нельзя задать до метаданных — применять сразу в `METADATA_RECEIVED` до `resume()`.

---

## 9. `Vectors` и `libtorrent` static API

Цель: сохранить и восстановить fastresume.

| Проверка | Ожидание | Статус | Факт |
|---|---|---|---|
| `Vectors.byte_vector2bytes(...)` | есть | ⬜ | |
| `Vectors.bytes2byte_vector(...)` | есть | ⬜ | |
| `libtorrent.write_resume_data_buf(add_torrent_params)` | есть | ⬜ | |
| `libtorrent.read_resume_data(byte_vector, ErrorCode)` | есть | ⬜ | |
| `ErrorCode` | есть | ⬜ | |
| `ErrorCode.failed()` | есть | ⬜ | |
| `SaveResumeDataAlert.params().swig()` | есть | ⬜ | |

Fallback:

- если `write_resume_data_buf` отсутствует — использовать `handle.saveResumeData(...)` + `SaveResumeDataAlert.resume_data_buf()` (если есть);
- если и этого нет — использовать `bencode` самого алерта (`resume_data()`).

---

## 10. `TorrentInfo` и парсинг `.torrent`

Цель: показать файлы и общий размер до старта.

| Проверка | Ожидание | Статус | Факт |
|---|---|---|---|
| `TorrentInfo(ByteBuffer)` | конструктор | ⬜ | |
| `TorrentInfo.files()` | список/итератор | ⬜ | |
| `FileStorage.numFiles()` | есть | ⬜ | |
| `FileStorage.fileAt(int)` | `FileEntry` | ⬜ | |
| `FileEntry.path` | String | ⬜ | |
| `FileEntry.size` | long | ⬜ | |
| `TorrentInfo.totalSize()` | long | ⬜ | |
| `TorrentInfo.infoHash()` | `Sha1Hash` | ⬜ | |
| `TorrentInfo.name()` | string | ⬜ | |
| `TorrentInfo.numPieces()` | int | ⬜ | |

Fallback:

- если `TorrentInfo.files()` отсутствует — использовать `TorrentInfo.fileStorage()` и обходить индексы;
- если `FileEntry.size` — метод, а не поле, зафиксировать.

---

## 11. Безопасность и потоки

Проверить и зафиксировать:

- можно ли вызывать `saveResumeData` из корутины `Dispatchers.IO`;
- должен ли `async_add_torrent` вызываться из одного потока;
- нужно ли защищать `session.swig()` от конкурентных вызовов;
- как ведёт себя `AlertListener.alert(...)` — в каком потоке приходит;
- есть ли риск `UnsatisfiedLinkError` при вызове `SessionManager()` вне основного процесса.

Правило проекта: все вызовы libtorrent — только из `Dispatchers.IO` и через `Mutex` при изменениях `session` / `handle`.

---

## 12. Fallback-стратегии (сводка)

| Проблема | Fallback |
|---|---|
| Нет `METADATA_RECEIVED` | polling `hasMetadata()` раз в 500 мс до таймаута |
| Нет `SAVE_RESUME_DATA_FAILED` | ждать `SAVE_RESUME_DATA` + таймаут в `stopGracefully` |
| Нет `torrentFile()` | сохранять `.torrent` только после метаданных; для `.torrent`-файла хранить исходные bytes |
| Нет `find(hash)` | свой `MutableMap<String, TorrentHandle>` |
| Нет `enable_incoming_utp` / `enable_outgoing_utp` | использовать `enable_utp` или скрыть переключатель |
| Нет `paused(true)` в `AddTorrentParams` | добавить без паузы и сразу `pause()` |
| Нет `filePriorities` до метаданных | применять в `METADATA_RECEIVED` перед `resume()` |
| Нет `write_resume_data_buf` | использовать `resume_data_buf()` из `SaveResumeDataAlert` |
| Нет `numComplete()` | показывать только подключённые сиды или считать «всего» иначе |

Любой fallback должен быть отражён либо в `CONTRACTS.md`, либо в `SPEC.md`.

---

## 13. Чек-лист перед итерацией 2

- [ ] Зафиксирована версия libtorrent4j в `libs.versions.toml`.
- [ ] Проанализированы классы через `javap` / Android Studio.
- [ ] Заполнены все таблицы выше статусами `OK` / `DIFF` / `MISSING`.
- [ ] Все `MISSING` закрыты fallback-стратегиями.
- [ ] Фактические сигнатуры перенесены в `CONTRACTS.md` и `SPEC.md`, если отличаются от примеров.
- [ ] Собран минимальный `TorrentEngine`-прототип: старт сессии, добавление magnet, `METADATA_RECEIVED`, `saveResumeData`, `stopGracefully` без `UnsatisfiedLinkError` и без падений на Android 13/14.
- [ ] Проверено на Redmi Note 8T: 1 magnet-ссылка, пауза, возобновление, перезапуск приложения, продолжение без пересчёта хэша.

---

## 14. Журнал решений

Заполняется по мере сверки.

| Дата | Пункт | Статус | Решение |
|---|---|---|---|
| | | | |
| | | | |
| | | | |

---

## 15. Следующий шаг

После заполнения журнала переходить к `TASKS.md` — разбивке итераций на задачи ≤ 1 день, с чекбоксами и ссылками на пункты `LIBS_VERIFY.md`.
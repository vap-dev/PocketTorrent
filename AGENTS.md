# AGENTS.md — PocketTorrent

## Проект
- Path: /home/vap/harness/android/apps/PocketTorrent
- Android, Kotlin, Jetpack Compose, Material 3
- minSdk 26, targetSdk 34
- P2P: libtorrent4j 2.1.0-39, ABI: arm64-v8a, armeabi-v7a
- Целевое устройство: Redmi Note 8T (Android 10+, 4 ГБ ОЗУ)

## Документы (читать перед любыми изменениями)
- docs/SPEC.md — требования и поведение
- docs/CONTRACTS.md — модели, enum, API, настройки, переходы статусов
- docs/TASKS.md — план по итерациям 0–7
- docs/LIBS_VERIFY.md — чек-лист сверки API libtorrent4j (заполнить до итерации 2)
- docs/QA_CHECKLIST.md — приёмка
- docs/ui/pockettorrent_board.svg — UI-референс (4 экрана)

## Текущее состояние (итерация 0–1)
- Каркас Gradle, Room, DataStore, SettingsRepository, AppContainer — готовы
- FakeTorrentEngine — есть, FAKE_ENGINE = true в app/build.gradle.kts
- AppNavHost с тремя вкладками и заглушками
- Ресурсы созданы: themes.xml, colors.xml, strings.xml, adaptive icon
- Старый шаблонный Theme.kt убран в _backup_leftover/
- Бэкапы шаблона: _backup_YYYYMMDD_HHMMSS/

## Правила
1. НЕ запускать create-gradle-root.sh — перезапишет шаблон.
2. Не трогать _backup_* и _backup_leftover/.
3. Не менять docs/*.md без явной просьбы. Если меняется поведение — сначала SPEC.md или CONTRACTS.md.
4. Не переключать FAKE_ENGINE в false, пока LIBS_VERIFY.md не заполнен.
5. Не удалять docs/ui/pockettorrent_board.svg.
6. Версии зависимостей — только в gradle/libs.versions.toml. Если артефакт не резолвится — проверить Maven Central, не выдумывать версию.
7. Форматирование чисел ru/en — по CONTRACTS.md 12.
8. Статус раздачи — «Раздача», не «Раздаётся».
9. PauseReason: USER, WIFI_POLICY, BATTERY_POLICY, SEEDING_STOP.
10. TorrentEngine — singleton в AppContainer; TorrentForegroundService его не создаёт.
11. Сервис: ServiceCompat.startForeground(..., FOREGROUND_SERVICE_TYPE_DATA_SYNC).
12. Fastresume: атомарная запись, debounce, не сохранять на каждый STATE_CHANGED.

## Команды
- Логи: adb logcat -s PocketTorrent:V AndroidRuntime:E
- Сборка/установка — см. блок «Harness (обязательно)» ниже.

## Definition of Done
- сборка зелёная или ошибка объяснена с точным файлом/строкой
- изменения не противоречат docs/
- если менялся контракт — предложить обновление docs/CONTRACTS.md (не делать молча)
- короткий отчёт: что сделано, что осталось, риски

## Harness (обязательно)
- Родительские правила: /home/vap/harness/android/AGENTS.md (прочитать один раз)
- Сборка только с ANDROID_USER_HOME:
  ANDROID_USER_HOME=/home/vap/harness/android/.android ./gradlew :app:assembleDebug --stacktrace
- Деплой из корня приложения:
  ../../scripts/deploy.sh
- debug.keystore: /home/vap/harness/android/.android/debug.keystore — не удалять и не пересоздавать
- INSTALL_FAILED_UPDATE_INCOMPATIBLE → adb uninstall com.vap.pockettorrent, затем установка заново
- Установка с обработкой MIUI-диалога:
  ../../scripts/adb_install.sh <apk> com.vap.pockettorrent

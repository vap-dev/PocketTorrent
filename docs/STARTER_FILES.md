# STARTER_FILES.md — PocketTorrent (итерации 0–1)

Стартовый пакет файлов для итерации 0–1 по `TASKS.md`.  
Создай структуру ниже и скопируй содержимое соответствующих блоков.

```text
pockettorrent/
├── gradle/
│   └── libs.versions.toml
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── res/xml/file_paths.xml
│       └── java/com/vap/pockettorrent/
│           ├── App.kt
│           ├── AppContainer.kt
│           ├── MainActivity.kt
│           ├── data/prefs/
│           │   ├── SettingsKeys.kt
│           │   ├── UserSettings.kt
│           │   └── SettingsRepository.kt
│           ├── p2p/
│           │   ├── TorrentEngineApi.kt
│           │   ├── FakeTorrentEngine.kt
│           │   └── model/Models.kt
│           └── ui/
│               ├── theme/PocketTheme.kt
│               ├── format/Formatters.kt
│               └── nav/AppNavHost.kt
```

---

## 1. `gradle/libs.versions.toml`

```toml
[versions]
agp = "8.7.2"
kotlin = "2.0.21"
ksp = "2.0.21-1.0.28"
composeBom = "2024.10.01"
activityCompose = "1.9.3"
navigation = "2.8.3"
lifecycle = "2.8.7"
coreKtx = "1.15.0"
coroutines = "1.9.0"
room = "2.6.1"
datastore = "1.1.1"
libtorrent4j = "2.1.0-39"
material3 = "1.3.1"

[libraries]
androidx-core-ktx = { module = "androidx.core:core-ktx", version.ref = "coreKtx" }
androidx-activity-compose = { module = "androidx.activity:activity-compose", version.ref = "activityCompose" }
androidx-lifecycle-runtime-ktx = { module = "androidx.lifecycle:lifecycle-runtime-ktx", version.ref = "lifecycle" }
androidx-lifecycle-viewmodel-compose = { module = "androidx.lifecycle:lifecycle-viewmodel-compose", version.ref = "lifecycle" }
androidx-navigation-compose = { module = "androidx.navigation:navigation-compose", version.ref = "navigation" }
androidx-compose-bom = { module = "androidx.compose:compose-bom", version.ref = "composeBom" }
androidx-compose-ui = { module = "androidx.compose.ui:ui" }
androidx-compose-ui-tooling-preview = { module = "androidx.compose.ui:ui-tooling-preview" }
androidx-compose-ui-tooling = { module = "androidx.compose.ui:ui-tooling" }
androidx-compose-material3 = { module = "androidx.compose.material3:material3", version.ref = "material3" }
androidx-compose-material-icons = { module = "androidx.compose.material:material-icons-extended" }
androidx-room-runtime = { module = "androidx.room:room-runtime", version.ref = "room" }
androidx-room-ktx = { module = "androidx.room:room-ktx", version.ref = "room" }
androidx-room-compiler = { module = "androidx.room:room-compiler", version.ref = "room" }
androidx-datastore-preferences = { module = "androidx.datastore:datastore-preferences", version.ref = "datastore" }
kotlinx-coroutines-android = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-android", version.ref = "coroutines" }
libtorrent4j = { module = "org.libtorrent4j:libtorrent4j", version.ref = "libtorrent4j" }
libtorrent4j-android-arm64 = { module = "org.libtorrent4j:libtorrent4j-android-arm64", version.ref = "libtorrent4j" }
libtorrent4j-android-arm = { module = "org.libtorrent4j:libtorrent4j-android-arm", version.ref = "libtorrent4j" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
```

---

## 2. `app/build.gradle.kts`

```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.vap.pockettorrent"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.vap.pockettorrent"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }

        buildConfigField("boolean", "FAKE_ENGINE", "true")
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)

    implementation(libs.libtorrent4j)
    implementation(libs.libtorrent4j.android.arm64)
    implementation(libs.libtorrent4j.android.arm)
}
```

---

## 3. `app/proguard-rules.pro`

```proguard
-keep class org.libtorrent4j.** { *; }
-keepclassmembers class org.libtorrent4j.** { *; }
-dontwarn org.libtorrent4j.**

-keep class com.vap.pockettorrent.p2p.model.** { *; }
-keep class com.vap.pockettorrent.data.prefs.** { *; }
```

---

## 4. `app/src/main/AndroidManifest.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_DATA_SYNC" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.WAKE_LOCK" />

    <uses-permission
        android:name="android.permission.WRITE_EXTERNAL_STORAGE"
        android:maxSdkVersion="28" />

    <application
        android:name=".App"
        android:allowBackup="true"
        android:icon="@mipmap/ic_launcher"
        android:label="PocketTorrent"
        android:supportsRtl="true"
        android:theme="@style/Theme.PocketTorrent">

        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:launchMode="singleTop">

            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>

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

        <!-- Сервис добавится в итерации 2 -->
        <!--
        <service
            android:name=".service.TorrentForegroundService"
            android:exported="false"
            android:foregroundServiceType="dataSync" />
        -->

        <provider
            android:name="androidx.core.content.FileProvider"
            android:authorities="${applicationId}.fileprovider"
            android:exported="false"
            android:grantUriPermissions="true">
            <meta-data
                android:name="android.support.FILE_PROVIDER_PATHS"
                android:resource="@xml/file_paths" />
        </provider>
    </application>
</manifest>
```

---

## 5. `app/src/main/res/xml/file_paths.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<paths>
    <external-files-path
        name="downloads"
        path="Download/" />
    <files-path
        name="internal"
        path="." />
</paths>
```

---

## 6. `app/src/main/java/com/vap/pockettorrent/data/prefs/SettingsKeys.kt`

```kotlin
package com.vap.pockettorrent.data.prefs

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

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

---

## 7. `app/src/main/java/com/vap/pockettorrent/data/prefs/UserSettings.kt`

```kotlin
package com.vap.pockettorrent.data.prefs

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
) {
    fun normalized(): UserSettings = copy(
        batteryThreshold = batteryThreshold.coerceIn(5, 50),
        ratioLimit = ratioLimit.coerceAtLeast(0.0),
        maxActiveDownloads = maxActiveDownloads.coerceAtLeast(1),
        maxActiveSeeds = maxActiveSeeds.coerceAtLeast(0),
        downloadLimitBytes = downloadLimitBytes.coerceAtLeast(0),
        uploadLimitBytes = uploadLimitBytes.coerceAtLeast(0),
        cacheSizeBlocks = cacheSizeBlocks.coerceIn(512, 2048)
    )
}
```

---

## 8. `app/src/main/java/com/vap/pockettorrent/data/prefs/SettingsRepository.kt`

```kotlin
package com.vap.pockettorrent.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "pockettorrent_settings")

class SettingsRepository(private val context: Context) {

    val settings: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        prefs.toUserSettings()
    }

    suspend fun update(transform: (UserSettings) -> UserSettings) {
        context.settingsDataStore.edit { prefs ->
            val current = prefs.toUserSettings()
            val updated = transform(current).normalized()
            prefs.write(updated)
        }
    }

    suspend fun setWifiOnly(value: Boolean) = update { it.copy(wifiOnly = value) }
    suspend fun setAutoStopSeeding(value: Boolean) = update { it.copy(autoStopSeeding = value) }
    suspend fun setBatteryThreshold(value: Int) = update { it.copy(batteryThreshold = value) }
    suspend fun setChargingOnly(value: Boolean) = update { it.copy(chargingOnly = value) }
    suspend fun setRatioLimit(value: Double) = update { it.copy(ratioLimit = value) }
    suspend fun setMaxActiveDownloads(value: Int) = update { it.copy(maxActiveDownloads = value) }
    suspend fun setMaxActiveSeeds(value: Int) = update { it.copy(maxActiveSeeds = value) }
    suspend fun setDownloadLimitBytes(value: Long) = update { it.copy(downloadLimitBytes = value) }
    suspend fun setUploadLimitBytes(value: Long) = update { it.copy(uploadLimitBytes = value) }
    suspend fun setDht(value: Boolean) = update { it.copy(dht = value) }
    suspend fun setPex(value: Boolean) = update { it.copy(pex = value) }
    suspend fun setLpd(value: Boolean) = update { it.copy(lpd = value) }
    suspend fun setUtp(value: Boolean) = update { it.copy(utp = value) }
    suspend fun setEncryption(value: Boolean) = update { it.copy(encryption = value) }
    suspend fun setAutoMoveCompleted(value: Boolean) = update { it.copy(autoMoveCompleted = value) }
    suspend fun setDefaultSavePath(value: String) = update { it.copy(defaultSavePath = value) }
    suspend fun setCompletedMovePath(value: String) = update { it.copy(completedMovePath = value) }
    suspend fun setCacheSizeBlocks(value: Int) = update { it.copy(cacheSizeBlocks = value) }

    private fun Preferences.toUserSettings(): UserSettings {
        val defaults = UserSettings()
        return UserSettings(
            wifiOnly = this[SettingsKeys.WIFI_ONLY] ?: defaults.wifiOnly,
            autoStopSeeding = this[SettingsKeys.AUTO_STOP_SEEDING] ?: defaults.autoStopSeeding,
            batteryThreshold = this[SettingsKeys.BATTERY_THRESHOLD] ?: defaults.batteryThreshold,
            chargingOnly = this[SettingsKeys.CHARGING_ONLY] ?: defaults.chargingOnly,
            ratioLimit = this[SettingsKeys.RATIO_LIMIT] ?: defaults.ratioLimit,
            maxActiveDownloads = this[SettingsKeys.MAX_ACTIVE_DOWNLOADS] ?: defaults.maxActiveDownloads,
            maxActiveSeeds = this[SettingsKeys.MAX_ACTIVE_SEEDS] ?: defaults.maxActiveSeeds,
            downloadLimitBytes = this[SettingsKeys.DOWNLOAD_LIMIT_BYTES] ?: defaults.downloadLimitBytes,
            uploadLimitBytes = this[SettingsKeys.UPLOAD_LIMIT_BYTES] ?: defaults.uploadLimitBytes,
            dht = this[SettingsKeys.DHT] ?: defaults.dht,
            pex = this[SettingsKeys.PEX] ?: defaults.pex,
            lpd = this[SettingsKeys.LPD] ?: defaults.lpd,
            utp = this[SettingsKeys.UTP] ?: defaults.utp,
            encryption = this[SettingsKeys.ENCRYPTION] ?: defaults.encryption,
            autoMoveCompleted = this[SettingsKeys.AUTO_MOVE_COMPLETED] ?: defaults.autoMoveCompleted,
            defaultSavePath = this[SettingsKeys.DEFAULT_SAVE_PATH] ?: defaults.defaultSavePath,
            completedMovePath = this[SettingsKeys.COMPLETED_MOVE_PATH] ?: defaults.completedMovePath,
            cacheSizeBlocks = this[SettingsKeys.CACHE_SIZE_BLOCKS] ?: defaults.cacheSizeBlocks
        )
    }

    private fun MutablePreferences.write(settings: UserSettings) {
        this[SettingsKeys.WIFI_ONLY] = settings.wifiOnly
        this[SettingsKeys.AUTO_STOP_SEEDING] = settings.autoStopSeeding
        this[SettingsKeys.BATTERY_THRESHOLD] = settings.batteryThreshold
        this[SettingsKeys.CHARGING_ONLY] = settings.chargingOnly
        this[SettingsKeys.RATIO_LIMIT] = settings.ratioLimit
        this[SettingsKeys.MAX_ACTIVE_DOWNLOADS] = settings.maxActiveDownloads
        this[SettingsKeys.MAX_ACTIVE_SEEDS] = settings.maxActiveSeeds
        this[SettingsKeys.DOWNLOAD_LIMIT_BYTES] = settings.downloadLimitBytes
        this[SettingsKeys.UPLOAD_LIMIT_BYTES] = settings.uploadLimitBytes
        this[SettingsKeys.DHT] = settings.dht
        this[SettingsKeys.PEX] = settings.pex
        this[SettingsKeys.LPD] = settings.lpd
        this[SettingsKeys.UTP] = settings.utp
        this[SettingsKeys.ENCRYPTION] = settings.encryption
        this[SettingsKeys.AUTO_MOVE_COMPLETED] = settings.autoMoveCompleted
        this[SettingsKeys.DEFAULT_SAVE_PATH] = settings.defaultSavePath
        this[SettingsKeys.COMPLETED_MOVE_PATH] = settings.completedMovePath
        this[SettingsKeys.CACHE_SIZE_BLOCKS] = settings.cacheSizeBlocks
    }
}
```

---

## 9. `app/src/main/java/com/vap/pockettorrent/p2p/model/Models.kt`

```kotlin
package com.vap.pockettorrent.p2p.model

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

enum class FilePriorityUi {
    SKIP,
    NORMAL,
    HIGH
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
    val ratio: Double,
    val savePath: String,
    val addedAt: Long,
    val completedAt: Long? = null
)

data class SessionStatsUi(
    val downloadRate: Long = 0,
    val uploadRate: Long = 0,
    val activeCount: Int = 0,
    val totalCount: Int = 0
)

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

data class FileStateUi(
    val index: Int,
    val path: String,
    val size: Long,
    val downloadedBytes: Long,
    val progress: Float,
    val priority: FilePriorityUi,
    val openable: Boolean
)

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

data class PeerUi(
    val endpoint: String,
    val client: String,
    val downloadRate: Long,
    val uploadRate: Long,
    val progress: Float,
    val flags: String
)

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

## 10. `app/src/main/java/com/vap/pockettorrent/p2p/TorrentEngineApi.kt`

```kotlin
package com.vap.pockettorrent.p2p

import android.net.Uri
import com.vap.pockettorrent.data.prefs.UserSettings
import com.vap.pockettorrent.p2p.model.FilePriorityUi
import com.vap.pockettorrent.p2p.model.PauseReason
import com.vap.pockettorrent.p2p.model.PreviewState
import com.vap.pockettorrent.p2p.model.SessionStatsUi
import com.vap.pockettorrent.p2p.model.TorrentDetailUi
import com.vap.pockettorrent.p2p.model.TorrentStateUi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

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
    fun resumeTorrent(hash: String, expectedReason: PauseReason? = null)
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

---

## 11. `app/src/main/java/com/vap/pockettorrent/p2p/FakeTorrentEngine.kt`

```kotlin
package com.vap.pockettorrent.p2p

import android.net.Uri
import com.vap.pockettorrent.data.prefs.UserSettings
import com.vap.pockettorrent.p2p.model.FilePriorityUi
import com.vap.pockettorrent.p2p.model.FileStateUi
import com.vap.pockettorrent.p2p.model.PauseReason
import com.vap.pockettorrent.p2p.model.PeerUi
import com.vap.pockettorrent.p2p.model.PreviewFile
import com.vap.pockettorrent.p2p.model.PreviewState
import com.vap.pockettorrent.p2p.model.SessionStatsUi
import com.vap.pockettorrent.p2p.model.TorrentDetailUi
import com.vap.pockettorrent.p2p.model.TorrentStateUi
import com.vap.pockettorrent.p2p.model.TorrentUiStatus
import com.vap.pockettorrent.p2p.model.TrackerStatusUi
import com.vap.pockettorrent.p2p.model.TrackerUi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.random.Random

class FakeTorrentEngine : TorrentEngineApi {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _torrents = MutableStateFlow<List<TorrentStateUi>>(emptyList())
    override val torrents: StateFlow<List<TorrentStateUi>> = _torrents.asStateFlow()

    private val _totalStats = MutableStateFlow(SessionStatsUi())
    override val totalStats: StateFlow<SessionStatsUi> = _totalStats.asStateFlow()

    private val _preview = MutableStateFlow<PreviewState>(PreviewState.Idle)
    override val preview: StateFlow<PreviewState> = _preview.asStateFlow()

    private var ticker: Job? = null
    private var started = false
    private var settings = UserSettings()

    override fun start() {
        if (started) return
        started = true
        if (_torrents.value.isEmpty()) {
            _torrents.value = demoTorrents()
        }
        ticker = scope.launch {
            while (isActive) {
                delay(1000)
                tick()
            }
        }
    }

    override suspend fun stopGracefully() {
        ticker?.cancel()
        ticker = null
        started = false
    }

    override fun addMagnet(magnetUri: String, saveDir: File, paused: Boolean) {
        val hash = "fake-${Random.nextInt(100000, 999999)}"
        scope.launch {
            _preview.value = PreviewState.LoadingMetadata
            delay(1200)
            _preview.value = PreviewState.Ready(
                infoHash = hash,
                name = "Fake Magnet ${hash.takeLast(4)}",
                totalSize = 2_147_483_648L,
                files = listOf(
                    PreviewFile(0, "video.iso", 1_500_000_000L),
                    PreviewFile(1, "notes.pdf", 12_000_000L),
                    PreviewFile(2, "extra.epub", 6_000_000L)
                ),
                seeds = 24,
                peers = 6,
                freeSpaceBytes = 64_000_000_000L,
                savePath = saveDir.absolutePath
            )
        }
    }

    override fun addTorrentFile(torrentBytes: ByteArray, saveDir: File, paused: Boolean) {
        val hash = "fake-${Random.nextInt(100000, 999999)}"
        _preview.value = PreviewState.Ready(
            infoHash = hash,
            name = "Fake Torrent ${hash.takeLast(4)}",
            totalSize = 512_000_000L,
            files = listOf(
                PreviewFile(0, "archive.zip", 500_000_000L),
                PreviewFile(1, "readme.txt", 12_000L)
            ),
            seeds = 8,
            peers = 3,
            freeSpaceBytes = 64_000_000_000L,
            savePath = saveDir.absolutePath
        )
    }

    override fun confirmPreview(
        infoHash: String,
        selectedFiles: Map<Int, FilePriorityUi>,
        saveDir: File
    ) {
        val ready = _preview.value as? PreviewState.Ready ?: return
        val total = ready.files
            .filter { selectedFiles[it.index] != FilePriorityUi.SKIP }
            .sumOf { it.size }
            .coerceAtLeast(1L)

        val now = System.currentTimeMillis()
        val newTorrent = TorrentStateUi(
            infoHash = infoHash,
            name = ready.name,
            status = TorrentUiStatus.DOWNLOADING,
            pauseReason = null,
            progress = 0f,
            downloadedBytes = 0,
            totalBytes = total,
            downloadRate = 0,
            uploadRate = 0,
            etaSeconds = -1,
            peers = ready.peers,
            seeds = ready.seeds,
            ratio = 0.0,
            savePath = saveDir.absolutePath,
            addedAt = now
        )
        _torrents.value = _torrents.value + newTorrent
        _preview.value = PreviewState.Idle
    }

    override fun cancelPreview(infoHash: String) {
        _preview.value = PreviewState.Idle
    }

    override fun pauseTorrent(hash: String, reason: PauseReason) {
        updateTorrent(hash) { t ->
            val status = when (reason) {
                PauseReason.WIFI_POLICY -> TorrentUiStatus.WAITING_WIFI
                PauseReason.BATTERY_POLICY -> TorrentUiStatus.WAITING_BATTERY
                PauseReason.USER, PauseReason.SEEDING_STOP -> TorrentUiStatus.PAUSED
            }
            t.copy(
                status = status,
                pauseReason = reason,
                downloadRate = 0,
                uploadRate = 0
            )
        }
    }

    override fun resumeTorrent(hash: String, expectedReason: PauseReason?) {
        updateTorrent(hash) { t ->
            if (expectedReason != null && t.pauseReason != expectedReason) return@updateTorrent t
            t.copy(
                status = if (t.progress >= 1f) TorrentUiStatus.SEEDING else TorrentUiStatus.DOWNLOADING,
                pauseReason = null
            )
        }
    }

    override fun pauseActiveByPolicy(reason: PauseReason) {
        _torrents.value = _torrents.value.map { t ->
            val active = t.status == TorrentUiStatus.DOWNLOADING ||
                t.status == TorrentUiStatus.SEEDING ||
                t.status == TorrentUiStatus.CHECKING
            if (active && t.pauseReason == null) {
                val status = when (reason) {
                    PauseReason.WIFI_POLICY -> TorrentUiStatus.WAITING_WIFI
                    PauseReason.BATTERY_POLICY -> TorrentUiStatus.WAITING_BATTERY
                    else -> TorrentUiStatus.PAUSED
                }
                t.copy(
                    status = status,
                    pauseReason = reason,
                    downloadRate = 0,
                    uploadRate = 0
                )
            } else {
                t
            }
        }
    }

    override fun resumePolicyPaused(reason: PauseReason) {
        _torrents.value = _torrents.value.map { t ->
            if (t.pauseReason == reason) {
                t.copy(
                    status = if (t.progress >= 1f) TorrentUiStatus.SEEDING else TorrentUiStatus.DOWNLOADING,
                    pauseReason = null
                )
            } else {
                t
            }
        }
    }

    override fun removeTorrent(hash: String, deleteFiles: Boolean) {
        _torrents.value = _torrents.value.filterNot { it.infoHash == hash }
    }

    override fun forceRecheck(hash: String) {
        updateTorrent(hash) { t ->
            t.copy(status = TorrentUiStatus.CHECKING, pauseReason = null)
        }
    }

    override fun setFilePriority(hash: String, fileIndex: Int, priority: FilePriorityUi) {
        // В fake-движке достаточно no-op.
    }

    override fun addTracker(hash: String, url: String) {
        // В fake-движке достаточно no-op.
    }

    override fun observeDetail(hash: String): Flow<TorrentDetailUi> = flow {
        val base = _torrents.value.firstOrNull { it.infoHash == hash }
        if (base == null) {
            delay(100)
            return@flow
        }
        emit(
            TorrentDetailUi(
                state = base,
                infoHash = base.infoHash,
                savePath = base.savePath,
                totalTimeMs = 0,
                ratio = base.ratio,
                seedsConnected = base.seeds,
                seedsTotal = base.seeds + 10,
                peersConnected = base.peers,
                peersTotal = base.peers + 4,
                files = listOf(
                    FileStateUi(
                        index = 0,
                        path = "video.iso",
                        size = base.totalBytes,
                        downloadedBytes = base.downloadedBytes,
                        progress = base.progress,
                        priority = FilePriorityUi.NORMAL,
                        openable = base.progress >= 1f
                    )
                ),
                trackers = listOf(
                    TrackerUi(
                        url = "udp://tracker.example:1337/announce",
                        status = TrackerStatusUi.WORKING,
                        peers = base.peers
                    )
                ),
                peersList = listOf(
                    PeerUi(
                        endpoint = "203.0.113.10:6881",
                        client = "qBittorrent",
                        downloadRate = 0,
                        uploadRate = 0,
                        progress = base.progress,
                        flags = "uTP"
                    )
                )
            )
        )
    }

    override fun openFile(hash: String, fileIndex: Int): Uri {
        return Uri.parse("content://com.vap.pockettorrent.fileprovider/fake/$hash/$fileIndex")
    }

    override fun applyUserSettings(settings: UserSettings) {
        this.settings = settings
    }

    private fun updateTorrent(hash: String, transform: (TorrentStateUi) -> TorrentStateUi) {
        _torrents.value = _torrents.value.map { if (it.infoHash == hash) transform(it) else it }
    }

    private fun tick() {
        var totalDown = 0L
        var totalUp = 0L
        var active = 0

        _torrents.value = _torrents.value.map { t ->
            if (t.status == TorrentUiStatus.DOWNLOADING) {
                active++
                val speed = Random.nextLong(500_000L, 2_500_000L)
                val newDownloaded = (t.downloadedBytes + speed).coerceAtMost(t.totalBytes)
                val progress = if (t.totalBytes == 0L) 0f else newDownloaded.toFloat() / t.totalBytes
                totalDown += speed
                t.copy(
                    downloadedBytes = newDownloaded,
                    progress = progress,
                    downloadRate = speed,
                    uploadRate = Random.nextLong(50_000L, 400_000L),
                    etaSeconds = if (speed > 0) (t.totalBytes - newDownloaded) / speed else -1,
                    status = if (progress >= 1f) TorrentUiStatus.SEEDING else TorrentUiStatus.DOWNLOADING,
                    completedAt = if (progress >= 1f) System.currentTimeMillis() else t.completedAt
                )
            } else if (t.status == TorrentUiStatus.SEEDING) {
                active++
                val up = Random.nextLong(100_000L, 700_000L)
                totalUp += up
                t.copy(
                    downloadRate = 0,
                    uploadRate = up,
                    ratio = t.ratio + 0.001
                )
            } else {
                t
            }
        }

        _totalStats.value = SessionStatsUi(
            downloadRate = totalDown,
            uploadRate = totalUp,
            activeCount = active,
            totalCount = _torrents.value.size
        )
    }

    private fun demoTorrents(): List<TorrentStateUi> {
        val now = System.currentTimeMillis()
        return listOf(
            TorrentStateUi(
                infoHash = "demo-ubuntu",
                name = "Ubuntu 24.04.1 LTS Desktop",
                status = TorrentUiStatus.DOWNLOADING,
                progress = 0.74f,
                downloadedBytes = 4_300_000_000L,
                totalBytes = 5_800_000_000L,
                downloadRate = 1_500_000L,
                uploadRate = 200_000L,
                etaSeconds = 100,
                peers = 8,
                seeds = 42,
                ratio = 0.12,
                savePath = "/storage/emulated/0/Download/Torrents",
                addedAt = now - 600_000L
            ),
            TorrentStateUi(
                infoHash = "demo-space",
                name = "Космос: Пространство и время",
                status = TorrentUiStatus.SEEDING,
                progress = 1f,
                downloadedBytes = 18_400_000_000L,
                totalBytes = 18_400_000_000L,
                downloadRate = 0,
                uploadRate = 350_000L,
                etaSeconds = -1,
                peers = 12,
                seeds = 30,
                ratio = 1.84,
                savePath = "/storage/emulated/0/Download/Torrents",
                addedAt = now - 3_600_000L,
                completedAt = now - 1_200_000L
            ),
            TorrentStateUi(
                infoHash = "demo-blender",
                name = "Blender 4.3 Studio Assets",
                status = TorrentUiStatus.WAITING_WIFI,
                pauseReason = PauseReason.WIFI_POLICY,
                progress = 0.38f,
                downloadedBytes = 1_200_000_000L,
                totalBytes = 3_200_000_000L,
                downloadRate = 0,
                uploadRate = 0,
                etaSeconds = -1,
                peers = 0,
                seeds = 0,
                ratio = 0.0,
                savePath = "/storage/emulated/0/Download/Torrents",
                addedAt = now - 900_000L
            )
        )
    }
}
```

---

## 12. `app/src/main/java/com/vap/pockettorrent/AppContainer.kt`

```kotlin
package com.vap.pockettorrent

import android.content.Context
import com.vap.pockettorrent.data.prefs.SettingsRepository
import com.vap.pockettorrent.p2p.FakeTorrentEngine
import com.vap.pockettorrent.p2p.TorrentEngineApi

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(appContext)
    }

    val torrentEngine: TorrentEngineApi by lazy {
        if (BuildConfig.FAKE_ENGINE) {
            FakeTorrentEngine().also { it.start() }
        } else {
            // Реальный TorrentEngine подключится в итерации 2.
            FakeTorrentEngine().also { it.start() }
        }
    }
}
```

---

## 13. `app/src/main/java/com/vap/pockettorrent/App.kt`

```kotlin
package com.vap.pockettorrent

import android.app.Application

class App : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
```

---

## 14. `app/src/main/java/com/vap/pockettorrent/ui/theme/PocketTheme.kt`

```kotlin
package com.vap.pockettorrent.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object PocketColors {
    val Background = Color(0xFF0F1115)
    val Card = Color(0xFF1A1D24)
    val CardAlt = Color(0xFF141820)
    val Accent = Color(0xFF7EB6FF)
    val AccentSoft = Color(0xFFA8C7FA)
    val Green = Color(0xFF7DD87D)
    val Yellow = Color(0xFFFBBF24)
    val Danger = Color(0xFFEF4444)
    val TextPrimary = Color(0xFFF3F4F6)
    val TextSecondary = Color(0xFF9CA3AF)
    val TextMuted = Color(0xFF6B7280)
    val Divider = Color(0xFF1F2937)
    val ChipBorder = Color(0xFF374151)
    val SurfaceDark = Color(0xFF1E293B)
    val SurfaceDarkAlt = Color(0xFF1E222B)
    val NavBackground = Color(0xFF12151A)
}

private val DarkColors = darkColorScheme(
    primary = PocketColors.Accent,
    onPrimary = PocketColors.Background,
    secondary = PocketColors.Green,
    onSecondary = PocketColors.Background,
    background = PocketColors.Background,
    onBackground = PocketColors.TextPrimary,
    surface = PocketColors.Card,
    onSurface = PocketColors.TextPrimary,
    surfaceVariant = PocketColors.SurfaceDark,
    onSurfaceVariant = PocketColors.TextSecondary,
    error = PocketColors.Danger,
    onError = Color.White,
    outline = PocketColors.ChipBorder
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF2F6FED),
    onPrimary = Color.White,
    secondary = Color(0xFF2E7D32),
    onSecondary = Color.White,
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF111827),
    surface = Color.White,
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFEEF1F5),
    onSurfaceVariant = Color(0xFF4B5563),
    error = Color(0xFFB91C1C),
    onError = Color.White,
    outline = Color(0xFFCBD5E1)
)

private val PocketTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp
    )
)

@Composable
fun PocketTorrentTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = PocketTypography,
        content = content
    )
}
```

---

## 15. `app/src/main/java/com/vap/pockettorrent/ui/format/Formatters.kt`

```kotlin
package com.vap.pockettorrent.ui.format

import java.util.Locale

object Formatters {

    fun formatBytes(bytes: Long, locale: Locale = Locale.getDefault()): String {
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        val tb = gb * 1024.0

        return when {
            bytes >= tb -> String.format(locale, "%.1f ТБ", bytes / tb)
            bytes >= gb -> String.format(locale, "%.1f ГБ", bytes / gb)
            bytes >= mb -> String.format(locale, "%.1f МБ", bytes / mb)
            bytes >= kb -> String.format(locale, "%.0f КБ", bytes / kb)
            else -> String.format(locale, "%d Б", bytes)
        }
    }

    fun formatSpeed(bytesPerSec: Long, locale: Locale = Locale.getDefault()): String {
        val kb = 1024.0
        val mb = kb * 1024.0
        return when {
            bytesPerSec >= mb -> String.format(locale, "%.1f МБ/с", bytesPerSec / mb)
            bytesPerSec >= kb -> String.format(locale, "%.0f КБ/с", bytesPerSec / kb)
            else -> String.format(locale, "%d Б/с", bytesPerSec)
        }
    }

    fun formatPercent(progress: Float, locale: Locale = Locale.getDefault()): String {
        val percent = (progress.coerceIn(0f, 1f) * 100f).toInt()
        return if (locale.language == "ru") "$percent %" else "$percent%"
    }

    fun formatEta(seconds: Long, locale: Locale = Locale.getDefault()): String {
        if (seconds < 0) return "—"
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (locale.language == "ru") {
            buildString {
                if (h > 0) append("$h ч ")
                if (m > 0) append("$m мин ")
                if (s > 0 || (h == 0L && m == 0L)) append("$s с")
            }.trim()
        } else {
            buildString {
                if (h > 0) append("${h}h ")
                if (m > 0) append("${m}m ")
                if (s > 0 || (h == 0L && m == 0L)) append("${s}s")
            }.trim()
        }
    }

    fun formatRatio(ratio: Double, locale: Locale = Locale.getDefault()): String =
        String.format(locale, "%.2f", ratio)
}
```

---

## 16. `app/src/main/java/com/vap/pockettorrent/ui/nav/AppNavHost.kt`

```kotlin
package com.vap.pockettorrent.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.vap.pockettorrent.ui.theme.PocketColors

object Routes {
    const val DOWNLOADS = "downloads"
    const val ADD = "add"
    const val SETTINGS = "settings"
    const val DETAIL = "detail/{infoHash}"

    fun detail(infoHash: String) = "detail/$infoHash"
}

private data class TabItem(
    val route: String,
    val label: String
)

@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val tabs = listOf(
        TabItem(Routes.DOWNLOADS, "Торренты"),
        TabItem(Routes.ADD, "Добавить"),
        TabItem(Routes.SETTINGS, "Настройки")
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = PocketColors.NavBackground
            ) {
                tabs.forEach { tab ->
                    val selected = currentRoute == tab.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            val icon = when (tab.route) {
                                Routes.DOWNLOADS -> Icons.Filled.Download
                                Routes.ADD -> Icons.Filled.Add
                                else -> Icons.Filled.Settings
                            }
                            Icon(icon, contentDescription = tab.label)
                        },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.DOWNLOADS,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            composable(Routes.DOWNLOADS) {
                PlaceholderScreen(
                    title = "Торренты",
                    subtitle = "Список и фильтры появятся в итерации 3"
                )
            }
            composable(Routes.ADD) {
                PlaceholderScreen(
                    title = "Добавить",
                    subtitle = "Экран «Новый торрент» появится в итерации 4"
                )
            }
            composable(Routes.SETTINGS) {
                PlaceholderScreen(
                    title = "Настройки",
                    subtitle = "Настройки появятся в итерации 6"
                )
            }
            composable(Routes.DETAIL) {
                PlaceholderScreen(
                    title = "Детали раздачи",
                    subtitle = "Экран деталей появится в итерации 5"
                )
            }
        }
    }
}

@Composable
private fun PlaceholderScreen(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PocketColors.Background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = PocketColors.TextPrimary
        )
        Box(modifier = Modifier.padding(top = 8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = PocketColors.TextSecondary
        )
    }
}
```

---

## 17. `app/src/main/java/com/vap/pockettorrent/MainActivity.kt`

```kotlin
package com.vap.pockettorrent

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.vap.pockettorrent.ui.nav.AppNavHost
import com.vap.pockettorrent.ui.theme.PocketTorrentTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PocketTorrentTheme {
                AppNavHost()
            }
        }
    }
}
```

---

## 18. Что проверить после копирования

- [ ] `./gradlew :app:assembleDebug` собирается.
- [ ] APK устанавливается на Redmi Note 8T.
- [ ] Открываются три вкладки: «Торренты», «Добавить», «Настройки».
- [ ] `BuildConfig.FAKE_ENGINE == true`.
- [ ] `FakeTorrentEngine` стартует и обновляет `totalStats`.
- [ ] `SettingsRepository` читает и пишет `UserSettings`.
- [ ] `FileProvider` настроен.
- [ ] Manifest содержит intent-filter для `magnet:` и `.torrent`.

---

## 19. Следующий шаг

После проверки итерации 0–1 перейти к заполнению `LIBS_VERIFY.md` по фактическому AAR `libtorrent4j`, затем — к итерации 2 по `TASKS.md` (TorrentEngine + TorrentForegroundService).  
Для UI-экранов итераций 3–6 использовать `FakeTorrentEngine` и `pockettorrent_board.svg` как референс.
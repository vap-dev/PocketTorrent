package com.vap.pockettorrent.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "pockettorrent_settings")
private val USER_STOPPED = booleanPreferencesKey("user_stopped")

class SettingsRepository(private val context: Context) {

    val settings: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        prefs.toUserSettings()
    }

    /**
     * Отдельный служебный флаг «Выход» (не входит в UserSettings).
     * Блокирует автозапуск сервиса до явного resume/add и переживает
     * перезапуск процесса.
     */
    val userStopped: Flow<Boolean> = context.settingsDataStore.data.map { prefs ->
        prefs[USER_STOPPED] ?: false
    }

    suspend fun setUserStopped(value: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[USER_STOPPED] = value
        }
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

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

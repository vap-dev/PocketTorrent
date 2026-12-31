package com.vap.pockettorrent.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

/**
 * Создаёт DataStore настроек с восстановлением после повреждённого файла.
 *
 * При `CorruptionException` исходный preferences_pb копируется рядом в файл
 * `<name>.corrupt-<timestamp>` (для диагностики), а DataStore получает пустые
 * настройки и дальше работает с дефолтами.
 */
internal object SettingsDataStore {
    private const val FILE_NAME = "pockettorrent_settings"

    fun create(context: Context): DataStore<Preferences> =
        create(context.preferencesDataStoreFile(FILE_NAME))

    internal fun create(
        file: File,
        scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler {
            preserveCorruptFile(file)
            emptyPreferences()
        },
        scope = scope,
        produceFile = { file }
    )

    /**
     * Сохраняет повреждённый файл, не удаляя его молча. Возвращает копию или
     * null, если исходного файла уже нет/запись не удалась.
     */
    internal fun preserveCorruptFile(file: File): File? {
        if (!file.isFile) return null
        return runCatching {
            val base = File(file.parentFile, "${file.name}.corrupt-${System.currentTimeMillis()}")
            var target = base
            var suffix = 1
            while (target.exists()) {
                target = File(file.parentFile, "${base.name}-$suffix")
                suffix += 1
            }
            file.copyTo(target, overwrite = false)
            target
        }.getOrNull()
    }
}

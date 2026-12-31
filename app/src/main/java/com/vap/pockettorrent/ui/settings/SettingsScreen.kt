package com.vap.pockettorrent.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vap.pockettorrent.BuildConfig
import com.vap.pockettorrent.data.prefs.UserSettings
import com.vap.pockettorrent.storage.DownloadPathRules

/**
 * Экран «Настройки» (SPEC.md 2.3). Четыре секции со скроллом:
 * «Сеть и питание», «Лимиты скорости», «BitTorrent», «Загрузки»;
 * внизу — сведения о версии и сборке.
 */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory())
) {
    val state by viewModel.uiState.collectAsState()
    val settings = state.settings
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SectionTitle("Сеть и питание")
        SettingsCard {
            SwitchSetting(
                title = "Только Wi-Fi",
                subtitle = "Пауза на мобильной сети",
                checked = settings.wifiOnly,
                onCheckedChange = { value ->
                    viewModel.update { it.copy(wifiOnly = value) }
                }
            )
            SwitchSetting(
                title = "Только от зарядки",
                subtitle = "Пауза без зарядного устройства",
                checked = settings.chargingOnly,
                onCheckedChange = { value ->
                    viewModel.update { it.copy(chargingOnly = value) }
                }
            )
            BatteryThresholdSetting(
                value = settings.batteryThreshold,
                onValueChange = { value ->
                    viewModel.update { it.copy(batteryThreshold = value) }
                }
            )
        }

        SectionTitle("Лимиты скорости")
        SettingsCard {
            SpeedLimitField(
                label = "Лимит загрузки, КБ/с",
                valueBytes = settings.downloadLimitBytes,
                onValueBytes = { bytes ->
                    viewModel.update { it.copy(downloadLimitBytes = bytes) }
                }
            )
            SpeedLimitField(
                label = "Лимит отдачи, КБ/с",
                valueBytes = settings.uploadLimitBytes,
                onValueBytes = { bytes ->
                    viewModel.update { it.copy(uploadLimitBytes = bytes) }
                }
            )
            IntField(
                label = "Одновременных загрузок",
                value = settings.maxActiveDownloads,
                min = 1,
                onValue = { value ->
                    viewModel.update { it.copy(maxActiveDownloads = value) }
                }
            )
            IntField(
                label = "Одновременных раздач",
                value = settings.maxActiveSeeds,
                min = 0,
                onValue = { value ->
                    viewModel.update { it.copy(maxActiveSeeds = value) }
                }
            )
        }

        SectionTitle("BitTorrent")
        SettingsCard {
            SwitchSetting(
                title = "DHT",
                subtitle = "Распределённая таблица хэшей",
                checked = settings.dht,
                onCheckedChange = { value ->
                    viewModel.update { it.copy(dht = value) }
                }
            )
            SwitchSetting(
                title = "PEX",
                subtitle = "Обмен пирами",
                checked = settings.pex,
                onCheckedChange = { value ->
                    viewModel.update { it.copy(pex = value) }
                }
            )
            SwitchSetting(
                title = "LPD",
                subtitle = "Локальное обнаружение пиров",
                checked = settings.lpd,
                onCheckedChange = { value ->
                    viewModel.update { it.copy(lpd = value) }
                }
            )
            SwitchSetting(
                title = "µTP",
                subtitle = "Транспорт uTP",
                checked = settings.utp,
                onCheckedChange = { value ->
                    viewModel.update { it.copy(utp = value) }
                }
            )
            SwitchSetting(
                title = "Шифрование",
                subtitle = "Протокольное шифрование",
                checked = settings.encryption,
                onCheckedChange = { value ->
                    viewModel.update { it.copy(encryption = value) }
                }
            )
        }

        SectionTitle("Загрузки")
        SettingsCard {
            SwitchSetting(
                title = "Автостоп раздачи",
                subtitle = "Пауза после завершения загрузки",
                checked = settings.autoStopSeeding,
                onCheckedChange = { value ->
                    viewModel.update { it.copy(autoStopSeeding = value) }
                }
            )
            RatioField(
                value = settings.ratioLimit,
                onValue = { value ->
                    viewModel.update { it.copy(ratioLimit = value) }
                }
            )
            SwitchSetting(
                title = "Перенос завершённых",
                subtitle = "Перемещать скачанное в отдельную папку",
                checked = settings.autoMoveCompleted,
                onCheckedChange = { value ->
                    viewModel.update { it.copy(autoMoveCompleted = value) }
                }
            )
            PathField(
                label = "Папка сохранения",
                value = settings.defaultSavePath,
                onValue = { value ->
                    viewModel.update { it.copy(defaultSavePath = value) }
                }
            )
            if (DownloadPathRules.isAffectedOs(Build.VERSION.SDK_INT) &&
                DownloadPathRules.isAppSpecificExternal(
                    settings.defaultSavePath,
                    context.packageName
                )
            ) {
                Text(
                    text = "На Android 17+ папка внутри Android/data нестабильна: " +
                        "загрузка может закрыть приложение. Выберите папку во " +
                        "внутреннем хранилище.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
            }
        }

        SectionTitle("О приложении")
        SettingsCard {
            Text(
                text = "PocketTorrent",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
            )
            Text(
                text = "Версия ${BuildConfig.VERSION_NAME} (код ${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Сборка от ${BuildConfig.BUILD_TIME}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun SwitchSetting(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun BatteryThresholdSetting(
    value: Int,
    onValueChange: (Int) -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Text(
            "Порог батареи: $value%",
            style = MaterialTheme.typography.bodyLarge
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.toInt()) },
            valueRange = 5f..50f,
            steps = 44
        )
    }
}

@Composable
private fun SpeedLimitField(
    label: String,
    valueBytes: Long,
    onValueBytes: (Long) -> Unit
) {
    var text by remember(valueBytes) { mutableStateOf(valueBytes.toKbText()) }
    OutlinedTextField(
        value = text,
        onValueChange = { input ->
            val digits = input.filter { it.isDigit() }
            text = digits
            val kb = digits.toLongOrNull()
            if (kb != null) onValueBytes(kb * 1024L)
        },
        label = { Text(label) },
        supportingText = { Text("0 — без лимита") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    )
}

@Composable
private fun IntField(
    label: String,
    value: Int,
    min: Int,
    onValue: (Int) -> Unit
) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { input ->
            val digits = input.filter { it.isDigit() }
            text = digits
            val parsed = digits.toIntOrNull()
            if (parsed != null && parsed >= min) onValue(parsed)
        },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    )
}

@Composable
private fun RatioField(
    value: Double,
    onValue: (Double) -> Unit
) {
    var text by remember(value) { mutableStateOf(value.toRatioText()) }
    OutlinedTextField(
        value = text,
        onValueChange = { input ->
            val filtered = input.filter { it.isDigit() || it == '.' }
            text = filtered
            val parsed = filtered.toDoubleOrNull()
            if (parsed != null && parsed >= 0.0) onValue(parsed)
        },
        label = { Text("Лимит Ratio") },
        supportingText = { Text("0 — выключено") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    )
}

@Composable
private fun PathField(
    label: String,
    value: String,
    onValue: (String) -> Unit
) {
    var text by remember(value) { mutableStateOf(value) }
    OutlinedTextField(
        value = text,
        onValueChange = { input ->
            text = input
            onValue(input.trim())
        },
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    )
}

private fun Long.toKbText(): String =
    if (this <= 0L) "0" else (this / 1024L).toString()

private fun Double.toRatioText(): String =
    if (this == 0.0) "0" else {
        val text = this.toString()
        if (text.endsWith(".0")) text.dropLast(2) else text
    }

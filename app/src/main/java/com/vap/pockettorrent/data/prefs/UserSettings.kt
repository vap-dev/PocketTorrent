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

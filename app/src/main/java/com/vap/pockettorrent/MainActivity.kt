package com.vap.pockettorrent

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.content.ContextCompat
import com.vap.pockettorrent.ui.intent.IncomingAddParser
import com.vap.pockettorrent.ui.intent.IncomingAddRequest
import com.vap.pockettorrent.ui.nav.AppNavHost
import com.vap.pockettorrent.ui.theme.PocketTorrentTheme

class MainActivity : ComponentActivity() {

    private var pendingAdd by mutableStateOf<IncomingAddRequest?>(null)
    private var pendingAddId = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }
        setContent {
            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { /* Отказ не блокирует работу приложения. */ }
            var notificationPermissionRequested by rememberSaveable {
                mutableStateOf(false)
            }

            LaunchedEffect(Unit) {
                if (!notificationPermissionRequested &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionRequested = true
                    notificationPermissionLauncher.launch(
                        Manifest.permission.POST_NOTIFICATIONS
                    )
                }
            }

            PocketTorrentTheme {
                AppNavHost(
                    pendingAdd = pendingAdd,
                    onAddConsumed = { id ->
                        if (pendingAdd?.id == id) pendingAdd = null
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val kind = IncomingAddParser.parse(
            action = intent?.action,
            data = intent?.data?.toString(),
            mimeType = intent?.type
        ) ?: return
        pendingAddId += 1
        pendingAdd = IncomingAddRequest(pendingAddId, kind)
    }
}

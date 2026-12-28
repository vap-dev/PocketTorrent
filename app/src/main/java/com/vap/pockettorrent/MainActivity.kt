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

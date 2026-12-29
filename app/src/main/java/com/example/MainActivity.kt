package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.example.data.CampusNotificationService
import com.example.ui.CampusSyncApp
import com.example.ui.theme.CampusSyncTheme

class MainActivity : ComponentActivity() {
    private val pendingNotificationRoom = mutableStateOf<Pair<Long, String?>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleNotificationIntent(intent)
        enableEdgeToEdge()
        setContent {
            CampusSyncTheme {
                CampusSyncApp(
                    pendingNotificationRoom = pendingNotificationRoom.value,
                    onConsumeNotificationRoute = { pendingNotificationRoom.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        if (intent?.getStringExtra(CampusNotificationService.EXTRA_OPEN_SCREEN) ==
            CampusNotificationService.SCREEN_CLASSROOM_FINDER
        ) {
            val roomId = intent.getStringExtra(CampusNotificationService.EXTRA_ROOM_ID)
            pendingNotificationRoom.value = System.currentTimeMillis() to roomId
            intent.removeExtra(CampusNotificationService.EXTRA_OPEN_SCREEN)
        }
    }
}

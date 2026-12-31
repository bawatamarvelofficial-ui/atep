package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.mutableStateOf
import com.example.data.CampusNotificationService
import com.example.ui.CampusSyncApp
import com.example.ui.SupabaseTestPanel
import com.example.ui.theme.CampusSyncTheme
import com.example.viewmodel.CampusSyncViewModel

class MainActivity : ComponentActivity() {
    private val pendingNotificationRoom = mutableStateOf<Pair<Long, String?>?>(null)
    private val campusSyncViewModel: CampusSyncViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleNotificationIntent(intent)
        enableEdgeToEdge()
        val useSupabaseTestPanel = false
        setContent {
            if ( useSupabaseTestPanel ) {
                SupabaseTestPanel(viewModel = campusSyncViewModel)
            } else {
                CampusSyncTheme {
                    CampusSyncApp(
                        vm = campusSyncViewModel,
                        pendingNotificationRoom = pendingNotificationRoom.value,
                        onConsumeNotificationRoute = { pendingNotificationRoom.value = null }
                    )
                }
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

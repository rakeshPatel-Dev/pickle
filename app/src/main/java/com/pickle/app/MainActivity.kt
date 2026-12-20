package com.pickle.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.pickle.app.notifications.NotificationHelper
import com.pickle.app.ui.PickleApp
import com.pickle.app.ui.theme.PickleTheme
import com.pickle.app.util.ActiveChat
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val openConversationId = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openConversationId.value = intent?.getStringExtra(NotificationHelper.EXTRA_CONVERSATION_ID)
        setContent {
            PickleTheme {
                PickleApp(
                    openConversationId = openConversationId.value,
                    onOpenHandled = { openConversationId.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(NotificationHelper.EXTRA_CONVERSATION_ID)?.let {
            openConversationId.value = it
        }
    }

    override fun onStart() {
        super.onStart()
        ActiveChat.appVisible = true
    }

    override fun onStop() {
        super.onStop()
        ActiveChat.appVisible = false
    }
}

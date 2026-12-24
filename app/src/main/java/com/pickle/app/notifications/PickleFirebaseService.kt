package com.pickle.app.notifications

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.pickle.app.data.AuthRepository
import com.pickle.app.util.ActiveChat
import com.pickle.app.util.AppPreferences
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class PickleFirebaseService : FirebaseMessagingService() {

    @Inject lateinit var authRepository: AuthRepository

    override fun onNewToken(token: String) {
        val userId = authRepository.currentUserId() ?: return
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            authRepository.saveDeviceToken(userId, token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val title = data["title"] ?: message.notification?.title ?: "Pickle"
        val body = data["body"] ?: message.notification?.body ?: return
        val conversationId = data["conversation_id"] ?: return
        if (ActiveChat.isViewing(conversationId)) return
        val myId = authRepository.currentUserId() ?: return
        if (AppPreferences.isConversationMuted(myId, conversationId)) return
        val id = data["id"] ?: (title + body).hashCode().toString()
        val isInvite = data["type"] == "invitation" || data["type"] == "response"
        if (isInvite) {
            NotificationHelper.showInvitation(this, id, title, body, conversationId)
        } else {
            NotificationHelper.showMessage(this, id, title, body, conversationId)
        }
    }
}

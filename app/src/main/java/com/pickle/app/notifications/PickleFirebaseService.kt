package com.pickle.app.notifications

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class PickleFirebaseService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val title = data["title"] ?: message.notification?.title ?: "Pickle 🥒"
        val body = data["body"] ?: message.notification?.body ?: return
        val conversationId = data["conversation_id"] ?: return
        val id = data["id"] ?: (title + body).hashCode().toString()
        val isInvite = data["type"] == "invitation" || data["type"] == "response"
        if (isInvite) {
            NotificationHelper.showInvitation(this, id, title, body, conversationId)
        } else {
            NotificationHelper.showMessage(this, id, title, body, conversationId)
        }
    }
}

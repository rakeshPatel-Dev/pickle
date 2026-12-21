package com.pickle.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.graphics.BitmapFactory
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.pickle.app.MainActivity
import com.pickle.app.R

object NotificationHelper {
    const val CHANNEL_MESSAGES = "pickle_messages"
    const val CHANNEL_INVITATIONS = "pickle_invitations"
    const val CHANNEL_SERVICE = "pickle_service"
    const val EXTRA_CONVERSATION_ID = "extra_conversation_id"
    const val SERVICE_NOTIFICATION_ID = 1001

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)

        val messages = NotificationChannel(
            CHANNEL_MESSAGES,
            "Messages",
            NotificationManager.IMPORTANCE_HIGH
        ).apply { description = "New messages from your Pickle friends" }

        val invitations = NotificationChannel(
            CHANNEL_INVITATIONS,
            "Meal plans",
            NotificationManager.IMPORTANCE_HIGH
        ).apply { description = "Meal invitations and responses" }

        val service = NotificationChannel(
            CHANNEL_SERVICE,
            "Pickle background",
            NotificationManager.IMPORTANCE_LOW
        ).apply { description = "Keeps Pickle listening for plans" }

        manager.createNotificationChannels(listOf(messages, invitations, service))
    }

    private fun largeIcon(context: Context) =
        BitmapFactory.decodeResource(context.resources, R.drawable.pickle_logo)

    private fun contentIntent(context: Context, conversationId: String?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (conversationId != null) putExtra(EXTRA_CONVERSATION_ID, conversationId)
        }
        return PendingIntent.getActivity(
            context,
            conversationId?.hashCode() ?: 0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showMessage(context: Context, messageId: String, title: String, body: String, conversationId: String) {
        val notification = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(largeIcon(context))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context, conversationId))
            .build()
        notifySafely(context, messageId.hashCode(), notification)
    }

    fun showInvitation(context: Context, invitationId: String, title: String, body: String, conversationId: String) {
        val notification = NotificationCompat.Builder(context, CHANNEL_INVITATIONS)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(largeIcon(context))
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context, conversationId))
            .build()
        notifySafely(context, invitationId.hashCode(), notification)
    }

    fun showResponse(context: Context, key: String, title: String, body: String, conversationId: String) {
        val notification = NotificationCompat.Builder(context, CHANNEL_INVITATIONS)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(largeIcon(context))
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context, conversationId))
            .build()
        notifySafely(context, key.hashCode(), notification)
    }

    fun serviceNotification(context: Context): android.app.Notification {
        val intent = Intent(context, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(largeIcon(context))
            .setContentTitle("Pickle is listening")
            .setContentText("Meal plans and messages will ping you here.")
            .setOngoing(true)
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun notifySafely(context: Context, id: Int, notification: android.app.Notification) {
        runCatching {
            NotificationManagerCompat.from(context).notify(id, notification)
        }
    }
}

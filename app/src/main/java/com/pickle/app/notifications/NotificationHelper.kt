package com.pickle.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.graphics.BitmapFactory
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.pickle.app.MainActivity
import com.pickle.app.R
import com.pickle.app.util.AppPreferences

object NotificationHelper {
    private val recent = java.util.concurrent.ConcurrentHashMap<String, Long>()

    // Versioned IDs so Android applies the sound to channels created by older installs.
    const val CHANNEL_MESSAGES = "pickle_messages_v3"
    const val CHANNEL_INVITATIONS = "pickle_invitations_v3"
    const val CHANNEL_SERVICE = "pickle_service"
    const val EXTRA_CONVERSATION_ID = "extra_conversation_id"
    const val SERVICE_NOTIFICATION_ID = 1001

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        val sound = Uri.parse("android.resource://${context.packageName}/${R.raw.pickle_notification}")
        val soundAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val messages = NotificationChannel(
            CHANNEL_MESSAGES,
            "Messages",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "New messages from your friends"
            setSound(sound, soundAttrs)
        }

        val invitations = NotificationChannel(
            CHANNEL_INVITATIONS,
            "Meal plans",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Meal invites and answers"
            setSound(sound, soundAttrs)
        }

        val service = NotificationChannel(
            CHANNEL_SERVICE,
            "Always on",
            NotificationManager.IMPORTANCE_LOW
        ).apply { description = "Keeps Pickle ready for meal plans" }

        manager.deleteNotificationChannel("pickle_messages")
        manager.deleteNotificationChannel("pickle_invitations")
        manager.deleteNotificationChannel("pickle_messages_v2")
        manager.deleteNotificationChannel("pickle_invitations_v2")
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
        if (!AppPreferences.allowMessageNotifications() || !isFresh(messageId)) return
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
        if (!AppPreferences.allowPlanNotifications() || !isFresh(invitationId)) return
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
        if (!AppPreferences.allowPlanNotifications() || !isFresh(key)) return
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
            .setContentTitle("Pickle is ready")
            .setContentText("Meal plans and messages will come through here.")
            .setOngoing(true)
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    // Realtime and FCM can both deliver the same event; only alert once.
    private fun isFresh(key: String): Boolean {
        val now = System.currentTimeMillis()
        recent.entries.removeIf { now - it.value > 10_000 }
        return recent.put(key, now) == null
    }

    private fun notifySafely(context: Context, id: Int, notification: android.app.Notification) {
        runCatching {
            NotificationManagerCompat.from(context).notify(id, notification)
        }
    }
}

package com.pickle.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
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
    private val threads = HashMap<String, ThreadState>()

    // Versioned IDs so Android applies the sound to channels created by older installs.
    const val CHANNEL_MESSAGES = "pickle_messages_v5"
    const val CHANNEL_INVITATIONS = "pickle_invitations_v5"
    const val CHANNEL_SERVICE = "pickle_service"
    const val EXTRA_CONVERSATION_ID = "extra_conversation_id"
    const val SERVICE_NOTIFICATION_ID = 1001

    private data class ThreadState(
        val title: String,
        val lines: List<String>,
        val latestTimestamp: Long
    )

    private fun soundUri(context: Context): Uri =
        Uri.parse("android.resource://${context.packageName}/${R.raw.pickle_notification}")

    private fun soundAttributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        val sound = soundUri(context)
        val soundAttrs = soundAttributes()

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
        manager.deleteNotificationChannel("pickle_messages_v3")
        manager.deleteNotificationChannel("pickle_invitations_v3")
        manager.deleteNotificationChannel("pickle_messages_v4")
        manager.deleteNotificationChannel("pickle_invitations_v4")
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

    private fun dismissIntent(context: Context, conversationId: String): PendingIntent {
        val intent = Intent(context, PickleNotificationDismissReceiver::class.java).apply {
            putExtra(EXTRA_CONVERSATION_ID, conversationId)
        }
        return PendingIntent.getBroadcast(
            context,
            conversationId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun messageNotificationId(conversationId: String): Int =
        2000 + (conversationId.hashCode() and 0x7fffffff) % 100000

    fun showMessage(
        context: Context,
        messageId: String,
        title: String,
        body: String,
        conversationId: String,
        timestampMillis: Long = System.currentTimeMillis()
    ) {
        if (!AppPreferences.allowMessageNotifications() || !isFresh(messageId)) return
        val state = synchronized(threads) {
            val previous = threads[conversationId]
            val lines = ((previous?.lines ?: emptyList()) + body).takeLast(8)
            val latest = maxOf(previous?.latestTimestamp ?: timestampMillis, timestampMillis)
            ThreadState(title, lines, latest).also { threads[conversationId] = it }
        }
        val style = NotificationCompat.InboxStyle()
            .setBigContentTitle(state.title)
        state.lines.forEach { style.addLine(it) }
        if (state.lines.size > 6) style.setSummaryText("${state.lines.size} new messages")

        val notification = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(largeIcon(context))
            .setContentTitle(state.title)
            .setContentText(state.lines.last())
            .setStyle(style)
            .setWhen(state.latestTimestamp)
            .setShowWhen(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSound(soundUri(context))
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context, conversationId))
            .setDeleteIntent(dismissIntent(context, conversationId))
            .build()
        notifySafely(context, messageNotificationId(conversationId), notification)
    }

    fun clearConversation(conversationId: String) {
        synchronized(threads) { threads.remove(conversationId) }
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

class PickleNotificationDismissReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val conversationId = intent.getStringExtra(NotificationHelper.EXTRA_CONVERSATION_ID) ?: return
        NotificationHelper.clearConversation(conversationId)
    }
}

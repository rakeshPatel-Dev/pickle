package com.pickle.app.notifications

import android.app.Service
import android.content.Intent
import android.os.IBinder
import com.google.firebase.messaging.FirebaseMessaging
import com.pickle.app.data.AuthRepository
import com.pickle.app.data.ChatRepository
import com.pickle.app.data.Conversation
import com.pickle.app.data.ConversationMember
import com.pickle.app.data.InvitationResponse
import com.pickle.app.data.MealInvitation
import com.pickle.app.data.Message
import com.pickle.app.util.ActiveChat
import com.pickle.app.util.AppPreferences
import com.pickle.app.util.parseTimestamp
import dagger.hilt.android.AndroidEntryPoint
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.decodeOldRecordOrNull
import io.github.jan.supabase.realtime.decodeRecordOrNull
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

@AndroidEntryPoint
class PickleRealtimeService : Service() {

    @Inject lateinit var supabase: SupabaseClient
    @Inject lateinit var authRepository: AuthRepository
    @Inject lateinit var chatRepository: ChatRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var channelId: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        NotificationHelper.createChannels(this)
        startForeground(NotificationHelper.SERVICE_NOTIFICATION_ID, NotificationHelper.serviceNotification(this))
        val myId = authRepository.currentUserId()
        if (myId == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (channelId != null) return START_STICKY
        channelId = "pickle-notify-$myId-${System.nanoTime()}"
        scope.launch { listen(myId) }
        return START_STICKY
    }

    private suspend fun listen(myId: String) {
        runCatching { supabase.auth.awaitInitialization() }
        val profiles = (
            runCatching { authRepository.fetchProfiles() }.getOrDefault(emptyList()) +
                runCatching { authRepository.fetchDeletedProfiles() }.getOrDefault(emptyList())
            ).associateBy { it.id }
        val conversations = runCatching { chatRepository.fetchConversationsFor(myId) }
            .getOrDefault(emptyList())
            .associateBy { it.id }
            .toMutableMap()
        runCatching {
            chatRepository.fetchMembershipsFor(myId).forEach {
                AppPreferences.setConversationMuted(myId, it.conversationId, it.muted)
            }
        }
        val myInvitations = runCatching { chatRepository.fetchInvitationsBySender(myId) }
            .getOrDefault(emptyList())
            .associate { it.id to (it.conversationId to it.mealType) }
            .toMutableMap()
        fun nameOf(userId: String): String = profiles[userId]?.displayName ?: "Someone"
        suspend fun conversationFor(conversationId: String): Conversation? =
            conversations[conversationId] ?: runCatching {
                chatRepository.fetchConversation(conversationId)
            }.getOrNull()?.also { conversations[conversationId] = it }

        runCatching {
            val token = FirebaseMessaging.getInstance().token.await()
            authRepository.saveDeviceToken(myId, token)
        }

        val channel = supabase.channel(channelId!!)
        val messageFlow = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = "messages" }
        val invitationFlow = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = "meal_invitations" }
        val responseFlow = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = "invitation_responses" }
        val memberFlow = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = "conversation_members" }

        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            messageFlow.collect { action ->
                when (action) {
                    is PostgresAction.Insert -> {
                        val msg = action.decodeRecordOrNull<Message>() ?: return@collect
                        if (msg.senderId == myId) return@collect
                        if (AppPreferences.isConversationMuted(myId, msg.conversationId)) return@collect
                        if (ActiveChat.isViewing(msg.conversationId)) {
                            NotificationHelper.clearConversation(this@PickleRealtimeService, msg.conversationId)
                            return@collect
                        }
                        val conversation = conversationFor(msg.conversationId)
                        val senderName = nameOf(msg.senderId)
                        val isGroup = conversation?.type == "group"
                        val title = if (isGroup) conversation?.name ?: "Group" else senderName
                        val body = if (isGroup) "$senderName: ${msg.body}" else msg.body
                        NotificationHelper.showMessage(
                            this@PickleRealtimeService,
                            msg.id,
                            title,
                            body,
                            msg.conversationId,
                            parseTimestamp(msg.createdAt).takeIf { it > 0L } ?: System.currentTimeMillis()
                        )
                    }
                    is PostgresAction.Update -> {
                        val msg = action.decodeRecordOrNull<Message>() ?: return@collect
                        if (msg.senderId == myId) return@collect
                        if (ActiveChat.isViewing(msg.conversationId)) {
                            NotificationHelper.clearConversation(this@PickleRealtimeService, msg.conversationId)
                            return@collect
                        }
                        if (msg.deletedAt != null) {
                            NotificationHelper.removeMessage(
                                this@PickleRealtimeService,
                                msg.id,
                                msg.conversationId
                            )
                            return@collect
                        }
                        if (msg.editedAt == null) return@collect
                        if (AppPreferences.isConversationMuted(myId, msg.conversationId)) return@collect
                        val conversation = conversationFor(msg.conversationId)
                        val senderName = nameOf(msg.senderId)
                        val isGroup = conversation?.type == "group"
                        val title = if (isGroup) conversation?.name ?: "Group" else senderName
                        val body = if (isGroup) "$senderName: ${msg.body}" else msg.body
                        NotificationHelper.updateMessage(
                            this@PickleRealtimeService,
                            msg.id,
                            title,
                            body,
                            msg.conversationId,
                            parseTimestamp(msg.editedAt).takeIf { it > 0L } ?: System.currentTimeMillis()
                        )
                    }
                    is PostgresAction.Delete -> {
                        val msg = action.decodeOldRecordOrNull<Message>() ?: return@collect
                        if (msg.senderId == myId) return@collect
                        NotificationHelper.removeMessage(
                            this@PickleRealtimeService,
                            msg.id,
                            msg.conversationId
                        )
                    }
                    else -> Unit
                }
            }
        }
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            invitationFlow.collect { action ->
                val inv = (action as? PostgresAction.Insert)?.decodeRecordOrNull<MealInvitation>() ?: return@collect
                if (inv.senderId == myId) {
                    myInvitations[inv.id] = inv.conversationId to inv.mealType
                    return@collect
                }
                if (ActiveChat.isViewing(inv.conversationId)) return@collect
                if (AppPreferences.isConversationMuted(myId, inv.conversationId)) return@collect
                NotificationHelper.showInvitation(
                    this@PickleRealtimeService,
                    inv.id,
                    nameOf(inv.senderId),
                    "is up for ${inv.mealType}. Tap to join.",
                    inv.conversationId
                )
            }
        }
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            responseFlow.collect { action ->
                val resp = when (action) {
                    is PostgresAction.Insert -> action.decodeRecordOrNull<InvitationResponse>()
                    is PostgresAction.Update -> action.decodeRecordOrNull<InvitationResponse>()
                    else -> null
                } ?: return@collect
                if (resp.userId == myId) return@collect
                val (conversationId, mealType) = myInvitations[resp.invitationId] ?: return@collect
                if (ActiveChat.isViewing(conversationId)) return@collect
                if (AppPreferences.isConversationMuted(myId, conversationId)) return@collect
                val label = responseLabel(resp.response)
                NotificationHelper.showResponse(
                    this@PickleRealtimeService,
                    "${resp.invitationId}-${resp.userId}",
                    "Your $mealType plan",
                    "${nameOf(resp.userId)} is $label",
                    conversationId
                )
            }
        }
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            memberFlow.collect { action ->
                val member = when (action) {
                    is PostgresAction.Insert -> action.decodeRecordOrNull<ConversationMember>()
                    is PostgresAction.Update -> action.decodeRecordOrNull<ConversationMember>()
                    is PostgresAction.Delete -> action.decodeOldRecordOrNull<ConversationMember>()
                    else -> null
                } ?: return@collect
                if (member.userId != myId) return@collect
                AppPreferences.setConversationMuted(
                    myId,
                    member.conversationId,
                    action !is PostgresAction.Delete && member.muted
                )
            }
        }
        channel.subscribe(blockUntilSubscribed = true)
    }

    override fun onDestroy() {
        // scope is cancelled below; removal needs its own scope to actually run.
        channelId?.let { id ->
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching { supabase.realtime.removeChannel(supabase.channel(id)) }
            }
        }
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        fun responseLabel(response: String): String = when (response) {
            "going" -> "going"
            "maybe" -> "a maybe"
            "not_going" -> "not going"
            "wait_for_me" -> "coming soon"
            else -> response
        }
    }
}

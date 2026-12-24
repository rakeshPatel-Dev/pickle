package com.pickle.app.ui.chat

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pickle.app.data.AuthRepository
import com.pickle.app.data.ChatRepository
import com.pickle.app.data.Conversation
import com.pickle.app.data.InvitationResponse
import com.pickle.app.data.MealInvitation
import com.pickle.app.data.Message
import com.pickle.app.data.Profile
import com.pickle.app.data.ReadReceiptEvent
import com.pickle.app.data.TypingEvent
import com.pickle.app.data.local.ChatCache
import com.pickle.app.data.local.OfflineCache
import com.pickle.app.data.local.OutboxManager
import com.pickle.app.util.ActiveChat
import com.pickle.app.util.AppPreferences
import com.pickle.app.util.PresenceManager
import com.pickle.app.util.friendlyError
import com.pickle.app.util.isOfflineError
import com.pickle.app.util.isWithinEditWindow
import com.pickle.app.util.mergeMessages
import com.pickle.app.util.parseTimestamp
import com.pickle.app.util.SendSound
import com.pickle.app.util.TypingSound
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.broadcast
import io.github.jan.supabase.realtime.broadcastFlow
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.decodeRecordOrNull
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID
import javax.inject.Inject

private const val TYPING_THROTTLE_MS = 2_000L

data class ChatUiState(
    val loading: Boolean = true,
    val conversation: Conversation? = null,
    val members: List<Profile> = emptyList(),
    val profiles: Map<String, Profile> = emptyMap(),
    val allProfiles: List<Profile> = emptyList(),
    val messages: List<Message> = emptyList(),
    val invitations: List<MealInvitation> = emptyList(),
    val responses: Map<String, List<InvitationResponse>> = emptyMap(),
    val typing: Map<String, Long> = emptyMap(),
    val readAt: Map<String, Long> = emptyMap(),
    val myId: String? = null,
    val sending: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val chatRepository: ChatRepository,
    private val supabase: SupabaseClient,
    private val offlineCache: OfflineCache,
    private val outbox: OutboxManager,
    private val sendSound: SendSound,
    private val typingSound: TypingSound,
    presenceManager: PresenceManager
) : ViewModel() {

    val conversationId: String = savedStateHandle.get<String>("conversationId") ?: ""
    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private fun initialState(): ChatUiState {
        val expectedId = authRepository.currentUserId() ?: AppPreferences.lastUserId
        val cached = expectedId?.let { id ->
            offlineCache.peekChat(conversationId)?.takeIf { it.userId == id }
        } ?: return ChatUiState(myId = authRepository.currentUserId())
        return ChatUiState(
            loading = false,
            myId = expectedId,
            conversation = cached.conversation,
            members = cached.members,
            profiles = (cached.profiles + cached.deletedProfiles).associateBy { it.id },
            allProfiles = cached.profiles,
            messages = cached.messages.filter { it.deletedAt == null }.sortedBy { it.createdAt },
            invitations = cached.invitations,
            responses = cached.responses.groupBy { r -> r.invitationId }
        )
    }
    val onlineUsers: StateFlow<Set<String>> = presenceManager.onlineUsers
    private var channelId: String? = null
    private var realtimeChannel: RealtimeChannel? = null
    private var typingSentAt = 0L
    private var typingWasSent = false
    private val deletedMessageIds = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            loadCachedChat()
            var started = false
            authRepository.sessionStatus.collect { status ->
                if (status is SessionStatus.Authenticated && !started) {
                    started = true
                    listenRealtime()
                    load()
                }
            }
        }
    }

    private suspend fun loadCachedChat() {
        val expectedId = authRepository.currentUserId() ?: AppPreferences.lastUserId ?: return
        val cached = offlineCache.loadChat(conversationId)?.takeIf { it.userId == expectedId } ?: return
        val pending = outbox.pendingFor(conversationId)
        val messages = (cached.messages.filter { it.deletedAt == null && it.id !in deletedMessageIds } + pending)
            .distinctBy { it.id }
            .sortedBy { it.createdAt }
        _state.update { s ->
            if (!s.loading) {
                val merged = (s.messages + pending).distinctBy { it.id }.sortedBy { it.createdAt }
                if (merged == s.messages) s else s.copy(messages = merged)
            } else s.copy(
                loading = false,
                myId = expectedId,
                conversation = cached.conversation,
                members = cached.members,
                profiles = (cached.profiles + cached.deletedProfiles).associateBy { p -> p.id },
                allProfiles = cached.profiles,
                messages = messages,
                invitations = cached.invitations,
                responses = cached.responses.groupBy { r -> r.invitationId }
            )
        }
    }

    fun load() {
        val myId = authRepository.currentUserId() ?: return
        viewModelScope.launch {
            runCatching { outbox.flush() }
            runCatching {
                val conversation = chatRepository.fetchConversation(conversationId)
                val allProfiles = authRepository.fetchProfiles()
                val deletedProfiles = runCatching { authRepository.fetchDeletedProfiles() }
                    .getOrDefault(emptyList())
                val profileMap = (allProfiles + deletedProfiles).associateBy { it.id }
                val memberRows = chatRepository.fetchMembers(listOf(conversationId))
                val members = memberRows.mapNotNull { profileMap[it.userId] }
                val readAt = memberRows.associate { it.userId to parseTimestamp(it.lastReadAt) }
                val messages = chatRepository.fetchMessages(conversationId)
                val pending = outbox.pendingFor(conversationId)
                val existing = _state.value.messages
                    .filter { it.deletedAt == null && it.id !in deletedMessageIds && !it.id.startsWith("local-") }
                val allMessages = mergeMessages(
                    server = messages.filter { it.deletedAt == null && it.id !in deletedMessageIds },
                    existing = existing,
                    pending = pending
                )
                val freshInvitations = chatRepository.fetchInvitations(conversationId)
                val invitations = (freshInvitations + _state.value.invitations)
                    .distinctBy { it.id }
                val freshResponses = chatRepository.fetchResponses(freshInvitations.map { it.id })
                    .groupBy { it.invitationId }
                val responses = _state.value.responses + freshResponses
                _state.update {
                    it.copy(
                        loading = false,
                        myId = myId,
                        conversation = conversation,
                        members = members,
                        readAt = readAt,
                        profiles = profileMap,
                        allProfiles = allProfiles,
                        messages = allMessages,
                        invitations = invitations,
                        responses = responses,
                        error = null
                    )
                }
                offlineCache.saveChat(
                    conversationId,
                    ChatCache(
                        userId = myId,
                        conversation = conversation,
                        members = members,
                        profiles = allProfiles,
                        messages = allMessages,
                        invitations = invitations,
                        responses = responses.values.flatten(),
                        deletedProfiles = deletedProfiles
                    )
                )
                markReadAndBroadcast()
            }.onFailure { e ->
                _state.update {
                    it.copy(
                        loading = false,
                        myId = myId,
                        error = if (isOfflineError(e)) null else friendlyError(e, "Could not load chat")
                    )
                }
            }
        }
    }

    fun sendMessage(body: String, replyToId: String? = null) {
        val myId = _state.value.myId ?: return
        val text = body.trim()
        if (text.isEmpty()) return
        if (text.length > 4000) {
            _state.update { it.copy(error = "Message is too long.") }
            return
        }
        val localId = "local-${UUID.randomUUID()}"
        val createdAt = OffsetDateTime.now(ZoneOffset.UTC).toString()
        val pendingMessage = Message(
            id = localId,
            conversationId = conversationId,
            senderId = myId,
            body = text,
            createdAt = createdAt,
            replyToId = replyToId
        )
        _state.update { s ->
            s.copy(messages = (s.messages + pendingMessage).sortedBy { it.createdAt })
        }
        setTyping(false)
        viewModelScope.launch {
            runCatching { chatRepository.sendMessage(conversationId, myId, text, replyToId) }
                .onSuccess { msg ->
                    sendSound.play()
                    _state.update { s ->
                        s.copy(
                            messages = (s.messages.filterNot { it.id == localId || it.id == msg.id } + msg)
                                .sortedBy { it.createdAt }
                        )
                    }
                }
                .onFailure { e ->
                    outbox.enqueue(localId, conversationId, myId, text, replyToId, createdAt)
                    _state.update {
                        it.copy(
                            error = if (isOfflineError(e))
                                "Message saved. It will send when you're back online."
                            else friendlyError(e, "Message failed to send")
                        )
                    }
                }
        }
    }

    fun startTypingSound() = typingSound.start()

    fun stopTypingSound() = typingSound.stop()

    fun setTyping(typing: Boolean) {
        val myId = _state.value.myId ?: return
        val channel = realtimeChannel ?: return
        val now = System.currentTimeMillis()
        if (typing) {
            // At most one broadcast per throttle window while the text keeps changing.
            if (now - typingSentAt < TYPING_THROTTLE_MS) return
            typingSentAt = now
            typingWasSent = true
        } else {
            if (!typingWasSent) return
            typingWasSent = false
        }
        viewModelScope.launch {
            runCatching { channel.broadcast("typing", TypingEvent(myId, typing)) }
        }
    }

    fun editMessage(messageId: String, body: String) {
        if (messageId.startsWith("local-")) return
        val text = body.trim()
        if (text.isEmpty()) return
        val original = _state.value.messages.firstOrNull { it.id == messageId } ?: return
        val sentAt = parseTimestamp(original.createdAt)
        if (!isWithinEditWindow(sentAt, System.currentTimeMillis())) {
            _state.update { it.copy(error = "Too late to edit — messages can be changed for 2 minutes.") }
            return
        }
        val editedAt = OffsetDateTime.now(ZoneOffset.UTC).toString()
        _state.update { s ->
            s.copy(messages = s.messages.map {
                if (it.id == messageId) it.copy(body = text, editedAt = editedAt) else it
            })
        }
        viewModelScope.launch {
            runCatching { chatRepository.editMessage(messageId, text) }
                .onSuccess { upsertMessage(it) }
                .onFailure { e ->
                    upsertMessage(original)
                    _state.update { it.copy(error = friendlyError(e, "Could not edit message")) }
                }
        }
    }

    fun deleteMessage(messageId: String) {
        if (messageId.startsWith("local-")) return
        val original = _state.value.messages.firstOrNull { it.id == messageId } ?: return
        deletedMessageIds += messageId
        _state.update { s ->
            s.copy(messages = s.messages.filterNot { it.id == messageId })
        }
        viewModelScope.launch {
            runCatching { chatRepository.deleteMessage(messageId) }
                .onSuccess { upsertMessage(it) }
                .onFailure { e ->
                    deletedMessageIds -= messageId
                    upsertMessage(original)
                    _state.update { it.copy(error = friendlyError(e, "Could not delete message")) }
                }
        }
    }

    fun sendInvitation(mealType: String) {
        val myId = _state.value.myId ?: return
        if (_state.value.sending) return
        val localId = "local-inv-${UUID.randomUUID()}"
        val now = OffsetDateTime.now(ZoneOffset.UTC)
        val optimistic = MealInvitation(
            id = localId,
            conversationId = conversationId,
            senderId = myId,
            mealType = mealType,
            scheduledFor = null,
            expiresAt = now.plusMinutes(15).toString(),
            createdAt = now.toString()
        )
        addInvitation(optimistic)
        _state.update { it.copy(sending = true) }
        viewModelScope.launch {
            runCatching { chatRepository.sendInvitation(conversationId, myId, mealType) }
                .onSuccess { inv ->
                    _state.update { s ->
                        s.copy(
                            invitations = (s.invitations.filterNot { it.id == localId || it.id == inv.id } + inv)
                                .sortedBy { it.createdAt },
                            sending = false
                        )
                    }
                }
                .onFailure { e ->
                    _state.update { s ->
                        s.copy(
                            invitations = s.invitations.filterNot { it.id == localId },
                            sending = false,
                            error = friendlyError(e, "Invite failed to send")
                        )
                    }
                }
        }
    }

    fun closeInvitation(invitationId: String) {
        if (invitationId.startsWith("local-")) return
        val original = _state.value.invitations.firstOrNull { it.id == invitationId } ?: return
        upsertInvitation(original.copy(expiresAt = OffsetDateTime.now(ZoneOffset.UTC).toString()))
        viewModelScope.launch {
            runCatching { chatRepository.closeInvitation(invitationId) }
                .onFailure { e ->
                    upsertInvitation(original)
                    _state.update { it.copy(error = friendlyError(e, "Could not close invitation")) }
                }
        }
    }

    fun respond(invitationId: String, response: String) {
        val myId = _state.value.myId ?: return
        val previous = _state.value.responses[invitationId]
            ?.firstOrNull { it.userId == myId }
        upsertResponse(
            InvitationResponse(
                invitationId = invitationId,
                userId = myId,
                response = response,
                updatedAt = OffsetDateTime.now(ZoneOffset.UTC).toString()
            )
        )
        viewModelScope.launch {
            runCatching { chatRepository.respond(invitationId, myId, response) }
                .onSuccess { upsertResponse(it) }
                .onFailure { e ->
                    _state.update { s ->
                        val remaining = s.responses[invitationId].orEmpty()
                            .filterNot { it.userId == myId }
                        val restored = if (previous != null) remaining + previous else remaining
                        s.copy(
                            responses = if (restored.isEmpty()) s.responses - invitationId
                            else s.responses + (invitationId to restored),
                            error = friendlyError(e, "Could not save your reply")
                        )
                    }
                }
        }
    }

    fun addMember(userId: String) {
        val profile = _state.value.allProfiles.firstOrNull { it.id == userId }
        if (profile != null) {
            _state.update { s ->
                s.copy(members = (s.members + profile).distinctBy { it.id })
            }
        }
        viewModelScope.launch {
            runCatching {
                chatRepository.addGroupMember(conversationId, userId)
                refreshMembers()
            }.onFailure { e ->
                if (profile != null) {
                    _state.update { s -> s.copy(members = s.members.filterNot { it.id == userId }) }
                }
                _state.update { it.copy(error = friendlyError(e, "Could not add member")) }
            }
        }
    }

    fun removeMember(userId: String) {
        val removed = _state.value.members.firstOrNull { it.id == userId }
        _state.update { s -> s.copy(members = s.members.filterNot { it.id == userId }) }
        viewModelScope.launch {
            runCatching {
                chatRepository.removeGroupMember(conversationId, userId)
                refreshMembers()
            }.onFailure { e ->
                if (removed != null) {
                    _state.update { s ->
                        s.copy(members = (s.members + removed).sortedBy { it.displayName })
                    }
                }
                _state.update { it.copy(error = friendlyError(e, "Could not remove member")) }
            }
        }
    }

    fun renameGroup(name: String) {
        if (name.isBlank()) return
        val trimmed = name.trim()
        val previous = _state.value.conversation
        _state.update { it.copy(conversation = it.conversation?.copy(name = trimmed)) }
        viewModelScope.launch {
            runCatching { chatRepository.renameGroup(conversationId, trimmed) }
                .onFailure { e ->
                    _state.update {
                        it.copy(
                            conversation = previous ?: it.conversation,
                            error = friendlyError(e, "Could not rename group")
                        )
                    }
                }
        }
    }

    fun leaveGroup(onDone: () -> Unit) {
        val myId = _state.value.myId ?: return
        viewModelScope.launch {
            runCatching { chatRepository.removeGroupMember(conversationId, myId) }
                .onSuccess { onDone() }
                .onFailure { e -> _state.update { it.copy(error = friendlyError(e, "Could not leave group")) } }
        }
    }

    fun clearError() = _state.update { it.copy(error = null) }

    private suspend fun markReadAndBroadcast() {
        val myId = authRepository.currentUserId() ?: return
        runCatching { chatRepository.markConversationRead(conversationId) }
        val now = System.currentTimeMillis()
        _state.update { s ->
            s.copy(readAt = s.readAt + (myId to maxOf(s.readAt[myId] ?: 0L, now)))
        }
        runCatching { realtimeChannel?.broadcast("read", ReadReceiptEvent(myId, now)) }
    }

    private suspend fun refreshMembers() {
        val allProfiles = authRepository.fetchProfiles()
        val deletedProfiles = runCatching { authRepository.fetchDeletedProfiles() }
            .getOrDefault(emptyList())
        val profileMap = (allProfiles + deletedProfiles).associateBy { it.id }
        val memberRows = chatRepository.fetchMembers(listOf(conversationId))
        val members = memberRows.mapNotNull { profileMap[it.userId] }
        val readAt = memberRows.associate { it.userId to parseTimestamp(it.lastReadAt) }
        _state.update {
            it.copy(allProfiles = allProfiles, profiles = profileMap, members = members, readAt = readAt)
        }
    }

    private fun addMessage(msg: Message) = upsertMessage(msg)

    private fun upsertMessage(msg: Message) {
        if (msg.deletedAt != null) deletedMessageIds += msg.id
        _state.update { s ->
            if (msg.deletedAt != null) {
                return@update s.copy(messages = s.messages.filterNot { it.id == msg.id })
            }
            val exists = s.messages.any { it.id == msg.id }
            val updated = if (exists) s.messages.map { if (it.id == msg.id) msg else it }
            else s.messages + msg
            s.copy(messages = updated.sortedBy { it.createdAt })
        }
    }

    private fun addInvitation(inv: MealInvitation) = upsertInvitation(inv)

    private fun upsertInvitation(inv: MealInvitation) {
        _state.update { s ->
            val updated = if (s.invitations.any { it.id == inv.id }) {
                s.invitations.map { if (it.id == inv.id) inv else it }
            } else {
                s.invitations + inv
            }
            s.copy(invitations = updated.sortedBy { it.createdAt })
        }
    }

    private fun upsertResponse(resp: InvitationResponse) {
        _state.update { s ->
            val updated = s.responses[resp.invitationId].orEmpty()
                .filterNot { it.userId == resp.userId } + resp
            s.copy(responses = s.responses + (resp.invitationId to updated))
        }
    }

    private fun listenRealtime() {
        val myId = authRepository.currentUserId() ?: return
        // Shared topic: every member of this conversation joins it, so Broadcast reaches them.
        channelId = "conversation:$conversationId"
        viewModelScope.launch {
            runCatching {
                // The topic is shared across members; remove this device's stale subscription so
                // postgresChangeFlow can be registered again on a fresh channel.
                supabase.realtime.subscriptions["realtime:${channelId!!}"]?.let { existing ->
                    runCatching { supabase.realtime.removeChannel(existing) }
                }
                val channel = supabase.channel(channelId!!) {
                    isPrivate = true
                    broadcast { }
                }
                realtimeChannel = channel
                val typingEvents = channel.broadcastFlow<TypingEvent>("typing")
                val readEvents = channel.broadcastFlow<ReadReceiptEvent>("read")
                val messages = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                    table = "messages"
                    filter("conversation_id", io.github.jan.supabase.postgrest.query.filter.FilterOperator.EQ, conversationId)
                }
                val invitations = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                    table = "meal_invitations"
                    filter("conversation_id", io.github.jan.supabase.postgrest.query.filter.FilterOperator.EQ, conversationId)
                }
                val responses = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = "invitation_responses" }
                val members = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                    table = "conversation_members"
                    filter("conversation_id", io.github.jan.supabase.postgrest.query.filter.FilterOperator.EQ, conversationId)
                }
                val conversations = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                    table = "conversations"
                    filter("id", io.github.jan.supabase.postgrest.query.filter.FilterOperator.EQ, conversationId)
                }

                coroutineScope {
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        messages.collect { action ->
                            val msg = when (action) {
                                is PostgresAction.Insert -> action.decodeRecordOrNull<Message>()
                                is PostgresAction.Update -> action.decodeRecordOrNull<Message>()
                                else -> null
                            } ?: return@collect
                            upsertMessage(msg)
                            if (action is PostgresAction.Insert && msg.senderId != myId &&
                                ActiveChat.isViewing(conversationId)
                            ) {
                                markReadAndBroadcast()
                            }
                        }
                    }
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        invitations.collect { action ->
                            val inv = when (action) {
                                is PostgresAction.Insert -> action.decodeRecordOrNull<MealInvitation>()
                                is PostgresAction.Update -> action.decodeRecordOrNull<MealInvitation>()
                                else -> null
                            } ?: return@collect
                            addInvitation(inv)
                        }
                    }
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        responses.collect { action ->
                            val resp = when (action) {
                                is PostgresAction.Insert -> action.decodeRecordOrNull<InvitationResponse>()
                                is PostgresAction.Update -> action.decodeRecordOrNull<InvitationResponse>()
                                else -> null
                            } ?: return@collect
                            if (_state.value.invitations.any { it.id == resp.invitationId }) upsertResponse(resp)
                        }
                    }
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        members.collect { refreshMembers() }
                    }
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        conversations.collect { action ->
                            val conv = when (action) {
                                is PostgresAction.Update -> action.decodeRecordOrNull<Conversation>()
                                else -> null
                            }
                            if (conv != null) _state.update { it.copy(conversation = conv) }
                        }
                    }
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        typingEvents.collect { ev ->
                            if (ev.userId == myId) return@collect
                            _state.update { s ->
                                if (ev.typing) {
                                    s.copy(typing = s.typing + (ev.userId to System.currentTimeMillis()))
                                } else {
                                    s.copy(typing = s.typing - ev.userId)
                                }
                            }
                        }
                    }
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        readEvents.collect { ev ->
                            if (ev.userId == myId) return@collect
                            _state.update { s ->
                                s.copy(readAt = s.readAt + (ev.userId to maxOf(s.readAt[ev.userId] ?: 0L, ev.readAt)))
                            }
                            runCatching { refreshMembers() }
                        }
                    }
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        var joinedOnce = false
                        channel.status.collect { status ->
                            if (status == RealtimeChannel.Status.SUBSCRIBED) {
                                // Reconnected: refetch anything the socket missed while it was down.
                                if (joinedOnce) load()
                                else markReadAndBroadcast()
                                joinedOnce = true
                            }
                        }
                    }
                    if (channel.status.value != RealtimeChannel.Status.SUBSCRIBED) {
                        channel.subscribe(blockUntilSubscribed = true)
                    }
                }
            }
        }
    }

    override fun onCleared() {
        // The channel stays subscribed for the process: Realtime reuses channels by topic, so
        // removing it here races with reopening the same chat. Its flow callbacks are dropped
        // when viewModelScope cancels, and logout clears all channels.
        realtimeChannel = null
        typingSound.stop()
        super.onCleared()
    }
}

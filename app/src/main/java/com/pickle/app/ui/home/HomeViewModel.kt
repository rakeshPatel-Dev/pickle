package com.pickle.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pickle.app.data.AuthRepository
import com.pickle.app.data.ChatRepository
import com.pickle.app.data.Conversation
import com.pickle.app.data.Profile
import com.pickle.app.data.local.HomeCache
import com.pickle.app.data.local.OfflineCache
import com.pickle.app.data.local.OutboxManager
import com.pickle.app.util.friendlyError
import com.pickle.app.util.isOfflineError
import com.pickle.app.util.parseTimestamp
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable
data class ConversationSummary(
    val conversation: Conversation,
    val title: String,
    val preview: String,
    val lastTimestamp: Long,
    val memberCount: Int,
    val isGroup: Boolean,
    val unreadCount: Int = 0
)

data class HomeUiState(
    val loading: Boolean = true,
    val profile: Profile? = null,
    val friends: List<Profile> = emptyList(),
    val summaries: List<ConversationSummary> = emptyList(),
    val error: String? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val chatRepository: ChatRepository,
    private val supabase: SupabaseClient,
    private val offlineCache: OfflineCache,
    private val outbox: OutboxManager
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()
    private var channelId: String? = null

    init {
        reload()
        listenRealtime()
    }

    fun reload() {
        val myId = authRepository.currentUserId() ?: return
        viewModelScope.launch {
            outbox.flush()
            runCatching {
                val profile = authRepository.fetchProfile(myId)
                val profiles = authRepository.fetchProfiles()
                val profileMap = profiles.associateBy { it.id }
                val conversations = chatRepository.fetchConversationsFor(myId)
                val members = chatRepository.fetchMembers(conversations.map { it.id }).groupBy { it.conversationId }

                val summaries = conversations.map { conv ->
                    val memberIds = members[conv.id].orEmpty().map { it.userId }
                    val myMembership = members[conv.id].orEmpty().firstOrNull { it.userId == myId }
                    val other = if (conv.type == "direct") {
                        memberIds.firstOrNull { it != myId }?.let { profileMap[it] }
                    } else null
                    val title = if (conv.type == "group") conv.name ?: "Group" else other?.displayName ?: "Chat"
                    val unreadCount = runCatching {
                        chatRepository.fetchUnreadCount(conv.id, myId, myMembership?.lastReadAt.orEmpty())
                    }.getOrDefault(0)
                    val latestMessage = chatRepository.fetchLatestMessage(conv.id)
                    val latestInvitation = chatRepository.fetchLatestInvitation(conv.id)
                    val msgTs = parseTimestamp(latestMessage?.createdAt)
                    val invTs = parseTimestamp(latestInvitation?.createdAt)

                    val preview: String
                    val ts: Long
                    if (latestInvitation != null && invTs >= msgTs) {
                        val who = if (latestInvitation.senderId == myId) "You" else
                            profileMap[latestInvitation.senderId]?.displayName ?: "Someone"
                        preview = "$who asked for ${latestInvitation.mealType}"
                        ts = invTs
                    } else if (latestMessage != null) {
                        preview = when {
                            latestMessage.deletedAt != null -> "This message was deleted"
                            latestMessage.senderId == myId -> "You: ${latestMessage.body}"
                            conv.type == "group" ->
                                "${profileMap[latestMessage.senderId]?.displayName ?: "Someone"}: ${latestMessage.body}"
                            else -> latestMessage.body
                        }
                        ts = msgTs
                    } else {
                        preview = "Say hi"
                        ts = parseTimestamp(conv.createdAt)
                    }

                    ConversationSummary(
                        conversation = conv,
                        title = title,
                        preview = preview,
                        lastTimestamp = ts,
                        memberCount = memberIds.size,
                        isGroup = conv.type == "group",
                        unreadCount = unreadCount
                    )
                }.sortedByDescending { it.lastTimestamp }

                authRepository.touchLastActive(myId)
                val friends = profiles.filter { p -> p.id != myId }
                _state.update {
                    it.copy(
                        loading = false,
                        profile = profile,
                        friends = friends,
                        summaries = summaries,
                        error = null
                    )
                }
                offlineCache.saveHome(HomeCache(profile, friends, summaries))
            }.onFailure { e ->
                val cached = offlineCache.loadHome()
                if (cached != null) {
                    _state.update {
                        it.copy(
                            loading = false,
                            profile = cached.profile,
                            friends = cached.friends,
                            summaries = cached.summaries,
                            error = if (isOfflineError(e)) null else friendlyError(e, "Could not load chats")
                        )
                    }
                } else {
                    _state.update {
                        it.copy(loading = false, error = friendlyError(e, "Could not load chats"))
                    }
                }
            }
        }
    }

    fun startDirect(otherId: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { chatRepository.getOrCreateDirect(otherId) }
                .onSuccess { onDone(it) }
                .onFailure { e -> _state.update { it.copy(error = friendlyError(e, "Could not open chat")) } }
        }
    }

    fun createGroup(name: String, memberIds: List<String>, onDone: (String) -> Unit) {
        if (name.isBlank()) {
            _state.update { it.copy(error = "Give the group a name.") }
            return
        }
        viewModelScope.launch {
            runCatching { chatRepository.createGroup(name.trim(), memberIds) }
                .onSuccess { onDone(it) }
                .onFailure { e -> _state.update { it.copy(error = friendlyError(e, "Could not create group")) } }
        }
    }

    fun clearError() = _state.update { it.copy(error = null) }

    private fun listenRealtime() {
        val myId = authRepository.currentUserId() ?: return
        channelId = "pickle-home-$myId-${System.nanoTime()}"
        viewModelScope.launch {
            runCatching {
                val channel = supabase.channel(channelId!!)
                val messages = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = "messages" }
                val invitations = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = "meal_invitations" }
                val members = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = "conversation_members" }
                val conversations = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = "conversations" }
                coroutineScope {
                    launch(start = CoroutineStart.UNDISPATCHED) { messages.collect { reload() } }
                    launch(start = CoroutineStart.UNDISPATCHED) { invitations.collect { reload() } }
                    launch(start = CoroutineStart.UNDISPATCHED) { members.collect { reload() } }
                    launch(start = CoroutineStart.UNDISPATCHED) { conversations.collect { reload() } }
                    channel.subscribe(blockUntilSubscribed = true)
                }
            }
        }
    }

    override fun onCleared() {
        channelId?.let { id ->
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching { supabase.realtime.removeChannel(supabase.channel(id)) }
            }
        }
        super.onCleared()
    }
}

package com.pickle.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pickle.app.data.AuthRepository
import com.pickle.app.data.ChatRepository
import com.pickle.app.data.Conversation
import com.pickle.app.data.Profile
import com.pickle.app.notifications.PickleRealtimeService
import com.pickle.app.util.parseTimestamp
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ConversationSummary(
    val conversation: Conversation,
    val title: String,
    val preview: String,
    val lastTimestamp: Long,
    val memberCount: Int,
    val isGroup: Boolean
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
    private val supabase: SupabaseClient
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        reload()
        listenRealtime()
    }

    fun reload() {
        val myId = authRepository.currentUserId() ?: return
        viewModelScope.launch {
            runCatching {
                val profile = authRepository.fetchProfile(myId)
                val profiles = authRepository.fetchProfiles()
                val profileMap = profiles.associateBy { it.id }
                val conversations = chatRepository.fetchConversationsFor(myId)
                val members = chatRepository.fetchMembers(conversations.map { it.id }).groupBy { it.conversationId }

                val summaries = conversations.map { conv ->
                    val memberIds = members[conv.id].orEmpty().map { it.userId }
                    val other = if (conv.type == "direct") {
                        memberIds.firstOrNull { it != myId }?.let { profileMap[it] }
                    } else null
                    val title = if (conv.type == "group") conv.name ?: "Group" else other?.displayName ?: "Chat"
                    val latestMessage = chatRepository.fetchLatestMessage(conv.id)
                    val latestInvitation = chatRepository.fetchLatestInvitation(conv.id)
                    val msgTs = parseTimestamp(latestMessage?.createdAt)
                    val invTs = parseTimestamp(latestInvitation?.createdAt)

                    val preview: String
                    val ts: Long
                    if (latestInvitation != null && invTs >= msgTs) {
                        val who = if (latestInvitation.senderId == myId) "You" else
                            profileMap[latestInvitation.senderId]?.displayName ?: "Someone"
                        val emoji = PickleRealtimeService.mealEmoji(latestInvitation.mealType)
                        preview = "$who asked for ${latestInvitation.mealType} $emoji"
                        ts = invTs
                    } else if (latestMessage != null) {
                        preview = when {
                            latestMessage.senderId == myId -> "You: ${latestMessage.body}"
                            conv.type == "group" ->
                                "${profileMap[latestMessage.senderId]?.displayName ?: "Someone"}: ${latestMessage.body}"
                            else -> latestMessage.body
                        }
                        ts = msgTs
                    } else {
                        preview = "Say hi 👋"
                        ts = parseTimestamp(conv.createdAt)
                    }

                    ConversationSummary(
                        conversation = conv,
                        title = title,
                        preview = preview,
                        lastTimestamp = ts,
                        memberCount = memberIds.size,
                        isGroup = conv.type == "group"
                    )
                }.sortedByDescending { it.lastTimestamp }

                authRepository.touchLastActive(myId)
                _state.update {
                    it.copy(
                        loading = false,
                        profile = profile,
                        friends = profiles.filter { p -> p.id != myId },
                        summaries = summaries,
                        error = null
                    )
                }
            }.onFailure { e ->
                _state.update {
                    it.copy(loading = false, error = e.message ?: "Could not load chats")
                }
            }
        }
    }

    fun startDirect(otherId: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { chatRepository.getOrCreateDirect(otherId) }
                .onSuccess { onDone(it) }
                .onFailure { e -> _state.update { it.copy(error = e.message ?: "Could not open chat") } }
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
                .onFailure { e -> _state.update { it.copy(error = e.message ?: "Could not create group") } }
        }
    }

    fun clearError() = _state.update { it.copy(error = null) }

    private fun listenRealtime() {
        val myId = authRepository.currentUserId() ?: return
        viewModelScope.launch {
            runCatching {
                val channel = supabase.channel("pickle-home-$myId")
                val messages = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = "messages" }
                val invitations = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = "meal_invitations" }
                val members = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = "conversation_members" }
                val conversations = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = "conversations" }
                channel.subscribe()
                launch { messages.collect { reload() } }
                launch { invitations.collect { reload() } }
                launch { members.collect { reload() } }
                launch { conversations.collect { reload() } }
            }
        }
    }
}

package com.pickle.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pickle.app.data.AuthRepository
import com.pickle.app.data.ChatRepository
import com.pickle.app.data.Conversation
import com.pickle.app.data.InvitationResponse
import com.pickle.app.data.MealInvitation
import com.pickle.app.data.Profile
import com.pickle.app.data.local.HomeCache
import com.pickle.app.data.local.OfflineCache
import com.pickle.app.data.local.OutboxManager
import com.pickle.app.util.AppPreferences
import com.pickle.app.util.PresenceManager
import com.pickle.app.util.friendlyError
import com.pickle.app.util.isOfflineError
import com.pickle.app.util.parseTimestamp
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.status.SessionStatus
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    val unreadCount: Int = 0,
    val otherUserId: String? = null,
    val otherAvatar: String? = null,
    val muted: Boolean = false
)

@Serializable
data class MealPlan(
    val invitation: MealInvitation,
    val conversationTitle: String,
    val senderName: String,
    val responses: List<InvitationResponse> = emptyList()
)

data class HomeUiState(
    val loading: Boolean = true,
    val profile: Profile? = null,
    val friends: List<Profile> = emptyList(),
    val allUserIds: List<String> = emptyList(),
    val summaries: List<ConversationSummary> = emptyList(),
    val meals: List<MealPlan> = emptyList(),
    val error: String? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val chatRepository: ChatRepository,
    private val supabase: SupabaseClient,
    private val offlineCache: OfflineCache,
    private val outbox: OutboxManager,
    presenceManager: PresenceManager
) : ViewModel() {

    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private fun initialState(): HomeUiState {
        val expectedId = authRepository.currentUserId() ?: AppPreferences.lastUserId ?: return HomeUiState()
        val cached = offlineCache.peekHome()?.takeIf { it.userId == expectedId } ?: return HomeUiState()
        return HomeUiState(
            loading = false,
            profile = cached.profile,
            friends = cached.friends,
            allUserIds = ((cached.friends.map { it.id }) + listOfNotNull(cached.profile?.id)).distinct(),
            summaries = cached.summaries,
            meals = cached.meals
        )
    }
    val onlineUsers: StateFlow<Set<String>> = presenceManager.onlineUsers
    private var channelId: String? = null
    private var realtimeStarted = false
    private val reloadMutex = Mutex()

    init {
        viewModelScope.launch {
            loadCachedHome()
            authRepository.sessionStatus.collect { status ->
                if (status is SessionStatus.Authenticated) {
                    if (!realtimeStarted) {
                        realtimeStarted = true
                        listenRealtime()
                    }
                    reload()
                }
            }
        }
    }

    private suspend fun loadCachedHome() {
        val expectedId = authRepository.currentUserId() ?: AppPreferences.lastUserId ?: return
        val cached = offlineCache.loadHome()?.takeIf { it.userId == expectedId } ?: return
        _state.update { current ->
            if (!current.loading) current
            else current.copy(
                loading = false,
                profile = cached.profile,
                friends = cached.friends,
                allUserIds = ((cached.friends.map { it.id }) + listOfNotNull(cached.profile?.id)).distinct(),
                summaries = cached.summaries,
                meals = cached.meals
            )
        }
    }

    fun reload() {
        val myId = authRepository.currentUserId() ?: return
        viewModelScope.launch {
            reloadMutex.withLock {
            outbox.flush()
            runCatching {
                val profile = authRepository.fetchProfile(myId)
                val profiles = authRepository.fetchProfiles()
                val deletedProfiles = runCatching { authRepository.fetchDeletedProfiles() }
                    .getOrDefault(emptyList())
                val profileMap = (profiles + deletedProfiles).associateBy { it.id }
                val conversations = chatRepository.fetchConversationsFor(myId)
                val memberships = chatRepository.fetchMembershipsFor(myId).associateBy { it.conversationId }
                val hiddenAtByConversation = memberships.mapValues { parseTimestamp(it.value.hiddenAt) }
                AppPreferences.setMutedConversations(
                    myId,
                    memberships.values.filter { it.muted }.map { it.conversationId }.toSet()
                )
                val members = chatRepository.fetchMembers(conversations.map { it.id }).groupBy { it.conversationId }

                val summaries = conversations.mapNotNull { conv ->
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

                    val hiddenAt = hiddenAtByConversation[conv.id] ?: 0L
                    if (hiddenAt > 0L && ts <= hiddenAt) return@mapNotNull null

                    ConversationSummary(
                        conversation = conv,
                        title = title,
                        preview = preview,
                        lastTimestamp = ts,
                        memberCount = memberIds.size,
                        isGroup = conv.type == "group",
                        unreadCount = unreadCount,
                        otherUserId = other?.id,
                        otherAvatar = other?.avatar,
                        muted = myMembership?.muted == true
                    )
                }.sortedByDescending { it.lastTimestamp }

                val nowMs = System.currentTimeMillis()
                val titleById = summaries.associate { it.conversation.id to it.title }
                val activeInvites = chatRepository.fetchInvitationsFor(conversations.map { it.id })
                    .filter { inv ->
                        parseTimestamp(inv.expiresAt) > nowMs &&
                            (hiddenAtByConversation[inv.conversationId] ?: 0L) < parseTimestamp(inv.createdAt)
                    }
                val inviteResponses = chatRepository.fetchResponses(activeInvites.map { it.id })
                    .groupBy { it.invitationId }
                val meals = activeInvites
                    .sortedByDescending { parseTimestamp(it.createdAt) }
                    .map { inv ->
                        MealPlan(
                            invitation = inv,
                            conversationTitle = titleById[inv.conversationId] ?: "Chat",
                            senderName = profileMap[inv.senderId]?.displayName ?: "Someone",
                            responses = inviteResponses[inv.id].orEmpty()
                        )
                    }

                authRepository.touchLastActive(myId)
                val friends = profiles.filter { p -> p.id != myId }
                val allUserIds = profileMap.keys.toList()
                _state.update { s ->
                    if (!s.loading && s.profile == profile && s.friends == friends &&
                        s.allUserIds == allUserIds && s.summaries == summaries &&
                        s.meals == meals && s.error == null
                    ) s
                    else s.copy(
                        loading = false,
                        profile = profile,
                        friends = friends,
                        allUserIds = allUserIds,
                        summaries = summaries,
                        meals = meals,
                        error = null
                    )
                }
                offlineCache.saveHome(
                    HomeCache(myId, profile, friends, summaries, meals)
                )
                AppPreferences.setLastUserId(myId)
            }.onFailure { e ->
                val cached = offlineCache.loadHome()?.takeIf { it.userId == myId }
                if (cached != null) {
                    _state.update { s ->
                        if (!s.loading && s.profile != null) s
                        else s.copy(
                            loading = false,
                            profile = cached.profile,
                            friends = cached.friends,
                            allUserIds = ((cached.friends.map { it.id }) + listOfNotNull(cached.profile?.id)).distinct(),
                            summaries = cached.summaries,
                            meals = cached.meals
                        )
                    }
                }
                _state.update { s ->
                    s.copy(
                        loading = false,
                        error = if (isOfflineError(e) || s.profile != null) null
                        else friendlyError(e, "Could not load chats")
                    )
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

    fun hideConversation(conversationId: String) {
        val previous = _state.value
        _state.update {
            it.copy(
                summaries = it.summaries.filterNot { summary -> summary.conversation.id == conversationId },
                meals = it.meals.filterNot { meal -> meal.invitation.conversationId == conversationId }
            )
        }
        viewModelScope.launch {
            runCatching { chatRepository.hideConversation(conversationId) }
                .onFailure { e ->
                    _state.value = previous.copy(error = friendlyError(e, "Could not delete chat"))
                }
        }
    }

    fun setConversationMuted(conversationId: String, muted: Boolean) {
        val myId = authRepository.currentUserId() ?: return
        val previous = _state.value
        _state.update { s ->
            s.copy(
                summaries = s.summaries.map {
                    if (it.conversation.id == conversationId) it.copy(muted = muted) else it
                }
            )
        }
        AppPreferences.setConversationMuted(myId, conversationId, muted)
        viewModelScope.launch {
            runCatching { chatRepository.setConversationMuted(conversationId, muted) }
                .onFailure { e ->
                    AppPreferences.setConversationMuted(myId, conversationId, !muted)
                    _state.value = previous.copy(error = friendlyError(e, "Could not update mute"))
                }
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
                val responses = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = "invitation_responses" }
                val members = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = "conversation_members" }
                val conversations = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = "conversations" }
                coroutineScope {
                    launch(start = CoroutineStart.UNDISPATCHED) { messages.collect { reload() } }
                    launch(start = CoroutineStart.UNDISPATCHED) { invitations.collect { reload() } }
                    launch(start = CoroutineStart.UNDISPATCHED) { responses.collect { reload() } }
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

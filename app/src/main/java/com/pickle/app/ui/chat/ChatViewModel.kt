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
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.decodeRecordOrNull
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ChatUiState(
    val loading: Boolean = true,
    val conversation: Conversation? = null,
    val members: List<Profile> = emptyList(),
    val profiles: Map<String, Profile> = emptyMap(),
    val allProfiles: List<Profile> = emptyList(),
    val messages: List<Message> = emptyList(),
    val invitations: List<MealInvitation> = emptyList(),
    val responses: Map<String, List<InvitationResponse>> = emptyMap(),
    val myId: String? = null,
    val sending: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val chatRepository: ChatRepository,
    private val supabase: SupabaseClient
) : ViewModel() {

    val conversationId: String = savedStateHandle.get<String>("conversationId") ?: ""
    private val _state = MutableStateFlow(ChatUiState(myId = authRepository.currentUserId()))
    val state: StateFlow<ChatUiState> = _state.asStateFlow()
    private var channelId: String? = null

    init {
        load()
        listenRealtime()
    }

    fun load() {
        val myId = authRepository.currentUserId() ?: return
        viewModelScope.launch {
            runCatching {
                val conversation = chatRepository.fetchConversation(conversationId)
                val allProfiles = authRepository.fetchProfiles()
                val profileMap = allProfiles.associateBy { it.id }
                val members = chatRepository.fetchMembers(listOf(conversationId))
                    .mapNotNull { profileMap[it.userId] }
                val messages = chatRepository.fetchMessages(conversationId)
                val invitations = chatRepository.fetchInvitations(conversationId)
                val responses = chatRepository.fetchResponses(invitations.map { it.id })
                    .groupBy { it.invitationId }
                _state.update {
                    it.copy(
                        loading = false,
                        myId = myId,
                        conversation = conversation,
                        members = members,
                        profiles = profileMap,
                        allProfiles = allProfiles,
                        messages = messages,
                        invitations = invitations,
                        responses = responses,
                        error = null
                    )
                }
            }.onFailure { e ->
                _state.update { it.copy(loading = false, error = e.message ?: "Could not load chat") }
            }
        }
    }

    fun sendMessage(body: String) {
        val myId = _state.value.myId ?: return
        val text = body.trim()
        if (text.isEmpty()) return
        viewModelScope.launch {
            runCatching { chatRepository.sendMessage(conversationId, myId, text) }
                .onSuccess { msg -> addMessage(msg) }
                .onFailure { e -> _state.update { it.copy(error = e.message ?: "Message failed to send") } }
        }
    }

    fun editMessage(messageId: String, body: String) {
        val text = body.trim()
        if (text.isEmpty()) return
        viewModelScope.launch {
            runCatching { chatRepository.editMessage(messageId, text) }
                .onSuccess { upsertMessage(it) }
                .onFailure { e -> _state.update { it.copy(error = e.message ?: "Could not edit message") } }
        }
    }

    fun deleteMessage(messageId: String) {
        viewModelScope.launch {
            runCatching { chatRepository.deleteMessage(messageId) }
                .onSuccess { upsertMessage(it) }
                .onFailure { e -> _state.update { it.copy(error = e.message ?: "Could not delete message") } }
        }
    }

    fun sendInvitation(mealType: String) {
        val myId = _state.value.myId ?: return
        if (_state.value.sending) return
        _state.update { it.copy(sending = true) }
        viewModelScope.launch {
            runCatching { chatRepository.sendInvitation(conversationId, myId, mealType) }
                .onSuccess { inv ->
                    addInvitation(inv)
                    _state.update { it.copy(sending = false) }
                }
                .onFailure { e ->
                    _state.update { it.copy(sending = false, error = e.message ?: "Invite failed to send") }
                }
        }
    }

    fun respond(invitationId: String, response: String) {
        val myId = _state.value.myId ?: return
        viewModelScope.launch {
            runCatching { chatRepository.respond(invitationId, myId, response) }
                .onSuccess { upsertResponse(it) }
                .onFailure { e -> _state.update { it.copy(error = e.message ?: "Could not save your reply") } }
        }
    }

    fun addMember(userId: String) {
        viewModelScope.launch {
            runCatching {
                chatRepository.addGroupMember(conversationId, userId)
                refreshMembers()
            }.onFailure { e -> _state.update { it.copy(error = e.message ?: "Could not add member") } }
        }
    }

    fun removeMember(userId: String) {
        viewModelScope.launch {
            runCatching {
                chatRepository.removeGroupMember(conversationId, userId)
                refreshMembers()
            }.onFailure { e -> _state.update { it.copy(error = e.message ?: "Could not remove member") } }
        }
    }

    fun renameGroup(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            runCatching {
                chatRepository.renameGroup(conversationId, name.trim())
                load()
            }.onFailure { e -> _state.update { it.copy(error = e.message ?: "Could not rename group") } }
        }
    }

    fun leaveGroup(onDone: () -> Unit) {
        val myId = _state.value.myId ?: return
        viewModelScope.launch {
            runCatching { chatRepository.removeGroupMember(conversationId, myId) }
                .onSuccess { onDone() }
                .onFailure { e -> _state.update { it.copy(error = e.message ?: "Could not leave group") } }
        }
    }

    fun clearError() = _state.update { it.copy(error = null) }

    private suspend fun refreshMembers() {
        val allProfiles = authRepository.fetchProfiles()
        val profileMap = allProfiles.associateBy { it.id }
        val members = chatRepository.fetchMembers(listOf(conversationId)).mapNotNull { profileMap[it.userId] }
        _state.update { it.copy(allProfiles = allProfiles, profiles = profileMap, members = members) }
    }

    private fun addMessage(msg: Message) = upsertMessage(msg)

    private fun upsertMessage(msg: Message) {
        _state.update { s ->
            val exists = s.messages.any { it.id == msg.id }
            val updated = if (exists) s.messages.map { if (it.id == msg.id) msg else it }
            else s.messages + msg
            s.copy(messages = updated.sortedBy { it.createdAt })
        }
    }

    private fun addInvitation(inv: MealInvitation) {
        _state.update { s ->
            if (s.invitations.any { it.id == inv.id }) s
            else s.copy(invitations = (s.invitations + inv).sortedBy { it.createdAt })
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
        channelId = "pickle-chat-$conversationId-$myId"
        viewModelScope.launch {
            runCatching {
                val channel = supabase.channel(channelId!!)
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
                channel.subscribe()

                launch {
                    messages.collect { action ->
                        val msg = when (action) {
                            is PostgresAction.Insert -> action.decodeRecordOrNull<Message>()
                            is PostgresAction.Update -> action.decodeRecordOrNull<Message>()
                            else -> null
                        } ?: return@collect
                        upsertMessage(msg)
                    }
                }
                launch {
                    invitations.collect { action ->
                        val inv = (action as? PostgresAction.Insert)?.decodeRecordOrNull<MealInvitation>() ?: return@collect
                        addInvitation(inv)
                    }
                }
                launch {
                    responses.collect { action ->
                        val resp = when (action) {
                            is PostgresAction.Insert -> action.decodeRecordOrNull<InvitationResponse>()
                            is PostgresAction.Update -> action.decodeRecordOrNull<InvitationResponse>()
                            else -> null
                        } ?: return@collect
                        if (_state.value.invitations.any { it.id == resp.invitationId }) upsertResponse(resp)
                    }
                }
                launch {
                    members.collect { refreshMembers() }
                }
                launch {
                    conversations.collect { action ->
                        val conv = when (action) {
                            is PostgresAction.Update -> action.decodeRecordOrNull<Conversation>()
                            else -> null
                        }
                        if (conv != null) _state.update { it.copy(conversation = conv) }
                    }
                }
            }
        }
    }

    override fun onCleared() {
        channelId?.let { id ->
            viewModelScope.launch { runCatching { supabase.realtime.removeChannel(supabase.channel(id)) } }
        }
        super.onCleared()
    }
}

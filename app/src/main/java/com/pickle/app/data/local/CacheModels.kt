package com.pickle.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.pickle.app.data.Conversation
import com.pickle.app.data.InvitationResponse
import com.pickle.app.data.MealInvitation
import com.pickle.app.data.Message
import com.pickle.app.data.Profile
import com.pickle.app.ui.home.ConversationSummary
import com.pickle.app.ui.home.MealPlan
import kotlinx.serialization.Serializable

@Entity(tableName = "snapshots")
data class CacheEntity(
    @PrimaryKey val key: String,
    val payload: String,
    val updatedAt: Long
)

@Entity(tableName = "outbox")
data class OutboxEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val senderId: String,
    val body: String,
    val replyToId: String?,
    val createdAt: String
)

@Serializable
data class HomeCache(
    val userId: String? = null,
    val profile: Profile?,
    val friends: List<Profile>,
    val summaries: List<ConversationSummary>,
    val meals: List<MealPlan> = emptyList()
)

@Serializable
data class ChatCache(
    val userId: String? = null,
    val conversation: Conversation?,
    val members: List<Profile>,
    val profiles: List<Profile>,
    val messages: List<Message>,
    val invitations: List<MealInvitation>,
    val responses: List<InvitationResponse>,
    val deletedProfiles: List<Profile> = emptyList()
)
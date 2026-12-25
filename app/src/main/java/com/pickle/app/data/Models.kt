package com.pickle.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GmailAccount(
    val id: String,
    @SerialName("gmail_email") val gmailEmail: String,
    @SerialName("connected_at") val connectedAt: String = "",
    @SerialName("last_checked_at") val lastCheckedAt: String = "",
    @SerialName("last_error") val lastError: String? = null
)

@Serializable
data class Profile(
    val id: String,
    val username: String,
    @SerialName("display_name") val displayName: String,
    val avatar: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("last_active_at") val lastActiveAt: String = "",
    val isDeleted: Boolean = false
)

@Serializable
data class DeletedUser(
    @SerialName("user_id") val userId: String,
    val username: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("deleted_at") val deletedAt: String = ""
)

@Serializable
data class Conversation(
    val id: String,
    val type: String,
    val name: String? = null,
    @SerialName("created_by") val createdBy: String? = null,
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class ConversationMember(
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("joined_at") val joinedAt: String = "",
    @SerialName("last_read_at") val lastReadAt: String = "",
    @SerialName("hidden_at") val hiddenAt: String? = null,
    val muted: Boolean = false
)

@Serializable
data class Message(
    val id: String,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("sender_id") val senderId: String,
    val body: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("edited_at") val editedAt: String? = null,
    @SerialName("deleted_at") val deletedAt: String? = null,
    @SerialName("reply_to_id") val replyToId: String? = null
)

@Serializable
data class MealInvitation(
    val id: String,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("sender_id") val senderId: String,
    @SerialName("meal_type") val mealType: String,
    @SerialName("scheduled_for") val scheduledFor: String? = null,
    @SerialName("expires_at") val expiresAt: String,
    @SerialName("created_at") val createdAt: String
)

@Serializable
data class InvitationResponse(
    @SerialName("invitation_id") val invitationId: String,
    @SerialName("user_id") val userId: String,
    val response: String,
    @SerialName("updated_at") val updatedAt: String = ""
)

@Serializable
data class MessageInsert(
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("sender_id") val senderId: String,
    val body: String,
    @SerialName("reply_to_id") val replyToId: String? = null
)

@Serializable
data class InvitationInsert(
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("sender_id") val senderId: String,
    @SerialName("meal_type") val mealType: String
)

@Serializable
data class ResponseUpsert(
    @SerialName("invitation_id") val invitationId: String,
    @SerialName("user_id") val userId: String,
    val response: String
)

@Serializable
data class DeviceTokenUpsert(
    @SerialName("user_id") val userId: String,
    val token: String
)

@Serializable
data class TypingEvent(
    @SerialName("user_id") val userId: String,
    val typing: Boolean
)

@Serializable
data class ReadReceiptEvent(
    @SerialName("user_id") val userId: String,
    @SerialName("read_at") val readAt: Long
)

@Serializable
data class SignUpRequest(
    val email: String,
    val password: String,
    val data: SignUpData
)

@Serializable
data class SignUpData(
    val username: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("invite_code") val inviteCode: String
)

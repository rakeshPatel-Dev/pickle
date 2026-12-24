package com.pickle.app.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.OffsetDateTime
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChatRepository @Inject constructor(
    private val supabase: SupabaseClient
) {
    suspend fun fetchConversationsFor(userId: String): List<Conversation> {
        val memberships = supabase.from("conversation_members")
            .select { filter { eq("user_id", userId) } }
            .decodeList<ConversationMember>()
        if (memberships.isEmpty()) return emptyList()
        val ids = memberships.map { it.conversationId }
        return supabase.from("conversations")
            .select {
                filter { isIn("id", ids) }
                order("created_at", Order.DESCENDING)
            }
            .decodeList()
    }

    suspend fun fetchMembershipsFor(userId: String): List<ConversationMember> =
        supabase.from("conversation_members")
            .select { filter { eq("user_id", userId) } }
            .decodeList<ConversationMember>()

    suspend fun hideConversation(conversationId: String) {
        supabase.postgrest.rpc(
            "hide_conversation",
            buildJsonObject { put("p_conversation", JsonPrimitive(conversationId)) }
        )
    }

    suspend fun setConversationMuted(conversationId: String, muted: Boolean) {
        supabase.postgrest.rpc(
            "set_conversation_muted",
            buildJsonObject {
                put("p_conversation", JsonPrimitive(conversationId))
                put("p_muted", JsonPrimitive(muted))
            }
        )
    }

    suspend fun fetchMembers(conversationIds: List<String>): List<ConversationMember> {
        if (conversationIds.isEmpty()) return emptyList()
        return supabase.from("conversation_members")
            .select { filter { isIn("conversation_id", conversationIds) } }
            .decodeList()
    }

    suspend fun fetchConversation(conversationId: String): Conversation? =
        supabase.from("conversations")
            .select { filter { eq("id", conversationId) } }
            .decodeSingleOrNull()

    suspend fun fetchLatestMessage(conversationId: String): Message? =
        supabase.from("messages")
            .select {
                filter { eq("conversation_id", conversationId) }
                order("created_at", Order.DESCENDING)
                limit(20)
            }
            .decodeList<Message>()
            .firstOrNull { it.deletedAt == null }

    suspend fun fetchLatestInvitation(conversationId: String): MealInvitation? =
        supabase.from("meal_invitations")
            .select {
                filter { eq("conversation_id", conversationId) }
                order("created_at", Order.DESCENDING)
                limit(1)
            }
            .decodeSingleOrNull()

    suspend fun fetchMessages(conversationId: String, limit: Long = 200): List<Message> =
        supabase.from("messages")
            .select {
                filter { eq("conversation_id", conversationId) }
                order("created_at", Order.ASCENDING)
                limit(limit)
            }
            .decodeList()

    suspend fun fetchUnreadCount(conversationId: String, myId: String, sinceIso: String): Int =
        supabase.from("messages")
            .select {
                filter {
                    eq("conversation_id", conversationId)
                    neq("sender_id", myId)
                    if (sinceIso.isNotBlank()) gt("created_at", sinceIso)
                }
            }
            .decodeList<Message>()
            .count { it.deletedAt == null }

    suspend fun markConversationRead(conversationId: String) {
        supabase.postgrest.rpc(
            "mark_conversation_read",
            buildJsonObject { put("p_conversation", JsonPrimitive(conversationId)) }
        )
    }

    suspend fun sendMessage(
        conversationId: String,
        senderId: String,
        body: String,
        replyToId: String? = null
    ): Message =
        supabase.from("messages")
            .insert(MessageInsert(conversationId, senderId, body.trim(), replyToId)) {
                select()
            }
            .decodeSingle()

    suspend fun editMessage(messageId: String, body: String): Message =
        supabase.from("messages")
            .update({ set("body", body.trim()) }) {
                filter { eq("id", messageId) }
                select()
            }
            .decodeSingle()

    suspend fun deleteMessage(messageId: String): Message =
        supabase.from("messages")
            .update({ set("deleted_at", OffsetDateTime.now(ZoneOffset.UTC).toString()) }) {
                filter { eq("id", messageId) }
                select()
            }
            .decodeSingle()

    suspend fun fetchInvitationsFor(conversationIds: List<String>): List<MealInvitation> {
        if (conversationIds.isEmpty()) return emptyList()
        return supabase.from("meal_invitations")
            .select { filter { isIn("conversation_id", conversationIds) } }
            .decodeList()
    }

    suspend fun fetchInvitations(conversationId: String, limit: Long = 100): List<MealInvitation> =
        supabase.from("meal_invitations")
            .select {
                filter { eq("conversation_id", conversationId) }
                order("created_at", Order.ASCENDING)
                limit(limit)
            }
            .decodeList()

    suspend fun sendInvitation(conversationId: String, senderId: String, mealType: String): MealInvitation =
        supabase.from("meal_invitations")
            .insert(InvitationInsert(conversationId, senderId, mealType)) {
                select()
            }
            .decodeSingle()


    suspend fun closeInvitation(invitationId: String) {
        supabase.postgrest.rpc(
            "close_invitation",
            buildJsonObject { put("p_invitation", JsonPrimitive(invitationId)) }
        )
    }

    suspend fun fetchInvitationsBySender(userId: String): List<MealInvitation> =
        supabase.from("meal_invitations")
            .select { filter { eq("sender_id", userId) } }
            .decodeList()

    suspend fun fetchResponses(invitationIds: List<String>): List<InvitationResponse> {
        if (invitationIds.isEmpty()) return emptyList()
        return supabase.from("invitation_responses")
            .select { filter { isIn("invitation_id", invitationIds) } }
            .decodeList()
    }

    suspend fun respond(invitationId: String, userId: String, response: String): InvitationResponse =
        supabase.from("invitation_responses")
            .upsert(ResponseUpsert(invitationId, userId, response)) {
                onConflict = "invitation_id,user_id"
                select()
            }
            .decodeSingle()

    suspend fun getOrCreateDirect(otherUserId: String): String {
        val result = supabase.postgrest.rpc(
            "get_or_create_direct",
            buildJsonObject { put("p_other", JsonPrimitive(otherUserId)) }
        )
        return result.data.trim().trim('"')
    }

    suspend fun createGroup(name: String, memberIds: List<String>): String {
        val result = supabase.postgrest.rpc(
            "create_group",
            buildJsonObject {
                put("p_name", JsonPrimitive(name))
                put("p_members", kotlinx.serialization.json.JsonArray(memberIds.map { JsonPrimitive(it) }))
            }
        )
        return result.data.trim().trim('"')
    }

    suspend fun addGroupMember(conversationId: String, userId: String) {
        supabase.postgrest.rpc(
            "add_group_member",
            buildJsonObject {
                put("p_conversation", JsonPrimitive(conversationId))
                put("p_user", JsonPrimitive(userId))
            }
        )
    }

    suspend fun removeGroupMember(conversationId: String, userId: String) {
        supabase.postgrest.rpc(
            "remove_group_member",
            buildJsonObject {
                put("p_conversation", JsonPrimitive(conversationId))
                put("p_user", JsonPrimitive(userId))
            }
        )
    }

    suspend fun renameGroup(conversationId: String, name: String) {
        supabase.from("conversations")
            .update({ set("name", name.trim()) }) {
                filter { eq("id", conversationId) }
            }
    }
}

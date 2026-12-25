package com.pickle.app.data

import com.pickle.app.BuildConfig
import com.pickle.app.data.local.OfflineCache
import com.pickle.app.util.AppPreferences
import com.pickle.app.util.friendlyError
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.realtime
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import java.time.OffsetDateTime
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    private val supabase: SupabaseClient,
    private val http: HttpClient,
    private val json: Json,
    private val offlineCache: OfflineCache
) {
    val sessionStatus: StateFlow<SessionStatus> = supabase.auth.sessionStatus

    fun currentUserId(): String? = supabase.auth.currentUserOrNull()?.id

    suspend fun register(
        username: String,
        displayName: String,
        password: String,
        inviteCode: String
    ): Result<Unit> = runCatching {
        val cleanUsername = username.trim().lowercase()
        val response = http.post("${BuildConfig.SUPABASE_URL}/auth/v1/signup") {
            header("apikey", BuildConfig.SUPABASE_ANON_KEY)
            header("Authorization", "Bearer ${BuildConfig.SUPABASE_ANON_KEY}")
            contentType(ContentType.Application.Json)
            setBody(
                SignUpRequest(
                    email = "$cleanUsername@pickle.local",
                    password = password,
                    data = SignUpData(
                        username = cleanUsername,
                        displayName = displayName.trim(),
                        inviteCode = inviteCode.trim()
                    )
                )
            )
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) {
            throw IllegalStateException(friendlySignupError(text))
        }
        login(cleanUsername, password).getOrThrow()
    }

    private fun friendlySignupError(body: String): String {
        val message = runCatching {
            val obj = json.parseToJsonElement(body).jsonObject
            obj["message"]?.let { (it as? JsonPrimitive)?.contentOrNull }
                ?: obj["msg"]?.let { (it as? JsonPrimitive)?.contentOrNull }
                ?: obj["error_description"]?.let { (it as? JsonPrimitive)?.contentOrNull }
        }.getOrNull().orEmpty()

        return when {
            message.contains("INVALID_INVITE_CODE") -> "That invite code isn't right. Ask the crew for it."
            message.contains("USER_LIMIT_REACHED") -> "Pickle is full. Only 5 friends can join."
            message.contains("USERNAME_TAKEN") || message.contains("duplicate key") -> "That username is already taken."
            message.contains("INVALID_USERNAME") -> "Use 3 to 20 letters, numbers or underscores."
            message.contains("weak", ignoreCase = true) || message.contains("password", ignoreCase = true) ->
                "Password is too weak. Use at least 6 characters."
            message.isBlank() -> "Could not create the account. Try again."
            else -> message
        }
    }

    suspend fun login(username: String, password: String): Result<Unit> = runCatching {
        supabase.auth.signInWith(Email) {
            email = "${username.trim().lowercase()}@pickle.local"
            this.password = password
        }
    }.recoverCatching { e ->
        val raw = e.message.orEmpty()
        val friendly = when {
            raw.contains("Invalid login credentials", ignoreCase = true) -> "Wrong username or password."
            raw.contains("Email not confirmed", ignoreCase = true) -> "Account isn't ready yet. Try again."
            else -> "Could not sign in. Check your connection."
        }
        throw IllegalStateException(friendly)
    }

    suspend fun logout() {
        AppPreferences.clearLastUserId()
        runCatching { offlineCache.clearAll() }
        runCatching { supabase.realtime.removeAllChannels() }
        supabase.auth.signOut()
    }

    suspend fun updatePassword(newPassword: String) {
        runCatching {
            supabase.auth.updateUser { password = newPassword }
        }.onFailure { e ->
            throw IllegalStateException(friendlyError(e, "Could not update password"))
        }
    }

    suspend fun fetchProfile(userId: String): Profile? =
        supabase.from("profiles")
            .select { filter { eq("id", userId) } }
            .decodeSingleOrNull()

    suspend fun fetchProfiles(): List<Profile> =
        supabase.from("profiles")
            .select { order("display_name", io.github.jan.supabase.postgrest.query.Order.ASCENDING) }
            .decodeList()

    suspend fun fetchDeletedProfiles(): List<Profile> =
        supabase.from("deleted_users")
            .select()
            .decodeList<DeletedUser>()
            .map {
                Profile(
                    id = it.userId,
                    username = it.username,
                    displayName = it.displayName,
                    createdAt = it.deletedAt,
                    isDeleted = true
                )
            }

    suspend fun updateDisplayName(userId: String, name: String): Profile =
        supabase.from("profiles")
            .update({ set("display_name", name.trim()) }) {
                filter { eq("id", userId) }
                select()
            }
            .decodeSingle()

    suspend fun updateAvatar(userId: String, avatar: String?): Profile =
        supabase.from("profiles")
            .update({ set("avatar", avatar) }) {
                filter { eq("id", userId) }
                select()
            }
            .decodeSingle()

    suspend fun touchLastActive(userId: String) {
        runCatching {
            supabase.from("profiles").update({
                set("last_active_at", OffsetDateTime.now(ZoneOffset.UTC).toString())
            }) { filter { eq("id", userId) } }
        }
    }

    suspend fun saveDeviceToken(userId: String, token: String) {
        runCatching {
            supabase.from("device_tokens").upsert(DeviceTokenUpsert(userId, token)) {
                onConflict = "user_id"
            }
        }
    }
}

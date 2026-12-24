package com.pickle.app.data

import com.pickle.app.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class GmailAccountsResponse(val accounts: List<GmailAccount> = emptyList())

@Serializable
private data class GmailConnectUrlResponse(val url: String = "")

@Serializable
private data class GmailDisconnectRequest(val id: String)

@Singleton
class GmailBotRepository @Inject constructor(
    private val supabase: SupabaseClient,
    private val http: HttpClient,
    private val json: Json
) {
    private fun accessToken(): String =
        supabase.auth.currentSessionOrNull()?.accessToken
            ?: throw IllegalStateException("Session expired. Log in again.")

    private fun errorMessage(body: String, fallback: String): String = runCatching {
        val obj = json.parseToJsonElement(body).jsonObject
        obj["error"]?.let { (it as? JsonPrimitive)?.contentOrNull }
            ?: obj["message"]?.let { (it as? JsonPrimitive)?.contentOrNull }
    }.getOrNull().orEmpty().ifBlank { fallback }

    suspend fun fetchAccounts(): List<GmailAccount> {
        val response = http.get("${BuildConfig.SUPABASE_URL}/functions/v1/gmail-bot/accounts") {
            header("apikey", BuildConfig.SUPABASE_ANON_KEY)
            header("Authorization", "Bearer ${accessToken()}")
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) {
            throw IllegalStateException(errorMessage(text, "Could not load Gmail accounts"))
        }
        return json.decodeFromString<GmailAccountsResponse>(text).accounts
    }

    suspend fun connectUrl(): String {
        val response = http.post("${BuildConfig.SUPABASE_URL}/functions/v1/gmail-bot/connect-url") {
            header("apikey", BuildConfig.SUPABASE_ANON_KEY)
            header("Authorization", "Bearer ${accessToken()}")
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) {
            throw IllegalStateException(errorMessage(text, "Could not start Gmail connection"))
        }
        val url = json.decodeFromString<GmailConnectUrlResponse>(text).url
        if (url.isBlank()) throw IllegalStateException("Could not start Gmail connection")
        return url
    }

    suspend fun disconnect(id: String) {
        val response = http.post("${BuildConfig.SUPABASE_URL}/functions/v1/gmail-bot/disconnect") {
            header("apikey", BuildConfig.SUPABASE_ANON_KEY)
            header("Authorization", "Bearer ${accessToken()}")
            contentType(ContentType.Application.Json)
            setBody(GmailDisconnectRequest(id))
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) {
            throw IllegalStateException(errorMessage(text, "Could not disconnect Gmail"))
        }
    }
}

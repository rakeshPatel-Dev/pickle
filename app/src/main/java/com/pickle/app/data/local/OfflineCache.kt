package com.pickle.app.data.local

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OfflineCache @Inject constructor(
    private val database: PickleDatabase,
    private val json: Json
) {
    suspend fun saveHome(home: HomeCache) {
        database.cacheDao().put(CacheEntity(HOME_KEY, json.encodeToString(home), System.currentTimeMillis()))
    }

    suspend fun loadHome(): HomeCache? =
        database.cacheDao().get(HOME_KEY)?.let {
            runCatching { json.decodeFromString<HomeCache>(it) }.getOrNull()
        }

    suspend fun saveChat(conversationId: String, chat: ChatCache) {
        database.cacheDao().put(
            CacheEntity(chatKey(conversationId), json.encodeToString(chat), System.currentTimeMillis())
        )
    }

    suspend fun loadChat(conversationId: String): ChatCache? =
        database.cacheDao().get(chatKey(conversationId))?.let {
            runCatching { json.decodeFromString<ChatCache>(it) }.getOrNull()
        }

    private fun chatKey(conversationId: String) = "chat_$conversationId"

    private companion object {
        const val HOME_KEY = "home"
    }
}
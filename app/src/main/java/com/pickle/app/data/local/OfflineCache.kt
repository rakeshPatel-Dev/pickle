package com.pickle.app.data.local

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OfflineCache @Inject constructor(
    private val database: PickleDatabase,
    private val json: Json
) {
    private val chatSnapshots = ConcurrentHashMap<String, ChatCache>()

    @Volatile
    private var homeSnapshot: HomeCache? = null

    fun peekHome(): HomeCache? = homeSnapshot

    fun peekChat(conversationId: String): ChatCache? = chatSnapshots[conversationId]

    suspend fun preload() {
        runCatching {
            database.cacheDao().all().forEach { entity ->
                if (entity.key == HOME_KEY) {
                    runCatching { json.decodeFromString<HomeCache>(entity.payload) }
                        .getOrNull()?.let { homeSnapshot = it }
                } else if (entity.key.startsWith(CHAT_PREFIX)) {
                    val id = entity.key.removePrefix(CHAT_PREFIX)
                    runCatching { json.decodeFromString<ChatCache>(entity.payload) }
                        .getOrNull()?.let { chatSnapshots[id] = it }
                }
            }
        }
    }

    suspend fun saveHome(home: HomeCache) {
        homeSnapshot = home
        database.cacheDao().put(CacheEntity(HOME_KEY, json.encodeToString(home), System.currentTimeMillis()))
    }

    suspend fun loadHome(): HomeCache? {
        val cached = database.cacheDao().get(HOME_KEY)?.let {
            runCatching { json.decodeFromString<HomeCache>(it) }.getOrNull()
        }
        if (cached != null) homeSnapshot = cached
        return cached
    }

    suspend fun saveChat(conversationId: String, chat: ChatCache) {
        chatSnapshots[conversationId] = chat
        database.cacheDao().put(
            CacheEntity(chatKey(conversationId), json.encodeToString(chat), System.currentTimeMillis())
        )
    }

    suspend fun loadChat(conversationId: String): ChatCache? {
        val cached = database.cacheDao().get(chatKey(conversationId))?.let {
            runCatching { json.decodeFromString<ChatCache>(it) }.getOrNull()
        }
        if (cached != null) chatSnapshots[conversationId] = cached
        return cached
    }

    suspend fun clearAll() {
        homeSnapshot = null
        chatSnapshots.clear()
        database.cacheDao().clear()
        database.outboxDao().clear()
    }

    private fun chatKey(conversationId: String) = "$CHAT_PREFIX$conversationId"

    private companion object {
        const val HOME_KEY = "home"
        const val CHAT_PREFIX = "chat_"
    }
}

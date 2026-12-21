package com.pickle.app.data.local

import com.pickle.app.data.ChatRepository
import com.pickle.app.data.Message
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OutboxManager @Inject constructor(
    private val dao: OutboxDao,
    private val chatRepository: ChatRepository
) {
    private val mutex = Mutex()

    suspend fun enqueue(
        localId: String,
        conversationId: String,
        senderId: String,
        body: String,
        replyToId: String?,
        createdAt: String
    ) {
        dao.put(OutboxEntity(localId, conversationId, senderId, body, replyToId, createdAt))
    }

    suspend fun pendingFor(conversationId: String): List<Message> =
        dao.forConversation(conversationId).map { it.toMessage() }

    suspend fun remove(id: String) = dao.delete(id)

    suspend fun flush() = mutex.withLock {
        dao.all().forEach { item ->
            runCatching {
                chatRepository.sendMessage(
                    item.conversationId,
                    item.senderId,
                    item.body,
                    item.replyToId
                )
            }.onSuccess { dao.delete(item.id) }
        }
    }

    private fun OutboxEntity.toMessage() = Message(
        id = id,
        conversationId = conversationId,
        senderId = senderId,
        body = body,
        createdAt = createdAt,
        replyToId = replyToId
    )
}
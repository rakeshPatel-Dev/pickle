package com.pickle.app.util

import com.pickle.app.data.Message
import org.junit.Assert.assertEquals
import org.junit.Test

class MessageMergeTest {
    private fun msg(id: String, body: String, createdAt: String) =
        Message(id, "c1", "u1", body, createdAt = createdAt)

    @Test
    fun serverWinsAndExistingAndPendingStay() {
        val server = listOf(msg("m2", "fresh", "2026-01-01T10:02:00Z"))
        val existing = listOf(
            msg("m2", "stale", "2026-01-01T10:02:00Z"),
            msg("m1", "cached", "2026-01-01T10:01:00Z")
        )
        val pending = listOf(msg("local-1", "pending", "2026-01-01T10:03:00Z"))
        val merged = mergeMessages(server, existing, pending)
        assertEquals(listOf("m1", "m2", "local-1"), merged.map { it.id })
        assertEquals("fresh", merged.first { it.id == "m2" }.body)
    }

    @Test
    fun emptyInputsStayEmpty() {
        assertEquals(emptyList<Message>(), mergeMessages(emptyList(), emptyList(), emptyList()))
    }
}

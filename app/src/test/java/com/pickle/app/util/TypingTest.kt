package com.pickle.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TypingTest {
    @Test
    fun dropsStaleTypers() {
        val now = 1_000_000L
        val typing = mapOf("a" to now - 500L, "b" to now - 5_000L)
        assertEquals(listOf("a"), activeTypers(typing, now))
    }

    @Test
    fun emptyWhenNobodyTypes() {
        assertTrue(activeTypers(emptyMap(), 1_000_000L).isEmpty())
    }

    @Test
    fun mostRecentFirst() {
        val typing = mapOf("a" to 100L, "b" to 300L)
        assertEquals(listOf("b", "a"), activeTypers(typing, 400L))
    }
}
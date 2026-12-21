package com.pickle.app.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadReceiptTest {
    @Test
    fun unreadUntilTheOtherMemberReads() {
        assertFalse(readByOthers(mapOf("me" to 500L, "a" to 100L), "me", 200L))
    }

    @Test
    fun readWhenAllOthersArePastTheMessage() {
        assertTrue(readByOthers(mapOf("me" to 100L, "a" to 200L, "b" to 300L), "me", 200L))
    }

    @Test
    fun groupStaysUnreadUntilEveryMemberReads() {
        assertFalse(readByOthers(mapOf("a" to 200L, "b" to 100L), "me", 200L))
    }

    @Test
    fun neverReadWithoutOtherMembers() {
        assertFalse(readByOthers(mapOf("me" to 900L), "me", 200L))
    }
}
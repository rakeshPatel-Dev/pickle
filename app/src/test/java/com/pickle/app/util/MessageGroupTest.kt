package com.pickle.app.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class MessageGroupTest {
    private val zone = ZoneId.systemDefault()

    private fun at(dayOffset: Long, hour: Int, minute: Int, second: Int = 0): Long =
        LocalDate.now(zone).minusDays(dayOffset).atTime(hour, minute, second).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun sameSenderWithinWindowGroups() {
        assertTrue(continuesMessageGroup("a", at(0, 10, 0), "a", at(0, 10, 2)))
    }

    @Test
    fun pastWindowStartsNewGroup() {
        assertFalse(continuesMessageGroup("a", at(0, 10, 0), "a", at(0, 10, 2, 1)))
    }

    @Test
    fun differentSenderStartsNewGroup() {
        assertFalse(continuesMessageGroup("a", at(0, 10, 0), "b", at(0, 10, 1)))
    }

    @Test
    fun dayChangeStartsNewGroup() {
        assertFalse(continuesMessageGroup("a", at(1, 23, 59), "a", at(0, 0, 0)))
    }

    @Test
    fun editWindowClosesAfterTwoMinutes() {
        assertTrue(isWithinEditWindow(at(0, 10, 0), at(0, 10, 1)))
        assertFalse(isWithinEditWindow(at(0, 10, 0), at(0, 10, 2, 1)))
    }
}
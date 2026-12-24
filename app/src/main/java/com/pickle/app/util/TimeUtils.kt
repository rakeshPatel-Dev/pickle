package com.pickle.app.util

import com.pickle.app.data.Message
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// Consecutive messages from one person closer than this pile into one visual group.
const val MESSAGE_GROUP_WINDOW_MS = 2 * 60_000L
const val MESSAGE_EDIT_WINDOW_MS = 2 * 60_000L
const val TYPING_TIMEOUT_MS = 4_000L
const val ONLINE_WINDOW_MS = 2 * 60_000L

// Fresh server rows win, existing realtime/cached rows fill gaps, pending locals stay last.
fun mergeMessages(server: List<Message>, existing: List<Message>, pending: List<Message>): List<Message> =
    (server + existing + pending).distinctBy { it.id }.sortedBy { it.createdAt }

// Others seen typing within the timeout, most recent first.
fun activeTypers(typing: Map<String, Long>, nowMillis: Long): List<String> =
    typing.entries
        .filter { nowMillis - it.value in 0..TYPING_TIMEOUT_MS }
        .sortedByDescending { it.value }
        .map { it.key }

fun continuesMessageGroup(prevSenderId: String?, prevTs: Long, senderId: String, ts: Long): Boolean =
    prevSenderId == senderId &&
        ts >= prevTs &&
        ts - prevTs <= MESSAGE_GROUP_WINDOW_MS &&
        formatDateHeader(prevTs) == formatDateHeader(ts)

fun isWithinEditWindow(createdAtMillis: Long, nowMillis: Long): Boolean =
    createdAtMillis > 0L && nowMillis >= createdAtMillis &&
        nowMillis - createdAtMillis <= MESSAGE_EDIT_WINDOW_MS

// True when every other member's last_read_at is at or past this message.
fun readByOthers(lastReadAt: Map<String, Long>, myId: String?, messageTs: Long): Boolean {
    if (myId == null || messageTs <= 0L) return false
    val others = lastReadAt.filterKeys { it != myId }.values
    return others.isNotEmpty() && others.all { it >= messageTs }
}

fun parseTimestamp(iso: String?): Long {
    if (iso.isNullOrBlank()) return 0L
    return runCatching { OffsetDateTime.parse(iso).toInstant().toEpochMilli() }
        .recoverCatching { Instant.parse(iso).toEpochMilli() }
        .getOrDefault(0L)
}

fun formatClock(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    val dt = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
    return dt.format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
}

fun formatHomeTime(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    val zone = ZoneId.systemDefault()
    val dt = Instant.ofEpochMilli(epochMillis).atZone(zone)
    val today = LocalDate.now(zone)
    return when (dt.toLocalDate()) {
        today -> dt.format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
        today.minusDays(1) -> "Yesterday"
        else -> dt.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
    }
}

fun formatDateHeader(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
    val today = LocalDate.now(zone)
    return when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> date.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
    }
}

fun formatRemaining(expiresAtMillis: Long, nowMillis: Long): String {
    val remaining = expiresAtMillis - nowMillis
    if (remaining <= 0) return "expired"
    val totalSeconds = remaining / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return if (minutes > 0) "${minutes}m ${seconds}s left" else "${seconds}s left"
}

fun isRecentlyActive(lastActiveIso: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
    val ms = parseTimestamp(lastActiveIso)
    return ms > 0L && nowMillis >= ms && nowMillis - ms <= ONLINE_WINDOW_MS
}

fun formatTimeAgo(lastActiveIso: String): String {
    val ms = parseTimestamp(lastActiveIso)
    if (ms <= 0) return "offline"
    val diff = System.currentTimeMillis() - ms
    return when {
        diff < 60_000 -> "just now"
        diff < 3_600_000 -> "${diff / 60_000}m ago"
        diff < 86_400_000 -> "${diff / 3_600_000}h ago"
        else -> "${diff / 86_400_000}d ago"
    }
}

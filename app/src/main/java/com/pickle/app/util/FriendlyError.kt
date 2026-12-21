package com.pickle.app.util

fun isOfflineError(e: Throwable): Boolean {
    val raw = e.message.orEmpty()
    return listOf(
        "Unable to resolve host",
        "Failed to connect",
        "timeout",
        "ConnectException",
        "UnknownHostException",
        "No address associated",
        "Network is unreachable",
        "Software caused connection abort"
    ).any { raw.contains(it, ignoreCase = true) }
}

fun friendlyError(e: Throwable, fallback: String): String {
    val raw = e.message.orEmpty()
    return when {
        isOfflineError(e) -> "You're offline. Check your connection and try again."
        raw.contains("EDIT_WINDOW_EXPIRED") -> "Too late to edit — messages can be changed for 2 minutes."
        else -> raw.ifBlank { fallback }
    }
}

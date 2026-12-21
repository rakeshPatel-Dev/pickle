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

fun friendlyError(e: Throwable, fallback: String): String =
    if (isOfflineError(e)) "You're offline. Check your connection and try again."
    else e.message.orEmpty().ifBlank { fallback }

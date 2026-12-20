package com.pickle.app.util

object ActiveChat {
    @Volatile var conversationId: String? = null
    @Volatile var appVisible: Boolean = false

    fun isViewing(conversation: String): Boolean =
        appVisible && conversationId == conversation
}

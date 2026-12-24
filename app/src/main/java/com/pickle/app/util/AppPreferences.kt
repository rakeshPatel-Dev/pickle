package com.pickle.app.util

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AppPreferences {
    private const val FILE = "pickle_prefs"
    private const val KEY_THEME = "theme_mode"
    private const val KEY_MESSAGES = "notify_messages"
    private const val KEY_PLANS = "notify_plans"
    private const val KEY_LAST_USER = "last_user_id"
    private const val KEY_MUTED_PREFIX = "muted_conversations_"

    private var prefs: SharedPreferences? = null

    var lastUserId: String? = null
        private set

    private val _themeMode = MutableStateFlow("system")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _notifyMessages = MutableStateFlow(true)
    val notifyMessages: StateFlow<Boolean> = _notifyMessages.asStateFlow()

    private val _notifyPlans = MutableStateFlow(true)
    val notifyPlans: StateFlow<Boolean> = _notifyPlans.asStateFlow()

    fun init(context: Context) {
        val p = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        prefs = p
        _themeMode.value = p.getString(KEY_THEME, "system") ?: "system"
        _notifyMessages.value = p.getBoolean(KEY_MESSAGES, true)
        _notifyPlans.value = p.getBoolean(KEY_PLANS, true)
        lastUserId = p.getString(KEY_LAST_USER, null)
    }

    fun setLastUserId(userId: String) {
        lastUserId = userId
        prefs?.edit()?.putString(KEY_LAST_USER, userId)?.apply()
    }

    fun clearLastUserId() {
        lastUserId = null
        prefs?.edit()?.remove(KEY_LAST_USER)?.apply()
    }

    fun setThemeMode(mode: String) {
        _themeMode.value = mode
        prefs?.edit()?.putString(KEY_THEME, mode)?.apply()
    }

    fun setNotifyMessages(enabled: Boolean) {
        _notifyMessages.value = enabled
        prefs?.edit()?.putBoolean(KEY_MESSAGES, enabled)?.apply()
    }

    fun setNotifyPlans(enabled: Boolean) {
        _notifyPlans.value = enabled
        prefs?.edit()?.putBoolean(KEY_PLANS, enabled)?.apply()
    }

    fun allowMessageNotifications(): Boolean = _notifyMessages.value
    fun allowPlanNotifications(): Boolean = _notifyPlans.value

    fun mutedConversations(userId: String): Set<String> =
        prefs?.getStringSet(KEY_MUTED_PREFIX + userId, emptySet())?.toSet() ?: emptySet()

    fun setMutedConversations(userId: String, conversationIds: Set<String>) {
        prefs?.edit()?.putStringSet(KEY_MUTED_PREFIX + userId, HashSet(conversationIds))?.apply()
    }

    fun setConversationMuted(userId: String, conversationId: String, muted: Boolean) {
        val current = mutedConversations(userId).toMutableSet()
        if (muted) current.add(conversationId) else current.remove(conversationId)
        setMutedConversations(userId, current)
    }

    fun isConversationMuted(userId: String, conversationId: String): Boolean =
        conversationId in mutedConversations(userId)
}

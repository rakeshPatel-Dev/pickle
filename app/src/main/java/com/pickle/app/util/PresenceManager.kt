package com.pickle.app.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.os.Handler
import android.os.Looper
import com.pickle.app.data.AuthRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.realtime.PresenceAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.realtime
import io.github.jan.supabase.realtime.track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

// Tracks who has Pickle open with an internet connection via a shared Realtime
// presence channel. Users leave the channel when backgrounded or offline.
@Singleton
class PresenceManager @Inject constructor(
    @ApplicationContext context: Context,
    private val supabase: SupabaseClient,
    private val authRepository: AuthRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val presenceRefs = mutableMapOf<String, String>()

    private val _onlineUsers = MutableStateFlow<Set<String>>(emptySet())
    val onlineUsers: StateFlow<Set<String>> = _onlineUsers.asStateFlow()

    private var appVisible = false
    private var networkOnline = isNetworkOnline(context)
    private var currentUserId: String? = null
    private var trackedUserId: String? = null
    private var trackingJob: Job? = null

    init {
        val handler = Handler(Looper.getMainLooper())
        val cm = context.getSystemService(ConnectivityManager::class.java)
        runCatching {
            cm?.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    networkOnline = true
                    sync()
                }

                override fun onLost(network: Network) {
                    networkOnline = isNetworkOnline(context)
                    sync()
                }

                override fun onUnavailable() {
                    networkOnline = false
                    sync()
                }
            }, handler)
        }
        scope.launch {
            authRepository.sessionStatus.collect {
                synchronized(lock) { currentUserId = authRepository.currentUserId() }
                sync()
            }
        }
    }

    fun setAppVisible(visible: Boolean) {
        synchronized(lock) { appVisible = visible }
        sync()
    }

    private fun sync() {
        synchronized(lock) {
            val target = currentUserId?.takeIf { appVisible && networkOnline }
            if (target == trackedUserId) return
            trackedUserId = target
            trackingJob?.cancel()
            trackingJob = null
            presenceRefs.clear()
            _onlineUsers.value = emptySet()
            if (target != null) {
                trackingJob = scope.launch { trackPresence(target) }
            }
        }
    }

    private suspend fun trackPresence(userId: String): Unit = coroutineScope {
        val channel = supabase.channel(PRESENCE_TOPIC) {
            isPrivate = true
            presence { key = userId }
        }
        try {
            launch {
                channel.presenceChangeFlow().collect { action -> applyPresence(action) }
            }
            launch {
                channel.status.collect { status ->
                    if (status != RealtimeChannel.Status.SUBSCRIBED) clearPresence()
                }
            }
            channel.subscribe(blockUntilSubscribed = true)
            channel.track(buildJsonObject { put("user_id", userId) })
            awaitCancellation()
        } finally {
            withContext(NonCancellable) {
                runCatching { channel.untrack() }
                runCatching { supabase.realtime.removeChannel(channel) }
            }
        }
    }

    private fun applyPresence(action: PresenceAction) {
        synchronized(lock) {
            action.joins.values.forEach { presence ->
                val userId = presence.state["user_id"]?.jsonPrimitive?.contentOrNull
                    ?: presence.presenceRef
                presenceRefs[presence.presenceRef] = userId
            }
            action.leaves.values.forEach { presence ->
                presenceRefs.remove(presence.presenceRef)
            }
            _onlineUsers.value = presenceRefs.values.toSet()
        }
    }

    private fun clearPresence() {
        synchronized(lock) {
            presenceRefs.clear()
            _onlineUsers.value = emptySet()
        }
    }

    private companion object {
        const val PRESENCE_TOPIC = "pickle-presence"
    }
}

package com.pickle.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pickle.app.data.AuthRepository
import com.pickle.app.data.local.OfflineCache
import com.pickle.app.util.AppPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RootViewModel @Inject constructor(
    authRepository: AuthRepository,
    private val offlineCache: OfflineCache
) : ViewModel() {
    val sessionStatus: StateFlow<SessionStatus> = authRepository.sessionStatus
    val startupUserId: String? = AppPreferences.lastUserId

    private val _startupReady = MutableStateFlow(false)
    val startupReady: StateFlow<Boolean> = _startupReady.asStateFlow()

    init {
        viewModelScope.launch {
            offlineCache.preload()
            _startupReady.value = true
        }
    }

    fun clearCachedSession() {
        AppPreferences.clearLastUserId()
        viewModelScope.launch { runCatching { offlineCache.clearAll() } }
    }
}

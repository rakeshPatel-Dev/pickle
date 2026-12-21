package com.pickle.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pickle.app.data.AuthRepository
import com.pickle.app.data.Profile
import com.pickle.app.util.PresenceManager
import com.pickle.app.util.friendlyError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val loading: Boolean = true,
    val profile: Profile? = null,
    val allProfiles: List<Profile> = emptyList(),
    val saving: Boolean = false,
    val savedMessage: String? = null,
    val error: String? = null,
    val passwordSaving: Boolean = false,
    val passwordMessage: String? = null,
    val passwordError: String? = null
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    presenceManager: PresenceManager
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()
    val onlineUsers: StateFlow<Set<String>> = presenceManager.onlineUsers

    init {
        val myId = authRepository.currentUserId()
        if (myId != null) {
            viewModelScope.launch {
                val allProfiles = runCatching { authRepository.fetchProfiles() }.getOrDefault(emptyList())
                runCatching { authRepository.fetchProfile(myId) }
                    .onSuccess { p ->
                        _state.update { it.copy(loading = false, profile = p, allProfiles = allProfiles) }
                    }
                    .onFailure { e ->
                        _state.update {
                            it.copy(
                                loading = false,
                                allProfiles = allProfiles,
                                error = friendlyError(e, "Could not load profile")
                            )
                        }
                    }
            }
        } else {
            _state.update { it.copy(loading = false) }
        }
    }

    fun updateDisplayName(name: String) {
        val myId = authRepository.currentUserId() ?: return
        if (name.trim().isEmpty()) {
            _state.update { it.copy(error = "Display name can't be empty.") }
            return
        }
        _state.update { it.copy(saving = true, error = null, savedMessage = null) }
        viewModelScope.launch {
            runCatching { authRepository.updateDisplayName(myId, name) }
                .onSuccess { p ->
                    _state.update { it.copy(saving = false, profile = p, savedMessage = "Saved!") }
                }
                .onFailure { e ->
                    _state.update { it.copy(saving = false, error = friendlyError(e, "Could not save")) }
                }
        }
    }

    fun changePassword(password: String, confirm: String) {
        val error = when {
            password.length < 6 -> "Password needs at least 6 characters."
            password != confirm -> "Passwords don't match."
            else -> null
        }
        if (error != null) {
            _state.update { it.copy(passwordError = error, passwordMessage = null) }
            return
        }
        _state.update { it.copy(passwordSaving = true, passwordError = null, passwordMessage = null) }
        viewModelScope.launch {
            runCatching { authRepository.updatePassword(password) }
                .onSuccess {
                    _state.update { it.copy(passwordSaving = false, passwordMessage = "Password updated!") }
                }
                .onFailure { e ->
                    _state.update {
                        it.copy(passwordSaving = false, passwordError = friendlyError(e, "Could not update password"))
                    }
                }
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
        }
    }
}

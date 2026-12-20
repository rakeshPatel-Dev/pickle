package com.pickle.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pickle.app.data.AuthRepository
import com.pickle.app.data.Profile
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
    val saving: Boolean = false,
    val savedMessage: String? = null,
    val error: String? = null
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    init {
        val myId = authRepository.currentUserId()
        if (myId != null) {
            viewModelScope.launch {
                runCatching { authRepository.fetchProfile(myId) }
                    .onSuccess { p -> _state.update { it.copy(loading = false, profile = p) } }
                    .onFailure { e -> _state.update { it.copy(loading = false, error = e.message) } }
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
                    _state.update { it.copy(saving = false, profile = p, savedMessage = "Saved! ✨") }
                }
                .onFailure { e ->
                    _state.update { it.copy(saving = false, error = e.message ?: "Could not save") }
                }
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
        }
    }
}

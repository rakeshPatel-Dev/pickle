package com.pickle.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pickle.app.data.AuthRepository
import com.pickle.app.util.friendlyError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthUiState(
    val isRegister: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun toggleMode() = _state.update { it.copy(isRegister = !it.isRegister, error = null) }

    fun clearError() = _state.update { it.copy(error = null) }

    fun login(username: String, password: String) {
        if (username.isBlank() || password.isBlank()) {
            _state.update { it.copy(error = "Enter your username and password.") }
            return
        }
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            authRepository.login(username, password)
                .onSuccess { _state.update { it.copy(loading = false) } }
                .onFailure { e ->
                    _state.update { it.copy(loading = false, error = friendlyError(e, "Login failed")) }
                }
        }
    }

    fun register(username: String, displayName: String, password: String, inviteCode: String) {
        val clean = username.trim().lowercase()
        val error = when {
            !Regex("^[a-z0-9_]{3,20}$").matches(clean) ->
                "Use 3 to 20 letters, numbers or underscores."
            displayName.trim().isEmpty() -> "Add a display name."
            password.length < 6 -> "Password needs at least 6 characters."
            inviteCode.trim().isEmpty() -> "Enter the invite code."
            else -> null
        }
        if (error != null) {
            _state.update { it.copy(error = error) }
            return
        }
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            authRepository.register(clean, displayName, password, inviteCode)
                .onSuccess { _state.update { it.copy(loading = false) } }
                .onFailure { e ->
                    _state.update { it.copy(loading = false, error = friendlyError(e, "Sign up failed")) }
                }
        }
    }
}

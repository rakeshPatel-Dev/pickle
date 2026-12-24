package com.pickle.app.ui.profile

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

data class ChangePasswordUiState(
    val saving: Boolean = false,
    val message: String? = null,
    val error: String? = null
)

@HiltViewModel
class ChangePasswordViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ChangePasswordUiState())
    val state: StateFlow<ChangePasswordUiState> = _state.asStateFlow()

    fun changePassword(password: String, confirm: String) {
        val error = when {
            password.length < 6 -> "Password needs at least 6 characters."
            password != confirm -> "Passwords don't match."
            else -> null
        }
        if (error != null) {
            _state.update { it.copy(error = error, message = null) }
            return
        }
        _state.update { it.copy(saving = true, error = null, message = null) }
        viewModelScope.launch {
            runCatching { authRepository.updatePassword(password) }
                .onSuccess {
                    _state.update { it.copy(saving = false, message = "Password updated!") }
                }
                .onFailure { e ->
                    _state.update {
                        it.copy(saving = false, error = friendlyError(e, "Could not update password"))
                    }
                }
        }
    }
}

package com.pickle.app.ui.gmail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pickle.app.data.AuthRepository
import com.pickle.app.data.GmailAccount
import com.pickle.app.data.GmailBotRepository
import com.pickle.app.util.friendlyError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GmailBotUiState(
    val accounts: List<GmailAccount> = emptyList(),
    val loading: Boolean = true,
    val connecting: Boolean = false,
    val disconnectingId: String? = null,
    val error: String? = null,
    val message: String? = null,
    val connectUrl: String? = null
)

@HiltViewModel
class GmailBotViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val gmailBotRepository: GmailBotRepository
) : ViewModel() {

    private val _state = MutableStateFlow(GmailBotUiState())
    val state: StateFlow<GmailBotUiState> = _state.asStateFlow()

    init {
        refreshAccounts()
    }

    fun refreshAccounts() {
        if (authRepository.currentUserId() == null) {
            _state.update { it.copy(loading = false) }
            return
        }
        _state.update { it.copy(loading = it.accounts.isEmpty(), error = null) }
        viewModelScope.launch {
            runCatching { gmailBotRepository.fetchAccounts() }
                .onSuccess { accounts ->
                    _state.update {
                        it.copy(accounts = accounts, loading = false, error = null)
                    }
                }
                .onFailure { e ->
                    _state.update {
                        it.copy(loading = false, error = friendlyError(e, "Could not load Gmail accounts"))
                    }
                }
        }
    }

    fun startConnect() {
        if (_state.value.connecting) return
        _state.update { it.copy(connecting = true, error = null, message = null) }
        viewModelScope.launch {
            runCatching { gmailBotRepository.connectUrl() }
                .onSuccess { url ->
                    _state.update { it.copy(connecting = false, connectUrl = url) }
                }
                .onFailure { e ->
                    _state.update {
                        it.copy(connecting = false, error = friendlyError(e, "Could not start Gmail connection"))
                    }
                }
        }
    }

    fun clearConnectUrl() {
        _state.update { it.copy(connectUrl = null) }
    }

    fun setError(message: String) {
        _state.update { it.copy(error = message) }
    }

    fun disconnect(id: String) {
        if (_state.value.disconnectingId != null) return
        _state.update { it.copy(disconnectingId = id, error = null, message = null) }
        viewModelScope.launch {
            runCatching { gmailBotRepository.disconnect(id) }
                .onSuccess {
                    _state.update { current ->
                        current.copy(
                            disconnectingId = null,
                            accounts = current.accounts.filterNot { it.id == id },
                            message = "Gmail account disconnected."
                        )
                    }
                }
                .onFailure { e ->
                    _state.update {
                        it.copy(disconnectingId = null, error = friendlyError(e, "Could not disconnect Gmail"))
                    }
                }
        }
    }
}

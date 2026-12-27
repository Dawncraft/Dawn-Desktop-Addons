package io.github.dawncraft.desktopaddons.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.dawncraft.desktopaddons.AppStorage
import io.github.dawncraft.desktopaddons.api.UserApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val account: String = AppStorage.username.orEmpty(),
    val password: String = "",
    val passwordVisible: Boolean = false,
    val isLoggingIn: Boolean = false,
)

class LoginViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun updateAccount(value: String) {
        _uiState.update { it.copy(account = value) }
    }

    fun updatePassword(value: String) {
        _uiState.update { it.copy(password = value) }
    }

    fun togglePasswordVisible() {
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun login(onResult: (UserApi.LoginResult) -> Unit) {
        val state = _uiState.value
        if (state.isLoggingIn) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingIn = true) }
            val result = UserApi.login(state.account.trim(), state.password)
            _uiState.update { it.copy(isLoggingIn = false) }
            onResult(result)
        }
    }
}

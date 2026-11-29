package com.iset.resqlink.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iset.resqlink.data.local.SessionStore
import com.iset.resqlink.data.model.RegisterRequest
import com.iset.resqlink.data.model.Roles
import com.iset.resqlink.data.model.UserProfile
import com.iset.resqlink.data.repository.AuthRepository
import com.iset.resqlink.util.ApiResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val loading: Boolean = false,
    val error: String? = null,
    val info: String? = null,
    val loggedInUser: UserProfile? = null,
    /** Token received in development mode after "forgot password" (no email server). */
    val resetToken: String? = null
)

class AuthViewModel(
    private val repo: AuthRepository,
    private val sessionStore: SessionStore
) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    val lastEmail = sessionStore.lastEmail.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val baseUrl = sessionStore.baseUrl.stateIn(viewModelScope, SharingStarted.Eagerly, "")

    fun clearMessages() = _state.update { it.copy(error = null, info = null) }

    fun login(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _state.update { it.copy(error = "Please enter your email and password.") }
            return
        }
        authenticate { repo.login(email, password) }
    }

    fun register(
        fullName: String, email: String, password: String, role: String,
        phone: String, location: String,
        associationName: String, registrationNumber: String, associationDescription: String
    ) {
        val error = when {
            fullName.isBlank() -> "Please enter your full name."
            !android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() -> "Please enter a valid email."
            password.length < 6 -> "The password needs at least 6 characters."
            role == Roles.COORDINATOR && associationName.isBlank() -> "Please enter the association name."
            else -> null
        }
        if (error != null) {
            _state.update { it.copy(error = error) }
            return
        }
        val isCoordinator = role == Roles.COORDINATOR
        authenticate {
            repo.register(
                RegisterRequest(
                    fullName = fullName.trim(), email = email.trim(), password = password, role = role,
                    phone = phone.ifBlank { null }, location = location.ifBlank { null },
                    associationName = if (isCoordinator) associationName.trim() else null,
                    registrationNumber = if (isCoordinator) registrationNumber.ifBlank { null } else null,
                    associationDescription = if (isCoordinator) associationDescription.ifBlank { null } else null
                )
            )
        }
    }

    private fun authenticate(block: suspend () -> ApiResult<UserProfile>) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val r = block()) {
                is ApiResult.Success -> _state.update { it.copy(loading = false, loggedInUser = r.data) }
                is ApiResult.Error -> _state.update { it.copy(loading = false, error = r.message) }
            }
        }
    }

    fun forgotPassword(email: String) {
        if (email.isBlank()) {
            _state.update { it.copy(error = "Please enter your email.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, info = null) }
            when (val r = repo.forgotPassword(email)) {
                is ApiResult.Success -> _state.update {
                    it.copy(loading = false, info = r.data.message ?: "Check your email.", resetToken = r.data.resetToken)
                }
                is ApiResult.Error -> _state.update { it.copy(loading = false, error = r.message) }
            }
        }
    }

    fun resetPassword(token: String, newPassword: String) {
        if (token.isBlank() || newPassword.length < 6) {
            _state.update { it.copy(error = "Enter the code and a new password (6 characters or more).") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val r = repo.resetPassword(token, newPassword)) {
                is ApiResult.Success -> _state.update {
                    it.copy(loading = false, info = "Password changed. You can sign in now.", resetToken = null)
                }
                is ApiResult.Error -> _state.update { it.copy(loading = false, error = r.message) }
            }
        }
    }

    fun saveBaseUrl(url: String) = viewModelScope.launch { sessionStore.setBaseUrl(url) }
}

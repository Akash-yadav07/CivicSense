package com.civicsense.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

import com.civicsense.app.data.AuthRepository
import com.civicsense.app.data.Role
import com.civicsense.app.data.UserProfile

import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import com.civicsense.app.BuildConfig

data class AuthUiState(
    val initializing: Boolean = true,
    val loading: Boolean = false,
    val profile: UserProfile? = null,
    val error: String? = null
)

class AuthViewModel(private val repo: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val user = repo.currentUser
            if (user == null) {
                _state.update { it.copy(initializing = false) }
            } else {
                val profile = runCatching { withTimeoutOrNull(8_000) { repo.loadProfile(user.uid) } }.getOrNull()
                    ?: UserProfile(uid = user.uid, name = user.displayName ?: "", email = user.email ?: "")
                _state.update { it.copy(initializing = false, profile = profile) }
                registerToken(profile.uid)
            }
        }
    }

    fun login(email: String, password: String) = launchAuth {
        repo.login(email.trim(), password)
    }

    fun register(name: String, email: String, password: String, wantsAuthority: Boolean, code: String) {
        if (name.isBlank()) return setError("Please enter your name")
        if (wantsAuthority && code.trim() != BuildConfig.AUTHORITY_CODE) return setError("Invalid authority access code")
        launchAuth {
            repo.register(name.trim(), email.trim(), password, if (wantsAuthority) Role.AUTHORITY else Role.CITIZEN)
        }
    }

    fun logout() {
        repo.logout()
        _state.update { AuthUiState(initializing = false) }
    }

    fun clearError() = _state.update { it.copy(error = null) }

    private fun setError(msg: String) = _state.update { it.copy(error = msg) }

    private fun launchAuth(block: suspend () -> UserProfile) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                val profile = withTimeoutOrNull(30_000) { block() }
                if (profile == null) {
                    _state.update {
                        it.copy(
                            loading = false,
                            error = "Timed out. Check your internet and that Firebase Authentication and Firestore are set up."
                        )
                    }
                } else {
                    _state.update { it.copy(loading = false, profile = profile) }
                    registerToken(profile.uid)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _state.update { it.copy(loading = false, error = e.localizedMessage ?: "Something went wrong") }
            }
        }
    }

    private suspend fun registerToken(uid: String) {
        runCatching { repo.saveFcmToken(uid, FirebaseMessaging.getInstance().token.await()) }
    }
}
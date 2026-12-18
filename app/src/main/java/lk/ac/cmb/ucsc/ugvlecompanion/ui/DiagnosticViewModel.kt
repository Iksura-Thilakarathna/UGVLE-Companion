package lk.ac.cmb.ucsc.ugvlecompanion.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.DiagnosticReport
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.DiagnosticStageState
import lk.ac.cmb.ucsc.ugvlecompanion.data.repository.MoodleDiagnosticRepository

class DiagnosticViewModel(
    private val repository: MoodleDiagnosticRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        DiagnosticUiState(
            report = DiagnosticReport(
                authState = if (repository.hasStoredToken()) {
                    DiagnosticStageState.SUCCESS
                } else {
                    DiagnosticStageState.IDLE
                },
                authStatusMessage = if (repository.hasStoredToken()) {
                    "Encrypted session token present — tap Retry to test REST API or Logout to clear"
                } else {
                    "Not connected"
                },
                hasStoredToken = repository.hasStoredToken()
            )
        )
    )
    val uiState: StateFlow<DiagnosticUiState> = _uiState.asStateFlow()

    fun onUsernameChanged(value: String) {
        _uiState.update { it.copy(username = value, inputError = null) }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update { it.copy(password = value, inputError = null) }
    }

    fun onTogglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun connectToUgvle() {
        val current = _uiState.value
        if (current.isLoading) return

        val trimmedUsername = current.username.trim()
        val rawPassword = current.password

        if (trimmedUsername.isEmpty()) {
            _uiState.update { it.copy(inputError = "Enter your UGVLE username.") }
            return
        }
        if (rawPassword.isEmpty()) {
            _uiState.update { it.copy(inputError = "Enter your UGVLE password.") }
            return
        }

        // Clear the password field from UI state immediately once submitted for authentication.
        _uiState.update {
            it.copy(
                password = "",
                isPasswordVisible = false,
                isLoading = true,
                inputError = null
            )
        }

        viewModelScope.launch {
            try {
                val finalReport = repository.runFullDiagnostic(
                    username = trimmedUsername,
                    password = rawPassword
                ) { progressReport ->
                    _uiState.update { state ->
                        state.copy(report = progressReport)
                    }
                }
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        password = "",
                        report = finalReport
                    )
                }
            } finally {
                _uiState.update { it.copy(isLoading = false, password = "") }
            }
        }
    }

    fun retryDiagnostic() {
        val current = _uiState.value
        if (current.isLoading) return

        if (repository.hasStoredToken()) {
            _uiState.update { it.copy(isLoading = true, inputError = null) }
            viewModelScope.launch {
                try {
                    val report = repository.retryRestDiagnosticWithStoredToken { progressReport ->
                        _uiState.update { state ->
                            state.copy(report = progressReport)
                        }
                    }
                    _uiState.update { state ->
                        state.copy(isLoading = false, report = report)
                    }
                } finally {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        } else if (current.username.isNotBlank() && current.password.isNotEmpty()) {
            connectToUgvle()
        } else {
            _uiState.update {
                it.copy(
                    inputError = "No active token stored. Enter your UGVLE username and password to connect."
                )
            }
        }
    }

    fun logout() {
        if (_uiState.value.isLoading) return
        val clearedReport = repository.logout()
        _uiState.update {
            DiagnosticUiState(
                username = "",
                password = "",
                isPasswordVisible = false,
                isLoading = false,
                inputError = null,
                report = clearedReport
            )
        }
    }

    class Factory(
        private val repository: MoodleDiagnosticRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(DiagnosticViewModel::class.java)) {
                return DiagnosticViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

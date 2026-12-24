package lk.ac.cmb.ucsc.ugvlecompanion.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.DiagnosticReport
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.DiagnosticStageState
import lk.ac.cmb.ucsc.ugvlecompanion.data.repository.MoodleDiagnosticRepository
import lk.ac.cmb.ucsc.ugvlecompanion.security.BiometricAvailability
import lk.ac.cmb.ucsc.ugvlecompanion.security.BiometricPreferences
import lk.ac.cmb.ucsc.ugvlecompanion.security.InMemoryBiometricPreferences

class DiagnosticViewModel(
    private val repository: MoodleDiagnosticRepository,
    private val biometricPreferences: BiometricPreferences = InMemoryBiometricPreferences(),
    initialBiometricAvailability: BiometricAvailability = BiometricAvailability.UNAVAILABLE
) : ViewModel() {

    private val initialHasToken = repository.hasStoredToken()
    private val initialLockEnabled = biometricPreferences.isBiometricLockEnabled() &&
        initialBiometricAvailability == BiometricAvailability.AVAILABLE
    private val initialUnlocked = !(initialHasToken && initialLockEnabled)

    private val _uiState = MutableStateFlow(
        DiagnosticUiState(
            biometricAvailability = initialBiometricAvailability,
            isBiometricLockEnabled = initialLockEnabled,
            isSessionUnlocked = initialUnlocked,
            biometricStatusMessage = buildBiometricMessage(
                availability = initialBiometricAvailability,
                lockEnabled = initialLockEnabled,
                hasToken = initialHasToken,
                unlocked = initialUnlocked
            ),
            report = initialReport(initialHasToken, initialUnlocked)
        )
    )
    val uiState: StateFlow<DiagnosticUiState> = _uiState.asStateFlow()

    private val _biometricPromptEvents = MutableSharedFlow<BiometricPromptRequest>(extraBufferCapacity = 1)
    val biometricPromptEvents: SharedFlow<BiometricPromptRequest> = _biometricPromptEvents.asSharedFlow()

    fun refreshBiometricAvailability(availability: BiometricAvailability) {
        _uiState.update { state ->
            val hasToken = repository.hasStoredToken()
            val lockEnabled = biometricPreferences.isBiometricLockEnabled() &&
                availability == BiometricAvailability.AVAILABLE
            val unlocked = if (!hasToken || !lockEnabled) true else state.isSessionUnlocked
            state.copy(
                biometricAvailability = availability,
                isBiometricLockEnabled = lockEnabled,
                isSessionUnlocked = unlocked,
                biometricStatusMessage = buildBiometricMessage(
                    availability = availability,
                    lockEnabled = lockEnabled,
                    hasToken = hasToken,
                    unlocked = unlocked
                )
            )
        }
    }

    fun onUsernameChanged(value: String) {
        _uiState.update { it.copy(username = value, inputError = null) }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update { it.copy(password = value, inputError = null) }
    }

    fun onTogglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun onToggleBiometricLock(enabled: Boolean) {
        val current = _uiState.value
        if (current.isLoading) return

        if (enabled) {
            when (current.biometricAvailability) {
                BiometricAvailability.AVAILABLE -> {
                    _biometricPromptEvents.tryEmit(BiometricPromptRequest.ENABLE_LOCK)
                }
                BiometricAvailability.NONE_ENROLLED -> {
                    _uiState.update {
                        it.copy(
                            biometricStatusMessage = "Enroll a fingerprint or biometric in Android Settings first."
                        )
                    }
                }
                BiometricAvailability.NO_HARDWARE,
                BiometricAvailability.UNAVAILABLE -> {
                    _uiState.update {
                        it.copy(biometricStatusMessage = current.biometricAvailability.summary)
                    }
                }
            }
        } else {
            if (current.report.hasStoredToken && !current.isSessionUnlocked &&
                current.biometricAvailability == BiometricAvailability.AVAILABLE
            ) {
                _biometricPromptEvents.tryEmit(BiometricPromptRequest.DISABLE_LOCK)
            } else {
                biometricPreferences.setBiometricLockEnabled(false)
                _uiState.update {
                    it.copy(
                        isBiometricLockEnabled = false,
                        isSessionUnlocked = true,
                        biometricStatusMessage = buildBiometricMessage(
                            availability = it.biometricAvailability,
                            lockEnabled = false,
                            hasToken = it.report.hasStoredToken,
                            unlocked = true
                        )
                    )
                }
            }
        }
    }

    fun requestUnlockWithBiometrics() {
        val current = _uiState.value
        if (current.isLoading) return
        if (current.biometricAvailability != BiometricAvailability.AVAILABLE) {
            _uiState.update {
                it.copy(biometricStatusMessage = current.biometricAvailability.summary)
            }
            return
        }
        val request = if (current.report.hasStoredToken && !current.isSessionUnlocked) {
            BiometricPromptRequest.UNLOCK_SESSION
        } else {
            BiometricPromptRequest.VERIFY_ONLY
        }
        _biometricPromptEvents.tryEmit(request)
    }

    fun onBiometricPromptResult(
        request: BiometricPromptRequest,
        succeeded: Boolean,
        errorMessage: String? = null
    ) {
        if (!succeeded) {
            _uiState.update { state ->
                state.copy(
                    biometricStatusMessage = errorMessage
                        ?: "Biometric verification cancelled"
                )
            }
            return
        }

        when (request) {
            BiometricPromptRequest.ENABLE_LOCK -> {
                biometricPreferences.setBiometricLockEnabled(true)
                _uiState.update { state ->
                    state.copy(
                        isBiometricLockEnabled = true,
                        isSessionUnlocked = true,
                        biometricStatusMessage = "Fingerprint / Biometric lock enabled"
                    )
                }
            }
            BiometricPromptRequest.DISABLE_LOCK -> {
                biometricPreferences.setBiometricLockEnabled(false)
                _uiState.update { state ->
                    state.copy(
                        isBiometricLockEnabled = false,
                        isSessionUnlocked = true,
                        biometricStatusMessage = "Fingerprint / Biometric lock disabled"
                    )
                }
            }
            BiometricPromptRequest.UNLOCK_SESSION -> {
                _uiState.update { state ->
                    state.copy(
                        isSessionUnlocked = true,
                        biometricStatusMessage = "Session unlocked via fingerprint / biometrics",
                        report = state.report.copy(
                            authStatusMessage = "Session unlocked — testing REST API"
                        )
                    )
                }
                if (repository.hasStoredToken()) {
                    executeRetryWithStoredToken()
                }
            }
            BiometricPromptRequest.VERIFY_ONLY -> {
                _uiState.update { state ->
                    state.copy(
                        isSessionUnlocked = true,
                        biometricStatusMessage = "Biometric verification succeeded"
                    )
                }
            }
        }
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
                    val unlocked = true
                    state.copy(
                        isLoading = false,
                        password = "",
                        isSessionUnlocked = unlocked,
                        biometricStatusMessage = buildBiometricMessage(
                            availability = state.biometricAvailability,
                            lockEnabled = state.isBiometricLockEnabled,
                            hasToken = finalReport.hasStoredToken,
                            unlocked = unlocked
                        ),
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
            if (current.isBiometricLockEnabled && !current.isSessionUnlocked) {
                if (current.biometricAvailability == BiometricAvailability.AVAILABLE) {
                    _biometricPromptEvents.tryEmit(BiometricPromptRequest.UNLOCK_SESSION)
                } else {
                    _uiState.update {
                        it.copy(
                            inputError = "Biometric unlock unavailable on this device. Sign in with password or Logout."
                        )
                    }
                }
                return
            }
            executeRetryWithStoredToken()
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

    private fun executeRetryWithStoredToken() {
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
    }

    fun logout() {
        if (_uiState.value.isLoading) return
        val clearedReport = repository.logout()
        _uiState.update { state ->
            DiagnosticUiState(
                username = "",
                password = "",
                isPasswordVisible = false,
                isLoading = false,
                inputError = null,
                biometricAvailability = state.biometricAvailability,
                isBiometricLockEnabled = state.isBiometricLockEnabled,
                isSessionUnlocked = true,
                biometricStatusMessage = buildBiometricMessage(
                    availability = state.biometricAvailability,
                    lockEnabled = state.isBiometricLockEnabled,
                    hasToken = false,
                    unlocked = true
                ),
                report = clearedReport
            )
        }
    }

    class Factory(
        private val repository: MoodleDiagnosticRepository,
        private val biometricPreferences: BiometricPreferences = InMemoryBiometricPreferences(),
        private val initialBiometricAvailability: BiometricAvailability = BiometricAvailability.UNAVAILABLE
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(DiagnosticViewModel::class.java)) {
                return DiagnosticViewModel(
                    repository = repository,
                    biometricPreferences = biometricPreferences,
                    initialBiometricAvailability = initialBiometricAvailability
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }

    companion object {
        private fun initialReport(hasToken: Boolean, unlocked: Boolean): DiagnosticReport {
            return when {
                hasToken && !unlocked -> DiagnosticReport(
                    authState = DiagnosticStageState.SUCCESS,
                    authStatusMessage = "Encrypted token stored — unlock with fingerprint or biometrics",
                    restApiState = DiagnosticStageState.IDLE,
                    restApiStatusMessage = "Locked pending biometric verification",
                    hasStoredToken = true
                )
                hasToken -> DiagnosticReport(
                    authState = DiagnosticStageState.SUCCESS,
                    authStatusMessage = "Encrypted session token present — tap Retry to test REST API or Logout to clear",
                    hasStoredToken = true
                )
                else -> DiagnosticReport(hasStoredToken = false)
            }
        }

        private fun buildBiometricMessage(
            availability: BiometricAvailability,
            lockEnabled: Boolean,
            hasToken: Boolean,
            unlocked: Boolean
        ): String {
            return when {
                availability != BiometricAvailability.AVAILABLE -> availability.summary
                lockEnabled && hasToken && !unlocked -> "Session locked — fingerprint / biometric verification required"
                lockEnabled -> "Fingerprint / Biometric lock enabled"
                else -> "Fingerprint / Biometric ready (lock optional)"
            }
        }
    }
}

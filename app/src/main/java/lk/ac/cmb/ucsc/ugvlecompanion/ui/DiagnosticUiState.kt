package lk.ac.cmb.ucsc.ugvlecompanion.ui

import lk.ac.cmb.ucsc.ugvlecompanion.data.model.DiagnosticReport
import lk.ac.cmb.ucsc.ugvlecompanion.security.BiometricAvailability

enum class BiometricPromptRequest(
    val title: String,
    val subtitle: String
) {
    UNLOCK_SESSION(
        title = "Unlock UGVLE Session",
        subtitle = "Verify your fingerprint or biometrics to access your stored token"
    ),
    ENABLE_LOCK(
        title = "Enable Fingerprint / Biometric Lock",
        subtitle = "Confirm your fingerprint or biometrics to protect stored session access"
    ),
    DISABLE_LOCK(
        title = "Disable Fingerprint / Biometric Lock",
        subtitle = "Verify your identity before disabling biometric session protection"
    ),
    VERIFY_ONLY(
        title = "Biometric Authentication Check",
        subtitle = "Confirm fingerprint or biometric recognition on this device"
    )
}

data class DiagnosticUiState(
    val username: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val inputError: String? = null,
    val biometricAvailability: BiometricAvailability = BiometricAvailability.UNAVAILABLE,
    val isBiometricLockEnabled: Boolean = false,
    val isSessionUnlocked: Boolean = true,
    val biometricStatusMessage: String = BiometricAvailability.UNAVAILABLE.summary,
    val report: DiagnosticReport = DiagnosticReport()
)

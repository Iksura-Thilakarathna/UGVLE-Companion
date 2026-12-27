package lk.ac.cmb.ucsc.ugvlecompanion.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle

enum class BiometricAvailability(val summary: String) {
    AVAILABLE("Fingerprint / Biometric ready"),
    NONE_ENROLLED("No fingerprint or biometric enrolled on device"),
    NO_HARDWARE("No biometric hardware available"),
    UNAVAILABLE("Biometric authentication currently unavailable")
}

interface BiometricPreferences {
    fun isBiometricLockEnabled(): Boolean
    fun setBiometricLockEnabled(enabled: Boolean)
}

class SharedPreferencesBiometricPreferences(context: Context) : BiometricPreferences {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    override fun isBiometricLockEnabled(): Boolean {
        return prefs.getBoolean(KEY_BIOMETRIC_LOCK_ENABLED, false)
    }

    override fun setBiometricLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_LOCK_ENABLED, enabled).apply()
    }

    companion object {
        private const val PREFS_NAME = "ugvle_biometric_prefs"
        private const val KEY_BIOMETRIC_LOCK_ENABLED = "biometric_lock_enabled"
    }
}

class InMemoryBiometricPreferences(initialEnabled: Boolean = false) : BiometricPreferences {
    private var enabled = initialEnabled
    override fun isBiometricLockEnabled(): Boolean = enabled
    override fun setBiometricLockEnabled(enabled: Boolean) {
        this.enabled = enabled
    }
}

object BiometricAuthManager {

    private const val ALLOWED_AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK

    fun checkAvailability(context: Context): BiometricAvailability {
        val biometricManager = BiometricManager.from(context.applicationContext)
        return when (biometricManager.canAuthenticate(ALLOWED_AUTHENTICATORS)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NONE_ENROLLED
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
            BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED -> BiometricAvailability.NO_HARDWARE
            else -> BiometricAvailability.UNAVAILABLE
        }
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onCancelled: () -> Unit
    ) {
        if (!activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) ||
            activity.isFinishing ||
            activity.isDestroyed
        ) {
            onCancelled()
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                when (errorCode) {
                    BiometricPrompt.ERROR_USER_CANCELED,
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                    BiometricPrompt.ERROR_CANCELED -> onCancelled()
                    BiometricPrompt.ERROR_LOCKOUT,
                    BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> {
                        onError("Too many failed biometric attempts. Try again later or sign in with password.")
                    }
                    BiometricPrompt.ERROR_NO_BIOMETRICS -> {
                        onError("No fingerprint or biometric is enrolled on this device.")
                    }
                    else -> {
                        val safeMessage = SensitiveDataSanitizer
                            .sanitizeMessage(errString.toString())
                            .ifEmpty { "Biometric authentication failed." }
                        onError(safeMessage)
                    }
                }
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                // BiometricPrompt shows inline "Not recognized" feedback and lets the user retry.
            }
        }

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText("Cancel")
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            .build()

        try {
            BiometricPrompt(activity, executor, callback).authenticate(promptInfo)
        } catch (_: IllegalStateException) {
            onCancelled()
        } catch (e: Exception) {
            val safeMessage = SensitiveDataSanitizer
                .sanitizeMessage(e.message)
                .ifEmpty { "Unable to start biometric prompt." }
            onError(safeMessage)
        }
    }
}

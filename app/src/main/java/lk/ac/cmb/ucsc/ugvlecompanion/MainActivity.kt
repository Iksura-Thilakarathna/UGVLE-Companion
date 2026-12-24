package lk.ac.cmb.ucsc.ugvlecompanion

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lk.ac.cmb.ucsc.ugvlecompanion.data.network.AndroidNetworkMonitor
import lk.ac.cmb.ucsc.ugvlecompanion.data.network.MoodleDiagnosticApiClient
import lk.ac.cmb.ucsc.ugvlecompanion.data.repository.MoodleDiagnosticRepository
import lk.ac.cmb.ucsc.ugvlecompanion.security.BiometricAuthManager
import lk.ac.cmb.ucsc.ugvlecompanion.security.KeystoreTokenStorage
import lk.ac.cmb.ucsc.ugvlecompanion.security.SharedPreferencesBiometricPreferences
import lk.ac.cmb.ucsc.ugvlecompanion.ui.DiagnosticScreen
import lk.ac.cmb.ucsc.ugvlecompanion.ui.DiagnosticViewModel
import lk.ac.cmb.ucsc.ugvlecompanion.ui.theme.UgvleCompanionTheme

class MainActivity : FragmentActivity() {

    private val repository by lazy {
        MoodleDiagnosticRepository(
            apiClient = MoodleDiagnosticApiClient(),
            tokenStorage = KeystoreTokenStorage(applicationContext),
            networkMonitor = AndroidNetworkMonitor(applicationContext)
        )
    }

    private val biometricPreferences by lazy {
        SharedPreferencesBiometricPreferences(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialBiometricAvailability = BiometricAuthManager.checkAvailability(applicationContext)

        setContent {
            UgvleCompanionTheme {
                val vm: DiagnosticViewModel = viewModel(
                    factory = DiagnosticViewModel.Factory(
                        repository = repository,
                        biometricPreferences = biometricPreferences,
                        initialBiometricAvailability = initialBiometricAvailability
                    )
                )
                val uiState by vm.uiState.collectAsStateWithLifecycle()

                LaunchedEffect(vm) {
                    vm.refreshBiometricAvailability(
                        BiometricAuthManager.checkAvailability(applicationContext)
                    )
                    vm.biometricPromptEvents.collect { request ->
                        BiometricAuthManager.authenticate(
                            activity = this@MainActivity,
                            title = request.title,
                            subtitle = request.subtitle,
                            onSuccess = {
                                vm.onBiometricPromptResult(request, succeeded = true)
                            },
                            onError = { message ->
                                vm.onBiometricPromptResult(
                                    request = request,
                                    succeeded = false,
                                    errorMessage = message
                                )
                            },
                            onCancelled = {
                                vm.onBiometricPromptResult(
                                    request = request,
                                    succeeded = false,
                                    errorMessage = "Biometric prompt cancelled"
                                )
                            }
                        )
                    }
                }

                DiagnosticScreen(
                    uiState = uiState,
                    onUsernameChange = vm::onUsernameChanged,
                    onPasswordChange = vm::onPasswordChanged,
                    onTogglePasswordVisibility = vm::onTogglePasswordVisibility,
                    onConnectClick = vm::connectToUgvle,
                    onRetryClick = vm::retryDiagnostic,
                    onLogoutClick = vm::logout,
                    onToggleBiometricLock = vm::onToggleBiometricLock,
                    onBiometricVerifyClick = vm::requestUnlockWithBiometrics
                )
            }
        }
    }
}

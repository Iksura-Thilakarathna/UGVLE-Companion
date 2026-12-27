package lk.ac.cmb.ucsc.ugvlecompanion

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import lk.ac.cmb.ucsc.ugvlecompanion.data.network.AndroidNetworkMonitor
import lk.ac.cmb.ucsc.ugvlecompanion.data.network.MoodleDiagnosticApiClient
import lk.ac.cmb.ucsc.ugvlecompanion.data.repository.MoodleDiagnosticRepository
import lk.ac.cmb.ucsc.ugvlecompanion.notifications.AndroidNotificationDispatcher
import lk.ac.cmb.ucsc.ugvlecompanion.notifications.DiagnosticNotificationManager
import lk.ac.cmb.ucsc.ugvlecompanion.notifications.SharedPreferencesNotificationPreferences
import lk.ac.cmb.ucsc.ugvlecompanion.security.BiometricAuthManager
import lk.ac.cmb.ucsc.ugvlecompanion.security.KeystoreTokenStorage
import lk.ac.cmb.ucsc.ugvlecompanion.security.SharedPreferencesBiometricPreferences
import lk.ac.cmb.ucsc.ugvlecompanion.ui.DiagnosticScreen
import lk.ac.cmb.ucsc.ugvlecompanion.ui.DiagnosticViewModel
import lk.ac.cmb.ucsc.ugvlecompanion.ui.NotificationEvent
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

    private val notificationPreferences by lazy {
        SharedPreferencesNotificationPreferences(applicationContext)
    }

    private val notificationDispatcher by lazy {
        AndroidNotificationDispatcher(applicationContext)
    }

    private var pendingNotificationEvent: NotificationEvent.DispatchNotification? = null

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingNotificationEvent
        pendingNotificationEvent = null
        if (granted && pending != null) {
            DiagnosticNotificationManager.showDiagnosticNotification(
                context = applicationContext,
                option = pending.option,
                title = pending.title,
                message = pending.message
            )
        }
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
                        notificationPreferences = notificationPreferences,
                        notificationDispatcher = notificationDispatcher,
                        initialBiometricAvailability = initialBiometricAvailability
                    )
                )
                val uiState by vm.uiState.collectAsStateWithLifecycle()
                val lifecycleOwner = LocalLifecycleOwner.current

                // Only trigger Activity-bound prompts/launchers while RESUMED so backgrounded runs never crash.
                LaunchedEffect(vm, lifecycleOwner) {
                    lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                        vm.refreshBiometricAvailability(
                            BiometricAuthManager.checkAvailability(applicationContext)
                        )
                        launch {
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
                        launch {
                            vm.notificationEvents.collect { event ->
                                when (event) {
                                    is NotificationEvent.PreviewSound -> {
                                        DiagnosticNotificationManager.previewSound(
                                            context = applicationContext,
                                            option = event.option
                                        )
                                    }
                                    is NotificationEvent.DispatchNotification -> {
                                        if (DiagnosticNotificationManager.hasNotificationPermission(applicationContext)) {
                                            DiagnosticNotificationManager.showDiagnosticNotification(
                                                context = applicationContext,
                                                option = event.option,
                                                title = event.title,
                                                message = event.message
                                            )
                                        } else if (event.isManualTest &&
                                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                                        ) {
                                            pendingNotificationEvent = event
                                            runCatching {
                                                notificationPermissionLauncher.launch(
                                                    Manifest.permission.POST_NOTIFICATIONS
                                                )
                                            }.onFailure {
                                                pendingNotificationEvent = null
                                            }
                                        }
                                    }
                                }
                            }
                        }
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
                    onBiometricVerifyClick = vm::requestUnlockWithBiometrics,
                    onSelectNotificationSound = vm::onSelectNotificationSound,
                    onToggleDiagnosticAlerts = vm::onToggleDiagnosticAlerts,
                    onPreviewSoundClick = vm::onPreviewCurrentSound,
                    onTestNotificationClick = vm::onSendTestNotification
                )
            }
        }
    }

    override fun onStop() {
        DiagnosticNotificationManager.releasePreviewPlayer()
        super.onStop()
    }

    override fun onDestroy() {
        DiagnosticNotificationManager.releasePreviewPlayer()
        super.onDestroy()
    }
}

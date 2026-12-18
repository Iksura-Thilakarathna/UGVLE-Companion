package lk.ac.cmb.ucsc.ugvlecompanion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lk.ac.cmb.ucsc.ugvlecompanion.data.network.AndroidNetworkMonitor
import lk.ac.cmb.ucsc.ugvlecompanion.data.network.MoodleDiagnosticApiClient
import lk.ac.cmb.ucsc.ugvlecompanion.data.repository.MoodleDiagnosticRepository
import lk.ac.cmb.ucsc.ugvlecompanion.security.KeystoreTokenStorage
import lk.ac.cmb.ucsc.ugvlecompanion.ui.DiagnosticScreen
import lk.ac.cmb.ucsc.ugvlecompanion.ui.DiagnosticViewModel
import lk.ac.cmb.ucsc.ugvlecompanion.ui.theme.UgvleCompanionTheme

class MainActivity : ComponentActivity() {

    private val repository by lazy {
        MoodleDiagnosticRepository(
            apiClient = MoodleDiagnosticApiClient(),
            tokenStorage = KeystoreTokenStorage(applicationContext),
            networkMonitor = AndroidNetworkMonitor(applicationContext)
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            UgvleCompanionTheme {
                val vm: DiagnosticViewModel = viewModel(
                    factory = DiagnosticViewModel.Factory(repository)
                )
                val uiState by vm.uiState.collectAsStateWithLifecycle()

                DiagnosticScreen(
                    uiState = uiState,
                    onUsernameChange = vm::onUsernameChanged,
                    onPasswordChange = vm::onPasswordChanged,
                    onTogglePasswordVisibility = vm::onTogglePasswordVisibility,
                    onConnectClick = vm::connectToUgvle,
                    onRetryClick = vm::retryDiagnostic,
                    onLogoutClick = vm::logout
                )
            }
        }
    }
}

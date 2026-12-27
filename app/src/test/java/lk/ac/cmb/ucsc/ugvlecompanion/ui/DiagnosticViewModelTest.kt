package lk.ac.cmb.ucsc.ugvlecompanion.ui

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.CourseSummary
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.DiagnosticErrorCategory
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.DiagnosticStageState
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.MoodleFunctionInfo
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.SiteInfo
import lk.ac.cmb.ucsc.ugvlecompanion.data.network.MoodleApiClient
import lk.ac.cmb.ucsc.ugvlecompanion.data.network.NetworkCallResult
import lk.ac.cmb.ucsc.ugvlecompanion.data.network.NetworkMonitor
import lk.ac.cmb.ucsc.ugvlecompanion.data.repository.MoodleDiagnosticRepository
import lk.ac.cmb.ucsc.ugvlecompanion.notifications.InMemoryNotificationPreferences
import lk.ac.cmb.ucsc.ugvlecompanion.notifications.NotificationDispatcher
import lk.ac.cmb.ucsc.ugvlecompanion.notifications.NotificationSoundOption
import lk.ac.cmb.ucsc.ugvlecompanion.security.BiometricAvailability
import lk.ac.cmb.ucsc.ugvlecompanion.security.InMemoryBiometricPreferences
import lk.ac.cmb.ucsc.ugvlecompanion.security.TokenStorage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DiagnosticViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeTokenStorage : TokenStorage {
        private var stored: String? = null
        override fun saveToken(token: String) {
            stored = token
        }

        override fun getToken(): String? = stored
        override fun hasToken(): Boolean = !stored.isNullOrBlank()
        override fun clear() {
            stored = null
        }
    }

    private class FakeApiClient : MoodleApiClient {
        var failWithAuthError = false

        override suspend fun authenticate(username: String, password: String): NetworkCallResult<String> {
            return if (failWithAuthError) {
                NetworkCallResult.Failure(
                    category = DiagnosticErrorCategory.INVALID_CREDENTIALS,
                    userMessage = "Invalid username or password",
                    httpStatusCode = 200,
                    moodleErrorCode = "invalidlogin"
                )
            } else {
                NetworkCallResult.Success("tok_vm_123", 200)
            }
        }

        override suspend fun getSiteInfo(token: String): NetworkCallResult<SiteInfo> {
            return NetworkCallResult.Success(
                SiteInfo(
                    siteName = "UGVLE",
                    username = "2021cs001",
                    fullName = "Test Student",
                    userId = 77L,
                    moodleRelease = "4.1",
                    moodleVersion = "20221128",
                    siteUrl = "https://ugvle.ucsc.cmb.ac.lk",
                    userCanManageOwnFiles = true,
                    availableFunctions = listOf(
                        MoodleFunctionInfo("core_webservice_get_site_info"),
                        MoodleFunctionInfo("core_enrol_get_users_courses")
                    )
                ),
                200
            )
        }

        override suspend fun getUsersCourses(
            token: String,
            userId: Long,
            functionListedInSiteInfo: Boolean?
        ): NetworkCallResult<List<CourseSummary>> {
            return NetworkCallResult.Success(
                listOf(CourseSummary(1L, "SCS1001", "Intro to CS", null, true, null, null, "topics")),
                200
            )
        }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `connectToUgvle clears password field immediately and populates diagnostic report`() = runTest {
        val storage = FakeTokenStorage()
        val repo = MoodleDiagnosticRepository(FakeApiClient(), storage, object : NetworkMonitor {
            override fun isNetworkAvailable() = true
        })
        val vm = DiagnosticViewModel(repo)

        vm.onUsernameChanged("2021cs001")
        vm.onPasswordChanged("mySecretPass!")
        vm.onTogglePasswordVisibility()
        assertTrue(vm.uiState.value.isPasswordVisible)

        vm.connectToUgvle()
        // Password cleared and visibility reset right on submission
        assertEquals("", vm.uiState.value.password)
        assertFalse(vm.uiState.value.isPasswordVisible)

        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertEquals("", state.password)
        assertEquals(DiagnosticStageState.SUCCESS, state.report.coursesState)
        assertEquals(1, state.report.courses.size)
        assertTrue(storage.hasToken())

        vm.logout()
        assertFalse(storage.hasToken())
        assertNull(storage.getToken())
        assertEquals("", vm.uiState.value.username)
        assertFalse(vm.uiState.value.report.hasStoredToken)
    }

    @Test
    fun `stored token with biometric lock enabled requires unlock before retry runs REST calls`() = runTest {
        val storage = FakeTokenStorage().apply { saveToken("saved_tok") }
        val prefs = InMemoryBiometricPreferences(initialEnabled = true)
        val repo = MoodleDiagnosticRepository(FakeApiClient(), storage, object : NetworkMonitor {
            override fun isNetworkAvailable() = true
        })
        val vm = DiagnosticViewModel(
            repository = repo,
            biometricPreferences = prefs,
            initialBiometricAvailability = BiometricAvailability.AVAILABLE
        )

        assertFalse(vm.uiState.value.isSessionUnlocked)
        assertTrue(vm.uiState.value.isBiometricLockEnabled)

        var emittedRequest: BiometricPromptRequest? = null
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            emittedRequest = vm.biometricPromptEvents.first()
        }

        vm.retryDiagnostic()
        advanceUntilIdle()
        job.join()

        assertEquals(BiometricPromptRequest.UNLOCK_SESSION, emittedRequest)
        assertFalse(vm.uiState.value.isSessionUnlocked)
        assertNull(vm.uiState.value.report.siteInfo)

        vm.onBiometricPromptResult(BiometricPromptRequest.UNLOCK_SESSION, succeeded = true)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isSessionUnlocked)
        assertEquals(DiagnosticStageState.SUCCESS, vm.uiState.value.report.coursesState)
        assertEquals(1, vm.uiState.value.report.courses.size)
    }

    @Test
    fun `enabling biometric lock requires biometric verification before persisting preference`() = runTest {
        val storage = FakeTokenStorage()
        val prefs = InMemoryBiometricPreferences(initialEnabled = false)
        val repo = MoodleDiagnosticRepository(FakeApiClient(), storage, object : NetworkMonitor {
            override fun isNetworkAvailable() = true
        })
        val vm = DiagnosticViewModel(
            repository = repo,
            biometricPreferences = prefs,
            initialBiometricAvailability = BiometricAvailability.AVAILABLE
        )

        var emittedRequest: BiometricPromptRequest? = null
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            emittedRequest = vm.biometricPromptEvents.first()
        }

        vm.onToggleBiometricLock(true)
        advanceUntilIdle()
        job.join()

        assertEquals(BiometricPromptRequest.ENABLE_LOCK, emittedRequest)
        assertFalse(prefs.isBiometricLockEnabled())
        assertFalse(vm.uiState.value.isBiometricLockEnabled)

        vm.onBiometricPromptResult(BiometricPromptRequest.ENABLE_LOCK, succeeded = true)
        assertTrue(prefs.isBiometricLockEnabled())
        assertTrue(vm.uiState.value.isBiometricLockEnabled)
    }

    @Test
    fun `selecting notification sound persists preference and emits preview and alert events`() = runTest {
        val storage = FakeTokenStorage()
        val notifPrefs = InMemoryNotificationPreferences()
        val repo = MoodleDiagnosticRepository(FakeApiClient(), storage, object : NetworkMonitor {
            override fun isNetworkAvailable() = true
        })
        val vm = DiagnosticViewModel(
            repository = repo,
            notificationPreferences = notifPrefs
        )

        var previewEvent: NotificationEvent? = null
        val previewJob = launch(start = CoroutineStart.UNDISPATCHED) {
            previewEvent = vm.notificationEvents.first()
        }
        vm.onSelectNotificationSound(NotificationSoundOption.CRISP_ALERT)
        advanceUntilIdle()
        previewJob.join()

        assertEquals(NotificationSoundOption.CRISP_ALERT, notifPrefs.getSelectedSound())
        assertEquals(NotificationSoundOption.CRISP_ALERT, vm.uiState.value.selectedNotificationSound)
        assertEquals(
            NotificationEvent.PreviewSound(NotificationSoundOption.CRISP_ALERT),
            previewEvent
        )

        var dispatchEvent: NotificationEvent? = null
        val dispatchJob = launch(start = CoroutineStart.UNDISPATCHED) {
            dispatchEvent = vm.notificationEvents.first()
        }
        vm.onSendTestNotification()
        advanceUntilIdle()
        dispatchJob.join()

        assertTrue(dispatchEvent is NotificationEvent.DispatchNotification)
        val dispatched = dispatchEvent as NotificationEvent.DispatchNotification
        assertEquals(NotificationSoundOption.CRISP_ALERT, dispatched.option)
        assertTrue(dispatched.isManualTest)

        // Each sound option has a distinct channelId so Android 8+ updates sounds cleanly
        val distinctChannelIds = NotificationSoundOption.entries.map { it.channelId }.toSet()
        assertEquals(NotificationSoundOption.entries.size, distinctChannelIds.size)
    }

    @Test
    fun `diagnostic completion dispatches notification via application dispatcher even without UI collector`() = runTest {
        val storage = FakeTokenStorage()
        val notifPrefs = InMemoryNotificationPreferences(
            initialSound = NotificationSoundOption.SUBTLE_PULSE,
            initialEnabled = true
        )
        val dispatched = mutableListOf<Triple<String, String, NotificationSoundOption>>()
        val fakeDispatcher = object : NotificationDispatcher {
            override fun dispatch(title: String, message: String, option: NotificationSoundOption): Boolean {
                dispatched.add(Triple(title, message, option))
                return true
            }
        }
        val repo = MoodleDiagnosticRepository(FakeApiClient(), storage, object : NetworkMonitor {
            override fun isNetworkAvailable() = true
        })
        val vm = DiagnosticViewModel(
            repository = repo,
            notificationPreferences = notifPrefs,
            notificationDispatcher = fakeDispatcher
        )

        vm.onUsernameChanged("2021cs001")
        vm.onPasswordChanged("pass123")
        vm.connectToUgvle()
        advanceUntilIdle()

        assertEquals(1, dispatched.size)
        assertEquals("UGVLE Diagnostic Passed", dispatched[0].first)
        assertEquals(NotificationSoundOption.SUBTLE_PULSE, dispatched[0].third)
    }
}

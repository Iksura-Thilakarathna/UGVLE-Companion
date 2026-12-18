package lk.ac.cmb.ucsc.ugvlecompanion.data.repository

import lk.ac.cmb.ucsc.ugvlecompanion.data.model.DiagnosticErrorCategory
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.DiagnosticReport
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.DiagnosticStageState
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.MoodleEndpoints
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.SiteInfo
import lk.ac.cmb.ucsc.ugvlecompanion.data.network.MoodleApiClient
import lk.ac.cmb.ucsc.ugvlecompanion.data.network.NetworkCallResult
import lk.ac.cmb.ucsc.ugvlecompanion.data.network.NetworkMonitor
import lk.ac.cmb.ucsc.ugvlecompanion.security.TokenStorage

class MoodleDiagnosticRepository(
    private val apiClient: MoodleApiClient,
    private val tokenStorage: TokenStorage,
    private val networkMonitor: NetworkMonitor
) {

    fun hasStoredToken(): Boolean = tokenStorage.hasToken()

    fun logout(): DiagnosticReport {
        tokenStorage.clear()
        return DiagnosticReport(
            authState = DiagnosticStageState.IDLE,
            authStatusMessage = "Logged out — stored token cleared",
            restApiState = DiagnosticStageState.IDLE,
            restApiStatusMessage = "Awaiting authentication",
            coursesState = DiagnosticStageState.IDLE,
            coursesStatusMessage = "Not queried yet",
            hasStoredToken = false
        )
    }

    suspend fun runFullDiagnostic(
        username: String,
        password: String,
        onProgress: (DiagnosticReport) -> Unit
    ): DiagnosticReport {
        if (!networkMonitor.isNetworkAvailable()) {
            val offlineReport = DiagnosticReport(
                authState = DiagnosticStageState.FAILED,
                authStatusMessage = "Network connection unavailable",
                restApiState = DiagnosticStageState.SKIPPED,
                restApiStatusMessage = "Skipped because device is offline",
                coursesState = DiagnosticStageState.SKIPPED,
                coursesStatusMessage = "Skipped because device is offline",
                errorCategory = DiagnosticErrorCategory.NETWORK_UNAVAILABLE,
                sanitizedDiagnosticDetail = "No active internet transport detected before contacting UGVLE.",
                eLearningCentreChecklist = buildChecklist(DiagnosticErrorCategory.NETWORK_UNAVAILABLE),
                hasStoredToken = tokenStorage.hasToken()
            )
            onProgress(offlineReport)
            return offlineReport
        }

        onProgress(
            DiagnosticReport(
                authState = DiagnosticStageState.IN_PROGRESS,
                authStatusMessage = "Connecting to UGVLE",
                restApiState = DiagnosticStageState.IDLE,
                restApiStatusMessage = "Waiting for authentication",
                coursesState = DiagnosticStageState.IDLE,
                coursesStatusMessage = "Waiting for site information",
                hasStoredToken = tokenStorage.hasToken()
            )
        )

        onProgress(
            DiagnosticReport(
                authState = DiagnosticStageState.IN_PROGRESS,
                authStatusMessage = "Authenticating",
                restApiState = DiagnosticStageState.IDLE,
                restApiStatusMessage = "Waiting for token",
                coursesState = DiagnosticStageState.IDLE,
                coursesStatusMessage = "Waiting for site information",
                hasStoredToken = tokenStorage.hasToken()
            )
        )

        val authResult = apiClient.authenticate(username.trim(), password)
        when (authResult) {
            is NetworkCallResult.Failure -> {
                val failedAuth = DiagnosticReport(
                    authState = DiagnosticStageState.FAILED,
                    authStatusMessage = authResult.userMessage,
                    restApiState = DiagnosticStageState.SKIPPED,
                    restApiStatusMessage = "Skipped because authentication failed",
                    coursesState = DiagnosticStageState.SKIPPED,
                    coursesStatusMessage = "Skipped because authentication failed",
                    errorCategory = authResult.category,
                    httpStatusCode = authResult.httpStatusCode,
                    moodleErrorCode = authResult.moodleErrorCode,
                    sanitizedDiagnosticDetail = authResult.sanitizedDetail,
                    eLearningCentreChecklist = buildChecklist(authResult.category),
                    hasStoredToken = tokenStorage.hasToken()
                )
                onProgress(failedAuth)
                return failedAuth
            }
            is NetworkCallResult.Success -> {
                tokenStorage.saveToken(authResult.data)
                return runRestDiagnosticsWithToken(
                    token = authResult.data,
                    onProgress = onProgress
                )
            }
        }
    }

    suspend fun retryRestDiagnosticWithStoredToken(
        onProgress: (DiagnosticReport) -> Unit
    ): DiagnosticReport {
        val storedToken = tokenStorage.getToken()
        if (storedToken.isNullOrBlank()) {
            val missingTokenReport = DiagnosticReport(
                authState = DiagnosticStageState.IDLE,
                authStatusMessage = "No stored token — please connect with UGVLE credentials",
                restApiState = DiagnosticStageState.IDLE,
                restApiStatusMessage = "Awaiting authentication",
                coursesState = DiagnosticStageState.IDLE,
                coursesStatusMessage = "Not queried yet",
                hasStoredToken = false
            )
            onProgress(missingTokenReport)
            return missingTokenReport
        }

        if (!networkMonitor.isNetworkAvailable()) {
            val offlineReport = DiagnosticReport(
                authState = DiagnosticStageState.SUCCESS,
                authStatusMessage = "Stored encrypted token available",
                restApiState = DiagnosticStageState.FAILED,
                restApiStatusMessage = "Network connection unavailable",
                coursesState = DiagnosticStageState.SKIPPED,
                coursesStatusMessage = "Skipped because device is offline",
                errorCategory = DiagnosticErrorCategory.NETWORK_UNAVAILABLE,
                sanitizedDiagnosticDetail = "No active internet transport detected.",
                eLearningCentreChecklist = buildChecklist(DiagnosticErrorCategory.NETWORK_UNAVAILABLE),
                hasStoredToken = true
            )
            onProgress(offlineReport)
            return offlineReport
        }

        return runRestDiagnosticsWithToken(token = storedToken, onProgress = onProgress)
    }

    private suspend fun runRestDiagnosticsWithToken(
        token: String,
        onProgress: (DiagnosticReport) -> Unit
    ): DiagnosticReport {
        onProgress(
            DiagnosticReport(
                authState = DiagnosticStageState.SUCCESS,
                authStatusMessage = "Authentication successful",
                restApiState = DiagnosticStageState.IN_PROGRESS,
                restApiStatusMessage = "Testing Moodle REST API (${MoodleEndpoints.FN_GET_SITE_INFO})",
                coursesState = DiagnosticStageState.IDLE,
                coursesStatusMessage = "Pending site info inspection",
                hasStoredToken = true
            )
        )

        val siteInfoResult = apiClient.getSiteInfo(token)
        val siteInfo: SiteInfo = when (siteInfoResult) {
            is NetworkCallResult.Failure -> {
                if (siteInfoResult.category == DiagnosticErrorCategory.INVALID_TOKEN) {
                    tokenStorage.clear()
                }
                val restFailedReport = DiagnosticReport(
                    authState = DiagnosticStageState.SUCCESS,
                    authStatusMessage = "Authentication successful",
                    restApiState = DiagnosticStageState.FAILED,
                    restApiStatusMessage = siteInfoResult.userMessage,
                    coursesState = DiagnosticStageState.SKIPPED,
                    coursesStatusMessage = "Skipped because site info request failed",
                    errorCategory = siteInfoResult.category,
                    httpStatusCode = siteInfoResult.httpStatusCode,
                    moodleErrorCode = siteInfoResult.moodleErrorCode,
                    sanitizedDiagnosticDetail = siteInfoResult.sanitizedDetail,
                    siteInfoFunctionAvailable = if (siteInfoResult.category == DiagnosticErrorCategory.FUNCTION_NOT_ENABLED) false else null,
                    eLearningCentreChecklist = buildChecklist(siteInfoResult.category),
                    hasStoredToken = tokenStorage.hasToken()
                )
                onProgress(restFailedReport)
                return restFailedReport
            }
            is NetworkCallResult.Success -> siteInfoResult.data
        }

        val siteInfoAvailable = siteInfo.hasFunction(MoodleEndpoints.FN_GET_SITE_INFO) ||
            siteInfo.availableFunctions.isEmpty() // Some Moodle configs still allow get_site_info cleanly
        val coursesFunctionListed = siteInfo.hasFunction(MoodleEndpoints.FN_GET_USERS_COURSES)

        onProgress(
            DiagnosticReport(
                authState = DiagnosticStageState.SUCCESS,
                authStatusMessage = "Authentication successful",
                restApiState = DiagnosticStageState.SUCCESS,
                restApiStatusMessage = "REST API accessible",
                coursesState = DiagnosticStageState.IN_PROGRESS,
                coursesStatusMessage = if (coursesFunctionListed) {
                    "Retrieving enrolled courses for user ID ${siteInfo.userId}"
                } else {
                    "Function not listed in site info; probing server response safely"
                },
                siteInfoFunctionAvailable = siteInfoAvailable,
                coursesFunctionAvailable = coursesFunctionListed,
                siteInfo = siteInfo,
                hasStoredToken = true
            )
        )

        val coursesResult = apiClient.getUsersCourses(
            token = token,
            userId = siteInfo.userId,
            functionListedInSiteInfo = coursesFunctionListed
        )

        return when (coursesResult) {
            is NetworkCallResult.Success -> {
                val successReport = DiagnosticReport(
                    authState = DiagnosticStageState.SUCCESS,
                    authStatusMessage = "Authentication successful",
                    restApiState = DiagnosticStageState.SUCCESS,
                    restApiStatusMessage = "REST API accessible",
                    coursesState = DiagnosticStageState.SUCCESS,
                    coursesStatusMessage = "Courses retrieved successfully",
                    errorCategory = DiagnosticErrorCategory.NONE,
                    httpStatusCode = coursesResult.httpStatusCode,
                    siteInfoFunctionAvailable = siteInfoAvailable,
                    coursesFunctionAvailable = true,
                    siteInfo = siteInfo,
                    courses = coursesResult.data,
                    hasStoredToken = true
                )
                onProgress(successReport)
                successReport
            }
            is NetworkCallResult.Failure -> {
                if (coursesResult.category == DiagnosticErrorCategory.INVALID_TOKEN) {
                    tokenStorage.clear()
                }
                val partialReport = DiagnosticReport(
                    authState = DiagnosticStageState.SUCCESS,
                    authStatusMessage = "Authentication successful",
                    restApiState = DiagnosticStageState.SUCCESS,
                    restApiStatusMessage = "REST API accessible",
                    coursesState = DiagnosticStageState.FAILED,
                    coursesStatusMessage = coursesResult.userMessage,
                    errorCategory = coursesResult.category,
                    httpStatusCode = coursesResult.httpStatusCode,
                    moodleErrorCode = coursesResult.moodleErrorCode,
                    sanitizedDiagnosticDetail = coursesResult.sanitizedDetail,
                    siteInfoFunctionAvailable = siteInfoAvailable,
                    coursesFunctionAvailable = coursesFunctionListed,
                    siteInfo = siteInfo,
                    courses = emptyList(),
                    eLearningCentreChecklist = buildChecklist(coursesResult.category),
                    hasStoredToken = tokenStorage.hasToken()
                )
                onProgress(partialReport)
                partialReport
            }
        }
    }

    internal fun buildChecklist(category: DiagnosticErrorCategory): List<String> {
        return when (category) {
            DiagnosticErrorCategory.NONE -> emptyList()
            DiagnosticErrorCategory.INVALID_CREDENTIALS -> listOf(
                "Verify the UGVLE username and password directly on https://ugvle.ucsc.cmb.ac.lk/.",
                "If UGVLE recently switched accounts to SSO/LDAP only, check whether standard Moodle mobile login is supported for your account."
            )
            DiagnosticErrorCategory.SERVICE_UNAVAILABLE -> listOf(
                "Ask the UCSC e-Learning Centre to verify Site Administration -> Advanced features -> Enable web services (enablewebservices).",
                "Verify Site Administration -> Mobile app -> Enable web services for mobile devices (enablemobilewebservice).",
                "Confirm the external service '${MoodleEndpoints.MOBILE_SERVICE}' is enabled and not restricted by IP or maintenance mode."
            )
            DiagnosticErrorCategory.FUNCTION_NOT_ENABLED -> listOf(
                "Ask the UCSC e-Learning Centre to inspect the '${MoodleEndpoints.MOBILE_SERVICE}' external service function list.",
                "Confirm '${MoodleEndpoints.FN_GET_SITE_INFO}' and '${MoodleEndpoints.FN_GET_USERS_COURSES}' are enabled in Site Administration -> Server -> Web services -> External services."
            )
            DiagnosticErrorCategory.INSUFFICIENT_PERMISSIONS -> listOf(
                "Ask the UCSC e-Learning Centre to check Student role capabilities for 'webservice/rest:use' and 'moodle/webservice:createtoken'.",
                "Confirm whether student accounts are authorized users on the '${MoodleEndpoints.MOBILE_SERVICE}' service or restricted to the official Moodle app."
            )
            DiagnosticErrorCategory.INVALID_TOKEN -> listOf(
                "Re-authenticate with your UGVLE credentials to issue a fresh token.",
                "If newly issued tokens fail immediately, ask the UCSC e-Learning Centre to check token validity duration and web service protocol (REST) activation."
            )
            DiagnosticErrorCategory.INCORRECT_REQUEST_FORMAT -> listOf(
                "Verify Moodle web service REST protocol is enabled under Site Administration -> Server -> Web services -> Manage protocols.",
                "Confirm 'moodlewsrestformat=json' and required function parameters (such as 'userid') match the deployed Moodle version."
            )
            DiagnosticErrorCategory.NETWORK_UNAVAILABLE -> listOf(
                "Check mobile data or Wi-Fi connectivity and confirm https://ugvle.ucsc.cmb.ac.lk/ opens in the device browser.",
                "If using campus Wi-Fi or VPN, verify DNS resolution and outbound HTTPS (port 443) access."
            )
            DiagnosticErrorCategory.SERVER_ERROR,
            DiagnosticErrorCategory.HTTPS_REQUIRED -> listOf(
                "Check if UGVLE is currently undergoing maintenance or returning proxy/WAF errors.",
                "Confirm with the UCSC e-Learning Centre that valid TLS certificates and HTTPS REST responses are served on /login/token.php and /webservice/rest/server.php."
            )
        }
    }
}

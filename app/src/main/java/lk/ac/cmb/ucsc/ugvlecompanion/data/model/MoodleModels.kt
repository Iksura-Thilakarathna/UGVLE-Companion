package lk.ac.cmb.ucsc.ugvlecompanion.data.model

object MoodleEndpoints {
    const val BASE_URL = "https://ugvle.ucsc.cmb.ac.lk/"
    const val TOKEN_URL = "https://ugvle.ucsc.cmb.ac.lk/login/token.php"
    const val REST_URL = "https://ugvle.ucsc.cmb.ac.lk/webservice/rest/server.php"
    const val MOBILE_SERVICE = "moodle_mobile_app"
    const val FN_GET_SITE_INFO = "core_webservice_get_site_info"
    const val FN_GET_USERS_COURSES = "core_enrol_get_users_courses"
}

enum class DiagnosticStageState {
    IDLE,
    IN_PROGRESS,
    SUCCESS,
    FAILED,
    SKIPPED
}

enum class DiagnosticErrorCategory(val displayName: String) {
    NONE("None"),
    INVALID_CREDENTIALS("Invalid credentials"),
    SERVICE_UNAVAILABLE("Service unavailable"),
    FUNCTION_NOT_ENABLED("Function not enabled"),
    INSUFFICIENT_PERMISSIONS("Insufficient permissions"),
    INVALID_TOKEN("Invalid token"),
    INCORRECT_REQUEST_FORMAT("Incorrect request format"),
    NETWORK_UNAVAILABLE("Network or server error"),
    SERVER_ERROR("Server error"),
    HTTPS_REQUIRED("HTTPS required")
}

data class MoodleFunctionInfo(
    val name: String,
    val version: String? = null
)

data class SiteInfo(
    val siteName: String,
    val username: String,
    val fullName: String,
    val userId: Long,
    val moodleRelease: String?,
    val moodleVersion: String?,
    val siteUrl: String?,
    val userCanManageOwnFiles: Boolean?,
    val availableFunctions: List<MoodleFunctionInfo>
) {
    fun hasFunction(functionName: String): Boolean {
        return availableFunctions.any { it.name.equals(functionName, ignoreCase = true) }
    }
}

data class CourseSummary(
    val id: Long,
    val shortName: String,
    val fullName: String,
    val displayName: String?,
    val visible: Boolean?,
    val enrolledUserCount: Int?,
    val progress: Double?,
    val format: String?
)

data class DiagnosticReport(
    val authState: DiagnosticStageState = DiagnosticStageState.IDLE,
    val authStatusMessage: String = "Not connected",
    val restApiState: DiagnosticStageState = DiagnosticStageState.IDLE,
    val restApiStatusMessage: String = "Awaiting authentication",
    val coursesState: DiagnosticStageState = DiagnosticStageState.IDLE,
    val coursesStatusMessage: String = "Not queried yet",
    val errorCategory: DiagnosticErrorCategory = DiagnosticErrorCategory.NONE,
    val httpStatusCode: Int? = null,
    val moodleErrorCode: String? = null,
    val sanitizedDiagnosticDetail: String? = null,
    val siteInfoFunctionAvailable: Boolean? = null,
    val coursesFunctionAvailable: Boolean? = null,
    val siteInfo: SiteInfo? = null,
    val courses: List<CourseSummary> = emptyList(),
    val eLearningCentreChecklist: List<String> = emptyList(),
    val hasStoredToken: Boolean = false
)

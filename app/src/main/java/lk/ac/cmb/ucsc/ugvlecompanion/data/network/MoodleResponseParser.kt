package lk.ac.cmb.ucsc.ugvlecompanion.data.network

import lk.ac.cmb.ucsc.ugvlecompanion.data.model.CourseSummary
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.DiagnosticErrorCategory
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.MoodleFunctionInfo
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.SiteInfo
import lk.ac.cmb.ucsc.ugvlecompanion.security.SensitiveDataSanitizer
import org.json.JSONArray
import org.json.JSONObject

sealed interface TokenParseResult {
    data class Success(val token: String) : TokenParseResult
    data class Failure(
        val category: DiagnosticErrorCategory,
        val userMessage: String,
        val moodleErrorCode: String?,
        val sanitizedDetail: String?
    ) : TokenParseResult
}

sealed interface RestParseResult<out T> {
    data class Success<T>(val data: T) : RestParseResult<T>
    data class Failure(
        val category: DiagnosticErrorCategory,
        val userMessage: String,
        val moodleErrorCode: String?,
        val sanitizedDetail: String?
    ) : RestParseResult<Nothing>
}

object MoodleResponseParser {

    private val xmlErrorCodeRegex = Regex("<ERRORCODE>([^<]+)</ERRORCODE>", RegexOption.IGNORE_CASE)
    private val xmlMessageRegex = Regex("<MESSAGE>([^<]+)</MESSAGE>", RegexOption.IGNORE_CASE)

    fun parseTokenResponse(
        httpStatusCode: Int,
        rawBody: String,
        secretsToRedact: List<String> = emptyList()
    ): TokenParseResult {
        val trimmed = rawBody.trim()
        if (trimmed.startsWith("{")) {
            val json = runCatching { JSONObject(trimmed) }.getOrNull()
            if (json != null) {
                val token = json.optString("token", "").trim()
                if (token.isNotEmpty() && !json.has("error")) {
                    return TokenParseResult.Success(token)
                }

                val errorCode = json.optString("errorcode", "").trim().ifEmpty { null }
                val rawError = json.optString("error", "").trim().ifEmpty { null }
                val sanitized = SensitiveDataSanitizer.sanitizeMessage(rawError, secretsToRedact)
                    .ifEmpty { null }

                val (category, userMsg) = mapAuthError(errorCode, sanitized, httpStatusCode)
                return TokenParseResult.Failure(
                    category = category,
                    userMessage = userMsg,
                    moodleErrorCode = errorCode,
                    sanitizedDetail = sanitized
                )
            }
        }

        return parseNonJsonFailure(httpStatusCode, trimmed, isAuthEndpoint = true, secretsToRedact = secretsToRedact)
            .let {
                TokenParseResult.Failure(
                    category = it.category,
                    userMessage = it.userMessage,
                    moodleErrorCode = it.moodleErrorCode,
                    sanitizedDetail = it.sanitizedDetail
                )
            }
    }

    fun parseSiteInfoResponse(
        httpStatusCode: Int,
        rawBody: String,
        secretsToRedact: List<String> = emptyList()
    ): RestParseResult<SiteInfo> {
        val trimmed = rawBody.trim()
        if (!trimmed.startsWith("{")) {
            return parseRestNonObjectFailure(httpStatusCode, trimmed, functionListedInSiteInfo = null, secretsToRedact)
        }

        val json = runCatching { JSONObject(trimmed) }.getOrNull()
            ?: return parseRestNonObjectFailure(httpStatusCode, trimmed, functionListedInSiteInfo = null, secretsToRedact)

        if (json.has("exception") || json.has("errorcode")) {
            return parseMoodleJsonException(json, httpStatusCode, functionListedInSiteInfo = null, secretsToRedact)
        }

        val userId = json.optLong("userid", -1L)
        val username = json.optString("username", "").trim()
        if (userId <= 0L && username.isEmpty()) {
            return RestParseResult.Failure(
                category = DiagnosticErrorCategory.INCORRECT_REQUEST_FORMAT,
                userMessage = "Unexpected site information response",
                moodleErrorCode = null,
                sanitizedDetail = "Response did not contain a valid Moodle user ID or username."
            )
        }

        val functionsArray = json.optJSONArray("functions") ?: JSONArray()
        val functions = buildList {
            for (i in 0 until functionsArray.length()) {
                val fnObj = functionsArray.optJSONObject(i) ?: continue
                val name = fnObj.optString("name", "").trim()
                if (name.isNotEmpty()) {
                    val version = fnObj.optString("version", "").trim().ifEmpty { null }
                    add(MoodleFunctionInfo(name = name, version = version))
                }
            }
        }

        val siteInfo = SiteInfo(
            siteName = json.optString("sitename", "UGVLE").trim().ifEmpty { "UGVLE" },
            username = username,
            fullName = json.optString("fullname", username).trim().ifEmpty { username },
            userId = userId,
            moodleRelease = json.optString("release", "").trim().ifEmpty { null },
            moodleVersion = json.optString("version", "").trim().ifEmpty { null },
            siteUrl = json.optString("siteurl", "").trim().ifEmpty { null },
            userCanManageOwnFiles = if (json.has("usercanmanageownfiles")) {
                json.optBoolean("usercanmanageownfiles")
            } else {
                null
            },
            availableFunctions = functions
        )
        return RestParseResult.Success(siteInfo)
    }

    fun parseCoursesResponse(
        httpStatusCode: Int,
        rawBody: String,
        functionListedInSiteInfo: Boolean?,
        secretsToRedact: List<String> = emptyList()
    ): RestParseResult<List<CourseSummary>> {
        val trimmed = rawBody.trim()
        if (trimmed.startsWith("{")) {
            val json = runCatching { JSONObject(trimmed) }.getOrNull()
            if (json != null && (json.has("exception") || json.has("errorcode"))) {
                return parseMoodleJsonException(
                    json = json,
                    httpStatusCode = httpStatusCode,
                    functionListedInSiteInfo = functionListedInSiteInfo,
                    secretsToRedact = secretsToRedact
                )
            }
            return RestParseResult.Failure(
                category = DiagnosticErrorCategory.INCORRECT_REQUEST_FORMAT,
                userMessage = "Unexpected course response format",
                moodleErrorCode = null,
                sanitizedDetail = "Expected a JSON array of enrolled courses from Moodle."
            )
        }

        if (!trimmed.startsWith("[")) {
            return parseRestNonObjectFailure(
                httpStatusCode = httpStatusCode,
                trimmedBody = trimmed,
                functionListedInSiteInfo = functionListedInSiteInfo,
                secretsToRedact = secretsToRedact
            )
        }

        val array = runCatching { JSONArray(trimmed) }.getOrNull()
            ?: return RestParseResult.Failure(
                category = DiagnosticErrorCategory.INCORRECT_REQUEST_FORMAT,
                userMessage = "Malformed course JSON response",
                moodleErrorCode = null,
                sanitizedDetail = "Moodle returned invalid JSON while listing courses."
            )

        val courses = buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optLong("id", -1L)
                if (id < 0L) continue
                val shortName = obj.optString("shortname", "").trim()
                val fullName = obj.optString("fullname", "").trim()
                val displayName = obj.optString("displayname", "").trim().ifEmpty { null }
                val visible = parseNullableBoolean(obj, "visible")
                val enrolledCount = if (obj.has("enrolledusercount") && !obj.isNull("enrolledusercount")) {
                    obj.optInt("enrolledusercount")
                } else {
                    null
                }
                val progress = if (obj.has("progress") && !obj.isNull("progress")) {
                    obj.optDouble("progress").takeIf { !it.isNaN() }
                } else {
                    null
                }
                val format = obj.optString("format", "").trim().ifEmpty { null }

                add(
                    CourseSummary(
                        id = id,
                        shortName = shortName.ifEmpty { "Course #$id" },
                        fullName = fullName.ifEmpty { displayName ?: "Course #$id" },
                        displayName = displayName,
                        visible = visible,
                        enrolledUserCount = enrolledCount,
                        progress = progress,
                        format = format
                    )
                )
            }
        }
        return RestParseResult.Success(courses)
    }

    private fun parseNullableBoolean(obj: JSONObject, key: String): Boolean? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val raw = obj.opt(key)
        return when (raw) {
            is Boolean -> raw
            is Number -> raw.toInt() != 0
            is String -> raw == "1" || raw.equals("true", ignoreCase = true)
            else -> null
        }
    }

    private fun parseMoodleJsonException(
        json: JSONObject,
        httpStatusCode: Int,
        functionListedInSiteInfo: Boolean?,
        secretsToRedact: List<String>
    ): RestParseResult.Failure {
        val errorCode = json.optString("errorcode", "").trim().ifEmpty { null }
        val rawMessage = json.optString("message", "").trim().ifEmpty { null }
        val sanitized = SensitiveDataSanitizer.sanitizeMessage(rawMessage, secretsToRedact)
            .ifEmpty { null }
        val (category, userMsg) = mapRestError(
            errorCode = errorCode,
            sanitizedMessage = sanitized,
            httpStatusCode = httpStatusCode,
            functionListedInSiteInfo = functionListedInSiteInfo
        )
        return RestParseResult.Failure(
            category = category,
            userMessage = userMsg,
            moodleErrorCode = errorCode,
            sanitizedDetail = sanitized
        )
    }

    private fun parseRestNonObjectFailure(
        httpStatusCode: Int,
        trimmedBody: String,
        functionListedInSiteInfo: Boolean?,
        secretsToRedact: List<String>
    ): RestParseResult.Failure {
        val parsed = parseNonJsonFailure(
            httpStatusCode = httpStatusCode,
            trimmedBody = trimmedBody,
            isAuthEndpoint = false,
            secretsToRedact = secretsToRedact
        )
        if (parsed.moodleErrorCode != null) {
            val (category, userMsg) = mapRestError(
                errorCode = parsed.moodleErrorCode,
                sanitizedMessage = parsed.sanitizedDetail,
                httpStatusCode = httpStatusCode,
                functionListedInSiteInfo = functionListedInSiteInfo
            )
            return RestParseResult.Failure(
                category = category,
                userMessage = userMsg,
                moodleErrorCode = parsed.moodleErrorCode,
                sanitizedDetail = parsed.sanitizedDetail
            )
        }
        return parsed
    }

    private fun parseNonJsonFailure(
        httpStatusCode: Int,
        trimmedBody: String,
        isAuthEndpoint: Boolean,
        secretsToRedact: List<String>
    ): RestParseResult.Failure {
        val xmlCode = xmlErrorCodeRegex.find(trimmedBody)?.groupValues?.getOrNull(1)?.trim()
        val xmlMsg = xmlMessageRegex.find(trimmedBody)?.groupValues?.getOrNull(1)?.trim()
        if (!xmlCode.isNullOrEmpty()) {
            val sanitized = SensitiveDataSanitizer.sanitizeMessage(xmlMsg, secretsToRedact).ifEmpty { null }
            val (category, userMsg) = if (isAuthEndpoint) {
                mapAuthError(xmlCode, sanitized, httpStatusCode)
            } else {
                mapRestError(xmlCode, sanitized, httpStatusCode, functionListedInSiteInfo = null)
            }
            return RestParseResult.Failure(
                category = category,
                userMessage = userMsg,
                moodleErrorCode = xmlCode,
                sanitizedDetail = sanitized
            )
        }

        val (category, message) = when (httpStatusCode) {
            404, 503, 502, 504 -> DiagnosticErrorCategory.SERVICE_UNAVAILABLE to
                "Moodle mobile service unavailable"
            401, 403 -> DiagnosticErrorCategory.INSUFFICIENT_PERMISSIONS to
                "REST API permission denied"
            400 -> DiagnosticErrorCategory.INCORRECT_REQUEST_FORMAT to
                "Incorrect Moodle request format"
            in 500..599 -> DiagnosticErrorCategory.SERVER_ERROR to
                "Moodle server returned HTTP $httpStatusCode"
            else -> DiagnosticErrorCategory.SERVER_ERROR to
                "Unexpected non-JSON response (HTTP $httpStatusCode)"
        }

        return RestParseResult.Failure(
            category = category,
            userMessage = message,
            moodleErrorCode = null,
            sanitizedDetail = "Server returned a non-JSON response (HTTP $httpStatusCode)."
        )
    }

    internal fun mapAuthError(
        errorCode: String?,
        sanitizedMessage: String?,
        httpStatusCode: Int
    ): Pair<DiagnosticErrorCategory, String> {
        val code = errorCode?.lowercase() ?: ""
        return when {
            code == "invalidlogin" || code == "invalidusername" -> {
                DiagnosticErrorCategory.INVALID_CREDENTIALS to "Invalid username or password"
            }
            code in setOf(
                "servicenotavailable",
                "enablews",
                "webservicedisabled",
                "wsaccessnotenabled",
                "serviceunavailable"
            ) -> {
                DiagnosticErrorCategory.SERVICE_UNAVAILABLE to "Moodle mobile service unavailable"
            }
            code in setOf("cannotcreatetoken", "nopermissions", "requireloginerror", "usersuspended", "userdeleted") -> {
                DiagnosticErrorCategory.INSUFFICIENT_PERMISSIONS to "REST API permission denied"
            }
            code in setOf("missingparam", "invalidparameter") -> {
                DiagnosticErrorCategory.INCORRECT_REQUEST_FORMAT to "Incorrect authentication request format"
            }
            httpStatusCode == 404 || httpStatusCode == 503 -> {
                DiagnosticErrorCategory.SERVICE_UNAVAILABLE to "Moodle mobile service unavailable"
            }
            httpStatusCode >= 500 -> {
                DiagnosticErrorCategory.SERVER_ERROR to "Moodle authentication server error"
            }
            sanitizedMessage?.contains("invalid login", ignoreCase = true) == true -> {
                DiagnosticErrorCategory.INVALID_CREDENTIALS to "Invalid username or password"
            }
            else -> {
                DiagnosticErrorCategory.SERVER_ERROR to "Authentication failed"
            }
        }
    }

    internal fun mapRestError(
        errorCode: String?,
        sanitizedMessage: String?,
        httpStatusCode: Int,
        functionListedInSiteInfo: Boolean?
    ): Pair<DiagnosticErrorCategory, String> {
        val code = errorCode?.lowercase() ?: ""
        val msg = sanitizedMessage?.lowercase() ?: ""
        return when {
            code in setOf("invalidtoken", "expiredtoken", "tokennotfound") -> {
                DiagnosticErrorCategory.INVALID_TOKEN to "Invalid or expired Moodle token"
            }
            code in setOf(
                "servicenotavailable",
                "enablews",
                "webservicedisabled",
                "wsaccessnotenabled",
                "serviceunavailable"
            ) -> {
                DiagnosticErrorCategory.SERVICE_UNAVAILABLE to "Moodle mobile service unavailable"
            }
            code in setOf("missingparam", "invalidparameter", "invalidrecord", "codingerror", "invalidresponse") -> {
                DiagnosticErrorCategory.INCORRECT_REQUEST_FORMAT to "Incorrect REST API request format"
            }
            code == "accessexception" -> {
                val functionMissing = functionListedInSiteInfo == false ||
                    msg.contains("not available") ||
                    msg.contains("not part of") ||
                    msg.contains("function") && msg.contains("enable")
                if (functionMissing) {
                    DiagnosticErrorCategory.FUNCTION_NOT_ENABLED to "Moodle REST function not enabled"
                } else {
                    DiagnosticErrorCategory.INSUFFICIENT_PERMISSIONS to "REST API permission denied"
                }
            }
            code in setOf("nopermissions", "requireloginerror", "capabilitymissing") -> {
                DiagnosticErrorCategory.INSUFFICIENT_PERMISSIONS to "REST API permission denied"
            }
            code == "dmlreadexception" || httpStatusCode >= 500 -> {
                DiagnosticErrorCategory.SERVER_ERROR to "Moodle server error during REST call"
            }
            httpStatusCode == 404 || httpStatusCode == 503 -> {
                DiagnosticErrorCategory.SERVICE_UNAVAILABLE to "Moodle mobile service unavailable"
            }
            else -> {
                DiagnosticErrorCategory.SERVER_ERROR to "REST API call failed"
            }
        }
    }
}

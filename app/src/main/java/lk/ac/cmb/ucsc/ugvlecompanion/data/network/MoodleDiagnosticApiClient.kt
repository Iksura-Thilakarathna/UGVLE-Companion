package lk.ac.cmb.ucsc.ugvlecompanion.data.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.CourseSummary
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.DiagnosticErrorCategory
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.MoodleEndpoints
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.SiteInfo
import okhttp3.Call
import okhttp3.Callback
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface NetworkCallResult<out T> {
    data class Success<T>(val data: T, val httpStatusCode: Int) : NetworkCallResult<T>
    data class Failure(
        val category: DiagnosticErrorCategory,
        val userMessage: String,
        val httpStatusCode: Int? = null,
        val moodleErrorCode: String? = null,
        val sanitizedDetail: String? = null
    ) : NetworkCallResult<Nothing>
}

interface MoodleApiClient {
    suspend fun authenticate(username: String, password: String): NetworkCallResult<String>
    suspend fun getSiteInfo(token: String): NetworkCallResult<SiteInfo>
    suspend fun getUsersCourses(
        token: String,
        userId: Long,
        functionListedInSiteInfo: Boolean?
    ): NetworkCallResult<List<CourseSummary>>
}

class MoodleDiagnosticApiClient internal constructor(
    private val httpClient: OkHttpClient,
    private val tokenUrl: String,
    private val restUrl: String,
    private val requireHttps: Boolean
) : MoodleApiClient {

    constructor() : this(
        httpClient = defaultOkHttpClient(),
        tokenUrl = MoodleEndpoints.TOKEN_URL,
        restUrl = MoodleEndpoints.REST_URL,
        requireHttps = true
    )

    override suspend fun authenticate(username: String, password: String): NetworkCallResult<String> {
        if (!isAllowedUrl(tokenUrl)) {
            return NetworkCallResult.Failure(
                category = DiagnosticErrorCategory.HTTPS_REQUIRED,
                userMessage = "Insecure endpoint rejected; HTTPS is required"
            )
        }

        val formBody = FormBody.Builder()
            .add("username", username)
            .add("password", password)
            .add("service", MoodleEndpoints.MOBILE_SERVICE)
            .build()

        val request = Request.Builder()
            .url(tokenUrl)
            .post(formBody)
            .header("Accept", "application/json")
            .build()

        return executeCall(request, secretsToRedact = listOf(password)) { statusCode, body ->
            when (val parsed = MoodleResponseParser.parseTokenResponse(statusCode, body, listOf(password))) {
                is TokenParseResult.Success -> NetworkCallResult.Success(parsed.token, statusCode)
                is TokenParseResult.Failure -> NetworkCallResult.Failure(
                    category = parsed.category,
                    userMessage = parsed.userMessage,
                    httpStatusCode = statusCode,
                    moodleErrorCode = parsed.moodleErrorCode,
                    sanitizedDetail = parsed.sanitizedDetail
                )
            }
        }
    }

    override suspend fun getSiteInfo(token: String): NetworkCallResult<SiteInfo> {
        if (!isAllowedUrl(restUrl)) {
            return NetworkCallResult.Failure(
                category = DiagnosticErrorCategory.HTTPS_REQUIRED,
                userMessage = "Insecure endpoint rejected; HTTPS is required"
            )
        }

        val formBody = FormBody.Builder()
            .add("wstoken", token)
            .add("wsfunction", MoodleEndpoints.FN_GET_SITE_INFO)
            .add("moodlewsrestformat", "json")
            .build()

        val request = Request.Builder()
            .url(restUrl)
            .post(formBody)
            .header("Accept", "application/json")
            .build()

        return executeCall(request, secretsToRedact = listOf(token)) { statusCode, body ->
            when (val parsed = MoodleResponseParser.parseSiteInfoResponse(statusCode, body, listOf(token))) {
                is RestParseResult.Success -> NetworkCallResult.Success(parsed.data, statusCode)
                is RestParseResult.Failure -> NetworkCallResult.Failure(
                    category = parsed.category,
                    userMessage = parsed.userMessage,
                    httpStatusCode = statusCode,
                    moodleErrorCode = parsed.moodleErrorCode,
                    sanitizedDetail = parsed.sanitizedDetail
                )
            }
        }
    }

    override suspend fun getUsersCourses(
        token: String,
        userId: Long,
        functionListedInSiteInfo: Boolean?
    ): NetworkCallResult<List<CourseSummary>> {
        if (!isAllowedUrl(restUrl)) {
            return NetworkCallResult.Failure(
                category = DiagnosticErrorCategory.HTTPS_REQUIRED,
                userMessage = "Insecure endpoint rejected; HTTPS is required"
            )
        }

        val formBody = FormBody.Builder()
            .add("wstoken", token)
            .add("wsfunction", MoodleEndpoints.FN_GET_USERS_COURSES)
            .add("moodlewsrestformat", "json")
            .add("userid", userId.toString())
            .build()

        val request = Request.Builder()
            .url(restUrl)
            .post(formBody)
            .header("Accept", "application/json")
            .build()

        return executeCall(request, secretsToRedact = listOf(token)) { statusCode, body ->
            when (
                val parsed = MoodleResponseParser.parseCoursesResponse(
                    httpStatusCode = statusCode,
                    rawBody = body,
                    functionListedInSiteInfo = functionListedInSiteInfo,
                    secretsToRedact = listOf(token)
                )
            ) {
                is RestParseResult.Success -> NetworkCallResult.Success(parsed.data, statusCode)
                is RestParseResult.Failure -> NetworkCallResult.Failure(
                    category = parsed.category,
                    userMessage = parsed.userMessage,
                    httpStatusCode = statusCode,
                    moodleErrorCode = parsed.moodleErrorCode,
                    sanitizedDetail = parsed.sanitizedDetail
                )
            }
        }
    }

    private suspend fun <T> executeCall(
        request: Request,
        secretsToRedact: List<String>,
        mapper: (Int, String) -> NetworkCallResult<T>
    ): NetworkCallResult<T> = withContext(Dispatchers.IO) {
        try {
            executeCancellable(httpClient.newCall(request)).use { response ->
                val bodyString = response.body?.string().orEmpty()
                mapper(response.code, bodyString)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: UnknownHostException) {
            NetworkCallResult.Failure(
                category = DiagnosticErrorCategory.NETWORK_UNAVAILABLE,
                userMessage = "Network connection unavailable",
                sanitizedDetail = "Unable to resolve ugvle.ucsc.cmb.ac.lk. Check internet or DNS connectivity."
            )
        } catch (_: ConnectException) {
            NetworkCallResult.Failure(
                category = DiagnosticErrorCategory.NETWORK_UNAVAILABLE,
                userMessage = "Network connection unavailable",
                sanitizedDetail = "Connection to UGVLE server was refused or unreachable."
            )
        } catch (_: SocketTimeoutException) {
            NetworkCallResult.Failure(
                category = DiagnosticErrorCategory.NETWORK_UNAVAILABLE,
                userMessage = "Connection to UGVLE timed out",
                sanitizedDetail = "The UGVLE server did not respond within the timeout window."
            )
        } catch (_: SSLException) {
            NetworkCallResult.Failure(
                category = DiagnosticErrorCategory.SERVER_ERROR,
                userMessage = "TLS/SSL verification failed",
                sanitizedDetail = "Secure HTTPS handshake with UGVLE failed."
            )
        } catch (_: IOException) {
            NetworkCallResult.Failure(
                category = DiagnosticErrorCategory.NETWORK_UNAVAILABLE,
                userMessage = "Network connection unavailable",
                sanitizedDetail = "A network I/O error occurred while communicating with UGVLE."
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            val safeDetail = lk.ac.cmb.ucsc.ugvlecompanion.security.SensitiveDataSanitizer
                .sanitizeMessage(e.message, secretsToRedact)
                .ifEmpty { "Unexpected client error" }
            NetworkCallResult.Failure(
                category = DiagnosticErrorCategory.SERVER_ERROR,
                userMessage = "Unexpected diagnostic error",
                sanitizedDetail = safeDetail
            )
        }
    }

    private suspend fun executeCancellable(call: Call): Response =
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation {
                runCatching { call.cancel() }
            }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(e)
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    if (continuation.isActive) {
                        continuation.resume(response)
                    } else {
                        runCatching { response.close() }
                    }
                }
            })
        }

    private fun isAllowedUrl(url: String): Boolean {
        return !requireHttps || url.startsWith("https://", ignoreCase = true)
    }

    companion object {
        private fun defaultOkHttpClient(): OkHttpClient {
            // Do NOT attach HTTP body/header logging interceptors so credentials and tokens never enter Logcat.
            return OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .followRedirects(false)
                .followSslRedirects(false)
                .build()
        }
    }
}

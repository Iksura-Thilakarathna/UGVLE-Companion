package lk.ac.cmb.ucsc.ugvlecompanion.data.repository

import kotlinx.coroutines.test.runTest
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.DiagnosticErrorCategory
import lk.ac.cmb.ucsc.ugvlecompanion.data.model.DiagnosticStageState
import lk.ac.cmb.ucsc.ugvlecompanion.data.network.MoodleDiagnosticApiClient
import lk.ac.cmb.ucsc.ugvlecompanion.data.network.NetworkMonitor
import lk.ac.cmb.ucsc.ugvlecompanion.security.TokenStorage
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class InMemoryTokenStorage : TokenStorage {
    private var token: String? = null
    override fun saveToken(token: String) {
        this.token = token
    }

    override fun getToken(): String? = token
    override fun hasToken(): Boolean = !token.isNullOrBlank()
    override fun clear() {
        token = null
    }
}

private class FakeNetworkMonitor(var online: Boolean = true) : NetworkMonitor {
    override fun isNetworkAvailable(): Boolean = online
}

class MoodleDiagnosticRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var tokenStorage: InMemoryTokenStorage
    private lateinit var networkMonitor: FakeNetworkMonitor
    private lateinit var repository: MoodleDiagnosticRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        tokenStorage = InMemoryTokenStorage()
        networkMonitor = FakeNetworkMonitor(online = true)
        val client = MoodleDiagnosticApiClient(
            httpClient = OkHttpClient(),
            tokenUrl = server.url("/login/token.php").toString(),
            restUrl = server.url("/webservice/rest/server.php").toString(),
            requireHttps = false
        )
        repository = MoodleDiagnosticRepository(client, tokenStorage, networkMonitor)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `https enforcement rejects non-https URL in production client`() = runTest {
        val strictClient = MoodleDiagnosticApiClient(
            httpClient = OkHttpClient(),
            tokenUrl = "http://ugvle.ucsc.cmb.ac.lk/login/token.php",
            restUrl = "http://ugvle.ucsc.cmb.ac.lk/webservice/rest/server.php",
            requireHttps = true
        )
        val repo = MoodleDiagnosticRepository(strictClient, tokenStorage, networkMonitor)
        val report = repo.runFullDiagnostic("user", "pass") {}
        assertEquals(DiagnosticErrorCategory.HTTPS_REQUIRED, report.errorCategory)
        assertFalse(tokenStorage.hasToken())
    }

    @Test
    fun `scenario 1 5 6 7 full success flow retrieves token site info and courses`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"token":"secret_tok_999"}"""))
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "sitename": "UGVLE",
                  "username": "csstudent",
                  "fullname": "Student One",
                  "userid": 88,
                  "release": "4.3",
                  "functions": [
                    {"name": "core_webservice_get_site_info", "version": "1.0"},
                    {"name": "core_enrol_get_users_courses", "version": "1.0"}
                  ]
                }
                """.trimIndent()
            )
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                [
                  {"id": 12, "shortname": "SCS1201", "fullname": "Programming", "visible": 1}
                ]
                """.trimIndent()
            )
        )

        val report = repository.runFullDiagnostic("csstudent", "pw") {}
        assertEquals(DiagnosticStageState.SUCCESS, report.authState)
        assertEquals("Authentication successful", report.authStatusMessage)
        assertEquals(DiagnosticStageState.SUCCESS, report.restApiState)
        assertEquals("REST API accessible", report.restApiStatusMessage)
        assertEquals(DiagnosticStageState.SUCCESS, report.coursesState)
        assertEquals("Courses retrieved successfully", report.coursesStatusMessage)
        assertEquals(1, report.courses.size)
        assertEquals("SCS1201", report.courses[0].shortName)
        assertTrue(tokenStorage.hasToken())

        // Verify POST bodies included expected Moodle parameters
        val authReq = server.takeRequest().body.readUtf8()
        assertTrue(authReq.contains("username=csstudent"))
        assertTrue(authReq.contains("service=moodle_mobile_app"))

        val siteReq = server.takeRequest().body.readUtf8()
        assertTrue(siteReq.contains("wsfunction=core_webservice_get_site_info"))
        assertTrue(siteReq.contains("moodlewsrestformat=json"))

        val coursesReq = server.takeRequest().body.readUtf8()
        assertTrue(coursesReq.contains("wsfunction=core_enrol_get_users_courses"))
        assertTrue(coursesReq.contains("userid=88"))
    }

    @Test
    fun `scenario 2 invalid password reports invalid credentials without storing token`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("""{"error":"Invalid login, please try again","errorcode":"invalidlogin"}""")
        )

        val report = repository.runFullDiagnostic("csstudent", "wrongpw") {}
        assertEquals(DiagnosticStageState.FAILED, report.authState)
        assertEquals(DiagnosticErrorCategory.INVALID_CREDENTIALS, report.errorCategory)
        assertEquals("Invalid username or password", report.authStatusMessage)
        assertEquals(DiagnosticStageState.SKIPPED, report.restApiState)
        assertFalse(tokenStorage.hasToken())
    }

    @Test
    fun `scenario 3 offline state skips network requests and reports network unavailable`() = runTest {
        networkMonitor.online = false
        val report = repository.runFullDiagnostic("csstudent", "pw") {}
        assertEquals(DiagnosticStageState.FAILED, report.authState)
        assertEquals("Network connection unavailable", report.authStatusMessage)
        assertEquals(DiagnosticErrorCategory.NETWORK_UNAVAILABLE, report.errorCategory)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `scenario 4 moodle mobile service unavailable reports service error and checklist`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("""{"error":"Web services are not enabled","errorcode":"enablews"}""")
        )

        val report = repository.runFullDiagnostic("csstudent", "pw") {}
        assertEquals(DiagnosticErrorCategory.SERVICE_UNAVAILABLE, report.errorCategory)
        assertEquals("Moodle mobile service unavailable", report.authStatusMessage)
        assertTrue(report.eLearningCentreChecklist.isNotEmpty())
    }

    @Test
    fun `scenario 8 logout clears token and resets diagnostic report`() = runTest {
        tokenStorage.saveToken("active_token")
        assertTrue(repository.hasStoredToken())

        val cleared = repository.logout()
        assertFalse(repository.hasStoredToken())
        assertNull(tokenStorage.getToken())
        assertFalse(cleared.hasStoredToken)
        assertEquals(DiagnosticStageState.IDLE, cleared.authState)
    }

    @Test
    fun `invalid token during REST call clears stored token`() = runTest {
        tokenStorage.saveToken("stale_tok")
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("""{"exception":"moodle_exception","errorcode":"invalidtoken","message":"Invalid token"}""")
        )

        val report = repository.retryRestDiagnosticWithStoredToken {}
        assertEquals(DiagnosticErrorCategory.INVALID_TOKEN, report.errorCategory)
        assertFalse(tokenStorage.hasToken())
    }
}

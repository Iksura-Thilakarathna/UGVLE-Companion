package lk.ac.cmb.ucsc.ugvlecompanion.data.network

import lk.ac.cmb.ucsc.ugvlecompanion.data.model.DiagnosticErrorCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MoodleResponseParserTest {

    @Test
    fun `parseTokenResponse extracts token on valid JSON`() {
        val body = """{"token":"abc123tokenvalue","privatetoken":null}"""
        val result = MoodleResponseParser.parseTokenResponse(200, body)
        assertTrue(result is TokenParseResult.Success)
        assertEquals("abc123tokenvalue", (result as TokenParseResult.Success).token)
    }

    @Test
    fun `parseTokenResponse maps invalidlogin to INVALID_CREDENTIALS`() {
        val body = """{"error":"Invalid login, please try again","errorcode":"invalidlogin"}"""
        val result = MoodleResponseParser.parseTokenResponse(200, body)
        assertTrue(result is TokenParseResult.Failure)
        val failure = result as TokenParseResult.Failure
        assertEquals(DiagnosticErrorCategory.INVALID_CREDENTIALS, failure.category)
        assertEquals("Invalid username or password", failure.userMessage)
        assertEquals("invalidlogin", failure.moodleErrorCode)
    }

    @Test
    fun `parseTokenResponse maps servicenotavailable to SERVICE_UNAVAILABLE`() {
        val body = """{"error":"The service is not available","errorcode":"servicenotavailable"}"""
        val result = MoodleResponseParser.parseTokenResponse(200, body)
        assertTrue(result is TokenParseResult.Failure)
        val failure = result as TokenParseResult.Failure
        assertEquals(DiagnosticErrorCategory.SERVICE_UNAVAILABLE, failure.category)
        assertEquals("Moodle mobile service unavailable", failure.userMessage)
    }

    @Test
    fun `parseSiteInfoResponse parses user id and available functions`() {
        val body = """
            {
              "sitename": "UGVLE - UCSC",
              "username": "2021cs001",
              "fullname": "Student Name",
              "userid": 4567,
              "release": "4.1.5",
              "version": "2022112805",
              "functions": [
                {"name": "core_webservice_get_site_info", "version": "2022112800"},
                {"name": "core_enrol_get_users_courses", "version": "2022112800"}
              ]
            }
        """.trimIndent()

        val result = MoodleResponseParser.parseSiteInfoResponse(200, body)
        assertTrue(result is RestParseResult.Success)
        val info = (result as RestParseResult.Success).data
        assertEquals(4567L, info.userId)
        assertEquals("UGVLE - UCSC", info.siteName)
        assertTrue(info.hasFunction("core_webservice_get_site_info"))
        assertTrue(info.hasFunction("core_enrol_get_users_courses"))
    }

    @Test
    fun `parseCoursesResponse parses enrolled courses with numeric or boolean visible`() {
        val body = """
            [
              {
                "id": 101,
                "shortname": "SCS2201",
                "fullname": "Data Structures and Algorithms",
                "visible": 1,
                "enrolledusercount": 180,
                "progress": 62.5,
                "format": "topics"
              },
              {
                "id": 102,
                "shortname": "SCS2202",
                "fullname": "Database Management Systems",
                "visible": false,
                "progress": null
              }
            ]
        """.trimIndent()

        val result = MoodleResponseParser.parseCoursesResponse(200, body, functionListedInSiteInfo = true)
        assertTrue(result is RestParseResult.Success)
        val courses = (result as RestParseResult.Success).data
        assertEquals(2, courses.size)
        assertEquals("SCS2201", courses[0].shortName)
        assertEquals(true, courses[0].visible)
        assertEquals(62.5, courses[0].progress)
        assertEquals(false, courses[1].visible)
        assertEquals(null, courses[1].progress)
    }

    @Test
    fun `parseCoursesResponse classifies accessexception as FUNCTION_NOT_ENABLED when unlisted`() {
        val body = """
            {
              "exception": "webservice_access_exception",
              "errorcode": "accessexception",
              "message": "Access control exception"
            }
        """.trimIndent()

        val result = MoodleResponseParser.parseCoursesResponse(200, body, functionListedInSiteInfo = false)
        assertTrue(result is RestParseResult.Failure)
        val failure = result as RestParseResult.Failure
        assertEquals(DiagnosticErrorCategory.FUNCTION_NOT_ENABLED, failure.category)
    }

    @Test
    fun `parseCoursesResponse classifies nopermissions as INSUFFICIENT_PERMISSIONS`() {
        val body = """
            {
              "exception": "required_capability_exception",
              "errorcode": "nopermissions",
              "message": "Sorry, but you do not currently have permissions to do that."
            }
        """.trimIndent()

        val result = MoodleResponseParser.parseCoursesResponse(200, body, functionListedInSiteInfo = true)
        assertTrue(result is RestParseResult.Failure)
        val failure = result as RestParseResult.Failure
        assertEquals(DiagnosticErrorCategory.INSUFFICIENT_PERMISSIONS, failure.category)
        assertEquals("REST API permission denied", failure.userMessage)
    }

    @Test
    fun `parseSiteInfoResponse parses XML invalidtoken fallback safely`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8" ?>
            <EXCEPTION class="moodle_exception">
            <ERRORCODE>invalidtoken</ERRORCODE>
            <MESSAGE>Invalid token - token not found</MESSAGE>
            </EXCEPTION>
        """.trimIndent()

        val result = MoodleResponseParser.parseSiteInfoResponse(200, xml)
        assertTrue(result is RestParseResult.Failure)
        val failure = result as RestParseResult.Failure
        assertEquals(DiagnosticErrorCategory.INVALID_TOKEN, failure.category)
        assertEquals("invalidtoken", failure.moodleErrorCode)
        assertFalse(failure.sanitizedDetail.orEmpty().contains("<ERRORCODE>"))
    }
}

package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AccountStatus
import com.example.data.model.ApprovalStatus
import com.example.data.model.AttemptStatus
import com.example.data.model.TestMode
import com.example.data.remote.AuthenticatedMediaLoader
import com.example.data.remote.BackendCallException
import com.example.data.remote.BackendErrorReason
import com.example.data.remote.FirebaseIdTokenProvider
import com.example.data.remote.HttpURLConnectionWorkerTransport
import com.example.data.remote.PresignedMediaReadResult
import com.example.data.remote.WorkerBackendApiClient
import com.example.data.remote.WorkerHttpResponse
import com.example.data.remote.WorkerHttpTransport
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkerBackendApiClientTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        AuthenticatedMediaLoader.resetForTests()
        File(context.cacheDir, "study_pdfs").deleteRecursively()
        File(context.cacheDir, "certificates").deleteRecursively()
        File(context.cacheDir, "course_thumbs").deleteRecursively()
    }

    @After
    fun tearDown() {
        AuthenticatedMediaLoader.resetForTests()
    }

    private data class RecordedPost(
        val url: String,
        val bodyJson: String,
        val headers: Map<String, String>
    )

    private class FakeTransport(
        private val responder: (RecordedPost) -> WorkerHttpResponse
    ) : WorkerHttpTransport {
        val requests = mutableListOf<RecordedPost>()

        override suspend fun postJson(
            url: String,
            bodyJson: String,
            headers: Map<String, String>
        ): WorkerHttpResponse {
            val recorded = RecordedPost(url, bodyJson, headers)
            requests += recorded
            return responder(recorded)
        }
    }

    private fun createValidPngBytes(): ByteArray {
        val bmp = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.RED)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        return out.toByteArray()
    }

    // -------------------------------------------------------------------------
    // 1. Successful responses across all student & media Worker routes
    // -------------------------------------------------------------------------

    @Test
    fun `authenticateStudentWithId calls public route without Bearer and parses profile`() = runBlocking {
        val transport = FakeTransport {
            WorkerHttpResponse(
                200,
                """
                {
                  "result": {
                    "customToken": "custom-jwt-abc",
                    "userId": "uid_student_1",
                    "studentId": "FS-2026-001",
                    "displayName": "Asha Verma",
                    "courseTitle": "Industrial Fire Safety",
                    "batchLabel": "Batch A",
                    "approvalStatus": "approved",
                    "accountStatus": "active",
                    "passwordResetRequired": true
                  }
                }
                """.trimIndent()
            )
        }
        val client = WorkerBackendApiClient(
            baseUrl = "https://worker.example.com/",
            idTokenProvider = FirebaseIdTokenProvider { error("Should not fetch ID token for public login") },
            transport = transport,
            warningLogger = { _, _ -> }
        )

        val result = client.authenticateStudentWithId(" fs-2026-001 ", "TempPass1")
        assertTrue(result.isSuccess)
        val login = result.getOrThrow()
        assertEquals("custom-jwt-abc", login.customToken)
        assertEquals("uid_student_1", login.userId)
        assertEquals("FS-2026-001", login.studentId)
        assertEquals("Asha Verma", login.displayName)
        assertEquals("Industrial Fire Safety", login.courseTitle)
        assertEquals("Batch A", login.batchLabel)
        assertEquals(ApprovalStatus.APPROVED, login.approvalStatus)
        assertEquals(AccountStatus.ACTIVE, login.accountStatus)
        assertTrue(login.passwordResetRequired)

        assertEquals(1, transport.requests.size)
        val req = transport.requests.single()
        assertEquals("https://worker.example.com/api/authenticateStudentWithId", req.url)
        assertFalse(req.headers.containsKey("Authorization"))
        val dataObj = JSONObject(req.bodyJson).getJSONObject("data")
        assertEquals("FS-2026-001", dataObj.getString("studentId"))
        assertEquals("TempPass1", dataObj.getString("password"))
    }

    @Test
    fun `requestStudentPasswordReset posts uppercase studentId to public route`() = runBlocking {
        val transport = FakeTransport {
            WorkerHttpResponse(
                200,
                """{"result":{"accepted":true,"message":"Reset request logged."}}"""
            )
        }
        val client = WorkerBackendApiClient(
            baseUrl = "https://worker.example.com",
            idTokenProvider = FirebaseIdTokenProvider { null },
            transport = transport,
            warningLogger = { _, _ -> }
        )

        val res = client.requestStudentPasswordReset(" fs-99 ")
        assertTrue(res.isSuccess)
        assertTrue(res.getOrThrow().accepted)
        assertEquals("Reset request logged.", res.getOrThrow().message)
        assertEquals(
            "https://worker.example.com/api/requestStudentPasswordReset",
            transport.requests.single().url
        )
        assertFalse(transport.requests.single().headers.containsKey("Authorization"))
        assertEquals(
            "FS-99",
            JSONObject(transport.requests.single().bodyJson).getJSONObject("data").getString("studentId")
        )
    }

    @Test
    fun `changeStudentPassword attaches Bearer token and returns refreshed customToken`() = runBlocking {
        val transport = FakeTransport {
            WorkerHttpResponse(
                200,
                """{"result":{"success":true,"customToken":"new-custom-tok","passwordResetRequired":false}}"""
            )
        }
        val client = WorkerBackendApiClient(
            baseUrl = "https://worker.example.com",
            idTokenProvider = FirebaseIdTokenProvider { "id-tok-1" },
            transport = transport,
            warningLogger = { _, _ -> }
        )

        val res = client.changeStudentPassword("OldPass1", "NewStrongPass2")
        assertTrue(res.isSuccess)
        val body = res.getOrThrow()
        assertTrue(body.success)
        assertEquals("new-custom-tok", body.customToken)
        assertFalse(body.passwordResetRequired)
        assertEquals("Bearer id-tok-1", transport.requests.single().headers["Authorization"])
    }

    @Test
    fun `changeStudentPassword omits currentPassword when null for OTP-verified forced reset`() = runBlocking {
        val transport = FakeTransport {
            WorkerHttpResponse(
                200,
                """{"result":{"success":true,"customToken":"clean-custom-tok","passwordResetRequired":false}}"""
            )
        }
        val client = WorkerBackendApiClient(
            baseUrl = "https://worker.example.com",
            idTokenProvider = FirebaseIdTokenProvider { "otp-claim-token" },
            transport = transport,
            warningLogger = { _, _ -> }
        )

        val res = client.changeStudentPassword(null, "OtpSetupPass99")
        assertTrue(res.isSuccess)
        val sentData = JSONObject(transport.requests.single().bodyJson).getJSONObject("data")
        assertFalse(sentData.has("currentPassword"))
        assertEquals("OtpSetupPass99", sentData.getString("newPassword"))
    }

    @Test
    fun `authenticateStudentWithPhone attaches Phone ID Bearer token and parses existing UID profile`() = runBlocking {
        val transport = FakeTransport {
            WorkerHttpResponse(
                200,
                """
                {
                  "result": {
                    "customToken": "existing-uid-custom-jwt",
                    "userId": "uid_legacy_student_7",
                    "studentId": "FS-2026-077",
                    "displayName": "Ravi Nair",
                    "courseTitle": "Hazard Control",
                    "batchLabel": "Batch C",
                    "approvalStatus": "approved",
                    "accountStatus": "active",
                    "passwordResetRequired": true,
                    "mobileNumber": "+919876543210"
                  }
                }
                """.trimIndent()
            )
        }
        val client = WorkerBackendApiClient(
            baseUrl = "https://worker.example.com",
            idTokenProvider = FirebaseIdTokenProvider { "phone-auth-id-token" },
            transport = transport,
            warningLogger = { _, _ -> }
        )

        val res = client.authenticateStudentWithPhone()
        assertTrue(res.isSuccess)
        val login = res.getOrThrow()
        assertEquals("existing-uid-custom-jwt", login.customToken)
        assertEquals("uid_legacy_student_7", login.userId)
        assertEquals("FS-2026-077", login.studentId)
        assertTrue(login.passwordResetRequired)
        assertFalse(login.isNewRegistration)
        assertEquals("+919876543210", login.mobileNumber)

        val req = transport.requests.single()
        assertEquals("https://worker.example.com/api/authenticateStudentWithPhone", req.url)
        assertEquals("Bearer phone-auth-id-token", req.headers["Authorization"])
    }

    @Test
    fun `authenticateStudentWithPhone parses auto-registered open student with isNewRegistration true`() = runBlocking {
        val transport = FakeTransport {
            WorkerHttpResponse(
                200,
                """
                {
                  "result": {
                    "customToken": "new-phone-custom-jwt",
                    "userId": "uid_new_mobile_student",
                    "studentId": "FS-MOB-K9P4M2X7",
                    "displayName": "Student 0099",
                    "courseTitle": "Fire & Safety Training",
                    "batchLabel": "Open Enrollment",
                    "approvalStatus": "APPROVED",
                    "accountStatus": "ACTIVE",
                    "passwordResetRequired": false,
                    "mobileNumber": "+919000000099",
                    "isNewRegistration": true
                  }
                }
                """.trimIndent()
            )
        }
        val client = WorkerBackendApiClient(
            baseUrl = "https://worker.example.com",
            idTokenProvider = FirebaseIdTokenProvider { "new-phone-id-token" },
            transport = transport,
            warningLogger = { _, _ -> }
        )

        val res = client.authenticateStudentWithPhone()
        assertTrue(res.isSuccess)
        val login = res.getOrThrow()
        assertEquals("uid_new_mobile_student", login.userId)
        assertEquals("FS-MOB-K9P4M2X7", login.studentId)
        assertEquals(ApprovalStatus.APPROVED, login.approvalStatus)
        assertEquals(AccountStatus.ACTIVE, login.accountStatus)
        assertFalse(login.passwordResetRequired)
        assertTrue(login.isNewRegistration)
        assertEquals("+919000000099", login.mobileNumber)
    }

    @Test
    fun `authenticateStudentWithPhone maps not-found, duplicate conflict, pending, and disabled clearly`() = runBlocking {
        val cases = listOf(
            Triple(
                404,
                """{"error":{"status":"not-found","message":"No student account is registered with this mobile number."}}""",
                BackendErrorReason.NOT_FOUND
            ),
            Triple(
                412,
                """{"error":{"status":"failed-precondition","message":"Multiple student accounts match this mobile number."}}""",
                BackendErrorReason.FAILED_PRECONDITION
            ),
            Triple(
                412,
                """{"error":{"status":"failed-precondition","message":"An existing student profile was found without matching mobile credentials."}}""",
                BackendErrorReason.FAILED_PRECONDITION
            ),
            Triple(
                403,
                """{"error":{"status":"permission-denied","message":"Your student account is pending administrator approval."}}""",
                BackendErrorReason.PERMISSION_DENIED
            ),
            Triple(
                403,
                """{"error":{"status":"permission-denied","message":"Your student account has been disabled by an administrator."}}""",
                BackendErrorReason.PERMISSION_DENIED
            )
        )

        cases.forEach { (status, body, expectedReason) ->
            val client = WorkerBackendApiClient(
                baseUrl = "https://worker.example.com",
                idTokenProvider = FirebaseIdTokenProvider { "phone-id-tok" },
                transport = FakeTransport { WorkerHttpResponse(status, body) },
                warningLogger = { _, _ -> }
            )
            val err = client.authenticateStudentWithPhone().exceptionOrNull() as BackendCallException
            assertEquals(expectedReason, err.reason)
            assertTrue(err.userMessage.isNotBlank())
            if (status == 404) {
                assertTrue(err.userMessage.contains("registered with this mobile number", ignoreCase = true))
            }
            if (status == 412 && body.contains("Multiple")) {
                assertTrue(err.userMessage.contains("Multiple student accounts", ignoreCase = true))
            }
            if (status == 412 && body.contains("without matching mobile")) {
                assertTrue(err.userMessage.contains("without matching mobile", ignoreCase = true))
            }
        }
    }

    @Test
    fun `startTestAttempt parses attempt questions answers and preserves null selectedOptionIndex`() = runBlocking {
        val transport = FakeTransport {
            WorkerHttpResponse(
                200,
                """
                {
                  "result": {
                    "attemptId": "att_101",
                    "resumed": true,
                    "attempt": {
                      "attemptId": "att_101",
                      "userId": "uid_1",
                      "testId": "test_fire_1",
                      "testName": "Fire Drill Mock",
                      "testMode": "EXAM",
                      "startedAtMillis": 1700000000000,
                      "deadlineAtMillis": 1700001800000,
                      "submittedAtMillis": null,
                      "totalQuestions": 2,
                      "passingScore": 1,
                      "status": "IN_PROGRESS",
                      "currentQuestionIndex": 1,
                      "answers": [
                        {
                          "questionIndex": 0,
                          "questionId": "q1",
                          "selectedOptionIndex": 2,
                          "locked": true,
                          "lockedAtMillis": 1700000050000
                        },
                        {
                          "questionIndex": 1,
                          "questionId": "q2",
                          "selectedOptionIndex": null,
                          "locked": false,
                          "lockedAtMillis": null
                        }
                      ]
                    },
                    "questions": [
                      {
                        "questionId": "q2",
                        "index": 1,
                        "prompt": "Which extinguisher for electrical fire?",
                        "options": ["Water", "CO2", "Foam", "Wet Chemical"],
                        "subjectTag": "Extinguishers",
                        "marks": 2
                      },
                      {
                        "questionId": "q1",
                        "index": 0,
                        "prompt": "Emergency exit sign color?",
                        "options": ["Green", "Blue", "Red", "Yellow"],
                        "subjectTag": "Signage",
                        "marks": 1
                      }
                    ]
                  }
                }
                """.trimIndent()
            )
        }
        val client = WorkerBackendApiClient(
            baseUrl = "https://worker.example.com",
            idTokenProvider = FirebaseIdTokenProvider { "tok-exam" },
            transport = transport,
            warningLogger = { _, _ -> }
        )

        val result = client.startTestAttempt("test_fire_1").getOrThrow()
        assertEquals("att_101", result.attemptId)
        assertTrue(result.resumed)
        assertEquals(TestMode.EXAM, result.attempt.testMode)
        assertEquals(AttemptStatus.IN_PROGRESS, result.attempt.status)
        assertNull(result.attempt.submittedAtMillis)
        assertEquals(1, result.attempt.currentQuestionIndex)

        // Sorted by index
        assertEquals(2, result.questions.size)
        assertEquals("q1", result.questions[0].id)
        assertEquals("q2", result.questions[1].id)
        assertEquals(2, result.questions[1].marks)

        // Preserves null selectedOptionIndex and lockedAtMillis (must NOT become 0!)
        assertEquals(2, result.attempt.answers[0].selectedOptionIndex)
        assertTrue(result.attempt.answers[0].isLocked)
        assertNull(result.attempt.answers[1].selectedOptionIndex)
        assertFalse(result.attempt.answers[1].isLocked)
        assertNull(result.attempt.answers[1].lockedAtMillis)
    }

    @Test
    fun `saveExamAnswer lockExamAnswer and submitTestAttempt map payloads and nullable fields accurately`() = runBlocking {
        val transport = FakeTransport { req ->
            when {
                req.url.endsWith("/saveExamAnswer") -> WorkerHttpResponse(
                    200,
                    """{"result":{"attemptId":"att_1","questionIndex":1,"selectedOptionIndex":null}}"""
                )
                req.url.endsWith("/lockExamAnswer") -> WorkerHttpResponse(
                    200,
                    """{"result":{"attemptId":"att_1","questionIndex":0,"selectedOptionIndex":3,"locked":true,"lockedAtMillis":1700000100000}}"""
                )
                else -> WorkerHttpResponse(
                    200,
                    """
                    {
                      "result": {
                        "attemptId": "att_1",
                        "status": "COMPLETED",
                        "submittedAtMillis": 1700000900000,
                        "totalQuestions": 2,
                        "passingScore": 1,
                        "correctCount": 1,
                        "incorrectCount": 0,
                        "unansweredCount": 1,
                        "scorePercent": 50,
                        "passed": true,
                        "earnedMarks": 2.0,
                        "maxMarks": 4.0,
                        "negativeMarksDeducted": 0.0,
                        "gradedFeedback": [
                          {
                            "questionIndex": 0,
                            "questionId": "q1",
                            "selectedOptionIndex": 3,
                            "correctOptionIndex": 3,
                            "isCorrect": true,
                            "explanation": "Matches NFPA class."
                          },
                          {
                            "questionIndex": 1,
                            "questionId": "q2",
                            "selectedOptionIndex": null,
                            "correctOptionIndex": 1,
                            "isCorrect": false,
                            "explanation": null
                          }
                        ]
                      }
                    }
                    """.trimIndent()
                )
            }
        }
        val client = WorkerBackendApiClient(
            baseUrl = "https://worker.example.com",
            idTokenProvider = FirebaseIdTokenProvider { "tok-1" },
            transport = transport,
            warningLogger = { _, _ -> }
        )

        // saveExamAnswer with null option sends JSON null and parses null
        val saved = client.saveExamAnswer("att_1", 1, null).getOrThrow()
        assertNull(saved.selectedOptionIndex)
        val sentData = JSONObject(transport.requests[0].bodyJson).getJSONObject("data")
        assertTrue(sentData.isNull("selectedOptionIndex"))

        // lockExamAnswer
        val locked = client.lockExamAnswer("att_1", 0, 3).getOrThrow()
        assertTrue(locked.locked)
        assertEquals(3, locked.selectedOptionIndex)
        assertEquals(1700000100000L, locked.lockedAtMillis)

        // submitTestAttempt
        val submitted = client.submitTestAttempt("att_1").getOrThrow()
        assertEquals(AttemptStatus.COMPLETED, submitted.status)
        assertEquals(2.0, submitted.earnedMarks!!, 0.001)
        assertEquals(4.0, submitted.maxMarks!!, 0.001)
        assertEquals(0.0, submitted.negativeMarksDeducted!!, 0.001)
        assertEquals(2, submitted.gradedFeedback.size)
        assertEquals("Matches NFPA class.", submitted.gradedFeedback[0].explanation)
        assertNull(submitted.gradedFeedback[1].selectedOptionIndex)
        assertNull(submitted.gradedFeedback[1].explanation)
    }

    // -------------------------------------------------------------------------
    // 2. Expired authentication & token refresh
    // -------------------------------------------------------------------------

    @Test
    fun `protected endpoint refreshes token once on HTTP 401 and succeeds on retry`() = runBlocking {
        val callCount = AtomicInteger(0)
        val forceRefreshCalls = mutableListOf<Boolean>()

        val transport = FakeTransport { req ->
            val n = callCount.incrementAndGet()
            if (n == 1) {
                assertEquals("Bearer expired-token", req.headers["Authorization"])
                WorkerHttpResponse(
                    401,
                    """{"error":{"status":"unauthenticated","message":"Firebase ID token has expired."}}"""
                )
            } else {
                assertEquals("Bearer fresh-token", req.headers["Authorization"])
                WorkerHttpResponse(
                    200,
                    """{"result":{"attemptId":"att_1","questionIndex":0,"selectedOptionIndex":1}}"""
                )
            }
        }
        val tokenProvider = FirebaseIdTokenProvider { forceRefresh ->
            forceRefreshCalls += forceRefresh
            if (forceRefresh) "fresh-token" else "expired-token"
        }

        val client = WorkerBackendApiClient(
            baseUrl = "https://worker.example.com",
            idTokenProvider = tokenProvider,
            transport = transport,
            warningLogger = { _, _ -> }
        )

        val result = client.saveExamAnswer("att_1", 0, 1)
        assertTrue(result.isSuccess)
        assertEquals(listOf(false, true), forceRefreshCalls)
        assertEquals(2, transport.requests.size)
    }

    @Test
    fun `protected endpoint returns UNAUTHENTICATED when refresh still yields 401`() = runBlocking {
        val transport = FakeTransport {
            WorkerHttpResponse(
                401,
                """{"error":{"status":"unauthenticated","message":"Invalid token"}}"""
            )
        }
        val client = WorkerBackendApiClient(
            baseUrl = "https://worker.example.com",
            idTokenProvider = FirebaseIdTokenProvider { force -> if (force) "tok-2" else "tok-1" },
            transport = transport,
            warningLogger = { _, _ -> }
        )

        val err = client.submitTestAttempt("att_1").exceptionOrNull() as BackendCallException
        assertEquals(BackendErrorReason.UNAUTHENTICATED, err.reason)
        assertEquals(2, transport.requests.size)
    }

    @Test
    fun `missing ID token returns UNAUTHENTICATED without hitting transport`() = runBlocking {
        val transport = FakeTransport { error("Transport must not be invoked without token") }
        val client = WorkerBackendApiClient(
            baseUrl = "https://worker.example.com",
            idTokenProvider = FirebaseIdTokenProvider { null },
            transport = transport,
            warningLogger = { _, _ -> }
        )

        val err = client.startTestAttempt("test_1").exceptionOrNull() as BackendCallException
        assertEquals(BackendErrorReason.UNAUTHENTICATED, err.reason)
        assertTrue(transport.requests.isEmpty())
    }

    @Test
    fun `public authenticateStudentWithId does not retry 401 and maps invalid credentials`() = runBlocking {
        val transport = FakeTransport {
            WorkerHttpResponse(
                401,
                """{"error":{"status":"unauthenticated","message":"Invalid Student ID or password."}}"""
            )
        }
        val client = WorkerBackendApiClient(
            baseUrl = "https://worker.example.com",
            idTokenProvider = FirebaseIdTokenProvider { "unused" },
            transport = transport,
            warningLogger = { _, _ -> }
        )

        val err = client.authenticateStudentWithId("FS-1", "wrong").exceptionOrNull() as BackendCallException
        assertEquals(BackendErrorReason.UNAUTHENTICATED, err.reason)
        assertEquals("Invalid Student ID or password.", err.userMessage)
        assertEquals(1, transport.requests.size)
    }

    // -------------------------------------------------------------------------
    // 3. Permission, precondition, validation & config errors
    // -------------------------------------------------------------------------

    @Test
    fun `HTTP permission and precondition errors map to expected BackendErrorReason`() = runBlocking {
        val scenarios = listOf(
            Triple(403, """{"error":{"status":"permission-denied","message":"Your student account has been suspended."}}""", BackendErrorReason.PERMISSION_DENIED),
            Triple(412, """{"error":{"status":"failed-precondition","message":"Temporary password change required."}}""", BackendErrorReason.FAILED_PRECONDITION),
            Triple(412, """{"error":{"status":"failed-precondition","message":"R2 private media storage is not configured."}}""", BackendErrorReason.FAILED_PRECONDITION),
            Triple(408, """{"error":{"status":"deadline-exceeded","message":"Attempt expired."}}""", BackendErrorReason.DEADLINE_EXCEEDED),
            Triple(429, """{"error":{"status":"resource-exhausted","message":"Rate limit hit."}}""", BackendErrorReason.RESOURCE_EXHAUSTED),
            Triple(400, """{"error":{"status":"invalid-argument","message":"Bad studentId format"}}""", BackendErrorReason.INVALID_ARGUMENT),
            Triple(404, """{"error":{"status":"not-found","message":"Attempt not found"}}""", BackendErrorReason.NOT_FOUND)
        )

        scenarios.forEach { (status, body, expectedReason) ->
            val client = WorkerBackendApiClient(
                baseUrl = "https://worker.example.com",
                idTokenProvider = FirebaseIdTokenProvider { "tok" },
                transport = FakeTransport { WorkerHttpResponse(status, body) },
                warningLogger = { _, _ -> }
            )
            val err = client.startTestAttempt("test_1").exceptionOrNull() as BackendCallException
            assertEquals("Expected $expectedReason for HTTP $status", expectedReason, err.reason)
        }
    }

    @Test
    fun `blank or insecure non-loopback baseUrl fails fast with FAILED_PRECONDITION`() = runBlocking {
        listOf("", "   ", "http://worker.example.com").forEach { badBase ->
            val client = WorkerBackendApiClient(
                baseUrl = badBase,
                idTokenProvider = FirebaseIdTokenProvider { "tok" },
                transport = FakeTransport { error("Should not call transport") },
                warningLogger = { _, _ -> }
            )
            val err = client.startTestAttempt("test_1").exceptionOrNull() as BackendCallException
            assertEquals(BackendErrorReason.FAILED_PRECONDITION, err.reason)
        }
    }

    // -------------------------------------------------------------------------
    // 4. Malformed responses & network failures
    // -------------------------------------------------------------------------

    @Test
    fun `malformed JSON empty body missing result and unsafe media URL return UNKNOWN`() = runBlocking {
        val malformedResponses = listOf(
            "not-json-at-all",
            "",
            """{"other":{}}""",
            """{"result":{}}"""
        )

        malformedResponses.forEach { body ->
            val client = WorkerBackendApiClient(
                baseUrl = "https://worker.example.com",
                idTokenProvider = FirebaseIdTokenProvider { "tok" },
                transport = FakeTransport { WorkerHttpResponse(200, body) },
                warningLogger = { _, _ -> }
            )
            val err = client.presignMediaRead("courses/c1/pdfs/guide.pdf").exceptionOrNull() as BackendCallException
            assertEquals(BackendErrorReason.UNKNOWN, err.reason)
        }

        // Unsafe http:// non-loopback presigned URL returned by server
        val unsafeUrlClient = WorkerBackendApiClient(
            baseUrl = "https://worker.example.com",
            idTokenProvider = FirebaseIdTokenProvider { "tok" },
            transport = FakeTransport {
                WorkerHttpResponse(
                    200,
                    """{"result":{"storagePath":"courses/c1/pdfs/guide.pdf","url":"http://evil.example.com/file.pdf","expiresAtMillis":9999999999999}}"""
                )
            },
            warningLogger = { _, _ -> }
        )
        val unsafeErr = unsafeUrlClient.presignMediaRead("courses/c1/pdfs/guide.pdf")
            .exceptionOrNull() as BackendCallException
        assertEquals(BackendErrorReason.UNKNOWN, unsafeErr.reason)
    }

    @Test
    fun `transport IOException maps to UNAVAILABLE`() = runBlocking {
        val client = WorkerBackendApiClient(
            baseUrl = "https://worker.example.com",
            idTokenProvider = FirebaseIdTokenProvider { "tok" },
            transport = FakeTransport { throw IOException("Socket timeout") },
            warningLogger = { _, _ -> }
        )

        val err = client.lockExamAnswer("att_1", 0, 2).exceptionOrNull() as BackendCallException
        assertEquals(BackendErrorReason.UNAVAILABLE, err.reason)
    }

    // -------------------------------------------------------------------------
    // 5. Loopback HttpServer integration + AuthenticatedMediaLoader R2 URL handling
    // -------------------------------------------------------------------------

    @Test
    fun `AuthenticatedMediaLoader downloads PDFs certificates and thumbnails via Worker presignRead without forwarding Bearer to R2`() = runBlocking {
        val pdfBytes = "%PDF-1.4\n1 0 obj\n<<>>\nendobj\ntrailer\n<<>>\n%%EOF".toByteArray()
        val certBytes = "%PDF-1.4\nCERTIFICATE".toByteArray()
        val pngBytes = createValidPngBytes()
        val presignCalls = AtomicInteger(0)
        val r2AuthHeadersSeen = mutableListOf<String?>()

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val port = server.address.port
        val baseUrl = "http://127.0.0.1:$port"

        server.createContext("/api/media/presignRead") { exchange ->
            val auth = exchange.requestHeaders.getFirst("Authorization")
            val bodyText = exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
            if (auth != "Bearer valid-student-token") {
                val err = """{"error":{"status":"unauthenticated","message":"Unauthorized"}}""".toByteArray()
                exchange.sendResponseHeaders(401, err.size.toLong())
                exchange.responseBody.use { it.write(err) }
                return@createContext
            }

            presignCalls.incrementAndGet()
            val storagePath = JSONObject(bodyText).getJSONObject("data").getString("storagePath")
            val r2Path = when {
                storagePath.endsWith(".pdf") && storagePath.startsWith("certificates/") -> "/r2/cert.pdf?X-Amz-Signature=sig1"
                storagePath.endsWith(".pdf") -> "/r2/lesson.pdf?X-Amz-Signature=sig2"
                storagePath.endsWith(".mp4") -> "/r2/video.mp4?X-Amz-Signature=sig3"
                else -> "/r2/thumb.png?X-Amz-Signature=sig4"
            }
            val resp = JSONObject().put(
                "result",
                JSONObject()
                    .put("storagePath", storagePath)
                    .put("url", "$baseUrl$r2Path")
                    .put("expiresAtMillis", System.currentTimeMillis() + 600_000L)
            ).toString().toByteArray()
            exchange.sendResponseHeaders(200, resp.size.toLong())
            exchange.responseBody.use { it.write(resp) }
        }

        fun registerR2File(route: String, bytes: ByteArray, contentType: String) {
            server.createContext(route) { exchange ->
                r2AuthHeadersSeen += exchange.requestHeaders.getFirst("Authorization")
                exchange.responseHeaders.add("Content-Type", contentType)
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
        }
        registerR2File("/r2/lesson.pdf", pdfBytes, "application/pdf")
        registerR2File("/r2/cert.pdf", certBytes, "application/pdf")
        registerR2File("/r2/thumb.png", pngBytes, "image/png")

        server.start()
        try {
            val workerClient = WorkerBackendApiClient(
                baseUrl = baseUrl,
                idTokenProvider = FirebaseIdTokenProvider { "valid-student-token" },
                transport = HttpURLConnectionWorkerTransport(),
                warningLogger = { _, _ -> }
            )
            AuthenticatedMediaLoader.configure(workerClient)

            // 1. Lesson PDF downloaded and cached
            val lessonPdf = AuthenticatedMediaLoader.downloadPdfToCache(
                context = context,
                storagePath = "courses/c1/pdfs/guide.pdf"
            ).getOrThrow()
            assertTrue(lessonPdf.exists())
            assertTrue(lessonPdf.parentFile?.name == "study_pdfs")
            assertEquals(String(pdfBytes), lessonPdf.readText())

            // 2. Certificate PDF downloaded to certificates/ cache
            val certPdf = AuthenticatedMediaLoader.downloadCertificatePdfToCache(
                context = context,
                storagePath = "certificates/uid_1/cert_1.pdf"
            ).getOrThrow()
            assertTrue(certPdf.exists())
            assertTrue(certPdf.parentFile?.name == "certificates")
            assertEquals(String(certBytes), certPdf.readText())

            // Reject non-certificates/ path for certificate helper
            val invalidCert = AuthenticatedMediaLoader.downloadCertificatePdfToCache(
                context = context,
                storagePath = "courses/c1/pdfs/guide.pdf"
            )
            assertTrue(invalidCert.isFailure)
            assertEquals(
                BackendErrorReason.INVALID_ARGUMENT,
                (invalidCert.exceptionOrNull() as BackendCallException).reason
            )

            // 3. Thumbnail downloaded & decoded as Bitmap
            val thumbBitmap = AuthenticatedMediaLoader.loadCourseThumbnail(
                context = context,
                thumbnailUrl = null,
                thumbnailStoragePath = "courses/c1/thumbnails/cover.png"
            )
            assertNotNull(thumbBitmap)
            assertEquals(4, thumbBitmap!!.width)

            // 4. R2 Video source presigned with empty headers (no Bearer header attached)
            val videoSource = AuthenticatedMediaLoader.resolvePlayableVideoSource(
                storagePath = "courses/c1/videos/drill.mp4",
                externalUrl = null
            ).getOrThrow()
            assertFalse(videoSource.isExternalUrl)
            assertTrue(videoSource.headers.isEmpty())
            assertTrue(videoSource.uri.toString().startsWith("$baseUrl/r2/video.mp4"))

            // Cached presign URL reused without second network call
            val videoSourceCached = AuthenticatedMediaLoader.resolvePlayableVideoSource(
                storagePath = "courses/c1/videos/drill.mp4",
                externalUrl = null
            ).getOrThrow()
            assertEquals(videoSource.uri, videoSourceCached.uri)
            assertEquals(4, presignCalls.get())

            // External HTTPS URL bypasses presignRead
            val externalSource = AuthenticatedMediaLoader.resolvePlayableVideoSource(
                storagePath = "courses/c1/videos/ignored.mp4",
                externalUrl = "https://cdn.example.org/videos/intro.mp4"
            ).getOrThrow()
            assertTrue(externalSource.isExternalUrl)
            assertTrue(externalSource.headers.isEmpty())
            assertEquals("https://cdn.example.org/videos/intro.mp4", externalSource.uri.toString())
            assertEquals(4, presignCalls.get())

            // Verify zero Authorization headers were ever sent to R2 signed URLs
            assertEquals(3, r2AuthHeadersSeen.size)
            assertTrue(r2AuthHeadersSeen.all { it == null })
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `resolveSignedMediaUrl refreshes cached entry within 30s expiry buffer and propagates presign error`() = runBlocking {
        var now = 1_000_000L
        val calls = AtomicInteger(0)
        val mockGateway = object : com.example.data.remote.MediaPresignGateway {
            override suspend fun presignMediaRead(storagePath: String): Result<PresignedMediaReadResult> {
                val n = calls.incrementAndGet()
                return if (n <= 2) {
                    Result.success(
                        PresignedMediaReadResult(
                            storagePath = storagePath,
                            url = "https://r2.example.com/signed/$n",
                            expiresAtMillis = 1_100_000L
                        )
                    )
                } else {
                    Result.failure(
                        BackendCallException(
                            BackendErrorReason.PERMISSION_DENIED,
                            "Access denied."
                        )
                    )
                }
            }
        }

        // Initial resolve -> call #1
        val first = AuthenticatedMediaLoader.resolveSignedMediaUrl(
            storagePath = "courses/c1/videos/a.mp4",
            presignGateway = mockGateway,
            nowMillisProvider = { now }
        ).getOrThrow()
        assertEquals("https://r2.example.com/signed/1", first.url)
        assertEquals(1, calls.get())

        // With 45s left (> 30s buffer) -> uses cache
        now = 1_055_000L
        val second = AuthenticatedMediaLoader.resolveSignedMediaUrl(
            storagePath = "courses/c1/videos/a.mp4",
            presignGateway = mockGateway,
            nowMillisProvider = { now }
        ).getOrThrow()
        assertEquals("https://r2.example.com/signed/1", second.url)
        assertEquals(1, calls.get())

        // With 20s left (<= 30s buffer) -> refreshes -> call #2
        now = 1_080_000L
        val third = AuthenticatedMediaLoader.resolveSignedMediaUrl(
            storagePath = "courses/c1/videos/a.mp4",
            presignGateway = mockGateway,
            nowMillisProvider = { now }
        ).getOrThrow()
        assertEquals("https://r2.example.com/signed/2", third.url)
        assertEquals(2, calls.get())

        // Force refresh error propagates cleanly -> call #3
        val fourth = AuthenticatedMediaLoader.resolveSignedMediaUrl(
            storagePath = "courses/c1/videos/a.mp4",
            forceRefresh = true,
            presignGateway = mockGateway,
            nowMillisProvider = { now }
        )
        assertTrue(fourth.isFailure)
        assertEquals(
            BackendErrorReason.PERMISSION_DENIED,
            (fourth.exceptionOrNull() as BackendCallException).reason
        )
    }

    // -------------------------------------------------------------------------
    // 6. BuildConfig Worker URL & Backward-compatible Firebase Storage media resolution
    // -------------------------------------------------------------------------

    @Test
    fun `BuildConfig WORKER_API_BASE_URL is configured to production Worker endpoint`() {
        assertEquals(
            "https://firesafety-api.horlicksassamcampaign.workers.dev",
            BuildConfig.WORKER_API_BASE_URL
        )
    }

    @Test
    fun `Firebase Storage gs URI and legacy relative paths bypass R2 presign and download via Firebase Storage REST`() = runBlocking {
        val legacyPdfBytes = "%PDF-1.4\nLEGACY-FIREBASE-PDF".toByteArray()
        val legacyCertBytes = "%PDF-1.4\nLEGACY-FIREBASE-CERT".toByteArray()
        val legacyThumbBytes = createValidPngBytes()
        val presignCalls = AtomicInteger(0)
        val fbMetaAuthHeaders = mutableListOf<String?>()

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val port = server.address.port
        val baseUrl = "http://127.0.0.1:$port"

        server.createContext("/v0/b/test-bucket.firebasestorage.app/o/") { exchange ->
            val rawQuery = exchange.requestURI.rawQuery.orEmpty()
            val decodedPath = exchange.requestURI.rawPath
                .removePrefix("/v0/b/test-bucket.firebasestorage.app/o/")
                .let { java.net.URLDecoder.decode(it, "UTF-8") }

            if (rawQuery.contains("alt=media")) {
                when (decodedPath) {
                    "courses/course_fire_101/lesson_1.pdf" -> {
                        exchange.sendResponseHeaders(200, legacyPdfBytes.size.toLong())
                        exchange.responseBody.use { it.write(legacyPdfBytes) }
                    }
                    "certificates/uid_1/legacy_cert.pdf" -> {
                        assertEquals("tok=fb-tok-cert", "tok=${rawQuery.substringAfter("token=")}")
                        exchange.sendResponseHeaders(200, legacyCertBytes.size.toLong())
                        exchange.responseBody.use { it.write(legacyCertBytes) }
                    }
                    "legacy/thumbnails/cover.png" -> {
                        assertEquals("Firebase fb-student-id-token", exchange.requestHeaders.getFirst("Authorization"))
                        exchange.sendResponseHeaders(200, legacyThumbBytes.size.toLong())
                        exchange.responseBody.use { it.write(legacyThumbBytes) }
                    }
                    else -> exchange.sendResponseHeaders(404, -1)
                }
                return@createContext
            }

            fbMetaAuthHeaders += exchange.requestHeaders.getFirst("Authorization")
            assertEquals("Firebase fb-student-id-token", exchange.requestHeaders.getFirst("Authorization"))

            val jsonBody = when (decodedPath) {
                "courses/course_fire_101/lesson_1.pdf" -> """{"downloadTokens":"fb-tok-pdf"}"""
                "certificates/uid_1/legacy_cert.pdf" -> """{"downloadTokens":"fb-tok-cert"}"""
                "courses/c1/videos/legacy.mp4" -> """{"downloadTokens":"fb-tok-vid"}"""
                "legacy/thumbnails/cover.png" -> """{"name":"legacy/thumbnails/cover.png"}"""
                else -> {
                    exchange.sendResponseHeaders(404, -1)
                    return@createContext
                }
            }.toByteArray()

            exchange.sendResponseHeaders(200, jsonBody.size.toLong())
            exchange.responseBody.use { it.write(jsonBody) }
        }

        server.start()
        try {
            val countingPresignGateway = object : com.example.data.remote.MediaPresignGateway {
                override suspend fun presignMediaRead(storagePath: String): Result<PresignedMediaReadResult> {
                    presignCalls.incrementAndGet()
                    error("R2 presign must not be called for gs:// or legacy non-R2 paths")
                }
            }
            val firebaseResolver = com.example.data.remote.DefaultFirebaseStorageMediaResolver(
                idTokenProvider = FirebaseIdTokenProvider { "fb-student-id-token" },
                bucketProvider = { "test-bucket.firebasestorage.app" },
                apiBaseUrl = "$baseUrl/v0"
            )
            AuthenticatedMediaLoader.configure(countingPresignGateway, firebaseResolver)

            // 1. Legacy non-R2 PDF path
            val pdfFile = AuthenticatedMediaLoader.downloadPdfToCache(
                context = context,
                storagePath = "courses/course_fire_101/lesson_1.pdf"
            ).getOrThrow()
            assertEquals(String(legacyPdfBytes), pdfFile.readText())

            // 2. Explicit gs:// certificate PDF URI
            val certFile = AuthenticatedMediaLoader.downloadCertificatePdfToCache(
                context = context,
                storagePath = "gs://test-bucket.firebasestorage.app/certificates/uid_1/legacy_cert.pdf"
            ).getOrThrow()
            assertEquals(String(legacyCertBytes), certFile.readText())

            // 3. Explicit gs:// video URI
            val videoSource = AuthenticatedMediaLoader.resolvePlayableVideoSource(
                storagePath = "gs://test-bucket.firebasestorage.app/courses/c1/videos/legacy.mp4",
                externalUrl = null
            ).getOrThrow()
            assertTrue(videoSource.uri.toString().contains("alt=media&token=fb-tok-vid"))
            assertTrue(videoSource.headers.isEmpty())

            // 4. Legacy thumbnail without downloadTokens uses Authorization: Firebase header
            val thumbBitmap = AuthenticatedMediaLoader.loadCourseThumbnail(
                context = context,
                thumbnailUrl = null,
                thumbnailStoragePath = "legacy/thumbnails/cover.png"
            )
            assertNotNull(thumbBitmap)
            assertEquals(4, thumbBitmap!!.width)

            assertEquals(0, presignCalls.get())
            assertEquals(4, fbMetaAuthHeaders.size)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `R2 404 or R2 unconfigured seamlessly falls back to Firebase Storage for videos, PDFs, certificates, and thumbnails`() = runBlocking {
        val fbPdfBytes = "%PDF-1.4\nFB-FALLBACK-PDF".toByteArray()
        val fbCertBytes = "%PDF-1.4\nFB-FALLBACK-CERT".toByteArray()
        val fbThumbBytes = createValidPngBytes()
        val r2AuthHeaders = mutableListOf<String?>()

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val port = server.address.port
        val baseUrl = "http://127.0.0.1:$port"

        // Worker returns valid R2 URLs, but the R2 routes return 404 (files only live in Firebase Storage)
        server.createContext("/api/media/presignRead") { exchange ->
            val bodyText = exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
            val storagePath = JSONObject(bodyText).getJSONObject("data").getString("storagePath")
            if (storagePath.contains("unconfigured")) {
                val err = """{"error":{"status":"failed-precondition","message":"Cloudflare R2 private media storage is not configured"}}""".toByteArray()
                exchange.sendResponseHeaders(412, err.size.toLong())
                exchange.responseBody.use { it.write(err) }
                return@createContext
            }
            val resp = JSONObject().put(
                "result",
                JSONObject()
                    .put("storagePath", storagePath)
                    .put("url", "$baseUrl/r2/$storagePath")
                    .put("expiresAtMillis", System.currentTimeMillis() + 600_000L)
            ).toString().toByteArray()
            exchange.sendResponseHeaders(200, resp.size.toLong())
            exchange.responseBody.use { it.write(resp) }
        }
        server.createContext("/r2/") { exchange ->
            r2AuthHeaders += exchange.requestHeaders.getFirst("Authorization")
            exchange.sendResponseHeaders(404, -1)
        }
        server.createContext("/fb/") { exchange ->
            val path = exchange.requestURI.path
            when {
                path.endsWith(".pdf") && path.contains("/certificates/") -> {
                    exchange.sendResponseHeaders(200, fbCertBytes.size.toLong())
                    exchange.responseBody.use { it.write(fbCertBytes) }
                }
                path.endsWith(".pdf") -> {
                    exchange.sendResponseHeaders(200, fbPdfBytes.size.toLong())
                    exchange.responseBody.use { it.write(fbPdfBytes) }
                }
                path.endsWith(".png") -> {
                    exchange.sendResponseHeaders(200, fbThumbBytes.size.toLong())
                    exchange.responseBody.use { it.write(fbThumbBytes) }
                }
                else -> exchange.sendResponseHeaders(200, 1)
            }
        }

        server.start()
        try {
            val workerClient = WorkerBackendApiClient(
                baseUrl = baseUrl,
                idTokenProvider = FirebaseIdTokenProvider { "valid-student-token" },
                transport = HttpURLConnectionWorkerTransport(),
                warningLogger = { _, _ -> }
            )
            val fakeFirebaseResolver = com.example.data.remote.FirebaseStorageMediaResolver { path ->
                Result.success(
                    com.example.data.remote.FirebaseStorageResolvedUrl(
                        url = "$baseUrl/fb/$path?alt=media&token=fb-token",
                        headers = emptyMap()
                    )
                )
            }
            AuthenticatedMediaLoader.configure(workerClient, fakeFirebaseResolver)

            // Video 404 on R2 -> falls back to Firebase Storage
            val videoSource = AuthenticatedMediaLoader.resolvePlayableVideoSource(
                storagePath = "courses/c1/videos/old_lesson.mp4",
                externalUrl = null
            ).getOrThrow()
            assertEquals("$baseUrl/fb/courses/c1/videos/old_lesson.mp4?alt=media&token=fb-token", videoSource.uri.toString())

            // Lesson PDF 404 on R2 -> falls back to Firebase Storage
            val pdfFile = AuthenticatedMediaLoader.downloadPdfToCache(
                context = context,
                storagePath = "courses/c1/pdfs/old_guide.pdf"
            ).getOrThrow()
            assertEquals(String(fbPdfBytes), pdfFile.readText())

            // Certificate PDF when R2 fails with 412 unconfigured -> falls back to Firebase Storage
            val certFile = AuthenticatedMediaLoader.downloadCertificatePdfToCache(
                context = context,
                storagePath = "certificates/uid_1/unconfigured_cert.pdf"
            ).getOrThrow()
            assertEquals(String(fbCertBytes), certFile.readText())

            // Thumbnail 404 on R2 -> falls back to Firebase Storage
            val thumb = AuthenticatedMediaLoader.loadCourseThumbnail(
                context = context,
                thumbnailUrl = null,
                thumbnailStoragePath = "courses/c1/thumbnails/old_thumb.png"
            )
            assertNotNull(thumb)
            assertEquals(4, thumb!!.width)

            // Never leak Authorization headers to R2 probes/downloads
            assertTrue(r2AuthHeaders.isNotEmpty())
            assertTrue(r2AuthHeaders.all { it == null })
        } finally {
            server.stop(0)
        }
    }
}

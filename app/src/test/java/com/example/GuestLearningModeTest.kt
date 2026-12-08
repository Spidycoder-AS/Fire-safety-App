package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FireSafetyDatabase
import com.example.data.local.LessonProgressEntity
import com.example.data.model.AccountStatus
import com.example.data.model.ApprovalStatus
import com.example.data.model.AttemptAnswerRecord
import com.example.data.model.AttemptStatus
import com.example.data.model.CertificateItem
import com.example.data.model.Course
import com.example.data.model.CourseCategory
import com.example.data.model.CourseModule
import com.example.data.model.GUEST_LOCAL_STUDENT_ID
import com.example.data.model.GradedQuestionFeedback
import com.example.data.model.LessonItem
import com.example.data.model.LiveClassItem
import com.example.data.model.MockQuestion
import com.example.data.model.MockTest
import com.example.data.model.PersonalNote
import com.example.data.model.StudentAccount
import com.example.data.model.TestMode
import com.example.data.remote.AuthenticatedMediaLoader
import com.example.data.remote.BackendCallException
import com.example.data.remote.BackendErrorReason
import com.example.data.remote.BackendFunctionsGateway
import com.example.data.remote.ChangePasswordResult
import com.example.data.remote.CloudSyncGateway
import com.example.data.remote.FirebaseIdTokenProvider
import com.example.data.remote.GuestCatalogResult
import com.example.data.remote.LockExamAnswerResult
import com.example.data.remote.MediaPresignGateway
import com.example.data.remote.PasswordResetRequestResult
import com.example.data.remote.PresignedMediaReadResult
import com.example.data.remote.RemoteLessonProgress
import com.example.data.remote.RemoteTestAttempt
import com.example.data.remote.SaveExamAnswerResult
import com.example.data.remote.StartTestAttemptResult
import com.example.data.remote.StudentLoginResult
import com.example.data.remote.SubmitTestAttemptResult
import com.example.data.remote.UserProfile
import com.example.data.remote.WorkerBackendApiClient
import com.example.data.remote.WorkerHttpResponse
import com.example.data.remote.WorkerHttpTransport
import com.example.data.repository.AnalyticsCalculator
import com.example.data.repository.LearningRepository
import com.example.ui.screens.CertificatesScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.PersonalNotesScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.FireSafetyTheme
import com.example.ui.viewmodel.AppViewModel
import com.example.ui.viewmodel.AuthUiState
import com.example.ui.viewmodel.StudentAccessGateState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp")
class GuestLearningModeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: FireSafetyDatabase
    private lateinit var repository: LearningRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        AuthenticatedMediaLoader.resetForTests()
        File(context.cacheDir, "study_pdfs").deleteRecursively()
        File(context.cacheDir, "certificates").deleteRecursively()
        database = Room.inMemoryDatabaseBuilder(context, FireSafetyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = LearningRepository(database.learningDao())
    }

    @After
    fun tearDown() {
        AuthenticatedMediaLoader.resetForTests()
        database.close()
    }

    private fun sampleGuestAccount(): StudentAccount = StudentAccount(
        studentId = "Guest",
        userUid = GUEST_LOCAL_STUDENT_ID,
        name = "Guest Learner",
        courseTitle = "Fire & Safety Training",
        batchLabel = "Guest Mode",
        approvalStatus = ApprovalStatus.APPROVED,
        accountStatus = AccountStatus.ACTIVE,
        isProfileLoaded = true,
        isGuest = true
    )

    private fun sampleCourse(): Course = Course(
        id = "course_fire_101",
        title = "Industrial Fire Prevention",
        category = CourseCategory.FIRE_PREVENTION,
        subtitle = "Core industrial suppression & evacuation",
        overview = "Overview",
        estimatedHours = "4 hrs",
        modules = listOf(
            CourseModule(
                id = "mod_1",
                courseId = "course_fire_101",
                title = "Extinguisher Classes",
                description = "Class A, B, C, D and electrical fires",
                order = 1
            )
        ),
        lessons = listOf(
            LessonItem(
                id = "lesson_1",
                courseId = "course_fire_101",
                moduleId = "mod_1",
                orderNumber = 1,
                subjectName = "Extinguisher Classes",
                title = "Class C Electrical Fires",
                durationLabel = "12 min",
                durationMinutes = 12,
                description = "Selecting non-conductive agents",
                videoStoragePath = "courses/course_fire_101/videos/class_c.mp4",
                pdfStoragePath = "courses/course_fire_101/pdfs/class_c_notes.pdf"
            ),
            LessonItem(
                id = "lesson_2",
                courseId = "course_fire_101",
                moduleId = "mod_1",
                orderNumber = 2,
                subjectName = "Evacuation",
                title = "Assembly Point Protocol",
                durationLabel = "8 min",
                durationMinutes = 8,
                description = "Safe egress routes",
                videoExternalUrl = "https://cdn.example.org/videos/assembly.mp4"
            )
        )
    )

    private fun sampleMockTest(): MockTest = MockTest(
        id = "test_fire_1",
        title = "Extinguisher Readiness Exam",
        description = "Timed practice",
        courseId = "course_fire_101",
        mode = TestMode.EXAM,
        passingScore = 1,
        estimatedMinutes = 15,
        negativeMarking = 0.25,
        questionCount = 2,
        showExplanationsAfterSubmit = true,
        questions = listOf(
            MockQuestion(
                id = "q1",
                index = 0,
                prompt = "Which extinguisher is safest on energized panels?",
                options = listOf("Water", "CO2", "Foam", "Wet Chemical"),
                topic = "Extinguishers",
                marks = 1
            ),
            MockQuestion(
                id = "q2",
                index = 1,
                prompt = "First action on discovering a fire?",
                options = listOf("Raise alarm", "Hide", "Use elevator", "Open all windows"),
                topic = "Evacuation",
                marks = 1
            )
        )
    )

    private class RecordingGateway(
        private val guestCatalogResult: Result<GuestCatalogResult>,
        private val guestSubmitHandler: (String, String, List<AttemptAnswerRecord>) -> Result<SubmitTestAttemptResult> =
            { _, attemptId, _ ->
                Result.success(
                    SubmitTestAttemptResult(
                        attemptId = attemptId,
                        status = AttemptStatus.COMPLETED,
                        submittedAtMillis = 1_700_000_999_000L,
                        totalQuestions = 2,
                        passingScore = 1,
                        correctCount = 1,
                        incorrectCount = 1,
                        unansweredCount = 0,
                        scorePercent = 50,
                        passed = true,
                        earnedMarks = 0.75,
                        maxMarks = 2.0,
                        negativeMarksDeducted = 0.25,
                        gradedFeedback = listOf(
                            GradedQuestionFeedback(0, "q1", 1, 1, true, "CO2 leaves no conductive residue."),
                            GradedQuestionFeedback(1, "q2", 2, 0, false, "Always raise alarm first.")
                        )
                    )
                )
            }
    ) : BackendFunctionsGateway {
        var protectedCalls = 0
        var guestCatalogCalls = 0
        var guestSubmitCalls = 0

        override suspend fun authenticateStudentWithId(studentId: String, password: String): Result<StudentLoginResult> {
            protectedCalls++
            error("Protected endpoint must not be called")
        }

        override suspend fun authenticateStudentWithPhone(): Result<StudentLoginResult> {
            protectedCalls++
            error("Protected endpoint must not be called")
        }

        override suspend fun changeStudentPassword(currentPassword: String?, newPassword: String): Result<ChangePasswordResult> {
            protectedCalls++
            error("Protected endpoint must not be called")
        }

        override suspend fun requestStudentPasswordReset(studentId: String): Result<PasswordResetRequestResult> {
            protectedCalls++
            error("Protected endpoint must not be called")
        }

        override suspend fun startTestAttempt(testId: String): Result<StartTestAttemptResult> {
            protectedCalls++
            error("Authenticated startTestAttempt must not be called for guest")
        }

        override suspend fun saveExamAnswer(attemptId: String, questionIndex: Int, selectedOptionIndex: Int?): Result<SaveExamAnswerResult> {
            protectedCalls++
            error("Authenticated saveExamAnswer must not be called for guest")
        }

        override suspend fun lockExamAnswer(attemptId: String, questionIndex: Int, selectedOptionIndex: Int?): Result<LockExamAnswerResult> {
            protectedCalls++
            error("Authenticated lockExamAnswer must not be called for guest")
        }

        override suspend fun submitTestAttempt(attemptId: String): Result<SubmitTestAttemptResult> {
            protectedCalls++
            error("Authenticated submitTestAttempt must not be called for guest")
        }

        override suspend fun fetchGuestCatalog(): Result<GuestCatalogResult> {
            guestCatalogCalls++
            return guestCatalogResult
        }

        override suspend fun submitGuestMockTest(
            testId: String,
            attemptId: String,
            answers: List<AttemptAnswerRecord>
        ): Result<SubmitTestAttemptResult> {
            guestSubmitCalls++
            return guestSubmitHandler(testId, attemptId, answers)
        }
    }

    private class RecordingCloudSyncGateway(
        private val guestCourses: Result<List<Course>> = Result.success(emptyList()),
        private val guestTests: Result<List<MockTest>> = Result.success(emptyList()),
        private val guestClasses: Result<List<LiveClassItem>> = Result.success(emptyList()),
        private val userProfile: UserProfile? = null
    ) : CloudSyncGateway {
        var protectedSyncCalls = 0

        override suspend fun fetchUserProfileOnce(userId: String): Result<UserProfile?> {
            protectedSyncCalls++
            return Result.success(userProfile)
        }

        override fun observeUserProfile(userId: String): Flow<UserProfile?> {
            protectedSyncCalls++
            return flowOf(userProfile)
        }

        override fun observeLessonProgress(userId: String): Flow<List<RemoteLessonProgress>> {
            protectedSyncCalls++
            return flowOf(emptyList())
        }

        override fun observeTestAttempts(userId: String): Flow<List<RemoteTestAttempt>> {
            protectedSyncCalls++
            return flowOf(emptyList())
        }

        override suspend fun upsertLessonProgress(entity: LessonProgressEntity): Result<Unit> {
            protectedSyncCalls++
            return Result.success(Unit)
        }

        override suspend fun fetchPublishedCourses(): Result<List<Course>> {
            protectedSyncCalls++
            return guestCourses
        }

        override suspend fun fetchPublishedMockTests(): Result<List<MockTest>> {
            protectedSyncCalls++
            return guestTests
        }

        override suspend fun fetchPublishedLiveClasses(): Result<List<LiveClassItem>> {
            protectedSyncCalls++
            return guestClasses
        }

        override suspend fun fetchStudentCertificates(userId: String): Result<List<CertificateItem>> {
            protectedSyncCalls++
            return Result.success(emptyList())
        }

        override fun observePersonalNotes(userId: String): Flow<List<PersonalNote>> {
            protectedSyncCalls++
            return flowOf(emptyList())
        }

        override suspend fun savePersonalNote(
            userId: String,
            noteId: String?,
            courseId: String?,
            lessonId: String?,
            title: String,
            content: String
        ): Result<String> {
            protectedSyncCalls++
            return Result.failure(IllegalStateException("Protected note write must not be called in guest mode"))
        }

        override suspend fun deletePersonalNote(userId: String, noteId: String): Result<Unit> {
            protectedSyncCalls++
            return Result.failure(IllegalStateException("Protected note delete must not be called in guest mode"))
        }
    }

    // -------------------------------------------------------------------------
    // 1. Direct Entry Flows (Welcome & Login)
    // -------------------------------------------------------------------------

    @Test
    fun `WelcomeScreen and LoginScreen expose Continue as Guest without removing OTP or Student ID flows`() {
        var welcomeGuestClicks = 0
        composeRule.setContent {
            FireSafetyTheme {
                WelcomeScreen(
                    onGetStarted = {},
                    onContinueAsGuest = { welcomeGuestClicks++ }
                )
            }
        }
        composeRule.onNodeWithTag("welcome_get_started_button").assertIsDisplayed()
        composeRule.onNodeWithTag("welcome_continue_guest_button")
            .assertIsDisplayed()
            .performClick()
        assertEquals(1, welcomeGuestClicks)
    }

    @Test
    fun `LoginScreen Continue as Guest works directly without OTP or password`() {
        var loginGuestClicks = 0
        composeRule.setContent {
            FireSafetyTheme {
                LoginScreen(
                    state = AuthUiState(showWelcome = false),
                    onLoginMethodChange = {},
                    onCountryCodeChange = {},
                    onPhoneNumberChange = {},
                    onOtpCodeChange = {},
                    onSendOtpClick = {},
                    onVerifyOtpClick = {},
                    onStudentIdChange = {},
                    onPasswordChange = {},
                    onTogglePasswordVisibility = {},
                    onSignInClick = {},
                    onForgotPasswordClick = {},
                    onAdminLoginClick = {},
                    onContinueAsGuest = { loginGuestClicks++ }
                )
            }
        }

        composeRule.onNodeWithTag("login_mode_mobile_otp").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("login_mode_student_id").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("login_continue_guest_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertEquals(1, loginGuestClicks)
    }

    // -------------------------------------------------------------------------
    // 2. Guest Worker HTTP Routes (No Authorization Header)
    // -------------------------------------------------------------------------

    @Test
    fun `WorkerBackendApiClient guest routes send no Authorization header and parse catalog and grading`() = runBlocking {
        val requests = mutableListOf<Triple<String, String, Map<String, String>>>()
        val transport = object : WorkerHttpTransport {
            override suspend fun postJson(
                url: String,
                bodyJson: String,
                headers: Map<String, String>
            ): WorkerHttpResponse {
                requests += Triple(url, bodyJson, headers)
                return when {
                    url.endsWith("/guest/catalog") -> WorkerHttpResponse(
                        200,
                        """
                        {
                          "result": {
                            "courses": [
                              {
                                "courseId": "c1",
                                "title": "Fire Fundamentals",
                                "category": "FIRE_SAFETY",
                                "subtitle": "Core training",
                                "estimatedHours": "3 hrs",
                                "modules": [
                                  { "moduleId": "m1", "courseId": "c1", "title": "Basics", "description": "Intro", "order": 1 }
                                ],
                                "lessons": [
                                  {
                                    "lessonId": "l1",
                                    "courseId": "c1",
                                    "moduleId": "m1",
                                    "order": 1,
                                    "subjectName": "Basics",
                                    "title": "Fire Triangle",
                                    "durationMinutes": 10,
                                    "description": "Heat, fuel, oxygen",
                                    "videoExternalUrl": "https://cdn.example.org/l1.mp4",
                                    "pdfStoragePath": "courses/c1/pdfs/l1.pdf"
                                  }
                                ]
                              }
                            ],
                            "mockTests": [
                              {
                                "testId": "t1",
                                "title": "Quiz 1",
                                "description": "Sanitized quiz",
                                "courseId": "c1",
                                "mode": "EXAM",
                                "passingScore": 1,
                                "durationMinutes": 10,
                                "negativeMarking": 0.25,
                                "questionCount": 1,
                                "showExplanationsAfterSubmit": true,
                                "questions": [
                                  {
                                    "questionId": "q1",
                                    "index": 0,
                                    "prompt": "Elements of fire triangle?",
                                    "options": ["Heat, Fuel, Oxygen", "Water, Air, Wood", "Smoke, Ash, Gas", "Carbon, Iron, Lead"],
                                    "subjectTag": "Basics",
                                    "marks": 2
                                  }
                                ]
                              }
                            ],
                            "liveClasses": [
                              {
                                "classId": "cls_1",
                                "courseId": "c1",
                                "title": "Live Extinguisher Q&A",
                                "instructorName": "Chief Instructor",
                                "scheduledAtMillis": 1700005000000,
                                "durationMinutes": 45,
                                "meetingUrl": "https://meet.example.org/fire"
                              }
                            ]
                          }
                        }
                        """.trimIndent()
                    )
                    url.endsWith("/guest/submitMockTest") -> WorkerHttpResponse(
                        200,
                        """
                        {
                          "result": {
                            "attemptId": "guest_att_1",
                            "status": "COMPLETED",
                            "submittedAtMillis": 1700000900000,
                            "totalQuestions": 1,
                            "passingScore": 1,
                            "correctCount": 1,
                            "incorrectCount": 0,
                            "unansweredCount": 0,
                            "scorePercent": 100,
                            "passed": true,
                            "earnedMarks": 2.0,
                            "maxMarks": 2.0,
                            "negativeMarksDeducted": 0.0,
                            "gradedFeedback": [
                              {
                                "questionIndex": 0,
                                "questionId": "q1",
                                "selectedOptionIndex": 0,
                                "correctOptionIndex": 0,
                                "isCorrect": true,
                                "explanation": "Correct!"
                              }
                            ]
                          }
                        }
                        """.trimIndent()
                    )
                    else -> WorkerHttpResponse(
                        200,
                        """
                        {
                          "result": {
                            "storagePath": "courses/c1/pdfs/l1.pdf",
                            "url": "https://r2.example.org/c1/l1.pdf",
                            "expiresAtMillis": 1800000000000
                          }
                        }
                        """.trimIndent()
                    )
                }
            }
        }

        val client = WorkerBackendApiClient(
            baseUrl = "https://worker.example.com",
            idTokenProvider = FirebaseIdTokenProvider { error("Guest must not request Firebase ID token") },
            transport = transport,
            warningLogger = { _, _ -> }
        )

        val catalog = client.fetchGuestCatalog().getOrThrow()
        assertEquals(1, catalog.courses.size)
        assertEquals("Fire Triangle", catalog.courses.single().lessons.single().title)
        assertEquals("Quiz 1", catalog.mockTests.single().title)
        assertEquals(2, catalog.mockTests.single().questions.single().marks)
        assertEquals("Live Extinguisher Q&A", catalog.liveClasses.single().title)

        val presigned = client.presignGuestMediaRead("courses/c1/pdfs/l1.pdf").getOrThrow()
        assertEquals("https://r2.example.org/c1/l1.pdf", presigned.url)

        val graded = client.submitGuestMockTest(
            testId = "t1",
            attemptId = "guest_att_1",
            answers = listOf(AttemptAnswerRecord("guest_att_1", 0, "q1", 0, isLocked = true, lockedAtMillis = 123L))
        ).getOrThrow()
        assertEquals(AttemptStatus.COMPLETED, graded.status)
        assertEquals(100, graded.scorePercent)
        assertEquals("Correct!", graded.gradedFeedback.single().explanation)

        assertEquals(3, requests.size)
        assertEquals("https://worker.example.com/api/guest/catalog", requests[0].first)
        assertEquals("https://worker.example.com/api/guest/media/presignRead", requests[1].first)
        assertEquals("https://worker.example.com/api/guest/submitMockTest", requests[2].first)
        assertTrue(requests.all { (_, _, headers) -> !headers.containsKey("Authorization") })

        val submitBody = JSONObject(requests[2].second).getJSONObject("data")
        assertEquals("t1", submitBody.getString("testId"))
        assertEquals("guest_att_1", submitBody.getString("attemptId"))
        assertEquals(0, submitBody.getJSONArray("answers").getJSONObject(0).getInt("selectedOptionIndex"))
    }

    // -------------------------------------------------------------------------
    // 3. Guest Media Access & Certificate Blocking
    // -------------------------------------------------------------------------

    @Test
    fun `AuthenticatedMediaLoader guest mode routes course R2 media through presignGuestMediaRead and blocks certificates`() = runBlocking {
        var authPresignCalls = 0
        var guestPresignCalls = 0
        val gateway = object : MediaPresignGateway {
            override suspend fun presignMediaRead(storagePath: String): Result<PresignedMediaReadResult> {
                authPresignCalls++
                error("Authenticated presign must not be called in guest mode")
            }

            override suspend fun presignGuestMediaRead(storagePath: String): Result<PresignedMediaReadResult> {
                guestPresignCalls++
                return Result.success(
                    PresignedMediaReadResult(
                        storagePath = storagePath,
                        url = "https://r2.example.org/$storagePath?sig=guest",
                        expiresAtMillis = System.currentTimeMillis() + 600_000L
                    )
                )
            }
        }
        AuthenticatedMediaLoader.configure(gateway)
        AuthenticatedMediaLoader.setGuestMode(true)

        // Direct external video URL succeeds with zero headers
        val externalVideo = AuthenticatedMediaLoader.resolvePlayableVideoSource(
            storagePath = null,
            externalUrl = "https://cdn.example.org/safety-intro.mp4"
        ).getOrThrow()
        assertTrue(externalVideo.isExternalUrl)
        assertTrue(externalVideo.headers.isEmpty())

        // Course R2 video path routes via presignGuestMediaRead with empty headers
        val courseVideo = AuthenticatedMediaLoader.resolvePlayableVideoSource(
            storagePath = "courses/c1/videos/drill.mp4",
            externalUrl = null
        ).getOrThrow()
        assertFalse(courseVideo.isExternalUrl)
        assertTrue(courseVideo.headers.isEmpty())
        assertEquals(1, guestPresignCalls)
        assertEquals(0, authPresignCalls)

        // Certificate paths are blocked immediately in guest mode
        val certSigned = AuthenticatedMediaLoader.resolveSignedMediaUrl("certificates/uid_1/cert.pdf")
        assertTrue(certSigned.isFailure)
        assertEquals(BackendErrorReason.PERMISSION_DENIED, (certSigned.exceptionOrNull() as BackendCallException).reason)

        val certUrl = AuthenticatedMediaLoader.resolveCertificateUrl("gs://bucket/certificates/uid_1/cert.pdf")
        assertTrue(certUrl.isFailure)
        assertEquals(BackendErrorReason.PERMISSION_DENIED, (certUrl.exceptionOrNull() as BackendCallException).reason)

        val certPdf = AuthenticatedMediaLoader.downloadCertificatePdfToCache(context, "certificates/uid_1/cert.pdf")
        assertTrue(certPdf.isFailure)
        assertEquals(BackendErrorReason.PERMISSION_DENIED, (certPdf.exceptionOrNull() as BackendCallException).reason)
        assertEquals(1, guestPresignCalls)
    }

    // -------------------------------------------------------------------------
    // 4. AppViewModel Guest Lifecycle, Room Persistence & Strict UID Isolation
    // -------------------------------------------------------------------------

    @Test
    fun `guest ViewModel loads catalog without protected reads, completes mock test, persists locally, and stays isolated from real UIDs`() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        try {
            val course = sampleCourse()
            val mockTest = sampleMockTest()
            val gateway = RecordingGateway(
                guestCatalogResult = Result.success(
                    GuestCatalogResult(
                        courses = listOf(course),
                        mockTests = listOf(mockTest),
                        liveClasses = listOf(
                            LiveClassItem(
                                id = "live_1",
                                courseId = course.id,
                                title = "Fire Drill Briefing",
                                instructorName = "Instructor",
                                scheduledAtMillis = 1_700_005_000_000L,
                                durationMinutes = 30,
                                meetingUrl = "https://meet.example.org/fire"
                            )
                        )
                    )
                )
            )
            val sync = RecordingCloudSyncGateway()

            val guestVm = AppViewModel(
                repository = repository,
                currentUserId = GUEST_LOCAL_STUDENT_ID,
                initialStudent = sampleGuestAccount(),
                firestoreSync = sync,
                backendFunctions = gateway,
                isGuestSession = true
            )

            // Collect StateFlows with WhileSubscribed(5_000) so updates flow immediately
            val subJob = launch {
                launch { guestVm.completedLessonIds.collect {} }
                launch { guestVm.completedAttempts.collect {} }
                launch { guestVm.inProgressAttempts.collect {} }
                launch { guestVm.activeAttempt.collect {} }
            }

            assertTrue(guestVm.accessGateState.value is StudentAccessGateState.ApprovedActive)
            assertEquals(1, guestVm.catalogState.value.courses.size)
            assertEquals(1, guestVm.catalogState.value.mockTests.size)
            assertEquals(1, guestVm.catalogState.value.liveClasses.size)
            assertTrue(guestVm.catalogState.value.certificates.isEmpty())
            assertTrue(guestVm.catalogState.value.notes.isEmpty())
            assertEquals(0, gateway.protectedCalls)
            assertEquals(0, sync.protectedSyncCalls)

            // Protected mutations fail safely without touching cloud
            var savedNoteSuccess = true
            guestVm.savePersonalNote(title = "Guest note", content = "Should block") { savedNoteSuccess = it }
            assertFalse(savedNoteSuccess)
            guestVm.deletePersonalNote("note_1")
            guestVm.changeStudentPassword("old", "newPass123")
            assertNotNull(guestVm.passwordChangeError.value)
            assertEquals(0, gateway.protectedCalls)
            assertEquals(0, sync.protectedSyncCalls)

            // Toggle lesson completion locally under GUEST_LOCAL_STUDENT_ID
            guestVm.toggleLessonCompletion("lesson_1", course.id, completed = true)
            val completedIds = withTimeout(5_000L) {
                guestVm.completedLessonIds.first { it == setOf("lesson_1") }
            }
            assertEquals(setOf("lesson_1"), completedIds)
            assertEquals(0, sync.protectedSyncCalls)

            // Complete full Exam-mode mock test lifecycle as guest
            var startedAttemptId: String? = null
            guestVm.startNewMockTest(mockTest.id) { startedAttemptId = it }
            val attemptId = withTimeout(5_000L) {
                guestVm.activeAttemptId.first { it != null && startedAttemptId != null }!!
            }
            assertEquals(attemptId, startedAttemptId)

            guestVm.selectAnswerOption(attemptId, questionIndex = 0, optionIndex = 1)
            val afterSelectQ0 = withTimeout(5_000L) {
                repository.observeAttempt(attemptId, GUEST_LOCAL_STUDENT_ID).first {
                    it != null && it.answers.getOrNull(0)?.selectedOptionIndex == 1
                }!!
            }
            assertFalse(afterSelectQ0.answers[0].isLocked)

            guestVm.confirmAndLockAnswer(attemptId, questionIndex = 0)
            guestVm.selectAnswerOption(attemptId, questionIndex = 1, optionIndex = 2)

            val lockedSnap = withTimeout(5_000L) {
                repository.observeAttempt(attemptId, GUEST_LOCAL_STUDENT_ID).first {
                    it != null && it.answers.getOrNull(0)?.isLocked == true && it.answers.getOrNull(1)?.selectedOptionIndex == 2
                }!!
            }
            assertTrue(lockedSnap.answers[0].isLocked)
            assertEquals(1, lockedSnap.answers[0].selectedOptionIndex)
            assertFalse(lockedSnap.answers[1].isLocked)

            var submittedId: String? = null
            guestVm.submitMockTest(attemptId) { submittedId = it }
            val completedList = withTimeout(5_000L) {
                guestVm.completedAttempts.first { it.size == 1 && submittedId != null }
            }
            assertEquals(attemptId, submittedId)
            assertEquals(1, gateway.guestSubmitCalls)
            assertEquals(0, gateway.protectedCalls)
            assertEquals(1, completedList.size)
            assertEquals(50, completedList.single().scorePercent)
            assertEquals(2, completedList.single().gradedFeedback.size)
            subJob.cancel()

            // Verify persistence across new guest ViewModel instance
            val recreatedGuestVm = AppViewModel(
                repository = repository,
                currentUserId = GUEST_LOCAL_STUDENT_ID,
                initialStudent = sampleGuestAccount(),
                firestoreSync = sync,
                backendFunctions = gateway,
                isGuestSession = true
            )
            val subJob2 = launch {
                launch { recreatedGuestVm.completedLessonIds.collect {} }
                launch { recreatedGuestVm.completedAttempts.collect {} }
            }
            assertEquals(
                setOf("lesson_1"),
                withTimeout(5_000L) { recreatedGuestVm.completedLessonIds.first { it == setOf("lesson_1") } }
            )
            assertEquals(
                1,
                withTimeout(5_000L) { recreatedGuestVm.completedAttempts.first { it.size == 1 } }.size
            )
            subJob2.cancel()

            // Verify strict isolation: real authenticated UID sees zero guest data and guest sees zero real UID data
            repository.setLessonCompleted("uid_real_student", "lesson_2", course.id, completed = true, isSynced = true)
            val realStudentLessons = repository.observeCompletedLessonIds("uid_real_student").first()
            val realStudentAttempts = repository.observeCompletedAttempts("uid_real_student").first()
            assertEquals(setOf("lesson_2"), realStudentLessons)
            assertTrue(realStudentAttempts.isEmpty())

            val guestLessonsAfterRealWrite = repository.observeCompletedLessonIds(GUEST_LOCAL_STUDENT_ID).first()
            assertEquals(setOf("lesson_1"), guestLessonsAfterRealWrite)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `guest ViewModel never queries unauthenticated Firestore when Worker catalog fails`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val course = sampleCourse()
            val gateway = RecordingGateway(
                guestCatalogResult = Result.failure(
                    BackendCallException(BackendErrorReason.UNAVAILABLE, "Worker unavailable")
                )
            )
            val sync = RecordingCloudSyncGateway(
                guestCourses = Result.success(listOf(course)),
                guestTests = Result.success(listOf(sampleMockTest())),
                guestClasses = Result.success(emptyList())
            )

            val guestVm = AppViewModel(
                repository = repository,
                currentUserId = GUEST_LOCAL_STUDENT_ID,
                initialStudent = sampleGuestAccount(),
                firestoreSync = sync,
                backendFunctions = gateway,
                isGuestSession = true
            )

            assertEquals(1, gateway.guestCatalogCalls)
            assertEquals(0, sync.protectedSyncCalls)
            assertTrue(guestVm.catalogState.value.courses.isEmpty())
            assertTrue(guestVm.catalogState.value.mockTests.isEmpty())
            assertTrue(guestVm.catalogState.value.certificates.isEmpty())
            assertEquals("Worker unavailable", guestVm.catalogState.value.errorMessage)
            assertTrue(guestVm.cloudSyncState.value is com.example.ui.viewmodel.CloudSyncUiState.Error)
        } finally {
            Dispatchers.resetMain()
        }
    }

    // -------------------------------------------------------------------------
    // 5. Restricted & Guest-Aware UI Screens
    // -------------------------------------------------------------------------

    @Test
    fun `DashboardScreen shows guest banner and Sign In action while ProfileScreen hides restricted rows`() {
        val guest = sampleGuestAccount()
        val course = sampleCourse()
        val analytics = AnalyticsCalculator.compute(emptyList(), emptyList(), listOf(course))

        var bannerSignInClicks = 0
        composeRule.setContent {
            FireSafetyTheme {
                DashboardScreen(
                    student = guest,
                    courses = listOf(course),
                    mockTests = listOf(sampleMockTest()),
                    liveClassesCount = 1,
                    certificatesCount = 0,
                    notesCount = 0,
                    announcements = emptyList(),
                    isCatalogLoading = false,
                    completedLessonIds = emptySet(),
                    analytics = analytics,
                    onOpenProfile = {},
                    onOpenCourses = {},
                    onOpenCourseDetail = {},
                    onOpenLesson = { _, _ -> },
                    onOpenStudyMaterials = { _, _ -> },
                    onOpenTests = {},
                    onOpenResults = {},
                    onOpenProgress = {},
                    onOpenLiveClasses = {},
                    onOpenCertificates = {},
                    onOpenNotes = {},
                    onSignInClick = { bannerSignInClicks++ }
                )
            }
        }

        composeRule.onNodeWithTag("guest_mode_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("guest_sign_in_banner_button").assertIsDisplayed().performClick()
        assertEquals(1, bannerSignInClicks)
    }

    @Test
    fun `ProfileScreen hides certificates notes password and account info for guests and renames logout`() {
        val guest = sampleGuestAccount()
        val course = sampleCourse()
        val analytics = AnalyticsCalculator.compute(emptyList(), emptyList(), listOf(course))

        var profileSignInClicks = 0
        composeRule.setContent {
            FireSafetyTheme {
                ProfileScreen(
                    student = guest,
                    courses = listOf(course),
                    liveClassesCount = 1,
                    certificatesCount = 0,
                    notesCount = 0,
                    analytics = analytics,
                    completedLessonIds = emptySet(),
                    completedAttempts = emptyList(),
                    onOpenCourses = {},
                    onOpenCourseDetail = {},
                    onViewResults = {},
                    onOpenProgress = {},
                    onOpenLiveClasses = {},
                    onOpenCertificates = {},
                    onOpenNotes = {},
                    onLogout = {},
                    onSignInClick = { profileSignInClicks++ }
                )
            }
        }

        composeRule.onNodeWithText("On-Device Only").assertIsDisplayed()
        composeRule.onNode(hasScrollToIndexAction())
            .performScrollToNode(hasTestTag("guest_sign_in_profile_button"))

        composeRule.onNodeWithTag("profile_certificates_button").assertDoesNotExist()
        composeRule.onNodeWithTag("profile_notes_button").assertDoesNotExist()
        composeRule.onNodeWithTag("profile_change_password_button").assertDoesNotExist()
        composeRule.onNodeWithTag("profile_sync_info_button").assertDoesNotExist()

        composeRule.onNodeWithTag("guest_sign_in_profile_button")
            .assertIsDisplayed()
            .performClick()
        assertEquals(1, profileSignInClicks)

        composeRule.onNode(hasScrollToIndexAction())
            .performScrollToNode(hasTestTag("logout_button"))
        composeRule.onNodeWithTag("logout_button")
            .assertIsDisplayed()
            .assertTextContains("Exit Guest Mode")
    }

    @Test
    fun `CertificatesScreen and PersonalNotesScreen display account-required card and disable protected actions in guest mode`() {
        var certSignInClicks = 0
        composeRule.setContent {
            FireSafetyTheme {
                CertificatesScreen(
                    certificates = listOf(
                        CertificateItem(
                            id = "cert_1",
                            courseId = "course_fire_101",
                            courseTitle = "Fire Safety",
                            certificateNumber = "CERT-001",
                            storagePath = "certificates/uid_1/cert.pdf",
                            issuedAtMillis = 1_700_000_000_000L,
                            revoked = false
                        )
                    ),
                    onBack = {},
                    isGuestMode = true,
                    onSignInClick = { certSignInClicks++ }
                )
            }
        }

        composeRule.onNodeWithTag("certificates_guest_restricted_card").assertIsDisplayed()
        composeRule.onNodeWithTag("view_certificate_cert_1").assertDoesNotExist()
        composeRule.onNodeWithTag("certificates_guest_sign_in_button").performClick()
        assertEquals(1, certSignInClicks)
    }

    @Test
    fun `PersonalNotesScreen hides add note button and shows sign in card for guests`() {
        var notesSignInClicks = 0
        composeRule.setContent {
            FireSafetyTheme {
                PersonalNotesScreen(
                    notes = emptyList(),
                    onSaveNote = { _, _, _ -> },
                    onDeleteNote = {},
                    onBack = {},
                    isGuestMode = true,
                    onSignInClick = { notesSignInClicks++ }
                )
            }
        }

        composeRule.onNodeWithTag("add_note_button").assertDoesNotExist()
        composeRule.onNodeWithTag("notes_guest_restricted_card").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_guest_sign_in_button").performClick()
        assertEquals(1, notesSignInClicks)
    }
}

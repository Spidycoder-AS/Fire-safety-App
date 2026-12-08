package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BundledChapterCatalog
import com.example.data.local.FireSafetyDatabase
import com.example.data.model.AccountStatus
import com.example.data.model.ApprovalStatus
import com.example.data.model.AttemptAnswerRecord
import com.example.data.model.Course
import com.example.data.model.CourseCategory
import com.example.data.model.CourseModule
import com.example.data.model.GUEST_LOCAL_STUDENT_ID
import com.example.data.model.LessonItem
import com.example.data.model.PdfMaterial
import com.example.data.model.StudentAccount
import com.example.data.remote.AuthenticatedMediaLoader
import com.example.data.remote.BackendCallException
import com.example.data.remote.BackendErrorReason
import com.example.data.remote.BackendFunctionsGateway
import com.example.data.remote.ChangePasswordResult
import com.example.data.remote.FirebaseIdTokenProvider
import com.example.data.remote.GuestCatalogResult
import com.example.data.remote.HttpURLConnectionWorkerTransport
import com.example.data.remote.LockExamAnswerResult
import com.example.data.remote.PasswordResetRequestResult
import com.example.data.remote.SaveExamAnswerResult
import com.example.data.remote.StartTestAttemptResult
import com.example.data.remote.StudentLoginResult
import com.example.data.remote.SubmitTestAttemptResult
import com.example.data.remote.WorkerBackendApiClient
import com.example.data.remote.WorkerHttpResponse
import com.example.data.remote.WorkerHttpTransport
import com.example.data.repository.LearningRepository
import com.example.ui.screens.CourseDetailScreen
import com.example.ui.screens.LessonPlayerScreen
import com.example.ui.screens.StudyMaterialsScreen
import com.example.ui.theme.FireSafetyTheme
import com.example.ui.viewmodel.AppViewModel
import com.example.ui.viewmodel.CloudSyncUiState
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetSocketAddress

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Chapter1Topic1Test {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        AuthenticatedMediaLoader.resetForTests()
        File(context.cacheDir, "study_pdfs").deleteRecursively()
    }

    @After
    fun tearDown() {
        AuthenticatedMediaLoader.resetForTests()
    }

    private fun sampleTopic1Course(): Course = Course(
        id = "course_fire_1",
        title = "Fire & Safety Training",
        category = CourseCategory.FIRE_PREVENTION,
        subtitle = "Core Certificate",
        estimatedHours = "20 hrs",
        modules = listOf(
            CourseModule(
                id = "mod_ch1",
                courseId = "course_fire_1",
                title = "Fire & Safety Basics",
                description = "Chapter 1",
                order = 1
            )
        ),
        lessons = listOf(
            LessonItem(
                id = "lesson_topic_1",
                courseId = "course_fire_1",
                moduleId = "mod_ch1",
                orderNumber = 1,
                subjectName = "Fire & Safety Basics",
                title = "Safety low and act",
                durationLabel = "12 min",
                durationMinutes = 12,
                videoStoragePath = "courses/course_fire_1/videos/topic1_safety_low_and_act.mp4",
                videoReferenceUrl = "https://www.youtube.com/watch?v=IQc-jfA0JyI",
                pdfStoragePath = "courses/course_fire_1/pdfs/safety_law_study_notes.pdf",
                pdfMaterial = PdfMaterial(
                    id = "pdf_lesson_topic_1",
                    title = "Safety low and act — Study Guide",
                    fileName = "safety_law_study_notes.pdf",
                    pageCount = 2,
                    summary = "Course study material attached by institute."
                )
            )
        )
    )

    @Test
    fun `guest catalog parses Chapter 1 Fire and Safety Basics and exact Topic 1 title with MP4 PDF and reference URL`() = runBlocking {
        val catalogPayload = """
            {
              "result": {
                "courses": [
                  {
                    "courseId": "course_fs_01",
                    "title": "Fire & Safety Operations",
                    "subtitle": "Diploma",
                    "category": "FIRE_PREVENTION",
                    "estimatedHours": "12 hrs",
                    "modules": [
                      {
                        "moduleId": "mod_ch1",
                        "courseId": "course_fs_01",
                        "title": "Fire & Safety Basics",
                        "description": "Chapter 1",
                        "order": 1
                      }
                    ],
                    "lessons": [
                      {
                        "lessonId": "lesson_topic_1",
                        "courseId": "course_fs_01",
                        "moduleId": "mod_ch1",
                        "title": "Safety low and act",
                        "description": "Introduction to Indian safety laws.",
                        "subjectName": "Fire & Safety Basics",
                        "order": 1,
                        "durationMinutes": 10,
                        "videoStoragePath": "courses/course_fs_01/videos/topic1.mp4",
                        "videoExternalUrl": null,
                        "videoReferenceUrl": "https://www.youtube.com/watch?v=IQc-jfA0JyI",
                        "pdfStoragePath": "courses/course_fs_01/pdfs/Safety_Law_Study_Notes.pdf"
                      }
                    ]
                  }
                ],
                "mockTests": [],
                "liveClasses": []
              }
            }
        """.trimIndent()

        val client = WorkerBackendApiClient(
            baseUrl = "https://worker.example.com",
            idTokenProvider = FirebaseIdTokenProvider { null },
            transport = WorkerHttpTransport { _, _, _ -> WorkerHttpResponse(200, catalogPayload) },
            warningLogger = { _, _ -> }
        )

        val parsed = client.fetchGuestCatalog().getOrThrow()
        assertEquals(1, parsed.courses.size)
        val course = parsed.courses.single()
        assertEquals("Fire & Safety Basics", course.modules.single().title)
        val topic1 = course.lessons.single()
        assertEquals("Safety low and act", topic1.title)
        assertEquals("courses/course_fs_01/videos/topic1.mp4", topic1.videoStoragePath)
        assertEquals("courses/course_fs_01/pdfs/Safety_Law_Study_Notes.pdf", topic1.pdfStoragePath)
        assertEquals("https://www.youtube.com/watch?v=IQc-jfA0JyI", topic1.videoReferenceUrl)
    }

    @Test
    fun `resolvePlayableVideoSource blocks YouTube URLs from VideoView and resolves R2 MP4 + PDF in both Guest and Auth modes`() = runBlocking {
        val pdfBytes = "%PDF-1.4\nSAFETY-LAW-NOTES".toByteArray()
        val seenRoutes = mutableListOf<String>()

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val baseUrl = "http://127.0.0.1:${server.address.port}"

        fun handlePresign(path: String, exchange: com.sun.net.httpserver.HttpExchange) {
            seenRoutes += path
            val body = exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
            val storagePath = JSONObject(body).getJSONObject("data").getString("storagePath")
            val r2Suffix = if (storagePath.endsWith(".mp4")) "/r2/topic1.mp4" else "/r2/notes.pdf"
            val json = JSONObject().put(
                "result",
                JSONObject()
                    .put("storagePath", storagePath)
                    .put("url", "$baseUrl$r2Suffix?X-Amz-Signature=sig")
                    .put("expiresAtMillis", System.currentTimeMillis() + 600_000L)
            ).toString().toByteArray()
            exchange.sendResponseHeaders(200, json.size.toLong())
            exchange.responseBody.use { it.write(json) }
        }

        server.createContext("/api/guest/media/presignRead") { exchange ->
            handlePresign("/api/guest/media/presignRead", exchange)
        }
        server.createContext("/api/media/presignRead") { exchange ->
            handlePresign("/api/media/presignRead", exchange)
        }
        server.createContext("/r2/topic1.mp4") { exchange ->
            exchange.sendResponseHeaders(200, 4)
            exchange.responseBody.use { it.write(byteArrayOf(0, 0, 0, 1)) }
        }
        server.createContext("/r2/notes.pdf") { exchange ->
            exchange.sendResponseHeaders(200, pdfBytes.size.toLong())
            exchange.responseBody.use { it.write(pdfBytes) }
        }

        server.start()
        try {
            val workerClient = WorkerBackendApiClient(
                baseUrl = baseUrl,
                idTokenProvider = FirebaseIdTokenProvider { "student-token" },
                transport = HttpURLConnectionWorkerTransport(),
                warningLogger = { _, _ -> }
            )
            AuthenticatedMediaLoader.configure(workerClient)

            // 1. Standalone YouTube watch link must be rejected from native VideoView playback
            val ytBlocked = AuthenticatedMediaLoader.resolvePlayableVideoSource(
                storagePath = null,
                externalUrl = "https://www.youtube.com/watch?v=IQc-jfA0JyI"
            )
            assertTrue(ytBlocked.isFailure)
            assertEquals(
                BackendErrorReason.INVALID_ARGUMENT,
                (ytBlocked.exceptionOrNull() as BackendCallException).reason
            )

            // 2. Guest Mode: when MP4 storagePath is attached alongside YouTube URL, MP4 wins via /api/guest/media/presignRead
            AuthenticatedMediaLoader.setGuestMode(true)
            val guestVideo = AuthenticatedMediaLoader.resolvePlayableVideoSource(
                storagePath = "courses/course_fire_1/videos/topic1.mp4",
                externalUrl = "https://www.youtube.com/watch?v=IQc-jfA0JyI"
            ).getOrThrow()
            assertFalse(guestVideo.isExternalUrl)
            assertTrue(guestVideo.uri.toString().startsWith("$baseUrl/r2/topic1.mp4"))

            val guestPdf = AuthenticatedMediaLoader.downloadPdfToCache(
                context = context,
                storagePath = "courses/course_fire_1/pdfs/notes.pdf"
            ).getOrThrow()
            assertEquals(String(pdfBytes), guestPdf.readText())
            assertTrue(AuthenticatedMediaLoader.isPdfCachedOnDevice(context, "courses/course_fire_1/pdfs/notes.pdf"))

            // 3. Authenticated Student Mode: resolves via /api/media/presignRead
            AuthenticatedMediaLoader.setGuestMode(false)
            val authVideo = AuthenticatedMediaLoader.resolvePlayableVideoSource(
                storagePath = "courses/course_fire_1/videos/topic1.mp4",
                externalUrl = null
            ).getOrThrow()
            assertTrue(authVideo.uri.toString().startsWith("$baseUrl/r2/topic1.mp4"))

            val authPdf = AuthenticatedMediaLoader.downloadPdfToCache(
                context = context,
                storagePath = "courses/course_fire_1/pdfs/notes.pdf",
                forceRefresh = true
            ).getOrThrow()
            assertEquals(String(pdfBytes), authPdf.readText())

            assertTrue(seenRoutes.contains("/api/guest/media/presignRead"))
            assertTrue(seenRoutes.contains("/api/media/presignRead"))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `CourseDetailScreen groups Topic 1 verbatim under Chapter 1 Fire & Safety Basics`() {
        val course = sampleTopic1Course()
        var openedPdfForLessonIndex = -1

        composeRule.setContent {
            FireSafetyTheme {
                CourseDetailScreen(
                    courseId = course.id,
                    courses = listOf(course),
                    completedLessonIds = emptySet(),
                    onOpenLesson = { _, _ -> },
                    onOpenStudyMaterials = { _, idx -> openedPdfForLessonIndex = idx },
                    onBack = {}
                )
            }
        }

        composeRule.onNode(androidx.compose.ui.test.hasScrollToIndexAction())
            .performScrollToNode(androidx.compose.ui.test.hasText("Fire & Safety Basics"))
        composeRule.onNodeWithText("Fire & Safety Basics").assertIsDisplayed()
        composeRule.onNode(androidx.compose.ui.test.hasScrollToIndexAction())
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("lesson_row_lesson_topic_1"))
        composeRule.onNodeWithTag("lesson_row_lesson_topic_1")
            .assertIsDisplayed()
            .assertTextContains("1. Safety low and act")
    }

    @Test
    fun `LessonPlayerScreen renders Topic 1 exact wording, playback controls, and Open PDF Notes CTA`() {
        val course = sampleTopic1Course()
        var openedPdfForLessonIndex = -1

        composeRule.setContent {
            FireSafetyTheme {
                LessonPlayerScreen(
                    courseId = course.id,
                    lessonIndex = 0,
                    courses = listOf(course),
                    completedLessonIds = emptySet(),
                    onSelectLesson = {},
                    onToggleCompleted = { _, _, _ -> },
                    onOpenStudyMaterials = { _, idx -> openedPdfForLessonIndex = idx },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("video_controls_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("video_play_pause_button").assertIsDisplayed()
        composeRule.onNodeWithTag("video_seek_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("video_time_readout").assertIsDisplayed()
        composeRule.onNodeWithTag("lesson_topic_title")
            .assertIsDisplayed()
            .assertTextContains("Safety low and act")

        composeRule.onNode(androidx.compose.ui.test.hasScrollToIndexAction())
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("open_pdf_notes_button"))

        composeRule.onNodeWithTag("lesson_study_notes_section").assertIsDisplayed()
        composeRule.onNodeWithText("Study Notes (PDF)").assertIsDisplayed()
        composeRule.onNodeWithTag("open_pdf_notes_button")
            .assertIsDisplayed()
            .assertTextContains("Open PDF Notes")
            .performClick()

        assertEquals(0, openedPdfForLessonIndex)
    }

    @Test
    fun `bundled Topic 1 video and 2-page PDF resolve in Guest Mode even when remote Worker returns 401`() = runBlocking {
        AuthenticatedMediaLoader.setGuestMode(true)
        AuthenticatedMediaLoader.setApplicationContext(context)

        val videoSource = AuthenticatedMediaLoader.resolvePlayableVideoSource(
            storagePath = BundledChapterCatalog.BUNDLED_TOPIC_1_VIDEO_PATH,
            externalUrl = "https://www.youtube.com/watch?v=IQc-jfA0JyI",
            context = context
        ).getOrThrow()
        assertFalse(videoSource.isExternalUrl)
        assertTrue(videoSource.uri.toString().startsWith("android.resource://${context.packageName}/"))
        assertTrue(
            AuthenticatedMediaLoader.canResolveVideoOffline(
                context = context,
                storagePath = BundledChapterCatalog.BUNDLED_TOPIC_1_VIDEO_PATH,
                externalUrl = null
            )
        )

        val pdfFile = AuthenticatedMediaLoader.downloadPdfToCache(
            context = context,
            storagePath = BundledChapterCatalog.BUNDLED_TOPIC_1_PDF_PATH
        ).getOrThrow()
        assertTrue(pdfFile.exists() && pdfFile.length() > 5_000L)
        val rawPdfBytes = pdfFile.readBytes()
        assertEquals("%PDF-", rawPdfBytes.copyOfRange(0, 5).decodeToString())
        val pdfText = rawPdfBytes.toString(Charsets.ISO_8859_1)
        assertTrue(pdfText.contains("/Count 2"))
        assertTrue(pdfText.contains("%%EOF"))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `guest AppViewModel falls back cleanly to BundledChapterCatalog when Worker catalog rejects with 401`() {
        val dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        val db = Room.inMemoryDatabaseBuilder(context, FireSafetyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val failingGateway = object : BackendFunctionsGateway {
                override suspend fun authenticateStudentWithId(studentId: String, password: String): Result<StudentLoginResult> =
                    Result.failure(UnsupportedOperationException())
                override suspend fun authenticateStudentWithPhone(): Result<StudentLoginResult> =
                    Result.failure(UnsupportedOperationException())
                override suspend fun changeStudentPassword(currentPassword: String?, newPassword: String): Result<ChangePasswordResult> =
                    Result.failure(UnsupportedOperationException())
                override suspend fun requestStudentPasswordReset(studentId: String): Result<PasswordResetRequestResult> =
                    Result.failure(UnsupportedOperationException())
                override suspend fun startTestAttempt(testId: String): Result<StartTestAttemptResult> =
                    Result.failure(UnsupportedOperationException())
                override suspend fun saveExamAnswer(attemptId: String, questionIndex: Int, selectedOptionIndex: Int?): Result<SaveExamAnswerResult> =
                    Result.failure(UnsupportedOperationException())
                override suspend fun lockExamAnswer(attemptId: String, questionIndex: Int, selectedOptionIndex: Int?): Result<LockExamAnswerResult> =
                    Result.failure(UnsupportedOperationException())
                override suspend fun submitTestAttempt(attemptId: String): Result<SubmitTestAttemptResult> =
                    Result.failure(UnsupportedOperationException())
                override suspend fun fetchGuestCatalog(): Result<GuestCatalogResult> =
                    Result.failure(BackendCallException(BackendErrorReason.UNAUTHENTICATED, "Authentication is required."))
                override suspend fun submitGuestMockTest(
                    testId: String,
                    attemptId: String,
                    answers: List<AttemptAnswerRecord>
                ): Result<SubmitTestAttemptResult> =
                    Result.failure(BackendCallException(BackendErrorReason.UNAUTHENTICATED, "Authentication is required."))
            }

            val guestAccount = StudentAccount(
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
            val vm = AppViewModel(
                repository = LearningRepository(db.learningDao()),
                currentUserId = GUEST_LOCAL_STUDENT_ID,
                initialStudent = guestAccount,
                backendFunctions = failingGateway,
                isGuestSession = true,
                bundledFallbackCatalog = { BundledChapterCatalog.guestCatalog() }
            )

            assertEquals(1, vm.catalogState.value.courses.size)
            val course = vm.catalogState.value.courses.single()
            assertEquals("Fire & Safety Basics", course.modules.single().title)
            assertEquals("Safety low and act", course.lessons.single().title)
            assertEquals(null, vm.catalogState.value.errorMessage)
            assertFalse(vm.cloudSyncState.value is CloudSyncUiState.Error)
        } finally {
            db.close()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `StudyMaterialsScreen renders bundled Topic 1 2-page PDF in Guest Mode`() {
        AuthenticatedMediaLoader.setGuestMode(true)
        AuthenticatedMediaLoader.setApplicationContext(context)
        val bundledCourse = BundledChapterCatalog.chapter1Course()

        composeRule.setContent {
            FireSafetyTheme {
                StudyMaterialsScreen(
                    courseId = bundledCourse.id,
                    lessonIndex = 0,
                    courses = listOf(bundledCourse),
                    onBack = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                composeRule.onNodeWithTag("pdf_rendered_page_surface").assertExists()
                true
            }.getOrDefault(false) || runCatching {
                composeRule.onNodeWithTag("pdf_fallback_notes_surface").assertExists()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("pdf_document_viewer_card").assertIsDisplayed()
        composeRule.onNodeWithTag("view_study_notes_button").assertIsDisplayed()
    }

    @Test
    fun `LessonPlayerScreen renders bundled Topic 1 video player and inline PDF preview in Guest Mode`() {
        AuthenticatedMediaLoader.setGuestMode(true)
        AuthenticatedMediaLoader.setApplicationContext(context)
        val bundledCourse = BundledChapterCatalog.chapter1Course()

        composeRule.setContent {
            FireSafetyTheme {
                LessonPlayerScreen(
                    courseId = bundledCourse.id,
                    lessonIndex = 0,
                    courses = listOf(bundledCourse),
                    completedLessonIds = emptySet(),
                    onSelectLesson = {},
                    onToggleCompleted = { _, _, _ -> },
                    onOpenStudyMaterials = { _, _ -> },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("lesson_video_slot").assertIsDisplayed()
        composeRule.onNodeWithTag("video_controls_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("video_play_pause_button").assertIsDisplayed()
        composeRule.onNodeWithTag("lesson_topic_title")
            .assertIsDisplayed()
            .assertTextContains("Safety low and act")

        composeRule.onNode(androidx.compose.ui.test.hasScrollToIndexAction())
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("lesson_inline_pdf_viewer"))
        composeRule.onNodeWithTag("lesson_inline_pdf_viewer").assertIsDisplayed()
        composeRule.onNodeWithTag("open_pdf_notes_button").assertIsDisplayed()
    }
}

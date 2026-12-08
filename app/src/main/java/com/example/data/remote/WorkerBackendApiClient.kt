package com.example.data.remote

import android.util.Log
import com.example.BuildConfig
import com.example.data.model.AccountStatus
import com.example.data.model.ApprovalStatus
import com.example.data.model.AttemptAnswerRecord
import com.example.data.model.AttemptStatus
import com.example.data.model.Course
import com.example.data.model.CourseCategory
import com.example.data.model.CourseModule
import com.example.data.model.GradedQuestionFeedback
import com.example.data.model.LessonItem
import com.example.data.model.LiveClassItem
import com.example.data.model.MockQuestion
import com.example.data.model.MockTest
import com.example.data.model.PdfMaterial
import com.example.data.model.TestAttemptWithAnswers
import com.example.data.model.TestMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

data class WorkerHttpResponse(
    val statusCode: Int,
    val body: String
)

fun interface WorkerHttpTransport {
    suspend fun postJson(
        url: String,
        bodyJson: String,
        headers: Map<String, String>
    ): WorkerHttpResponse
}

fun interface FirebaseIdTokenProvider {
    suspend fun getIdToken(forceRefresh: Boolean): String?
}

class DefaultFirebaseIdTokenProvider(
    private val authProvider: () -> FirebaseAuth = { Firebase.auth }
) : FirebaseIdTokenProvider {
    override suspend fun getIdToken(forceRefresh: Boolean): String? {
        return runCatching {
            authProvider().currentUser?.getIdToken(forceRefresh)?.await()?.token
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }
}

class HttpURLConnectionWorkerTransport(
    private val connectTimeoutMillis: Int = 15_000,
    private val readTimeoutMillis: Int = 30_000
) : WorkerHttpTransport {
    override suspend fun postJson(
        url: String,
        bodyJson: String,
        headers: Map<String, String>
    ): WorkerHttpResponse = withContext(Dispatchers.IO) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = connectTimeoutMillis
            readTimeout = readTimeoutMillis
            requestMethod = "POST"
            useCaches = false
            instanceFollowRedirects = false
            doInput = true
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            headers.forEach { (key, value) ->
                setRequestProperty(key, value)
            }
        }
        try {
            conn.outputStream.use { out ->
                out.write(bodyJson.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            val statusCode = conn.responseCode
            val stream = if (statusCode in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            WorkerHttpResponse(statusCode = statusCode, body = body)
        } finally {
            conn.disconnect()
        }
    }
}

class WorkerBackendApiClient(
    private val baseUrl: String = BuildConfig.WORKER_API_BASE_URL,
    private val idTokenProvider: FirebaseIdTokenProvider = DefaultFirebaseIdTokenProvider(),
    private val transport: WorkerHttpTransport = HttpURLConnectionWorkerTransport(),
    private val warningLogger: (String, String) -> Unit = { tag, msg -> Log.w(tag, msg) }
) : BackendFunctionsGateway, MediaPresignGateway {

    override suspend fun authenticateStudentWithId(
        studentId: String,
        password: String
    ): Result<StudentLoginResult> {
        val cleanId = studentId.trim().uppercase()
        val payload = JSONObject()
            .put("studentId", cleanId)
            .put("password", password)

        return invokeEndpoint(
            route = ROUTE_AUTHENTICATE_STUDENT,
            payload = payload,
            requiresAuth = false
        ) { result ->
            val customToken = result.optStringTrimmed("customToken")
            if (customToken.isBlank()) {
                throw BackendCallException(
                    BackendErrorReason.UNKNOWN,
                    "Sign-in token missing from institute server response."
                )
            }
            StudentLoginResult(
                customToken = customToken,
                userId = result.optStringTrimmed("userId"),
                studentId = result.optStringTrimmed("studentId").ifBlank { cleanId },
                displayName = result.optStringTrimmed("displayName").ifBlank { "Safety Student" },
                courseTitle = result.optStringTrimmed("courseTitle").ifBlank { "Fire & Safety Training" },
                batchLabel = result.optStringTrimmed("batchLabel").ifBlank { "Assigned by Institute" },
                approvalStatus = ApprovalStatus.fromRaw(result.optStringTrimmed("approvalStatus")),
                accountStatus = AccountStatus.fromRaw(result.optStringTrimmed("accountStatus")),
                passwordResetRequired = result.optBoolSafe("passwordResetRequired", default = false),
                mobileNumber = result.optStringTrimmed("mobileNumber").takeIf { it.isNotBlank() }
            )
        }
    }

    override suspend fun authenticateStudentWithPhone(): Result<StudentLoginResult> {
        return invokeEndpoint(
            route = ROUTE_AUTHENTICATE_STUDENT_PHONE,
            payload = JSONObject(),
            requiresAuth = true
        ) { result ->
            val customToken = result.optStringTrimmed("customToken")
            if (customToken.isBlank()) {
                throw BackendCallException(
                    BackendErrorReason.UNKNOWN,
                    "Sign-in token missing from institute server response."
                )
            }
            StudentLoginResult(
                customToken = customToken,
                userId = result.optStringTrimmed("userId"),
                studentId = result.optStringTrimmed("studentId"),
                displayName = result.optStringTrimmed("displayName").ifBlank { "Safety Student" },
                courseTitle = result.optStringTrimmed("courseTitle").ifBlank { "Fire & Safety Training" },
                batchLabel = result.optStringTrimmed("batchLabel").ifBlank { "Assigned by Institute" },
                approvalStatus = ApprovalStatus.fromRaw(result.optStringTrimmed("approvalStatus")),
                accountStatus = AccountStatus.fromRaw(result.optStringTrimmed("accountStatus")),
                passwordResetRequired = result.optBoolSafe("passwordResetRequired", default = false),
                mobileNumber = result.optStringTrimmed("mobileNumber").takeIf { it.isNotBlank() },
                isNewRegistration = result.optBoolSafe("isNewRegistration", default = false)
            )
        }
    }

    override suspend fun changeStudentPassword(
        currentPassword: String?,
        newPassword: String
    ): Result<ChangePasswordResult> {
        val payload = JSONObject()
            .put("newPassword", newPassword)
            .apply {
                if (!currentPassword.isNullOrEmpty()) {
                    put("currentPassword", currentPassword)
                }
            }

        return invokeEndpoint(
            route = ROUTE_CHANGE_PASSWORD,
            payload = payload,
            requiresAuth = true
        ) { result ->
            val customToken = result.optStringTrimmed("customToken")
            if (customToken.isBlank()) {
                throw BackendCallException(
                    BackendErrorReason.UNKNOWN,
                    "Session refresh token missing after password change."
                )
            }
            ChangePasswordResult(
                success = result.optBoolSafe("success", default = true),
                customToken = customToken,
                passwordResetRequired = result.optBoolSafe("passwordResetRequired", default = false)
            )
        }
    }

    override suspend fun requestStudentPasswordReset(
        studentId: String
    ): Result<PasswordResetRequestResult> {
        val cleanId = studentId.trim().uppercase()
        val payload = JSONObject().put("studentId", cleanId)

        return invokeEndpoint(
            route = ROUTE_REQUEST_PASSWORD_RESET,
            payload = payload,
            requiresAuth = false
        ) { result ->
            PasswordResetRequestResult(
                accepted = result.optBoolSafe("accepted", default = true),
                message = result.optStringTrimmed("message").ifBlank {
                    "If your Student ID matches an eligible institute account, a password reset request has been submitted to your institute administrator."
                }
            )
        }
    }

    override suspend fun startTestAttempt(testId: String): Result<StartTestAttemptResult> {
        val cleanId = testId.trim()
        require(cleanId.isNotEmpty()) { "Test ID must not be blank." }
        val payload = JSONObject().put("testId", cleanId)

        return invokeEndpoint(
            route = ROUTE_START_TEST_ATTEMPT,
            payload = payload,
            requiresAuth = true
        ) { result ->
            val attemptId = result.optStringTrimmed("attemptId")
            val attemptObj = result.optJSONObject("attempt")
                ?: throw BackendCallException(BackendErrorReason.UNKNOWN, "Missing attempt payload.")
            val resolvedAttemptId = attemptId.ifBlank { attemptObj.optStringTrimmed("attemptId") }
            if (resolvedAttemptId.isBlank()) {
                throw BackendCallException(BackendErrorReason.UNKNOWN, "Missing attempt ID in response.")
            }
            val resumed = result.optBoolSafe("resumed", default = false)

            val questionsArray = result.optJSONArray("questions") ?: JSONArray()
            val questions = (0 until questionsArray.length()).mapNotNull { idx ->
                val qObj = questionsArray.optJSONObject(idx) ?: return@mapNotNull null
                val optsArray = qObj.optJSONArray("options") ?: JSONArray()
                val options = (0 until optsArray.length()).mapNotNull { oIdx ->
                    if (optsArray.isNull(oIdx)) null else optsArray.optString(oIdx, "").takeIf { it.isNotEmpty() || optsArray.opt(oIdx) is String }
                }
                MockQuestion(
                    id = qObj.optStringTrimmed("questionId").ifBlank { "q_$idx" },
                    index = qObj.optIntSafe("index", idx),
                    prompt = qObj.optStringTrimmed("prompt"),
                    options = options,
                    topic = qObj.optStringTrimmed("subjectTag").ifBlank { "Fire & Safety" },
                    marks = qObj.optIntSafe("marks", 1).coerceAtLeast(1)
                )
            }.sortedBy { it.index }

            val answersArray = attemptObj.optJSONArray("answers") ?: JSONArray()
            val answers = (0 until answersArray.length()).mapNotNull { idx ->
                val aObj = answersArray.optJSONObject(idx) ?: return@mapNotNull null
                AttemptAnswerRecord(
                    attemptId = resolvedAttemptId,
                    questionIndex = aObj.optIntSafe("questionIndex", idx),
                    questionId = aObj.optStringTrimmed("questionId"),
                    selectedOptionIndex = aObj.optNullableInt("selectedOptionIndex"),
                    isLocked = aObj.optBoolSafe("locked", default = false),
                    lockedAtMillis = aObj.optNullableLong("lockedAtMillis")
                )
            }.sortedBy { it.questionIndex }

            val mode = if (attemptObj.optStringTrimmed("testMode").equals("PRACTICE", ignoreCase = true)) {
                TestMode.PRACTICE
            } else {
                TestMode.EXAM
            }
            val status = if (attemptObj.optStringTrimmed("status").equals("COMPLETED", ignoreCase = true)) {
                AttemptStatus.COMPLETED
            } else {
                AttemptStatus.IN_PROGRESS
            }

            val totalQuestions = attemptObj.optIntSafe("totalQuestions", questions.size).coerceAtLeast(1)
            val attempt = TestAttemptWithAnswers(
                attemptId = resolvedAttemptId,
                studentId = attemptObj.optStringTrimmed("userId"),
                testId = attemptObj.optStringTrimmed("testId").ifBlank { cleanId },
                testName = attemptObj.optStringTrimmed("testName"),
                testMode = mode,
                startedAtMillis = attemptObj.optLongSafe("startedAtMillis", System.currentTimeMillis()),
                deadlineAtMillis = attemptObj.optLongSafe("deadlineAtMillis", 0L),
                submittedAtMillis = attemptObj.optNullableLong("submittedAtMillis"),
                totalQuestions = totalQuestions,
                passingScore = attemptObj.optIntSafe("passingScore", 3).coerceIn(0, totalQuestions),
                correctCount = 0,
                incorrectCount = 0,
                unansweredCount = totalQuestions,
                scorePercent = 0,
                passed = false,
                status = status,
                currentQuestionIndex = attemptObj.optIntSafe("currentQuestionIndex", 0)
                    .coerceIn(0, (totalQuestions - 1).coerceAtLeast(0)),
                answers = answers,
                isServerConfirmed = true,
                questions = questions,
                gradedFeedback = emptyList()
            )

            StartTestAttemptResult(
                attemptId = resolvedAttemptId,
                resumed = resumed,
                attempt = attempt,
                questions = questions
            )
        }
    }

    override suspend fun saveExamAnswer(
        attemptId: String,
        questionIndex: Int,
        selectedOptionIndex: Int?
    ): Result<SaveExamAnswerResult> {
        val payload = JSONObject()
            .put("attemptId", attemptId)
            .put("questionIndex", questionIndex)
            .put("selectedOptionIndex", selectedOptionIndex ?: JSONObject.NULL)

        return invokeEndpoint(
            route = ROUTE_SAVE_EXAM_ANSWER,
            payload = payload,
            requiresAuth = true
        ) { result ->
            SaveExamAnswerResult(
                attemptId = result.optStringTrimmed("attemptId").ifBlank { attemptId },
                questionIndex = result.optIntSafe("questionIndex", questionIndex),
                selectedOptionIndex = result.optNullableInt("selectedOptionIndex")
            )
        }
    }

    override suspend fun lockExamAnswer(
        attemptId: String,
        questionIndex: Int,
        selectedOptionIndex: Int?
    ): Result<LockExamAnswerResult> {
        val payload = JSONObject()
            .put("attemptId", attemptId)
            .put("questionIndex", questionIndex)
            .apply {
                if (selectedOptionIndex != null) {
                    put("selectedOptionIndex", selectedOptionIndex)
                }
            }

        return invokeEndpoint(
            route = ROUTE_LOCK_EXAM_ANSWER,
            payload = payload,
            requiresAuth = true
        ) { result ->
            val resolvedOption = result.optNullableInt("selectedOptionIndex")
                ?: selectedOptionIndex
                ?: throw BackendCallException(
                    BackendErrorReason.UNKNOWN,
                    "Locked answer option missing from server response."
                )
            LockExamAnswerResult(
                attemptId = result.optStringTrimmed("attemptId").ifBlank { attemptId },
                questionIndex = result.optIntSafe("questionIndex", questionIndex),
                selectedOptionIndex = resolvedOption,
                locked = result.optBoolSafe("locked", default = true),
                lockedAtMillis = result.optLongSafe("lockedAtMillis", System.currentTimeMillis())
            )
        }
    }

    override suspend fun submitTestAttempt(attemptId: String): Result<SubmitTestAttemptResult> {
        val payload = JSONObject().put("attemptId", attemptId)

        return invokeEndpoint(
            route = ROUTE_SUBMIT_TEST_ATTEMPT,
            payload = payload,
            requiresAuth = true
        ) { result ->
            parseSubmitTestAttemptResult(fallbackAttemptId = attemptId, result = result)
        }
    }

    override suspend fun fetchGuestCatalog(): Result<GuestCatalogResult> {
        return invokeEndpoint(
            route = ROUTE_GUEST_CATALOG,
            payload = JSONObject(),
            requiresAuth = false
        ) { result ->
            val coursesArray = result.optJSONArray("courses") ?: JSONArray()
            val courses = (0 until coursesArray.length()).mapNotNull { cIdx ->
                val cObj = coursesArray.optJSONObject(cIdx) ?: return@mapNotNull null
                val courseId = cObj.optStringTrimmed("courseId").ifBlank { "course_$cIdx" }
                val modulesArray = cObj.optJSONArray("modules") ?: JSONArray()
                val modules = (0 until modulesArray.length()).mapNotNull { mIdx ->
                    val mObj = modulesArray.optJSONObject(mIdx) ?: return@mapNotNull null
                    CourseModule(
                        id = mObj.optStringTrimmed("moduleId").ifBlank { "mod_$mIdx" },
                        courseId = mObj.optStringTrimmed("courseId").ifBlank { courseId },
                        title = mObj.optStringTrimmed("title"),
                        description = mObj.optStringTrimmed("description"),
                        order = mObj.optIntSafe("order", mIdx)
                    )
                }.sortedBy { it.order }

                val lessonsArray = cObj.optJSONArray("lessons") ?: JSONArray()
                val lessons = (0 until lessonsArray.length()).mapNotNull { lIdx ->
                    val lObj = lessonsArray.optJSONObject(lIdx) ?: return@mapNotNull null
                    val lessonId = lObj.optStringTrimmed("lessonId").ifBlank { "lesson_$lIdx" }
                    val pdfPath = lObj.optStringTrimmed("pdfStoragePath").takeIf { it.isNotBlank() }
                    val title = lObj.optStringTrimmed("title")
                    val order = lObj.optIntSafe("order", lIdx + 1)
                    val durationMinutes = lObj.optIntSafe("durationMinutes", 1).coerceAtLeast(1)
                    LessonItem(
                        id = lessonId,
                        courseId = lObj.optStringTrimmed("courseId").ifBlank { courseId },
                        moduleId = lObj.optStringTrimmed("moduleId"),
                        orderNumber = if (order > 0) order else lIdx + 1,
                        subjectName = lObj.optStringTrimmed("subjectName").ifBlank { "Safety Module" },
                        title = title,
                        durationLabel = "$durationMinutes min",
                        durationMinutes = durationMinutes,
                        description = lObj.optStringTrimmed("description"),
                        videoStoragePath = lObj.optStringTrimmed("videoStoragePath").takeIf { it.isNotBlank() },
                        videoExternalUrl = lObj.optStringTrimmed("videoExternalUrl").takeIf { it.isNotBlank() },
                        videoReferenceUrl = lObj.optStringTrimmed("videoReferenceUrl").takeIf { it.isNotBlank() },
                        pdfStoragePath = pdfPath,
                        pdfMaterial = pdfPath?.let { path ->
                            PdfMaterial(
                                id = "pdf_$lessonId",
                                title = "$title — Study Guide",
                                fileName = path.substringAfterLast('/'),
                                pageCount = 0,
                                summary = "Course study material attached by institute."
                            )
                        }
                    )
                }.sortedBy { it.orderNumber }

                Course(
                    id = courseId,
                    title = cObj.optStringTrimmed("title"),
                    category = CourseCategory.fromRaw(cObj.optStringTrimmed("category")),
                    subtitle = cObj.optStringTrimmed("subtitle"),
                    overview = cObj.optStringTrimmed("subtitle"),
                    estimatedHours = cObj.optStringTrimmed("estimatedHours").ifBlank { "Self-paced" },
                    thumbnailStoragePath = cObj.optStringTrimmed("thumbnailStoragePath").takeIf { it.isNotBlank() },
                    thumbnailUrl = cObj.optStringTrimmed("thumbnailUrl").takeIf { it.isNotBlank() },
                    modules = modules,
                    lessons = lessons
                )
            }

            val testsArray = result.optJSONArray("mockTests") ?: JSONArray()
            val mockTests = (0 until testsArray.length()).mapNotNull { tIdx ->
                val tObj = testsArray.optJSONObject(tIdx) ?: return@mapNotNull null
                val testId = tObj.optStringTrimmed("testId").ifBlank { "test_$tIdx" }
                val questionsArray = tObj.optJSONArray("questions") ?: JSONArray()
                val questions = (0 until questionsArray.length()).mapNotNull { qIdx ->
                    val qObj = questionsArray.optJSONObject(qIdx) ?: return@mapNotNull null
                    val optsArray = qObj.optJSONArray("options") ?: JSONArray()
                    val options = (0 until optsArray.length()).mapNotNull { oIdx ->
                        if (optsArray.isNull(oIdx)) null else optsArray.optString(oIdx, "").takeIf {
                            it.isNotEmpty() || optsArray.opt(oIdx) is String
                        }
                    }
                    MockQuestion(
                        id = qObj.optStringTrimmed("questionId").ifBlank { "q_$qIdx" },
                        index = qObj.optIntSafe("index", qIdx),
                        prompt = qObj.optStringTrimmed("prompt"),
                        options = options,
                        topic = qObj.optStringTrimmed("subjectTag").ifBlank { "Fire & Safety" },
                        marks = qObj.optIntSafe("marks", 1).coerceAtLeast(1)
                    )
                }.sortedBy { it.index }

                MockTest(
                    id = testId,
                    title = tObj.optStringTrimmed("title"),
                    description = tObj.optStringTrimmed("description"),
                    courseId = tObj.optStringTrimmed("courseId").takeIf { it.isNotBlank() },
                    mode = if (tObj.optStringTrimmed("mode").equals("PRACTICE", ignoreCase = true)) {
                        TestMode.PRACTICE
                    } else {
                        TestMode.EXAM
                    },
                    passingScore = tObj.optIntSafe("passingScore", 0).coerceAtLeast(0),
                    estimatedMinutes = tObj.optIntSafe("durationMinutes", 15).coerceAtLeast(1),
                    negativeMarking = tObj.optNullableDouble("negativeMarking")?.coerceAtLeast(0.0) ?: 0.0,
                    questionCount = if (questions.isNotEmpty()) questions.size else tObj.optIntSafe("questionCount", 0),
                    showExplanationsAfterSubmit = tObj.optBoolSafe("showExplanationsAfterSubmit", default = true),
                    questions = questions
                )
            }

            val classesArray = result.optJSONArray("liveClasses") ?: JSONArray()
            val liveClasses = (0 until classesArray.length()).mapNotNull { clsIdx ->
                val clsObj = classesArray.optJSONObject(clsIdx) ?: return@mapNotNull null
                LiveClassItem(
                    id = clsObj.optStringTrimmed("classId").ifBlank { "class_$clsIdx" },
                    courseId = clsObj.optStringTrimmed("courseId"),
                    title = clsObj.optStringTrimmed("title"),
                    instructorName = clsObj.optStringTrimmed("instructorName"),
                    scheduledAtMillis = clsObj.optLongSafe("scheduledAtMillis", 0L),
                    durationMinutes = clsObj.optIntSafe("durationMinutes", 1).coerceAtLeast(1),
                    meetingUrl = clsObj.optStringTrimmed("meetingUrl")
                )
            }.sortedBy { it.scheduledAtMillis }

            GuestCatalogResult(
                courses = courses,
                mockTests = mockTests,
                liveClasses = liveClasses
            )
        }
    }

    override suspend fun submitGuestMockTest(
        testId: String,
        attemptId: String,
        answers: List<AttemptAnswerRecord>
    ): Result<SubmitTestAttemptResult> {
        val cleanTestId = testId.trim()
        require(cleanTestId.isNotEmpty()) { "Test ID must not be blank." }
        val answersJson = JSONArray()
        answers.forEach { ans ->
            answersJson.put(
                JSONObject()
                    .put("questionIndex", ans.questionIndex)
                    .put("selectedOptionIndex", ans.selectedOptionIndex ?: JSONObject.NULL)
            )
        }
        val payload = JSONObject()
            .put("testId", cleanTestId)
            .put("attemptId", attemptId)
            .put("answers", answersJson)

        return invokeEndpoint(
            route = ROUTE_GUEST_SUBMIT_MOCK_TEST,
            payload = payload,
            requiresAuth = false
        ) { result ->
            parseSubmitTestAttemptResult(fallbackAttemptId = attemptId, result = result)
        }
    }

    override suspend fun presignMediaRead(storagePath: String): Result<PresignedMediaReadResult> =
        presignMediaReadInternal(route = ROUTE_MEDIA_PRESIGN_READ, requiresAuth = true, storagePath = storagePath)

    override suspend fun presignGuestMediaRead(storagePath: String): Result<PresignedMediaReadResult> =
        presignMediaReadInternal(route = ROUTE_GUEST_MEDIA_PRESIGN_READ, requiresAuth = false, storagePath = storagePath)

    private suspend fun presignMediaReadInternal(
        route: String,
        requiresAuth: Boolean,
        storagePath: String
    ): Result<PresignedMediaReadResult> {
        val cleanPath = storagePath.trim()
        if (cleanPath.isBlank()) {
            return Result.failure(
                BackendCallException(
                    BackendErrorReason.INVALID_ARGUMENT,
                    "Media storage path must not be blank."
                )
            )
        }
        val payload = JSONObject().put("storagePath", cleanPath)

        return invokeEndpoint(
            route = route,
            payload = payload,
            requiresAuth = requiresAuth
        ) { result ->
            val signedUrl = result.optStringTrimmed("url")
            if (!isAllowedMediaDownloadUrl(signedUrl)) {
                throw BackendCallException(
                    BackendErrorReason.UNKNOWN,
                    "Institute media URL returned by server is invalid."
                )
            }
            PresignedMediaReadResult(
                storagePath = result.optStringTrimmed("storagePath").ifBlank { cleanPath },
                url = signedUrl,
                expiresAtMillis = result.optLongSafe("expiresAtMillis", System.currentTimeMillis() + 600_000L)
            )
        }
    }

    private fun parseSubmitTestAttemptResult(
        fallbackAttemptId: String,
        result: JSONObject
    ): SubmitTestAttemptResult {
        val totalQuestions = result.optNullableInt("totalQuestions")?.coerceAtLeast(1)
            ?: throw BackendCallException(
                BackendErrorReason.UNKNOWN,
                "Test result summary missing from server response."
            )
        val feedbackArray = result.optJSONArray("gradedFeedback") ?: JSONArray()
        val feedbackList = (0 until feedbackArray.length()).mapNotNull { idx ->
            val fObj = feedbackArray.optJSONObject(idx) ?: return@mapNotNull null
            val explanation = if (fObj.isNull("explanation")) {
                null
            } else {
                fObj.optString("explanation", "").takeIf { it.isNotEmpty() || fObj.opt("explanation") is String }
            }
            GradedQuestionFeedback(
                questionIndex = fObj.optIntSafe("questionIndex", idx),
                questionId = fObj.optStringTrimmed("questionId"),
                selectedOptionIndex = fObj.optNullableInt("selectedOptionIndex"),
                correctOptionIndex = fObj.optIntSafe("correctOptionIndex", -1),
                isCorrect = fObj.optBoolSafe("isCorrect", default = false),
                explanation = explanation
            )
        }.sortedBy { it.questionIndex }

        return SubmitTestAttemptResult(
            attemptId = result.optStringTrimmed("attemptId").ifBlank { fallbackAttemptId },
            status = AttemptStatus.COMPLETED,
            submittedAtMillis = result.optLongSafe("submittedAtMillis", System.currentTimeMillis()),
            totalQuestions = totalQuestions,
            passingScore = result.optIntSafe("passingScore", 0).coerceIn(0, totalQuestions),
            correctCount = result.optIntSafe("correctCount", 0).coerceIn(0, totalQuestions),
            incorrectCount = result.optIntSafe("incorrectCount", 0).coerceIn(0, totalQuestions),
            unansweredCount = result.optIntSafe("unansweredCount", 0).coerceIn(0, totalQuestions),
            scorePercent = result.optIntSafe("scorePercent", 0).coerceIn(0, 100),
            passed = result.optBoolSafe("passed", default = false),
            earnedMarks = result.optNullableDouble("earnedMarks"),
            maxMarks = result.optNullableDouble("maxMarks"),
            negativeMarksDeducted = result.optNullableDouble("negativeMarksDeducted"),
            gradedFeedback = feedbackList
        )
    }

    private suspend fun <T> invokeEndpoint(
        route: String,
        payload: JSONObject,
        requiresAuth: Boolean,
        parser: (JSONObject) -> T
    ): Result<T> {
        val normalizedBase = resolveValidatedBaseUrl(baseUrl)
            ?: return Result.failure(
                BackendCallException(
                    BackendErrorReason.FAILED_PRECONDITION,
                    "Institute backend URL is not configured (WORKER_API_BASE_URL)."
                )
            )

        val endpointUrl = "$normalizedBase/api/${route.trimStart('/')}"
        val requestBody = JSONObject().put("data", payload).toString()

        return try {
            val initialToken: String? = if (requiresAuth) {
                idTokenProvider.getIdToken(false)
                    ?: idTokenProvider.getIdToken(true)
                    ?: return Result.failure(
                        BackendCallException(
                            BackendErrorReason.UNAUTHENTICATED,
                            FirebaseBackendFunctionsClient.friendlyUnauthenticatedMessage(route, "")
                        )
                    )
            } else {
                null
            }

            var response = executePost(endpointUrl, requestBody, initialToken)

            if (requiresAuth && isUnauthenticatedHttpResponse(response)) {
                val refreshedToken = idTokenProvider.getIdToken(true)
                if (refreshedToken.isNullOrBlank()) {
                    return Result.failure(
                        BackendCallException(
                            BackendErrorReason.UNAUTHENTICATED,
                            FirebaseBackendFunctionsClient.friendlyUnauthenticatedMessage(route, "")
                        )
                    )
                }
                response = executePost(endpointUrl, requestBody, refreshedToken)
            }

            if (response.statusCode !in 200..299) {
                val mapped = mapHttpError(route, response.statusCode, response.body)
                warningLogger(TAG, "Worker $route failed (${response.statusCode}): ${mapped.reason.name}")
                return Result.failure(mapped)
            }

            val rootJson = parseJsonObjectOrThrow(response.body)
            val resultJson = rootJson.optJSONObject("result")
                ?: throw BackendCallException(
                    BackendErrorReason.UNKNOWN,
                    "Received an incomplete response from the institute server."
                )

            Result.success(parser(resultJson))
        } catch (e: CancellationException) {
            throw e
        } catch (e: BackendCallException) {
            warningLogger(TAG, "Worker $route failed: ${e.reason.name}")
            Result.failure(e)
        } catch (e: IOException) {
            val mapped = BackendCallException(
                BackendErrorReason.UNAVAILABLE,
                "No internet connection. Please reconnect and retry.",
                sanitizeErrorMessageForLog(e.message),
                e
            )
            warningLogger(TAG, "Worker $route network failure: ${mapped.reason.name}")
            Result.failure(mapped)
        } catch (e: JSONException) {
            val mapped = BackendCallException(
                BackendErrorReason.UNKNOWN,
                "Received an invalid response from the institute server.",
                sanitizeErrorMessageForLog(e.message),
                e
            )
            warningLogger(TAG, "Worker $route malformed JSON")
            Result.failure(mapped)
        } catch (e: Exception) {
            val mapped = BackendCallException(
                BackendErrorReason.UNKNOWN,
                "Unexpected error calling $route. Please retry.",
                sanitizeErrorMessageForLog(e.message),
                e
            )
            warningLogger(TAG, "Worker $route unexpected error: ${e::class.java.simpleName}")
            Result.failure(mapped)
        }
    }

    private suspend fun executePost(
        url: String,
        bodyJson: String,
        idToken: String?
    ): WorkerHttpResponse {
        val headers = if (!idToken.isNullOrBlank()) {
            mapOf("Authorization" to "Bearer $idToken")
        } else {
            emptyMap()
        }
        return transport.postJson(url = url, bodyJson = bodyJson, headers = headers)
    }

    private fun parseJsonObjectOrThrow(rawBody: String): JSONObject {
        val trimmed = rawBody.trim()
        if (trimmed.isEmpty()) {
            throw JSONException("Empty JSON response body")
        }
        return JSONObject(trimmed)
    }

    private fun isUnauthenticatedHttpResponse(response: WorkerHttpResponse): Boolean {
        if (response.statusCode == 401) return true
        if (response.statusCode in 200..299) return false
        val status = runCatching {
            JSONObject(response.body).optJSONObject("error")?.optStringTrimmed("status")
        }.getOrNull()
        return status.equals("unauthenticated", ignoreCase = true)
    }

    companion object {
        private const val TAG = "WorkerBackendApiClient"

        const val ROUTE_AUTHENTICATE_STUDENT = "authenticateStudentWithId"
        const val ROUTE_AUTHENTICATE_STUDENT_PHONE = "authenticateStudentWithPhone"
        const val ROUTE_CHANGE_PASSWORD = "changeStudentPassword"
        const val ROUTE_REQUEST_PASSWORD_RESET = "requestStudentPasswordReset"
        const val ROUTE_START_TEST_ATTEMPT = "startTestAttempt"
        const val ROUTE_SAVE_EXAM_ANSWER = "saveExamAnswer"
        const val ROUTE_LOCK_EXAM_ANSWER = "lockExamAnswer"
        const val ROUTE_SUBMIT_TEST_ATTEMPT = "submitTestAttempt"
        const val ROUTE_MEDIA_PRESIGN_READ = "media/presignRead"
        const val ROUTE_GUEST_CATALOG = "guest/catalog"
        const val ROUTE_GUEST_MEDIA_PRESIGN_READ = "guest/media/presignRead"
        const val ROUTE_GUEST_SUBMIT_MOCK_TEST = "guest/submitMockTest"

        internal fun resolveValidatedBaseUrl(rawUrl: String): String? {
            val trimmed = rawUrl.trim().trimEnd('/')
            if (trimmed.isEmpty()) return null
            val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
            val scheme = uri.scheme?.lowercase() ?: return null
            val host = uri.host?.lowercase() ?: return null
            val isLoopback = host == "127.0.0.1" || host == "localhost"
            if (scheme == "https" || (scheme == "http" && isLoopback)) {
                return trimmed
            }
            return null
        }

        internal fun isAllowedMediaDownloadUrl(url: String): Boolean {
            val trimmed = url.trim()
            if (trimmed.isEmpty()) return false
            val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
            val scheme = uri.scheme?.lowercase() ?: return false
            val host = uri.host?.lowercase() ?: return false
            val isLoopback = host == "127.0.0.1" || host == "localhost"
            return scheme == "https" || (scheme == "http" && isLoopback)
        }

        internal fun mapHttpError(
            route: String,
            statusCode: Int,
            rawBody: String
        ): BackendCallException {
            val errorObj = runCatching {
                val trimmed = rawBody.trim()
                if (trimmed.startsWith("{")) JSONObject(trimmed).optJSONObject("error") else null
            }.getOrNull()

            val workerCode = errorObj?.optStringTrimmed("status").orEmpty().lowercase()
            val rawMessage = errorObj?.optStringTrimmed("message")
                ?.takeIf { it.isNotEmpty() }
                ?: "HTTP $statusCode"
            val safeMsg = sanitizeErrorMessageForLog(rawMessage)

            val resolvedCode = workerCode.ifBlank {
                when (statusCode) {
                    400 -> "invalid-argument"
                    401 -> "unauthenticated"
                    403 -> "permission-denied"
                    404 -> "not-found"
                    408 -> "deadline-exceeded"
                    412 -> "failed-precondition"
                    429 -> "resource-exhausted"
                    503 -> "unavailable"
                    else -> "internal"
                }
            }

            return when (resolvedCode) {
                "unauthenticated" -> BackendCallException(
                    BackendErrorReason.UNAUTHENTICATED,
                    FirebaseBackendFunctionsClient.friendlyUnauthenticatedMessage(route, safeMsg),
                    safeMsg
                )
                "permission-denied" -> BackendCallException(
                    BackendErrorReason.PERMISSION_DENIED,
                    FirebaseBackendFunctionsClient.friendlyPermissionMessage(safeMsg),
                    safeMsg
                )
                "deadline-exceeded" -> BackendCallException(
                    BackendErrorReason.DEADLINE_EXCEEDED,
                    "This exam attempt has expired and can no longer be modified or submitted.",
                    safeMsg
                )
                "failed-precondition" -> BackendCallException(
                    BackendErrorReason.FAILED_PRECONDITION,
                    friendlyWorkerPreconditionMessage(route, safeMsg),
                    safeMsg
                )
                "not-found" -> BackendCallException(
                    BackendErrorReason.NOT_FOUND,
                    FirebaseBackendFunctionsClient.friendlyNotFoundMessage(route, safeMsg),
                    safeMsg
                )
                "invalid-argument" -> BackendCallException(
                    BackendErrorReason.INVALID_ARGUMENT,
                    friendlyWorkerInvalidArgumentMessage(route, safeMsg),
                    safeMsg
                )
                "resource-exhausted" -> BackendCallException(
                    BackendErrorReason.RESOURCE_EXHAUSTED,
                    "Too many attempts. Please wait 15 minutes or contact your institute administrator.",
                    safeMsg
                )
                "unavailable" -> BackendCallException(
                    BackendErrorReason.UNAVAILABLE,
                    "Connection unavailable. Check your internet connection and retry.",
                    safeMsg
                )
                else -> BackendCallException(
                    BackendErrorReason.UNKNOWN,
                    "Unable to reach institute server right now. Please try again.",
                    safeMsg
                )
            }
        }

        private fun friendlyWorkerPreconditionMessage(route: String, raw: String): String {
            val lower = raw.lowercase()
            return if ("r2 private media storage" in lower) {
                "Institute media storage is not configured yet. Please contact your administrator."
            } else {
                FirebaseBackendFunctionsClient.friendlyPreconditionMessage(route, raw)
            }
        }

        private fun friendlyWorkerInvalidArgumentMessage(route: String, raw: String): String {
            val lower = raw.lowercase()
            return if (route == ROUTE_MEDIA_PRESIGN_READ ||
                route == ROUTE_GUEST_MEDIA_PRESIGN_READ ||
                "storage path" in lower
            ) {
                "Invalid media path requested."
            } else {
                FirebaseBackendFunctionsClient.friendlyInvalidArgumentMessage(route, raw)
            }
        }
    }
}

private fun JSONObject.optStringTrimmed(key: String): String =
    if (!has(key) || isNull(key)) "" else optString(key, "").trim()

private fun JSONObject.optNullableInt(key: String): Int? =
    if (!has(key) || isNull(key)) null else (opt(key) as? Number)?.toInt()

private fun JSONObject.optIntSafe(key: String, default: Int): Int =
    optNullableInt(key) ?: default

private fun JSONObject.optNullableLong(key: String): Long? =
    if (!has(key) || isNull(key)) null else (opt(key) as? Number)?.toLong()

private fun JSONObject.optLongSafe(key: String, default: Long): Long =
    optNullableLong(key) ?: default

private fun JSONObject.optNullableDouble(key: String): Double? =
    if (!has(key) || isNull(key)) null else (opt(key) as? Number)?.toDouble()

private fun JSONObject.optBoolSafe(key: String, default: Boolean): Boolean =
    if (!has(key) || isNull(key)) default else (opt(key) as? Boolean) ?: default

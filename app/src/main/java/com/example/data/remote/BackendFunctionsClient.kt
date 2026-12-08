package com.example.data.remote

import android.util.Log
import com.example.data.model.AccountStatus
import com.example.data.model.ApprovalStatus
import com.example.data.model.AttemptAnswerRecord
import com.example.data.model.AttemptStatus
import com.example.data.model.Course
import com.example.data.model.GradedQuestionFeedback
import com.example.data.model.LiveClassItem
import com.example.data.model.MockQuestion
import com.example.data.model.MockTest
import com.example.data.model.TestAttemptWithAnswers
import com.example.data.model.TestMode
import com.google.firebase.Firebase
import com.google.firebase.app
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.io.IOException

enum class BackendErrorReason {
    UNAUTHENTICATED,
    PERMISSION_DENIED,
    DEADLINE_EXCEEDED,
    FAILED_PRECONDITION,
    NOT_FOUND,
    RESOURCE_EXHAUSTED,
    UNAVAILABLE,
    INVALID_ARGUMENT,
    UNKNOWN
}

class BackendCallException(
    val reason: BackendErrorReason,
    val userMessage: String,
    val rawMessage: String? = null,
    cause: Throwable? = null
) : Exception(userMessage, cause)

data class StudentLoginResult(
    val customToken: String,
    val userId: String,
    val studentId: String,
    val displayName: String,
    val courseTitle: String,
    val batchLabel: String,
    val approvalStatus: ApprovalStatus,
    val accountStatus: AccountStatus,
    val passwordResetRequired: Boolean,
    val mobileNumber: String? = null,
    val isNewRegistration: Boolean = false
)

data class ChangePasswordResult(
    val success: Boolean,
    val customToken: String,
    val passwordResetRequired: Boolean
)

data class PasswordResetRequestResult(
    val accepted: Boolean,
    val message: String
)

data class StartTestAttemptResult(
    val attemptId: String,
    val resumed: Boolean,
    val attempt: TestAttemptWithAnswers,
    val questions: List<MockQuestion>
)

data class SaveExamAnswerResult(
    val attemptId: String,
    val questionIndex: Int,
    val selectedOptionIndex: Int?
)

data class LockExamAnswerResult(
    val attemptId: String,
    val questionIndex: Int,
    val selectedOptionIndex: Int,
    val locked: Boolean,
    val lockedAtMillis: Long
)

data class SubmitTestAttemptResult(
    val attemptId: String,
    val status: AttemptStatus,
    val submittedAtMillis: Long,
    val totalQuestions: Int,
    val passingScore: Int,
    val correctCount: Int,
    val incorrectCount: Int,
    val unansweredCount: Int,
    val scorePercent: Int,
    val passed: Boolean,
    val earnedMarks: Double? = null,
    val maxMarks: Double? = null,
    val negativeMarksDeducted: Double? = null,
    val gradedFeedback: List<GradedQuestionFeedback>
)

data class PresignedMediaReadResult(
    val storagePath: String,
    val url: String,
    val expiresAtMillis: Long
)

data class GuestCatalogResult(
    val courses: List<Course>,
    val mockTests: List<MockTest>,
    val liveClasses: List<LiveClassItem>
)

interface MediaPresignGateway {
    suspend fun presignMediaRead(storagePath: String): Result<PresignedMediaReadResult>

    suspend fun presignGuestMediaRead(storagePath: String): Result<PresignedMediaReadResult> =
        presignMediaRead(storagePath)
}

interface BackendFunctionsGateway {
    suspend fun authenticateStudentWithId(
        studentId: String,
        password: String
    ): Result<StudentLoginResult>

    suspend fun authenticateStudentWithPhone(): Result<StudentLoginResult>

    suspend fun changeStudentPassword(
        currentPassword: String?,
        newPassword: String
    ): Result<ChangePasswordResult>

    suspend fun requestStudentPasswordReset(
        studentId: String
    ): Result<PasswordResetRequestResult>

    suspend fun startTestAttempt(testId: String): Result<StartTestAttemptResult>

    suspend fun saveExamAnswer(
        attemptId: String,
        questionIndex: Int,
        selectedOptionIndex: Int?
    ): Result<SaveExamAnswerResult>

    suspend fun lockExamAnswer(
        attemptId: String,
        questionIndex: Int,
        selectedOptionIndex: Int? = null
    ): Result<LockExamAnswerResult>

    suspend fun submitTestAttempt(attemptId: String): Result<SubmitTestAttemptResult>

    suspend fun fetchGuestCatalog(): Result<GuestCatalogResult> = Result.failure(
        BackendCallException(
            BackendErrorReason.FAILED_PRECONDITION,
            "Guest catalog endpoint is not configured."
        )
    )

    suspend fun submitGuestMockTest(
        testId: String,
        attemptId: String,
        answers: List<AttemptAnswerRecord>
    ): Result<SubmitTestAttemptResult> = Result.failure(
        BackendCallException(
            BackendErrorReason.FAILED_PRECONDITION,
            "Guest mock test grading endpoint is not configured."
        )
    )
}

class FirebaseBackendFunctionsClient(
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance(
        Firebase.app,
        FUNCTIONS_REGION
    )
) : BackendFunctionsGateway {

    override suspend fun authenticateStudentWithId(
        studentId: String,
        password: String
    ): Result<StudentLoginResult> {
        val cleanId = studentId.trim().uppercase()
        val payload = mapOf(
            "studentId" to cleanId,
            "password" to password
        )
        return callFunction("authenticateStudentWithId", payload) { data ->
            val map = asStringMap(data)
                ?: throw BackendCallException(BackendErrorReason.UNKNOWN, "Invalid login response.")
            val customToken = map.string("customToken")
            if (customToken.isBlank()) {
                throw BackendCallException(
                    BackendErrorReason.UNKNOWN,
                    "Sign-in token missing from institute server response."
                )
            }
            StudentLoginResult(
                customToken = customToken,
                userId = map.string("userId"),
                studentId = map.string("studentId").ifBlank { cleanId },
                displayName = map.string("displayName").ifBlank { "Safety Student" },
                courseTitle = map.string("courseTitle").ifBlank { "Fire & Safety Training" },
                batchLabel = map.string("batchLabel").ifBlank { "Assigned by Institute" },
                approvalStatus = ApprovalStatus.fromRaw(map.string("approvalStatus")),
                accountStatus = AccountStatus.fromRaw(map.string("accountStatus")),
                passwordResetRequired = map.bool("passwordResetRequired", default = false),
                mobileNumber = map.string("mobileNumber").takeIf { it.isNotBlank() }
            )
        }
    }

    override suspend fun authenticateStudentWithPhone(): Result<StudentLoginResult> {
        return callFunction("authenticateStudentWithPhone", emptyMap<String, Any>()) { data ->
            val map = asStringMap(data)
                ?: throw BackendCallException(BackendErrorReason.UNKNOWN, "Invalid login response.")
            val customToken = map.string("customToken")
            if (customToken.isBlank()) {
                throw BackendCallException(
                    BackendErrorReason.UNKNOWN,
                    "Sign-in token missing from institute server response."
                )
            }
            StudentLoginResult(
                customToken = customToken,
                userId = map.string("userId"),
                studentId = map.string("studentId"),
                displayName = map.string("displayName").ifBlank { "Safety Student" },
                courseTitle = map.string("courseTitle").ifBlank { "Fire & Safety Training" },
                batchLabel = map.string("batchLabel").ifBlank { "Assigned by Institute" },
                approvalStatus = ApprovalStatus.fromRaw(map.string("approvalStatus")),
                accountStatus = AccountStatus.fromRaw(map.string("accountStatus")),
                passwordResetRequired = map.bool("passwordResetRequired", default = false),
                mobileNumber = map.string("mobileNumber").takeIf { it.isNotBlank() },
                isNewRegistration = map.bool("isNewRegistration", default = false)
            )
        }
    }

    override suspend fun changeStudentPassword(
        currentPassword: String?,
        newPassword: String
    ): Result<ChangePasswordResult> {
        val payload = buildMap<String, Any> {
            if (!currentPassword.isNullOrEmpty()) {
                put("currentPassword", currentPassword)
            }
            put("newPassword", newPassword)
        }
        return callFunction("changeStudentPassword", payload) { data ->
            val map = asStringMap(data)
                ?: throw BackendCallException(BackendErrorReason.UNKNOWN, "Invalid password change response.")
            ChangePasswordResult(
                success = map.bool("success", default = true),
                customToken = map.string("customToken"),
                passwordResetRequired = map.bool("passwordResetRequired", default = false)
            )
        }
    }

    override suspend fun requestStudentPasswordReset(
        studentId: String
    ): Result<PasswordResetRequestResult> {
        val cleanId = studentId.trim().uppercase()
        return callFunction(
            "requestStudentPasswordReset",
            mapOf("studentId" to cleanId)
        ) { data ->
            val map = asStringMap(data)
                ?: throw BackendCallException(BackendErrorReason.UNKNOWN, "Invalid reset request response.")
            PasswordResetRequestResult(
                accepted = map.bool("accepted", default = true),
                message = map.string("message").ifBlank {
                    "If your Student ID matches an eligible institute account, a password reset request has been submitted to your institute administrator."
                }
            )
        }
    }

    override suspend fun startTestAttempt(testId: String): Result<StartTestAttemptResult> {
        val cleanId = testId.trim()
        require(cleanId.isNotEmpty()) { "Test ID must not be blank." }
        return callFunction("startTestAttempt", mapOf("testId" to cleanId)) { data ->
            val map = asStringMap(data)
                ?: throw BackendCallException(BackendErrorReason.UNKNOWN, "Invalid startTestAttempt response.")
            val attemptId = map.string("attemptId")
            val resumed = map.bool("resumed", default = false)
            val attemptMap = asStringMap(map["attempt"])
                ?: throw BackendCallException(BackendErrorReason.UNKNOWN, "Missing attempt payload.")

            val questions = asList(map["questions"]).mapIndexed { fallbackIdx, item ->
                val qMap = asStringMap(item) ?: emptyMap()
                MockQuestion(
                    id = qMap.string("questionId").ifBlank { "q_$fallbackIdx" },
                    index = qMap.int("index", fallbackIdx),
                    prompt = qMap.string("prompt"),
                    options = asList(qMap["options"]).mapNotNull { it as? String },
                    topic = qMap.string("subjectTag").ifBlank { "Fire & Safety" },
                    marks = qMap.int("marks", 1).coerceAtLeast(1)
                )
            }.sortedBy { it.index }

            val answers = asList(attemptMap["answers"]).mapIndexed { fallbackIdx, item ->
                val aMap = asStringMap(item) ?: emptyMap()
                AttemptAnswerRecord(
                    attemptId = attemptId,
                    questionIndex = aMap.int("questionIndex", fallbackIdx),
                    questionId = aMap.string("questionId"),
                    selectedOptionIndex = aMap.nullableInt("selectedOptionIndex"),
                    isLocked = aMap.bool("locked", default = false),
                    lockedAtMillis = aMap.nullableLong("lockedAtMillis")
                )
            }.sortedBy { it.questionIndex }

            val mode = if (attemptMap.string("testMode").equals("PRACTICE", ignoreCase = true)) {
                TestMode.PRACTICE
            } else {
                TestMode.EXAM
            }
            val status = if (attemptMap.string("status").equals("COMPLETED", ignoreCase = true)) {
                AttemptStatus.COMPLETED
            } else {
                AttemptStatus.IN_PROGRESS
            }

            val totalQuestions = attemptMap.int("totalQuestions", questions.size).coerceAtLeast(1)
            val attempt = TestAttemptWithAnswers(
                attemptId = attemptId,
                studentId = attemptMap.string("userId"),
                testId = attemptMap.string("testId").ifBlank { cleanId },
                testName = attemptMap.string("testName"),
                testMode = mode,
                startedAtMillis = attemptMap.long("startedAtMillis", System.currentTimeMillis()),
                deadlineAtMillis = attemptMap.long("deadlineAtMillis", 0L),
                submittedAtMillis = attemptMap.nullableLong("submittedAtMillis"),
                totalQuestions = totalQuestions,
                passingScore = attemptMap.int("passingScore", 3).coerceIn(0, totalQuestions),
                correctCount = 0,
                incorrectCount = 0,
                unansweredCount = totalQuestions,
                scorePercent = 0,
                passed = false,
                status = status,
                currentQuestionIndex = attemptMap.int("currentQuestionIndex", 0)
                    .coerceIn(0, (totalQuestions - 1).coerceAtLeast(0)),
                answers = answers,
                isServerConfirmed = true,
                questions = questions,
                gradedFeedback = emptyList()
            )

            StartTestAttemptResult(
                attemptId = attemptId,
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
        val payload = hashMapOf<String, Any?>(
            "attemptId" to attemptId,
            "questionIndex" to questionIndex,
            "selectedOptionIndex" to selectedOptionIndex
        )
        return callFunction("saveExamAnswer", payload) { data ->
            val map = asStringMap(data)
                ?: throw BackendCallException(BackendErrorReason.UNKNOWN, "Invalid saveExamAnswer response.")
            SaveExamAnswerResult(
                attemptId = map.string("attemptId").ifBlank { attemptId },
                questionIndex = map.int("questionIndex", questionIndex),
                selectedOptionIndex = map.nullableInt("selectedOptionIndex")
            )
        }
    }

    override suspend fun lockExamAnswer(
        attemptId: String,
        questionIndex: Int,
        selectedOptionIndex: Int?
    ): Result<LockExamAnswerResult> {
        val payload = buildMap<String, Any> {
            put("attemptId", attemptId)
            put("questionIndex", questionIndex)
            if (selectedOptionIndex != null) {
                put("selectedOptionIndex", selectedOptionIndex)
            }
        }
        return callFunction("lockExamAnswer", payload) { data ->
            val map = asStringMap(data)
                ?: throw BackendCallException(BackendErrorReason.UNKNOWN, "Invalid lockExamAnswer response.")
            LockExamAnswerResult(
                attemptId = map.string("attemptId").ifBlank { attemptId },
                questionIndex = map.int("questionIndex", questionIndex),
                selectedOptionIndex = map.int("selectedOptionIndex", selectedOptionIndex ?: 0),
                locked = map.bool("locked", default = true),
                lockedAtMillis = map.long("lockedAtMillis", System.currentTimeMillis())
            )
        }
    }

    override suspend fun submitTestAttempt(attemptId: String): Result<SubmitTestAttemptResult> {
        return callFunction("submitTestAttempt", mapOf("attemptId" to attemptId)) { data ->
            val map = asStringMap(data)
                ?: throw BackendCallException(BackendErrorReason.UNKNOWN, "Invalid submitTestAttempt response.")
            val totalQuestions = map.int("totalQuestions", 1).coerceAtLeast(1)
            val feedbackList = asList(map["gradedFeedback"]).mapNotNull { item ->
                val fMap = asStringMap(item) ?: return@mapNotNull null
                GradedQuestionFeedback(
                    questionIndex = fMap.int("questionIndex", 0),
                    questionId = fMap.string("questionId"),
                    selectedOptionIndex = fMap.nullableInt("selectedOptionIndex"),
                    correctOptionIndex = fMap.int("correctOptionIndex", -1),
                    isCorrect = fMap.bool("isCorrect", default = false),
                    explanation = fMap["explanation"] as? String
                )
            }.sortedBy { it.questionIndex }

            SubmitTestAttemptResult(
                attemptId = map.string("attemptId").ifBlank { attemptId },
                status = AttemptStatus.COMPLETED,
                submittedAtMillis = map.long("submittedAtMillis", System.currentTimeMillis()),
                totalQuestions = totalQuestions,
                passingScore = map.int("passingScore", 0).coerceIn(0, totalQuestions),
                correctCount = map.int("correctCount", 0).coerceIn(0, totalQuestions),
                incorrectCount = map.int("incorrectCount", 0).coerceIn(0, totalQuestions),
                unansweredCount = map.int("unansweredCount", 0).coerceIn(0, totalQuestions),
                scorePercent = map.int("scorePercent", 0).coerceIn(0, 100),
                passed = map.bool("passed", default = false),
                earnedMarks = map.nullableDouble("earnedMarks"),
                maxMarks = map.nullableDouble("maxMarks"),
                negativeMarksDeducted = map.nullableDouble("negativeMarksDeducted"),
                gradedFeedback = feedbackList
            )
        }
    }

    private suspend fun <T> callFunction(
        name: String,
        payload: Any,
        parser: (Any?) -> T
    ): Result<T> {
        return try {
            val result = functions
                .getHttpsCallable(name)
                .call(payload)
                .await()
            Result.success(parser(result.data))
        } catch (e: CancellationException) {
            throw e
        } catch (e: BackendCallException) {
            Result.failure(e)
        } catch (e: Exception) {
            val mapped = mapFunctionsException(name, e)
            Log.w(TAG, "Callable $name failed: ${mapped.reason.name}")
            Result.failure(mapped)
        }
    }

    companion object {
        const val FUNCTIONS_REGION = "asia-south1"
        private const val TAG = "BackendFunctionsClient"

        fun mapFunctionsException(functionName: String, error: Throwable): BackendCallException {
            val fnError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFunctionsException>()
                .firstOrNull()
            if (fnError != null) {
                val safeMsg = sanitizeErrorMessageForLog(fnError.message)
                return when (fnError.code) {
                    FirebaseFunctionsException.Code.UNAUTHENTICATED -> BackendCallException(
                        BackendErrorReason.UNAUTHENTICATED,
                        friendlyUnauthenticatedMessage(functionName, safeMsg),
                        safeMsg,
                        fnError
                    )
                    FirebaseFunctionsException.Code.PERMISSION_DENIED -> BackendCallException(
                        BackendErrorReason.PERMISSION_DENIED,
                        friendlyPermissionMessage(safeMsg),
                        safeMsg,
                        fnError
                    )
                    FirebaseFunctionsException.Code.DEADLINE_EXCEEDED -> BackendCallException(
                        BackendErrorReason.DEADLINE_EXCEEDED,
                        "This exam attempt has expired and can no longer be modified or submitted.",
                        safeMsg,
                        fnError
                    )
                    FirebaseFunctionsException.Code.FAILED_PRECONDITION -> BackendCallException(
                        BackendErrorReason.FAILED_PRECONDITION,
                        friendlyPreconditionMessage(functionName, safeMsg),
                        safeMsg,
                        fnError
                    )
                    FirebaseFunctionsException.Code.NOT_FOUND -> BackendCallException(
                        BackendErrorReason.NOT_FOUND,
                        friendlyNotFoundMessage(functionName, safeMsg),
                        safeMsg,
                        fnError
                    )
                    FirebaseFunctionsException.Code.INVALID_ARGUMENT -> BackendCallException(
                        BackendErrorReason.INVALID_ARGUMENT,
                        friendlyInvalidArgumentMessage(functionName, safeMsg),
                        safeMsg,
                        fnError
                    )
                    FirebaseFunctionsException.Code.RESOURCE_EXHAUSTED -> BackendCallException(
                        BackendErrorReason.RESOURCE_EXHAUSTED,
                        "Too many attempts. Please wait 15 minutes or contact your institute administrator.",
                        safeMsg,
                        fnError
                    )
                    FirebaseFunctionsException.Code.UNAVAILABLE -> BackendCallException(
                        BackendErrorReason.UNAVAILABLE,
                        "Connection unavailable. Check your internet connection and retry.",
                        safeMsg,
                        fnError
                    )
                    else -> BackendCallException(
                        BackendErrorReason.UNKNOWN,
                        "Unable to reach institute server right now. Please try again.",
                        safeMsg,
                        fnError
                    )
                }
            }

            val isNetwork = generateSequence(error) { it.cause }.any { it is IOException }
            if (isNetwork) {
                return BackendCallException(
                    BackendErrorReason.UNAVAILABLE,
                    "No internet connection. Please reconnect and retry.",
                    sanitizeErrorMessageForLog(error.message),
                    error
                )
            }
            return BackendCallException(
                BackendErrorReason.UNKNOWN,
                "Unexpected error calling $functionName. Please retry.",
                sanitizeErrorMessageForLog(error.message),
                error
            )
        }

        internal fun friendlyUnauthenticatedMessage(functionName: String, raw: String): String {
            val lower = raw.lowercase()
            return when {
                functionName == "authenticateStudentWithId" ->
                    "Invalid Student ID or password."
                functionName == "authenticateStudentWithPhone" ->
                    "Mobile verification expired or missing. Please verify your mobile number with OTP again."
                functionName == "changeStudentPassword" && "incorrect" in lower ->
                    "Current password is incorrect."
                else ->
                    "Your session expired. Please sign in again."
            }
        }

        internal fun friendlyNotFoundMessage(functionName: String, raw: String): String {
            val lower = raw.lowercase()
            return when {
                functionName == "authenticateStudentWithPhone" || "mobile number" in lower ->
                    "No student account is registered with this mobile number. Please contact your institute administrator."
                else -> "Requested record was not found."
            }
        }

        internal fun friendlyPermissionMessage(raw: String): String {
            val lower = raw.lowercase()
            return when {
                "sms otp" in lower ->
                    "Verified SMS OTP authentication is required."
                "disabled" in lower ->
                    "Your student account has been disabled by an administrator."
                "suspended" in lower ->
                    "Your student account has been suspended by an administrator."
                "pending" in lower ->
                    "Your student account is pending administrator approval."
                "rejected" in lower ->
                    "Your student registration has been rejected by an administrator."
                "admin portal" in lower || "administrator" in lower ->
                    "Administrators must sign in through the institute Admin Web Portal."
                else ->
                    "Access denied. Approved and active student access is required."
            }
        }

        internal fun friendlyInvalidArgumentMessage(functionName: String, raw: String): String {
            val lower = raw.lowercase()
            return when {
                "currentpassword is required" in lower ->
                    "Enter your current password."
                "studentid" in lower ->
                    "Student ID must be 3–32 characters using letters, numbers, '-' or '_'."
                "different from your current password" in lower ->
                    "New password must be different from your current password."
                "between 8 and 128" in lower || "letter and one number" in lower ->
                    "Password must be at least 8 characters and include both letters and numbers."
                functionName == "authenticateStudentWithId" ->
                    "Enter a valid Student ID and password."
                functionName == "changeStudentPassword" ->
                    "Check your current and new password requirements."
                functionName == "requestStudentPasswordReset" ->
                    "Enter a valid Student ID."
                else ->
                    "Invalid request sent to the institute server."
            }
        }

        internal fun friendlyPreconditionMessage(functionName: String, raw: String): String {
            val lower = raw.lowercase()
            return when {
                "multiple student accounts" in lower ->
                    "Multiple student accounts match this mobile number. Please contact your institute administrator to resolve the conflict."
                "without matching mobile" in lower ->
                    "An existing student profile was found without matching mobile credentials. Please contact your institute administrator."
                "allocate a unique student id" in lower ->
                    "Registration service is temporarily busy. Please try again."
                "authentication binding is incomplete" in lower ->
                    "Password login is not configured for this account. Sign in with Mobile OTP or contact your institute administrator."
                "account binding is incomplete" in lower ->
                    "Your student account profile is incomplete. Please contact your institute administrator."
                "temporary password" in lower ->
                    "You must change your temporary password before accessing courses or exams."
                "already been submitted" in lower || "completed" in lower ->
                    "This test attempt has already been submitted."
                "already locked" in lower ->
                    "This answer is already locked."
                "rejected" in lower ->
                    "Your student account is rejected. Contact your institute administrator."
                "no published questions" in lower ->
                    "This mock test has no published questions yet."
                "not published" in lower ->
                    "This mock test is currently not published."
                functionName == "submitTestAttempt" ->
                    "Unable to submit this attempt right now."
                else -> "Action could not be completed in the current state."
            }
        }
    }
}

private fun asStringMap(raw: Any?): Map<String, Any?>? {
    val map = raw as? Map<*, *> ?: return null
    val result = LinkedHashMap<String, Any?>(map.size)
    for ((k, v) in map) {
        if (k is String) result[k] = v
    }
    return result
}

private fun asList(raw: Any?): List<Any?> = (raw as? List<*>) ?: emptyList()

private fun Map<String, Any?>.string(key: String): String =
    (this[key] as? String)?.trim().orEmpty()

private fun Map<String, Any?>.int(key: String, default: Int): Int =
    (this[key] as? Number)?.toInt() ?: default

private fun Map<String, Any?>.nullableInt(key: String): Int? =
    (this[key] as? Number)?.toInt()

private fun Map<String, Any?>.long(key: String, default: Long): Long =
    (this[key] as? Number)?.toLong() ?: default

private fun Map<String, Any?>.nullableLong(key: String): Long? =
    (this[key] as? Number)?.toLong()

private fun Map<String, Any?>.nullableDouble(key: String): Double? =
    (this[key] as? Number)?.toDouble()

private fun Map<String, Any?>.bool(key: String, default: Boolean): Boolean =
    (this[key] as? Boolean) ?: default

package com.example

import com.example.data.content.InstituteCatalog
import com.example.data.local.AttemptAnswerEntity
import com.example.data.local.AttemptWithAnswersRow
import com.example.data.local.CachedHomeSnapshotEntity
import com.example.data.local.LearningDao
import com.example.data.local.LessonProgressEntity
import com.example.data.local.TestAttemptEntity
import com.example.data.model.AccountStatus
import com.example.data.model.ApprovalStatus
import com.example.data.model.AttemptAnswerRecord
import com.example.data.model.AttemptStatus
import com.example.data.model.CertificateItem
import com.example.data.model.Course
import com.example.data.model.CourseCategory
import com.example.data.model.GradedQuestionFeedback
import com.example.data.model.LessonItem
import com.example.data.model.LiveClassItem
import com.example.data.model.MockQuestion
import com.example.data.model.MockTest
import com.example.data.model.PersonalNote
import com.example.data.model.StudentAccount
import com.example.data.model.TestAttemptWithAnswers
import com.example.data.model.TestMode
import com.example.data.remote.BackendCallException
import com.example.data.remote.BackendErrorReason
import com.example.data.remote.BackendFunctionsGateway
import com.example.data.remote.ChangePasswordResult
import com.example.data.remote.CloudSyncGateway
import com.example.data.remote.LockExamAnswerResult
import com.example.data.remote.OperationType
import com.example.data.remote.PasswordResetRequestResult
import com.example.data.remote.RemoteAttemptAnswer
import com.example.data.remote.RemoteCourse
import com.example.data.remote.RemoteCourseLesson
import com.example.data.remote.RemoteGradedFeedback
import com.example.data.remote.RemoteLessonProgress
import com.example.data.remote.RemoteMockTest
import com.example.data.remote.RemoteTestAttempt
import com.example.data.remote.SaveExamAnswerResult
import com.example.data.remote.StartTestAttemptResult
import com.example.data.remote.StudentLoginResult
import com.example.data.remote.SubmitTestAttemptResult
import com.example.data.remote.UserProfile
import com.example.data.remote.buildFirestoreErrorLogJson
import com.example.data.repository.AnalyticsCalculator
import com.example.data.repository.LearningRepository
import com.example.ui.auth.mapPhoneAuthErrorCodeOrMessage
import com.example.ui.auth.mapPhoneVerificationException
import com.example.ui.components.formatMarksLabel
import com.example.ui.viewmodel.AppViewModel
import com.example.ui.viewmodel.CloudSyncUiState
import com.example.ui.viewmodel.StudentAccessGateState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.math.roundToInt

private class InMemoryLearningDao : LearningDao {
    private val lessonProgress = MutableStateFlow<List<LessonProgressEntity>>(emptyList())
    private val attempts = MutableStateFlow<List<TestAttemptEntity>>(emptyList())
    private val answers = MutableStateFlow<List<AttemptAnswerEntity>>(emptyList())

    override fun observeLessonProgress(studentId: String): Flow<List<LessonProgressEntity>> =
        lessonProgress.map { list -> list.filter { it.studentId == studentId } }

    override suspend fun upsertLessonProgress(entity: LessonProgressEntity) {
        lessonProgress.value = lessonProgress.value
            .filterNot { it.studentId == entity.studentId && it.lessonId == entity.lessonId } + entity
    }

    override suspend fun updateLessonSyncStatus(
        studentId: String,
        lessonId: String,
        isSynced: Boolean
    ) {
        lessonProgress.value = lessonProgress.value.map { row ->
            if (row.studentId == studentId && row.lessonId == lessonId) {
                row.copy(isSynced = isSynced)
            } else {
                row
            }
        }
    }

    private fun attachAnswers(list: List<TestAttemptEntity>): List<AttemptWithAnswersRow> {
        val allAnswers = answers.value
        return list.map { att ->
            AttemptWithAnswersRow(
                attempt = att,
                answers = allAnswers.filter { it.attemptId == att.attemptId }
            )
        }
    }

    override fun observeCompletedAttempts(studentId: String): Flow<List<AttemptWithAnswersRow>> =
        attempts.map { list ->
            attachAnswers(
                list.filter { it.studentId == studentId && it.status == "COMPLETED" }
                    .sortedByDescending { it.submittedAtMillis ?: it.startedAtMillis }
            )
        }

    override fun observeInProgressAttempts(studentId: String): Flow<List<AttemptWithAnswersRow>> =
        attempts.map { list ->
            attachAnswers(
                list.filter { it.studentId == studentId && it.status == "IN_PROGRESS" }
                    .sortedByDescending { it.startedAtMillis }
            )
        }

    override fun observeAttemptById(attemptId: String, studentId: String): Flow<AttemptWithAnswersRow?> =
        attempts.map { list ->
            val att = list.firstOrNull { it.attemptId == attemptId && it.studentId == studentId }
                ?: return@map null
            AttemptWithAnswersRow(att, answers.value.filter { it.attemptId == attemptId })
        }

    override suspend fun getAttemptById(attemptId: String, studentId: String): AttemptWithAnswersRow? {
        val att = attempts.value.firstOrNull { it.attemptId == attemptId && it.studentId == studentId }
            ?: return null
        return AttemptWithAnswersRow(att, answers.value.filter { it.attemptId == attemptId })
    }

    override suspend fun insertAttempt(attempt: TestAttemptEntity) {
        attempts.value = attempts.value + attempt
    }

    override suspend fun insertAnswers(answers: List<AttemptAnswerEntity>) {
        this.answers.value = this.answers.value + answers
    }

    override suspend fun upsertAttemptFromRemote(attempt: TestAttemptEntity) {
        attempts.value = attempts.value.filterNot { it.attemptId == attempt.attemptId } + attempt
    }

    override suspend fun upsertAnswersFromRemote(answers: List<AttemptAnswerEntity>) {
        val incomingKeys = answers.map { it.attemptId to it.questionIndex }.toSet()
        this.answers.value = this.answers.value.filterNot { (it.attemptId to it.questionIndex) in incomingKeys } + answers
    }

    override suspend fun getAnswer(attemptId: String, questionIndex: Int): AttemptAnswerEntity? =
        answers.value.firstOrNull { it.attemptId == attemptId && it.questionIndex == questionIndex }

    override suspend fun updateUnconfirmedSelection(
        attemptId: String,
        studentId: String,
        questionIndex: Int,
        selectedOptionIndex: Int
    ): Int {
        val ownsInProgress = attempts.value.any {
            it.attemptId == attemptId && it.studentId == studentId && it.status == "IN_PROGRESS"
        }
        if (!ownsInProgress) return 0
        var updated = 0
        answers.value = answers.value.map { row ->
            if (row.attemptId == attemptId && row.questionIndex == questionIndex && !row.isLocked) {
                updated++
                row.copy(selectedOptionIndex = selectedOptionIndex)
            } else {
                row
            }
        }
        return updated
    }

    override suspend fun lockAnswer(
        attemptId: String,
        studentId: String,
        questionIndex: Int,
        lockedAtMillis: Long
    ): Int {
        val ownsInProgress = attempts.value.any {
            it.attemptId == attemptId && it.studentId == studentId && it.status == "IN_PROGRESS"
        }
        if (!ownsInProgress) return 0
        var updated = 0
        answers.value = answers.value.map { row ->
            if (row.attemptId == attemptId && row.questionIndex == questionIndex && !row.isLocked && row.selectedOptionIndex != null) {
                updated++
                row.copy(isLocked = true, lockedAtMillis = lockedAtMillis)
            } else {
                row
            }
        }
        return updated
    }

    override suspend fun setLockedOptionFromServer(
        attemptId: String,
        studentId: String,
        questionIndex: Int,
        selectedOptionIndex: Int,
        lockedAtMillis: Long
    ): Int {
        val ownsInProgress = attempts.value.any {
            it.attemptId == attemptId && it.studentId == studentId && it.status == "IN_PROGRESS"
        }
        if (!ownsInProgress) return 0
        var updated = 0
        answers.value = answers.value.map { row ->
            if (row.attemptId == attemptId && row.questionIndex == questionIndex) {
                updated++
                row.copy(
                    selectedOptionIndex = selectedOptionIndex,
                    isLocked = true,
                    lockedAtMillis = lockedAtMillis
                )
            } else {
                row
            }
        }
        return updated
    }

    override suspend fun updateCurrentQuestionIndex(
        attemptId: String,
        studentId: String,
        questionIndex: Int
    ) {
        attempts.value = attempts.value.map { att ->
            if (att.attemptId == attemptId && att.studentId == studentId && att.status == "IN_PROGRESS") {
                att.copy(currentQuestionIndex = questionIndex)
            } else {
                att
            }
        }
    }

    override suspend fun finalizeAttempt(
        attemptId: String,
        studentId: String,
        submittedAtMillis: Long,
        passingScore: Int,
        correctCount: Int,
        incorrectCount: Int,
        unansweredCount: Int,
        scorePercent: Int,
        passed: Boolean,
        isServerConfirmed: Boolean,
        gradedFeedbackJson: String?
    ): Int {
        var updated = 0
        attempts.value = attempts.value.map { att ->
            if (att.attemptId == attemptId && att.studentId == studentId && att.status == "IN_PROGRESS") {
                updated++
                att.copy(
                    status = "COMPLETED",
                    submittedAtMillis = submittedAtMillis,
                    passingScore = passingScore,
                    correctCount = correctCount,
                    incorrectCount = incorrectCount,
                    unansweredCount = unansweredCount,
                    scorePercent = scorePercent,
                    passed = passed,
                    isServerConfirmed = isServerConfirmed,
                    gradedFeedbackJson = gradedFeedbackJson
                )
            } else {
                att
            }
        }
        return updated
    }

    override suspend fun lockPracticeAnswersOnSubmit(attemptId: String, lockedAtMillis: Long): Int {
        var updated = 0
        answers.value = answers.value.map { row ->
            if (row.attemptId == attemptId && !row.isLocked) {
                updated++
                row.copy(isLocked = true, lockedAtMillis = lockedAtMillis)
            } else {
                row
            }
        }
        return updated
    }

    override suspend fun clearUnconfirmedAndLockExamAnswersOnSubmit(
        attemptId: String,
        lockedAtMillis: Long
    ): Int {
        var updated = 0
        answers.value = answers.value.map { row ->
            if (row.attemptId == attemptId && !row.isLocked) {
                updated++
                row.copy(selectedOptionIndex = null, isLocked = true, lockedAtMillis = lockedAtMillis)
            } else {
                row
            }
        }
        return updated
    }

    private val homeSnapshots = mutableMapOf<String, CachedHomeSnapshotEntity>()

    override suspend fun getHomeSnapshot(studentId: String): CachedHomeSnapshotEntity? {
        return homeSnapshots[studentId]
    }

    override suspend fun upsertHomeSnapshot(snapshot: CachedHomeSnapshotEntity) {
        homeSnapshots[snapshot.studentId] = snapshot
    }

    override suspend fun deleteHomeSnapshot(studentId: String) {
        homeSnapshots.remove(studentId)
    }
}

private class FakeCloudSyncGateway : CloudSyncGateway {
    val profileFlow = MutableStateFlow<UserProfile?>(null)
    val lessonProgressFlow = MutableStateFlow<List<RemoteLessonProgress>>(emptyList())
    val testAttemptsFlow = MutableStateFlow<List<RemoteTestAttempt>>(emptyList())
    val notesFlow = MutableStateFlow<List<PersonalNote>>(emptyList())

    var courses: List<Course> = emptyList()
    var mockTests: List<MockTest> = emptyList()
    var liveClasses: List<LiveClassItem> = emptyList()
    var certificates: List<CertificateItem> = emptyList()

    var protectedStreamSubscriptions = 0
    var catalogFetchCount = 0
    var savedNoteCalls = 0
    var deletedNoteIds = mutableListOf<String>()

    override suspend fun fetchUserProfileOnce(userId: String): Result<UserProfile?> =
        Result.success(profileFlow.value)

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = profileFlow

    override fun observeLessonProgress(userId: String): Flow<List<RemoteLessonProgress>> =
        lessonProgressFlow.onStart { protectedStreamSubscriptions++ }

    override fun observeTestAttempts(userId: String): Flow<List<RemoteTestAttempt>> =
        testAttemptsFlow.onStart { protectedStreamSubscriptions++ }

    override suspend fun upsertLessonProgress(entity: LessonProgressEntity): Result<Unit> =
        Result.success(Unit)

    override suspend fun fetchPublishedCourses(): Result<List<Course>> {
        catalogFetchCount++
        return Result.success(courses)
    }

    override suspend fun fetchPublishedMockTests(): Result<List<MockTest>> =
        Result.success(mockTests)

    override suspend fun fetchPublishedLiveClasses(): Result<List<LiveClassItem>> =
        Result.success(liveClasses)

    override suspend fun fetchStudentCertificates(userId: String): Result<List<CertificateItem>> =
        Result.success(certificates)

    override fun observePersonalNotes(userId: String): Flow<List<PersonalNote>> = notesFlow

    override suspend fun savePersonalNote(
        userId: String,
        noteId: String?,
        courseId: String?,
        lessonId: String?,
        title: String,
        content: String
    ): Result<String> {
        savedNoteCalls++
        val id = noteId ?: "note_${savedNoteCalls}"
        val next = notesFlow.value.filterNot { it.id == id } + PersonalNote(
            id = id,
            courseId = courseId,
            lessonId = lessonId,
            title = title,
            content = content,
            updatedAtMillis = 1_764_000_000_000L
        )
        notesFlow.value = next
        return Result.success(id)
    }

    override suspend fun deletePersonalNote(userId: String, noteId: String): Result<Unit> {
        deletedNoteIds.add(noteId)
        notesFlow.value = notesFlow.value.filterNot { it.id == noteId }
        return Result.success(Unit)
    }
}

private class FakeBackendFunctionsGateway(
    private val userId: String,
    private val cloudSync: FakeCloudSyncGateway? = null
) : BackendFunctionsGateway {
    var loginCallCount = 0
    var changePasswordCallCount = 0
    var resetRequestCallCount = 0
    var startCallCount = 0
    var submitCallCount = 0

    var expectedPassword: String = "InitPass123"
    var nextStartError: BackendCallException? = null
    var nextSubmitError: BackendCallException? = null
    var nowMillis: Long = System.currentTimeMillis()

    private val privateAnswerKeys = mutableMapOf<String, List<Int>>()
    private val serverTests = mutableMapOf<String, MockTest>()
    private val serverAttempts = mutableMapOf<String, TestAttemptWithAnswers>()
    private var attemptSeq = 0

    fun seedServerTest(test: MockTest, correctOptionIndices: List<Int>) {
        serverTests[test.id] = test
        privateAnswerKeys[test.id] = correctOptionIndices
    }

    override suspend fun authenticateStudentWithId(
        studentId: String,
        password: String
    ): Result<StudentLoginResult> {
        loginCallCount++
        val profile = cloudSync?.profileFlow?.value
        val expectedId = profile?.studentId ?: "FS-2026-001"
        if (!studentId.trim().equals(expectedId, ignoreCase = true) || password != expectedPassword) {
            return Result.failure(
                BackendCallException(
                    BackendErrorReason.UNAUTHENTICATED,
                    "Invalid Student ID or password."
                )
            )
        }
        return Result.success(
            StudentLoginResult(
                customToken = "custom_token_${userId}",
                userId = userId,
                studentId = expectedId,
                displayName = profile?.displayName ?: "Student",
                courseTitle = profile?.courseTitle ?: "Fire & Safety Training",
                batchLabel = profile?.batchLabel ?: "Batch A",
                approvalStatus = ApprovalStatus.fromRaw(profile?.approvalStatus ?: "APPROVED"),
                accountStatus = AccountStatus.fromRaw(profile?.accountStatus ?: "ACTIVE"),
                passwordResetRequired = profile?.passwordResetRequired ?: false
            )
        )
    }

    var phoneLoginSessionActive = false

    override suspend fun authenticateStudentWithPhone(): Result<StudentLoginResult> {
        loginCallCount++
        val profile = cloudSync?.profileFlow?.value ?: return Result.failure(
            BackendCallException(
                BackendErrorReason.NOT_FOUND,
                "No student account is registered with this mobile number."
            )
        )
        phoneLoginSessionActive = profile.passwordResetRequired
        return Result.success(
            StudentLoginResult(
                customToken = "custom_token_${userId}",
                userId = userId,
                studentId = profile.studentId ?: "FS-2026-001",
                displayName = profile.displayName,
                courseTitle = profile.courseTitle,
                batchLabel = profile.batchLabel,
                approvalStatus = ApprovalStatus.fromRaw(profile.approvalStatus),
                accountStatus = AccountStatus.fromRaw(profile.accountStatus),
                passwordResetRequired = profile.passwordResetRequired,
                mobileNumber = profile.mobileNumber
            )
        )
    }

    override suspend fun changeStudentPassword(
        currentPassword: String?,
        newPassword: String
    ): Result<ChangePasswordResult> {
        changePasswordCallCount++
        val existing = cloudSync?.profileFlow?.value
        val allowOtpBypass = currentPassword == null &&
            phoneLoginSessionActive &&
            existing?.passwordResetRequired == true
        if (!allowOtpBypass && currentPassword != expectedPassword) {
            return Result.failure(
                BackendCallException(
                    BackendErrorReason.PERMISSION_DENIED,
                    "Current password is incorrect."
                )
            )
        }
        if (newPassword.length < 8 || !newPassword.any { it.isLetter() } || !newPassword.any { it.isDigit() }) {
            return Result.failure(
                BackendCallException(
                    BackendErrorReason.INVALID_ARGUMENT,
                    "Password must be at least 8 characters with letters and numbers."
                )
            )
        }
        expectedPassword = newPassword
        phoneLoginSessionActive = false
        if (existing != null) {
            cloudSync.profileFlow.value = existing.copy(passwordResetRequired = false)
        }
        return Result.success(
            ChangePasswordResult(
                success = true,
                customToken = "refreshed_token_${userId}_$changePasswordCallCount",
                passwordResetRequired = false
            )
        )
    }

    override suspend fun requestStudentPasswordReset(
        studentId: String
    ): Result<PasswordResetRequestResult> {
        resetRequestCallCount++
        return Result.success(
            PasswordResetRequestResult(
                accepted = true,
                message = "If this Student ID is registered, an administrator has been notified."
            )
        )
    }

    override suspend fun startTestAttempt(testId: String): Result<StartTestAttemptResult> {
        startCallCount++
        nextStartError?.let { return Result.failure(it) }
        val test = serverTests[testId] ?: return Result.failure(
            BackendCallException(BackendErrorReason.NOT_FOUND, "Mock test not found.")
        )
        val existing = serverAttempts.values.firstOrNull {
            it.testId == testId &&
                it.status == AttemptStatus.IN_PROGRESS &&
                it.deadlineAtMillis > nowMillis
        }
        if (existing != null) {
            return Result.success(
                StartTestAttemptResult(
                    attemptId = existing.attemptId,
                    resumed = true,
                    attempt = existing,
                    questions = test.questions
                )
            )
        }
        attemptSeq++
        val attemptId = "srv_att_$attemptSeq"
        val started = nowMillis
        val deadline = started + test.estimatedMinutes * 60_000L
        val attempt = TestAttemptWithAnswers(
            attemptId = attemptId,
            studentId = userId,
            testId = test.id,
            testName = test.title,
            testMode = test.mode,
            startedAtMillis = started,
            deadlineAtMillis = deadline,
            submittedAtMillis = null,
            totalQuestions = test.questions.size,
            passingScore = test.passingScore,
            correctCount = 0,
            incorrectCount = 0,
            unansweredCount = test.questions.size,
            scorePercent = 0,
            passed = false,
            status = AttemptStatus.IN_PROGRESS,
            currentQuestionIndex = 0,
            answers = test.questions.mapIndexed { idx, q ->
                AttemptAnswerRecord(
                    attemptId = attemptId,
                    questionIndex = idx,
                    questionId = q.id,
                    selectedOptionIndex = null,
                    isLocked = false,
                    lockedAtMillis = null
                )
            },
            isServerConfirmed = true,
            questions = test.questions
        )
        serverAttempts[attemptId] = attempt
        return Result.success(
            StartTestAttemptResult(
                attemptId = attemptId,
                resumed = false,
                attempt = attempt,
                questions = test.questions
            )
        )
    }

    override suspend fun saveExamAnswer(
        attemptId: String,
        questionIndex: Int,
        selectedOptionIndex: Int?
    ): Result<SaveExamAnswerResult> {
        val current = serverAttempts[attemptId] ?: return Result.failure(
            BackendCallException(BackendErrorReason.NOT_FOUND, "Attempt not found.")
        )
        if (current.status != AttemptStatus.IN_PROGRESS) {
            return Result.failure(
                BackendCallException(BackendErrorReason.FAILED_PRECONDITION, "Attempt already submitted.")
            )
        }
        val answer = current.answers.firstOrNull { it.questionIndex == questionIndex }
            ?: return Result.failure(BackendCallException(BackendErrorReason.INVALID_ARGUMENT, "Bad index."))
        if (answer.isLocked) {
            return Result.failure(
                BackendCallException(BackendErrorReason.FAILED_PRECONDITION, "Already locked.")
            )
        }
        val updatedAnswers = current.answers.map {
            if (it.questionIndex == questionIndex) it.copy(selectedOptionIndex = selectedOptionIndex) else it
        }
        serverAttempts[attemptId] = current.copy(answers = updatedAnswers)
        return Result.success(SaveExamAnswerResult(attemptId, questionIndex, selectedOptionIndex))
    }

    override suspend fun lockExamAnswer(
        attemptId: String,
        questionIndex: Int,
        selectedOptionIndex: Int?
    ): Result<LockExamAnswerResult> {
        val current = serverAttempts[attemptId] ?: return Result.failure(
            BackendCallException(BackendErrorReason.NOT_FOUND, "Attempt not found.")
        )
        val answer = current.answers.firstOrNull { it.questionIndex == questionIndex }
            ?: return Result.failure(BackendCallException(BackendErrorReason.INVALID_ARGUMENT, "Bad index."))
        val chosen = selectedOptionIndex ?: answer.selectedOptionIndex
            ?: return Result.failure(
                BackendCallException(BackendErrorReason.FAILED_PRECONDITION, "Select an option first.")
            )
        val lockedAt = nowMillis + 5_000L
        val updatedAnswers = current.answers.map {
            if (it.questionIndex == questionIndex) {
                it.copy(selectedOptionIndex = chosen, isLocked = true, lockedAtMillis = lockedAt)
            } else {
                it
            }
        }
        serverAttempts[attemptId] = current.copy(answers = updatedAnswers)
        return Result.success(LockExamAnswerResult(attemptId, questionIndex, chosen, true, lockedAt))
    }

    override suspend fun submitTestAttempt(attemptId: String): Result<SubmitTestAttemptResult> {
        submitCallCount++
        nextSubmitError?.let { return Result.failure(it) }
        val current = serverAttempts[attemptId] ?: return Result.failure(
            BackendCallException(BackendErrorReason.NOT_FOUND, "Attempt not found.")
        )
        if (current.status == AttemptStatus.COMPLETED) {
            return Result.failure(
                BackendCallException(
                    BackendErrorReason.FAILED_PRECONDITION,
                    "This test attempt has already been submitted.",
                    "This test attempt has already been submitted."
                )
            )
        }
        val keys = privateAnswerKeys[current.testId].orEmpty()
        var correct = 0
        var incorrect = 0
        var unanswered = 0
        val feedback = current.answers.mapIndexed { idx, ans ->
            val effectiveSelection = if (current.testMode == TestMode.EXAM && !ans.isLocked) {
                null
            } else {
                ans.selectedOptionIndex
            }
            val key = keys.getOrElse(idx) { 0 }
            val isCorrect = effectiveSelection != null && effectiveSelection == key
            when {
                effectiveSelection == null -> unanswered++
                isCorrect -> correct++
                else -> incorrect++
            }
            GradedQuestionFeedback(
                questionIndex = idx,
                questionId = ans.questionId,
                selectedOptionIndex = effectiveSelection,
                correctOptionIndex = key,
                isCorrect = isCorrect,
                explanation = "Server verified explanation for Q${idx + 1}"
            )
        }
        val total = current.totalQuestions.coerceAtLeast(1)
        val scorePercent = ((correct.toDouble() / total.toDouble()) * 100.0).roundToInt()
        val passed = correct >= current.passingScore
        val submittedAt = nowMillis + 30_000L
        serverAttempts[attemptId] = current.copy(
            status = AttemptStatus.COMPLETED,
            submittedAtMillis = submittedAt,
            correctCount = correct,
            incorrectCount = incorrect,
            unansweredCount = unanswered,
            scorePercent = scorePercent,
            passed = passed,
            gradedFeedback = feedback
        )
        return Result.success(
            SubmitTestAttemptResult(
                attemptId = attemptId,
                status = AttemptStatus.COMPLETED,
                submittedAtMillis = submittedAt,
                totalQuestions = total,
                passingScore = current.passingScore,
                correctCount = correct,
                incorrectCount = incorrect,
                unansweredCount = unanswered,
                scorePercent = scorePercent,
                passed = passed,
                gradedFeedback = feedback
            )
        )
    }
}

class ExampleUnitTest {

    private val testUserId = "uid_student_alpha"
    private val otherUserId = "uid_student_beta"

    private lateinit var dao: InMemoryLearningDao
    private lateinit var repository: LearningRepository

    private fun sampleCourse(): Course = Course(
        id = "course_fire_101",
        title = "Industrial Fire Prevention",
        category = CourseCategory.FIRE_PREVENTION,
        subtitle = "Core industrial hazard prevention",
        estimatedHours = "4 hrs",
        lessons = listOf(
            LessonItem(
                id = "lesson_1",
                courseId = "course_fire_101",
                moduleId = "mod_1",
                orderNumber = 1,
                subjectName = "Safety Basics",
                title = "Fire Tetrahedron",
                durationLabel = "15 min",
                durationMinutes = 15,
                videoStoragePath = "courses/course_fire_101/lesson_1.mp4",
                pdfStoragePath = "courses/course_fire_101/lesson_1.pdf"
            ),
            LessonItem(
                id = "lesson_2",
                courseId = "course_fire_101",
                moduleId = "mod_1",
                orderNumber = 2,
                subjectName = "Safety Basics",
                title = "Extinguisher Classes",
                durationLabel = "20 min",
                durationMinutes = 20
            )
        )
    )

    private fun sampleTest(
        id: String = "test_safety_exam",
        mode: TestMode = TestMode.EXAM
    ): MockTest = MockTest(
        id = id,
        title = "Fire Safety Assessment",
        description = "Server-graded assessment",
        courseId = "course_fire_101",
        mode = mode,
        passingScore = 3,
        estimatedMinutes = 15,
        questionCount = 5,
        showExplanationsAfterSubmit = true,
        questions = (0..4).map { idx ->
            MockQuestion(
                id = "q_$idx",
                index = idx,
                prompt = "Safety question ${idx + 1}?",
                options = listOf("Option A", "Option B", "Option C", "Option D"),
                topic = "Fire Prevention",
                marks = 1
            )
        }
    )

    @Before
    fun setUp() {
        dao = InMemoryLearningDao()
        repository = LearningRepository(dao = dao)
    }

    @Test
    fun `static catalog starts empty and student MockQuestion omits answer keys`() {
        assertTrue(InstituteCatalog.courses.isEmpty())
        assertTrue(InstituteCatalog.allLessons.isEmpty())
        assertTrue(InstituteCatalog.announcements.isEmpty())
        assertTrue(InstituteCatalog.mockTests.isEmpty())

        val fieldNames = MockQuestion::class.java.declaredFields.map { it.name }
        assertFalse(fieldNames.any { it.contains("correct", ignoreCase = true) })
        assertFalse(fieldNames.any { it.contains("explanation", ignoreCase = true) })
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `provisioned approved active student unlocks dashboard and protected streams without self-registration`() {
        val dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            runTest(dispatcher) {
                val cloudSync = FakeCloudSyncGateway().apply {
                    profileFlow.value = UserProfile(
                        id = testUserId,
                        userId = testUserId,
                        studentId = "FS-2026-001",
                        displayName = "Aarav Sharma",
                        approvalStatus = "APPROVED",
                        accountStatus = "ACTIVE",
                        passwordResetRequired = false
                    )
                    courses = listOf(sampleCourse())
                    mockTests = listOf(sampleTest())
                    liveClasses = listOf(
                        LiveClassItem("lc_1", "course_fire_101", "Live Drill", "Chief Officer", 1_764_100_000_000L, 60, "https://example.org/meet")
                    )
                    certificates = listOf(
                        CertificateItem("cert_1", "course_fire_101", "Industrial Fire Prevention", "FS-2026-01", "certs/1.pdf", 1_764_000_000_000L, false)
                    )
                }
                val backend = FakeBackendFunctionsGateway(testUserId, cloudSync)
                val student = StudentAccount(studentId = "FS-2026-001", userUid = testUserId, name = "Aarav Sharma")

                val vm = AppViewModel(
                    repository = repository,
                    currentUserId = testUserId,
                    initialStudent = student,
                    firestoreSync = cloudSync,
                    backendFunctions = backend
                )

                val gate = vm.accessGateState.value
                assertTrue(gate is StudentAccessGateState.ApprovedActive)
                assertEquals("FS-2026-001", (gate as StudentAccessGateState.ApprovedActive).student.studentId)
                assertEquals(ApprovalStatus.APPROVED, gate.student.approvalStatus)
                assertEquals(AccountStatus.ACTIVE, gate.student.accountStatus)

                assertTrue(cloudSync.protectedStreamSubscriptions >= 2)
                assertEquals(1, cloudSync.catalogFetchCount)
                assertEquals(1, vm.catalogState.value.courses.size)
                assertEquals(1, vm.catalogState.value.mockTests.size)
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `missing profile blocks access with error and never auto-provisions`() {
        val dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            runTest(dispatcher) {
                val cloudSync = FakeCloudSyncGateway().apply {
                    courses = listOf(sampleCourse())
                }
                val backend = FakeBackendFunctionsGateway(testUserId, cloudSync)
                val student = StudentAccount(studentId = "FS-2026-999", userUid = testUserId, name = "Unprovisioned")

                val vm = AppViewModel(
                    repository = repository,
                    currentUserId = testUserId,
                    initialStudent = student,
                    firestoreSync = cloudSync,
                    backendFunctions = backend
                )

                assertTrue(vm.accessGateState.value is StudentAccessGateState.Error)
                assertNull(cloudSync.profileFlow.value)
                assertEquals(0, cloudSync.protectedStreamSubscriptions)
                assertTrue(vm.catalogState.value.courses.isEmpty())
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `pending, rejected, disabled, and suspended accounts block access without automatic unlock`() {
        val dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            runTest(dispatcher) {
                // Pending
                val cloudPending = FakeCloudSyncGateway().apply {
                    profileFlow.value = UserProfile(
                        id = testUserId,
                        userId = testUserId,
                        studentId = "FS-2026-010",
                        displayName = "Pending Student",
                        approvalStatus = "PENDING",
                        accountStatus = "ACTIVE"
                    )
                    courses = listOf(sampleCourse())
                }
                val vmPending = AppViewModel(
                    repository = repository,
                    currentUserId = testUserId,
                    initialStudent = StudentAccount("FS-2026-010", userUid = testUserId, name = "Pending Student"),
                    firestoreSync = cloudPending,
                    backendFunctions = FakeBackendFunctionsGateway(testUserId, cloudPending)
                )
                assertTrue(vmPending.accessGateState.value is StudentAccessGateState.PendingApproval)
                assertTrue(vmPending.catalogState.value.courses.isEmpty())

                // Disabled
                val cloudDisabled = FakeCloudSyncGateway().apply {
                    profileFlow.value = UserProfile(
                        id = testUserId,
                        userId = testUserId,
                        studentId = "FS-2026-011",
                        displayName = "Disabled User",
                        approvalStatus = "APPROVED",
                        accountStatus = "DISABLED",
                        disabledReason = "Account disabled by admin."
                    )
                    courses = listOf(sampleCourse())
                }
                val vmDisabled = AppViewModel(
                    repository = repository,
                    currentUserId = testUserId,
                    initialStudent = StudentAccount("FS-2026-011", userUid = testUserId, name = "Disabled User"),
                    firestoreSync = cloudDisabled,
                    backendFunctions = FakeBackendFunctionsGateway(testUserId, cloudDisabled)
                )
                val disabledGate = vmDisabled.accessGateState.value as StudentAccessGateState.DisabledAccount
                assertEquals("Account disabled by admin.", disabledGate.reason)
                assertTrue(vmDisabled.catalogState.value.courses.isEmpty())

                // Suspended
                val cloudSuspended = FakeCloudSyncGateway().apply {
                    profileFlow.value = UserProfile(
                        id = "user_susp",
                        userId = "user_susp",
                        studentId = "FS-2026-012",
                        displayName = "Suspended User",
                        approvalStatus = "APPROVED",
                        accountStatus = "SUSPENDED",
                        suspendedReason = "Attendance hold."
                    )
                    courses = listOf(sampleCourse())
                }
                val vmSuspended = AppViewModel(
                    repository = repository,
                    currentUserId = "user_susp",
                    initialStudent = StudentAccount("FS-2026-012", userUid = "user_susp", name = "Suspended User"),
                    firestoreSync = cloudSuspended,
                    backendFunctions = FakeBackendFunctionsGateway("user_susp", cloudSuspended)
                )
                val suspendedGate = vmSuspended.accessGateState.value as StudentAccessGateState.SuspendedAccount
                assertEquals("Attendance hold.", suspendedGate.reason)
                assertTrue(vmSuspended.catalogState.value.courses.isEmpty())

                // Rejected
                val cloudRejected = FakeCloudSyncGateway().apply {
                    profileFlow.value = UserProfile(
                        id = "user_rej",
                        userId = "user_rej",
                        studentId = "FS-2026-013",
                        displayName = "Rejected User",
                        approvalStatus = "REJECTED",
                        accountStatus = "ACTIVE",
                        rejectionReason = "Incomplete paperwork."
                    )
                    courses = listOf(sampleCourse())
                }
                val vmRejected = AppViewModel(
                    repository = repository,
                    currentUserId = "user_rej",
                    initialStudent = StudentAccount("FS-2026-013", userUid = "user_rej", name = "Rejected User"),
                    firestoreSync = cloudRejected,
                    backendFunctions = FakeBackendFunctionsGateway("user_rej", cloudRejected)
                )
                val rejectedGate = vmRejected.accessGateState.value as StudentAccessGateState.RejectedApproval
                assertEquals("Incomplete paperwork.", rejectedGate.reason)
                assertTrue(vmRejected.catalogState.value.courses.isEmpty())
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `passwordResetRequired blocks learning until changeStudentPassword succeeds and unlocks access`() {
        val dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            runTest(dispatcher) {
                val cloudSync = FakeCloudSyncGateway().apply {
                    profileFlow.value = UserProfile(
                        id = testUserId,
                        userId = testUserId,
                        studentId = "FS-2026-020",
                        displayName = "New Enroll",
                        approvalStatus = "APPROVED",
                        accountStatus = "ACTIVE",
                        passwordResetRequired = true
                    )
                    courses = listOf(sampleCourse())
                }
                val backend = FakeBackendFunctionsGateway(testUserId, cloudSync)
                val vm = AppViewModel(
                    repository = repository,
                    currentUserId = testUserId,
                    initialStudent = StudentAccount("FS-2026-020", userUid = testUserId, name = "New Enroll"),
                    firestoreSync = cloudSync,
                    backendFunctions = backend
                )

                assertTrue(vm.accessGateState.value is StudentAccessGateState.PasswordResetRequired)
                assertTrue(vm.catalogState.value.courses.isEmpty())

                // Wrong current password keeps gate locked
                var reauthToken = ""
                var callbackFired = false
                vm.changeStudentPassword(
                    currentPassword = "WrongPassword1",
                    newPassword = "NewSafePass9",
                    onReauthenticateWithToken = { token ->
                        reauthToken = token
                        Result.success(Unit)
                    },
                    onSuccess = { callbackFired = true }
                )
                assertFalse(callbackFired)
                assertTrue(vm.accessGateState.value is StudentAccessGateState.PasswordResetRequired)
                assertEquals("Current password is incorrect.", vm.passwordChangeError.value)

                // Correct current password clears reset flag, refreshes token, and unlocks dashboard
                vm.changeStudentPassword(
                    currentPassword = backend.expectedPassword,
                    newPassword = "NewSafePass9",
                    onReauthenticateWithToken = { token ->
                        reauthToken = token
                        Result.success(Unit)
                    },
                    onSuccess = { callbackFired = true }
                )
                assertTrue(callbackFired)
                assertTrue(reauthToken.startsWith("refreshed_token_"))
                assertNull(vm.passwordChangeError.value)
                assertTrue(vm.accessGateState.value is StudentAccessGateState.ApprovedActive)
                assertEquals(1, vm.catalogState.value.courses.size)
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `phoneOtpVerified session allows setting password without old password and preserves existing UID progress`() {
        val dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            runTest(dispatcher) {
                repository.setLessonCompleted(
                    studentId = testUserId,
                    lessonId = "lesson_existing_1",
                    courseId = "course_1",
                    completed = true,
                    isSynced = true
                )
                val cloudSync = FakeCloudSyncGateway().apply {
                    profileFlow.value = UserProfile(
                        id = testUserId,
                        userId = testUserId,
                        studentId = "FS-2026-021",
                        displayName = "OTP Student",
                        mobileNumber = "+919876543210",
                        approvalStatus = "APPROVED",
                        accountStatus = "ACTIVE",
                        passwordResetRequired = true
                    )
                    courses = listOf(sampleCourse())
                }
                val backend = FakeBackendFunctionsGateway(testUserId, cloudSync)
                val loginRes = backend.authenticateStudentWithPhone().getOrThrow()
                assertEquals(testUserId, loginRes.userId)
                assertTrue(loginRes.passwordResetRequired)

                val vm = AppViewModel(
                    repository = repository,
                    currentUserId = loginRes.userId,
                    initialStudent = StudentAccount("FS-2026-021", userUid = loginRes.userId, name = "OTP Student"),
                    firestoreSync = cloudSync,
                    backendFunctions = backend,
                    initialPhoneOtpVerifiedSession = false,
                    phoneOtpSessionChecker = { true }
                )

                assertTrue(vm.isPhoneOtpVerifiedSession.value)
                assertTrue(vm.accessGateState.value is StudentAccessGateState.PasswordResetRequired)
                assertTrue(vm.catalogState.value.courses.isEmpty())

                var setupCompleted = false
                vm.changeStudentPassword(
                    currentPassword = null,
                    newPassword = "OtpNewPass77",
                    onReauthenticateWithToken = { Result.success(Unit) },
                    onSuccess = { setupCompleted = true }
                )

                assertTrue(setupCompleted)
                assertFalse(vm.isPhoneOtpVerifiedSession.value)
                assertTrue(vm.accessGateState.value is StudentAccessGateState.ApprovedActive)
                assertEquals("OtpNewPass77", backend.expectedPassword)
                val preservedLessons = repository.observeCompletedLessonIds(testUserId).first()
                assertTrue(preservedLessons.contains("lesson_existing_1"))
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `newly self-registered Phone OTP student receives immediate ApprovedActive dashboard access`() {
        val dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            runTest(dispatcher) {
                val newPhoneUid = "uid_open_phone_student_1"
                val cloudSync = FakeCloudSyncGateway().apply {
                    profileFlow.value = UserProfile(
                        id = newPhoneUid,
                        userId = newPhoneUid,
                        studentId = "FS-MOB-K9P4M2X7",
                        displayName = "Student 0099",
                        mobileNumber = "+919000000099",
                        courseTitle = "Fire & Safety Training",
                        batchLabel = "Open Enrollment",
                        approvalStatus = "APPROVED",
                        accountStatus = "ACTIVE",
                        passwordResetRequired = false
                    )
                    courses = listOf(sampleCourse())
                    mockTests = listOf(sampleTest())
                }
                val backend = FakeBackendFunctionsGateway(newPhoneUid, cloudSync)
                val loginRes = backend.authenticateStudentWithPhone().getOrThrow()
                assertFalse(loginRes.passwordResetRequired)
                assertEquals(ApprovalStatus.APPROVED, loginRes.approvalStatus)
                assertEquals(AccountStatus.ACTIVE, loginRes.accountStatus)

                val vm = AppViewModel(
                    repository = repository,
                    currentUserId = loginRes.userId,
                    initialStudent = StudentAccount(
                        studentId = loginRes.studentId,
                        userUid = loginRes.userId,
                        name = loginRes.displayName
                    ),
                    firestoreSync = cloudSync,
                    backendFunctions = backend
                )

                val gate = vm.accessGateState.value
                assertTrue(gate is StudentAccessGateState.ApprovedActive)
                assertEquals("FS-MOB-K9P4M2X7", (gate as StudentAccessGateState.ApprovedActive).student.studentId)
                assertEquals("+919000000099", gate.student.mobileNumber)
                assertEquals(1, vm.catalogState.value.courses.size)
                assertEquals(1, vm.catalogState.value.mockTests.size)
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `sign-out and subsequent automatic session restoration`() {
        val dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            runTest(dispatcher) {
                val cloudSync = FakeCloudSyncGateway().apply {
                    profileFlow.value = UserProfile(
                        id = testUserId,
                        userId = testUserId,
                        studentId = "FS-2026-030",
                        displayName = "Aarav Sharma",
                        approvalStatus = "APPROVED",
                        accountStatus = "ACTIVE",
                        passwordResetRequired = false
                    )
                    courses = listOf(sampleCourse())
                }
                val backend = FakeBackendFunctionsGateway(testUserId, cloudSync)
                val student = StudentAccount(studentId = "FS-2026-030", userUid = testUserId, name = "Aarav Sharma")

                val vm1 = AppViewModel(
                    repository = repository,
                    currentUserId = testUserId,
                    initialStudent = student,
                    firestoreSync = cloudSync,
                    backendFunctions = backend
                )

                assertTrue(vm1.accessGateState.value is StudentAccessGateState.ApprovedActive)

                // Sign-out cleans up sessions and cancels background sync jobs
                vm1.clearSessionBeforeSignOut()

                // Next app launch restores session with cloud profile
                val vm2 = AppViewModel(
                    repository = repository,
                    currentUserId = testUserId,
                    initialStudent = student,
                    firestoreSync = cloudSync,
                    backendFunctions = backend
                )

                assertTrue(vm2.accessGateState.value is StudentAccessGateState.ApprovedActive)
                assertEquals(1, vm2.catalogState.value.courses.size)
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `cross-student data isolation ensures user progress is strictly isolated`() {
        val dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            runTest(dispatcher) {
                val userA = "student_alpha_1"
                val userB = "student_beta_2"

                val cloudSyncA = FakeCloudSyncGateway().apply {
                    profileFlow.value = UserProfile(
                        id = userA,
                        userId = userA,
                        studentId = "FS-A-001",
                        displayName = "Student Alpha",
                        approvalStatus = "APPROVED",
                        accountStatus = "ACTIVE"
                    )
                    courses = listOf(sampleCourse())
                }
                val backendA = FakeBackendFunctionsGateway(userA, cloudSyncA)
                val vmA = AppViewModel(
                    repository = repository,
                    currentUserId = userA,
                    initialStudent = StudentAccount("FS-A-001", userUid = userA, name = "Student Alpha"),
                    firestoreSync = cloudSyncA,
                    backendFunctions = backendA
                )

                assertTrue(vmA.accessGateState.value is StudentAccessGateState.ApprovedActive)

                // Student A marks a lesson complete
                vmA.toggleLessonCompletion("lesson_fire_basics", "course_fire_101", true)
                val completedA = repository.observeCompletedLessonIds(userA).first()
                assertTrue(completedA.contains("lesson_fire_basics"))

                // Student B logs in on same device
                val cloudSyncB = FakeCloudSyncGateway().apply {
                    profileFlow.value = UserProfile(
                        id = userB,
                        userId = userB,
                        studentId = "FS-B-002",
                        displayName = "Student Beta",
                        approvalStatus = "APPROVED",
                        accountStatus = "ACTIVE"
                    )
                    courses = listOf(sampleCourse())
                }
                val backendB = FakeBackendFunctionsGateway(userB, cloudSyncB)
                val vmB = AppViewModel(
                    repository = repository,
                    currentUserId = userB,
                    initialStudent = StudentAccount("FS-B-002", userUid = userB, name = "Student Beta"),
                    firestoreSync = cloudSyncB,
                    backendFunctions = backendB
                )

                assertTrue(vmB.accessGateState.value is StudentAccessGateState.ApprovedActive)

                // Student B's completed lessons set must be empty (isolated from Student A)
                val completedB = repository.observeCompletedLessonIds(userB).first()
                assertTrue(completedB.isEmpty())
                assertFalse(completedB.contains("lesson_fire_basics"))

                // Verify remote merged lessons are also strictly isolated by studentId
                repository.mergeRemoteLessons(
                    userA,
                    listOf(
                        RemoteLessonProgress(
                            id = "lp_hydrant",
                            userId = userA,
                            lessonId = "lesson_fire_hydrant",
                            courseId = "course_fire_101",
                            completed = true,
                            completedAtMillis = System.currentTimeMillis()
                        )
                    )
                )
                val fullLessonsA = repository.observeCompletedLessonIds(userA).first()
                assertEquals(2, fullLessonsA.size)
                assertTrue(fullLessonsA.contains("lesson_fire_hydrant"))

                val fullLessonsB = repository.observeCompletedLessonIds(userB).first()
                assertEquals(0, fullLessonsB.size)
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `server exam start, resume deadline preservation, lock, submit, and reopen persistence`() {
        val dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            runTest(dispatcher) {
                val test = sampleTest()
                val keys = listOf(1, 2, 0, 3, 1)
                val cloudSync = FakeCloudSyncGateway().apply {
                    profileFlow.value = UserProfile(
                        id = testUserId,
                        userId = testUserId,
                        displayName = "Aarav",
                        approvalStatus = "APPROVED",
                        accountStatus = "ACTIVE"
                    )
                    mockTests = listOf(test)
                }
                val backend = FakeBackendFunctionsGateway(testUserId, cloudSync).apply {
                    seedServerTest(test, keys)
                }
                val vm = AppViewModel(
                    repository = repository,
                    currentUserId = testUserId,
                    initialStudent = StudentAccount(testUserId, "Aarav"),
                    firestoreSync = cloudSync,
                    backendFunctions = backend
                )

                var firstAttemptId = ""
                vm.startNewMockTest(test.id) { firstAttemptId = it }
                assertTrue(firstAttemptId.isNotBlank())
                val cachedStart = repository.getAttemptSnapshot(firstAttemptId, testUserId)!!
                val originalDeadline = cachedStart.deadlineAtMillis
                assertTrue(originalDeadline > cachedStart.startedAtMillis)
                assertEquals(5, cachedStart.questions.size)

                // Advance clock and resume: server returns same attemptId and deadlineAtMillis
                backend.nowMillis += 120_000L
                var resumedAttemptId = ""
                vm.resumeAttempt(firstAttemptId, test.id) { resumedAttemptId = it }
                assertEquals(firstAttemptId, resumedAttemptId)
                val afterResume = repository.getAttemptSnapshot(firstAttemptId, testUserId)!!
                assertEquals(originalDeadline, afterResume.deadlineAtMillis)

                // Select and lock Q0..Q2 correctly, Q3 incorrectly, leave Q4 unselected
                for (qIdx in 0..2) {
                    vm.selectAnswerOption(firstAttemptId, qIdx, keys[qIdx])
                    vm.confirmAndLockAnswer(firstAttemptId, qIdx)
                }
                val wrong3 = (keys[3] + 1) % 4
                vm.selectAnswerOption(firstAttemptId, 3, wrong3)
                vm.confirmAndLockAnswer(firstAttemptId, 3)

                var submittedAttemptId = ""
                vm.submitMockTest(firstAttemptId) { submittedAttemptId = it }
                assertEquals(firstAttemptId, submittedAttemptId)

                // Reopen repository from DAO and verify server-graded values & feedback persist
                val reopenedRepo = LearningRepository(dao)
                val finalized = reopenedRepo.observeAttempt(firstAttemptId, testUserId).first()!!
                assertEquals(AttemptStatus.COMPLETED, finalized.status)
                assertTrue(finalized.isServerConfirmed)
                assertEquals(3, finalized.correctCount)
                assertEquals(1, finalized.incorrectCount)
                assertEquals(1, finalized.unansweredCount)
                assertEquals(60, finalized.scorePercent)
                assertTrue(finalized.passed)
                assertEquals(5, finalized.gradedFeedback.size)
                assertEquals(keys[0], finalized.gradedFeedback[0].correctOptionIndex)

                // Post-submit mutation must fail
                assertFalse(reopenedRepo.updateLocalOptionSelection(firstAttemptId, testUserId, 4, 0))
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `offline start uses cached attempt and UNAVAILABLE or DEADLINE_EXCEEDED submit never fabricates scores`() {
        val dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            runTest(dispatcher) {
                val test = sampleTest()
                val keys = listOf(0, 1, 2, 3, 0)
                val cloudSync = FakeCloudSyncGateway().apply {
                    profileFlow.value = UserProfile(
                        id = testUserId,
                        userId = testUserId,
                        displayName = "Aarav",
                        approvalStatus = "APPROVED",
                        accountStatus = "ACTIVE"
                    )
                    mockTests = listOf(test)
                }
                val backend = FakeBackendFunctionsGateway(testUserId, cloudSync).apply {
                    seedServerTest(test, keys)
                }
                val vm = AppViewModel(
                    repository = repository,
                    currentUserId = testUserId,
                    initialStudent = StudentAccount(testUserId, "Aarav"),
                    firestoreSync = cloudSync,
                    backendFunctions = backend
                )

                var attemptId = ""
                vm.startNewMockTest(test.id) { attemptId = it }

                // Simulate going offline: startNewMockTest opens cached unexpired questions with notice
                backend.nextStartError = BackendCallException(
                    BackendErrorReason.UNAVAILABLE,
                    "Connection unavailable."
                )
                var offlineResumedId = ""
                vm.startNewMockTest(test.id) { offlineResumedId = it }
                assertEquals(attemptId, offlineResumedId)
                assertTrue(vm.examActionError.value?.contains("Offline mode", ignoreCase = true) == true)

                // Submitting while offline must NOT complete or fabricate a score
                backend.nextSubmitError = BackendCallException(
                    BackendErrorReason.UNAVAILABLE,
                    "Connection unavailable."
                )
                var callbackFired = false
                vm.submitMockTest(attemptId) { callbackFired = true }
                assertFalse(callbackFired)
                val afterOfflineSubmit = repository.getAttemptSnapshot(attemptId, testUserId)!!
                assertEquals(AttemptStatus.IN_PROGRESS, afterOfflineSubmit.status)
                assertEquals(0, afterOfflineSubmit.scorePercent)

                // Deadline exceeded must NOT fabricate a score either
                backend.nextSubmitError = BackendCallException(
                    BackendErrorReason.DEADLINE_EXCEEDED,
                    "This exam attempt has expired."
                )
                vm.submitMockTest(attemptId) { callbackFired = true }
                assertFalse(callbackFired)
                assertTrue(vm.examActionError.value?.contains("expired", ignoreCase = true) == true)
                val afterExpired = repository.getAttemptSnapshot(attemptId, testUserId)!!
                assertEquals(AttemptStatus.IN_PROGRESS, afterExpired.status)
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `legacy Room v3 completed attempt loads intact without questionsJson or gradedFeedbackJson`() = runTest {
        dao.insertAttempt(
            TestAttemptEntity(
                attemptId = "legacy_v3_att_1",
                studentId = testUserId,
                testId = "legacy_test_1",
                testName = "Legacy Fire Drill",
                testMode = "EXAM",
                startedAtMillis = 1_700_000_000_000L,
                deadlineAtMillis = 0L,
                submittedAtMillis = 1_700_000_600_000L,
                totalQuestions = 5,
                passingScore = 3,
                correctCount = 4,
                incorrectCount = 1,
                unansweredCount = 0,
                scorePercent = 80,
                passed = true,
                status = "COMPLETED",
                currentQuestionIndex = 4,
                isServerConfirmed = false,
                questionsJson = null,
                gradedFeedbackJson = null
            )
        )
        val completed = repository.observeCompletedAttempts(testUserId).first()
        assertEquals(1, completed.size)
        val legacy = completed.first()
        assertEquals("legacy_v3_att_1", legacy.attemptId)
        assertFalse(legacy.isServerConfirmed)
        assertTrue(legacy.questions.isEmpty())
        assertTrue(legacy.gradedFeedback.isEmpty())
        assertEquals(80, legacy.scorePercent)
        assertTrue(legacy.passed)
    }

    @Test
    fun `attempt cannot be observed, modified, locked, or finalized using another student id`() = runTest {
        val test = sampleTest()
        val backend = FakeBackendFunctionsGateway(testUserId).apply {
            seedServerTest(test, listOf(0, 1, 2, 3, 0))
        }
        val started = backend.startTestAttempt(test.id).getOrThrow()
        repository.cacheServerStartedAttempt(testUserId, started.attempt, started.questions)
        val attemptId = started.attemptId

        // Repository cross-student barriers
        assertNull(repository.observeAttempt(attemptId, otherUserId).first())
        assertNull(repository.getAttemptSnapshot(attemptId, otherUserId))
        assertFalse(repository.updateLocalOptionSelection(attemptId, otherUserId, 0, 1))
        assertFalse(repository.applyServerLockedAnswer(attemptId, otherUserId, 0, 1, 100L))
        repository.setCurrentQuestionIndex(attemptId, otherUserId, 3)

        // Direct DAO cross-student barriers
        assertEquals(1, dao.updateUnconfirmedSelection(attemptId, testUserId, 0, 2))
        assertEquals(0, dao.updateUnconfirmedSelection(attemptId, otherUserId, 0, 1))
        assertEquals(0, dao.lockAnswer(attemptId, otherUserId, 0, 999_999L))
        assertEquals(0, dao.setLockedOptionFromServer(attemptId, otherUserId, 0, 1, 999_999L))
        assertEquals(
            0,
            dao.finalizeAttempt(
                attemptId = attemptId,
                studentId = otherUserId,
                submittedAtMillis = 999_999L,
                passingScore = 3,
                correctCount = 5,
                incorrectCount = 0,
                unansweredCount = 0,
                scorePercent = 100,
                passed = true,
                isServerConfirmed = true,
                gradedFeedbackJson = null
            )
        )
        assertEquals(
            0,
            dao.finalizeAttemptAndLock(
                attemptId = attemptId,
                studentId = otherUserId,
                isExamMode = true,
                submittedAtMillis = 999_999L,
                passingScore = 3,
                correctCount = 5,
                incorrectCount = 0,
                unansweredCount = 0,
                scorePercent = 100,
                passed = true,
                isServerConfirmed = true,
                gradedFeedbackJson = null
            )
        )

        val ownerAttempt = dao.getAttemptById(attemptId, testUserId)!!
        assertEquals("IN_PROGRESS", ownerAttempt.attempt.status)
        assertEquals(0, ownerAttempt.attempt.currentQuestionIndex)
        assertEquals(2, ownerAttempt.answers.first { it.questionIndex == 0 }.selectedOptionIndex)
        assertFalse(ownerAttempt.answers.first { it.questionIndex == 0 }.isLocked)
    }

    @Test
    fun `remote sync merge imports server lessons and attempts and protects completed attempts from stale downgrade`() = runTest {
        val course = sampleCourse()
        val lesson = course.lessons.first()
        repository.mergeRemoteLessons(
            studentId = testUserId,
            remoteLessons = listOf(
                RemoteLessonProgress(
                    id = lesson.id,
                    userId = testUserId,
                    lessonId = lesson.id,
                    courseId = lesson.courseId,
                    completed = true,
                    completedAtMillis = 123_456L
                )
            )
        )
        assertTrue(lesson.id in repository.observeCompletedLessonIds(testUserId).first())

        val completedRemote = RemoteTestAttempt(
            id = "att_remote_1",
            attemptId = "att_remote_1",
            userId = testUserId,
            testId = "test_safety_exam",
            testName = "Fire Safety Assessment",
            testMode = "EXAM",
            startedAtMillis = 1_000L,
            deadlineAtMillis = 901_000L,
            submittedAtMillis = 500_000L,
            totalQuestions = 5,
            passingScore = 3,
            correctCount = 4,
            incorrectCount = 1,
            unansweredCount = 0,
            scorePercent = 80,
            passed = true,
            status = "COMPLETED",
            currentQuestionIndex = 4,
            answers = listOf(
                RemoteAttemptAnswer(questionIndex = 0, questionId = "q_0", selectedOptionIndex = 1, locked = true)
            ),
            gradedFeedback = listOf(
                RemoteGradedFeedback(
                    questionIndex = 0,
                    questionId = "q_0",
                    selectedOptionIndex = 1,
                    correctOptionIndex = 1,
                    isCorrect = true,
                    explanation = "Correct."
                )
            )
        )
        repository.mergeRemoteAttempts(testUserId, listOf(completedRemote))

        // Attempt to merge stale IN_PROGRESS snapshot must NOT downgrade COMPLETED attempt
        repository.mergeRemoteAttempts(
            testUserId,
            listOf(
                completedRemote.copy(
                    status = "IN_PROGRESS",
                    correctCount = 0,
                    scorePercent = 0,
                    passed = false
                )
            )
        )
        val preserved = repository.observeAttempt("att_remote_1", testUserId).first()!!
        assertEquals(AttemptStatus.COMPLETED, preserved.status)
        assertEquals(80, preserved.scorePercent)
        assertEquals(1, preserved.gradedFeedback.size)
        assertEquals(901_000L, preserved.deadlineAtMillis)
    }

    @Test
    fun `analytics handles empty catalog and computes populated course streak and badges`() = runTest {
        val emptyAnalytics = AnalyticsCalculator.compute(
            completedLessons = emptyList(),
            completedAttempts = emptyList(),
            courses = emptyList()
        )
        assertEquals(0, emptyAnalytics.totalCoursesCount)
        assertEquals(0, emptyAnalytics.totalLessonsAvailable)
        assertEquals(0, emptyAnalytics.overallProgressPercent)

        val now = 1_764_000_000_000L
        val oneDayMs = 86_400_000L
        val course = sampleCourse()
        val lessons = course.lessons.mapIndexed { idx, item ->
            LessonProgressEntity(
                studentId = testUserId,
                lessonId = item.id,
                courseId = item.courseId,
                isCompleted = true,
                completedAtMillis = if (idx == 0) now - oneDayMs else now
            )
        }
        val completedAttempt = TestAttemptWithAnswers(
            attemptId = "att_analytics",
            studentId = testUserId,
            testId = "test_safety_exam",
            testName = "Fire Safety Assessment",
            testMode = TestMode.EXAM,
            startedAtMillis = now - 60_000L,
            deadlineAtMillis = now + 840_000L,
            submittedAtMillis = now,
            totalQuestions = 5,
            passingScore = 3,
            correctCount = 4,
            incorrectCount = 1,
            unansweredCount = 0,
            scorePercent = 80,
            passed = true,
            status = AttemptStatus.COMPLETED,
            currentQuestionIndex = 4,
            answers = emptyList(),
            isServerConfirmed = true
        )

        val populated = AnalyticsCalculator.compute(
            completedLessons = lessons,
            completedAttempts = listOf(completedAttempt),
            courses = listOf(course),
            nowMillis = now
        )
        assertEquals(course.lessons.size, populated.totalLessonsCompleted)
        assertEquals(1, populated.completedCoursesCount)
        assertEquals(2, populated.currentStreakDays)
        assertEquals(80, populated.averageTestScorePercent)
        assertEquals(1, populated.passedTestsCount)
        assertTrue(populated.achievements.all { it.unlocked })
        assertEquals(7, populated.weeklyDays.size)
        assertEquals(course.lessons.size + 1, populated.weeklyTotalActivities)
    }

    @Test
    fun `firestore error log json strips UIDs and emails while retaining technical info`() {
        val rawUid = "secretUid123456"
        val rawEmail = "student.private@example.com"
        val payload = buildFirestoreErrorLogJson(
            exception = IllegalStateException("Denied for $rawEmail at users/$rawUid/test_attempts/att_1"),
            operationType = OperationType.WRITE,
            path = "users/$rawUid/test_attempts/att_1",
            isAuthenticated = true
        )

        assertFalse(payload.contains(rawUid))
        assertFalse(payload.contains(rawEmail))
        assertFalse(payload.contains("authInfo"))
        assertTrue(payload.contains("users/[redacted]/test_attempts/att_1"))
        assertTrue(payload.contains("\"operationType\":\"write\""))
        assertTrue(payload.contains("\"isAuthenticated\":true"))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `personal notes save and delete work when approved and stay blocked when not approved`() {
        val dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            runTest(dispatcher) {
                val cloudSync = FakeCloudSyncGateway().apply {
                    profileFlow.value = UserProfile(
                        id = testUserId,
                        userId = testUserId,
                        displayName = "Aarav",
                        approvalStatus = "REJECTED",
                        accountStatus = "ACTIVE",
                        rejectionReason = "Pending document verification"
                    )
                }
                val backend = FakeBackendFunctionsGateway(testUserId, cloudSync)
                val vm = AppViewModel(
                    repository = repository,
                    currentUserId = testUserId,
                    initialStudent = StudentAccount(testUserId, "Aarav"),
                    firestoreSync = cloudSync,
                    backendFunctions = backend
                )

                // Blocked while not approved
                vm.savePersonalNote(title = "Blocked", content = "Should not save")
                assertEquals(0, cloudSync.savedNoteCalls)

                // Approve -> allowed
                cloudSync.profileFlow.value = cloudSync.profileFlow.value!!.copy(
                    approvalStatus = "APPROVED",
                    accountStatus = "ACTIVE",
                    rejectionReason = null
                )
                var savedOk = false
                vm.savePersonalNote(
                    courseId = "course_fire_101",
                    lessonId = "lesson_1",
                    title = "Class A Fires",
                    content = "Cool with water."
                ) { savedOk = it }
                assertTrue(savedOk)
                assertEquals(1, cloudSync.savedNoteCalls)
                val noteId = cloudSync.notesFlow.value.single().id

                vm.deletePersonalNote(noteId)
                assertEquals(listOf(noteId), cloudSync.deletedNoteIds)
                assertTrue(cloudSync.notesFlow.value.isEmpty())
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `production media fields, negative marking defaults, and formatMarksLabel behave cleanly`() {
        val remoteCourse = RemoteCourse()
        assertNull(remoteCourse.thumbnailStoragePath)
        assertNull(remoteCourse.thumbnailUrl)

        val remoteLesson = RemoteCourseLesson()
        assertEquals("", remoteLesson.description)
        assertNull(remoteLesson.videoExternalUrl)

        val remoteTest = RemoteMockTest()
        assertEquals(0.0, remoteTest.negativeMarking, 0.0001)

        val course = sampleCourse().copy(
            thumbnailStoragePath = "courses/course_fire_101/thumb.jpg",
            thumbnailUrl = "https://cdn.example.org/thumb.jpg"
        )
        assertEquals("courses/course_fire_101/thumb.jpg", course.thumbnailStoragePath)
        assertEquals("https://cdn.example.org/thumb.jpg", course.thumbnailUrl)

        val lesson = course.lessons.first().copy(
            description = "Covers fuel, heat, oxygen, and chemical chain reaction.",
            videoExternalUrl = "https://cdn.example.org/fire_tetrahedron.mp4"
        )
        assertEquals("Covers fuel, heat, oxygen, and chemical chain reaction.", lesson.description)
        assertEquals("https://cdn.example.org/fire_tetrahedron.mp4", lesson.videoExternalUrl)

        assertEquals("0", formatMarksLabel(0.0))
        assertEquals("2", formatMarksLabel(2.0))
        assertEquals("0.25", formatMarksLabel(0.25))
        assertEquals("3.5", formatMarksLabel(3.50))
    }

    @Test
    fun `server submitted marks breakdown and negative deductions propagate across submit and remote merge`() = runTest {
        val test = sampleTest(id = "test_neg_1").copy(negativeMarking = 0.25)
        val backend = FakeBackendFunctionsGateway(testUserId).apply {
            seedServerTest(test, listOf(0, 1, 2, 3, 0))
        }
        val started = backend.startTestAttempt(test.id).getOrThrow()
        repository.cacheServerStartedAttempt(testUserId, started.attempt, started.questions)

        val submitResult = SubmitTestAttemptResult(
            attemptId = started.attemptId,
            status = AttemptStatus.COMPLETED,
            submittedAtMillis = started.attempt.startedAtMillis + 45_000L,
            totalQuestions = 5,
            passingScore = 3,
            correctCount = 3,
            incorrectCount = 2,
            unansweredCount = 0,
            scorePercent = 50,
            passed = false,
            earnedMarks = 2.5,
            maxMarks = 5.0,
            negativeMarksDeducted = 0.5,
            gradedFeedback = listOf(
                GradedQuestionFeedback(0, "q_0", 0, 0, true, "Correct"),
                GradedQuestionFeedback(1, "q_1", 1, 1, true, "Correct"),
                GradedQuestionFeedback(2, "q_2", 2, 2, true, "Correct"),
                GradedQuestionFeedback(3, "q_3", 0, 3, false, "Incorrect"),
                GradedQuestionFeedback(4, "q_4", 1, 0, false, "Incorrect")
            )
        )

        val applied = repository.applyServerSubmittedResult(testUserId, submitResult)!!
        assertEquals(2.5, applied.earnedMarks!!, 0.0001)
        assertEquals(5.0, applied.maxMarks!!, 0.0001)
        assertEquals(0.5, applied.negativeMarksDeducted!!, 0.0001)
        assertEquals(50, applied.scorePercent)
        assertFalse(applied.passed)

        val remoteMergedAttempt = RemoteTestAttempt(
            id = "att_remote_marks_1",
            attemptId = "att_remote_marks_1",
            userId = testUserId,
            testId = test.id,
            testName = test.title,
            testMode = "EXAM",
            startedAtMillis = 1_764_000_000_000L,
            deadlineAtMillis = 1_764_000_900_000L,
            submittedAtMillis = 1_764_000_300_000L,
            totalQuestions = 5,
            passingScore = 3,
            correctCount = 4,
            incorrectCount = 1,
            unansweredCount = 0,
            scorePercent = 75,
            passed = true,
            earnedMarks = 3.75,
            maxMarks = 5.0,
            negativeMarksDeducted = 0.25,
            status = "COMPLETED",
            currentQuestionIndex = 4
        )
        repository.mergeRemoteAttempts(testUserId, listOf(remoteMergedAttempt))
        val observedRemote = repository.observeAttempt("att_remote_marks_1", testUserId).first()!!
        assertEquals(3.75, observedRemote.earnedMarks!!, 0.0001)
        assertEquals(5.0, observedRemote.maxMarks!!, 0.0001)
        assertEquals(0.25, observedRemote.negativeMarksDeducted!!, 0.0001)
    }

    @Test
    fun `phone verification error mapping explains Play Integrity and reCAPTCHA fallback failures cleanly`() {
        val missingIdentifierMsg = mapPhoneAuthErrorCodeOrMessage(
            errorCode = "ERROR_MISSING_CLIENT_IDENTIFIER",
            rawMessage = "Missing client identifier"
        )
        assertTrue(missingIdentifierMsg.contains("SHA-256"))
        assertTrue(missingIdentifierMsg.contains("Student ID"))

        val captchaFailedMsg = mapPhoneAuthErrorCodeOrMessage(
            errorCode = "ERROR_CAPTCHA_CHECK_FAILED",
            rawMessage = "reCAPTCHA check failed"
        )
        assertTrue(captchaFailedMsg.contains("reCAPTCHA"))
        assertTrue(captchaFailedMsg.contains("Student ID"))

        val canceledMsg = mapPhoneAuthErrorCodeOrMessage(
            errorCode = "ERROR_WEB_CONTEXT_CANCELED",
            rawMessage = "Canceled"
        )
        assertTrue(canceledMsg.contains("cancelled", ignoreCase = true))

        val integrityBindingMsg = mapPhoneVerificationException(
            IllegalStateException("Integrity API error (-9): Binding to the service in the Play Store has failed (CANNOT_BIND_TO_SERVICE).")
        )
        assertTrue(integrityBindingMsg.contains("Play Integrity"))
        assertTrue(integrityBindingMsg.contains("Student ID"))
    }
}

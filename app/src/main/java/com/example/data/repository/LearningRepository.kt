package com.example.data.repository

import com.example.data.local.AttemptAnswerEntity
import com.example.data.local.AttemptJsonCodec
import com.example.data.local.AttemptWithAnswersRow
import com.example.data.local.CachedHomeSnapshotEntity
import com.example.data.local.HomeCacheJsonCodec
import com.example.data.local.LearningDao
import com.example.data.local.LessonProgressEntity
import com.example.data.local.TestAttemptEntity
import com.example.data.model.AttemptAnswerRecord
import com.example.data.model.AttemptStatus
import com.example.data.model.DynamicCatalogState
import com.example.data.model.GradedQuestionFeedback
import com.example.data.model.MockQuestion
import com.example.data.model.MockTest
import com.example.data.model.StudentAccount
import com.example.data.model.TestAttemptWithAnswers
import com.example.data.model.TestMode
import com.example.data.remote.RemoteLessonProgress
import com.example.data.remote.RemoteTestAttempt
import com.example.data.remote.SubmitTestAttemptResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

private data class MarksBreakdown(
    val earnedMarks: Double?,
    val maxMarks: Double?,
    val negativeMarksDeducted: Double?
)

class LearningRepository(
    private val dao: LearningDao
) {
    private val marksBreakdownByAttempt = ConcurrentHashMap<String, MarksBreakdown>()

    fun observeCompletedLessonIds(studentId: String): Flow<Set<String>> {
        return dao.observeLessonProgress(studentId).map { rows ->
            rows.filter { it.isCompleted }.map { it.lessonId }.toSet()
        }
    }

    fun observeCompletedLessons(studentId: String): Flow<List<LessonProgressEntity>> {
        return dao.observeLessonProgress(studentId).map { rows ->
            rows.filter { it.isCompleted }
        }
    }

    suspend fun setLessonCompleted(
        studentId: String,
        lessonId: String,
        courseId: String,
        completed: Boolean,
        isSynced: Boolean = false
    ): LessonProgressEntity {
        val entity = LessonProgressEntity(
            studentId = studentId,
            lessonId = lessonId,
            courseId = courseId,
            isCompleted = completed,
            completedAtMillis = if (completed) System.currentTimeMillis() else 0L,
            isSynced = isSynced
        )
        dao.upsertLessonProgress(entity)
        return entity
    }

    suspend fun markLessonSynced(studentId: String, lessonId: String, isSynced: Boolean) {
        dao.updateLessonSyncStatus(studentId, lessonId, isSynced)
    }

    suspend fun mergeRemoteLessons(
        studentId: String,
        remoteLessons: List<RemoteLessonProgress>
    ) {
        for (remote in remoteLessons) {
            if (remote.lessonId.isBlank() || remote.courseId.isBlank()) continue
            dao.upsertLessonProgress(
                LessonProgressEntity(
                    studentId = studentId,
                    lessonId = remote.lessonId,
                    courseId = remote.courseId,
                    isCompleted = remote.completed,
                    completedAtMillis = remote.completedAtMillis.coerceAtLeast(0L),
                    isSynced = true
                )
            )
        }
    }

    suspend fun mergeRemoteAttempts(
        studentId: String,
        remoteAttempts: List<RemoteTestAttempt>
    ) {
        for (remote in remoteAttempts) {
            val attemptId = remote.attemptId.ifBlank { remote.id }.ifBlank { continue }
            if (remote.testId.isBlank() || remote.testName.isBlank() || remote.totalQuestions <= 0) {
                continue
            }
            val existingLocal = dao.getAttemptById(attemptId, studentId)
            val existingCompleted = existingLocal?.attempt?.status == AttemptStatus.COMPLETED.name
            val remoteCompleted = remote.status == AttemptStatus.COMPLETED.name

            // Preserve any existing terminal COMPLETED attempt unless incoming is server-completed upgrade
            if (existingCompleted && !remoteCompleted) {
                continue
            }

            val safeStatus = enumValues<AttemptStatus>()
                .firstOrNull { it.name == remote.status }
                ?: AttemptStatus.IN_PROGRESS
            val safeMode = resolveTestMode(remote.testMode)
            val feedback = remote.gradedFeedback.map { f ->
                GradedQuestionFeedback(
                    questionIndex = f.questionIndex,
                    questionId = f.questionId,
                    selectedOptionIndex = f.selectedOptionIndex,
                    correctOptionIndex = f.correctOptionIndex,
                    isCorrect = f.isCorrect,
                    explanation = f.explanation
                )
            }
            val preservedQuestionsJson = existingLocal?.attempt?.questionsJson
            val preservedDeadline = if (remote.deadlineAtMillis > 0L) {
                remote.deadlineAtMillis
            } else {
                existingLocal?.attempt?.deadlineAtMillis ?: 0L
            }
            val feedbackJson = if (feedback.isNotEmpty()) {
                AttemptJsonCodec.encodeGradedFeedback(feedback)
            } else {
                existingLocal?.attempt?.gradedFeedbackJson
            }

            val attemptEntity = TestAttemptEntity(
                attemptId = attemptId,
                studentId = studentId,
                testId = remote.testId,
                testName = remote.testName,
                testMode = safeMode.name,
                startedAtMillis = remote.startedAtMillis.coerceAtLeast(1L),
                deadlineAtMillis = preservedDeadline,
                submittedAtMillis = remote.submittedAtMillis,
                totalQuestions = remote.totalQuestions,
                passingScore = remote.passingScore.coerceIn(0, remote.totalQuestions),
                correctCount = remote.correctCount.coerceIn(0, remote.totalQuestions),
                incorrectCount = remote.incorrectCount.coerceIn(0, remote.totalQuestions),
                unansweredCount = remote.unansweredCount.coerceIn(0, remote.totalQuestions),
                scorePercent = remote.scorePercent.coerceIn(0, 100),
                passed = remote.passed,
                status = safeStatus.name,
                currentQuestionIndex = remote.currentQuestionIndex.coerceIn(
                    0,
                    (remote.totalQuestions - 1).coerceAtLeast(0)
                ),
                isServerConfirmed = true,
                questionsJson = preservedQuestionsJson,
                gradedFeedbackJson = feedbackJson
            )
            val answerEntities = remote.answers.map { ans ->
                AttemptAnswerEntity(
                    attemptId = attemptId,
                    questionIndex = ans.questionIndex,
                    questionId = ans.questionId,
                    selectedOptionIndex = ans.selectedOptionIndex,
                    isLocked = ans.locked,
                    lockedAtMillis = ans.lockedAtMillis
                )
            }
            if (remote.earnedMarks != null || remote.maxMarks != null || remote.negativeMarksDeducted != null) {
                marksBreakdownByAttempt[attemptId] = MarksBreakdown(
                    earnedMarks = remote.earnedMarks,
                    maxMarks = remote.maxMarks,
                    negativeMarksDeducted = remote.negativeMarksDeducted
                )
            }
            dao.mergeAttemptFromRemote(attemptEntity, answerEntities)
        }
    }

    /**
     * Caches an attempt started or resumed by the Cloud Functions backend.
     * Always honors server-provided startedAtMillis and deadlineAtMillis so resuming
     * never resets the countdown timer.
     */
    suspend fun cacheServerStartedAttempt(
        studentId: String,
        attempt: TestAttemptWithAnswers,
        questions: List<MockQuestion>
    ): TestAttemptWithAnswers? {
        val ownerId = attempt.studentId.ifBlank { studentId }
        if (ownerId != studentId) return null

        val existing = dao.getAttemptById(attempt.attemptId, studentId)
        val preservedDeadline = when {
            existing != null && existing.attempt.deadlineAtMillis > 0L ->
                existing.attempt.deadlineAtMillis
            else -> attempt.deadlineAtMillis
        }

        val questionsJson = AttemptJsonCodec.encodeQuestions(questions)
        val entity = TestAttemptEntity(
            attemptId = attempt.attemptId,
            studentId = studentId,
            testId = attempt.testId,
            testName = attempt.testName,
            testMode = attempt.testMode.name,
            startedAtMillis = existing?.attempt?.startedAtMillis ?: attempt.startedAtMillis,
            deadlineAtMillis = preservedDeadline,
            submittedAtMillis = attempt.submittedAtMillis,
            totalQuestions = attempt.totalQuestions.coerceAtLeast(1),
            passingScore = attempt.passingScore.coerceIn(0, attempt.totalQuestions.coerceAtLeast(1)),
            correctCount = attempt.correctCount,
            incorrectCount = attempt.incorrectCount,
            unansweredCount = attempt.unansweredCount,
            scorePercent = attempt.scorePercent,
            passed = attempt.passed,
            status = attempt.status.name,
            currentQuestionIndex = attempt.currentQuestionIndex,
            isServerConfirmed = true,
            questionsJson = questionsJson,
            gradedFeedbackJson = existing?.attempt?.gradedFeedbackJson
        )
        val answerEntities = attempt.answers.map { ans ->
            AttemptAnswerEntity(
                attemptId = attempt.attemptId,
                questionIndex = ans.questionIndex,
                questionId = ans.questionId,
                selectedOptionIndex = ans.selectedOptionIndex,
                isLocked = ans.isLocked,
                lockedAtMillis = ans.lockedAtMillis
            )
        }
        dao.mergeAttemptFromRemote(entity, answerEntities)
        return dao.getAttemptById(attempt.attemptId, studentId)?.toDomainOrNull()
    }

    fun observeCompletedAttempts(studentId: String): Flow<List<TestAttemptWithAnswers>> {
        return dao.observeCompletedAttempts(studentId).map { list ->
            list.mapNotNull { row -> row.toDomainOrNull() }
                .sortedByDescending { it.submittedAtMillis ?: it.startedAtMillis }
        }
    }

    fun observeInProgressAttempts(studentId: String): Flow<List<TestAttemptWithAnswers>> {
        return dao.observeInProgressAttempts(studentId).map { list ->
            list.mapNotNull { row -> row.toDomainOrNull() }
                .sortedByDescending { it.startedAtMillis }
        }
    }

    fun observeAttempt(attemptId: String, studentId: String): Flow<TestAttemptWithAnswers?> {
        return dao.observeAttemptById(attemptId, studentId).map { row -> row?.toDomainOrNull() }
    }

    suspend fun getAttemptSnapshot(attemptId: String, studentId: String): TestAttemptWithAnswers? {
        return dao.getAttemptById(attemptId, studentId)?.toDomainOrNull()
    }

    suspend fun updateLocalOptionSelection(
        attemptId: String,
        studentId: String,
        questionIndex: Int,
        optionIndex: Int
    ): Boolean {
        if (questionIndex < 0 || optionIndex < 0) return false
        val attemptRow = dao.getAttemptById(attemptId, studentId) ?: return false
        if (attemptRow.attempt.status != AttemptStatus.IN_PROGRESS.name) return false
        val cachedQuestions = AttemptJsonCodec.decodeQuestions(attemptRow.attempt.questionsJson)
        val question = cachedQuestions.firstOrNull { it.index == questionIndex }
        if (question != null && optionIndex !in question.options.indices) return false
        val existingAnswer = attemptRow.answers.firstOrNull { it.questionIndex == questionIndex }
            ?: return false
        if (existingAnswer.isLocked) return false
        return dao.updateUnconfirmedSelection(attemptId, studentId, questionIndex, optionIndex) > 0
    }

    suspend fun applyServerLockedAnswer(
        attemptId: String,
        studentId: String,
        questionIndex: Int,
        selectedOptionIndex: Int,
        lockedAtMillis: Long
    ): Boolean {
        val attemptRow = dao.getAttemptById(attemptId, studentId) ?: return false
        if (attemptRow.attempt.status != AttemptStatus.IN_PROGRESS.name) return false
        val mode = resolveTestMode(attemptRow.attempt.testMode)
        if (mode != TestMode.EXAM) return false
        return dao.setLockedOptionFromServer(
            attemptId = attemptId,
            studentId = studentId,
            questionIndex = questionIndex,
            selectedOptionIndex = selectedOptionIndex,
            lockedAtMillis = lockedAtMillis
        ) > 0
    }

    suspend fun startOrResumeGuestAttempt(
        studentId: String,
        test: MockTest,
        nowMillis: Long = System.currentTimeMillis()
    ): TestAttemptWithAnswers {
        val existingInProgress = dao.observeInProgressAttempts(studentId)
            .first()
            .mapNotNull { it.toDomainOrNull() }
            .firstOrNull { attempt ->
                attempt.testId == test.id &&
                    attempt.questions.isNotEmpty() &&
                    (attempt.deadlineAtMillis == 0L || attempt.deadlineAtMillis > nowMillis)
            }
        if (existingInProgress != null) {
            return existingInProgress
        }

        val questions = test.questions.sortedBy { it.index }
        val totalQuestions = questions.size.coerceAtLeast(1)
        val attemptId = "guest_${test.id}_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val deadlineAtMillis = nowMillis + test.estimatedMinutes.coerceAtLeast(1) * 60_000L
        val entity = TestAttemptEntity(
            attemptId = attemptId,
            studentId = studentId,
            testId = test.id,
            testName = test.title,
            testMode = test.mode.name,
            startedAtMillis = nowMillis,
            deadlineAtMillis = deadlineAtMillis,
            submittedAtMillis = null,
            totalQuestions = totalQuestions,
            passingScore = test.passingScore.coerceIn(0, totalQuestions),
            correctCount = 0,
            incorrectCount = 0,
            unansweredCount = totalQuestions,
            scorePercent = 0,
            passed = false,
            status = AttemptStatus.IN_PROGRESS.name,
            currentQuestionIndex = 0,
            isServerConfirmed = false,
            questionsJson = AttemptJsonCodec.encodeQuestions(questions),
            gradedFeedbackJson = null
        )
        val answerEntities = questions.map { q ->
            AttemptAnswerEntity(
                attemptId = attemptId,
                questionIndex = q.index,
                questionId = q.id,
                selectedOptionIndex = null,
                isLocked = false,
                lockedAtMillis = null
            )
        }
        dao.mergeAttemptFromRemote(entity, answerEntities)
        return dao.getAttemptById(attemptId, studentId)?.toDomainOrNull()
            ?: error("Unable to initialize local guest test attempt.")
    }

    suspend fun lockLocalAnswer(
        attemptId: String,
        studentId: String,
        questionIndex: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val attemptRow = dao.getAttemptById(attemptId, studentId) ?: return false
        if (attemptRow.attempt.status != AttemptStatus.IN_PROGRESS.name) return false
        if (resolveTestMode(attemptRow.attempt.testMode) != TestMode.EXAM) return false
        val answer = attemptRow.answers.firstOrNull { it.questionIndex == questionIndex } ?: return false
        if (answer.selectedOptionIndex == null || answer.isLocked) return false
        return dao.lockAnswer(
            attemptId = attemptId,
            studentId = studentId,
            questionIndex = questionIndex,
            lockedAtMillis = nowMillis
        ) > 0
    }

    suspend fun setCurrentQuestionIndex(attemptId: String, studentId: String, questionIndex: Int) {
        dao.updateCurrentQuestionIndex(attemptId, studentId, questionIndex.coerceAtLeast(0))
    }

    /**
     * Finalizes an attempt locally ONLY with authoritative server grading results returned by
     * submitTestAttempt. The client never grades or fabricates scores on its own.
     */
    suspend fun applyServerSubmittedResult(
        studentId: String,
        result: SubmitTestAttemptResult
    ): TestAttemptWithAnswers? {
        val existing = dao.getAttemptById(result.attemptId, studentId) ?: return null
        val isExamMode = resolveTestMode(existing.attempt.testMode) == TestMode.EXAM
        val feedbackJson = if (result.gradedFeedback.isNotEmpty()) {
            AttemptJsonCodec.encodeGradedFeedback(result.gradedFeedback)
        } else {
            existing.attempt.gradedFeedbackJson
        }
        dao.finalizeAttemptAndLock(
            attemptId = result.attemptId,
            studentId = studentId,
            isExamMode = isExamMode,
            submittedAtMillis = result.submittedAtMillis,
            passingScore = result.passingScore.coerceIn(0, result.totalQuestions.coerceAtLeast(1)),
            correctCount = result.correctCount.coerceIn(0, result.totalQuestions),
            incorrectCount = result.incorrectCount.coerceIn(0, result.totalQuestions),
            unansweredCount = result.unansweredCount.coerceIn(0, result.totalQuestions),
            scorePercent = result.scorePercent.coerceIn(0, 100),
            passed = result.passed,
            isServerConfirmed = true,
            gradedFeedbackJson = feedbackJson
        )
        if (result.earnedMarks != null || result.maxMarks != null || result.negativeMarksDeducted != null) {
            marksBreakdownByAttempt[result.attemptId] = MarksBreakdown(
                earnedMarks = result.earnedMarks,
                maxMarks = result.maxMarks,
                negativeMarksDeducted = result.negativeMarksDeducted
            )
        }
        return dao.getAttemptById(result.attemptId, studentId)?.toDomainOrNull()
    }

    private fun AttemptWithAnswersRow.toDomainOrNull(): TestAttemptWithAnswers? {
        if (attempt.attemptId.isBlank() ||
            attempt.studentId.isBlank() ||
            attempt.testId.isBlank() ||
            attempt.testName.isBlank() ||
            attempt.totalQuestions <= 0
        ) {
            return null
        }

        val statusEnum = enumValues<AttemptStatus>()
            .firstOrNull { it.name == attempt.status }
            ?: return null

        val sortedAnswers = answers
            .sortedBy { it.questionIndex }
            .map { row ->
                AttemptAnswerRecord(
                    attemptId = row.attemptId,
                    questionIndex = row.questionIndex,
                    questionId = row.questionId,
                    selectedOptionIndex = row.selectedOptionIndex,
                    isLocked = row.isLocked,
                    lockedAtMillis = row.lockedAtMillis
                )
            }

        val total = attempt.totalQuestions
        val safeCorrect = attempt.correctCount.coerceIn(0, total)
        val remaining = (total - safeCorrect).coerceAtLeast(0)
        val safeInc = attempt.incorrectCount.coerceIn(0, remaining)
        val safeUnans = (remaining - safeInc).coerceAtLeast(0)
        val safeScorePercent = attempt.scorePercent.coerceIn(0, 100)
        val resolvedPassingScore = attempt.passingScore.coerceIn(0, total)
        val testMode = resolveTestMode(attempt.testMode)

        val breakdown = marksBreakdownByAttempt[attempt.attemptId]
        return TestAttemptWithAnswers(
            attemptId = attempt.attemptId,
            studentId = attempt.studentId,
            testId = attempt.testId,
            testName = attempt.testName,
            testMode = testMode,
            startedAtMillis = attempt.startedAtMillis,
            deadlineAtMillis = attempt.deadlineAtMillis,
            submittedAtMillis = attempt.submittedAtMillis
                ?: if (statusEnum == AttemptStatus.COMPLETED) attempt.startedAtMillis else null,
            totalQuestions = total,
            passingScore = resolvedPassingScore,
            correctCount = safeCorrect,
            incorrectCount = safeInc,
            unansweredCount = safeUnans,
            scorePercent = safeScorePercent,
            passed = attempt.passed,
            earnedMarks = breakdown?.earnedMarks,
            maxMarks = breakdown?.maxMarks,
            negativeMarksDeducted = breakdown?.negativeMarksDeducted,
            status = statusEnum,
            currentQuestionIndex = attempt.currentQuestionIndex.coerceIn(0, (total - 1).coerceAtLeast(0)),
            answers = sortedAnswers,
            isServerConfirmed = attempt.isServerConfirmed,
            questions = AttemptJsonCodec.decodeQuestions(attempt.questionsJson),
            gradedFeedback = AttemptJsonCodec.decodeGradedFeedback(attempt.gradedFeedbackJson)
        )
    }

    private fun resolveTestMode(rawMode: String): TestMode {
        return enumValues<TestMode>().firstOrNull { it.name == rawMode } ?: TestMode.EXAM
    }

    suspend fun loadCachedHomeSnapshot(studentId: String): Pair<StudentAccount?, DynamicCatalogState?> {
        if (studentId.isBlank()) return null to null
        val row = runCatching { dao.getHomeSnapshot(studentId) }.getOrNull() ?: return null to null
        val student = HomeCacheJsonCodec.decodeStudent(row.profileJson)
        val catalog = HomeCacheJsonCodec.decodeCatalog(row.catalogJson)
        return student to catalog
    }

    suspend fun saveCachedHomeSnapshot(
        studentId: String,
        student: StudentAccount? = null,
        catalog: DynamicCatalogState? = null
    ) {
        if (studentId.isBlank()) return
        runCatching {
            val existing = dao.getHomeSnapshot(studentId)
            val profileJson = student?.let { HomeCacheJsonCodec.encodeStudent(it) } ?: existing?.profileJson
            val catalogJson = catalog?.let { HomeCacheJsonCodec.encodeCatalog(it) } ?: existing?.catalogJson
            dao.upsertHomeSnapshot(
                CachedHomeSnapshotEntity(
                    studentId = studentId,
                    profileJson = profileJson,
                    catalogJson = catalogJson,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun clearCachedHomeSnapshot(studentId: String) {
        if (studentId.isBlank()) return
        runCatching { dao.deleteHomeSnapshot(studentId) }
    }
}

package com.example.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class AttemptWithAnswersRow(
    @Embedded val attempt: TestAttemptEntity,
    @Relation(
        parentColumn = "attemptId",
        entityColumn = "attemptId"
    )
    val answers: List<AttemptAnswerEntity>
)

@Dao
interface LearningDao {

    @Query("SELECT * FROM lesson_progress WHERE studentId = :studentId")
    fun observeLessonProgress(studentId: String): Flow<List<LessonProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLessonProgress(entity: LessonProgressEntity)

    @Query(
        "UPDATE lesson_progress SET isSynced = :isSynced " +
            "WHERE studentId = :studentId AND lessonId = :lessonId"
    )
    suspend fun updateLessonSyncStatus(studentId: String, lessonId: String, isSynced: Boolean)

    @Transaction
    @Query("SELECT * FROM test_attempts WHERE studentId = :studentId AND status = 'COMPLETED' ORDER BY submittedAtMillis DESC, startedAtMillis DESC")
    fun observeCompletedAttempts(studentId: String): Flow<List<AttemptWithAnswersRow>>

    @Transaction
    @Query("SELECT * FROM test_attempts WHERE studentId = :studentId AND status = 'IN_PROGRESS' ORDER BY startedAtMillis DESC")
    fun observeInProgressAttempts(studentId: String): Flow<List<AttemptWithAnswersRow>>

    @Transaction
    @Query("SELECT * FROM test_attempts WHERE attemptId = :attemptId AND studentId = :studentId LIMIT 1")
    fun observeAttemptById(attemptId: String, studentId: String): Flow<AttemptWithAnswersRow?>

    @Transaction
    @Query("SELECT * FROM test_attempts WHERE attemptId = :attemptId AND studentId = :studentId LIMIT 1")
    suspend fun getAttemptById(attemptId: String, studentId: String): AttemptWithAnswersRow?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAttempt(attempt: TestAttemptEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAnswers(answers: List<AttemptAnswerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttemptFromRemote(attempt: TestAttemptEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAnswersFromRemote(answers: List<AttemptAnswerEntity>)

    @Transaction
    suspend fun createAttemptWithAnswers(
        attempt: TestAttemptEntity,
        answers: List<AttemptAnswerEntity>
    ) {
        insertAttempt(attempt)
        insertAnswers(answers)
    }

    @Transaction
    suspend fun mergeAttemptFromRemote(
        attempt: TestAttemptEntity,
        answers: List<AttemptAnswerEntity>
    ) {
        upsertAttemptFromRemote(attempt)
        if (answers.isNotEmpty()) {
            upsertAnswersFromRemote(answers)
        }
    }

    @Query("SELECT * FROM attempt_answers WHERE attemptId = :attemptId AND questionIndex = :questionIndex LIMIT 1")
    suspend fun getAnswer(attemptId: String, questionIndex: Int): AttemptAnswerEntity?

    @Query(
        "UPDATE attempt_answers SET selectedOptionIndex = :selectedOptionIndex " +
            "WHERE attemptId = :attemptId AND questionIndex = :questionIndex AND isLocked = 0 " +
            "AND EXISTS (SELECT 1 FROM test_attempts WHERE attemptId = :attemptId AND studentId = :studentId AND status = 'IN_PROGRESS')"
    )
    suspend fun updateUnconfirmedSelection(
        attemptId: String,
        studentId: String,
        questionIndex: Int,
        selectedOptionIndex: Int
    ): Int

    @Query(
        "UPDATE attempt_answers SET isLocked = 1, lockedAtMillis = :lockedAtMillis " +
            "WHERE attemptId = :attemptId AND questionIndex = :questionIndex AND isLocked = 0 AND selectedOptionIndex IS NOT NULL " +
            "AND EXISTS (SELECT 1 FROM test_attempts WHERE attemptId = :attemptId AND studentId = :studentId AND status = 'IN_PROGRESS')"
    )
    suspend fun lockAnswer(
        attemptId: String,
        studentId: String,
        questionIndex: Int,
        lockedAtMillis: Long
    ): Int

    @Query(
        "UPDATE attempt_answers SET selectedOptionIndex = :selectedOptionIndex, isLocked = 1, lockedAtMillis = :lockedAtMillis " +
            "WHERE attemptId = :attemptId AND questionIndex = :questionIndex " +
            "AND EXISTS (SELECT 1 FROM test_attempts WHERE attemptId = :attemptId AND studentId = :studentId AND status = 'IN_PROGRESS')"
    )
    suspend fun setLockedOptionFromServer(
        attemptId: String,
        studentId: String,
        questionIndex: Int,
        selectedOptionIndex: Int,
        lockedAtMillis: Long
    ): Int

    @Query(
        "UPDATE test_attempts SET currentQuestionIndex = :questionIndex " +
            "WHERE attemptId = :attemptId AND studentId = :studentId AND status = 'IN_PROGRESS'"
    )
    suspend fun updateCurrentQuestionIndex(attemptId: String, studentId: String, questionIndex: Int)

    @Query(
        "UPDATE test_attempts SET " +
            "status = 'COMPLETED', " +
            "submittedAtMillis = :submittedAtMillis, " +
            "passingScore = :passingScore, " +
            "correctCount = :correctCount, " +
            "incorrectCount = :incorrectCount, " +
            "unansweredCount = :unansweredCount, " +
            "scorePercent = :scorePercent, " +
            "passed = :passed, " +
            "isServerConfirmed = :isServerConfirmed, " +
            "gradedFeedbackJson = :gradedFeedbackJson " +
            "WHERE attemptId = :attemptId AND studentId = :studentId AND status = 'IN_PROGRESS'"
    )
    suspend fun finalizeAttempt(
        attemptId: String,
        studentId: String,
        submittedAtMillis: Long,
        passingScore: Int,
        correctCount: Int,
        incorrectCount: Int,
        unansweredCount: Int,
        scorePercent: Int,
        passed: Boolean,
        isServerConfirmed: Boolean = true,
        gradedFeedbackJson: String? = null
    ): Int

    @Query(
        "UPDATE attempt_answers SET isLocked = 1, lockedAtMillis = :lockedAtMillis " +
            "WHERE attemptId = :attemptId AND isLocked = 0"
    )
    suspend fun lockPracticeAnswersOnSubmit(
        attemptId: String,
        lockedAtMillis: Long
    ): Int

    @Query(
        "UPDATE attempt_answers SET selectedOptionIndex = NULL, isLocked = 1, lockedAtMillis = :lockedAtMillis " +
            "WHERE attemptId = :attemptId AND isLocked = 0"
    )
    suspend fun clearUnconfirmedAndLockExamAnswersOnSubmit(
        attemptId: String,
        lockedAtMillis: Long
    ): Int

    @Transaction
    suspend fun finalizeAttemptAndLock(
        attemptId: String,
        studentId: String,
        isExamMode: Boolean,
        submittedAtMillis: Long,
        passingScore: Int,
        correctCount: Int,
        incorrectCount: Int,
        unansweredCount: Int,
        scorePercent: Int,
        passed: Boolean,
        isServerConfirmed: Boolean = true,
        gradedFeedbackJson: String? = null
    ): Int {
        val updated = finalizeAttempt(
            attemptId = attemptId,
            studentId = studentId,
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
        if (updated > 0) {
            if (isExamMode) {
                clearUnconfirmedAndLockExamAnswersOnSubmit(attemptId, submittedAtMillis)
            } else {
                lockPracticeAnswersOnSubmit(attemptId, submittedAtMillis)
            }
        }
        return updated
    }

    @Query("SELECT * FROM cached_home_snapshots WHERE studentId = :studentId LIMIT 1")
    suspend fun getHomeSnapshot(studentId: String): CachedHomeSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHomeSnapshot(snapshot: CachedHomeSnapshotEntity)

    @Query("DELETE FROM cached_home_snapshots WHERE studentId = :studentId")
    suspend fun deleteHomeSnapshot(studentId: String)
}

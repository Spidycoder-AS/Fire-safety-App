package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "lesson_progress",
    primaryKeys = ["studentId", "lessonId"]
)
data class LessonProgressEntity(
    val studentId: String,
    val lessonId: String,
    val courseId: String,
    val isCompleted: Boolean,
    val completedAtMillis: Long,
    val isSynced: Boolean = true
)

@Entity(
    tableName = "test_attempts",
    indices = [Index(value = ["studentId", "startedAtMillis"])]
)
data class TestAttemptEntity(
    @androidx.room.PrimaryKey
    val attemptId: String,
    val studentId: String,
    val testId: String,
    val testName: String,
    val testMode: String = "EXAM",
    val startedAtMillis: Long,
    val deadlineAtMillis: Long = 0L,
    val submittedAtMillis: Long?,
    val totalQuestions: Int,
    val passingScore: Int = 3,
    val correctCount: Int,
    val incorrectCount: Int = 0,
    val unansweredCount: Int = 0,
    val scorePercent: Int,
    val passed: Boolean,
    val status: String,
    val currentQuestionIndex: Int,
    val isServerConfirmed: Boolean = false,
    val questionsJson: String? = null,
    val gradedFeedbackJson: String? = null
)

@Entity(
    tableName = "attempt_answers",
    primaryKeys = ["attemptId", "questionIndex"],
    foreignKeys = [
        ForeignKey(
            entity = TestAttemptEntity::class,
            parentColumns = ["attemptId"],
            childColumns = ["attemptId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["attemptId"])]
)
data class AttemptAnswerEntity(
    val attemptId: String,
    val questionIndex: Int,
    val questionId: String,
    val selectedOptionIndex: Int?,
    val isLocked: Boolean,
    val lockedAtMillis: Long?
)

@Entity(tableName = "cached_home_snapshots")
data class CachedHomeSnapshotEntity(
    @androidx.room.PrimaryKey
    val studentId: String,
    val profileJson: String? = null,
    val catalogJson: String? = null,
    val updatedAtMillis: Long = 0L
)

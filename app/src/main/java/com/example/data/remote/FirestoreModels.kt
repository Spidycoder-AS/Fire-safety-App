package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentId: String? = null,
    val displayName: String = "",
    val email: String = "",
    val mobileNumber: String? = null,
    val courseTitle: String = "Fire & Safety Training",
    val batchLabel: String = "Assigned by Institute",
    val role: String = "STUDENT",
    val approvalStatus: String = "PENDING",
    val accountStatus: String = "ACTIVE",
    val passwordResetRequired: Boolean = false,
    val rejectionReason: String? = null,
    val disabledReason: String? = null,
    val suspendedReason: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RemoteLessonProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val lessonId: String = "",
    val courseId: String = "",
    val completed: Boolean = false,
    val completedAtMillis: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RemoteAttemptAnswer(
    val questionIndex: Int = 0,
    val questionId: String = "",
    val optionCount: Int = 4,
    val selectedOptionIndex: Int? = null,
    val locked: Boolean = false,
    val lockedAtMillis: Long? = null
)

@Keep
@IgnoreExtraProperties
data class RemoteGradedFeedback(
    val questionIndex: Int = 0,
    val questionId: String = "",
    val selectedOptionIndex: Int? = null,
    val correctOptionIndex: Int = -1,
    val isCorrect: Boolean = false,
    val explanation: String? = null
)

@Keep
@IgnoreExtraProperties
data class RemoteTestAttempt(
    @DocumentId val id: String = "",
    val attemptId: String = "",
    val userId: String = "",
    val testId: String = "",
    val testName: String = "",
    val testMode: String = "EXAM",
    val startedAtMillis: Long = 0L,
    val deadlineAtMillis: Long = 0L,
    val submittedAtMillis: Long? = null,
    val totalQuestions: Int = 0,
    val passingScore: Int = 3,
    val correctCount: Int = 0,
    val incorrectCount: Int = 0,
    val unansweredCount: Int = 0,
    val scorePercent: Int = 0,
    val passed: Boolean = false,
    val earnedMarks: Double? = null,
    val maxMarks: Double? = null,
    val negativeMarksDeducted: Double? = null,
    val status: String = "IN_PROGRESS",
    val currentQuestionIndex: Int = 0,
    val answers: List<RemoteAttemptAnswer> = emptyList(),
    val gradedFeedback: List<RemoteGradedFeedback> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RemoteCourse(
    @DocumentId val id: String = "",
    val courseId: String = "",
    val title: String = "",
    val subtitle: String = "",
    val category: String = "",
    val estimatedHours: String = "1.0 hr",
    val thumbnailStoragePath: String? = null,
    val thumbnailUrl: String? = null,
    val published: Boolean = false,
    val order: Int = 0
)

@Keep
@IgnoreExtraProperties
data class RemoteCourseModule(
    @DocumentId val id: String = "",
    val moduleId: String = "",
    val courseId: String = "",
    val title: String = "",
    val description: String = "",
    val order: Int = 0,
    val published: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class RemoteCourseLesson(
    @DocumentId val id: String = "",
    val lessonId: String = "",
    val courseId: String = "",
    val moduleId: String = "",
    val title: String = "",
    val subjectName: String = "",
    val description: String = "",
    val order: Int = 0,
    val durationMinutes: Int = 10,
    val videoStoragePath: String? = null,
    val videoExternalUrl: String? = null,
    val videoReferenceUrl: String? = null,
    val pdfStoragePath: String? = null,
    val published: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class RemoteMockTest(
    @DocumentId val id: String = "",
    val testId: String = "",
    val title: String = "",
    val description: String = "",
    val courseId: String = "",
    val mode: String = "EXAM",
    val durationMinutes: Int = 10,
    val negativeMarking: Double = 0.0,
    val questionCount: Int = 0,
    val passingScore: Int = 3,
    val published: Boolean = false,
    val showExplanationsAfterSubmit: Boolean = true
)

/**
 * Student-visible question document from mock_tests/{testId}/questions.
 * Answer keys are stored separately in mock_tests_keys and never loaded on the client.
 */
@Keep
@IgnoreExtraProperties
data class RemoteStudentQuestion(
    @DocumentId val id: String = "",
    val questionId: String = "",
    val index: Int = 0,
    val prompt: String = "",
    val options: List<String> = emptyList(),
    val subjectTag: String = "",
    val marks: Int = 1
)

@Keep
@IgnoreExtraProperties
data class RemoteLiveClass(
    @DocumentId val id: String = "",
    val classId: String = "",
    val courseId: String = "",
    val title: String = "",
    val instructorName: String = "",
    val scheduledAt: Timestamp? = null,
    val durationMinutes: Int = 60,
    val meetingUrl: String = "",
    val published: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class RemotePersonalNote(
    @DocumentId val id: String = "",
    val noteId: String = "",
    val userId: String = "",
    val courseId: String? = null,
    val lessonId: String? = null,
    val title: String = "",
    val content: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RemoteCertificate(
    @DocumentId val id: String = "",
    val certificateId: String = "",
    val userId: String = "",
    val courseId: String = "",
    val courseTitle: String = "",
    val certificateNumber: String = "",
    val storagePath: String = "",
    val issuedAt: Timestamp? = null,
    val revoked: Boolean = false
)

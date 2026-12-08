package com.example.data.model

enum class CourseCategory(val label: String) {
    FIRE_PREVENTION("Fire Prevention"),
    EXTINGUISHING_EQUIPMENT("Fire Extinguishing Equipment"),
    INDUSTRIAL_SAFETY("Industrial Safety"),
    FIRST_AID("First Aid"),
    EMERGENCY_RESPONSE("Emergency Response");

    companion object {
        fun fromRaw(value: String?): CourseCategory {
            val normalized = value?.trim()?.uppercase().orEmpty()
            return entries.firstOrNull {
                it.name == normalized || it.label.uppercase() == normalized
            } ?: FIRE_PREVENTION
        }
    }
}

enum class ApprovalStatus {
    PENDING,
    APPROVED,
    REJECTED;

    companion object {
        fun fromRaw(value: String?): ApprovalStatus {
            return when (value?.trim()?.uppercase()) {
                "APPROVED" -> APPROVED
                "REJECTED" -> REJECTED
                else -> PENDING
            }
        }
    }
}

enum class AccountStatus {
    ACTIVE,
    DISABLED,
    SUSPENDED;

    companion object {
        fun fromRaw(value: String?): AccountStatus {
            return when (value?.trim()?.uppercase()) {
                "DISABLED" -> DISABLED
                "SUSPENDED" -> SUSPENDED
                else -> ACTIVE
            }
        }
    }
}

const val GUEST_LOCAL_STUDENT_ID = "__guest_local__"

data class StudentAccount(
    val studentId: String,
    val name: String,
    val email: String = "",
    val userUid: String = "",
    val mobileNumber: String? = null,
    val courseTitle: String = "Fire & Safety Training",
    val batchLabel: String = "Assigned by Institute",
    val approvalStatus: ApprovalStatus = ApprovalStatus.PENDING,
    val accountStatus: AccountStatus = AccountStatus.ACTIVE,
    val passwordResetRequired: Boolean = false,
    val rejectionReason: String? = null,
    val disabledReason: String? = null,
    val suspendedReason: String? = null,
    val isProfileLoaded: Boolean = false,
    val isGuest: Boolean = false
) {
    val isApprovedAndActive: Boolean
        get() = isGuest || (
            isProfileLoaded &&
                approvalStatus == ApprovalStatus.APPROVED &&
                accountStatus == AccountStatus.ACTIVE &&
                !passwordResetRequired
            )

    val initials: String
        get() {
            val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            return when {
                parts.size >= 2 -> "${parts.first().first()}${parts.last().first()}".uppercase()
                parts.size == 1 -> parts.first().take(2).uppercase()
                else -> "FS"
            }
        }
}

data class PdfSection(
    val heading: String,
    val bullets: List<String>
)

data class PdfMaterial(
    val id: String,
    val title: String,
    val fileName: String,
    val pageCount: Int,
    val summary: String,
    val sections: List<PdfSection> = emptyList()
)

data class CourseModule(
    val id: String,
    val courseId: String,
    val title: String,
    val description: String = "",
    val order: Int = 0
)

data class LessonItem(
    val id: String,
    val courseId: String,
    val moduleId: String = "",
    val orderNumber: Int,
    val subjectName: String,
    val title: String,
    val durationLabel: String,
    val durationMinutes: Int,
    val instructorName: String = "",
    val description: String = "",
    val videoTakeaways: List<String> = emptyList(),
    val videoStoragePath: String? = null,
    val videoExternalUrl: String? = null,
    val videoReferenceUrl: String? = null,
    val pdfStoragePath: String? = null,
    val pdfMaterial: PdfMaterial? = null
)

data class Course(
    val id: String,
    val title: String,
    val category: CourseCategory,
    val instructorName: String = "",
    val subtitle: String,
    val overview: String = "",
    val estimatedHours: String,
    val thumbnailStoragePath: String? = null,
    val thumbnailUrl: String? = null,
    val rating: String = "",
    val enrolledLabel: String = "",
    val modules: List<CourseModule> = emptyList(),
    val lessons: List<LessonItem> = emptyList()
)

data class Announcement(
    val id: String,
    val title: String,
    val dateLabel: String,
    val message: String,
    val tag: String
)

/**
 * Student-facing question view. Intentionally omits answer keys and pre-exam explanations.
 */
data class MockQuestion(
    val id: String,
    val index: Int,
    val prompt: String,
    val options: List<String>,
    val topic: String = "Fire & Safety",
    val marks: Int = 1
)

/**
 * Post-submission graded question feedback returned strictly by Cloud Functions after submitTestAttempt.
 */
data class GradedQuestionFeedback(
    val questionIndex: Int,
    val questionId: String,
    val selectedOptionIndex: Int?,
    val correctOptionIndex: Int,
    val isCorrect: Boolean,
    val explanation: String? = null
)

enum class TestMode(
    val label: String,
    val shortDescription: String
) {
    PRACTICE(
        label = "Practice Mode",
        shortDescription = "Select and change answers freely before final submission."
    ),
    EXAM(
        label = "Exam Mode",
        shortDescription = "Confirm and lock each answer before final submission."
    )
}

data class MockTest(
    val id: String,
    val title: String,
    val description: String,
    val courseId: String? = null,
    val mode: TestMode = TestMode.EXAM,
    val passingScore: Int = 3,
    val estimatedMinutes: Int,
    val negativeMarking: Double = 0.0,
    val questionCount: Int = 0,
    val showExplanationsAfterSubmit: Boolean = true,
    val questions: List<MockQuestion> = emptyList()
) {
    val resolvedQuestionCount: Int
        get() = if (questions.isNotEmpty()) questions.size else questionCount.coerceAtLeast(0)
}

enum class AttemptStatus {
    IN_PROGRESS,
    COMPLETED
}

data class AttemptAnswerRecord(
    val attemptId: String,
    val questionIndex: Int,
    val questionId: String,
    val selectedOptionIndex: Int?,
    val isLocked: Boolean,
    val lockedAtMillis: Long?
)

data class TestAttemptWithAnswers(
    val attemptId: String,
    val studentId: String,
    val testId: String,
    val testName: String,
    val testMode: TestMode = TestMode.EXAM,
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
    val earnedMarks: Double? = null,
    val maxMarks: Double? = null,
    val negativeMarksDeducted: Double? = null,
    val status: AttemptStatus,
    val currentQuestionIndex: Int,
    val answers: List<AttemptAnswerRecord>,
    val isServerConfirmed: Boolean = false,
    val questions: List<MockQuestion> = emptyList(),
    val gradedFeedback: List<GradedQuestionFeedback> = emptyList()
)

data class LiveClassItem(
    val id: String,
    val courseId: String,
    val title: String,
    val instructorName: String,
    val scheduledAtMillis: Long,
    val durationMinutes: Int,
    val meetingUrl: String
)

data class PersonalNote(
    val id: String,
    val courseId: String?,
    val lessonId: String?,
    val title: String,
    val content: String,
    val updatedAtMillis: Long
)

data class CertificateItem(
    val id: String,
    val courseId: String,
    val courseTitle: String,
    val certificateNumber: String,
    val storagePath: String,
    val issuedAtMillis: Long,
    val revoked: Boolean
)

data class DynamicCatalogState(
    val isLoading: Boolean = false,
    val courses: List<Course> = emptyList(),
    val mockTests: List<MockTest> = emptyList(),
    val liveClasses: List<LiveClassItem> = emptyList(),
    val certificates: List<CertificateItem> = emptyList(),
    val notes: List<PersonalNote> = emptyList(),
    val announcements: List<Announcement> = emptyList(),
    val errorMessage: String? = null
) {
    val allLessons: List<LessonItem>
        get() = courses.flatMap { it.lessons }
}

data class DayActivity(
    val dayLabel: String,
    val count: Int,
    val isToday: Boolean
)

data class AchievementBadge(
    val id: String,
    val title: String,
    val subtitle: String,
    val unlocked: Boolean
)

data class LearningAnalytics(
    val totalLessonsCompleted: Int,
    val totalLessonsAvailable: Int,
    val overallProgressPercent: Int,
    val completedCoursesCount: Int,
    val totalCoursesCount: Int,
    val currentStreakDays: Int,
    val weeklyTotalActivities: Int,
    val weeklyDays: List<DayActivity>,
    val averageTestScorePercent: Int,
    val passedTestsCount: Int,
    val totalTestsCount: Int,
    val achievements: List<AchievementBadge>
)

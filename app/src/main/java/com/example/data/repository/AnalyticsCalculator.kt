package com.example.data.repository

import com.example.data.local.LessonProgressEntity
import com.example.data.model.AchievementBadge
import com.example.data.model.Course
import com.example.data.model.DayActivity
import com.example.data.model.LearningAnalytics
import com.example.data.model.TestAttemptWithAnswers
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object AnalyticsCalculator {

    fun compute(
        completedLessons: List<LessonProgressEntity>,
        completedAttempts: List<TestAttemptWithAnswers>,
        courses: List<Course> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): LearningAnalytics {
        val completedIds = completedLessons.map { it.lessonId }.toSet()
        val totalLessonsAvailable = courses.sumOf { it.lessons.size }
        val totalLessonsCompleted = if (courses.isNotEmpty()) {
            courses.sumOf { course -> course.lessons.count { it.id in completedIds } }
        } else {
            completedIds.size
        }
        val overallProgressPercent = if (totalLessonsAvailable > 0) {
            ((totalLessonsCompleted * 100) / totalLessonsAvailable).coerceIn(0, 100)
        } else {
            0
        }

        val completedCoursesCount = courses.count { course ->
            course.lessons.isNotEmpty() && course.lessons.all { it.id in completedIds }
        }

        val activityTimestamps = buildList {
            completedLessons.forEach { if (it.completedAtMillis > 0L) add(it.completedAtMillis) }
            completedAttempts.forEach { attempt ->
                val ts = attempt.submittedAtMillis ?: attempt.startedAtMillis
                if (ts > 0L) add(ts)
            }
        }

        val dayKeyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayLabelFormat = SimpleDateFormat("EEE", Locale.US)
        val countsByDayKey = activityTimestamps.groupingBy { ts ->
            dayKeyFormat.format(ts)
        }.eachCount()

        val calendar = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val todayKey = dayKeyFormat.format(calendar.time)

        val weeklyDays = (6 downTo 0).map { daysAgo ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, -daysAgo)
            }
            val key = dayKeyFormat.format(cal.time)
            DayActivity(
                dayLabel = dayLabelFormat.format(cal.time).take(3),
                count = countsByDayKey[key] ?: 0,
                isToday = key == todayKey
            )
        }

        var streak = 0
        val streakCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val todayCount = countsByDayKey[dayKeyFormat.format(streakCal.time)] ?: 0
        if (todayCount == 0) {
            streakCal.add(Calendar.DAY_OF_YEAR, -1)
        }
        while ((countsByDayKey[dayKeyFormat.format(streakCal.time)] ?: 0) > 0 && streak < 365) {
            streak++
            streakCal.add(Calendar.DAY_OF_YEAR, -1)
        }

        val totalTestsCount = completedAttempts.size
        val passedTestsCount = completedAttempts.count { it.passed }
        val averageTestScorePercent = if (totalTestsCount > 0) {
            (completedAttempts.sumOf { it.scorePercent } / totalTestsCount).coerceIn(0, 100)
        } else {
            0
        }

        val achievements = listOf(
            AchievementBadge(
                id = "ach_first_lesson",
                title = "First Step",
                subtitle = "Completed your 1st safety lesson",
                unlocked = totalLessonsCompleted >= 1
            ),
            AchievementBadge(
                id = "ach_first_quiz",
                title = "Quiz Challenger",
                subtitle = "Submitted a mock safety exam",
                unlocked = totalTestsCount >= 1
            ),
            AchievementBadge(
                id = "ach_passed_quiz",
                title = "Safety Certified",
                subtitle = "Passed a safety mock exam",
                unlocked = passedTestsCount >= 1
            ),
            AchievementBadge(
                id = "ach_course_complete",
                title = "Module Master",
                subtitle = "Completed all lessons in a course",
                unlocked = completedCoursesCount >= 1
            )
        )

        return LearningAnalytics(
            totalLessonsCompleted = totalLessonsCompleted,
            totalLessonsAvailable = totalLessonsAvailable,
            overallProgressPercent = overallProgressPercent,
            completedCoursesCount = completedCoursesCount,
            totalCoursesCount = courses.size,
            currentStreakDays = streak,
            weeklyTotalActivities = weeklyDays.sumOf { it.count },
            weeklyDays = weeklyDays,
            averageTestScorePercent = averageTestScorePercent,
            passedTestsCount = passedTestsCount,
            totalTestsCount = totalTestsCount,
            achievements = achievements
        )
    }
}

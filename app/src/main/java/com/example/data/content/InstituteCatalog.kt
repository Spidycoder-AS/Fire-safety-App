package com.example.data.content

import com.example.data.model.Announcement
import com.example.data.model.Course
import com.example.data.model.LessonItem
import com.example.data.model.MockTest

/**
 * Runtime-safe catalog container.
 * Institute courses, lessons, and mock tests are loaded exclusively from the
 * named Firestore database for approved active students. No hardcoded answer
 * keys or demo curricula are bundled in the client APK.
 */
object InstituteCatalog {
    val courses: List<Course> = emptyList()
    val allLessons: List<LessonItem> = emptyList()
    val announcements: List<Announcement> = emptyList()
    val mockTests: List<MockTest> = emptyList()
}

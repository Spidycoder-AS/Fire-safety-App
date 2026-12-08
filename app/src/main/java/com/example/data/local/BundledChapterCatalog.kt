package com.example.data.local

import com.example.data.model.Course
import com.example.data.model.CourseCategory
import com.example.data.model.CourseModule
import com.example.data.model.LessonItem
import com.example.data.model.PdfMaterial
import com.example.data.model.PdfSection
import com.example.data.remote.GuestCatalogResult

/**
 * Bundled Chapter 1 Topic 1 course and study-material catalog backed by `res/raw/` assets.
 * Serves as a seamless fallback when the remote Worker/Firestore catalog is empty or not yet
 * deployed, and preserves exact client-supplied lesson wording, MP4 video, and 2-page PDF notes.
 */
object BundledChapterCatalog {
    const val COURSE_ID = "course_fire_safety_basics"
    const val MODULE_ID = "mod_chapter_1"
    const val TOPIC_1_LESSON_ID = "lesson_topic_1_safety_low_and_act"

    const val BUNDLED_TOPIC_1_VIDEO_PATH = "bundled://topic1_safety_low_and_act.mp4"
    const val BUNDLED_TOPIC_1_PDF_PATH = "bundled://safety_law_study_notes.pdf"

    fun chapter1Course(): Course {
        val studyNotes = PdfMaterial(
            id = "pdf_safety_law_study_notes",
            title = "SAFETY LAW — Complete Study Notes",
            fileName = "Safety_Law_Study_Notes.pdf",
            pageCount = 2,
            summary = "11 key Indian safety acts & rules and 20 court-protection documentation practices for safety officers.",
            sections = listOf(
                PdfSection(
                    heading = "1. Introduction",
                    bullets = listOf(
                        "Safety laws protect safety professionals (Managers, Engineers, Officers & Supervisors) during workplace incident investigations.",
                        "Understanding applicable Acts and maintaining written documentation serves as strong legal evidence."
                    )
                ),
                PdfSection(
                    heading = "2. Important Safety Laws (11 Key Acts / Rules)",
                    bullets = listOf(
                        "The Factories Act, 1948 (Central Act with State Factories Rules)",
                        "The Building and Other Construction Workers (BOCW) Act, 1996 & Rules 1998",
                        "The Child and Adolescent Labour (Prohibition and Regulation) Act, 1986",
                        "The Contract Labour (Regulation and Abolition) Act, 1970",
                        "The Employees' Compensation Act, 1923 (Amendment 2017)",
                        "The Gas Cylinders Rules, 2016 (Amendment 2018)",
                        "The Central Motor Vehicles Rules, 1989 (Amendment 2018)",
                        "The Electricity Act, 2003 (Amendment 2007)",
                        "The Air (Prevention and Control of Pollution) Act, 1981 (Amendment 2018)",
                        "The Water (Prevention and Control of Pollution) Act, 1974 (Amendment 2014)",
                        "The Environment (Protection) Act, 1986"
                    )
                ),
                PdfSection(
                    heading = "3. How Safety Officers Can Protect Themselves in Court",
                    bullets = listOf(
                        "Always report safety issues to management with written proof; verbal notice has no legal value.",
                        "Enforce strict Permit Systems, Toolbox Talks, work-specific training, worker induction records, and timestamped site photos.",
                        "Verify third-party certificates for machinery, lifting gears, fall-arrest systems, confined space entrants/attendants/rescue teams, and Authorized Gas Testers (AGT)."
                    )
                )
            )
        )

        val topic1 = LessonItem(
            id = TOPIC_1_LESSON_ID,
            courseId = COURSE_ID,
            moduleId = MODULE_ID,
            orderNumber = 1,
            subjectName = "Fire & Safety Basics",
            title = "Safety low and act",
            durationLabel = "12 min",
            durationMinutes = 12,
            instructorName = "Fire & Safety Faculty",
            description = "Overview of 11 essential workplace safety laws in India and practical documentation steps safety officers use for legal protection.",
            videoTakeaways = listOf(
                "11 key Indian safety Acts & Rules",
                "Written compliance & permit-to-work proof",
                "Site documentation for legal defense"
            ),
            videoStoragePath = BUNDLED_TOPIC_1_VIDEO_PATH,
            videoReferenceUrl = "https://www.youtube.com/watch?v=IQc-jfA0JyI",
            pdfStoragePath = BUNDLED_TOPIC_1_PDF_PATH,
            pdfMaterial = studyNotes
        )

        val chapter1Module = CourseModule(
            id = MODULE_ID,
            courseId = COURSE_ID,
            title = "Fire & Safety Basics",
            description = "Chapter 1: Safety laws, statutory duties, and site compliance documentation.",
            order = 1
        )

        return Course(
            id = COURSE_ID,
            title = "Fire & Safety Basics",
            category = CourseCategory.FIRE_PREVENTION,
            instructorName = "Fire & Safety Faculty",
            subtitle = "Chapter 1 • Safety Laws, Documentation & Site Compliance",
            overview = "Foundation module covering key workplace safety acts, statutory duties, and documentation practices.",
            estimatedHours = "12 Hours",
            modules = listOf(chapter1Module),
            lessons = listOf(topic1)
        )
    }

    fun guestCatalog(): GuestCatalogResult = GuestCatalogResult(
        courses = listOf(chapter1Course()),
        mockTests = emptyList(),
        liveClasses = emptyList()
    )
}

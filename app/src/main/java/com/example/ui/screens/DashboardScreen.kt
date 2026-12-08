package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Announcement
import com.example.data.model.Course
import com.example.data.model.LearningAnalytics
import com.example.data.model.MockTest
import com.example.data.model.StudentAccount
import com.example.ui.components.BrandCard
import com.example.ui.components.CircularProgressGauge
import com.example.ui.components.ConcentricPerformanceRings
import com.example.ui.components.HorseshoeStatGauge
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatarBadge
import kotlinx.coroutines.launch

@Composable
fun DashboardScreen(
    student: StudentAccount,
    courses: List<Course>,
    mockTests: List<MockTest>,
    liveClassesCount: Int,
    certificatesCount: Int,
    notesCount: Int,
    announcements: List<Announcement>,
    isCatalogLoading: Boolean,
    completedLessonIds: Set<String>,
    analytics: LearningAnalytics,
    onOpenProfile: () -> Unit,
    onOpenCourses: () -> Unit,
    onOpenCourseDetail: (String) -> Unit,
    onOpenLesson: (courseId: String, lessonIndex: Int) -> Unit,
    onOpenStudyMaterials: (courseId: String, lessonIndex: Int) -> Unit,
    onOpenTests: () -> Unit,
    onOpenResults: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenLiveClasses: () -> Unit,
    onOpenCertificates: () -> Unit,
    onOpenNotes: () -> Unit,
    onSignInClick: () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    var showAnnouncements by remember { mutableStateOf(false) }

    val nextCourse = remember(courses, completedLessonIds) {
        courses.firstOrNull { course ->
            course.lessons.any { it.id !in completedLessonIds }
        } ?: courses.firstOrNull()
    }
    val nextLessonIndex = remember(nextCourse, completedLessonIds) {
        nextCourse?.lessons
            ?.indexOfFirst { it.id !in completedLessonIds }
            ?.let { if (it >= 0) it else 0 }
            ?: 0
    }
    val nextLesson = nextCourse?.lessons?.getOrNull(nextLessonIndex)
    val nextCourseDone = nextCourse?.lessons?.count { it.id in completedLessonIds } ?: 0
    val nextCourseTotal = nextCourse?.lessons?.size?.coerceAtLeast(1) ?: 0

    val pagerState = rememberPagerState(pageCount = { 2 })
    val coroutineScope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        StudentAvatarBadge(
                            initials = student.initials,
                            onClick = onOpenProfile
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Hello, ${student.name}",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.onBackground,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = student.courseTitle.ifBlank { student.studentId },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outline),
                        shadowElevation = 2.dp
                    ) {
                        IconButton(
                            onClick = { showAnnouncements = true },
                            modifier = Modifier.testTag("dashboard_announcements_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsNone,
                                contentDescription = "Institute Announcements",
                                tint = colors.onSurface
                            )
                        }
                    }
                }
            }

            if (student.isGuest) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.primaryContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guest_mode_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PersonOutline,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Guest Mode • Progress saved on device",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onPrimaryContainer,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = onSignInClick,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("guest_sign_in_banner_button")
                            ) {
                                Text(
                                    text = "Sign In",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxWidth(),
                        pageSpacing = 12.dp
                    ) { page ->
                        when (page) {
                            0 -> {
                                when {
                                    isCatalogLoading && courses.isEmpty() -> {
                                        HeroSpotlightCard(
                                            title = "Loading Courses",
                                            subtitle = "Syncing catalog...",
                                            ctaLabel = "Browse",
                                            icon = Icons.Rounded.MenuBook,
                                            iconTint = colors.primary,
                                            ctaTestTag = "hero_continue_learning_button",
                                            onClick = onOpenCourses
                                        )
                                    }
                                    nextCourse != null && nextLesson != null -> {
                                        HeroSpotlightCard(
                                            title = nextCourse.title,
                                            subtitle = "Next: ${nextLesson.title}",
                                            ctaLabel = if (nextCourseDone > 0) "Continue" else "Start",
                                            icon = Icons.Rounded.EmojiEvents,
                                            iconTint = colors.secondary,
                                            progressFraction = nextCourseDone.toFloat() / nextCourseTotal,
                                            progressPercent = (nextCourseDone * 100) / nextCourseTotal,
                                            ctaTestTag = "hero_continue_learning_button",
                                            onClick = { onOpenLesson(nextCourse.id, nextLessonIndex) }
                                        )
                                    }
                                    nextCourse != null -> {
                                        HeroSpotlightCard(
                                            title = nextCourse.title,
                                            subtitle = "Lessons coming soon",
                                            ctaLabel = "Open",
                                            icon = Icons.Rounded.MenuBook,
                                            iconTint = colors.primary,
                                            ctaTestTag = "hero_continue_learning_button",
                                            onClick = { onOpenCourseDetail(nextCourse.id) }
                                        )
                                    }
                                    else -> {
                                        HeroSpotlightCard(
                                            title = "Courses",
                                            subtitle = "Published courses appear here",
                                            ctaLabel = "Browse",
                                            icon = Icons.Rounded.MenuBook,
                                            iconTint = colors.primary,
                                            ctaTestTag = "hero_continue_learning_button",
                                            onClick = onOpenCourses
                                        )
                                    }
                                }
                            }
                            else -> {
                                val examSubtitle = when {
                                    analytics.totalTestsCount > 0 ->
                                        "${mockTests.size} tests • ${analytics.averageTestScorePercent}% avg"
                                    mockTests.isNotEmpty() ->
                                        "${mockTests.size} mock tests"
                                    else ->
                                        "Published tests appear here"
                                }
                                HeroSpotlightCard(
                                    title = "Mock Exams",
                                    subtitle = examSubtitle,
                                    ctaLabel = "Mock Tests",
                                    icon = Icons.Rounded.Quiz,
                                    iconTint = colors.secondary,
                                    ctaTestTag = "hero_mock_test_button",
                                    onClick = onOpenTests
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(2) { index ->
                            val selected = pagerState.currentPage == index
                            Box(
                                modifier = Modifier
                                    .height(6.dp)
                                    .width(if (selected) 20.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) colors.primary else colors.outline)
                                    .clickable {
                                        coroutineScope.launch { pagerState.animateScrollToPage(index) }
                                    }
                            )
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeaderRow(
                        title = "Stats",
                        actionText = "See All",
                        onAction = onOpenProgress,
                        actionTag = "dashboard_see_more_stats"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BrandCard(
                            modifier = Modifier.weight(1f),
                            borderColor = colors.secondaryContainer,
                            contentPadding = PaddingValues(vertical = 14.dp, horizontal = 12.dp),
                            onClick = onOpenProgress
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                HorseshoeStatGauge(
                                    progressFraction = analytics.overallProgressPercent / 100f,
                                    valueText = "${analytics.totalLessonsCompleted}/${analytics.totalLessonsAvailable}",
                                    label = "Lessons",
                                    icon = Icons.Rounded.MenuBook,
                                    activeColor = colors.secondary,
                                    trackColor = colors.background,
                                    size = 104.dp
                                )
                            }
                        }

                        BrandCard(
                            modifier = Modifier.weight(1f),
                            borderColor = colors.primaryContainer,
                            contentPadding = PaddingValues(vertical = 14.dp, horizontal = 12.dp),
                            onClick = onOpenResults
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                HorseshoeStatGauge(
                                    progressFraction = if (analytics.totalTestsCount > 0) {
                                        analytics.averageTestScorePercent / 100f
                                    } else {
                                        (analytics.currentStreakDays / 7f).coerceIn(0f, 1f)
                                    },
                                    valueText = if (analytics.totalTestsCount > 0) {
                                        "${analytics.averageTestScorePercent}%"
                                    } else {
                                        "${analytics.currentStreakDays}d"
                                    },
                                    label = if (analytics.totalTestsCount > 0) "Avg Score" else "Streak",
                                    icon = if (analytics.totalTestsCount > 0) {
                                        Icons.Rounded.Verified
                                    } else {
                                        Icons.Rounded.LocalFireDepartment
                                    },
                                    activeColor = colors.primary,
                                    trackColor = colors.background,
                                    size = 104.dp
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeaderRow(
                        title = "Performance",
                        actionText = "Details",
                        onAction = onOpenProgress,
                        actionTag = "dashboard_performance_details"
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .clickable(onClick = onOpenProgress),
                        shape = RoundedCornerShape(22.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outline),
                        shadowElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.surfaceContainerLow)
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ConcentricPerformanceRings(
                                outerProgress = analytics.overallProgressPercent / 100f,
                                middleProgress = analytics.averageTestScorePercent / 100f,
                                innerProgress = (analytics.weeklyTotalActivities / 7f).coerceIn(0f, 1f),
                                size = 108.dp
                            )
                            Spacer(modifier = Modifier.width(18.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PerformanceLegendRow(
                                    dotColor = colors.primary,
                                    label = "Courses • ${analytics.overallProgressPercent}%"
                                )
                                PerformanceLegendRow(
                                    dotColor = colors.secondary,
                                    label = "Mock Tests • ${analytics.averageTestScorePercent}%"
                                )
                                PerformanceLegendRow(
                                    dotColor = colors.tertiary,
                                    label = "Weekly • ${analytics.weeklyTotalActivities}/7 tasks"
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeaderRow(
                        title = "Quick Access",
                        actionText = "All",
                        onAction = onOpenCourses,
                        actionTag = "dashboard_view_all_courses"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val pdfTarget = remember(courses, nextCourse, nextLesson, nextLessonIndex) {
                            if (nextCourse != null && nextLesson != null &&
                                (!nextLesson.pdfStoragePath.isNullOrBlank() || nextLesson.pdfMaterial != null)
                            ) {
                                nextCourse.id to nextLessonIndex
                            } else {
                                courses.firstNotNullOfOrNull { c ->
                                    val idx = c.lessons.indexOfFirst {
                                        !it.pdfStoragePath.isNullOrBlank() || it.pdfMaterial != null
                                    }
                                    if (idx >= 0) c.id to idx else null
                                }
                            }
                        }
                        QuickAccessTile(
                            title = "Study Notes",
                            subtitle = if (pdfTarget != null) "PDF Guide" else "Open",
                            icon = Icons.Rounded.PictureAsPdf,
                            containerColor = colors.primaryContainer,
                            iconTint = colors.primary,
                            onClick = {
                                if (pdfTarget != null) {
                                    onOpenStudyMaterials(pdfTarget.first, pdfTarget.second)
                                } else if (nextCourse != null && nextLesson != null) {
                                    onOpenStudyMaterials(nextCourse.id, nextLessonIndex)
                                } else {
                                    onOpenCourses()
                                }
                            },
                            testTag = "quick_study_materials",
                            modifier = Modifier.weight(1f)
                        )
                        QuickAccessTile(
                            title = "Mock Tests",
                            subtitle = when (mockTests.size) {
                                0 -> "Practice"
                                1 -> "1 Exam"
                                else -> "${mockTests.size} Exams"
                            },
                            icon = Icons.Rounded.Quiz,
                            containerColor = colors.secondaryContainer,
                            iconTint = colors.onSecondaryContainer,
                            onClick = onOpenTests,
                            testTag = "quick_mock_tests",
                            modifier = Modifier.weight(1f)
                        )
                        QuickAccessTile(
                            title = "Results",
                            subtitle = if (analytics.totalTestsCount == 0) "History" else "${analytics.totalTestsCount} Taken",
                            icon = Icons.Rounded.Assessment,
                            containerColor = colors.tertiaryContainer,
                            iconTint = colors.tertiary,
                            onClick = onOpenResults,
                            testTag = "quick_results",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickAccessTile(
                            title = "Live Classes",
                            subtitle = if (liveClassesCount == 0) "Schedule" else "$liveClassesCount Live",
                            icon = Icons.Rounded.Videocam,
                            containerColor = colors.primaryContainer,
                            iconTint = colors.primary,
                            onClick = onOpenLiveClasses,
                            testTag = "quick_live_classes",
                            modifier = Modifier.weight(1f)
                        )
                        QuickAccessTile(
                            title = "Certificates",
                            subtitle = if (student.isGuest) {
                                "Sign in"
                            } else if (certificatesCount == 0) {
                                "Records"
                            } else {
                                "$certificatesCount Issued"
                            },
                            icon = Icons.Rounded.WorkspacePremium,
                            containerColor = colors.secondaryContainer,
                            iconTint = colors.onSecondaryContainer,
                            onClick = onOpenCertificates,
                            testTag = "quick_certificates",
                            modifier = Modifier.weight(1f)
                        )
                        QuickAccessTile(
                            title = "My Notes",
                            subtitle = if (student.isGuest) {
                                "Sign in"
                            } else if (notesCount == 0) {
                                "Add Note"
                            } else {
                                "$notesCount Saved"
                            },
                            icon = Icons.Rounded.EditNote,
                            containerColor = colors.tertiaryContainer,
                            iconTint = colors.tertiary,
                            onClick = onOpenNotes,
                            testTag = "quick_personal_notes",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (showAnnouncements) {
        AlertDialog(
            onDismissRequest = { showAnnouncements = false },
            containerColor = colors.surface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = colors.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Notices",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onSurface
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (announcements.isEmpty()) {
                        Text(
                            text = "No notices yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    } else {
                        announcements.forEach { notice ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.background,
                                border = BorderStroke(1.dp, colors.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    StatusPill(
                                        text = notice.tag,
                                        containerColor = colors.primaryContainer,
                                        contentColor = colors.onPrimaryContainer
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = notice.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = notice.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showAnnouncements = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    )
                ) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun HeroSpotlightCard(
    title: String,
    subtitle: String,
    ctaLabel: String,
    icon: ImageVector,
    iconTint: Color,
    ctaTestTag: String,
    progressFraction: Float? = null,
    progressPercent: Int = 0,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val circleTint = colors.surface.copy(alpha = 0.25f)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        color = colors.primaryContainer,
        shadowElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(colors.primaryContainer, colors.primary.copy(alpha = 0.65f))
                    )
                )
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = circleTint,
                    radius = size.height * 0.52f,
                    center = Offset(size.width * 0.88f, size.height * 0.55f)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurface.copy(alpha = 0.82f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onClick)
                            .testTag(ctaTestTag),
                        shape = RoundedCornerShape(999.dp),
                        color = colors.secondary
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ctaLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onSecondary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = CircleShape,
                                color = colors.surface,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = colors.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Surface(
                    shape = CircleShape,
                    color = colors.surface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, colors.outline),
                    modifier = Modifier.size(78.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (progressFraction != null) {
                            CircularProgressGauge(
                                progressFraction = progressFraction,
                                centerLabel = "$progressPercent%",
                                caption = "Done",
                                activeColor = if (progressPercent == 100) colors.tertiary else colors.secondary,
                                trackColor = colors.outline,
                                size = 66.dp,
                                strokeWidth = 6.dp
                            )
                        } else {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    actionText: String,
    onAction: () -> Unit,
    actionTag: String
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = colors.onBackground
        )
        TextButton(
            onClick = onAction,
            modifier = Modifier.testTag(actionTag)
        ) {
            Text(
                text = actionText,
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun PerformanceLegendRow(
    dotColor: Color,
    label: String
) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(12.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickAccessTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    iconTint: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    BrandCard(
        modifier = modifier.testTag(testTag),
        contentPadding = PaddingValues(12.dp),
        onClick = onClick
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = containerColor,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurface,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

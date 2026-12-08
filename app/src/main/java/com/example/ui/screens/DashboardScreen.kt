package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AchievementBadge
import com.example.data.model.Announcement
import com.example.data.model.Course
import com.example.data.model.CourseCategory
import com.example.data.model.DayActivity
import com.example.data.model.LearningAnalytics
import com.example.data.model.LessonItem
import com.example.data.model.MockTest
import com.example.data.model.StudentAccount
import com.example.ui.components.BrandCard
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.ConcentricPerformanceRings
import com.example.ui.components.HorseshoeStatGauge
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCompactCount
import com.example.ui.components.rememberCourseThumbnail
import com.example.ui.theme.FireSafetyTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.abs

// Rich complementary hero & accent tones harmonized with the Light Blue & Yellow brand system
private val HeroDeepNavy = Color(0xFF0E447A)
private val HeroOceanBlue = Color(0xFF1D74C8)
private val HeroSkyBlue = Color(0xFF47ACF4)
private val ExamDeepIndigo = Color(0xFF162E52)
private val ExamRoyalBlue = Color(0xFF235390)
private val ExamBrightBlue = Color(0xFF397CC8)
private val FlameOrange = Color(0xFFF97316)
private val FlameAmberTint = Color(0xFFFFF3E0)
private val GoldBadgeTint = Color(0xFFFFF8DB)
private val GoldBadgeText = Color(0xFF92400E)
private const val HERO_REAL_PAGE_COUNT = 2
private const val HERO_LOOP_PAGE_COUNT = 10_000
private const val HERO_AUTO_SCROLL_DELAY_MS = 4_500L
private const val MAX_DASHBOARD_COURSES = 3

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

    val timeGreeting = remember {
        val hour = runCatching { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }.getOrDefault(10)
        when (hour) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }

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

    val initialLoopPage = remember {
        val mid = HERO_LOOP_PAGE_COUNT / 2
        mid - (mid % HERO_REAL_PAGE_COUNT)
    }
    val pagerState = rememberPagerState(
        initialPage = initialLoopPage,
        pageCount = { HERO_LOOP_PAGE_COUNT }
    )
    val isBannerDragged by pagerState.interactionSource.collectIsDraggedAsState()
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(isBannerDragged) {
        if (!isBannerDragged) {
            // If an animation or touch was interrupted mid-swipe, snap cleanly to center first
            if (abs(pagerState.currentPageOffsetFraction) > 0.001f) {
                pagerState.animateScrollToPage(
                    page = pagerState.currentPage,
                    pageOffsetFraction = 0f,
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                )
            }
            while (true) {
                delay(HERO_AUTO_SCROLL_DELAY_MS)
                if (!pagerState.isScrollInProgress) {
                    val nextPage = if (pagerState.currentPage + 1 < HERO_LOOP_PAGE_COUNT) {
                        pagerState.currentPage + 1
                    } else {
                        initialLoopPage
                    }
                    pagerState.animateScrollToPage(
                        page = nextPage,
                        pageOffsetFraction = 0f,
                        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
                    )
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentAlignment = Alignment.TopCenter
    ) {
        // Soft atmospheric top sky glow that blends seamlessly into the canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.primaryContainer.copy(alpha = 0.72f),
                            colors.background.copy(alpha = 0.0f)
                        )
                    )
                )
        )

        val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val showSkeleton = isCatalogLoading && courses.isEmpty()

        Crossfade(
            targetState = showSkeleton,
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
            label = "dashboard_content_crossfade"
        ) { loading ->
            if (loading) {
                DashboardSkeletonContent(navBarBottomPadding = navBarBottomPadding)
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 10.dp,
                        bottom = 112.dp + navBarBottomPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
            // 1. Expressive Top Header with Full-Height Profile Avatar, Auto-Fitting Name & Bell
            item {
                DashboardHeader(
                    greeting = timeGreeting,
                    student = student,
                    announcementsCount = announcements.size,
                    onOpenProfile = onOpenProfile,
                    onOpenAnnouncements = { showAnnouncements = true }
                )
            }

            // 2. Guest Mode Banner (when applicable)
            if (student.isGuest) {
                item {
                    GuestModeBannerCard(onSignInClick = onSignInClick)
                }
            }

            // 3. Showstopper Hero Spotlight Carousel
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        snapPosition = SnapPosition.Center,
                        flingBehavior = PagerDefaults.flingBehavior(
                            state = pagerState,
                            pagerSnapDistance = PagerSnapDistance.atMost(1)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 156.dp, max = 168.dp)
                            .height(162.dp),
                        pageSpacing = 12.dp
                    ) { page ->
                        when (page % HERO_REAL_PAGE_COUNT) {
                            0 -> {
                                when {
                                    isCatalogLoading && courses.isEmpty() -> {
                                        HeroSpotlightCard(
                                            title = "Loading Courses",
                                            subtitle = "Preparing your fire & safety lessons...",
                                            statusPill = "Syncing your syllabus",
                                            ctaLabel = "Browse",
                                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                                            gradientColors = listOf(HeroDeepNavy, HeroOceanBlue, HeroSkyBlue),
                                            ctaTestTag = "hero_continue_learning_button",
                                            onClick = onOpenCourses
                                        )
                                    }
                                    nextCourse != null && nextLesson != null -> {
                                        val progressFrac = nextCourseDone.toFloat() / nextCourseTotal
                                        val progressPct = (nextCourseDone * 100) / nextCourseTotal
                                        HeroSpotlightCard(
                                            title = nextCourse.title,
                                            subtitle = "Next: ${nextLesson.title}",
                                            subtitleMaxLines = 1,
                                            metaPill = nextLesson.durationLabel.ifBlank { null },
                                            progressSummary = "$nextCourseDone/$nextCourseTotal lessons",
                                            ctaLabel = if (nextCourseDone > 0) "Continue" else "Start Now",
                                            secondaryCtaLabel = "See All",
                                            secondaryCtaTestTag = "hero_see_all_courses_button",
                                            onSecondaryClick = onOpenCourses,
                                            icon = Icons.Rounded.School,
                                            gradientColors = listOf(HeroDeepNavy, HeroOceanBlue, HeroSkyBlue),
                                            progressFraction = progressFrac,
                                            progressPercent = progressPct,
                                            ctaTestTag = "hero_continue_learning_button",
                                            onClick = { onOpenLesson(nextCourse.id, nextLessonIndex) }
                                        )
                                    }
                                    nextCourse != null -> {
                                        HeroSpotlightCard(
                                            title = nextCourse.title,
                                            subtitle = "New lessons are on the way.",
                                            subtitleMaxLines = 1,
                                            statusPill = "Lessons Coming Soon",
                                            ctaLabel = "Open",
                                            secondaryCtaLabel = "See All",
                                            secondaryCtaTestTag = "hero_see_all_courses_button",
                                            onSecondaryClick = onOpenCourses,
                                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                                            gradientColors = listOf(HeroDeepNavy, HeroOceanBlue, HeroSkyBlue),
                                            ctaTestTag = "hero_continue_learning_button",
                                            onClick = { onOpenCourseDetail(nextCourse.id) }
                                        )
                                    }
                                    else -> {
                                        HeroSpotlightCard(
                                            title = "Safety Courses",
                                            subtitle = "Training modules will appear here soon.",
                                            subtitleMaxLines = 1,
                                            statusPill = "Explore All Modules",
                                            ctaLabel = "Browse",
                                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                                            gradientColors = listOf(HeroDeepNavy, HeroOceanBlue, HeroSkyBlue),
                                            ctaTestTag = "hero_continue_learning_button",
                                            onClick = onOpenCourses
                                        )
                                    }
                                }
                            }
                            else -> {
                                val examSubtitle = when {
                                    analytics.totalTestsCount > 0 ->
                                        "${mockTests.size} timed exams • ${analytics.averageTestScorePercent}% avg"
                                    mockTests.isNotEmpty() ->
                                        "${mockTests.size} practice exams ready"
                                    else ->
                                        "Practice exams are coming soon"
                                }
                                val examStatusPill = when {
                                    analytics.totalTestsCount > 0 -> null
                                    mockTests.isNotEmpty() -> "${mockTests.size} Exams Ready"
                                    else -> "Coming Soon • Stay Prepared"
                                }
                                HeroSpotlightCard(
                                    title = "Mock Exams",
                                    subtitle = examSubtitle,
                                    subtitleMaxLines = 1,
                                    metaPill = if (analytics.passedTestsCount > 0) "${analytics.passedTestsCount} passed" else null,
                                    statusPill = examStatusPill,
                                    ctaLabel = "Mock Tests",
                                    iconRes = R.drawable.ic_exam_filled,
                                    gradientColors = listOf(ExamDeepIndigo, ExamRoyalBlue, ExamBrightBlue),
                                    progressFraction = if (analytics.totalTestsCount > 0) {
                                        analytics.averageTestScorePercent / 100f
                                    } else {
                                        null
                                    },
                                    progressPercent = analytics.averageTestScorePercent,
                                    progressCaption = "Avg",
                                    ctaTestTag = "hero_mock_test_button",
                                    onClick = onOpenTests
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(7.dp))

                    // Smooth Animated Pager Pill Indicator
                    val currentRealPage = pagerState.currentPage % HERO_REAL_PAGE_COUNT
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(HERO_REAL_PAGE_COUNT) { index ->
                            val selected = currentRealPage == index
                            val pillWidth by animateDpAsState(
                                targetValue = if (selected) 24.dp else 7.dp,
                                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                                label = "hero_dot_width_$index"
                            )
                            val pillColor by animateColorAsState(
                                targetValue = if (selected) colors.primary else colors.outline,
                                animationSpec = tween(durationMillis = 240),
                                label = "hero_dot_color_$index"
                            )
                            Box(
                                modifier = Modifier
                                    .height(7.dp)
                                    .width(pillWidth)
                                    .clip(CircleShape)
                                    .background(pillColor)
                                    .clickable {
                                        val delta = index - currentRealPage
                                        if (delta != 0) {
                                            coroutineScope.launch {
                                                pagerState.animateScrollToPage(
                                                    page = pagerState.currentPage + delta,
                                                    pageOffsetFraction = 0f,
                                                    animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
                                                )
                                            }
                                        }
                                    }
                            )
                        }
                    }
                }
            }

            // 4. Compact Learning Stats Bento Cards
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderRow(
                        title = "Stats",
                        actionText = "See All",
                        onAction = onOpenProgress,
                        actionTag = "dashboard_see_more_stats"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatGaugeCard(
                            modifier = Modifier.weight(1f),
                            progressFraction = analytics.overallProgressPercent / 100f,
                            valueText = "${formatCompactCount(analytics.totalLessonsCompleted)}/${formatCompactCount(analytics.totalLessonsAvailable)}",
                            label = "Lessons",
                            footerPillText = "${analytics.overallProgressPercent}% complete",
                            footerPillBg = colors.secondaryContainer,
                            footerPillFg = GoldBadgeText,
                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                            activeColor = colors.secondary,
                            accentBorder = colors.secondaryContainer,
                            onClick = onOpenProgress
                        )

                        val hasTests = analytics.totalTestsCount > 0
                        StatGaugeCard(
                            modifier = Modifier.weight(1f),
                            progressFraction = if (hasTests) {
                                analytics.averageTestScorePercent / 100f
                            } else {
                                (analytics.currentStreakDays / 7f).coerceIn(0f, 1f)
                            },
                            valueText = if (hasTests) {
                                "${analytics.averageTestScorePercent}%"
                            } else {
                                "${analytics.currentStreakDays}d"
                            },
                            label = if (hasTests) "Avg Score" else "Streak",
                            footerPillText = if (hasTests) {
                                "${analytics.passedTestsCount}/${analytics.totalTestsCount} passed"
                            } else {
                                streakTagline(analytics.currentStreakDays)
                            },
                            footerPillBg = if (hasTests) colors.primaryContainer else FlameAmberTint,
                            footerPillFg = if (hasTests) HeroDeepNavy else FlameOrange,
                            icon = if (hasTests) Icons.Rounded.Verified else Icons.Rounded.LocalFireDepartment,
                            activeColor = if (hasTests) colors.primary else FlameOrange,
                            accentBorder = colors.primaryContainer,
                            onClick = if (hasTests) onOpenResults else onOpenProfile
                        )
                    }
                }
            }

            // 5. Compact "Your Courses" List (scales seamlessly from bundled course to Admin Panel catalog)
            if (courses.isNotEmpty()) {
                item {
                    val visibleCourses = remember(courses) { courses.take(MAX_DASHBOARD_COURSES) }
                    val hasMoreCourses = courses.size > MAX_DASHBOARD_COURSES
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionHeaderRow(
                            title = "Your Courses",
                            actionText = "See All",
                            onAction = onOpenCourses,
                            actionTag = "dashboard_explore_courses"
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.outline),
                            shadowElevation = 2.dp
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                visibleCourses.forEachIndexed { index, course ->
                                    val doneCount = course.lessons.count { it.id in completedLessonIds }
                                    val totalCount = course.lessons.size
                                    CourseListRow(
                                        course = course,
                                        completedCount = doneCount,
                                        totalCount = totalCount,
                                        onClick = { onOpenCourseDetail(course.id) }
                                    )
                                    if (index < visibleCourses.lastIndex || hasMoreCourses) {
                                        HorizontalDivider(
                                            color = colors.outline.copy(alpha = 0.7f),
                                            thickness = 1.dp,
                                            modifier = Modifier.padding(horizontal = 14.dp)
                                        )
                                    }
                                }
                                if (hasMoreCourses) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(colors.primaryContainer.copy(alpha = 0.35f))
                                            .clickable(onClick = onOpenCourses)
                                            .testTag("dashboard_see_all_courses_footer")
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                                contentDescription = null,
                                                tint = HeroOceanBlue,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "See All Courses (${courses.size})",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = HeroOceanBlue,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = HeroOceanBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Performance Mastery Card
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderRow(
                        title = "Performance",
                        actionText = "Details",
                        onAction = onOpenProgress,
                        actionTag = "dashboard_performance_details"
                    )
                    PerformanceMasteryCard(
                        analytics = analytics,
                        onClick = onOpenProgress
                    )
                }
            }

            // 7. Standalone Achievements & Badges Card
            if (analytics.achievements.isNotEmpty()) {
                item {
                    AchievementsBannerCard(
                        unlockedCount = analytics.achievements.count { it.unlocked },
                        totalCount = analytics.achievements.size,
                        onClick = onOpenProfile
                    )
                }
            }

            // 8. Quick Access Action Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderRow(
                        title = "Quick Access",
                        actionText = "All",
                        onAction = onOpenProfile,
                        actionTag = "dashboard_quick_access_all"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                icon = Icons.Rounded.Description,
                                containerColor = colors.primaryContainer,
                                iconTint = HeroOceanBlue,
                                accentColor = colors.primary,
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
                                iconRes = R.drawable.ic_exam_filled,
                                containerColor = colors.secondaryContainer,
                                iconTint = GoldBadgeText,
                                accentColor = colors.secondary,
                                onClick = onOpenTests,
                                testTag = "quick_mock_tests",
                                modifier = Modifier.weight(1f)
                            )
                            QuickAccessTile(
                                title = "Results",
                                subtitle = if (analytics.totalTestsCount == 0) "History" else "${analytics.totalTestsCount} Taken",
                                icon = Icons.Rounded.BarChart,
                                containerColor = colors.tertiaryContainer,
                                iconTint = colors.tertiary,
                                accentColor = colors.tertiary,
                                onClick = onOpenResults,
                                testTag = "quick_results",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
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
                                iconTint = GoldBadgeText,
                                accentColor = colors.secondary,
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
                                accentColor = colors.tertiary,
                                onClick = onOpenNotes,
                                testTag = "quick_personal_notes",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
                }
            }
        }
    }

    if (showAnnouncements) {
        AnnouncementsDialog(
            announcements = announcements,
            onDismiss = { showAnnouncements = false }
        )
    }
}

@Composable
private fun DashboardSkeletonContent(
    navBarBottomPadding: androidx.compose.ui.unit.Dp
) {
    val colors = MaterialTheme.colorScheme
    val transition = rememberInfiniteTransition(label = "dashboard_shimmer")
    val shimmerTranslate by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dashboard_shimmer_x"
    )
    val shimmerBrush = Brush.linearGradient(
        colors = listOf(
            colors.primaryContainer.copy(alpha = 0.42f),
            colors.surface.copy(alpha = 0.92f),
            colors.primaryContainer.copy(alpha = 0.42f)
        ),
        start = Offset(shimmerTranslate - 320f, 0f),
        end = Offset(shimmerTranslate, 220f)
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 760.dp)
            .testTag("dashboard_skeleton_loader"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 10.dp,
            bottom = 112.dp + navBarBottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = false
    ) {
        // 1. Header Skeleton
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
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(shimmerBrush)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .width(84.dp)
                                .height(11.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(shimmerBrush)
                        )
                        Box(
                            modifier = Modifier
                                .width(156.dp)
                                .height(18.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(shimmerBrush)
                        )
                        Box(
                            modifier = Modifier
                                .width(116.dp)
                                .height(11.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(shimmerBrush)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(shimmerBrush)
                )
            }
        }

        // 2. Hero Spotlight Skeleton
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(162.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline),
                    shadowElevation = 2.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(shimmerBrush)
                    )
                }
                Spacer(modifier = Modifier.height(7.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height(7.dp)
                            .clip(CircleShape)
                            .background(shimmerBrush)
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(shimmerBrush)
                    )
                }
            }
        }

        // 3. Stats Bento Skeleton
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SkeletonSectionHeader(shimmerBrush)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    repeat(2) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(22.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.outline),
                            shadowElevation = 2.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp, horizontal = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(106.dp)
                                        .clip(CircleShape)
                                        .background(shimmerBrush)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(78.dp)
                                        .height(22.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(shimmerBrush)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Your Courses Skeleton
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SkeletonSectionHeader(shimmerBrush)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline),
                    shadowElevation = 2.dp
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        repeat(3) { idx ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(shimmerBrush)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.7f)
                                            .height(14.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(shimmerBrush)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.45f)
                                            .height(10.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(shimmerBrush)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(shimmerBrush)
                                    )
                                }
                            }
                            if (idx < 2) {
                                HorizontalDivider(
                                    color = colors.outline.copy(alpha = 0.55f),
                                    thickness = 1.dp,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Performance Skeleton
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SkeletonSectionHeader(shimmerBrush)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline),
                    shadowElevation = 2.dp
                ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(104.dp)
                                    .clip(CircleShape)
                                    .background(shimmerBrush)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                repeat(3) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(14.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(shimmerBrush)
                                    )
                                }
                            }
                        }
                }
            }
        }

        // 5b. Badges Banner Skeleton
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                shape = RoundedCornerShape(18.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outline),
                shadowElevation = 2.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(shimmerBrush)
                )
            }
        }

        // 6. Quick Access Skeleton
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SkeletonSectionHeader(shimmerBrush)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        repeat(3) {
                            SkeletonQuickTile(shimmerBrush, Modifier.weight(1f))
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        repeat(2) {
                            SkeletonQuickTile(shimmerBrush, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SkeletonSectionHeader(shimmerBrush: Brush) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(104.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(shimmerBrush)
        )
        Box(
            modifier = Modifier
                .width(48.dp)
                .height(14.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(shimmerBrush)
        )
    }
}

@Composable
private fun SkeletonQuickTile(
    shimmerBrush: Brush,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline),
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(shimmerBrush)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(13.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(shimmerBrush)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.5f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(shimmerBrush)
            )
        }
    }
}

@Composable
private fun DashboardHeader(
    greeting: String,
    student: StudentAccount,
    announcementsCount: Int,
    onOpenProfile: () -> Unit,
    onOpenAnnouncements: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            // Larger profile circle matching the full height of Greeting + Name + Subtitle
            Surface(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenProfile)
                    .testTag("profile_avatar_button"),
                shape = CircleShape,
                color = colors.primaryContainer,
                border = BorderStroke(2.dp, colors.primary),
                shadowElevation = 2.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    colors.primaryContainer,
                                    colors.primary.copy(alpha = 0.28f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = student.initials,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = HeroDeepNavy
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = "$greeting,",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                AutoResizeSingleLineName(
                    text = student.name,
                    color = colors.onBackground
                )
                val subtitle = student.courseTitle.ifBlank { student.studentId }
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = HeroOceanBlue,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Notification Bell Button with live unread indicator
        Box(contentAlignment = Alignment.TopEnd) {
            Surface(
                shape = CircleShape,
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outline),
                shadowElevation = 2.dp
            ) {
                IconButton(
                    onClick = onOpenAnnouncements,
                    modifier = Modifier.testTag("dashboard_announcements_button")
                ) {
                    Icon(
                        imageVector = if (announcementsCount > 0) {
                            Icons.Rounded.NotificationsActive
                        } else {
                            Icons.Rounded.NotificationsNone
                        },
                        contentDescription = "Institute Announcements",
                        tint = if (announcementsCount > 0) HeroOceanBlue else colors.onSurface
                    )
                }
            }
            if (announcementsCount > 0) {
                Surface(
                    modifier = Modifier
                        .offset(x = (-2).dp, y = 2.dp)
                        .size(18.dp),
                    shape = CircleShape,
                    color = FlameOrange,
                    border = BorderStroke(1.5.dp, colors.surface)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (announcementsCount > 9) "9+" else "$announcementsCount",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoResizeSingleLineName(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    var fontSizeSp by remember(text) { mutableFloatStateOf(20f) }

    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge.copy(
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp + 4f).sp,
            fontWeight = FontWeight.ExtraBold
        ),
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { result ->
            if (result.didOverflowWidth && fontSizeSp > 12f) {
                fontSizeSp = (fontSizeSp - 1f).coerceAtLeast(12f)
            }
        },
        modifier = modifier
    )
}

@Composable
private fun GuestModeBannerCard(
    onSignInClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.35f)),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("guest_mode_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            colors.primaryContainer.copy(alpha = 0.65f),
                            colors.surface
                        )
                    )
                )
                .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.primary.copy(alpha = 0.16f),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PersonOutline,
                            contentDescription = null,
                            tint = HeroOceanBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Guest Mode",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Progress saved on this device",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(
                onClick = onSignInClick,
                colors = ButtonDefaults.textButtonColors(
                    containerColor = colors.secondary,
                    contentColor = colors.onSecondary
                ),
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("guest_sign_in_banner_button")
            ) {
                Text(
                    text = "Sign In",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun HeroSpotlightCard(
    title: String,
    subtitle: String,
    ctaLabel: String,
    gradientColors: List<Color>,
    ctaTestTag: String,
    subtitleMaxLines: Int = 2,
    icon: ImageVector? = null,
    @DrawableRes iconRes: Int? = null,
    metaPill: String? = null,
    statusPill: String? = null,
    progressSummary: String? = null,
    progressFraction: Float? = null,
    progressPercent: Int = 0,
    progressCaption: String = "Done",
    secondaryCtaLabel: String? = null,
    secondaryCtaTestTag: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val animatedLinearProgress by animateFloatAsState(
        targetValue = (progressFraction ?: 0f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "hero_linear_progress"
    )

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = gradientColors.first(),
        shadowElevation = 5.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(colors = gradientColors))
        ) {
            // Layered decorative geometric light rings for depth and energy
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = size.height * 0.72f,
                    center = Offset(size.width * 0.92f, size.height * 0.22f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f),
                    radius = size.height * 0.45f,
                    center = Offset(size.width * 0.82f, size.height * 0.88f)
                )
                drawCircle(
                    color = Color(0xFFFFC928).copy(alpha = 0.14f),
                    radius = size.height * 0.30f,
                    center = Offset(size.width * 0.12f, size.height * 0.06f)
                )
                drawArc(
                    color = Color.White.copy(alpha = 0.10f),
                    startAngle = 180f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = Offset(size.width * 0.56f, -size.height * 0.25f),
                    size = androidx.compose.ui.geometry.Size(size.height * 1.1f, size.height * 1.1f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Main content row auto-settled vertically inside the compact banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, lineHeight = 22.sp),
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = subtitleMaxLines,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (progressFraction != null && !progressSummary.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(7.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.92f)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color.White.copy(alpha = 0.22f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(animatedLinearProgress.coerceAtLeast(0.04f))
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(colors.secondary)
                                    )
                                }
                                Text(
                                    text = progressSummary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.86f),
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        } else if (!statusPill.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(7.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                            ) {
                                Text(
                                    text = statusPill,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.94f),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    // Right-side frosted glass circular progress / icon medallion
                    Surface(
                        shape = CircleShape,
                        color = colors.surface.copy(alpha = 0.96f),
                        border = BorderStroke(2.dp, Color.White.copy(alpha = 0.55f)),
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(70.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            when {
                                progressFraction != null -> {
                                    HeroMiniProgressRing(
                                        progressFraction = progressFraction,
                                        centerLabel = "$progressPercent%",
                                        caption = progressCaption,
                                        activeColor = if (progressPercent == 100) colors.tertiary else colors.secondary,
                                        trackColor = colors.outline
                                    )
                                }
                                iconRes != null -> {
                                    Icon(
                                        painter = painterResource(id = iconRes),
                                        contentDescription = null,
                                        tint = HeroOceanBlue,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                icon != null -> {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = HeroOceanBlue,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Compact Bottom Action Row: Primary CTA + See All + Lesson Time pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onClick)
                                .testTag(ctaTestTag),
                            shape = RoundedCornerShape(999.dp),
                            color = colors.secondary,
                            shadowElevation = 3.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    start = 13.dp,
                                    end = 4.dp,
                                    top = 4.dp,
                                    bottom = 4.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = ctaLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.onSecondary,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = colors.surface,
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = colors.onSurface,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (!secondaryCtaLabel.isNullOrBlank() && onSecondaryClick != null) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(onClick = onSecondaryClick)
                                    .then(
                                        if (!secondaryCtaTestTag.isNullOrBlank()) {
                                            Modifier.testTag(secondaryCtaTestTag)
                                        } else {
                                            Modifier
                                        }
                                    ),
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.34f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = secondaryCtaLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (!metaPill.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Black.copy(alpha = 0.20f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.92f),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = metaPill,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.94f),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMiniProgressRing(
    progressFraction: Float,
    centerLabel: String,
    caption: String,
    activeColor: Color,
    trackColor: Color
) {
    val target = progressFraction.coerceIn(0f, 1f)
    val animatedProgress = remember { Animatable(0f) }
    LaunchedEffect(target) {
        animatedProgress.animateTo(
            targetValue = target,
            animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
        )
    }
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = Modifier.size(60.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 5.5.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = androidx.compose.ui.geometry.Size(
                width = size.width - strokePx,
                height = size.height - strokePx
            )
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            val sweep = animatedProgress.value
            if (sweep > 0f) {
                drawArc(
                    color = activeColor,
                    startAngle = -90f,
                    sweepAngle = 360f * sweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 13.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = colors.onSurface,
                maxLines = 1,
                softWrap = false
            )
            if (caption.isNotBlank()) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun StatGaugeCard(
    progressFraction: Float,
    valueText: String,
    label: String,
    footerPillText: String,
    footerPillBg: Color,
    footerPillFg: Color,
    icon: ImageVector,
    activeColor: Color,
    accentBorder: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val borderBrush = remember(activeColor, accentBorder) {
        Brush.linearGradient(
            colors = listOf(
                activeColor.copy(alpha = 0.46f),
                accentBorder.copy(alpha = 0.85f),
                activeColor.copy(alpha = 0.32f)
            )
        )
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, borderBrush),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.surface,
                            footerPillBg.copy(alpha = 0.26f)
                        )
                    )
                )
                .padding(vertical = 12.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HorseshoeStatGauge(
                progressFraction = progressFraction,
                valueText = valueText,
                label = label,
                icon = icon,
                activeColor = activeColor,
                trackColor = colors.background,
                size = 106.dp,
                strokeWidth = 8.5.dp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = footerPillBg,
                border = BorderStroke(1.dp, activeColor.copy(alpha = 0.24f))
            ) {
                Text(
                    text = footerPillText,
                    style = MaterialTheme.typography.labelSmall,
                    color = footerPillFg,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

private fun streakTagline(days: Int): String = when {
    days <= 0 -> "Start today"
    days == 1 -> "Great start!"
    days == 2 -> "Keep going!"
    days == 3 -> "On a roll!"
    days == 4 -> "Heating up!"
    days == 5 -> "Strong pace!"
    days == 6 -> "Almost 1 wk!"
    days in 7..13 -> "On fire!"
    days in 14..29 -> "Unstoppable!"
    else -> "True legend!"
}

@Composable
private fun CourseListRow(
    course: Course,
    completedCount: Int,
    totalCount: Int,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val thumbnail = rememberCourseThumbnail(course.thumbnailUrl, course.thumbnailStoragePath)
    val safeTotal = totalCount.coerceAtLeast(1)
    val fraction = if (totalCount > 0) completedCount.toFloat() / safeTotal else 0f
    val percent = if (totalCount > 0) (completedCount * 100) / safeTotal else 0
    val isCompleted = totalCount > 0 && completedCount >= totalCount

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (thumbnail != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.outline),
                modifier = Modifier.size(44.dp)
            ) {
                Image(
                    bitmap = thumbnail,
                    contentDescription = course.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            CategoryIconBadge(category = course.category, size = 44.dp)
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = course.title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val metaLine = buildString {
                if (totalCount > 0) {
                    append("$completedCount/$totalCount lessons")
                } else {
                    append("Lessons coming soon")
                }
                if (course.estimatedHours.isNotBlank()) {
                    append(" • ")
                    append(course.estimatedHours)
                }
            }
            Text(
                text = metaLine,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.background)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isCompleted) colors.tertiary else colors.primary)
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isCompleted) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Completed",
                    tint = colors.tertiary,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (completedCount > 0) colors.primaryContainer else colors.background
                ) {
                    Text(
                        text = if (completedCount > 0) "$percent%" else "Start",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (completedCount > 0) HeroDeepNavy else HeroOceanBlue,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun PerformanceMasteryCard(
    analytics: LearningAnalytics,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val borderBrush = remember(colors.primary, colors.outline, colors.tertiary) {
        Brush.linearGradient(
            colors = listOf(
                colors.primary.copy(alpha = 0.38f),
                colors.outline,
                colors.tertiary.copy(alpha = 0.30f)
            )
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, borderBrush),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.surface,
                            colors.surfaceContainerLow.copy(alpha = 0.38f)
                        )
                    )
                )
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ConcentricPerformanceRings(
                outerProgress = analytics.overallProgressPercent / 100f,
                middleProgress = analytics.averageTestScorePercent / 100f,
                innerProgress = (analytics.weeklyTotalActivities / 7f).coerceIn(0f, 1f),
                size = 104.dp
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                PerformanceMetricRow(
                    dotColor = colors.primary,
                    label = "Courses",
                    valueText = "${analytics.overallProgressPercent}%",
                    progress = analytics.overallProgressPercent / 100f
                )
                PerformanceMetricRow(
                    dotColor = colors.secondary,
                    label = "Mock Tests",
                    valueText = "${analytics.averageTestScorePercent}%",
                    progress = analytics.averageTestScorePercent / 100f
                )
                PerformanceMetricRow(
                    dotColor = colors.tertiary,
                    label = "Weekly Goal",
                    valueText = "${analytics.weeklyTotalActivities}/7",
                    progress = (analytics.weeklyTotalActivities / 7f).coerceIn(0f, 1f)
                )
            }
        }
    }
}

@Composable
private fun AchievementsBannerCard(
    unlockedCount: Int,
    totalCount: Int,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val borderBrush = remember(colors.secondary, colors.outline) {
        Brush.linearGradient(
            colors = listOf(
                colors.secondary.copy(alpha = 0.40f),
                colors.outline,
                colors.secondary.copy(alpha = 0.22f)
            )
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("dashboard_badges_card"),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, borderBrush),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.surface,
                            colors.secondaryContainer.copy(alpha = 0.14f)
                        )
                    )
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.secondaryContainer,
                    border = BorderStroke(1.dp, GoldBadgeText.copy(alpha = 0.16f)),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = GoldBadgeText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Achievements & Badges",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$unlockedCount of $totalCount Badges Unlocked",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = colors.secondaryContainer
                ) {
                    Text(
                        text = "$unlockedCount/$totalCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldBadgeText,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "View Achievements",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun PerformanceMetricRow(
    dotColor: Color,
    label: String,
    valueText: String,
    progress: Float
) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(colors.outline.copy(alpha = 0.65f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(dotColor)
            )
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
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
            color = colors.onBackground,
            fontWeight = FontWeight.ExtraBold
        )
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onAction)
                .testTag(actionTag)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = actionText,
                style = MaterialTheme.typography.labelLarge,
                color = HeroOceanBlue,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(1.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = HeroOceanBlue,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun QuickAccessTile(
    title: String,
    subtitle: String,
    containerColor: Color,
    iconTint: Color,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    icon: ImageVector? = null,
    @DrawableRes iconRes: Int? = null,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val borderBrush = remember(accentColor) {
        Brush.linearGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.52f),
                accentColor.copy(alpha = 0.20f),
                accentColor.copy(alpha = 0.42f)
            )
        )
    }
    Surface(
        modifier = modifier
            .testTag(testTag)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, borderBrush),
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = containerColor,
                border = BorderStroke(1.dp, iconTint.copy(alpha = 0.18f)),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (iconRes != null) {
                        Icon(
                            painter = painterResource(id = iconRes),
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(20.dp)
                        )
                    } else if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, lineHeight = 17.sp),
                color = colors.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AnnouncementsDialog(
    announcements: List<Announcement>,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = colors.primaryContainer,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Campaign,
                            contentDescription = null,
                            tint = HeroOceanBlue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Institute Notices",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (announcements.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.background,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsNone,
                                contentDescription = null,
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "You're all caught up!",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "No institute notices yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    announcements.forEach { notice ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.background,
                            border = BorderStroke(1.dp, colors.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(13.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusPill(
                                        text = notice.tag,
                                        containerColor = colors.primaryContainer,
                                        contentColor = HeroDeepNavy
                                    )
                                    if (notice.dateLabel.isNotBlank()) {
                                        Text(
                                            text = notice.dateLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = notice.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(3.dp))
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
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                )
            ) {
                Text("Close", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun DashboardScreenPreview() {
    FireSafetyTheme {
        DashboardScreen(
            student = StudentAccount(
                studentId = "FS-2026-042",
                name = "Mohammad Iftikharuddin Siddiqui",
                courseTitle = "Local Device Progress",
                isGuest = true
            ),
            courses = listOf(
                Course(
                    id = "c1",
                    title = "Industrial Fire Prevention",
                    category = CourseCategory.FIRE_PREVENTION,
                    subtitle = "Core industrial suppression & evacuation",
                    estimatedHours = "6 hrs",
                    lessons = listOf(
                        LessonItem(
                            id = "l1",
                            courseId = "c1",
                            orderNumber = 1,
                            subjectName = "Basics",
                            title = "Fire Triangle & Fuel Classes",
                            durationLabel = "12 min",
                            durationMinutes = 12
                        ),
                        LessonItem(
                            id = "l2",
                            courseId = "c1",
                            orderNumber = 2,
                            subjectName = "Safety",
                            title = "Class C Electrical Fires",
                            durationLabel = "15 min",
                            durationMinutes = 15
                        )
                    )
                ),
                Course(
                    id = "c2",
                    title = "First Aid & Trauma Care",
                    category = CourseCategory.FIRST_AID,
                    subtitle = "Emergency medical response",
                    estimatedHours = "4 hrs",
                    lessons = listOf(
                        LessonItem(
                            id = "l3",
                            courseId = "c2",
                            orderNumber = 1,
                            subjectName = "CPR",
                            title = "Primary Survey & CPR",
                            durationLabel = "18 min",
                            durationMinutes = 18
                        )
                    )
                )
            ),
            mockTests = listOf(
                MockTest(
                    id = "t1",
                    title = "Fire Readiness Mock Exam",
                    description = "Timed practice",
                    estimatedMinutes = 20,
                    questionCount = 25
                )
            ),
            liveClassesCount = 2,
            certificatesCount = 1,
            notesCount = 4,
            announcements = listOf(
                Announcement(
                    id = "a1",
                    title = "Practical Fire Drill Schedule",
                    dateLabel = "Today",
                    message = "Batch A practical drill starts at 10:00 AM at the main training yard.",
                    tag = "Drill"
                )
            ),
            isCatalogLoading = false,
            completedLessonIds = setOf("l1"),
            analytics = LearningAnalytics(
                totalLessonsCompleted = 1,
                totalLessonsAvailable = 3,
                overallProgressPercent = 33,
                completedCoursesCount = 0,
                totalCoursesCount = 2,
                currentStreakDays = 4,
                weeklyTotalActivities = 5,
                weeklyDays = listOf(
                    DayActivity("Mon", 1, false),
                    DayActivity("Tue", 2, false),
                    DayActivity("Wed", 0, false),
                    DayActivity("Thu", 1, false),
                    DayActivity("Fri", 1, true),
                    DayActivity("Sat", 0, false),
                    DayActivity("Sun", 0, false)
                ),
                averageTestScorePercent = 84,
                passedTestsCount = 2,
                totalTestsCount = 2,
                achievements = listOf(
                    AchievementBadge("b1", "First Spark", "Completed first lesson", true),
                    AchievementBadge("b2", "Quiz Pro", "Scored 80%+", true),
                    AchievementBadge("b3", "Safety Master", "Finish all courses", false)
                )
            ),
            onOpenProfile = {},
            onOpenCourses = {},
            onOpenCourseDetail = {},
            onOpenLesson = { _, _ -> },
            onOpenStudyMaterials = { _, _ -> },
            onOpenTests = {},
            onOpenResults = {},
            onOpenProgress = {},
            onOpenLiveClasses = {},
            onOpenCertificates = {},
            onOpenNotes = {}
        )
    }
}

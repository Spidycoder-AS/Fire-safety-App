package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Course
import com.example.data.model.CourseCategory
import com.example.ui.components.BrandCard
import com.example.ui.components.CircularProgressGauge
import com.example.ui.components.CourseIllustrationBanner
import com.example.ui.components.PrimaryYellowButton
import com.example.ui.components.StatusPill
import com.example.ui.components.categoryIcon
import com.example.ui.components.rememberCourseThumbnail

@Composable
fun CoursesScreen(
    courses: List<Course>,
    isLoading: Boolean = false,
    completedLessonIds: Set<String>,
    selectedCategory: CourseCategory?,
    onSelectCategory: (CourseCategory?) -> Unit,
    onRefresh: () -> Unit = {},
    onOpenCourse: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    var searchQuery by remember { mutableStateOf("") }
    val allLessonsCount = remember(courses) { courses.sumOf { it.lessons.size } }

    val filteredCourses = remember(courses, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        courses.filter { course ->
            val matchesCat = selectedCategory == null || course.category == selectedCategory
            val matchesQuery = q.isBlank() ||
                course.title.lowercase().contains(q) ||
                course.subtitle.lowercase().contains(q) ||
                course.category.label.lowercase().contains(q) ||
                course.lessons.any { lesson ->
                    lesson.subjectName.lowercase().contains(q) ||
                        lesson.title.lowercase().contains(q)
                }
            matchesCat && matchesQuery
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Courses",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.onBackground
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outline)
                    ) {
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("courses_refresh_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.primary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Refresh courses",
                                    tint = colors.primary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = "Search courses...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search courses",
                            tint = colors.primary
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.testTag("courses_search_clear")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = colors.onSurfaceVariant
                                )
                            }
                        }
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = { focusManager.clearFocus() }
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("courses_search_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = colors.outline,
                        focusedContainerColor = colors.surface,
                        unfocusedContainerColor = colors.surface,
                        focusedTextColor = colors.onSurface,
                        unfocusedTextColor = colors.onSurface,
                        cursorColor = colors.primary
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(
                        text = "${courses.size} Courses",
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                        icon = Icons.Rounded.MenuBook
                    )
                    StatusPill(
                        text = "$allLessonsCount Lessons",
                        containerColor = colors.surface,
                        contentColor = colors.onSurface
                    )
                    StatusPill(
                        text = "${completedLessonIds.size} Done",
                        containerColor = colors.tertiaryContainer,
                        contentColor = colors.onTertiaryContainer
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = colors.surface,
                shadowElevation = 3.dp
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 108.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(40.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(colors.outline)
                            )
                        }
                    }

                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            item {
                                CategoryShortcutCircle(
                                    label = "All",
                                    icon = Icons.Rounded.Apps,
                                    selected = selectedCategory == null,
                                    accentBg = colors.surfaceContainerLow,
                                    accentTint = colors.primary,
                                    onClick = { onSelectCategory(null) }
                                )
                            }
                            items(CourseCategory.entries) { category ->
                                val selected = selectedCategory == category
                                val (bg, tint) = when (category) {
                                    CourseCategory.FIRE_PREVENTION -> colors.secondaryContainer to colors.onSecondaryContainer
                                    CourseCategory.EXTINGUISHING_EQUIPMENT -> colors.primaryContainer to colors.primary
                                    CourseCategory.INDUSTRIAL_SAFETY -> colors.surfaceContainerLow to colors.primary
                                    CourseCategory.FIRST_AID -> colors.tertiaryContainer to colors.tertiary
                                    CourseCategory.EMERGENCY_RESPONSE -> colors.primaryContainer to colors.primary
                                }
                                CategoryShortcutCircle(
                                    label = categoryShortLabel(category),
                                    icon = categoryIcon(category),
                                    selected = selected,
                                    accentBg = bg,
                                    accentTint = tint,
                                    onClick = { onSelectCategory(if (selected) null else category) }
                                )
                            }
                        }
                    }

                    if (searchQuery.isNotBlank() || selectedCategory != null) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${filteredCourses.size} Matching",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                TextButton(onClick = {
                                    onSelectCategory(null)
                                    searchQuery = ""
                                    focusManager.clearFocus()
                                }) {
                                    Text(
                                        text = "Reset",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    if (courses.isEmpty()) {
                        item {
                            BrandCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("courses_empty_catalog_card")
                            ) {
                                Text(
                                    text = if (isLoading) "Loading Courses..." else "No Courses Yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (isLoading) {
                                        "Syncing catalog..."
                                    } else {
                                        "Published courses appear here."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                                if (!isLoading) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    PrimaryYellowButton(
                                        text = "Refresh",
                                        icon = Icons.Rounded.Refresh,
                                        fullWidth = false,
                                        onClick = onRefresh,
                                        modifier = Modifier.testTag("courses_empty_refresh_button")
                                    )
                                }
                            }
                        }
                    } else if (filteredCourses.isEmpty()) {
                        item {
                            BrandCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "No matching courses",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Try another keyword or reset filters.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                PrimaryYellowButton(
                                    text = "Reset",
                                    fullWidth = false,
                                    onClick = {
                                        searchQuery = ""
                                        onSelectCategory(null)
                                        focusManager.clearFocus()
                                    }
                                )
                            }
                        }
                    } else {
                        itemsIndexed(filteredCourses, key = { _, item -> item.id }) { index, course ->
                            StyledCourseCard(
                                course = course,
                                index = index,
                                completedLessonIds = completedLessonIds,
                                onClick = { onOpenCourse(course.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun categoryShortLabel(category: CourseCategory): String = when (category) {
    CourseCategory.FIRE_PREVENTION -> "Prevention"
    CourseCategory.EXTINGUISHING_EQUIPMENT -> "Extinguisher"
    CourseCategory.INDUSTRIAL_SAFETY -> "Industrial"
    CourseCategory.FIRST_AID -> "First Aid"
    CourseCategory.EMERGENCY_RESPONSE -> "Emergency"
}

@Composable
private fun CategoryShortcutCircle(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accentBg: androidx.compose.ui.graphics.Color,
    accentTint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = if (selected) colors.primary else accentBg,
            border = BorderStroke(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) colors.primary else colors.outline
            ),
            modifier = Modifier.size(56.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (selected) colors.onPrimary else accentTint,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) colors.primary else colors.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
private fun StyledCourseCard(
    course: Course,
    index: Int,
    completedLessonIds: Set<String>,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val completedCount = course.lessons.count { it.id in completedLessonIds }
    val totalCount = course.lessons.size.coerceAtLeast(1)
    val fraction = if (course.lessons.isEmpty()) 0f else (completedCount.toFloat() / totalCount).coerceIn(0f, 1f)
    val percent = if (course.lessons.isEmpty()) 0 else (completedCount * 100) / totalCount
    val animatedBar = remember { Animatable(0f) }
    LaunchedEffect(fraction) {
        animatedBar.animateTo(
            targetValue = fraction,
            animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing)
        )
    }

    val washColors = if (index % 2 == 0) {
        listOf(colors.primaryContainer, colors.surfaceContainerLow)
    } else {
        listOf(colors.secondaryContainer, colors.surface)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("course_card_${course.id}"),
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outline),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(washColors))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = categoryShortLabel(course.category),
                    containerColor = colors.surface,
                    contentColor = colors.onSurface,
                    icon = categoryIcon(course.category)
                )
                StatusPill(
                    text = when {
                        course.lessons.isEmpty() -> "No Lessons"
                        percent == 100 -> "Completed"
                        else -> "$percent%"
                    },
                    containerColor = if (percent == 100 && course.lessons.isNotEmpty()) {
                        colors.tertiaryContainer
                    } else {
                        colors.surface
                    },
                    contentColor = if (percent == 100 && course.lessons.isNotEmpty()) {
                        colors.onTertiaryContainer
                    } else {
                        colors.primary
                    }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            val thumbnailBitmap = rememberCourseThumbnail(
                thumbnailUrl = course.thumbnailUrl,
                thumbnailStoragePath = course.thumbnailStoragePath
            )
            if (thumbnailBitmap != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(128.dp)
                ) {
                    Image(
                        bitmap = thumbnailBitmap,
                        contentDescription = "${course.title} cover image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            Text(
                text = course.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (course.subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = course.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            LinearProgressIndicator(
                progress = { animatedBar.value },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = if (percent == 100) colors.tertiary else colors.primary,
                trackColor = colors.surface
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (course.lessons.isEmpty()) {
                        course.estimatedHours
                    } else {
                        "$completedCount/${course.lessons.size} lessons • ${course.estimatedHours}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Open course",
                    tint = colors.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun CourseDetailScreen(
    courseId: String,
    courses: List<Course>,
    completedLessonIds: Set<String>,
    onOpenLesson: (courseId: String, lessonIndex: Int) -> Unit,
    onOpenStudyMaterials: (courseId: String, lessonIndex: Int) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val colors = MaterialTheme.colorScheme
    val course = courses.firstOrNull { it.id == courseId }

    if (course == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            BrandCard(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .testTag("course_unavailable_card")
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.primaryContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.MenuBook,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Course Unavailable",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "This course is unavailable.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                PrimaryYellowButton(
                    text = "Back",
                    onClick = onBack,
                    modifier = Modifier.testTag("course_unavailable_back_button")
                )
            }
        }
        return
    }

    val doneCount = course.lessons.count { it.id in completedLessonIds }
    val totalCount = course.lessons.size.coerceAtLeast(1)
    val percent = if (course.lessons.isEmpty()) 0 else (doneCount * 100) / totalCount
    val nextLessonIndex = course.lessons.indexOfFirst { it.id !in completedLessonIds }
        .let { if (it >= 0) it else 0 }

    val modulesById = remember(course) { course.modules.associateBy { it.id } }
    val groupedLessons = remember(course, modulesById) {
        course.lessons.withIndex().groupBy { indexed ->
            modulesById[indexed.value.moduleId]?.title?.takeIf { it.isNotBlank() }
                ?: indexed.value.subjectName
        }
    }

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
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outline)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("course_detail_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = colors.onSurface
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Course Details",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onBackground
                    )
                }
            }

            item {
                CourseIllustrationBanner(
                    category = course.category,
                    title = course.title,
                    subtitle = course.category.label,
                    badgeText = "${course.lessons.size} Lessons • ${course.estimatedHours}",
                    thumbnailUrl = course.thumbnailUrl,
                    thumbnailStoragePath = course.thumbnailStoragePath
                )
            }

            item {
                BrandCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressGauge(
                            progressFraction = if (course.lessons.isEmpty()) 0f else doneCount.toFloat() / totalCount,
                            centerLabel = "$percent%",
                            caption = "Done",
                            activeColor = colors.tertiary,
                            trackColor = colors.background,
                            size = 72.dp,
                            strokeWidth = 7.dp
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Overview",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            val overviewCopy = course.overview.ifBlank { course.subtitle }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = overviewCopy.ifBlank { "$doneCount of ${course.lessons.size} lessons done" },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (course.lessons.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        PrimaryYellowButton(
                            text = if (doneCount > 0) "Continue" else "Start",
                            onClick = { onOpenLesson(course.id, nextLessonIndex) },
                            trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                            modifier = Modifier.testTag("course_start_learning_button")
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Lessons",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onBackground
                )
            }

            if (course.lessons.isEmpty()) {
                item {
                    BrandCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("course_empty_lessons_card")
                    ) {
                        Text(
                            text = "No Lessons Yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Lessons appear here once published.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            } else {
                groupedLessons.forEach { (groupTitle, indexedLessons) ->
                    item(key = "subject_$groupTitle") {
                        Text(
                            text = groupTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    items(indexedLessons, key = { it.value.id }) { indexed ->
                        val idx = indexed.index
                        val lesson = indexed.value
                        val isCompleted = lesson.id in completedLessonIds
                        val hasPdf = lesson.pdfStoragePath != null || lesson.pdfMaterial != null

                        BrandCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("lesson_row_${lesson.id}"),
                            onClick = { onOpenLesson(course.id, idx) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isCompleted) colors.tertiaryContainer else colors.primaryContainer,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.PlayCircleOutline,
                                            contentDescription = null,
                                            tint = if (isCompleted) colors.tertiary else colors.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${idx + 1}. ${lesson.title}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.onSurface,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = lesson.durationLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurfaceVariant
                                        )
                                        if (isCompleted) {
                                            StatusPill(
                                                text = "Completed",
                                                containerColor = colors.tertiaryContainer,
                                                contentColor = colors.onTertiaryContainer
                                            )
                                        }
                                    }
                                }
                                if (hasPdf) {
                                    IconButton(
                                        onClick = { onOpenStudyMaterials(course.id, idx) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PictureAsPdf,
                                            contentDescription = "Open PDF study material",
                                            tint = colors.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

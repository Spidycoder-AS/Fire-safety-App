package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Course
import com.example.data.model.LearningAnalytics
import com.example.ui.components.BrandCard
import com.example.ui.components.CircularProgressGauge
import com.example.ui.components.PrimaryYellowButton
import com.example.ui.components.StatusPill
import com.example.ui.components.categoryIcon
import com.example.ui.components.formatCompactCount

@Composable
fun ProgressScreen(
    courses: List<Course>,
    analytics: LearningAnalytics,
    completedLessonIds: Set<String>,
    onOpenCourseDetail: (String) -> Unit,
    onOpenCourses: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val colors = MaterialTheme.colorScheme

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
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 104.dp),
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
                            modifier = Modifier.testTag("progress_back_button")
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
                        text = "Progress",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            item {
                BrandCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("progress_summary_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressGauge(
                            progressFraction = analytics.overallProgressPercent / 100f,
                            centerLabel = "${analytics.overallProgressPercent}%",
                            caption = "Overall",
                            activeColor = colors.primary,
                            trackColor = colors.background,
                            size = 92.dp,
                            strokeWidth = 9.dp
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusPill(
                                text = "${analytics.completedCoursesCount}/${analytics.totalCoursesCount} Courses",
                                containerColor = colors.primaryContainer,
                                contentColor = colors.onPrimaryContainer,
                                icon = Icons.Rounded.Timeline
                            )
                            Text(
                                text = "${formatCompactCount(analytics.totalLessonsCompleted)}/${formatCompactCount(analytics.totalLessonsAvailable)} lessons done",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Courses",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${courses.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            if (courses.isEmpty()) {
                item {
                    BrandCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("progress_empty_courses_card")
                    ) {
                        Text(
                            text = "No Courses Yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Published course progress appears here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(courses, key = { it.id }) { course ->
                    val doneCount = course.lessons.count { it.id in completedLessonIds }
                    val totalCount = course.lessons.size.coerceAtLeast(1)
                    val fraction = if (course.lessons.isEmpty()) 0f else (doneCount.toFloat() / totalCount).coerceIn(0f, 1f)
                    val percent = if (course.lessons.isEmpty()) 0 else (doneCount * 100) / totalCount
                    val isCompleted = course.lessons.isNotEmpty() && percent == 100

                    val barAnim = remember(fraction) { Animatable(0f) }
                    LaunchedEffect(fraction) {
                        barAnim.animateTo(
                            targetValue = fraction,
                            animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
                        )
                    }

                    BrandCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("course_progress_card_${course.id}"),
                        onClick = { onOpenCourseDetail(course.id) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.primaryContainer,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = categoryIcon(course.category),
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = course.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = course.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            StatusPill(
                                text = "$percent%",
                                containerColor = if (isCompleted) colors.tertiaryContainer else colors.primaryContainer,
                                contentColor = if (isCompleted) colors.onTertiaryContainer else colors.onPrimaryContainer
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        LinearProgressIndicator(
                            progress = { barAnim.value },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = if (isCompleted) colors.tertiary else colors.primary,
                            trackColor = colors.background
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MenuBook,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "$doneCount of ${course.lessons.size} Lessons",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (isCompleted) "Completed" else "Continue",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    PrimaryYellowButton(
                        text = "Browse Courses",
                        fullWidth = false,
                        onClick = onOpenCourses,
                        modifier = Modifier.testTag("explore_courses_from_progress")
                    )
                }
            }
        }
    }
}

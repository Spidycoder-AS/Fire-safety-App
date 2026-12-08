package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Course
import com.example.data.remote.AuthenticatedMediaLoader
import com.example.ui.components.BrandCard
import com.example.ui.components.PrimaryYellowButton
import com.example.ui.components.StatusPill
import com.example.ui.components.VideoPlayerComponent
import java.io.File

@Composable
fun LessonPlayerScreen(
    courseId: String,
    lessonIndex: Int,
    courses: List<Course>,
    completedLessonIds: Set<String>,
    onSelectLesson: (Int) -> Unit,
    onToggleCompleted: (lessonId: String, courseId: String, completed: Boolean) -> Unit,
    onOpenStudyMaterials: (courseId: String, lessonIndex: Int) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val course = courses.firstOrNull { it.id == courseId }

    if (course == null || lessonIndex !in course.lessons.indices) {
        val unavailableTitle = if (course == null) "Course Unavailable" else "Lesson Unavailable"
        val unavailableBody = if (course == null) {
            "Course not found or unavailable."
        } else {
            "Lesson not found."
        }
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
                    .testTag("lesson_unavailable_card")
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.primaryContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = unavailableTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = unavailableBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                PrimaryYellowButton(
                    text = "Back",
                    onClick = onBack,
                    modifier = Modifier.testTag("lesson_unavailable_back_button")
                )
            }
        }
        return
    }

    val safeIndex = lessonIndex
    val lesson = course.lessons[safeIndex]
    val isCompleted = lesson.id in completedLessonIds
    val hasPdfSlot = !lesson.pdfStoragePath.isNullOrBlank() || lesson.pdfMaterial != null
    val pdfPath = lesson.pdfStoragePath?.trim()?.takeIf { it.isNotBlank() }
    val canLoadPdfOffline = remember(lesson.id, pdfPath) {
        AuthenticatedMediaLoader.canResolvePdfOffline(context, pdfPath)
    }
    val isPdfCachedOffline = remember(lesson.id, pdfPath) {
        canLoadPdfOffline
    }

    var inlinePdfFile by remember(lesson.id, pdfPath) { mutableStateOf<File?>(null) }
    var isLoadingInlinePdf by remember(lesson.id, pdfPath) { mutableStateOf(false) }

    LaunchedEffect(lesson.id, pdfPath) {
        if (pdfPath == null) {
            inlinePdfFile = null
            isLoadingInlinePdf = false
            return@LaunchedEffect
        }
        if (!canLoadPdfOffline && !AuthenticatedMediaLoader.hasActiveInternetConnection(context)) {
            inlinePdfFile = null
            isLoadingInlinePdf = false
            return@LaunchedEffect
        }
        isLoadingInlinePdf = true
        val res = AuthenticatedMediaLoader.downloadPdfToCache(
            context = context,
            storagePath = pdfPath,
            forceRefresh = false
        )
        inlinePdfFile = res.getOrNull()
        isLoadingInlinePdf = false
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
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = colors.primary,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(colors.primary, colors.primaryContainer)
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = colors.surface.copy(alpha = 0.92f)
                            ) {
                                IconButton(
                                    onClick = onBack,
                                    modifier = Modifier.testTag("lesson_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = colors.onSurface
                                    )
                                }
                            }
                            StatusPill(
                                text = "Lesson ${safeIndex + 1} of ${course.lessons.size}",
                                containerColor = colors.surface.copy(alpha = 0.92f),
                                contentColor = colors.onSurface
                            )
                            Spacer(modifier = Modifier.size(48.dp))
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        VideoPlayerComponent(
                            lessonId = lesson.id,
                            durationLabel = lesson.durationLabel,
                            fallbackDurationMinutes = lesson.durationMinutes,
                            videoStoragePath = lesson.videoStoragePath,
                            videoExternalUrl = lesson.videoExternalUrl
                        )
                    }
                }
            }

            item {
                BrandCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = lesson.subjectName,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        if (isCompleted) {
                            StatusPill(
                                text = "Completed",
                                containerColor = colors.tertiaryContainer,
                                contentColor = colors.onTertiaryContainer
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = lesson.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onSurface,
                        modifier = Modifier.testTag("lesson_topic_title")
                    )
                    if (lesson.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = lesson.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            onToggleCompleted(lesson.id, course.id, !isCompleted)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("toggle_lesson_complete_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isCompleted) colors.tertiaryContainer else colors.primaryContainer,
                            contentColor = if (isCompleted) colors.onTertiaryContainer else colors.onPrimaryContainer
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                    ) {
                        Icon(
                            imageVector = if (isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isCompleted) "Completed" else "Mark Complete",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            item {
                val pdf = lesson.pdfMaterial
                val fileLabel = pdf?.fileName?.ifBlank { null }
                    ?: pdfPath?.substringAfterLast('/')
                BrandCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lesson_study_notes_section")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.primaryContainer,
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureAsPdf,
                                    contentDescription = "Study Notes PDF",
                                    tint = colors.primary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Study Notes (PDF)",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when {
                                    hasPdfSlot && fileLabel != null -> fileLabel
                                    hasPdfSlot -> "Attached PDF notes"
                                    else -> "No PDF notes attached yet"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isPdfCachedOffline) {
                            StatusPill(
                                text = "Offline Ready",
                                containerColor = colors.tertiaryContainer,
                                contentColor = colors.onTertiaryContainer
                            )
                        }
                    }

                    if (hasPdfSlot) {
                        Spacer(modifier = Modifier.height(14.dp))
                        PrimaryYellowButton(
                            text = "Open PDF Notes",
                            fullWidth = true,
                            onClick = { onOpenStudyMaterials(course.id, safeIndex) },
                            icon = Icons.Rounded.Description,
                            modifier = Modifier.testTag("open_pdf_notes_button")
                        )
                        val loadedPdf = inlinePdfFile
                        if (isLoadingInlinePdf && loadedPdf == null) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Rendering PDF preview...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        } else if (loadedPdf != null) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("lesson_inline_pdf_viewer")
                            ) {
                                InAppPdfViewer(
                                    file = loadedPdf,
                                    fallbackSections = pdf?.sections.orEmpty()
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Lessons (${course.lessons.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground
                )
            }

            itemsIndexed(course.lessons, key = { _, item -> item.id }) { idx, item ->
                val isCurrent = idx == safeIndex
                val itemDone = item.id in completedLessonIds
                val bg = if (isCurrent) colors.secondary else colors.surface
                val border = if (isCurrent) colors.secondary else colors.outline

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectLesson(idx) },
                    shape = RoundedCornerShape(16.dp),
                    color = bg,
                    border = BorderStroke(1.dp, border),
                    shadowElevation = if (isCurrent) 2.dp else 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${idx + 1}.",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isCurrent) colors.onSecondary else colors.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isCurrent) colors.onSecondary else colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.durationLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isCurrent) colors.onSecondary.copy(alpha = 0.8f) else colors.onSurfaceVariant
                            )
                        }
                        if (itemDone) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Completed",
                                tint = if (isCurrent) colors.onSecondary else colors.tertiary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { if (safeIndex > 0) onSelectLesson(safeIndex - 1) },
                        enabled = safeIndex > 0,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("previous_lesson_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.outline),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.surface,
                            contentColor = colors.onSurface
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Previous")
                    }

                    Button(
                        onClick = {
                            if (safeIndex < course.lessons.lastIndex) {
                                onSelectLesson(safeIndex + 1)
                            } else {
                                onBack()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("next_lesson_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.secondary,
                            contentColor = colors.onSecondary
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                    ) {
                        Text(
                            text = if (safeIndex < course.lessons.lastIndex) "Next" else "Finish",
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

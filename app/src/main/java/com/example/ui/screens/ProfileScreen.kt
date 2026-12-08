package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Course
import com.example.data.model.LearningAnalytics
import com.example.data.model.StudentAccount
import com.example.data.model.TestAttemptWithAnswers
import com.example.ui.components.BrandCard
import com.example.ui.components.HorseshoeStatGauge
import com.example.ui.components.StatusPill
import com.example.ui.components.WeeklyActivityChart
import com.example.ui.components.categoryIcon

@Composable
fun ProfileScreen(
    student: StudentAccount,
    courses: List<Course>,
    liveClassesCount: Int,
    certificatesCount: Int,
    notesCount: Int,
    analytics: LearningAnalytics,
    completedLessonIds: Set<String>,
    completedAttempts: List<TestAttemptWithAnswers>,
    isChangingPassword: Boolean = false,
    passwordChangeError: String? = null,
    onClearPasswordChangeError: () -> Unit = {},
    onChangePassword: (currentPassword: String, newPassword: String, onSuccess: () -> Unit) -> Unit = { _, _, _ -> },
    onOpenCourses: () -> Unit,
    onOpenCourseDetail: (String) -> Unit,
    onViewResults: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenLiveClasses: () -> Unit,
    onOpenCertificates: () -> Unit,
    onOpenNotes: () -> Unit,
    onLogout: () -> Unit,
    onSignInClick: () -> Unit = onLogout
) {
    val colors = MaterialTheme.colorScheme
    var showAccountSyncDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showPasswordUpdatedDialog by remember { mutableStateOf(false) }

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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Profile",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.onBackground
                    )
                    StatusPill(
                        text = student.studentId,
                        containerColor = colors.surface,
                        contentColor = colors.primary
                    )
                }
            }

            item {
                BrandCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = colors.primary,
                            border = BorderStroke(3.dp, colors.primaryContainer),
                            modifier = Modifier.size(60.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = student.initials,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.onPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = student.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = student.courseTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(
                                    text = student.batchLabel,
                                    containerColor = colors.primaryContainer,
                                    contentColor = colors.onPrimaryContainer
                                )
                                StatusPill(
                                    text = if (student.isGuest) {
                                        "On-Device Only"
                                    } else {
                                        "${student.approvalStatus.name} • ${student.accountStatus.name}"
                                    },
                                    containerColor = colors.tertiaryContainer,
                                    contentColor = colors.onTertiaryContainer
                                )
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline),
                    shadowElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceContainerLow)
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Weekly Activity",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            StatusPill(
                                text = "Last 7 Days",
                                containerColor = colors.surface,
                                contentColor = colors.onSurfaceVariant
                            )
                        }

                            Spacer(modifier = Modifier.height(14.dp))

                            WeeklyActivityChart(
                                days = analytics.weeklyDays,
                                barHeight = 96.dp
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = CircleShape,
                                        color = colors.surface,
                                        border = BorderStroke(1.dp, colors.outline),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.MenuBook,
                                                contentDescription = null,
                                                tint = colors.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${analytics.totalLessonsCompleted} Lessons",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.onSurface,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = CircleShape,
                                        color = colors.primary,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.LocalFireDepartment,
                                                contentDescription = null,
                                                tint = colors.onPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${analytics.currentStreakDays}d Streak • ${analytics.weeklyTotalActivities} tasks",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.onSurface,
                                        fontWeight = FontWeight.SemiBold
                                    )
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BrandCard(
                        modifier = Modifier.weight(1f),
                        onClick = onOpenCourses
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            HorseshoeStatGauge(
                                progressFraction = analytics.overallProgressPercent / 100f,
                                valueText = "${analytics.overallProgressPercent}%",
                                label = "Done",
                                icon = Icons.Rounded.MenuBook,
                                activeColor = colors.secondary,
                                trackColor = colors.background,
                                size = 96.dp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Courses",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${analytics.totalLessonsCompleted}/${analytics.totalLessonsAvailable} lessons",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }

                    BrandCard(
                        modifier = Modifier.weight(1f),
                        onClick = onViewResults
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            HorseshoeStatGauge(
                                progressFraction = analytics.averageTestScorePercent / 100f,
                                valueText = "${analytics.averageTestScorePercent}%",
                                label = "Average",
                                icon = Icons.Rounded.Verified,
                                activeColor = colors.primary,
                                trackColor = colors.background,
                                size = 96.dp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Mock Tests",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${analytics.passedTestsCount}/${analytics.totalTestsCount} passed",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1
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
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onBackground
                    )
                    TextButton(onClick = onOpenCourses) {
                        Text(
                            text = "See All",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (courses.isEmpty()) {
                item {
                    BrandCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "No Courses Yet",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Published courses appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(courses, key = { it.id }) { course ->
                    val done = course.lessons.count { it.id in completedLessonIds }
                    val total = course.lessons.size.coerceAtLeast(1)
                    val pct = if (course.lessons.isEmpty()) 0 else (done * 100) / total

                    BrandCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        onClick = { onOpenCourseDetail(course.id) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.primaryContainer,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = categoryIcon(course.category),
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(20.dp)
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
                                    text = "$done/${course.lessons.size} Lessons • $pct%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Open ${course.title}",
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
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
                            text = "Achievements",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${analytics.achievements.count { it.unlocked }}/${analytics.achievements.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        analytics.achievements.forEach { badge ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (badge.unlocked) colors.secondaryContainer else colors.background,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (badge.unlocked) Icons.Rounded.EmojiEvents else Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = if (badge.unlocked) colors.onSecondaryContainer else colors.onSurfaceVariant,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = badge.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.onSurface,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = badge.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    text = if (badge.unlocked) "Unlocked" else "Locked",
                                    containerColor = if (badge.unlocked) colors.tertiaryContainer else colors.background,
                                    contentColor = if (badge.unlocked) colors.onTertiaryContainer else colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item {
                BrandCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 6.dp, horizontal = 16.dp)
                ) {
                    ProfileActionRow(
                        icon = Icons.Rounded.MenuBook,
                        iconTint = colors.primary,
                        label = "Courses (${courses.size})",
                        labelColor = colors.onSurface,
                        onClick = onOpenCourses,
                        testTag = "profile_courses_button"
                    )
                    HorizontalDivider(color = colors.outline)
                    ProfileActionRow(
                        icon = Icons.Rounded.Assessment,
                        iconTint = colors.primary,
                        label = "Progress",
                        labelColor = colors.onSurface,
                        onClick = onOpenProgress,
                        testTag = "profile_my_progress_button"
                    )
                    HorizontalDivider(color = colors.outline)
                    ProfileActionRow(
                        icon = Icons.Rounded.Assessment,
                        iconTint = colors.primary,
                        label = "Results (${completedAttempts.size})",
                        labelColor = colors.onSurface,
                        onClick = onViewResults,
                        testTag = "profile_view_results_button"
                    )
                    HorizontalDivider(color = colors.outline)
                    ProfileActionRow(
                        icon = Icons.Rounded.Videocam,
                        iconTint = colors.primary,
                        label = "Live Classes ($liveClassesCount)",
                        labelColor = colors.onSurface,
                        onClick = onOpenLiveClasses,
                        testTag = "profile_live_classes_button"
                    )
                    if (student.isGuest) {
                        HorizontalDivider(color = colors.outline)
                        ProfileActionRow(
                            icon = Icons.AutoMirrored.Rounded.Login,
                            iconTint = colors.primary,
                            label = "Sign In for Certificates & Sync",
                            labelColor = colors.primary,
                            onClick = onSignInClick,
                            testTag = "guest_sign_in_profile_button"
                        )
                    } else {
                        HorizontalDivider(color = colors.outline)
                        ProfileActionRow(
                            icon = Icons.Rounded.WorkspacePremium,
                            iconTint = colors.primary,
                            label = "Certificates ($certificatesCount)",
                            labelColor = colors.onSurface,
                            onClick = onOpenCertificates,
                            testTag = "profile_certificates_button"
                        )
                        HorizontalDivider(color = colors.outline)
                        ProfileActionRow(
                            icon = Icons.Rounded.EditNote,
                            iconTint = colors.primary,
                            label = "Notes ($notesCount)",
                            labelColor = colors.onSurface,
                            onClick = onOpenNotes,
                            testTag = "profile_notes_button"
                        )
                        HorizontalDivider(color = colors.outline)
                        ProfileActionRow(
                            icon = Icons.Rounded.LockReset,
                            iconTint = colors.primary,
                            label = "Change Password",
                            labelColor = colors.onSurface,
                            onClick = {
                                onClearPasswordChangeError()
                                showChangePasswordDialog = true
                            },
                            testTag = "profile_change_password_button"
                        )
                        HorizontalDivider(color = colors.outline)
                        ProfileActionRow(
                            icon = Icons.Rounded.Info,
                            iconTint = colors.primary,
                            label = "Account Info",
                            labelColor = colors.onSurface,
                            onClick = { showAccountSyncDialog = true },
                            testTag = "profile_sync_info_button"
                        )
                    }
                    HorizontalDivider(color = colors.outline)
                    ProfileActionRow(
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        iconTint = colors.error,
                        label = if (student.isGuest) "Exit Guest Mode" else "Logout",
                        labelColor = colors.error,
                        onClick = onLogout,
                        testTag = "logout_button"
                    )
                }
            }
        }
    }

    if (showChangePasswordDialog) {
        ChangePasswordDialog(
            isSubmitting = isChangingPassword,
            errorMessage = passwordChangeError,
            onDismiss = {
                onClearPasswordChangeError()
                showChangePasswordDialog = false
            },
            onClearError = onClearPasswordChangeError,
            onSubmit = { currentPassword, newPassword ->
                onChangePassword(currentPassword, newPassword) {
                    showChangePasswordDialog = false
                    showPasswordUpdatedDialog = true
                }
            }
        )
    }

    if (showPasswordUpdatedDialog) {
        AlertDialog(
            onDismissRequest = { showPasswordUpdatedDialog = false },
            containerColor = colors.surface,
            title = {
                Text("Password Updated", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
            },
            text = {
                Text(
                    text = "Your password has been updated.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = { showPasswordUpdatedDialog = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    )
                ) {
                    Text("OK")
                }
            }
        )
    }

    if (showAccountSyncDialog) {
        AlertDialog(
            onDismissRequest = { showAccountSyncDialog = false },
            containerColor = colors.surface,
            title = {
                Text("Account Info", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Synced with your student account.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        text = "Student ID: ${student.studentId}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!student.mobileNumber.isNullOrBlank()) {
                        Text(
                            text = "Mobile: ${student.mobileNumber}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Status: ${student.approvalStatus.name} / ${student.accountStatus.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showAccountSyncDialog = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    )
                ) {
                    Text("OK")
                }
            }
        )
    }
}

@Composable
private fun ProfileActionRow(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    labelColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = labelColor,
                fontWeight = FontWeight.Medium
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

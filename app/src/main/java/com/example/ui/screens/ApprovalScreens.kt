package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.StudentAccount
import com.example.ui.components.BrandCard
import com.example.ui.components.PrimaryYellowButton
import com.example.ui.components.SecondaryOutlineButton
import com.example.ui.components.ShieldFlameLogo
import com.example.ui.components.StatusPill

@Composable
fun ApprovalLoadingScreen(
    onLogout: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        BrandCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .testTag("approval_loading_card")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ShieldFlameLogo(size = 52.dp)
                Spacer(modifier = Modifier.height(14.dp))
                CircularProgressIndicator(
                    color = colors.primary,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Verifying Access",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Checking account status...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                TextButton(
                    onClick = onLogout,
                    modifier = Modifier.testTag("approval_gate_logout_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        tint = colors.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sign Out", color = colors.error, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun PendingApprovalScreen(
    student: StudentAccount,
    onRefreshStatus: () -> Unit,
    onLogout: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    ApprovalGateScaffold(
        icon = Icons.Rounded.HourglassTop,
        iconBg = colors.secondaryContainer,
        iconTint = colors.onSecondaryContainer,
        pillText = "Pending Approval",
        pillBg = colors.secondaryContainer,
        pillContent = colors.onSecondaryContainer,
        title = "Awaiting Review",
        body = "An admin must verify your account. Access unlocks once approved.",
        student = student,
        noticeTag = "approval_pending_card",
        extraNoticeTitle = "Account",
        extraNoticeText = buildString {
            append(student.name)
            if (student.studentId.isNotBlank()) append(" (${student.studentId})")
        },
        primaryActionLabel = "Check Status",
        primaryActionTag = "approval_pending_refresh_button",
        onPrimaryAction = onRefreshStatus,
        onLogout = onLogout
    )
}

@Composable
fun RejectedApprovalScreen(
    student: StudentAccount,
    reason: String?,
    onLogout: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    ApprovalGateScaffold(
        icon = Icons.Rounded.ErrorOutline,
        iconBg = colors.errorContainer,
        iconTint = colors.error,
        pillText = "Declined",
        pillBg = colors.errorContainer,
        pillContent = colors.error,
        title = "Approval Declined",
        body = "Your access was declined by an administrator.",
        student = student,
        noticeTag = "approval_rejected_card",
        extraNoticeTitle = "Note",
        extraNoticeText = reason?.takeIf { it.isNotBlank() }
            ?: "Contact your institute office.",
        primaryActionLabel = null,
        primaryActionTag = "",
        onPrimaryAction = null,
        onLogout = onLogout
    )
}

@Composable
fun DisabledAccountScreen(
    student: StudentAccount,
    reason: String?,
    onLogout: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    ApprovalGateScaffold(
        icon = Icons.Rounded.Block,
        iconBg = colors.errorContainer,
        iconTint = colors.error,
        pillText = "Disabled",
        pillBg = colors.errorContainer,
        pillContent = colors.error,
        title = "Account Disabled",
        body = "This account has been disabled by an administrator.",
        student = student,
        noticeTag = "approval_disabled_card",
        extraNoticeTitle = "Notice",
        extraNoticeText = reason?.takeIf { it.isNotBlank() }
            ?: "Contact your coordinator.",
        primaryActionLabel = null,
        primaryActionTag = "",
        onPrimaryAction = null,
        onLogout = onLogout
    )
}

@Composable
fun SuspendedAccountScreen(
    student: StudentAccount,
    reason: String?,
    onLogout: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    ApprovalGateScaffold(
        icon = Icons.Rounded.Block,
        iconBg = colors.errorContainer,
        iconTint = colors.error,
        pillText = "Suspended",
        pillBg = colors.errorContainer,
        pillContent = colors.error,
        title = "Account Suspended",
        body = "This account is suspended by an administrator.",
        student = student,
        noticeTag = "approval_suspended_card",
        extraNoticeTitle = "Details",
        extraNoticeText = reason?.takeIf { it.isNotBlank() }
            ?: "Contact your coordinator.",
        primaryActionLabel = null,
        primaryActionTag = "",
        onPrimaryAction = null,
        onLogout = onLogout
    )
}

@Composable
fun RegistrationErrorScreen(
    message: String,
    onRetry: () -> Unit,
    onLogout: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        BrandCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .testTag("approval_error_card")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = colors.errorContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = colors.error,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                StatusPill(
                    text = "Verification Error",
                    containerColor = colors.errorContainer,
                    contentColor = colors.error
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Cannot Verify Account",
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(18.dp))
            PrimaryYellowButton(
                text = "Retry",
                icon = Icons.Rounded.Refresh,
                onClick = onRetry,
                modifier = Modifier.testTag("approval_retry_button")
            )
            Spacer(modifier = Modifier.height(10.dp))
            SecondaryOutlineButton(
                text = "Sign Out",
                icon = Icons.AutoMirrored.Rounded.Logout,
                onClick = onLogout,
                modifier = Modifier.testTag("approval_gate_logout_button")
            )
        }
    }
}

@Composable
private fun ApprovalGateScaffold(
    icon: ImageVector,
    iconBg: androidx.compose.ui.graphics.Color,
    iconTint: androidx.compose.ui.graphics.Color,
    pillText: String,
    pillBg: androidx.compose.ui.graphics.Color,
    pillContent: androidx.compose.ui.graphics.Color,
    title: String,
    body: String,
    student: StudentAccount,
    noticeTag: String,
    extraNoticeTitle: String,
    extraNoticeText: String,
    primaryActionLabel: String?,
    primaryActionTag: String,
    primaryActionEnabled: Boolean = true,
    onPrimaryAction: (() -> Unit)?,
    onLogout: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                ShieldFlameLogo(size = 44.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Fire & Safety Learning",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onBackground,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
            }

            BrandCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(noticeTag)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        text = pillText,
                        containerColor = pillBg,
                        contentColor = pillContent
                    )
                    Surface(
                        shape = CircleShape,
                        color = iconBg,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.background,
                    border = BorderStroke(1.dp, colors.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = extraNoticeTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = extraNoticeText,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }

                if (student.studentId.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Student Ref: ${student.studentId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                if (primaryActionLabel != null && onPrimaryAction != null) {
                    PrimaryYellowButton(
                        text = primaryActionLabel,
                        icon = Icons.Rounded.Refresh,
                        enabled = primaryActionEnabled,
                        onClick = onPrimaryAction,
                        modifier = Modifier.testTag(primaryActionTag)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                SecondaryOutlineButton(
                    text = "Sign Out",
                    icon = Icons.AutoMirrored.Rounded.Logout,
                    onClick = onLogout,
                    modifier = Modifier.testTag("approval_gate_logout_button")
                )
            }
        }
    }
}

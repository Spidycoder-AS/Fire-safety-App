package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.StudentAccount
import com.example.ui.components.BrandCard
import com.example.ui.components.PrimaryYellowButton
import com.example.ui.components.SecondaryOutlineButton
import com.example.ui.components.ShieldFlameLogo
import com.example.ui.components.StatusPill
import com.example.ui.viewmodel.AuthUiState

internal fun validateStudentPasswordPolicyForReset(
    currentPassword: String?,
    newPassword: String,
    confirmPassword: String,
    requiresCurrentPassword: Boolean
): String? {
    if (requiresCurrentPassword && currentPassword.isNullOrBlank()) {
        return "Enter your current password."
    }
    if (newPassword.length < 8) {
        return "New password must be at least 8 characters long."
    }
    if (newPassword.length > 128) {
        return "New password must be 128 characters or fewer."
    }
    if (newPassword.any { it.isISOControl() }) {
        return "New password contains unsupported control characters."
    }
    if (!newPassword.any { it.isLetter() } || !newPassword.any { it.isDigit() }) {
        return "New password must include at least one letter and one number."
    }
    if (requiresCurrentPassword && newPassword == currentPassword) {
        return "New password must be different from your current password."
    }
    if (newPassword != confirmPassword) {
        return "New password and confirmation do not match."
    }
    return null
}

internal fun validateStudentPasswordPolicy(
    currentPassword: String,
    newPassword: String,
    confirmPassword: String
): String? = validateStudentPasswordPolicyForReset(
    currentPassword = currentPassword,
    newPassword = newPassword,
    confirmPassword = confirmPassword,
    requiresCurrentPassword = true
)

@Composable
fun ForgotPasswordScreen(
    state: AuthUiState,
    onStudentIdChange: (String) -> Unit,
    onSubmitRequest: () -> Unit,
    onBackToLogin: () -> Unit
) {
    BackHandler(onBack = onBackToLogin)
    val colors = MaterialTheme.colorScheme
    val canSubmit = !state.isSubmittingForgot && state.forgotStudentIdInput.isNotBlank()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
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
                        onClick = onBackToLogin,
                        modifier = Modifier.testTag("forgot_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Student Login",
                            tint = colors.onSurface
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                ShieldFlameLogo(size = 38.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Reset Password",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onBackground,
                    fontWeight = FontWeight.Bold
                )
            }

            BrandCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Request Reset",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Enter your Student ID to request a reset from an admin.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )

                AnimatedVisibility(visible = state.forgotError != null) {
                    state.forgotError?.let { errorMsg ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .testTag("forgot_error_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = colors.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = errorMsg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.error
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = state.forgotMessage != null) {
                    state.forgotMessage?.let { successMsg ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.tertiaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .testTag("forgot_confirmation_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircleOutline,
                                    contentDescription = null,
                                    tint = colors.onTertiaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = successMsg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onTertiaryContainer
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = state.forgotStudentIdInput,
                    onValueChange = onStudentIdChange,
                    label = { Text("Student ID") },
                    placeholder = { Text("e.g. FS-2026-001") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Badge,
                            contentDescription = null,
                            tint = colors.primary
                        )
                    },
                    singleLine = true,
                    enabled = !state.isSubmittingForgot,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (canSubmit) onSubmitRequest()
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("forgot_student_id_input")
                )

                Spacer(modifier = Modifier.height(16.dp))

                PrimaryYellowButton(
                    text = if (state.isSubmittingForgot) "Submitting..." else "Send Request",
                    onClick = onSubmitRequest,
                    enabled = canSubmit,
                    icon = Icons.Rounded.LockReset,
                    modifier = Modifier.testTag("forgot_submit_button")
                )

                Spacer(modifier = Modifier.height(10.dp))

                SecondaryOutlineButton(
                    text = "Back to Login",
                    onClick = onBackToLogin,
                    modifier = Modifier.testTag("forgot_return_login_button")
                )
            }
        }
    }
}

@Composable
fun ForcePasswordChangeScreen(
    student: StudentAccount,
    isSubmitting: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onChangePassword: (currentPassword: String?, newPassword: String) -> Unit,
    onLogout: () -> Unit,
    requiresCurrentPassword: Boolean = true
) {
    BackHandler(onBack = onLogout)
    val colors = MaterialTheme.colorScheme

    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPasswords by remember { mutableStateOf(false) }
    var localValidationError by remember { mutableStateOf<String?>(null) }

    val displayedError = localValidationError ?: errorMessage

    fun submit() {
        val submittedCurrent = if (requiresCurrentPassword) currentPassword else null
        val validationError = validateStudentPasswordPolicyForReset(
            currentPassword = submittedCurrent,
            newPassword = newPassword,
            confirmPassword = confirmPassword,
            requiresCurrentPassword = requiresCurrentPassword
        )
        if (validationError != null) {
            localValidationError = validationError
            return
        }
        localValidationError = null
        onClearError()
        onChangePassword(submittedCurrent, newPassword)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Student ID: ${student.studentId}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            BrandCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("force_password_change_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        text = if (requiresCurrentPassword) "Reset Required" else "Set Password",
                        containerColor = colors.secondaryContainer,
                        contentColor = colors.onSecondaryContainer,
                        icon = Icons.Rounded.LockReset
                    )
                    if (!requiresCurrentPassword) {
                        StatusPill(
                            text = "SMS OTP Verified",
                            containerColor = colors.tertiaryContainer,
                            contentColor = colors.onTertiaryContainer,
                            icon = Icons.Rounded.VerifiedUser
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Set New Password",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (requiresCurrentPassword) {
                        "Replace your temporary password."
                    } else {
                        "Mobile verified. Set a personal password to continue."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )

                AnimatedVisibility(visible = displayedError != null) {
                    displayedError?.let { err ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .testTag("force_password_error_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = colors.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.error
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                val transformation = if (showPasswords) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                }

                if (requiresCurrentPassword) {
                    OutlinedTextField(
                        value = currentPassword,
                        onValueChange = {
                            currentPassword = it
                            localValidationError = null
                            onClearError()
                        },
                        label = { Text("Current / Temporary Password") },
                        singleLine = true,
                        enabled = !isSubmitting,
                        visualTransformation = transformation,
                        trailingIcon = {
                            IconButton(
                                onClick = { showPasswords = !showPasswords },
                                modifier = Modifier.testTag("force_toggle_password_visibility_button")
                            ) {
                                Icon(
                                    imageVector = if (showPasswords) {
                                        Icons.Rounded.VisibilityOff
                                    } else {
                                        Icons.Rounded.Visibility
                                    },
                                    contentDescription = if (showPasswords) "Hide passwords" else "Show passwords"
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("force_current_password_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                }

                OutlinedTextField(
                    value = newPassword,
                    onValueChange = {
                        newPassword = it
                        localValidationError = null
                        onClearError()
                    },
                    label = { Text("New Password") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    visualTransformation = transformation,
                    trailingIcon = if (!requiresCurrentPassword) {
                        {
                            IconButton(
                                onClick = { showPasswords = !showPasswords },
                                modifier = Modifier.testTag("force_toggle_password_visibility_button")
                            ) {
                                Icon(
                                    imageVector = if (showPasswords) {
                                        Icons.Rounded.VisibilityOff
                                    } else {
                                        Icons.Rounded.Visibility
                                    },
                                    contentDescription = if (showPasswords) "Hide passwords" else "Show passwords"
                                )
                            }
                        }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("force_new_password_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        localValidationError = null
                        onClearError()
                    },
                    label = { Text("Confirm New Password") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    visualTransformation = transformation,
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { if (!isSubmitting) submit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("force_confirm_password_input")
                )

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Minimum 8 characters with letters and numbers.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                PrimaryYellowButton(
                    text = if (isSubmitting) "Saving..." else "Save Password",
                    onClick = ::submit,
                    enabled = !isSubmitting,
                    icon = Icons.Rounded.VerifiedUser,
                    modifier = Modifier.testTag("force_change_password_button")
                )

                Spacer(modifier = Modifier.height(10.dp))

                SecondaryOutlineButton(
                    text = "Sign Out",
                    icon = Icons.AutoMirrored.Rounded.Logout,
                    onClick = onLogout,
                    enabled = !isSubmitting,
                    modifier = Modifier.testTag("force_password_logout_button")
                )
            }
        }
    }
}

@Composable
fun ChangePasswordDialog(
    isSubmitting: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onClearError: () -> Unit,
    onSubmit: (currentPassword: String, newPassword: String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPasswords by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val displayedError = localError ?: errorMessage
    val transformation = if (showPasswords) {
        VisualTransformation.None
    } else {
        PasswordVisualTransformation()
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = colors.surface,
        title = {
            Text(
                text = "Change Password",
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Minimum 8 characters with letters and numbers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )

                if (displayedError != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_password_error")
                    ) {
                        Text(
                            text = displayedError,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = currentPassword,
                    onValueChange = {
                        currentPassword = it
                        localError = null
                        onClearError()
                    },
                    label = { Text("Current Password") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    visualTransformation = transformation,
                    trailingIcon = {
                        IconButton(onClick = { showPasswords = !showPasswords }) {
                            Icon(
                                imageVector = if (showPasswords) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = if (showPasswords) "Hide passwords" else "Show passwords"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_current_password_input")
                )

                OutlinedTextField(
                    value = newPassword,
                    onValueChange = {
                        newPassword = it
                        localError = null
                        onClearError()
                    },
                    label = { Text("New Password") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    visualTransformation = transformation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_new_password_input")
                )

                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        localError = null
                        onClearError()
                    },
                    label = { Text("Confirm New Password") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    visualTransformation = transformation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_confirm_password_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val err = validateStudentPasswordPolicy(
                        currentPassword = currentPassword,
                        newPassword = newPassword,
                        confirmPassword = confirmPassword
                    )
                    if (err != null) {
                        localError = err
                        return@Button
                    }
                    localError = null
                    onClearError()
                    onSubmit(currentPassword, newPassword)
                },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                ),
                modifier = Modifier.testTag("dialog_save_password_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = colors.onPrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(if (isSubmitting) "Saving..." else "Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier.testTag("dialog_cancel_password_button")
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun AdminPortalNoticeScreen(
    onBackToStudentLogin: () -> Unit
) {
    BackHandler(onBack = onBackToStudentLogin)
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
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
                        onClick = onBackToStudentLogin,
                        modifier = Modifier.testTag("admin_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Student Login",
                            tint = colors.onSurface
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                ShieldFlameLogo(size = 38.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Staff Portal",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onBackground,
                    fontWeight = FontWeight.Bold
                )
            }

            BrandCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Admin Web Portal",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = Icons.Rounded.AdminPanelSettings,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Admins and instructors sign in on the web portal.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.background,
                    border = BorderStroke(1.dp, colors.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_portal_notice_card")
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
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Not accessible from the student app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                PrimaryYellowButton(
                    text = "Back to Login",
                    onClick = onBackToStudentLogin,
                    modifier = Modifier.testTag("admin_return_student_login_button")
                )
            }
        }
    }
}

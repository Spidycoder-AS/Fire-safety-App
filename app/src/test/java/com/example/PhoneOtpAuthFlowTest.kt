package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.model.AccountStatus
import com.example.data.model.ApprovalStatus
import com.example.data.model.StudentAccount
import com.example.ui.auth.isValidOtpCode
import com.example.ui.auth.normalizeCountryCallingCode
import com.example.ui.auth.normalizePhoneInputToE164
import com.example.ui.auth.sanitizeOtpDigits
import com.example.ui.screens.ForcePasswordChangeScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.theme.FireSafetyTheme
import com.example.ui.viewmodel.AuthLoginMethod
import com.example.ui.viewmodel.AuthUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp")
class PhoneOtpAuthFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `phone normalization and OTP digit validation follow strict E164 rules`() {
        assertEquals("+91", normalizeCountryCallingCode("91"))
        assertEquals("+91", normalizeCountryCallingCode("+91"))
        assertEquals("+1", normalizeCountryCallingCode("+1"))
        assertNull(normalizeCountryCallingCode("091"))

        assertEquals("+919876543210", normalizePhoneInputToE164("+91", "9876543210"))
        assertEquals("+919876543210", normalizePhoneInputToE164("+91", "09876-543 210"))
        assertEquals("+919876543210", normalizePhoneInputToE164("+91", "919876543210"))
        assertEquals("+14155550123", normalizePhoneInputToE164("+91", "+1 415 555 0123"))
        assertNull(normalizePhoneInputToE164("+91", "12345"))
        assertNull(normalizePhoneInputToE164("+91", "0000000000"))

        assertEquals("123456", sanitizeOtpDigits("12a34-5678"))
        assertTrue(isValidOtpCode("123456"))
        assertFalse(isValidOtpCode("12345"))
        assertFalse(isValidOtpCode("12345a"))
    }

    @Test
    fun `LoginScreen defaults to Mobile OTP and keeps Student ID fallback available`() {
        var uiState by mutableStateOf(AuthUiState(showWelcome = false))
        var sendClickedCount = 0
        var verifyClickedCount = 0
        var studentIdSignInCount = 0

        composeRule.setContent {
            FireSafetyTheme {
                LoginScreen(
                    state = uiState,
                    onLoginMethodChange = { uiState = uiState.copy(loginMethod = it, authError = null) },
                    onCountryCodeChange = { uiState = uiState.copy(countryCodeInput = it) },
                    onPhoneNumberChange = { uiState = uiState.copy(phoneNumberInput = it) },
                    onOtpCodeChange = { uiState = uiState.copy(otpCodeInput = sanitizeOtpDigits(it)) },
                    onSendOtpClick = {
                        sendClickedCount++
                        uiState = uiState.copy(
                            verificationId = "verif_123",
                            otpSentToE164 = "+919876543210",
                            resendCooldownSeconds = 60
                        )
                    },
                    onVerifyOtpClick = { verifyClickedCount++ },
                    onStudentIdChange = { uiState = uiState.copy(studentIdInput = it) },
                    onPasswordChange = { uiState = uiState.copy(passwordInput = it) },
                    onTogglePasswordVisibility = { uiState = uiState.copy(passwordVisible = !uiState.passwordVisible) },
                    onSignInClick = { studentIdSignInCount++ },
                    onForgotPasswordClick = {},
                    onAdminLoginClick = {}
                )
            }
        }

        // Primary Mobile OTP fields & open-registration prompt shown by default
        composeRule.onNodeWithTag("login_mode_mobile_otp").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("login_mode_student_id").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Enter your mobile number to sign in or register automatically with SMS OTP.")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("country_code_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mobile_number_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("send_otp_button").performScrollTo().assertIsNotEnabled()

        // Enter valid 10-digit mobile and tap Send OTP
        composeRule.onNodeWithTag("mobile_number_input").performScrollTo().performTextInput("9876543210")
        composeRule.onNodeWithTag("send_otp_button").performScrollTo().assertIsEnabled()
        composeRule.onNodeWithTag("send_otp_button").performScrollTo().performClick()
        assertEquals(1, sendClickedCount)

        // OTP stage renders OTP input, resend countdown, change number link, and verify button
        composeRule.onNodeWithTag("otp_sent_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("otp_code_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("verify_otp_button").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("resend_otp_button").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithText("Resend in 60s").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("otp_code_input").performScrollTo().performTextInput("654321")
        composeRule.onNodeWithTag("verify_otp_button").performScrollTo().assertIsEnabled()
        composeRule.onNodeWithTag("verify_otp_button").performScrollTo().performClick()
        assertEquals(1, verifyClickedCount)

        // Switching to Student ID mode preserves Student ID + Password + Forgot Password flow
        composeRule.onNodeWithTag("login_mode_student_id").performScrollTo().performClick()
        assertEquals(AuthLoginMethod.STUDENT_ID, uiState.loginMethod)
        composeRule.onNodeWithTag("student_id_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("password_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("forgot_password_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("student_login_button").performScrollTo().assertIsNotEnabled()

        composeRule.onNodeWithTag("student_id_input").performScrollTo().performTextInput("FS-2026-001")
        composeRule.onNodeWithTag("password_input").performScrollTo().performTextInput("Secret123")
        composeRule.onNodeWithTag("student_login_button").performScrollTo().assertIsEnabled()
        composeRule.onNodeWithTag("student_login_button").performScrollTo().performClick()
        assertEquals(1, studentIdSignInCount)
    }

    @Test
    fun `ForcePasswordChangeScreen skips current password only when OTP verified`() {
        var submittedCurrent: String? = "UNSET"
        var submittedNew: String? = null
        val student = StudentAccount(
            studentId = "FS-2026-009",
            name = "Asha",
            approvalStatus = ApprovalStatus.APPROVED,
            accountStatus = AccountStatus.ACTIVE,
            passwordResetRequired = true,
            isProfileLoaded = true
        )

        var requiresCurrent by mutableStateOf(false)

        composeRule.setContent {
            FireSafetyTheme {
                ForcePasswordChangeScreen(
                    student = student,
                    isSubmitting = false,
                    errorMessage = null,
                    onClearError = {},
                    onChangePassword = { current, newPw ->
                        submittedCurrent = current
                        submittedNew = newPw
                    },
                    onLogout = {},
                    requiresCurrentPassword = requiresCurrent
                )
            }
        }

        // OTP-verified forced password setup: no current password field shown
        composeRule.onNodeWithText("SMS OTP Verified").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("force_current_password_input").assertDoesNotExist()
        composeRule.onNodeWithTag("force_new_password_input").performScrollTo().performTextInput("FreshPass99")
        composeRule.onNodeWithTag("force_confirm_password_input").performScrollTo().performTextInput("FreshPass99")
        composeRule.onNodeWithTag("force_change_password_button").performScrollTo().performClick()

        assertNull(submittedCurrent)
        assertEquals("FreshPass99", submittedNew)

        // When requiresCurrentPassword == true (Student ID login), current password is required
        requiresCurrent = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("force_current_password_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("force_change_password_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("force_password_error_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Enter your current password.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `PhoneOtpSubmissionGuard blocks duplicate manual and InstantVerified triggers until released`() {
        val guard = com.example.ui.auth.PhoneOtpSubmissionGuard()
        assertFalse(guard.isInFlight)

        // First manual verify / InstantVerified acquires lock synchronously
        assertTrue(guard.tryAcquire())
        assertTrue(guard.isInFlight)

        // Second rapid tap or InstantVerified overlapping callback is rejected
        assertFalse(guard.tryAcquire())
        assertTrue(guard.isInFlight)

        // After error / cancellation cleanup releases lock, retry succeeds
        guard.release()
        assertFalse(guard.isInFlight)
        assertTrue(guard.tryAcquire())
        guard.release()
    }
}

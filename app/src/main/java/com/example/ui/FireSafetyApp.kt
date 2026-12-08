package com.example.ui

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.AccountStatus
import com.example.data.model.ApprovalStatus
import com.example.data.model.GUEST_LOCAL_STUDENT_ID
import com.example.data.model.StudentAccount
import com.example.data.remote.AuthenticatedMediaLoader
import com.example.data.remote.BackendCallException
import com.example.data.remote.BackendFunctionsGateway
import com.example.data.remote.CloudSyncGateway
import com.example.data.local.BundledChapterCatalog
import com.example.data.repository.LearningRepository
import com.example.ui.auth.PhoneOtpSubmissionGuard
import com.example.ui.auth.PhoneVerificationEvent
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.createPhoneAuthCredential
import com.example.ui.auth.currentSessionHasPhoneOtpVerifiedClaim
import com.example.ui.auth.findActivity
import com.example.ui.auth.isValidOtpCode
import com.example.ui.auth.mapPhoneCredentialSignInError
import com.example.ui.auth.normalizePhoneInputToE164
import com.example.ui.auth.sanitizeOtpDigits
import com.example.ui.auth.signInWithPhoneCredential
import com.example.ui.auth.signInWithStudentCustomToken
import com.example.ui.auth.signOutWithCleanup
import com.example.ui.auth.startPhoneNumberVerification
import com.example.ui.components.AdaptiveSideNavigationRail
import com.example.ui.components.AppBottomNavigationBar
import com.example.ui.components.MainTab
import com.example.ui.screens.AdminPortalNoticeScreen
import com.example.ui.screens.ApprovalLoadingScreen
import com.example.ui.screens.AttemptDetailScreen
import com.example.ui.screens.CertificatesScreen
import com.example.ui.screens.CourseDetailScreen
import com.example.ui.screens.CoursesScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DisabledAccountScreen
import com.example.ui.screens.ForcePasswordChangeScreen
import com.example.ui.screens.ForgotPasswordScreen
import com.example.ui.screens.LessonPlayerScreen
import com.example.ui.screens.LiveClassesScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MockExamPlayerScreen
import com.example.ui.screens.MockTestHubScreen
import com.example.ui.screens.PendingApprovalScreen
import com.example.ui.screens.PersonalNotesScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.RegistrationErrorScreen
import com.example.ui.screens.RejectedApprovalScreen
import com.example.ui.screens.ResultsHistoryScreen
import com.example.ui.screens.StudyMaterialsScreen
import com.example.ui.screens.SuspendedAccountScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.viewmodel.AppViewModel
import com.example.ui.viewmodel.AuthLoginMethod
import com.example.ui.viewmodel.AuthSubScreen
import com.example.ui.viewmodel.AuthUiState
import com.example.ui.viewmodel.CloudSyncUiState
import com.example.ui.viewmodel.StudentAccessGateState
import com.google.firebase.Firebase
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object AppRoutes {
    const val COURSE_DETAIL = "course_detail/{courseId}"
    const val LESSON_PLAYER = "lesson_player/{courseId}/{lessonIndex}"
    const val STUDY_MATERIALS = "study_materials/{courseId}/{lessonIndex}"
    const val MOCK_EXAM = "mock_exam/{attemptId}"
    const val RESULTS_HISTORY = "results_history"
    const val ATTEMPT_DETAIL = "attempt_detail/{attemptId}"
    const val MY_PROGRESS = "my_progress"
    const val LIVE_CLASSES = "live_classes"
    const val CERTIFICATES = "certificates"
    const val PERSONAL_NOTES = "personal_notes"

    fun courseDetail(courseId: String) = "course_detail/$courseId"
    fun lessonPlayer(courseId: String, lessonIndex: Int) = "lesson_player/$courseId/$lessonIndex"
    fun studyMaterials(courseId: String, lessonIndex: Int) = "study_materials/$courseId/$lessonIndex"
    fun mockExam(attemptId: String) = "mock_exam/$attemptId"
    fun attemptDetail(attemptId: String) = "attempt_detail/$attemptId"
    fun myProgress() = MY_PROGRESS
}

private const val SESSION_PREFS_NAME = "fire_safety_session_prefs"
private const val KEY_IS_GUEST_MODE = "is_guest_mode"
private const val KEY_HAS_SEEN_WELCOME = "has_seen_welcome"

@Composable
fun FireSafetyApp(
    repository: LearningRepository,
    firestoreSync: CloudSyncGateway,
    backendFunctions: BackendFunctionsGateway
) {
    val authScope = rememberCoroutineScope()
    val context = LocalContext.current
    val sessionPrefs = remember(context) {
        context.applicationContext.getSharedPreferences(SESSION_PREFS_NAME, Context.MODE_PRIVATE)
    }

    val currentUser by remember {
        Firebase.auth.authStateFlow()
    }.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var authUiState by remember {
        mutableStateOf(
            AuthUiState(
                showWelcome = !sessionPrefs.getBoolean(KEY_HAS_SEEN_WELCOME, false)
            )
        )
    }
    val phoneSubmissionGuard = remember {
        PhoneOtpSubmissionGuard()
    }
    var isExchangingPhoneAuth by remember {
        mutableStateOf(false)
    }
    var forceResendingToken by remember {
        mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null)
    }
    var phoneOtpSessionForUid by remember {
        mutableStateOf<String?>(null)
    }
    var isGuestMode by rememberSaveable {
        mutableStateOf(sessionPrefs.getBoolean(KEY_IS_GUEST_MODE, false))
    }

    fun persistGuestMode(enabled: Boolean) {
        isGuestMode = enabled
        sessionPrefs.edit().apply {
            putBoolean(KEY_IS_GUEST_MODE, enabled)
            if (enabled) {
                putBoolean(KEY_HAS_SEEN_WELCOME, true)
            }
        }.apply()
    }

    fun markWelcomeSeen() {
        sessionPrefs.edit().putBoolean(KEY_HAS_SEEN_WELCOME, true).apply()
    }

    LaunchedEffect(authUiState.resendCooldownSeconds) {
        if (authUiState.resendCooldownSeconds > 0) {
            delay(1_000L)
            authUiState = authUiState.copy(
                resendCooldownSeconds = (authUiState.resendCooldownSeconds - 1).coerceAtLeast(0)
            )
        }
    }

    suspend fun completePhoneCredentialSignIn(
        credential: PhoneAuthCredential,
        lockAlreadyAcquired: Boolean = false
    ) {
        if (!lockAlreadyAcquired && !phoneSubmissionGuard.tryAcquire()) {
            return
        }
        isExchangingPhoneAuth = true
        authUiState = authUiState.copy(
            isVerifyingOtp = true,
            isSigningIn = true,
            authError = null
        )

        var signInSucceeded = false
        var temporaryPhoneUserSignedIn = false
        try {
            val phoneSignIn = signInWithPhoneCredential(credential)
            if (phoneSignIn.isFailure) {
                val err = phoneSignIn.exceptionOrNull()
                authUiState = authUiState.copy(
                    isVerifyingOtp = false,
                    isSigningIn = false,
                    authError = mapPhoneCredentialSignInError(err)
                )
                return
            }
            temporaryPhoneUserSignedIn = true

            val exchangeResult = backendFunctions.authenticateStudentWithPhone()
            if (exchangeResult.isFailure) {
                val err = exchangeResult.exceptionOrNull()
                val msg = (err as? BackendCallException)?.userMessage
                    ?: err?.localizedMessage
                    ?: "Unable to verify your student account with this mobile number."
                authUiState = authUiState.copy(
                    isVerifyingOtp = false,
                    isSigningIn = false,
                    authError = msg
                )
                return
            }

            val loginRes = exchangeResult.getOrThrow()
            val customSignIn = signInWithStudentCustomToken(loginRes.customToken)
            if (customSignIn.isFailure) {
                val err = customSignIn.exceptionOrNull()
                authUiState = authUiState.copy(
                    isVerifyingOtp = false,
                    isSigningIn = false,
                    authError = err?.localizedMessage ?: "Unable to start student session. Please try again."
                )
                return
            }

            signInSucceeded = true
            phoneOtpSessionForUid = if (loginRes.passwordResetRequired) loginRes.userId else null
            forceResendingToken = null
            authUiState = AuthUiState(
                showWelcome = false,
                authSubScreen = AuthSubScreen.LOGIN
            )
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                if (!signInSucceeded && temporaryPhoneUserSignedIn) {
                    runCatching { Firebase.auth.signOut() }
                }
                authUiState = authUiState.copy(
                    isVerifyingOtp = false,
                    isSigningIn = false
                )
            }
            throw e
        } catch (e: Exception) {
            authUiState = authUiState.copy(
                isVerifyingOtp = false,
                isSigningIn = false,
                authError = e.localizedMessage ?: "Unable to verify OTP code. Please try again."
            )
        } finally {
            if (!signInSucceeded && temporaryPhoneUserSignedIn) {
                withContext(NonCancellable) {
                    runCatching { Firebase.auth.signOut() }
                }
            }
            isExchangingPhoneAuth = false
            phoneSubmissionGuard.release()
        }
    }

    fun triggerSendOtp(useResendToken: Boolean) {
        if (isExchangingPhoneAuth || phoneSubmissionGuard.isInFlight || authUiState.isSendingOtp) {
            return
        }
        val targetE164 = if (useResendToken) {
            authUiState.otpSentToE164
        } else {
            normalizePhoneInputToE164(
                countryCodeInput = authUiState.countryCodeInput,
                phoneInput = authUiState.phoneNumberInput
            )
        }
        if (targetE164.isNullOrBlank()) {
            authUiState = authUiState.copy(
                authError = "Enter a valid mobile number with country code."
            )
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            authUiState = authUiState.copy(
                authError = "Unable to start phone verification right now. Please reopen the app."
            )
            return
        }

        authUiState = authUiState.copy(
            isSendingOtp = true,
            authError = null
        )

        startPhoneNumberVerification(
            activity = activity,
            phoneNumberE164 = targetE164,
            resendToken = if (useResendToken) forceResendingToken else null,
            timeoutSeconds = 60L
        ) { event ->
            when (event) {
                is PhoneVerificationEvent.CodeSent -> {
                    forceResendingToken = event.resendToken
                    authUiState = authUiState.copy(
                        isSendingOtp = false,
                        verificationId = event.verificationId,
                        otpSentToE164 = targetE164,
                        otpCodeInput = if (useResendToken) "" else authUiState.otpCodeInput,
                        resendCooldownSeconds = 60,
                        authError = null
                    )
                }
                is PhoneVerificationEvent.InstantVerified -> {
                    if (phoneSubmissionGuard.tryAcquire()) {
                        isExchangingPhoneAuth = true
                        authUiState = authUiState.copy(
                            isSendingOtp = false,
                            isVerifyingOtp = true,
                            isSigningIn = true,
                            authError = null
                        )
                        authScope.launch {
                            completePhoneCredentialSignIn(
                                credential = event.credential,
                                lockAlreadyAcquired = true
                            )
                        }
                    } else {
                        authUiState = authUiState.copy(isSendingOtp = false)
                    }
                }
                is PhoneVerificationEvent.Failed -> {
                    if (isExchangingPhoneAuth || phoneSubmissionGuard.isInFlight) {
                        authUiState = authUiState.copy(isSendingOtp = false)
                    } else {
                        authUiState = authUiState.copy(
                            isSendingOtp = false,
                            isVerifyingOtp = false,
                            isSigningIn = false,
                            authError = event.userMessage
                        )
                    }
                }
            }
        }
    }

    val user = currentUser
    val isGuestActive = user == null && !isExchangingPhoneAuth && isGuestMode

    LaunchedEffect(user?.uid) {
        if (user != null) {
            persistGuestMode(false)
            markWelcomeSeen()
        }
    }

    LaunchedEffect(context) {
        AuthenticatedMediaLoader.setApplicationContext(context.applicationContext)
    }

    LaunchedEffect(isGuestActive) {
        AuthenticatedMediaLoader.setGuestMode(isGuestActive)
    }

    if ((user == null && !isGuestMode) || isExchangingPhoneAuth) {
        if (authUiState.showWelcome && !isExchangingPhoneAuth) {
            WelcomeScreen(
                onGetStarted = {
                    markWelcomeSeen()
                    authUiState = authUiState.copy(
                        showWelcome = false,
                        authSubScreen = AuthSubScreen.LOGIN,
                        authError = null
                    )
                },
                onContinueAsGuest = {
                    if (!isExchangingPhoneAuth && !phoneSubmissionGuard.isInFlight) {
                        persistGuestMode(true)
                        authUiState = authUiState.copy(
                            showWelcome = false,
                            authError = null
                        )
                    }
                }
            )
        } else {
            when (authUiState.authSubScreen) {
                AuthSubScreen.LOGIN -> {
                    LoginScreen(
                        state = authUiState,
                        onLoginMethodChange = { method ->
                            if (!isExchangingPhoneAuth &&
                                !phoneSubmissionGuard.isInFlight &&
                                !authUiState.isSigningIn &&
                                !authUiState.isSendingOtp &&
                                !authUiState.isVerifyingOtp
                            ) {
                                authUiState = authUiState.copy(
                                    loginMethod = method,
                                    authError = null
                                )
                            }
                        },
                        onCountryCodeChange = { code ->
                            val filtered = "+" + code.filter { it.isDigit() }.take(3)
                            authUiState = authUiState.copy(
                                countryCodeInput = if (code.isBlank()) "+" else filtered,
                                authError = null
                            )
                        },
                        onPhoneNumberChange = { phone ->
                            val filtered = phone.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }.take(18)
                            authUiState = authUiState.copy(
                                phoneNumberInput = filtered,
                                authError = null
                            )
                        },
                        onOtpCodeChange = { code ->
                            authUiState = authUiState.copy(
                                otpCodeInput = sanitizeOtpDigits(code),
                                authError = null
                            )
                        },
                        onSendOtpClick = {
                            if (!isExchangingPhoneAuth &&
                                !phoneSubmissionGuard.isInFlight &&
                                !authUiState.isSendingOtp &&
                                !authUiState.isVerifyingOtp &&
                                !authUiState.isSigningIn
                            ) {
                                triggerSendOtp(useResendToken = false)
                            }
                        },
                        onVerifyOtpClick = {
                            val verificationId = authUiState.verificationId
                            val otpCode = authUiState.otpCodeInput.trim()
                            if (!isExchangingPhoneAuth &&
                                !authUiState.isVerifyingOtp &&
                                !authUiState.isSigningIn &&
                                !verificationId.isNullOrBlank() &&
                                isValidOtpCode(otpCode) &&
                                phoneSubmissionGuard.tryAcquire()
                            ) {
                                isExchangingPhoneAuth = true
                                authUiState = authUiState.copy(
                                    isVerifyingOtp = true,
                                    isSigningIn = true,
                                    authError = null
                                )
                                authScope.launch {
                                    val credential = createPhoneAuthCredential(verificationId, otpCode)
                                    completePhoneCredentialSignIn(
                                        credential = credential,
                                        lockAlreadyAcquired = true
                                    )
                                }
                            }
                        },
                        onResendOtpClick = {
                            if (!isExchangingPhoneAuth &&
                                !phoneSubmissionGuard.isInFlight &&
                                !authUiState.isSendingOtp &&
                                !authUiState.isVerifyingOtp &&
                                authUiState.resendCooldownSeconds == 0
                            ) {
                                triggerSendOtp(useResendToken = true)
                            }
                        },
                        onChangePhoneNumberClick = {
                            if (!isExchangingPhoneAuth &&
                                !phoneSubmissionGuard.isInFlight &&
                                !authUiState.isVerifyingOtp
                            ) {
                                forceResendingToken = null
                                authUiState = authUiState.copy(
                                    verificationId = null,
                                    otpSentToE164 = null,
                                    otpCodeInput = "",
                                    resendCooldownSeconds = 0,
                                    authError = null
                                )
                            }
                        },
                        onStudentIdChange = { id ->
                            authUiState = authUiState.copy(studentIdInput = id, authError = null)
                        },
                        onPasswordChange = { pw ->
                            authUiState = authUiState.copy(passwordInput = pw, authError = null)
                        },
                        onTogglePasswordVisibility = {
                            authUiState = authUiState.copy(passwordVisible = !authUiState.passwordVisible)
                        },
                        onSignInClick = {
                            val studentId = authUiState.studentIdInput.trim()
                            val password = authUiState.passwordInput
                            if (!isExchangingPhoneAuth &&
                                !phoneSubmissionGuard.isInFlight &&
                                !authUiState.isSigningIn &&
                                studentId.isNotBlank() &&
                                password.isNotBlank()
                            ) {
                                authUiState = authUiState.copy(isSigningIn = true, authError = null)
                                authScope.launch {
                                    try {
                                        val loginResult = backendFunctions.authenticateStudentWithId(
                                            studentId = studentId,
                                            password = password
                                        )
                                        loginResult.onSuccess { res ->
                                            signInWithStudentCustomToken(res.customToken)
                                                .onSuccess {
                                                    phoneOtpSessionForUid = null
                                                    authUiState = AuthUiState(
                                                        showWelcome = false,
                                                        authSubScreen = AuthSubScreen.LOGIN,
                                                        loginMethod = AuthLoginMethod.STUDENT_ID
                                                    )
                                                }
                                                .onFailure { err ->
                                                    authUiState = authUiState.copy(
                                                        isSigningIn = false,
                                                        authError = err.localizedMessage
                                                            ?: "Unable to start student session. Please try again."
                                                    )
                                                }
                                        }.onFailure { err ->
                                            val msg = (err as? BackendCallException)?.userMessage
                                                ?: err.localizedMessage
                                                ?: "Invalid Student ID or password."
                                            authUiState = authUiState.copy(
                                                isSigningIn = false,
                                                authError = msg
                                            )
                                        }
                                    } catch (e: CancellationException) {
                                        authUiState = authUiState.copy(isSigningIn = false)
                                        throw e
                                    } catch (e: Exception) {
                                        authUiState = authUiState.copy(
                                            isSigningIn = false,
                                            authError = e.localizedMessage ?: "Invalid Student ID or password."
                                        )
                                    }
                                }
                            }
                        },
                        onForgotPasswordClick = {
                            authUiState = authUiState.copy(
                                authSubScreen = AuthSubScreen.FORGOT_PASSWORD,
                                forgotStudentIdInput = authUiState.studentIdInput,
                                forgotMessage = null,
                                forgotError = null,
                                authError = null
                            )
                        },
                        onAdminLoginClick = {
                            authUiState = authUiState.copy(
                                authSubScreen = AuthSubScreen.ADMIN_PORTAL_NOTICE,
                                authError = null
                            )
                        },
                        onBackToWelcome = if (authUiState.showWelcome || isExchangingPhoneAuth) null else {
                            { authUiState = authUiState.copy(showWelcome = true, authError = null) }
                        },
                        onContinueAsGuest = {
                            if (!isExchangingPhoneAuth && !phoneSubmissionGuard.isInFlight) {
                                persistGuestMode(true)
                                authUiState = authUiState.copy(
                                    showWelcome = false,
                                    authError = null
                                )
                            }
                        }
                    )
                }

                AuthSubScreen.FORGOT_PASSWORD -> {
                    ForgotPasswordScreen(
                        state = authUiState,
                        onStudentIdChange = { id ->
                            authUiState = authUiState.copy(
                                forgotStudentIdInput = id,
                                forgotError = null,
                                forgotMessage = null
                            )
                        },
                        onSubmitRequest = {
                            val studentId = authUiState.forgotStudentIdInput.trim()
                            if (!authUiState.isSubmittingForgot && studentId.isNotBlank()) {
                                authUiState = authUiState.copy(
                                    isSubmittingForgot = true,
                                    forgotError = null,
                                    forgotMessage = null
                                )
                                authScope.launch {
                                    backendFunctions.requestStudentPasswordReset(studentId)
                                        .onSuccess { result ->
                                            authUiState = authUiState.copy(
                                                isSubmittingForgot = false,
                                                forgotMessage = result.message,
                                                forgotError = null
                                            )
                                        }
                                        .onFailure { err ->
                                            val msg = (err as? BackendCallException)?.userMessage
                                                ?: err.localizedMessage
                                                ?: "Unable to submit password reset request right now."
                                            authUiState = authUiState.copy(
                                                isSubmittingForgot = false,
                                                forgotError = msg
                                            )
                                        }
                                }
                            }
                        },
                        onBackToLogin = {
                            authUiState = authUiState.copy(
                                authSubScreen = AuthSubScreen.LOGIN,
                                forgotError = null,
                                forgotMessage = null
                            )
                        }
                    )
                }

                AuthSubScreen.ADMIN_PORTAL_NOTICE -> {
                    AdminPortalNoticeScreen(
                        onBackToStudentLogin = {
                            authUiState = authUiState.copy(
                                authSubScreen = AuthSubScreen.LOGIN
                            )
                        }
                    )
                }
            }
        }
        return
    }

    if (user == null) {
        key(GUEST_LOCAL_STUDENT_ID) {
            val guestStudent = remember {
                StudentAccount(
                    studentId = "Guest",
                    userUid = GUEST_LOCAL_STUDENT_ID,
                    name = "Guest Learner",
                    courseTitle = "Local Device Progress",
                    batchLabel = "Guest Mode",
                    approvalStatus = ApprovalStatus.APPROVED,
                    accountStatus = AccountStatus.ACTIVE,
                    isProfileLoaded = true,
                    isGuest = true
                )
            }
            val guestViewModel: AppViewModel = viewModel(
                key = GUEST_LOCAL_STUDENT_ID,
                factory = AppViewModel.Factory(
                    repository = repository,
                    currentUserId = GUEST_LOCAL_STUDENT_ID,
                    initialStudent = guestStudent,
                    firestoreSync = firestoreSync,
                    backendFunctions = backendFunctions,
                    isGuestSession = true,
                    bundledFallbackCatalog = { BundledChapterCatalog.guestCatalog() }
                )
            )
            val performGuestExit: () -> Unit = {
                guestViewModel.clearSessionBeforeSignOut()
                AuthenticatedMediaLoader.setGuestMode(false)
                persistGuestMode(false)
                authUiState = AuthUiState(
                    showWelcome = false,
                    authSubScreen = AuthSubScreen.LOGIN,
                    isCheckingAutoSignIn = false,
                    isSigningIn = false
                )
            }
            AuthenticatedAppContent(
                viewModel = guestViewModel,
                onLogout = performGuestExit,
                onSignInClick = performGuestExit
            )
        }
        return
    }

    key(user.uid) {
        val initialStudent = remember(user.uid, user.displayName, user.email) {
            StudentAccount(
                studentId = user.uid.take(8).uppercase(),
                userUid = user.uid,
                name = user.displayName?.takeIf { it.isNotBlank() } ?: "Safety Student",
                email = user.email.orEmpty()
            )
        }
        val viewModel: AppViewModel = viewModel(
            key = user.uid,
            factory = AppViewModel.Factory(
                repository = repository,
                currentUserId = user.uid,
                initialStudent = initialStudent,
                firestoreSync = firestoreSync,
                backendFunctions = backendFunctions,
                initialPhoneOtpVerifiedSession = phoneOtpSessionForUid == user.uid,
                phoneOtpSessionChecker = { currentSessionHasPhoneOtpVerifiedClaim() },
                bundledFallbackCatalog = { BundledChapterCatalog.guestCatalog() }
            )
        )

        val performLogout: () -> Unit = {
            signOutWithCleanup(
                scope = authScope,
                onBeforeSignOut = { viewModel.clearSessionBeforeSignOut() },
                onSignOutComplete = {
                    phoneOtpSessionForUid = null
                    forceResendingToken = null
                    isExchangingPhoneAuth = false
                    phoneSubmissionGuard.release()
                    authUiState = AuthUiState(
                        showWelcome = false,
                        authSubScreen = AuthSubScreen.LOGIN,
                        isCheckingAutoSignIn = false,
                        isSigningIn = false
                    )
                }
            )
        }

        val accessGateState by viewModel.accessGateState.collectAsStateWithLifecycle()
        val isChangingPassword by viewModel.isChangingPassword.collectAsStateWithLifecycle()
        val passwordChangeError by viewModel.passwordChangeError.collectAsStateWithLifecycle()
        val isPhoneOtpVerifiedSession by viewModel.isPhoneOtpVerifiedSession.collectAsStateWithLifecycle()

        when (val gate = accessGateState) {
            is StudentAccessGateState.Loading -> {
                ApprovalLoadingScreen(onLogout = performLogout)
            }
            is StudentAccessGateState.PendingApproval -> {
                PendingApprovalScreen(
                    student = gate.student,
                    onRefreshStatus = viewModel::retryProfileSync,
                    onLogout = performLogout
                )
            }
            is StudentAccessGateState.RejectedApproval -> {
                RejectedApprovalScreen(
                    student = gate.student,
                    reason = gate.reason,
                    onLogout = performLogout
                )
            }
            is StudentAccessGateState.DisabledAccount -> {
                DisabledAccountScreen(
                    student = gate.student,
                    reason = gate.reason,
                    onLogout = performLogout
                )
            }
            is StudentAccessGateState.SuspendedAccount -> {
                SuspendedAccountScreen(
                    student = gate.student,
                    reason = gate.reason,
                    onLogout = performLogout
                )
            }
            is StudentAccessGateState.PasswordResetRequired -> {
                ForcePasswordChangeScreen(
                    student = gate.student,
                    isSubmitting = isChangingPassword,
                    errorMessage = passwordChangeError,
                    onClearError = viewModel::clearPasswordChangeError,
                    onChangePassword = { currentPassword, newPassword ->
                        viewModel.changeStudentPassword(
                            currentPassword = currentPassword,
                            newPassword = newPassword,
                            onReauthenticateWithToken = ::signInWithStudentCustomToken,
                            onSuccess = { phoneOtpSessionForUid = null }
                        )
                    },
                    onLogout = performLogout,
                    requiresCurrentPassword = !isPhoneOtpVerifiedSession
                )
            }
            is StudentAccessGateState.Error -> {
                RegistrationErrorScreen(
                    message = gate.message,
                    onRetry = viewModel::retryProfileSync,
                    onLogout = performLogout
                )
            }
            is StudentAccessGateState.ApprovedActive -> {
                AuthenticatedAppContent(
                    viewModel = viewModel,
                    onLogout = performLogout
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedAppContent(
    viewModel: AppViewModel,
    onLogout: () -> Unit,
    onSignInClick: () -> Unit = onLogout
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val student by viewModel.student.collectAsStateWithLifecycle()
    val catalogState by viewModel.catalogState.collectAsStateWithLifecycle()
    val completedLessonIds by viewModel.completedLessonIds.collectAsStateWithLifecycle()
    val completedAttempts by viewModel.completedAttempts.collectAsStateWithLifecycle()
    val inProgressAttempts by viewModel.inProgressAttempts.collectAsStateWithLifecycle()
    val activeAttempt by viewModel.activeAttempt.collectAsStateWithLifecycle()
    val isStartingTest by viewModel.isStartingTest.collectAsStateWithLifecycle()
    val isSubmittingTest by viewModel.isSubmittingTest.collectAsStateWithLifecycle()
    val examActionError by viewModel.examActionError.collectAsStateWithLifecycle()
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val isChangingPassword by viewModel.isChangingPassword.collectAsStateWithLifecycle()
    val passwordChangeError by viewModel.passwordChangeError.collectAsStateWithLifecycle()

    val currentMainTab = MainTab.entries.firstOrNull { it.route == currentRoute }

    fun navigateTopTab(tab: MainTab) {
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        val useSideRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useSideRail && currentMainTab != null) {
                AdaptiveSideNavigationRail(
                    currentTab = currentMainTab,
                    onSelectTab = ::navigateTopTab
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .then(if (currentMainTab == null) Modifier.navigationBarsPadding() else Modifier)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    val syncError = (cloudSyncState as? CloudSyncUiState.Error)?.message
                    AnimatedVisibility(visible = syncError != null) {
                        if (syncError != null) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .testTag("cloud_sync_error_banner"),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CloudOff,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = syncError,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                    TextButton(onClick = viewModel::dismissSyncError) {
                                        Text("Dismiss", color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        NavHost(
                            navController = navController,
                            startDestination = MainTab.HOME.route,
                            modifier = Modifier.fillMaxSize(),
                            enterTransition = {
                                val fromTab = MainTab.entries.indexOfFirst { it.route == initialState.destination.route }
                                val toTab = MainTab.entries.indexOfFirst { it.route == targetState.destination.route }
                                val direction = if (fromTab >= 0 && toTab >= 0 && toTab < fromTab) -1 else 1
                                val offsetDivisor = if (fromTab >= 0 && toTab >= 0) 10 else 5
                                slideInHorizontally(
                                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                                    initialOffsetX = { fullWidth -> direction * (fullWidth / offsetDivisor) }
                                ) + fadeIn(
                                    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                                )
                            },
                            exitTransition = {
                                val fromTab = MainTab.entries.indexOfFirst { it.route == initialState.destination.route }
                                val toTab = MainTab.entries.indexOfFirst { it.route == targetState.destination.route }
                                val direction = if (fromTab >= 0 && toTab >= 0 && toTab < fromTab) 1 else -1
                                val offsetDivisor = if (fromTab >= 0 && toTab >= 0) 12 else 8
                                slideOutHorizontally(
                                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                                    targetOffsetX = { fullWidth -> direction * (fullWidth / offsetDivisor) }
                                ) + fadeOut(
                                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                                )
                            },
                            popEnterTransition = {
                                slideInHorizontally(
                                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                                    initialOffsetX = { fullWidth -> -(fullWidth / 6) }
                                ) + fadeIn(
                                    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                                )
                            },
                            popExitTransition = {
                                slideOutHorizontally(
                                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                                    targetOffsetX = { fullWidth -> fullWidth / 5 }
                                ) + fadeOut(
                                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                                )
                            }
                        ) {
                            composable(MainTab.HOME.route) {
                                DashboardScreen(
                                    student = student,
                                    courses = catalogState.courses,
                                    mockTests = catalogState.mockTests,
                                    liveClassesCount = catalogState.liveClasses.size,
                                    certificatesCount = catalogState.certificates.size,
                                    notesCount = catalogState.notes.size,
                                    announcements = catalogState.announcements,
                                    isCatalogLoading = catalogState.isLoading,
                                    completedLessonIds = completedLessonIds,
                                    onOpenProfile = { navigateTopTab(MainTab.PROFILE) },
                                    onOpenCourses = { navigateTopTab(MainTab.COURSES) },
                                    onOpenCourseDetail = { courseId ->
                                        navController.navigate(AppRoutes.courseDetail(courseId))
                                    },
                                    onOpenLesson = { courseId, lessonIndex ->
                                        navController.navigate(AppRoutes.lessonPlayer(courseId, lessonIndex))
                                    },
                                    onOpenStudyMaterials = { courseId, lessonIndex ->
                                        navController.navigate(AppRoutes.studyMaterials(courseId, lessonIndex))
                                    },
                                    onOpenTests = { navigateTopTab(MainTab.TESTS) },
                                    onOpenResults = { navController.navigate(AppRoutes.RESULTS_HISTORY) },
                                    onOpenProgress = { navController.navigate(AppRoutes.MY_PROGRESS) },
                                    onOpenLiveClasses = { navController.navigate(AppRoutes.LIVE_CLASSES) },
                                    onOpenCertificates = { navController.navigate(AppRoutes.CERTIFICATES) },
                                    onOpenNotes = { navController.navigate(AppRoutes.PERSONAL_NOTES) },
                                    onSignInClick = onSignInClick,
                                    analytics = analytics
                                )
                            }

                            composable(MainTab.COURSES.route) {
                                CoursesScreen(
                                    courses = catalogState.courses,
                                    isLoading = catalogState.isLoading,
                                    completedLessonIds = completedLessonIds,
                                    selectedCategory = selectedCategory,
                                    onSelectCategory = viewModel::selectCategory,
                                    onRefresh = viewModel::refreshCatalog,
                                    onOpenCourse = { courseId ->
                                        navController.navigate(AppRoutes.courseDetail(courseId))
                                    }
                                )
                            }

                            composable(MainTab.TESTS.route) {
                                MockTestHubScreen(
                                    inProgressAttempts = inProgressAttempts,
                                    completedAttempts = completedAttempts,
                                    tests = catalogState.mockTests,
                                    courses = catalogState.courses,
                                    isLoading = catalogState.isLoading,
                                    isStartingTest = isStartingTest,
                                    onRefresh = viewModel::refreshCatalog,
                                    onStartNewTest = { testId ->
                                        viewModel.startNewMockTest(testId) { attemptId ->
                                            navController.navigate(AppRoutes.mockExam(attemptId))
                                        }
                                    },
                                    onResumeAttempt = { attemptId, testId ->
                                        viewModel.resumeAttempt(attemptId, testId) { id ->
                                            navController.navigate(AppRoutes.mockExam(id))
                                        }
                                    },
                                    onOpenHistory = {
                                        navController.navigate(AppRoutes.RESULTS_HISTORY)
                                    }
                                )
                            }

                            composable(MainTab.PROFILE.route) {
                                ProfileScreen(
                                    student = student,
                                    courses = catalogState.courses,
                                    liveClassesCount = catalogState.liveClasses.size,
                                    certificatesCount = catalogState.certificates.size,
                                    notesCount = catalogState.notes.size,
                                    analytics = analytics,
                                    completedLessonIds = completedLessonIds,
                                    completedAttempts = completedAttempts,
                                    isChangingPassword = isChangingPassword,
                                    passwordChangeError = passwordChangeError,
                                    onClearPasswordChangeError = viewModel::clearPasswordChangeError,
                                    onChangePassword = { currentPassword, newPassword, onSuccess ->
                                        viewModel.changeStudentPassword(
                                            currentPassword = currentPassword,
                                            newPassword = newPassword,
                                            onReauthenticateWithToken = ::signInWithStudentCustomToken,
                                            onSuccess = onSuccess
                                        )
                                    },
                                    onOpenCourses = { navigateTopTab(MainTab.COURSES) },
                                    onOpenCourseDetail = { courseId ->
                                        navController.navigate(AppRoutes.courseDetail(courseId))
                                    },
                                    onViewResults = { navController.navigate(AppRoutes.RESULTS_HISTORY) },
                                    onOpenProgress = { navController.navigate(AppRoutes.MY_PROGRESS) },
                                    onOpenLiveClasses = { navController.navigate(AppRoutes.LIVE_CLASSES) },
                                    onOpenCertificates = { navController.navigate(AppRoutes.CERTIFICATES) },
                                    onOpenNotes = { navController.navigate(AppRoutes.PERSONAL_NOTES) },
                                    onLogout = onLogout,
                                    onSignInClick = onSignInClick
                                )
                            }

                            composable(AppRoutes.MY_PROGRESS) {
                                ProgressScreen(
                                    courses = catalogState.courses,
                                    analytics = analytics,
                                    completedLessonIds = completedLessonIds,
                                    onOpenCourseDetail = { courseId ->
                                        navController.navigate(AppRoutes.courseDetail(courseId))
                                    },
                                    onOpenCourses = { navigateTopTab(MainTab.COURSES) },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(AppRoutes.LIVE_CLASSES) {
                                LiveClassesScreen(
                                    liveClasses = catalogState.liveClasses,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(AppRoutes.CERTIFICATES) {
                                CertificatesScreen(
                                    certificates = catalogState.certificates,
                                    onBack = { navController.popBackStack() },
                                    isGuestMode = student.isGuest,
                                    onSignInClick = onSignInClick
                                )
                            }

                            composable(AppRoutes.PERSONAL_NOTES) {
                                PersonalNotesScreen(
                                    notes = catalogState.notes,
                                    onSaveNote = { title, content, onDone ->
                                        viewModel.savePersonalNote(
                                            title = title,
                                            content = content,
                                            onComplete = onDone
                                        )
                                    },
                                    onDeleteNote = viewModel::deletePersonalNote,
                                    onBack = { navController.popBackStack() },
                                    isGuestMode = student.isGuest,
                                    onSignInClick = onSignInClick
                                )
                            }

                            composable(
                                route = AppRoutes.COURSE_DETAIL,
                                arguments = listOf(navArgument("courseId") { type = NavType.StringType })
                            ) { entry ->
                                val courseId = entry.arguments?.getString("courseId").orEmpty()
                                CourseDetailScreen(
                                    courseId = courseId,
                                    courses = catalogState.courses,
                                    completedLessonIds = completedLessonIds,
                                    onOpenLesson = { id, lessonIndex ->
                                        navController.navigate(AppRoutes.lessonPlayer(id, lessonIndex))
                                    },
                                    onOpenStudyMaterials = { id, lessonIndex ->
                                        navController.navigate(AppRoutes.studyMaterials(id, lessonIndex))
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(
                                route = AppRoutes.LESSON_PLAYER,
                                arguments = listOf(
                                    navArgument("courseId") { type = NavType.StringType },
                                    navArgument("lessonIndex") { type = NavType.IntType }
                                )
                            ) { entry ->
                                val courseId = entry.arguments?.getString("courseId").orEmpty()
                                val lessonIndex = entry.arguments?.getInt("lessonIndex") ?: 0
                                LessonPlayerScreen(
                                    courseId = courseId,
                                    lessonIndex = lessonIndex,
                                    courses = catalogState.courses,
                                    completedLessonIds = completedLessonIds,
                                    onSelectLesson = { newIndex ->
                                        navController.navigate(AppRoutes.lessonPlayer(courseId, newIndex)) {
                                            popUpTo(AppRoutes.LESSON_PLAYER) { inclusive = true }
                                        }
                                    },
                                    onToggleCompleted = viewModel::toggleLessonCompletion,
                                    onOpenStudyMaterials = { id, idx ->
                                        navController.navigate(AppRoutes.studyMaterials(id, idx))
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(
                                route = AppRoutes.STUDY_MATERIALS,
                                arguments = listOf(
                                    navArgument("courseId") { type = NavType.StringType },
                                    navArgument("lessonIndex") { type = NavType.IntType }
                                )
                            ) { entry ->
                                val courseId = entry.arguments?.getString("courseId").orEmpty()
                                val lessonIndex = entry.arguments?.getInt("lessonIndex") ?: 0
                                StudyMaterialsScreen(
                                    courseId = courseId,
                                    lessonIndex = lessonIndex,
                                    courses = catalogState.courses,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(
                                route = AppRoutes.MOCK_EXAM,
                                arguments = listOf(navArgument("attemptId") { type = NavType.StringType })
                            ) { entry ->
                                val attemptId = entry.arguments?.getString("attemptId").orEmpty()
                                LaunchedEffect(attemptId) {
                                    viewModel.setActiveAttemptId(attemptId)
                                }
                                MockExamPlayerScreen(
                                    attempt = activeAttempt,
                                    tests = catalogState.mockTests,
                                    isSubmitting = isSubmittingTest,
                                    examError = examActionError,
                                    onDismissExamError = viewModel::dismissExamError,
                                    onSelectOption = viewModel::selectAnswerOption,
                                    onConfirmAndLock = viewModel::confirmAndLockAnswer,
                                    onNavigateQuestion = viewModel::navigateToQuestion,
                                    onSubmitTest = { id ->
                                        viewModel.submitMockTest(id) { submittedId ->
                                            navController.navigate(AppRoutes.attemptDetail(submittedId)) {
                                                popUpTo(AppRoutes.MOCK_EXAM) { inclusive = true }
                                            }
                                        }
                                    },
                                    onBackToHub = { navController.popBackStack() }
                                )
                            }

                            composable(AppRoutes.RESULTS_HISTORY) {
                                ResultsHistoryScreen(
                                    completedAttempts = completedAttempts,
                                    onBack = { navController.popBackStack() },
                                    onOpenAttemptDetail = { attemptId ->
                                        navController.navigate(AppRoutes.attemptDetail(attemptId))
                                    },
                                    onTakeMockTest = {
                                        navController.popBackStack()
                                        navigateTopTab(MainTab.TESTS)
                                    }
                                )
                            }

                            composable(
                                route = AppRoutes.ATTEMPT_DETAIL,
                                arguments = listOf(navArgument("attemptId") { type = NavType.StringType })
                            ) { entry ->
                                val attemptId = entry.arguments?.getString("attemptId").orEmpty()
                                val detailAttempt by viewModel.observeAttempt(attemptId)
                                    .collectAsStateWithLifecycle(initialValue = null)
                                AttemptDetailScreen(
                                    student = student,
                                    attempt = detailAttempt,
                                    tests = catalogState.mockTests,
                                    onBack = { navController.popBackStack() },
                                    onRetryTest = { testId ->
                                        viewModel.startNewMockTest(testId) { newAttemptId ->
                                            navController.navigate(AppRoutes.mockExam(newAttemptId)) {
                                                popUpTo(AppRoutes.ATTEMPT_DETAIL) { inclusive = true }
                                            }
                                        }
                                    },
                                    onBackToDashboard = {
                                        navController.popBackStack(MainTab.HOME.route, inclusive = false)
                                        navigateTopTab(MainTab.HOME)
                                    }
                                )
                            }
                        }

                        if (!useSideRail && currentMainTab != null) {
                            AppBottomNavigationBar(
                                currentTab = currentMainTab,
                                onSelectTab = ::navigateTopTab,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }
            }
        }
    }
}

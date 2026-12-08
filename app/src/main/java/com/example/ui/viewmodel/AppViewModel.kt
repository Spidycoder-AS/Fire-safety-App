package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.AccountStatus
import com.example.data.model.ApprovalStatus
import com.example.data.model.AttemptStatus
import com.example.data.model.CourseCategory
import com.example.data.model.DynamicCatalogState
import com.example.data.model.LearningAnalytics
import com.example.data.model.StudentAccount
import com.example.data.model.TestAttemptWithAnswers
import com.example.data.remote.BackendCallException
import com.example.data.remote.BackendErrorReason
import com.example.data.remote.BackendFunctionsGateway
import com.example.data.remote.CloudSyncGateway
import com.example.data.remote.GuestCatalogResult
import com.example.data.remote.UserProfile
import com.example.data.repository.AnalyticsCalculator
import com.example.data.repository.LearningRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AuthSubScreen {
    LOGIN,
    FORGOT_PASSWORD,
    ADMIN_PORTAL_NOTICE
}

enum class AuthLoginMethod {
    MOBILE_OTP,
    STUDENT_ID
}

data class AuthUiState(
    val showWelcome: Boolean = true,
    val authSubScreen: AuthSubScreen = AuthSubScreen.LOGIN,
    val loginMethod: AuthLoginMethod = AuthLoginMethod.MOBILE_OTP,
    val countryCodeInput: String = "+91",
    val phoneNumberInput: String = "",
    val otpCodeInput: String = "",
    val verificationId: String? = null,
    val otpSentToE164: String? = null,
    val resendCooldownSeconds: Int = 0,
    val isSendingOtp: Boolean = false,
    val isVerifyingOtp: Boolean = false,
    val isCheckingAutoSignIn: Boolean = false,
    val isSigningIn: Boolean = false,
    val authError: String? = null,
    val studentIdInput: String = "",
    val passwordInput: String = "",
    val passwordVisible: Boolean = false,
    val forgotStudentIdInput: String = "",
    val isSubmittingForgot: Boolean = false,
    val forgotMessage: String? = null,
    val forgotError: String? = null
)

sealed interface CloudSyncUiState {
    data object Idle : CloudSyncUiState
    data object Syncing : CloudSyncUiState
    data object Synced : CloudSyncUiState
    data class Error(val message: String) : CloudSyncUiState
}

sealed interface StudentAccessGateState {
    data object Loading : StudentAccessGateState
    data class PendingApproval(val student: StudentAccount) : StudentAccessGateState
    data class RejectedApproval(val student: StudentAccount, val reason: String?) : StudentAccessGateState
    data class DisabledAccount(val student: StudentAccount, val reason: String?) : StudentAccessGateState
    data class SuspendedAccount(val student: StudentAccount, val reason: String?) : StudentAccessGateState
    data class PasswordResetRequired(val student: StudentAccount) : StudentAccessGateState
    data class ApprovedActive(val student: StudentAccount) : StudentAccessGateState
    data class Error(val message: String) : StudentAccessGateState
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(
    private val repository: LearningRepository,
    private val currentUserId: String,
    initialStudent: StudentAccount,
    private val firestoreSync: CloudSyncGateway? = null,
    private val backendFunctions: BackendFunctionsGateway? = null,
    initialPhoneOtpVerifiedSession: Boolean = false,
    private val phoneOtpSessionChecker: (suspend () -> Boolean)? = null,
    private val isGuestSession: Boolean = false,
    private val bundledFallbackCatalog: (() -> GuestCatalogResult)? = null
) : ViewModel() {

    private val _student = MutableStateFlow(initialStudent)
    val student: StateFlow<StudentAccount> = _student.asStateFlow()

    private val _accessGateState = MutableStateFlow<StudentAccessGateState>(
        if (isGuestSession || (firestoreSync == null && initialStudent.isApprovedAndActive)) {
            StudentAccessGateState.ApprovedActive(initialStudent)
        } else {
            StudentAccessGateState.Loading
        }
    )
    val accessGateState: StateFlow<StudentAccessGateState> = _accessGateState.asStateFlow()

    private val _catalogState = MutableStateFlow(
        DynamicCatalogState(
            isLoading = isGuestSession || firestoreSync != null
        )
    )
    val catalogState: StateFlow<DynamicCatalogState> = _catalogState.asStateFlow()

    private val _selectedCategory = MutableStateFlow<CourseCategory?>(null)
    val selectedCategory: StateFlow<CourseCategory?> = _selectedCategory.asStateFlow()

    private val _activeAttemptId = MutableStateFlow<String?>(null)
    val activeAttemptId: StateFlow<String?> = _activeAttemptId.asStateFlow()

    private val _isStartingTest = MutableStateFlow(false)
    val isStartingTest: StateFlow<Boolean> = _isStartingTest.asStateFlow()

    private val _isSubmittingTest = MutableStateFlow(false)
    val isSubmittingTest: StateFlow<Boolean> = _isSubmittingTest.asStateFlow()

    private val _isChangingPassword = MutableStateFlow(false)
    val isChangingPassword: StateFlow<Boolean> = _isChangingPassword.asStateFlow()

    private val _passwordChangeError = MutableStateFlow<String?>(null)
    val passwordChangeError: StateFlow<String?> = _passwordChangeError.asStateFlow()

    private val _examActionError = MutableStateFlow<String?>(null)
    val examActionError: StateFlow<String?> = _examActionError.asStateFlow()

    private val _cloudSyncState = MutableStateFlow<CloudSyncUiState>(CloudSyncUiState.Idle)
    val cloudSyncState: StateFlow<CloudSyncUiState> = _cloudSyncState.asStateFlow()

    private val _isPhoneOtpVerifiedSession = MutableStateFlow(initialPhoneOtpVerifiedSession)
    val isPhoneOtpVerifiedSession: StateFlow<Boolean> = _isPhoneOtpVerifiedSession.asStateFlow()

    private val inFlightStarts = mutableSetOf<String>()
    private val inFlightSubmissions = mutableSetOf<String>()
    private var profileJob: Job? = null
    private var protectedSyncJob: Job? = null

    private val isApprovedFlow = _accessGateState

    val completedLessonIds: StateFlow<Set<String>> = isApprovedFlow
        .flatMapLatest { gate ->
            if (gate is StudentAccessGateState.ApprovedActive) {
                repository.observeCompletedLessonIds(currentUserId)
            } else {
                flowOf(emptySet())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val completedAttempts: StateFlow<List<TestAttemptWithAnswers>> = isApprovedFlow
        .flatMapLatest { gate ->
            if (gate is StudentAccessGateState.ApprovedActive) {
                repository.observeCompletedAttempts(currentUserId)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val inProgressAttempts: StateFlow<List<TestAttemptWithAnswers>> = isApprovedFlow
        .flatMapLatest { gate ->
            if (gate is StudentAccessGateState.ApprovedActive) {
                repository.observeInProgressAttempts(currentUserId)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeAttempt: StateFlow<TestAttemptWithAnswers?> = combine(
        _accessGateState,
        _activeAttemptId
    ) { gate, id ->
        if (gate is StudentAccessGateState.ApprovedActive) id else null
    }.flatMapLatest { id ->
        if (id == null) flowOf(null) else repository.observeAttempt(id, currentUserId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val completedLessonProgress = isApprovedFlow.flatMapLatest { gate ->
        if (gate is StudentAccessGateState.ApprovedActive) {
            repository.observeCompletedLessons(currentUserId)
        } else {
            flowOf(emptyList())
        }
    }

    val analytics: StateFlow<LearningAnalytics> = combine(
        completedLessonProgress,
        completedAttempts,
        _catalogState
    ) { lessons, attempts, catalog ->
        AnalyticsCalculator.compute(
            completedLessons = lessons,
            completedAttempts = attempts,
            courses = catalog.courses
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AnalyticsCalculator.compute(emptyList(), emptyList())
    )

    init {
        if (isGuestSession) {
            viewModelScope.launch {
                val (_, cachedCatalog) = repository.loadCachedHomeSnapshot(currentUserId)
                val hasCachedCourses = cachedCatalog != null && cachedCatalog.courses.isNotEmpty()
                if (hasCachedCourses) {
                    _catalogState.value = cachedCatalog.copy(isLoading = false, errorMessage = null)
                }
                refreshGuestCatalogInternal(showLoading = !hasCachedCourses)
            }
        } else {
            if (currentUserId.isNotBlank() && firestoreSync != null) {
                viewModelScope.launch {
                    val (cachedStudent, cachedCatalog) = repository.loadCachedHomeSnapshot(currentUserId)
                    val hasCachedApprovedProfile = cachedStudent != null &&
                        cachedStudent.userUid == currentUserId &&
                        cachedStudent.isApprovedAndActive
                    if (hasCachedApprovedProfile) {
                        _student.value = cachedStudent
                        if (cachedCatalog != null && cachedCatalog.courses.isNotEmpty()) {
                            _catalogState.value = cachedCatalog.copy(isLoading = false, errorMessage = null)
                        }
                        _accessGateState.value = StudentAccessGateState.ApprovedActive(cachedStudent)
                    }
                    startCloudSynchronization(hasCachedApprovedProfile = hasCachedApprovedProfile)
                }
            }
            val checker = phoneOtpSessionChecker
            if (currentUserId.isNotBlank() && checker != null) {
                viewModelScope.launch {
                    val claimVerified = runCatching { checker() }.getOrDefault(initialPhoneOtpVerifiedSession)
                    _isPhoneOtpVerifiedSession.value = claimVerified || initialPhoneOtpVerifiedSession
                }
            }
        }
    }

    fun retryProfileSync() {
        if (isGuestSession) {
            refreshCatalog()
            return
        }
        if (currentUserId.isNotBlank() && firestoreSync != null) {
            startCloudSynchronization()
        }
    }

    private fun startCloudSynchronization(hasCachedApprovedProfile: Boolean = false) {
        val sync = firestoreSync ?: return
        profileJob?.cancel()
        if (!hasCachedApprovedProfile) {
            cancelProtectedDataStreams()
            _accessGateState.value = StudentAccessGateState.Loading
        } else if (protectedSyncJob?.isActive != true) {
            startProtectedDataStreams()
        }
        _cloudSyncState.value = CloudSyncUiState.Syncing

        profileJob = viewModelScope.launch {
            val initialProfileResult = sync.fetchUserProfileOnce(currentUserId)
            initialProfileResult.onSuccess { initialProfile ->
                if (initialProfile == null) {
                    _accessGateState.value = StudentAccessGateState.Error(
                        "Your student profile is not provisioned yet. Please contact your institute administrator."
                    )
                    _cloudSyncState.value = CloudSyncUiState.Error("Student profile missing.")
                } else {
                    applyProfileSnapshot(initialProfile)
                }
            }.onFailure { err ->
                val msg = mapSyncErrorMessage(err, "Unable to verify your student account status.")
                _cloudSyncState.value = CloudSyncUiState.Error(msg)
                if (!hasCachedApprovedProfile || _accessGateState.value is StudentAccessGateState.Loading) {
                    _accessGateState.value = StudentAccessGateState.Error(msg)
                }
            }

            sync.observeUserProfile(currentUserId)
                .onEach { profile ->
                    if (profile == null) {
                        _accessGateState.value = StudentAccessGateState.Error(
                            "Your student profile is not provisioned yet. Please contact your institute administrator."
                        )
                    } else {
                        applyProfileSnapshot(profile)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Profile sync stream interrupted: ${rootError::class.java.simpleName}")
                    val msg = mapSyncErrorMessage(rootError, "Unable to verify your student account status.")
                    _cloudSyncState.value = CloudSyncUiState.Error(msg)
                    if (_accessGateState.value is StudentAccessGateState.Loading) {
                        _accessGateState.value = StudentAccessGateState.Error(msg)
                    }
                }
                .launchIn(this)
        }
    }

    fun clearPasswordChangeError() {
        _passwordChangeError.value = null
    }

    fun changeStudentPassword(
        currentPassword: String?,
        newPassword: String,
        onReauthenticateWithToken: suspend (String) -> Result<*> = { Result.success(Unit) },
        onSuccess: () -> Unit = {}
    ) {
        if (isGuestSession) {
            _passwordChangeError.value = "Sign in with a student account to manage passwords."
            return
        }
        if (_isChangingPassword.value) return
        val functions = backendFunctions
        if (functions == null) {
            _passwordChangeError.value = "Password service is unavailable."
            return
        }
        _isChangingPassword.value = true
        _passwordChangeError.value = null
        viewModelScope.launch {
            try {
                val res = functions.changeStudentPassword(
                    currentPassword = currentPassword,
                    newPassword = newPassword
                )
                res.onSuccess { result ->
                    if (result.customToken.isNotBlank()) {
                        onReauthenticateWithToken(result.customToken).onFailure { err ->
                            _passwordChangeError.value =
                                err.localizedMessage ?: "Password updated, but session refresh failed. Please sign in again."
                            return@launch
                        }
                    }
                    _isPhoneOtpVerifiedSession.value = false
                    val updatedStudent = _student.value.copy(
                        passwordResetRequired = result.passwordResetRequired
                    )
                    _student.value = updatedStudent
                    updateGateFromStudent(updatedStudent)
                    _cloudSyncState.value = CloudSyncUiState.Synced
                    onSuccess()
                }.onFailure { err ->
                    val msg = (err as? BackendCallException)?.userMessage
                        ?: err.localizedMessage
                        ?: "Unable to update password right now."
                    _passwordChangeError.value = msg
                }
            } finally {
                _isChangingPassword.value = false
            }
        }
    }

    private fun applyProfileSnapshot(profile: UserProfile) {
        val updatedStudent = _student.value.copy(
            studentId = profile.studentId?.takeIf { it.isNotBlank() } ?: _student.value.studentId,
            userUid = currentUserId,
            name = profile.displayName.ifBlank { _student.value.name },
            email = profile.email.ifBlank { _student.value.email },
            mobileNumber = profile.mobileNumber?.takeIf { it.isNotBlank() },
            courseTitle = profile.courseTitle.ifBlank { _student.value.courseTitle },
            batchLabel = profile.batchLabel.ifBlank { _student.value.batchLabel },
            approvalStatus = ApprovalStatus.fromRaw(profile.approvalStatus),
            accountStatus = AccountStatus.fromRaw(profile.accountStatus),
            passwordResetRequired = profile.passwordResetRequired,
            rejectionReason = profile.rejectionReason?.takeIf { it.isNotBlank() },
            disabledReason = profile.disabledReason?.takeIf { it.isNotBlank() },
            suspendedReason = profile.suspendedReason?.takeIf { it.isNotBlank() },
            isProfileLoaded = true
        )
        _student.value = updatedStudent
        _cloudSyncState.value = CloudSyncUiState.Synced
        updateGateFromStudent(updatedStudent)
        viewModelScope.launch {
            repository.saveCachedHomeSnapshot(
                studentId = currentUserId,
                student = updatedStudent
            )
        }
    }

    private fun updateGateFromStudent(student: StudentAccount) {
        val nextGate = when {
            student.accountStatus == AccountStatus.DISABLED ->
                StudentAccessGateState.DisabledAccount(student, student.disabledReason)
            student.accountStatus == AccountStatus.SUSPENDED ->
                StudentAccessGateState.SuspendedAccount(student, student.suspendedReason)
            student.approvalStatus == ApprovalStatus.REJECTED ->
                StudentAccessGateState.RejectedApproval(student, student.rejectionReason)
            student.approvalStatus != ApprovalStatus.APPROVED ->
                StudentAccessGateState.PendingApproval(student)
            student.passwordResetRequired ->
                StudentAccessGateState.PasswordResetRequired(student)
            else ->
                StudentAccessGateState.ApprovedActive(student)
        }
        val wasApproved = _accessGateState.value is StudentAccessGateState.ApprovedActive
        _accessGateState.value = nextGate

        if (nextGate is StudentAccessGateState.ApprovedActive) {
            if (!wasApproved || protectedSyncJob?.isActive != true) {
                startProtectedDataStreams()
            }
        } else {
            cancelProtectedDataStreams()
        }
    }

    private fun persistCatalogSnapshot() {
        val snapshot = _catalogState.value
        if (snapshot.courses.isEmpty() && snapshot.mockTests.isEmpty() && snapshot.notes.isEmpty()) return
        viewModelScope.launch {
            repository.saveCachedHomeSnapshot(
                studentId = currentUserId,
                catalog = snapshot
            )
        }
    }

    private fun startProtectedDataStreams() {
        val sync = firestoreSync ?: return
        protectedSyncJob?.cancel()
        protectedSyncJob = viewModelScope.launch {
            if (_catalogState.value.courses.isEmpty()) {
                _catalogState.update { it.copy(isLoading = true, errorMessage = null) }
            }

            sync.observePublishedCourses()
                .onEach { remoteCourses ->
                    val effectiveCourses = if (remoteCourses.isNotEmpty()) {
                        remoteCourses
                    } else {
                        bundledFallbackCatalog?.invoke()?.courses ?: remoteCourses
                    }
                    _catalogState.update { current ->
                        current.copy(
                            isLoading = false,
                            courses = effectiveCourses,
                            errorMessage = null
                        )
                    }
                    _cloudSyncState.value = CloudSyncUiState.Synced
                    persistCatalogSnapshot()
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Courses realtime stream interrupted: ${error::class.java.simpleName}")
                    _catalogState.update { current ->
                        val fallbackCourses = if (current.courses.isNotEmpty()) {
                            current.courses
                        } else {
                            bundledFallbackCatalog?.invoke()?.courses ?: emptyList()
                        }
                        current.copy(
                            isLoading = false,
                            courses = fallbackCourses,
                            errorMessage = mapSyncErrorMessage(error, "Unable to refresh courses right now.")
                        )
                    }
                }
                .launchIn(this)

            sync.observePublishedMockTests()
                .onEach { remoteTests ->
                    _catalogState.update { current ->
                        current.copy(mockTests = remoteTests)
                    }
                    persistCatalogSnapshot()
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Mock tests realtime stream interrupted: ${error::class.java.simpleName}")
                }
                .launchIn(this)

            sync.observePublishedLiveClasses()
                .onEach { remoteClasses ->
                    _catalogState.update { current ->
                        current.copy(liveClasses = remoteClasses)
                    }
                    persistCatalogSnapshot()
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Live classes realtime stream interrupted: ${error::class.java.simpleName}")
                }
                .launchIn(this)

            sync.observeStudentCertificates(currentUserId)
                .onEach { remoteCerts ->
                    _catalogState.update { current ->
                        current.copy(certificates = remoteCerts)
                    }
                    persistCatalogSnapshot()
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Certificates realtime stream interrupted: ${error::class.java.simpleName}")
                }
                .launchIn(this)

            sync.observeLessonProgress(currentUserId)
                .onEach { remoteLessons ->
                    repository.mergeRemoteLessons(currentUserId, remoteLessons)
                    _cloudSyncState.value = CloudSyncUiState.Synced
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Lesson progress sync stream interrupted: ${rootError::class.java.simpleName}")
                    _cloudSyncState.value = CloudSyncUiState.Error(
                        mapSyncErrorMessage(rootError, "Lesson sync is currently unavailable.")
                    )
                }
                .launchIn(this)

            sync.observeTestAttempts(currentUserId)
                .onEach { remoteAttempts ->
                    repository.mergeRemoteAttempts(currentUserId, remoteAttempts)
                    _cloudSyncState.value = CloudSyncUiState.Synced
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Test attempts sync stream interrupted: ${rootError::class.java.simpleName}")
                    _cloudSyncState.value = CloudSyncUiState.Error(
                        mapSyncErrorMessage(rootError, "Test history sync is currently unavailable.")
                    )
                }
                .launchIn(this)

            sync.observePersonalNotes(currentUserId)
                .onEach { notes ->
                    _catalogState.update { it.copy(notes = notes) }
                    persistCatalogSnapshot()
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Notes stream interrupted: ${error::class.java.simpleName}")
                }
                .launchIn(this)
        }
    }

    private fun cancelProtectedDataStreams() {
        protectedSyncJob?.cancel()
        protectedSyncJob = null
        _catalogState.value = DynamicCatalogState()
        _activeAttemptId.value = null
        _examActionError.value = null
    }

    fun refreshCatalog() {
        if (_accessGateState.value !is StudentAccessGateState.ApprovedActive) return
        if (isGuestSession) {
            viewModelScope.launch {
                refreshGuestCatalogInternal()
            }
            return
        }
        val sync = firestoreSync ?: return
        viewModelScope.launch {
            refreshCatalogInternal(sync)
        }
    }

    private suspend fun refreshGuestCatalogInternal(showLoading: Boolean = true) {
        if (showLoading) {
            _catalogState.update { it.copy(isLoading = true, errorMessage = null) }
        }

        val workerRes = backendFunctions?.fetchGuestCatalog()
        if (workerRes != null && workerRes.isSuccess) {
            val catalog = workerRes.getOrThrow()
            val resolvedCourses = if (catalog.courses.isNotEmpty() || bundledFallbackCatalog == null) {
                catalog.courses
            } else {
                bundledFallbackCatalog.invoke().courses
            }
            _catalogState.update { current ->
                current.copy(
                    isLoading = false,
                    courses = resolvedCourses,
                    mockTests = catalog.mockTests,
                    liveClasses = catalog.liveClasses,
                    certificates = emptyList(),
                    notes = emptyList(),
                    errorMessage = null
                )
            }
            persistCatalogSnapshot()
            if (_cloudSyncState.value is CloudSyncUiState.Error) {
                _cloudSyncState.value = CloudSyncUiState.Idle
            }
            return
        }

        val fallback = bundledFallbackCatalog?.invoke()
        if (fallback != null && fallback.courses.isNotEmpty()) {
            _catalogState.update { current ->
                current.copy(
                    isLoading = false,
                    courses = if (current.courses.isNotEmpty()) current.courses else fallback.courses,
                    mockTests = if (current.mockTests.isNotEmpty()) current.mockTests else fallback.mockTests,
                    liveClasses = if (current.liveClasses.isNotEmpty()) current.liveClasses else fallback.liveClasses,
                    certificates = emptyList(),
                    notes = emptyList(),
                    errorMessage = null
                )
            }
            persistCatalogSnapshot()
            if (_cloudSyncState.value is CloudSyncUiState.Error) {
                _cloudSyncState.value = CloudSyncUiState.Idle
            }
            return
        }

        val err = workerRes?.exceptionOrNull()
        val msg = err?.let {
            mapSyncErrorMessage(it, "Unable to load published courses right now.")
        } ?: "Guest catalog service is unavailable right now."
        _catalogState.update { current ->
            current.copy(
                isLoading = false,
                certificates = emptyList(),
                notes = emptyList(),
                errorMessage = if (current.courses.isEmpty()) msg else null
            )
        }
        if (_catalogState.value.courses.isEmpty()) {
            _cloudSyncState.value = CloudSyncUiState.Error(msg)
        }
    }

    private suspend fun refreshCatalogInternal(sync: CloudSyncGateway) {
        _catalogState.update { it.copy(isLoading = true, errorMessage = null) }
        coroutineScope {
            val coursesDeferred = async { sync.fetchPublishedCourses() }
            val testsDeferred = async { sync.fetchPublishedMockTests() }
            val classesDeferred = async { sync.fetchPublishedLiveClasses() }
            val certsDeferred = async { sync.fetchStudentCertificates(currentUserId) }

            val coursesRes = coursesDeferred.await()
            val testsRes = testsDeferred.await()
            val classesRes = classesDeferred.await()
            val certsRes = certsDeferred.await()

            val firstError = coursesRes.exceptionOrNull()
                ?: testsRes.exceptionOrNull()
                ?: classesRes.exceptionOrNull()
                ?: certsRes.exceptionOrNull()

            _catalogState.update { current ->
                val remoteCourses = coursesRes.getOrElse { current.courses }
                val effectiveCourses = if (remoteCourses.isNotEmpty()) {
                    remoteCourses
                } else {
                    bundledFallbackCatalog?.invoke()?.courses ?: remoteCourses
                }
                current.copy(
                    isLoading = false,
                    courses = effectiveCourses,
                    mockTests = testsRes.getOrElse { current.mockTests },
                    liveClasses = classesRes.getOrElse { current.liveClasses },
                    certificates = certsRes.getOrElse { current.certificates },
                    errorMessage = firstError?.let {
                        mapSyncErrorMessage(it, "Unable to refresh institute content right now.")
                    }
                )
            }
            persistCatalogSnapshot()
        }
    }

    fun selectCategory(category: CourseCategory?) {
        _selectedCategory.value = category
    }

    fun dismissSyncError() {
        if (_cloudSyncState.value is CloudSyncUiState.Error) {
            _cloudSyncState.value = CloudSyncUiState.Idle
        }
    }

    fun dismissExamError() {
        _examActionError.value = null
    }

    fun toggleLessonCompletion(lessonId: String, courseId: String, completed: Boolean) {
        if (_accessGateState.value !is StudentAccessGateState.ApprovedActive) return
        viewModelScope.launch {
            val entity = repository.setLessonCompleted(
                studentId = currentUserId,
                lessonId = lessonId,
                courseId = courseId,
                completed = completed,
                isSynced = false
            )
            if (isGuestSession) {
                return@launch
            }
            if (firestoreSync != null) {
                _cloudSyncState.value = CloudSyncUiState.Syncing
                firestoreSync.upsertLessonProgress(entity)
                    .onSuccess {
                        repository.markLessonSynced(currentUserId, lessonId, true)
                        _cloudSyncState.value = CloudSyncUiState.Synced
                    }
                    .onFailure { err ->
                        _cloudSyncState.value = CloudSyncUiState.Error(
                            mapSyncErrorMessage(err, "Saved on this device; cloud sync is pending.")
                        )
                    }
            }
        }
    }

    fun startNewMockTest(testId: String, onAttemptReady: (String) -> Unit) {
        if (_accessGateState.value !is StudentAccessGateState.ApprovedActive) return
        if (isGuestSession) {
            val test = _catalogState.value.mockTests.firstOrNull { it.id == testId }
            if (test == null || test.questions.isEmpty()) {
                _examActionError.value = "This mock test has no published questions yet."
                return
            }
            if (!inFlightStarts.add(testId)) return
            _isStartingTest.value = true
            _examActionError.value = null
            viewModelScope.launch {
                try {
                    val attempt = repository.startOrResumeGuestAttempt(currentUserId, test)
                    _activeAttemptId.value = attempt.attemptId
                    onAttemptReady(attempt.attemptId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _examActionError.value = e.localizedMessage ?: "Unable to start mock test."
                } finally {
                    inFlightStarts.remove(testId)
                    _isStartingTest.value = false
                }
            }
            return
        }

        val functions = backendFunctions
        if (functions == null) {
            _examActionError.value = "Exam service is unavailable."
            return
        }
        if (!inFlightStarts.add(testId)) return
        _isStartingTest.value = true
        _examActionError.value = null
        viewModelScope.launch {
            try {
                val res = functions.startTestAttempt(testId)
                res.onSuccess { started ->
                    repository.cacheServerStartedAttempt(
                        studentId = currentUserId,
                        attempt = started.attempt,
                        questions = started.questions
                    )
                    _activeAttemptId.value = started.attemptId
                    _cloudSyncState.value = CloudSyncUiState.Synced
                    onAttemptReady(started.attemptId)
                }.onFailure { err ->
                    val backendErr = err as? BackendCallException
                    val offlineCached = if (backendErr?.reason == BackendErrorReason.UNAVAILABLE) {
                        repository.observeInProgressAttempts(currentUserId).first().firstOrNull {
                            it.testId == testId &&
                                it.questions.isNotEmpty() &&
                                (it.deadlineAtMillis == 0L || it.deadlineAtMillis > System.currentTimeMillis())
                        }
                    } else {
                        null
                    }
                    if (offlineCached != null) {
                        _activeAttemptId.value = offlineCached.attemptId
                        _examActionError.value =
                            "Offline mode: opened cached exam questions. Reconnect before locking or submitting."
                        onAttemptReady(offlineCached.attemptId)
                    } else {
                        val msg = backendErr?.userMessage ?: "Selected mock test is currently unavailable."
                        _examActionError.value = msg
                        _cloudSyncState.value = CloudSyncUiState.Error(msg)
                    }
                }
            } finally {
                inFlightStarts.remove(testId)
                _isStartingTest.value = false
            }
        }
    }

    fun resumeAttempt(attemptId: String, testId: String, onAttemptReady: (String) -> Unit) {
        if (_accessGateState.value !is StudentAccessGateState.ApprovedActive) return
        if (isGuestSession || backendFunctions == null) {
            _activeAttemptId.value = attemptId
            onAttemptReady(attemptId)
            return
        }
        startNewMockTest(testId = testId, onAttemptReady = onAttemptReady)
    }

    fun setActiveAttemptId(attemptId: String) {
        _activeAttemptId.value = attemptId
    }

    fun selectAnswerOption(attemptId: String, questionIndex: Int, optionIndex: Int) {
        if (_accessGateState.value !is StudentAccessGateState.ApprovedActive) return
        viewModelScope.launch {
            val localUpdated = repository.updateLocalOptionSelection(
                attemptId = attemptId,
                studentId = currentUserId,
                questionIndex = questionIndex,
                optionIndex = optionIndex
            )
            if (!localUpdated || isGuestSession) return@launch

            val functions = backendFunctions ?: return@launch
            _cloudSyncState.value = CloudSyncUiState.Syncing
            functions.saveExamAnswer(
                attemptId = attemptId,
                questionIndex = questionIndex,
                selectedOptionIndex = optionIndex
            ).onSuccess {
                _cloudSyncState.value = CloudSyncUiState.Synced
            }.onFailure { err ->
                val backendErr = err as? BackendCallException
                val msg = backendErr?.userMessage
                    ?: "Answer saved on this device; server sync is pending."
                _examActionError.value = msg
                _cloudSyncState.value = CloudSyncUiState.Error(msg)
            }
        }
    }

    fun confirmAndLockAnswer(attemptId: String, questionIndex: Int) {
        if (_accessGateState.value !is StudentAccessGateState.ApprovedActive) return
        if (isGuestSession) {
            viewModelScope.launch {
                val locked = repository.lockLocalAnswer(
                    attemptId = attemptId,
                    studentId = currentUserId,
                    questionIndex = questionIndex
                )
                if (!locked) {
                    _examActionError.value = "Select an option before confirming this answer."
                }
            }
            return
        }
        val functions = backendFunctions ?: return
        viewModelScope.launch {
            val snapshot = repository.getAttemptSnapshot(attemptId, currentUserId) ?: return@launch
            val selectedOption = snapshot.answers
                .firstOrNull { it.questionIndex == questionIndex }
                ?.selectedOptionIndex
                ?: return@launch

            _cloudSyncState.value = CloudSyncUiState.Syncing
            functions.lockExamAnswer(
                attemptId = attemptId,
                questionIndex = questionIndex,
                selectedOptionIndex = selectedOption
            ).onSuccess { locked ->
                repository.applyServerLockedAnswer(
                    attemptId = attemptId,
                    studentId = currentUserId,
                    questionIndex = locked.questionIndex,
                    selectedOptionIndex = locked.selectedOptionIndex,
                    lockedAtMillis = locked.lockedAtMillis
                )
                _cloudSyncState.value = CloudSyncUiState.Synced
            }.onFailure { err ->
                val backendErr = err as? BackendCallException
                val msg = backendErr?.userMessage ?: "Could not lock this answer right now."
                _examActionError.value = msg
                _cloudSyncState.value = CloudSyncUiState.Error(msg)
            }
        }
    }

    fun navigateToQuestion(attemptId: String, questionIndex: Int) {
        if (_accessGateState.value !is StudentAccessGateState.ApprovedActive) return
        viewModelScope.launch {
            repository.setCurrentQuestionIndex(attemptId, currentUserId, questionIndex)
        }
    }

    fun submitMockTest(attemptId: String, onSubmitted: (String) -> Unit) {
        if (_accessGateState.value !is StudentAccessGateState.ApprovedActive) return
        val functions = backendFunctions
        if (functions == null) {
            _examActionError.value = "Exam grading service is unavailable."
            return
        }
        if (!inFlightSubmissions.add(attemptId)) return
        _isSubmittingTest.value = true
        _examActionError.value = null
        viewModelScope.launch {
            try {
                if (isGuestSession) {
                    val snapshot = repository.getAttemptSnapshot(attemptId, currentUserId)
                    if (snapshot == null) {
                        _examActionError.value = "Attempt record was not found on this device."
                        return@launch
                    }
                    functions.submitGuestMockTest(
                        testId = snapshot.testId,
                        attemptId = attemptId,
                        answers = snapshot.answers
                    ).onSuccess { result ->
                        val finalized = repository.applyServerSubmittedResult(currentUserId, result)
                        onSubmitted(finalized?.attemptId ?: result.attemptId)
                    }.onFailure { err ->
                        val backendErr = err as? BackendCallException
                        val msg = backendErr?.userMessage
                            ?: "Unable to grade guest attempt right now. Check your connection and retry."
                        _examActionError.value = msg
                    }
                    return@launch
                }

                functions.submitTestAttempt(attemptId)
                    .onSuccess { result ->
                        val finalized = repository.applyServerSubmittedResult(currentUserId, result)
                        _cloudSyncState.value = CloudSyncUiState.Synced
                        onSubmitted(finalized?.attemptId ?: result.attemptId)
                    }
                    .onFailure { err ->
                        val backendErr = err as? BackendCallException
                        when (backendErr?.reason) {
                            BackendErrorReason.FAILED_PRECONDITION -> {
                                val existing = repository.getAttemptSnapshot(attemptId, currentUserId)
                                if (existing?.status == AttemptStatus.COMPLETED) {
                                    onSubmitted(existing.attemptId)
                                } else {
                                    _examActionError.value = backendErr.userMessage
                                    _cloudSyncState.value = CloudSyncUiState.Error(backendErr.userMessage)
                                }
                            }
                            BackendErrorReason.DEADLINE_EXCEEDED -> {
                                val msg = "Time expired. This exam attempt can no longer be submitted."
                                _examActionError.value = msg
                                _cloudSyncState.value = CloudSyncUiState.Error(msg)
                            }
                            BackendErrorReason.UNAVAILABLE -> {
                                val msg = "No internet connection. Your progress is kept in progress; reconnect to submit for grading."
                                _examActionError.value = msg
                                _cloudSyncState.value = CloudSyncUiState.Error(msg)
                            }
                            else -> {
                                val msg = backendErr?.userMessage
                                    ?: "Unable to submit exam right now. Please retry."
                                _examActionError.value = msg
                                _cloudSyncState.value = CloudSyncUiState.Error(msg)
                            }
                        }
                    }
            } finally {
                inFlightSubmissions.remove(attemptId)
                _isSubmittingTest.value = false
            }
        }
    }

    fun savePersonalNote(
        noteId: String? = null,
        courseId: String? = null,
        lessonId: String? = null,
        title: String,
        content: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (isGuestSession) {
            onComplete(false)
            return
        }
        if (_accessGateState.value !is StudentAccessGateState.ApprovedActive) return
        val sync = firestoreSync ?: return
        viewModelScope.launch {
            sync.savePersonalNote(
                userId = currentUserId,
                noteId = noteId,
                courseId = courseId,
                lessonId = lessonId,
                title = title,
                content = content
            ).onSuccess {
                onComplete(true)
            }.onFailure { err ->
                _cloudSyncState.value = CloudSyncUiState.Error(
                    mapSyncErrorMessage(err, "Unable to save note right now.")
                )
                onComplete(false)
            }
        }
    }

    fun deletePersonalNote(noteId: String) {
        if (isGuestSession) return
        if (_accessGateState.value !is StudentAccessGateState.ApprovedActive) return
        val sync = firestoreSync ?: return
        viewModelScope.launch {
            sync.deletePersonalNote(currentUserId, noteId).onFailure { err ->
                _cloudSyncState.value = CloudSyncUiState.Error(
                    mapSyncErrorMessage(err, "Unable to delete note right now.")
                )
            }
        }
    }

    fun observeAttempt(attemptId: String): Flow<TestAttemptWithAnswers?> {
        return _accessGateState.flatMapLatest { gate ->
            if (gate is StudentAccessGateState.ApprovedActive) {
                repository.observeAttempt(attemptId, currentUserId)
            } else {
                flowOf(null)
            }
        }
    }

    fun clearSessionBeforeSignOut() {
        profileJob?.cancel()
        profileJob = null
        cancelProtectedDataStreams()
        _selectedCategory.value = null
        _cloudSyncState.value = CloudSyncUiState.Idle
        _accessGateState.value = StudentAccessGateState.Loading
        _passwordChangeError.value = null
        _isPhoneOtpVerifiedSession.value = false
    }

    private fun mapSyncErrorMessage(error: Throwable, fallback: String): String {
        if (error is BackendCallException) return error.userMessage
        val firestoreException = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return when (firestoreException?.code) {
            FirebaseFirestoreException.Code.UNAVAILABLE,
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
            FirebaseFirestoreException.Code.ABORTED ->
                "Unable to reach cloud sync right now. Check your connection and retry."
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                "Account approval or session verification is required."
            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
                "Cloud service is temporarily busy. Please try again shortly."
            else -> fallback
        }
    }

    class Factory(
        private val repository: LearningRepository,
        private val currentUserId: String,
        private val initialStudent: StudentAccount,
        private val firestoreSync: CloudSyncGateway? = null,
        private val backendFunctions: BackendFunctionsGateway? = null,
        private val initialPhoneOtpVerifiedSession: Boolean = false,
        private val phoneOtpSessionChecker: (suspend () -> Boolean)? = null,
        private val isGuestSession: Boolean = false,
        private val bundledFallbackCatalog: (() -> GuestCatalogResult)? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(AppViewModel::class.java)) {
                return AppViewModel(
                    repository = repository,
                    currentUserId = currentUserId,
                    initialStudent = initialStudent,
                    firestoreSync = firestoreSync,
                    backendFunctions = backendFunctions,
                    initialPhoneOtpVerifiedSession = initialPhoneOtpVerifiedSession,
                    phoneOtpSessionChecker = phoneOtpSessionChecker,
                    isGuestSession = isGuestSession,
                    bundledFallbackCatalog = bundledFallbackCatalog
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }

    private companion object {
        const val TAG = "AppViewModel"
    }
}

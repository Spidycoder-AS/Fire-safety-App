package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthMissingActivityForRecaptchaException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

private const val AUTH_TAG = "StudentAuth"
private val STRICT_E164_REGEX = Regex("^\\+[1-9][0-9]{7,14}$")
private val COUNTRY_CODE_REGEX = Regex("^\\+[1-9][0-9]{0,2}$")

sealed interface PhoneVerificationEvent {
    data class CodeSent(
        val verificationId: String,
        val resendToken: PhoneAuthProvider.ForceResendingToken
    ) : PhoneVerificationEvent

    data class InstantVerified(
        val credential: PhoneAuthCredential
    ) : PhoneVerificationEvent

    data class Failed(
        val userMessage: String
    ) : PhoneVerificationEvent
}

fun normalizeCountryCallingCode(raw: String): String? {
    val digits = raw.trim().filter { it.isDigit() }
    if (digits.isEmpty() || digits.length > 3 || digits.startsWith("0")) {
        return null
    }
    val normalized = "+$digits"
    return if (COUNTRY_CODE_REGEX.matches(normalized)) normalized else null
}

fun normalizePhoneInputToE164(
    countryCodeInput: String,
    phoneInput: String
): String? {
    val trimmed = phoneInput.trim()
    if (trimmed.isEmpty()) return null

    if (trimmed.startsWith("+")) {
        val cleaned = "+" + trimmed.substring(1).filter { it.isDigit() }
        return if (STRICT_E164_REGEX.matches(cleaned)) cleaned else null
    }

    val normalizedCode = normalizeCountryCallingCode(countryCodeInput) ?: return null
    val rawDigits = trimmed.filter { it.isDigit() }
    if (rawDigits.isEmpty()) return null

    val localDigits = if (rawDigits.startsWith("0") && rawDigits.length > 1) {
        rawDigits.substring(1)
    } else {
        rawDigits
    }

    if (normalizedCode == "+91") {
        if (localDigits.length == 10 && localDigits[0] in '1'..'9') {
            return "+91$localDigits"
        }
        if (localDigits.length == 12 && localDigits.startsWith("91") && localDigits[2] in '1'..'9') {
            return "+$localDigits"
        }
        return null
    }

    val candidate = "$normalizedCode$localDigits"
    return if (STRICT_E164_REGEX.matches(candidate)) candidate else null
}

fun sanitizeOtpDigits(raw: String): String = raw.filter { it.isDigit() }.take(6)

fun isValidOtpCode(raw: String): Boolean {
    val trimmed = raw.trim()
    return trimmed.length == 6 && trimmed.all { it.isDigit() }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

internal class PhoneOtpSubmissionGuard {
    private val lock = Any()
    private var exchangeInFlight = false

    val isInFlight: Boolean
        get() = synchronized(lock) { exchangeInFlight }

    fun tryAcquire(): Boolean = synchronized(lock) {
        if (exchangeInFlight) {
            false
        } else {
            exchangeInFlight = true
            true
        }
    }

    fun release() = synchronized(lock) {
        exchangeInFlight = false
    }
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun startPhoneNumberVerification(
    activity: Activity,
    phoneNumberE164: String,
    resendToken: PhoneAuthProvider.ForceResendingToken? = null,
    timeoutSeconds: Long = 60L,
    onEvent: (PhoneVerificationEvent) -> Unit
) {
    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            onEvent(PhoneVerificationEvent.InstantVerified(credential))
        }

        override fun onVerificationFailed(e: FirebaseException) {
            val authCode = (e as? FirebaseAuthException)?.errorCode
            Log.w(
                AUTH_TAG,
                "Phone verification failed: ${e::class.java.simpleName}" +
                    if (authCode != null) " ($authCode)" else ""
            )
            onEvent(PhoneVerificationEvent.Failed(mapPhoneVerificationException(e)))
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken
        ) {
            onEvent(PhoneVerificationEvent.CodeSent(verificationId = verificationId, resendToken = token))
        }
    }

    val auth = Firebase.auth
    auth.useAppLanguage()

    val optionsBuilder = PhoneAuthOptions.newBuilder(auth)
        .setPhoneNumber(phoneNumberE164)
        .setTimeout(timeoutSeconds, TimeUnit.SECONDS)
        .setActivity(activity)
        .setCallbacks(callbacks)

    if (resendToken != null) {
        optionsBuilder.setForceResendingToken(resendToken)
    }

    PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
}

fun createPhoneAuthCredential(verificationId: String, smsCode: String): PhoneAuthCredential =
    PhoneAuthProvider.getCredential(verificationId.trim(), smsCode.trim())

suspend fun signInWithPhoneCredential(credential: PhoneAuthCredential): Result<FirebaseUser> {
    return try {
        val result = Firebase.auth.signInWithCredential(credential).await()
        val user = result.user
        if (user != null) {
            Result.success(user)
        } else {
            Result.failure(
                IllegalStateException("Mobile verification did not produce an active verification session.")
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(AUTH_TAG, "Phone credential sign-in failed: ${e::class.java.simpleName}")
        Result.failure(IllegalStateException(mapPhoneCredentialSignInError(e), e))
    }
}

suspend fun currentSessionHasPhoneOtpVerifiedClaim(forceRefresh: Boolean = false): Boolean {
    return runCatching {
        val user = Firebase.auth.currentUser ?: return@runCatching false
        val tokenResult = user.getIdToken(forceRefresh).await()
        tokenResult.claims["phoneOtpVerified"] == true
    }.getOrDefault(false)
}

internal fun mapPhoneVerificationException(e: Throwable): String {
    return when (e) {
        is FirebaseAuthMissingActivityForRecaptchaException ->
            "Verification check requires an active screen. Please try again."
        is FirebaseTooManyRequestsException ->
            "Too many OTP requests right now. Please wait a few minutes and try again."
        is FirebaseNetworkException ->
            "No internet connection. Check your network and try again."
        is FirebaseAuthInvalidCredentialsException ->
            "Enter a valid mobile number with country code."
        is FirebaseAuthException ->
            mapPhoneAuthErrorCodeOrMessage(e.errorCode, e.message)
        else ->
            mapPlayIntegrityOrRecaptchaMessage(e.message)
                ?: "Unable to send SMS OTP right now. Please try again."
    }
}

internal fun mapPhoneAuthErrorCodeOrMessage(errorCode: String?, rawMessage: String?): String {
    return when (errorCode) {
        "ERROR_INVALID_PHONE_NUMBER" ->
            "Enter a valid mobile number with country code."
        "ERROR_QUOTA_EXCEEDED" ->
            "SMS verification limit reached temporarily. Please try again shortly or sign in with Student ID."
        "ERROR_APP_NOT_AUTHORIZED", "ERROR_OPERATION_NOT_ALLOWED" ->
            "Mobile OTP sign-in is not enabled for this app build. Use Student ID login or contact your administrator."
        "ERROR_MISSING_CLIENT_IDENTIFIER", "ERROR_INVALID_APP_CREDENTIAL" ->
            "App verification could not complete on this device. Update Google Play Store or ensure SHA-256 is registered in Firebase, or sign in with Student ID."
        "ERROR_CAPTCHA_CHECK_FAILED", "ERROR_RECAPTCHA_NOT_ENABLED" ->
            "Browser verification did not complete. Please retry and complete the reCAPTCHA check, or sign in with Student ID."
        "ERROR_WEB_CONTEXT_CANCELED" ->
            "Verification check was cancelled before completion. Tap Send OTP to try again."
        "ERROR_WEB_CONTEXT_ALREADY_PRESENTED" ->
            "A verification window is already open. Complete it or try again in a moment."
        "ERROR_WEB_STORAGE_UNSUPPORTED", "ERROR_WEB_NETWORK_REQUEST_FAILED" ->
            "Browser verification failed. Check your connection or browser settings and try again."
        else ->
            mapPlayIntegrityOrRecaptchaMessage(rawMessage)
                ?: "Unable to send SMS OTP right now. Please check your number or use Student ID login."
    }
}

private fun mapPlayIntegrityOrRecaptchaMessage(rawMessage: String?): String? {
    val msg = rawMessage?.lowercase()?.trim().orEmpty()
    if (msg.isEmpty()) return null
    return when {
        "cannot_bind_to_service" in msg || "integrity api error" in msg || "play store" in msg ->
            "Device Play Integrity service is unavailable (e.g. emulator or outdated Play Store). Complete the browser verification fallback or use Student ID login."
        "recaptcha" in msg || "missing-client-identifier" in msg || "app verification" in msg ->
            "App verification could not complete via Play Integrity or reCAPTCHA. Retry browser verification, ensure SHA-256 is registered in Firebase, or use Student ID login."
        else -> null
    }
}

internal fun mapPhoneCredentialSignInError(e: Throwable?): String {
    if (e is FirebaseAuthException) {
        return when (e.errorCode) {
            "ERROR_INVALID_VERIFICATION_CODE" ->
                "Invalid 6-digit OTP code. Please check the SMS and try again."
            "ERROR_SESSION_EXPIRED" ->
                "This OTP has expired. Tap Resend OTP to receive a new code."
            "ERROR_TOO_MANY_REQUESTS" ->
                "Too many incorrect OTP attempts. Please wait a few minutes and try again."
            "ERROR_USER_DISABLED" ->
                "Your student account has been disabled by an administrator."
            else ->
                "Unable to verify OTP code. Please request a new OTP and try again."
        }
    }
    if (e is FirebaseNetworkException) {
        return "No internet connection. Check your network and try again."
    }
    return e?.localizedMessage?.takeIf { it.isNotBlank() }
        ?: "Unable to verify OTP code. Please try again."
}

suspend fun signInWithStudentCustomToken(customToken: String): Result<FirebaseUser> {
    return try {
        val result = Firebase.auth.signInWithCustomToken(customToken).await()
        val user = result.user
        if (user != null) {
            Result.success(user)
        } else {
            Result.failure(IllegalStateException("Authentication did not return an active student session."))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(AUTH_TAG, "Custom token sign-in failed: ${e::class.java.simpleName}")
        Result.failure(e)
    }
}

fun signOutWithCleanup(
    scope: CoroutineScope,
    onBeforeSignOut: suspend () -> Unit = {},
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                onBeforeSignOut()
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed during pre-signout cleanup: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

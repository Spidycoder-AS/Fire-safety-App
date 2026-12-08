package com.example.data.remote

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

internal fun sanitizeFirestorePathForLog(path: String?): String? {
    if (path.isNullOrBlank()) return null
    return path.replace(Regex("(^|/)users/[^/]+"), "$1users/[redacted]")
}

internal fun sanitizeErrorMessageForLog(message: String?): String {
    if (message.isNullOrBlank()) return "Unknown Firestore error"
    return message
        .replace(Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"), "[redacted-email]")
        .replace(Regex("(^|/|\\s)users/[^/\\s]+"), "$1users/[redacted]")
        .take(240)
}

private fun escapeJsonString(value: String): String {
    val sb = StringBuilder(value.length + 8)
    for (ch in value) {
        when (ch) {
            '\\' -> sb.append("\\\\")
            '"' -> sb.append("\\\"")
            '\n' -> sb.append("\\n")
            '\r' -> sb.append("\\r")
            '\t' -> sb.append("\\t")
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}

internal fun buildFirestoreErrorLogJson(
    exception: Throwable,
    operationType: OperationType,
    path: String?,
    isAuthenticated: Boolean
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val errorType = escapeJsonString(rootError::class.java.simpleName)
    val errorCode = escapeJsonString((rootError as? FirebaseFirestoreException)?.code?.name ?: "UNKNOWN")
    val sanitizedMessage = escapeJsonString(sanitizeErrorMessageForLog(rootError.message ?: rootError.toString()))
    val sanitizedPath = sanitizeFirestorePathForLog(path)
    val pathJson = if (sanitizedPath != null) "\"${escapeJsonString(sanitizedPath)}\"" else "null"

    return buildString {
        append('{')
        append("\"errorType\":\"$errorType\",")
        append("\"errorCode\":\"$errorCode\",")
        append("\"error\":\"$sanitizedMessage\",")
        append("\"operationType\":\"${operationType.value}\",")
        append("\"path\":$pathJson,")
        append("\"isAuthenticated\":$isAuthenticated")
        append('}')
    }
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val isAuthenticated = runCatching { Firebase.auth.currentUser != null }.getOrDefault(false)
    val jsonString = buildFirestoreErrorLogJson(
        exception = exception,
        operationType = operationType,
        path = path,
        isAuthenticated = isAuthenticated
    )
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

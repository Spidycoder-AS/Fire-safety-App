package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.util.LruCache
import com.example.R
import com.example.data.local.BundledChapterCatalog
import com.google.firebase.Firebase
import com.google.firebase.app
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

data class PlayableVideoSource(
    val uri: Uri,
    val headers: Map<String, String> = emptyMap(),
    val isExternalUrl: Boolean = false
)

data class FirebaseStorageResolvedUrl(
    val url: String,
    val headers: Map<String, String> = emptyMap()
)

fun interface FirebaseStorageMediaResolver {
    suspend fun resolveDownloadUrl(storagePathOrGsUri: String): Result<FirebaseStorageResolvedUrl>
}

/**
 * Authenticated Firebase Storage REST resolver (`firebasestorage.googleapis.com/v0`) enforcing
 * Firebase Auth + `storage.rules` for legacy and `gs://` media objects without requiring a
 * separate `firebase-storage` Gradle dependency.
 */
class DefaultFirebaseStorageMediaResolver(
    private val idTokenProvider: FirebaseIdTokenProvider = DefaultFirebaseIdTokenProvider(),
    private val bucketProvider: () -> String? = {
        runCatching { Firebase.app.options.storageBucket }.getOrNull()?.takeIf { it.isNotBlank() }
    },
    private val apiBaseUrl: String = "https://firebasestorage.googleapis.com/v0"
) : FirebaseStorageMediaResolver {

    override suspend fun resolveDownloadUrl(storagePathOrGsUri: String): Result<FirebaseStorageResolvedUrl> =
        withContext(Dispatchers.IO) {
            try {
                val clean = storagePathOrGsUri.trim()
                if (clean.isBlank()) {
                    return@withContext Result.failure(
                        BackendCallException(
                            BackendErrorReason.INVALID_ARGUMENT,
                            "Firebase Storage path is empty."
                        )
                    )
                }

                val (bucket, objectPath) = resolveBucketAndObjectPath(clean)
                    ?: return@withContext Result.failure(
                        BackendCallException(
                            BackendErrorReason.FAILED_PRECONDITION,
                            "Firebase Storage bucket or path is not configured."
                        )
                    )

                val initialToken = idTokenProvider.getIdToken(false)
                    ?: idTokenProvider.getIdToken(true)
                    ?: return@withContext Result.failure(
                        BackendCallException(
                            BackendErrorReason.UNAUTHENTICATED,
                            "Please sign in to access this institute media."
                        )
                    )

                val cleanApiBase = apiBaseUrl.trimEnd('/')
                val objectEndpoint =
                    "$cleanApiBase/b/${encodePathSegment(bucket)}/o/${encodePathSegment(objectPath)}"

                var activeToken = initialToken
                var metaResponse = fetchMetadata(objectEndpoint, activeToken)
                if (metaResponse.statusCode == 401) {
                    val refreshed = idTokenProvider.getIdToken(true)
                    if (!refreshed.isNullOrBlank()) {
                        activeToken = refreshed
                        metaResponse = fetchMetadata(objectEndpoint, activeToken)
                    }
                }

                when (metaResponse.statusCode) {
                    in 200..299 -> {
                        val downloadToken = parseFirstDownloadToken(metaResponse.body)
                        val result = if (!downloadToken.isNullOrBlank()) {
                            FirebaseStorageResolvedUrl(
                                url = "$objectEndpoint?alt=media&token=${encodePathSegment(downloadToken)}",
                                headers = emptyMap()
                            )
                        } else {
                            FirebaseStorageResolvedUrl(
                                url = "$objectEndpoint?alt=media",
                                headers = mapOf("Authorization" to "Firebase $activeToken")
                            )
                        }
                        if (!WorkerBackendApiClient.isAllowedMediaDownloadUrl(result.url)) {
                            Result.failure(
                                BackendCallException(
                                    BackendErrorReason.UNKNOWN,
                                    "Firebase Storage media URL is invalid."
                                )
                            )
                        } else {
                            Result.success(result)
                        }
                    }
                    401 -> Result.failure(
                        BackendCallException(
                            BackendErrorReason.UNAUTHENTICATED,
                            "Session expired. Sign in again to access this media."
                        )
                    )
                    403 -> Result.failure(
                        BackendCallException(
                            BackendErrorReason.PERMISSION_DENIED,
                            "You do not have permission to access this institute media."
                        )
                    )
                    404 -> Result.failure(
                        BackendCallException(
                            BackendErrorReason.NOT_FOUND,
                            "Media file could not be found."
                        )
                    )
                    else -> Result.failure(
                        BackendCallException(
                            BackendErrorReason.UNKNOWN,
                            "Unable to access Firebase Storage media (HTTP ${metaResponse.statusCode})."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                Result.failure(
                    BackendCallException(
                        BackendErrorReason.UNAVAILABLE,
                        "No internet connection. Please reconnect and retry.",
                        e.message.orEmpty(),
                        e
                    )
                )
            } catch (e: Exception) {
                Result.failure(
                    BackendCallException(
                        BackendErrorReason.UNKNOWN,
                        e.message ?: "Unable to resolve Firebase Storage media.",
                        e.message.orEmpty(),
                        e
                    )
                )
            }
        }

    private fun resolveBucketAndObjectPath(raw: String): Pair<String, String>? {
        val gsParsed = AuthenticatedMediaLoader.parseGsStorageUri(raw)
        if (gsParsed != null) {
            return gsParsed
        }
        val cleanObject = raw.trim().trimStart('/')
        if (cleanObject.isBlank() || cleanObject.contains("..") || cleanObject.contains("//")) {
            return null
        }
        val bucket = bucketProvider()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return bucket to cleanObject
    }

    private fun fetchMetadata(objectEndpoint: String, firebaseIdToken: String): WorkerHttpResponse {
        val conn = (URL(objectEndpoint).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            requestMethod = "GET"
            useCaches = false
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Firebase $firebaseIdToken")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            WorkerHttpResponse(statusCode = code, body = body)
        } finally {
            conn.disconnect()
        }
    }

    private fun parseFirstDownloadToken(rawJson: String): String? {
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("{")) return null
        val tokensRaw = runCatching {
            JSONObject(trimmed).optString("downloadTokens", "")
        }.getOrNull().orEmpty()
        return tokensRaw
            .split(',')
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
    }

    private fun encodePathSegment(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}

/**
 * Resolves private institute media across:
 * 1. Direct approved HTTPS / loopback URLs (`videoExternalUrl`, `thumbnailUrl`, or legacy HTTPS URLs),
 * 2. Cloudflare R2 presigned objects via Worker `POST /api/media/presignRead`, and
 * 3. Legacy / `gs://` Firebase Storage objects via authenticated Firebase Storage REST access.
 *
 * Uses app-private `cacheDir` only (zero storage permissions).
 */
object AuthenticatedMediaLoader {
    private const val MAX_PDF_BYTES = 30 * 1024 * 1024
    private const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
    private const val PRESIGNED_CACHE_EXPIRY_BUFFER_MS = 30_000L

    private val R2_COURSE_KEY_REGEX =
        Regex("^courses/([a-zA-Z0-9_-]{1,64})/(videos|pdfs|thumbnails)/([a-zA-Z0-9._-]{1,140})$")
    private val R2_CERTIFICATE_KEY_REGEX =
        Regex("^certificates/([a-zA-Z0-9_-]{1,128})/([a-zA-Z0-9._-]{1,140})$")

    private val bitmapCache = object : LruCache<String, Bitmap>(24) {}
    private val presignedUrlCache = ConcurrentHashMap<String, PresignedMediaReadResult>()

    @Volatile
    private var defaultGatewayInstance: MediaPresignGateway? = null

    @Volatile
    private var configuredGateway: MediaPresignGateway? = null

    @Volatile
    private var defaultFirebaseStorageResolverInstance: FirebaseStorageMediaResolver? = null

    @Volatile
    private var configuredFirebaseStorageResolver: FirebaseStorageMediaResolver? = null

    @Volatile
    private var guestMode: Boolean = false

    @Volatile
    private var appContext: Context? = null

    fun configure(presignGateway: MediaPresignGateway) {
        configuredGateway = presignGateway
    }

    fun configure(
        presignGateway: MediaPresignGateway,
        context: Context
    ) {
        configuredGateway = presignGateway
        appContext = context.applicationContext
    }

    fun configure(
        presignGateway: MediaPresignGateway,
        firebaseStorageResolver: FirebaseStorageMediaResolver?
    ) {
        configuredGateway = presignGateway
        configuredFirebaseStorageResolver = firebaseStorageResolver
    }

    fun setApplicationContext(context: Context) {
        appContext = context.applicationContext
    }

    fun setGuestMode(enabled: Boolean) {
        guestMode = enabled
    }

    internal fun resetForTests() {
        configuredGateway = null
        defaultGatewayInstance = null
        configuredFirebaseStorageResolver = null
        defaultFirebaseStorageResolverInstance = null
        appContext = null
        guestMode = false
        presignedUrlCache.clear()
        bitmapCache.evictAll()
    }

    private fun currentGateway(): MediaPresignGateway {
        configuredGateway?.let { return it }
        defaultGatewayInstance?.let { return it }
        return synchronized(this) {
            configuredGateway
                ?: defaultGatewayInstance
                ?: WorkerBackendApiClient().also { defaultGatewayInstance = it }
        }
    }

    private fun currentFirebaseStorageResolver(): FirebaseStorageMediaResolver {
        configuredFirebaseStorageResolver?.let { return it }
        defaultFirebaseStorageResolverInstance?.let { return it }
        return synchronized(this) {
            configuredFirebaseStorageResolver
                ?: defaultFirebaseStorageResolverInstance
                ?: DefaultFirebaseStorageMediaResolver().also {
                    defaultFirebaseStorageResolverInstance = it
                }
        }
    }

    private fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
    }

    internal fun parseGsStorageUri(raw: String): Pair<String, String>? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("gs://", ignoreCase = true)) return null
        val withoutScheme = trimmed.substring(5)
        val slashIndex = withoutScheme.indexOf('/')
        if (slashIndex <= 0 || slashIndex >= withoutScheme.lastIndex) return null
        val bucket = withoutScheme.substring(0, slashIndex).trim()
        val objectPath = withoutScheme.substring(slashIndex + 1).trim().trimStart('/')
        if (bucket.isBlank() || objectPath.isBlank()) return null
        if (objectPath.contains("..") || objectPath.contains("//")) return null
        return bucket to objectPath
    }

    internal fun isR2CompatibleStoragePath(storagePath: String): Boolean {
        val trimmed = storagePath.trim()
        if (trimmed.length < 5 || trimmed.length > 512) return false
        if (trimmed.startsWith("gs://", ignoreCase = true)) return false
        if (trimmed.startsWith("/") || trimmed.contains("..") || trimmed.contains("//")) return false
        return R2_COURSE_KEY_REGEX.matches(trimmed) || R2_CERTIFICATE_KEY_REGEX.matches(trimmed)
    }

    internal fun isYouTubeUrl(rawUrl: String?): Boolean {
        val trimmed = rawUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        val host = runCatching { URI(trimmed).host?.lowercase() }.getOrNull() ?: return false
        return host == "youtu.be" ||
            host == "youtube.com" ||
            host.endsWith(".youtube.com") ||
            host == "youtube-nocookie.com" ||
            host.endsWith(".youtube-nocookie.com")
    }

    @Suppress("DEPRECATION")
    fun hasActiveInternetConnection(context: Context): Boolean {
        return try {
            val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val activeNetwork = cm.activeNetwork ?: return false
                val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            } else {
                cm.activeNetworkInfo?.isConnected == true
            }
        } catch (_: SecurityException) {
            true
        } catch (_: Exception) {
            true
        }
    }

    internal fun isBundledOrResourceMedia(pathOrUrl: String?): Boolean {
        val trimmed = pathOrUrl?.trim()?.lowercase() ?: return false
        return trimmed.startsWith("bundled://") || trimmed.startsWith("android.resource://")
    }

    private fun resolveBundledRawVideoResId(context: Context?, pathOrUrl: String?): Int? {
        val clean = pathOrUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val ctx = context ?: return null
        return if (clean.equals(BundledChapterCatalog.BUNDLED_TOPIC_1_VIDEO_PATH, ignoreCase = true) ||
            clean.substringAfterLast('/').equals("topic1_safety_low_and_act.mp4", ignoreCase = true)
        ) {
            ctx.resources
                .getIdentifier("topic1_safety_low_and_act", "raw", ctx.packageName)
                .takeIf { it != 0 }
        } else {
            null
        }
    }

    private fun resolveBundledRawPdfResId(pathOrUrl: String?): Int? {
        val clean = pathOrUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val fileName = clean.substringAfterLast('/')
        return if (clean.equals(BundledChapterCatalog.BUNDLED_TOPIC_1_PDF_PATH, ignoreCase = true) ||
            fileName.equals("safety_law_study_notes.pdf", ignoreCase = true)
        ) {
            R.raw.safety_law_study_notes
        } else {
            null
        }
    }

    fun canResolveVideoOffline(
        context: Context,
        storagePath: String?,
        externalUrl: String?
    ): Boolean {
        val cleanExternal = externalUrl?.trim()
        if (cleanExternal != null && cleanExternal.startsWith("android.resource://", ignoreCase = true)) {
            return true
        }
        val cleanPath = storagePath?.trim()
        if (cleanPath != null && (isBundledOrResourceMedia(cleanPath) || resolveBundledRawVideoResId(context, cleanPath) != null)) {
            return true
        }
        return false
    }

    fun canResolvePdfOffline(
        context: Context,
        storagePath: String?
    ): Boolean {
        val cleanPath = storagePath?.trim()?.takeIf { it.isNotBlank() } ?: return false
        if (isBundledOrResourceMedia(cleanPath) || resolveBundledRawPdfResId(cleanPath) != null) {
            return true
        }
        return isPdfCachedOnDevice(context, cleanPath)
    }

    fun isPdfCachedOnDevice(context: Context, storagePath: String): Boolean {
        val cleanPath = storagePath.trim()
        if (cleanPath.isBlank()) return false
        val subdir = if (isValidCertificateStoragePath(cleanPath)) "certificates" else "study_pdfs"
        val targetFile = File(File(context.cacheDir, subdir), "${sha256Hex(cleanPath)}.pdf")
        return targetFile.exists() && targetFile.length() > 0L
    }

    internal fun isValidCertificateStoragePath(storagePath: String): Boolean {
        val cleanPath = storagePath.trim()
        if (cleanPath.startsWith("certificates/")) return true
        val gsObject = parseGsStorageUri(cleanPath)?.second
        if (gsObject != null && gsObject.startsWith("certificates/")) return true
        if (WorkerBackendApiClient.isAllowedMediaDownloadUrl(cleanPath) &&
            cleanPath.contains("certificates", ignoreCase = true)
        ) {
            return true
        }
        return false
    }

    suspend fun resolveSignedMediaUrl(
        storagePath: String,
        forceRefresh: Boolean = false,
        presignGateway: MediaPresignGateway = currentGateway(),
        nowMillisProvider: () -> Long = { System.currentTimeMillis() }
    ): Result<PresignedMediaReadResult> {
        val cleanPath = storagePath.trim()
        if (cleanPath.isBlank()) {
            return Result.failure(IllegalArgumentException("Media storage path is empty."))
        }
        val isGuest = guestMode
        if (isGuest && isValidCertificateStoragePath(cleanPath)) {
            return Result.failure(
                BackendCallException(
                    BackendErrorReason.PERMISSION_DENIED,
                    "Certificates require a signed-in student account."
                )
            )
        }

        val cacheKey = if (isGuest) "guest:$cleanPath" else "auth:$cleanPath"
        val nowMs = nowMillisProvider()
        if (!forceRefresh) {
            val cached = presignedUrlCache[cacheKey]
            if (cached != null && cached.expiresAtMillis - nowMs > PRESIGNED_CACHE_EXPIRY_BUFFER_MS) {
                return Result.success(cached)
            }
        }

        val result = if (isGuest) {
            presignGateway.presignGuestMediaRead(cleanPath)
        } else {
            presignGateway.presignMediaRead(cleanPath)
        }
        return result.mapCatching { presigned ->
            if (!WorkerBackendApiClient.isAllowedMediaDownloadUrl(presigned.url)) {
                throw BackendCallException(
                    BackendErrorReason.UNKNOWN,
                    "Institute media URL returned by server is invalid."
                )
            }
            presignedUrlCache[cacheKey] = presigned
            presigned
        }
    }

    suspend fun resolveCertificateUrl(
        storagePath: String,
        forceRefresh: Boolean = false,
        presignGateway: MediaPresignGateway = currentGateway()
    ): Result<PresignedMediaReadResult> {
        if (guestMode) {
            return Result.failure(
                BackendCallException(
                    BackendErrorReason.PERMISSION_DENIED,
                    "Certificates require a signed-in student account."
                )
            )
        }
        val cleanPath = storagePath.trim()
        if (!isValidCertificateStoragePath(cleanPath)) {
            return Result.failure(
                BackendCallException(
                    BackendErrorReason.INVALID_ARGUMENT,
                    "Invalid certificate storage path."
                )
            )
        }
        return resolveSignedMediaUrl(
            storagePath = cleanPath,
            forceRefresh = forceRefresh,
            presignGateway = presignGateway
        )
    }

    suspend fun resolveFirebaseStorageVideoSource(
        storagePath: String,
        firebaseStorageResolver: FirebaseStorageMediaResolver = currentFirebaseStorageResolver()
    ): Result<PlayableVideoSource> = withContext(Dispatchers.IO) {
        val cleanPath = storagePath.trim()
        if (cleanPath.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("No video source attached."))
        }
        if (WorkerBackendApiClient.isAllowedMediaDownloadUrl(cleanPath)) {
            if (isYouTubeUrl(cleanPath)) {
                return@withContext Result.failure(
                    BackendCallException(
                        BackendErrorReason.INVALID_ARGUMENT,
                        "YouTube links cannot stream inside the native MP4 player."
                    )
                )
            }
            return@withContext Result.success(
                PlayableVideoSource(
                    uri = Uri.parse(cleanPath),
                    headers = emptyMap(),
                    isExternalUrl = true
                )
            )
        }
        firebaseStorageResolver.resolveDownloadUrl(cleanPath).map { resolved ->
            PlayableVideoSource(
                uri = Uri.parse(resolved.url),
                headers = resolved.headers,
                isExternalUrl = false
            )
        }
    }

    suspend fun resolvePlayableVideoSource(
        storagePath: String?,
        externalUrl: String?,
        forceRefresh: Boolean = false,
        presignGateway: MediaPresignGateway = currentGateway(),
        firebaseStorageResolver: FirebaseStorageMediaResolver = currentFirebaseStorageResolver(),
        context: Context? = appContext
    ): Result<PlayableVideoSource> = withContext(Dispatchers.IO) {
        try {
            val resolvedContext = context?.applicationContext ?: appContext
            val rawExternal = externalUrl?.trim()?.takeIf { it.isNotBlank() }
            if (rawExternal != null && rawExternal.startsWith("android.resource://", ignoreCase = true)) {
                return@withContext Result.success(
                    PlayableVideoSource(
                        uri = Uri.parse(rawExternal),
                        headers = emptyMap(),
                        isExternalUrl = false
                    )
                )
            }
            val cleanPath = storagePath?.trim()?.takeIf { it.isNotBlank() }
            val cleanExternal = externalUrl?.trim()?.takeIf {
                WorkerBackendApiClient.isAllowedMediaDownloadUrl(it)
            }
            if (cleanExternal != null && !isYouTubeUrl(cleanExternal)) {
                return@withContext Result.success(
                    PlayableVideoSource(
                        uri = Uri.parse(cleanExternal),
                        headers = emptyMap(),
                        isExternalUrl = true
                    )
                )
            }

            if (cleanPath == null) {
                val message = if (cleanExternal != null && isYouTubeUrl(cleanExternal)) {
                    "YouTube links cannot stream inside the native MP4 player."
                } else {
                    "No video source attached."
                }
                return@withContext Result.failure(
                    BackendCallException(BackendErrorReason.INVALID_ARGUMENT, message)
                )
            }

            if (cleanPath.startsWith("android.resource://", ignoreCase = true)) {
                return@withContext Result.success(
                    PlayableVideoSource(
                        uri = Uri.parse(cleanPath),
                        headers = emptyMap(),
                        isExternalUrl = false
                    )
                )
            }

            if (cleanPath.startsWith("bundled://", ignoreCase = true)) {
                val rawResId = resolveBundledRawVideoResId(resolvedContext, cleanPath)
                if (rawResId != null && resolvedContext != null) {
                    return@withContext Result.success(
                        PlayableVideoSource(
                            uri = Uri.parse("android.resource://${resolvedContext.packageName}/$rawResId"),
                            headers = emptyMap(),
                            isExternalUrl = false
                        )
                    )
                }
                return@withContext Result.failure(
                    BackendCallException(
                        BackendErrorReason.NOT_FOUND,
                        "Bundled lesson video asset is unavailable."
                    )
                )
            }

            if (WorkerBackendApiClient.isAllowedMediaDownloadUrl(cleanPath)) {
                if (isYouTubeUrl(cleanPath)) {
                    return@withContext Result.failure(
                        BackendCallException(
                            BackendErrorReason.INVALID_ARGUMENT,
                            "YouTube links cannot stream inside the native MP4 player."
                        )
                    )
                }
                return@withContext Result.success(
                    PlayableVideoSource(
                        uri = Uri.parse(cleanPath),
                        headers = emptyMap(),
                        isExternalUrl = true
                    )
                )
            }

            // Explicit gs:// URIs and legacy non-R2 relative paths go directly to Firebase Storage.
            if (!isR2CompatibleStoragePath(cleanPath)) {
                return@withContext firebaseStorageResolver.resolveDownloadUrl(cleanPath).map { resolved ->
                    PlayableVideoSource(
                        uri = Uri.parse(resolved.url),
                        headers = resolved.headers,
                        isExternalUrl = false
                    )
                }
            }

            // R2-compatible relative path: try Worker R2 presign first, with Firebase Storage fallback
            // if R2 is unconfigured/fails or the presigned R2 object returns 404.
            val r2Result = resolveSignedMediaUrl(
                storagePath = cleanPath,
                forceRefresh = forceRefresh,
                presignGateway = presignGateway
            )
            if (r2Result.isSuccess) {
                val presigned = r2Result.getOrThrow()
                val existsInR2 = probeR2ObjectExists(presigned.url)
                if (existsInR2 == false) {
                    val firebaseResult = firebaseStorageResolver.resolveDownloadUrl(cleanPath)
                    if (firebaseResult.isSuccess) {
                        val fb = firebaseResult.getOrThrow()
                        return@withContext Result.success(
                            PlayableVideoSource(
                                uri = Uri.parse(fb.url),
                                headers = fb.headers,
                                isExternalUrl = false
                            )
                        )
                    }
                    val fbErr = firebaseResult.exceptionOrNull() as? BackendCallException
                    if (fbErr?.reason != BackendErrorReason.FAILED_PRECONDITION &&
                        !(guestMode && fbErr?.reason == BackendErrorReason.UNAUTHENTICATED)
                    ) {
                        return@withContext Result.failure(
                            firebaseResult.exceptionOrNull()
                                ?: IllegalStateException("Video file not found in storage.")
                        )
                    }
                }
                // R2 SigV4 URLs sign only the Host header; never attach Firebase Bearer tokens to R2 requests.
                return@withContext Result.success(
                    PlayableVideoSource(
                        uri = Uri.parse(presigned.url),
                        headers = emptyMap(),
                        isExternalUrl = false
                    )
                )
            }

            val r2Err = r2Result.exceptionOrNull()!!
            val firebaseFallback = firebaseStorageResolver.resolveDownloadUrl(cleanPath)
            if (firebaseFallback.isSuccess) {
                val fb = firebaseFallback.getOrThrow()
                return@withContext Result.success(
                    PlayableVideoSource(
                        uri = Uri.parse(fb.url),
                        headers = fb.headers,
                        isExternalUrl = false
                    )
                )
            }

            val fbErr = firebaseFallback.exceptionOrNull()
            val fbReason = (fbErr as? BackendCallException)?.reason
            val bundledFallbackResId = resolveBundledRawVideoResId(resolvedContext, cleanPath)
            if (bundledFallbackResId != null && resolvedContext != null) {
                return@withContext Result.success(
                    PlayableVideoSource(
                        uri = Uri.parse("android.resource://${resolvedContext.packageName}/$bundledFallbackResId"),
                        headers = emptyMap(),
                        isExternalUrl = false
                    )
                )
            }
            val selectedError = if (fbReason == BackendErrorReason.FAILED_PRECONDITION ||
                (guestMode && fbReason == BackendErrorReason.UNAUTHENTICATED)
            ) {
                r2Err
            } else {
                val r2Reason = (r2Err as? BackendCallException)?.reason
                if (r2Reason == BackendErrorReason.FAILED_PRECONDITION ||
                    r2Reason == BackendErrorReason.NOT_FOUND ||
                    r2Reason == BackendErrorReason.INVALID_ARGUMENT
                ) {
                    fbErr ?: r2Err
                } else {
                    r2Err
                }
            }
            Result.failure(selectedError)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadPdfToCache(
        context: Context,
        storagePath: String,
        forceRefresh: Boolean = false,
        presignGateway: MediaPresignGateway = currentGateway(),
        firebaseStorageResolver: FirebaseStorageMediaResolver = currentFirebaseStorageResolver()
    ): Result<File> {
        val cleanPath = storagePath.trim()
        val subdir = if (isValidCertificateStoragePath(cleanPath)) "certificates" else "study_pdfs"
        return downloadPdfInternal(
            context = context,
            storagePath = cleanPath,
            cacheSubdir = subdir,
            forceRefresh = forceRefresh,
            presignGateway = presignGateway,
            firebaseStorageResolver = firebaseStorageResolver
        )
    }

    suspend fun downloadCertificatePdfToCache(
        context: Context,
        storagePath: String,
        forceRefresh: Boolean = false,
        presignGateway: MediaPresignGateway = currentGateway(),
        firebaseStorageResolver: FirebaseStorageMediaResolver = currentFirebaseStorageResolver()
    ): Result<File> {
        if (guestMode) {
            return Result.failure(
                BackendCallException(
                    BackendErrorReason.PERMISSION_DENIED,
                    "Certificates require a signed-in student account."
                )
            )
        }
        val cleanPath = storagePath.trim()
        if (!isValidCertificateStoragePath(cleanPath)) {
            return Result.failure(
                BackendCallException(
                    BackendErrorReason.INVALID_ARGUMENT,
                    "Invalid certificate storage path."
                )
            )
        }
        return downloadPdfInternal(
            context = context,
            storagePath = cleanPath,
            cacheSubdir = "certificates",
            forceRefresh = forceRefresh,
            presignGateway = presignGateway,
            firebaseStorageResolver = firebaseStorageResolver
        )
    }

    private suspend fun downloadPdfInternal(
        context: Context,
        storagePath: String,
        cacheSubdir: String,
        forceRefresh: Boolean,
        presignGateway: MediaPresignGateway,
        firebaseStorageResolver: FirebaseStorageMediaResolver
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val cleanPath = storagePath.trim()
            if (cleanPath.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("PDF path is empty."))
            }

            val cacheDir = File(context.cacheDir, cacheSubdir).apply { mkdirs() }
            val safeKey = sha256Hex(cleanPath)
            val targetFile = File(cacheDir, "$safeKey.pdf")
            if (!forceRefresh && targetFile.exists() && targetFile.length() > 0L) {
                return@withContext Result.success(targetFile)
            }

            if (cleanPath.startsWith("bundled://", ignoreCase = true)) {
                val rawResId = resolveBundledRawPdfResId(cleanPath)
                    ?: return@withContext Result.failure(
                        BackendCallException(
                            BackendErrorReason.NOT_FOUND,
                            "Bundled study PDF asset was not found."
                        )
                    )
                return@withContext copyRawResourcePdfToTarget(
                    context = context,
                    rawResId = rawResId,
                    cacheDir = cacheDir,
                    safeKey = safeKey,
                    targetFile = targetFile
                )
            }

            // 1. Direct HTTPS / loopback URL
            if (WorkerBackendApiClient.isAllowedMediaDownloadUrl(cleanPath)) {
                return@withContext downloadFileToTarget(
                    downloadUrl = cleanPath,
                    headers = emptyMap(),
                    cacheDir = cacheDir,
                    safeKey = safeKey,
                    targetFile = targetFile
                )
            }

            // 2. Explicit gs:// URI or legacy non-R2 path -> Firebase Storage only
            if (!isR2CompatibleStoragePath(cleanPath)) {
                val resolved = firebaseStorageResolver.resolveDownloadUrl(cleanPath)
                    .getOrElse { return@withContext Result.failure(it) }
                return@withContext downloadFileToTarget(
                    downloadUrl = resolved.url,
                    headers = resolved.headers,
                    cacheDir = cacheDir,
                    safeKey = safeKey,
                    targetFile = targetFile
                )
            }

            // 3. R2-compatible relative path -> try Worker R2 first (without Authorization headers),
            // and fall back to Firebase Storage if R2 presign fails or R2 returns 404/410.
            var r2Failure: Throwable? = null
            var r2HttpMissingCode: Int? = null
            val r2Presign = resolveSignedMediaUrl(
                storagePath = cleanPath,
                forceRefresh = forceRefresh,
                presignGateway = presignGateway
            )
            if (r2Presign.isSuccess) {
                val presignedUrl = r2Presign.getOrThrow().url
                val downloadAttempt = downloadFileToTarget(
                    downloadUrl = presignedUrl,
                    headers = emptyMap(),
                    cacheDir = cacheDir,
                    safeKey = safeKey,
                    targetFile = targetFile
                )
                if (downloadAttempt.isSuccess) {
                    return@withContext downloadAttempt
                }
                val err = downloadAttempt.exceptionOrNull()!!
                r2Failure = err
                if (err is HttpDownloadStatusException && (err.statusCode == 404 || err.statusCode == 410)) {
                    r2HttpMissingCode = err.statusCode
                } else {
                    // Non-404 HTTP error or corruption on an existing R2 object: only fall back on 403/404.
                    if (err !is HttpDownloadStatusException || err.statusCode != 403) {
                        return@withContext Result.failure(err)
                    }
                    r2HttpMissingCode = err.statusCode
                }
            } else {
                r2Failure = r2Presign.exceptionOrNull()
            }

            val firebaseResolved = firebaseStorageResolver.resolveDownloadUrl(cleanPath)
            if (firebaseResolved.isSuccess) {
                val fb = firebaseResolved.getOrThrow()
                return@withContext downloadFileToTarget(
                    downloadUrl = fb.url,
                    headers = fb.headers,
                    cacheDir = cacheDir,
                    safeKey = safeKey,
                    targetFile = targetFile
                )
            }

            val bundledFallbackResId = resolveBundledRawPdfResId(cleanPath)
            if (bundledFallbackResId != null) {
                val copied = copyRawResourcePdfToTarget(
                    context = context,
                    rawResId = bundledFallbackResId,
                    cacheDir = cacheDir,
                    safeKey = safeKey,
                    targetFile = targetFile
                )
                if (copied.isSuccess) {
                    return@withContext copied
                }
            }

            val fbErr = firebaseResolved.exceptionOrNull()
            val fbReason = (fbErr as? BackendCallException)?.reason
            val finalErr = when {
                fbReason == BackendErrorReason.FAILED_PRECONDITION ||
                    (guestMode && fbReason == BackendErrorReason.UNAUTHENTICATED) ->
                    r2Failure ?: fbErr
                r2HttpMissingCode != null ->
                    fbErr ?: r2Failure!!
                else ->
                    r2Failure ?: fbErr!!
            }
            Result.failure(finalErr)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun copyRawResourcePdfToTarget(
        context: Context,
        rawResId: Int,
        cacheDir: File,
        safeKey: String,
        targetFile: File
    ): Result<File> {
        return try {
            val tempFile = File(cacheDir, "$safeKey.tmp")
            var totalRead = 0
            context.resources.openRawResource(rawResId).use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        totalRead += read
                        if (totalRead > MAX_PDF_BYTES) {
                            error("PDF exceeds maximum supported display size.")
                        }
                        output.write(buffer, 0, read)
                    }
                }
            }
            if (totalRead <= 0) {
                tempFile.delete()
                return Result.failure(IllegalStateException("Bundled PDF file is empty."))
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            Result.success(targetFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun loadCourseThumbnail(
        context: Context,
        thumbnailUrl: String?,
        thumbnailStoragePath: String?,
        presignGateway: MediaPresignGateway = currentGateway(),
        firebaseStorageResolver: FirebaseStorageMediaResolver = currentFirebaseStorageResolver()
    ): Bitmap? = withContext(Dispatchers.IO) {
        val cleanUrl = thumbnailUrl?.trim()?.takeIf { it.isNotBlank() }
        val cleanPath = thumbnailStoragePath?.trim()?.takeIf { it.isNotBlank() }
        val cacheKey = cleanPath ?: cleanUrl ?: return@withContext null

        bitmapCache.get(cacheKey)?.let { return@withContext it }

        val thumbDir = File(context.cacheDir, "course_thumbs").apply { mkdirs() }
        val diskFile = File(thumbDir, "${sha256Hex(cacheKey)}.img")
        if (diskFile.exists() && diskFile.length() > 0L) {
            BitmapFactory.decodeFile(diskFile.absolutePath)?.let { decoded ->
                bitmapCache.put(cacheKey, decoded)
                return@withContext decoded
            }
        }

        if (cleanUrl != null && WorkerBackendApiClient.isAllowedMediaDownloadUrl(cleanUrl)) {
            downloadAndCacheThumbnail(cleanUrl, emptyMap(), cacheKey, diskFile)?.let {
                return@withContext it
            }
        }

        if (cleanPath == null) {
            return@withContext null
        }

        if (WorkerBackendApiClient.isAllowedMediaDownloadUrl(cleanPath)) {
            return@withContext downloadAndCacheThumbnail(cleanPath, emptyMap(), cacheKey, diskFile)
        }

        if (!isR2CompatibleStoragePath(cleanPath)) {
            val fb = firebaseStorageResolver.resolveDownloadUrl(cleanPath).getOrNull()
                ?: return@withContext null
            return@withContext downloadAndCacheThumbnail(fb.url, fb.headers, cacheKey, diskFile)
        }

        val r2Presigned = resolveSignedMediaUrl(
            storagePath = cleanPath,
            forceRefresh = false,
            presignGateway = presignGateway
        ).getOrNull()

        if (r2Presigned != null) {
            val r2Outcome = downloadBytesForThumbnail(r2Presigned.url, emptyMap())
            if (r2Outcome.bitmap != null) {
                runCatching { diskFile.writeBytes(r2Outcome.rawBytes!!) }
                bitmapCache.put(cacheKey, r2Outcome.bitmap)
                return@withContext r2Outcome.bitmap
            }
            if (r2Outcome.httpStatusCode != null &&
                r2Outcome.httpStatusCode != 404 &&
                r2Outcome.httpStatusCode != 410 &&
                r2Outcome.httpStatusCode != 403
            ) {
                return@withContext null
            }
        }

        val fb = firebaseStorageResolver.resolveDownloadUrl(cleanPath).getOrNull()
            ?: return@withContext null
        downloadAndCacheThumbnail(fb.url, fb.headers, cacheKey, diskFile)
    }

    private fun probeR2ObjectExists(presignedGetUrl: String): Boolean? {
        return try {
            val conn = (URL(presignedGetUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
                requestMethod = "GET"
                useCaches = false
                setRequestProperty("Range", "bytes=0-0")
            }
            try {
                when (conn.responseCode) {
                    200, 206, 416 -> true
                    404, 410 -> false
                    else -> null
                }
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun downloadFileToTarget(
        downloadUrl: String,
        headers: Map<String, String>,
        cacheDir: File,
        safeKey: String,
        targetFile: File
    ): Result<File> {
        val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            requestMethod = "GET"
            useCaches = false
            headers.forEach { (key, value) -> setRequestProperty(key, value) }
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                return Result.failure(HttpDownloadStatusException(code, "Unable to load PDF (HTTP $code)."))
            }
            val tempFile = File(cacheDir, "$safeKey.tmp")
            var totalRead = 0
            conn.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        totalRead += read
                        if (totalRead > MAX_PDF_BYTES) {
                            error("PDF exceeds maximum supported display size.")
                        }
                        output.write(buffer, 0, read)
                    }
                }
            }
            if (totalRead <= 0) {
                tempFile.delete()
                return Result.failure(IllegalStateException("Downloaded PDF file is empty."))
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            Result.success(targetFile)
        } catch (e: IOException) {
            Result.failure(
                BackendCallException(
                    BackendErrorReason.UNAVAILABLE,
                    "Offline or connection lost. Connect to the internet and tap Retry.",
                    e.message.orEmpty(),
                    e
                )
            )
        } finally {
            conn.disconnect()
        }
    }

    private data class ThumbnailDownloadOutcome(
        val bitmap: Bitmap? = null,
        val rawBytes: ByteArray? = null,
        val httpStatusCode: Int? = null
    )

    private fun downloadAndCacheThumbnail(
        downloadUrl: String,
        headers: Map<String, String>,
        cacheKey: String,
        diskFile: File
    ): Bitmap? {
        val outcome = downloadBytesForThumbnail(downloadUrl, headers)
        val decoded = outcome.bitmap ?: return null
        runCatching { diskFile.writeBytes(outcome.rawBytes!!) }
        bitmapCache.put(cacheKey, decoded)
        return decoded
    }

    private fun downloadBytesForThumbnail(
        downloadUrl: String,
        headers: Map<String, String>
    ): ThumbnailDownloadOutcome {
        val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            requestMethod = "GET"
            useCaches = false
            headers.forEach { (key, value) -> setRequestProperty(key, value) }
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                return ThumbnailDownloadOutcome(httpStatusCode = code)
            }
            val bytes = conn.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val r = input.read(buf)
                    if (r <= 0) break
                    total += r
                    if (total > MAX_IMAGE_BYTES) return@use null
                    out.write(buf, 0, r)
                }
                out.toByteArray()
            } ?: return ThumbnailDownloadOutcome()

            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: return ThumbnailDownloadOutcome()
            ThumbnailDownloadOutcome(bitmap = decoded, rawBytes = bytes, httpStatusCode = code)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ThumbnailDownloadOutcome()
        } finally {
            conn.disconnect()
        }
    }

    private class HttpDownloadStatusException(
        val statusCode: Int,
        message: String
    ) : IllegalStateException(message)
}

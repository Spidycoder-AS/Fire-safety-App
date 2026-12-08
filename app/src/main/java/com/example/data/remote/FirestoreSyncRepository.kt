package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.LessonProgressEntity
import com.example.data.model.CertificateItem
import com.example.data.model.Course
import com.example.data.model.CourseCategory
import com.example.data.model.CourseModule
import com.example.data.model.LessonItem
import com.example.data.model.LiveClassItem
import com.example.data.model.MockQuestion
import com.example.data.model.MockTest
import com.example.data.model.PdfMaterial
import com.example.data.model.PersonalNote
import com.example.data.model.TestMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.tasks.await

interface CloudSyncGateway {
    suspend fun fetchUserProfileOnce(userId: String): Result<UserProfile?>
    fun observeUserProfile(userId: String): Flow<UserProfile?>
    fun observeLessonProgress(userId: String): Flow<List<RemoteLessonProgress>>
    fun observeTestAttempts(userId: String): Flow<List<RemoteTestAttempt>>
    suspend fun upsertLessonProgress(entity: LessonProgressEntity): Result<Unit>
    suspend fun fetchPublishedCourses(): Result<List<Course>>
    suspend fun fetchPublishedMockTests(): Result<List<MockTest>>
    suspend fun fetchPublishedLiveClasses(): Result<List<LiveClassItem>>
    suspend fun fetchStudentCertificates(userId: String): Result<List<CertificateItem>>
    fun observePublishedCourses(): Flow<List<Course>> = flow {
        fetchPublishedCourses().onSuccess { emit(it) }
    }
    fun observePublishedMockTests(): Flow<List<MockTest>> = flow {
        fetchPublishedMockTests().onSuccess { emit(it) }
    }
    fun observePublishedLiveClasses(): Flow<List<LiveClassItem>> = flow {
        fetchPublishedLiveClasses().onSuccess { emit(it) }
    }
    fun observeStudentCertificates(userId: String): Flow<List<CertificateItem>> = flow {
        fetchStudentCertificates(userId).onSuccess { emit(it) }
    }
    fun observePersonalNotes(userId: String): Flow<List<PersonalNote>>
    suspend fun savePersonalNote(
        userId: String,
        noteId: String?,
        courseId: String?,
        lessonId: String?,
        title: String,
        content: String
    ): Result<String>
    suspend fun deletePersonalNote(userId: String, noteId: String): Result<Unit>
}

@OptIn(ExperimentalCoroutinesApi::class)
class FirestoreSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : CloudSyncGateway {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) {
            "User must be signed in before accessing Firestore."
        }
        return uid
    }

    override suspend fun fetchUserProfileOnce(userId: String): Result<UserProfile?> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user profile fetch." }
            val snap = db.collection("users").document(uid).get().await()
            val profile = snap.toObject(
                UserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile observation." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        null
                    } else {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override fun observeLessonProgress(userId: String): Flow<List<RemoteLessonProgress>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user lesson progress observation." }
        val path = "users/$uid/lesson_progress"
        emitAll(
            db.collection("users").document(uid).collection("lesson_progress")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RemoteLessonProgress::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeTestAttempts(userId: String): Flow<List<RemoteTestAttempt>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user test attempts observation." }
        val path = "users/$uid/test_attempts"
        emitAll(
            db.collection("users").document(uid).collection("test_attempts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RemoteTestAttempt::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun upsertLessonProgress(entity: LessonProgressEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lesson_progress/${entity.lessonId}"
        return try {
            val uid = requireUserId()
            check(uid == entity.studentId) { "Signed-in user mismatch on lesson progress write." }
            require(entity.lessonId.isNotBlank() && entity.courseId.isNotBlank()) {
                "Lesson ID and Course ID must not be blank."
            }
            val docRef = db.collection("users").document(uid)
                .collection("lesson_progress").document(entity.lessonId)
            docPath = docRef.path
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                docRef.update(
                    mapOf(
                        "completed" to entity.isCompleted,
                        "completedAtMillis" to entity.completedAtMillis.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "lessonId" to entity.lessonId.take(64),
                        "courseId" to entity.courseId.take(64),
                        "completed" to entity.isCompleted,
                        "completedAtMillis" to entity.completedAtMillis.coerceAtLeast(0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Loads published courses, their published modules, and published lessons from the named DB.
     * Caller must invoke only for an APPROVED and ACTIVE signed-in student.
     */
    override suspend fun fetchPublishedCourses(): Result<List<Course>> {
        if (auth.currentUser?.uid.isNullOrBlank()) {
            return Result.failure(IllegalStateException("User must be signed in before accessing Firestore."))
        }
        return try {
            requireUserId()
            val courseSnaps = db.collection("courses")
                .whereEqualTo("published", true)
                .get()
                .await()

            val remoteCourses = courseSnaps.toObjects(RemoteCourse::class.java)
                .sortedBy { it.order }

            val courses = coroutineScope {
                remoteCourses.map { remote ->
                    async {
                        val courseId = remote.courseId.ifBlank { remote.id }
                        val courseRef = db.collection("courses").document(courseId)
                        val modulesDeferred = async {
                            runCatching {
                                courseRef.collection("modules")
                                    .whereEqualTo("published", true)
                                    .get()
                                    .await()
                                    .toObjects(RemoteCourseModule::class.java)
                                    .sortedBy { it.order }
                            }.getOrDefault(emptyList())
                        }
                        val lessonsDeferred = async {
                            runCatching {
                                courseRef.collection("lessons")
                                    .whereEqualTo("published", true)
                                    .get()
                                    .await()
                                    .toObjects(RemoteCourseLesson::class.java)
                                    .sortedBy { it.order }
                            }.getOrDefault(emptyList())
                        }

                        val modules = modulesDeferred.await().map { m ->
                            CourseModule(
                                id = m.moduleId.ifBlank { m.id },
                                courseId = m.courseId.ifBlank { courseId },
                                title = m.title,
                                description = m.description,
                                order = m.order
                            )
                        }
                        val lessons = lessonsDeferred.await().mapIndexed { idx, l ->
                            val lessonId = l.lessonId.ifBlank { l.id }
                            val pdfPath = l.pdfStoragePath?.takeIf { it.isNotBlank() }
                            LessonItem(
                                id = lessonId,
                                courseId = l.courseId.ifBlank { courseId },
                                moduleId = l.moduleId,
                                orderNumber = if (l.order > 0) l.order else idx + 1,
                                subjectName = l.subjectName.ifBlank { "Safety Module" },
                                title = l.title,
                                durationLabel = "${l.durationMinutes.coerceAtLeast(1)} min",
                                durationMinutes = l.durationMinutes.coerceAtLeast(1),
                                description = l.description.trim(),
                                videoStoragePath = l.videoStoragePath?.takeIf { it.isNotBlank() },
                                videoExternalUrl = l.videoExternalUrl?.takeIf { it.isNotBlank() },
                                videoReferenceUrl = l.videoReferenceUrl?.takeIf { it.isNotBlank() },
                                pdfStoragePath = pdfPath,
                                pdfMaterial = pdfPath?.let { path ->
                                    PdfMaterial(
                                        id = "pdf_$lessonId",
                                        title = "${l.title} — Study Guide",
                                        fileName = path.substringAfterLast('/'),
                                        pageCount = 0,
                                        summary = "Course study material attached by institute."
                                    )
                                }
                            )
                        }

                        Course(
                            id = courseId,
                            title = remote.title,
                            category = CourseCategory.fromRaw(remote.category),
                            subtitle = remote.subtitle,
                            overview = remote.subtitle,
                            estimatedHours = remote.estimatedHours.ifBlank { "Self-paced" },
                            thumbnailStoragePath = remote.thumbnailStoragePath?.takeIf { it.isNotBlank() },
                            thumbnailUrl = remote.thumbnailUrl?.takeIf { it.isNotBlank() },
                            modules = modules,
                            lessons = lessons
                        )
                    }
                }.awaitAll()
            }
            Result.success(courses)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "courses")
            Result.failure(e)
        }
    }

    /**
     * Loads published mock_tests and student-visible questions from mock_tests/{testId}/questions.
     * NEVER reads mock_tests_keys.
     */
    override suspend fun fetchPublishedMockTests(): Result<List<MockTest>> {
        if (auth.currentUser?.uid.isNullOrBlank()) {
            return Result.failure(IllegalStateException("User must be signed in before accessing Firestore."))
        }
        return try {
            requireUserId()
            val testSnaps = db.collection("mock_tests")
                .whereEqualTo("published", true)
                .get()
                .await()

            val remoteTests = testSnaps.toObjects(RemoteMockTest::class.java)
            val tests = coroutineScope {
                remoteTests.map { remote ->
                    async {
                        val testId = remote.testId.ifBlank { remote.id }
                        val questions = runCatching {
                            db.collection("mock_tests").document(testId)
                                .collection("questions")
                                .orderBy("index", Query.Direction.ASCENDING)
                                .get()
                                .await()
                                .toObjects(RemoteStudentQuestion::class.java)
                                .mapIndexed { idx, q ->
                                    MockQuestion(
                                        id = q.questionId.ifBlank { q.id },
                                        index = if (q.index >= 0) q.index else idx,
                                        prompt = q.prompt,
                                        options = q.options,
                                        topic = q.subjectTag.ifBlank { "Fire & Safety" },
                                        marks = q.marks.coerceAtLeast(1)
                                    )
                                }
                        }.getOrDefault(emptyList())

                        MockTest(
                            id = testId,
                            title = remote.title,
                            description = remote.description,
                            courseId = remote.courseId.takeIf { it.isNotBlank() },
                            mode = if (remote.mode.equals("PRACTICE", ignoreCase = true)) {
                                TestMode.PRACTICE
                            } else {
                                TestMode.EXAM
                            },
                            passingScore = remote.passingScore.coerceAtLeast(0),
                            estimatedMinutes = remote.durationMinutes.coerceAtLeast(1),
                            negativeMarking = remote.negativeMarking.coerceAtLeast(0.0),
                            questionCount = if (questions.isNotEmpty()) questions.size else remote.questionCount,
                            showExplanationsAfterSubmit = remote.showExplanationsAfterSubmit,
                            questions = questions
                        )
                    }
                }.awaitAll()
            }
            Result.success(tests)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "mock_tests")
            Result.failure(e)
        }
    }

    override suspend fun fetchPublishedLiveClasses(): Result<List<LiveClassItem>> {
        if (auth.currentUser?.uid.isNullOrBlank()) {
            return Result.failure(IllegalStateException("User must be signed in before accessing Firestore."))
        }
        return try {
            requireUserId()
            val snaps = db.collection("live_classes")
                .whereEqualTo("published", true)
                .get()
                .await()
            val classes = snaps.toObjects(RemoteLiveClass::class.java)
                .map { item ->
                    LiveClassItem(
                        id = item.classId.ifBlank { item.id },
                        courseId = item.courseId,
                        title = item.title,
                        instructorName = item.instructorName,
                        scheduledAtMillis = item.scheduledAt?.toDate()?.time ?: 0L,
                        durationMinutes = item.durationMinutes.coerceAtLeast(1),
                        meetingUrl = item.meetingUrl
                    )
                }
                .sortedBy { it.scheduledAtMillis }
            Result.success(classes)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "live_classes")
            Result.failure(e)
        }
    }

    override suspend fun fetchStudentCertificates(userId: String): Result<List<CertificateItem>> {
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user certificate fetch." }
            val snaps = db.collection("certificates")
                .whereEqualTo("userId", uid)
                .get()
                .await()
            val certs = snaps.toObjects(RemoteCertificate::class.java)
                .map { c ->
                    CertificateItem(
                        id = c.certificateId.ifBlank { c.id },
                        courseId = c.courseId,
                        courseTitle = c.courseTitle,
                        certificateNumber = c.certificateNumber,
                        storagePath = c.storagePath,
                        issuedAtMillis = c.issuedAt?.toDate()?.time ?: 0L,
                        revoked = c.revoked
                    )
                }
                .sortedByDescending { it.issuedAtMillis }
            Result.success(certs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "certificates")
            Result.failure(e)
        }
    }

    override fun observePublishedCourses(): Flow<List<Course>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("courses")
                .whereEqualTo("published", true)
                .snapshots()
                .mapLatest { courseSnaps ->
                    val remoteCourses = courseSnaps.toObjects(RemoteCourse::class.java)
                        .sortedBy { it.order }
                    coroutineScope {
                        remoteCourses.map { remote ->
                            async {
                                val courseId = remote.courseId.ifBlank { remote.id }
                                val courseRef = db.collection("courses").document(courseId)
                                val modulesDeferred = async {
                                    runCatching {
                                        courseRef.collection("modules")
                                            .whereEqualTo("published", true)
                                            .get()
                                            .await()
                                            .toObjects(RemoteCourseModule::class.java)
                                            .sortedBy { it.order }
                                    }.getOrDefault(emptyList())
                                }
                                val lessonsDeferred = async {
                                    runCatching {
                                        courseRef.collection("lessons")
                                            .whereEqualTo("published", true)
                                            .get()
                                            .await()
                                            .toObjects(RemoteCourseLesson::class.java)
                                            .sortedBy { it.order }
                                    }.getOrDefault(emptyList())
                                }
                                val modules = modulesDeferred.await().map { m ->
                                    CourseModule(
                                        id = m.moduleId.ifBlank { m.id },
                                        courseId = m.courseId.ifBlank { courseId },
                                        title = m.title,
                                        description = m.description,
                                        order = m.order
                                    )
                                }
                                val lessons = lessonsDeferred.await().mapIndexed { idx, l ->
                                    val lessonId = l.lessonId.ifBlank { l.id }
                                    val pdfPath = l.pdfStoragePath?.takeIf { it.isNotBlank() }
                                    LessonItem(
                                        id = lessonId,
                                        courseId = l.courseId.ifBlank { courseId },
                                        moduleId = l.moduleId,
                                        orderNumber = if (l.order > 0) l.order else idx + 1,
                                        subjectName = l.subjectName.ifBlank { "Safety Module" },
                                        title = l.title,
                                        durationLabel = "${l.durationMinutes.coerceAtLeast(1)} min",
                                        durationMinutes = l.durationMinutes.coerceAtLeast(1),
                                        description = l.description.trim(),
                                        videoStoragePath = l.videoStoragePath?.takeIf { it.isNotBlank() },
                                        videoExternalUrl = l.videoExternalUrl?.takeIf { it.isNotBlank() },
                                        videoReferenceUrl = l.videoReferenceUrl?.takeIf { it.isNotBlank() },
                                        pdfStoragePath = pdfPath,
                                        pdfMaterial = pdfPath?.let { path ->
                                            PdfMaterial(
                                                id = "pdf_$lessonId",
                                                title = "${l.title} — Study Guide",
                                                fileName = path.substringAfterLast('/'),
                                                pageCount = 0,
                                                summary = "Course study material attached by institute."
                                            )
                                        }
                                    )
                                }
                                Course(
                                    id = courseId,
                                    title = remote.title,
                                    category = CourseCategory.fromRaw(remote.category),
                                    subtitle = remote.subtitle,
                                    overview = remote.subtitle,
                                    estimatedHours = remote.estimatedHours.ifBlank { "Self-paced" },
                                    thumbnailStoragePath = remote.thumbnailStoragePath?.takeIf { it.isNotBlank() },
                                    thumbnailUrl = remote.thumbnailUrl?.takeIf { it.isNotBlank() },
                                    modules = modules,
                                    lessons = lessons
                                )
                            }
                        }.awaitAll()
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, "courses")
                    }
                    throw error
                }
        )
    }

    override fun observePublishedMockTests(): Flow<List<MockTest>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("mock_tests")
                .whereEqualTo("published", true)
                .snapshots()
                .mapLatest { testSnaps ->
                    val remoteTests = testSnaps.toObjects(RemoteMockTest::class.java)
                    coroutineScope {
                        remoteTests.map { remote ->
                            async {
                                val testId = remote.testId.ifBlank { remote.id }
                                val questions = runCatching {
                                    db.collection("mock_tests").document(testId)
                                        .collection("questions")
                                        .orderBy("index", Query.Direction.ASCENDING)
                                        .get()
                                        .await()
                                        .toObjects(RemoteStudentQuestion::class.java)
                                        .mapIndexed { idx, q ->
                                            MockQuestion(
                                                id = q.questionId.ifBlank { q.id },
                                                index = if (q.index >= 0) q.index else idx,
                                                prompt = q.prompt,
                                                options = q.options,
                                                topic = q.subjectTag.ifBlank { "Fire & Safety" },
                                                marks = q.marks.coerceAtLeast(1)
                                            )
                                        }
                                }.getOrDefault(emptyList())
                                MockTest(
                                    id = testId,
                                    title = remote.title,
                                    description = remote.description,
                                    courseId = remote.courseId.takeIf { it.isNotBlank() },
                                    mode = if (remote.mode.equals("PRACTICE", ignoreCase = true)) {
                                        TestMode.PRACTICE
                                    } else {
                                        TestMode.EXAM
                                    },
                                    passingScore = remote.passingScore.coerceAtLeast(0),
                                    estimatedMinutes = remote.durationMinutes.coerceAtLeast(1),
                                    negativeMarking = remote.negativeMarking.coerceAtLeast(0.0),
                                    questionCount = if (questions.isNotEmpty()) questions.size else remote.questionCount,
                                    showExplanationsAfterSubmit = remote.showExplanationsAfterSubmit,
                                    questions = questions
                                )
                            }
                        }.awaitAll()
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, "mock_tests")
                    }
                    throw error
                }
        )
    }

    override fun observePublishedLiveClasses(): Flow<List<LiveClassItem>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("live_classes")
                .whereEqualTo("published", true)
                .snapshots()
                .map { snaps ->
                    snaps.toObjects(RemoteLiveClass::class.java)
                        .map { item ->
                            LiveClassItem(
                                id = item.classId.ifBlank { item.id },
                                courseId = item.courseId,
                                title = item.title,
                                instructorName = item.instructorName,
                                scheduledAtMillis = item.scheduledAt?.toDate()?.time ?: 0L,
                                durationMinutes = item.durationMinutes.coerceAtLeast(1),
                                meetingUrl = item.meetingUrl
                            )
                        }
                        .sortedBy { it.scheduledAtMillis }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, "live_classes")
                    }
                    throw error
                }
        )
    }

    override fun observeStudentCertificates(userId: String): Flow<List<CertificateItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user certificate observation." }
        emitAll(
            db.collection("certificates")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snaps ->
                    snaps.toObjects(RemoteCertificate::class.java)
                        .map { c ->
                            CertificateItem(
                                id = c.certificateId.ifBlank { c.id },
                                courseId = c.courseId,
                                courseTitle = c.courseTitle,
                                certificateNumber = c.certificateNumber,
                                storagePath = c.storagePath,
                                issuedAtMillis = c.issuedAt?.toDate()?.time ?: 0L,
                                revoked = c.revoked
                            )
                        }
                        .sortedByDescending { it.issuedAtMillis }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, "certificates")
                    }
                    throw error
                }
        )
    }

    override fun observePersonalNotes(userId: String): Flow<List<PersonalNote>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user notes observation." }
        val path = "users/$uid/notes"
        emitAll(
            db.collection("users").document(uid).collection("notes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RemotePersonalNote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { n ->
                        PersonalNote(
                            id = n.noteId.ifBlank { n.id },
                            courseId = n.courseId,
                            lessonId = n.lessonId,
                            title = n.title,
                            content = n.content,
                            updatedAtMillis = n.updatedAt?.toDate()?.time ?: 0L
                        )
                    }.sortedByDescending { it.updatedAtMillis }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun savePersonalNote(
        userId: String,
        noteId: String?,
        courseId: String?,
        lessonId: String?,
        title: String,
        content: String
    ): Result<String> {
        var docPath = "users/$userId/notes"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user note write." }
            val cleanTitle = title.trim().take(120)
            val cleanContent = content.trim().take(10_000)
            require(cleanTitle.isNotEmpty() && cleanContent.isNotEmpty()) {
                "Note title and content must not be blank."
            }
            val notesCol = db.collection("users").document(uid).collection("notes")
            val docRef = if (noteId.isNullOrBlank()) notesCol.document() else notesCol.document(noteId)
            docPath = docRef.path
            val safeCourseId = courseId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
            val safeLessonId = lessonId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
            val existing = if (!noteId.isNullOrBlank()) docRef.get().await() else null
            if (existing != null && existing.exists()) {
                docRef.update(
                    mapOf(
                        "courseId" to safeCourseId,
                        "lessonId" to safeLessonId,
                        "title" to cleanTitle,
                        "content" to cleanContent,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "noteId" to docRef.id,
                        "userId" to uid,
                        "courseId" to safeCourseId,
                        "lessonId" to safeLessonId,
                        "title" to cleanTitle,
                        "content" to cleanContent,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deletePersonalNote(userId: String, noteId: String): Result<Unit> {
        val docPath = "users/$userId/notes/$noteId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user note delete." }
            require(noteId.isNotBlank()) { "Note ID must not be blank." }
            db.collection("users").document(uid).collection("notes").document(noteId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}

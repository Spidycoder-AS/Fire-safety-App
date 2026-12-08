package com.example.data.local

import com.example.data.model.AccountStatus
import com.example.data.model.Announcement
import com.example.data.model.ApprovalStatus
import com.example.data.model.CertificateItem
import com.example.data.model.Course
import com.example.data.model.CourseCategory
import com.example.data.model.CourseModule
import com.example.data.model.DynamicCatalogState
import com.example.data.model.LessonItem
import com.example.data.model.LiveClassItem
import com.example.data.model.MockQuestion
import com.example.data.model.MockTest
import com.example.data.model.PdfMaterial
import com.example.data.model.PdfSection
import com.example.data.model.PersonalNote
import com.example.data.model.StudentAccount
import com.example.data.model.TestMode

/**
 * Dependency-free, pure Kotlin JSON serializer/parser for persisting the student
 * profile and Home catalog snapshot inside Room so the Home screen renders
 * instantaneously across app restarts before live Firestore updates arrive.
 */
object HomeCacheJsonCodec {

    fun encodeStudent(student: StudentAccount): String {
        val sb = StringBuilder(256)
        sb.append('{')
        appendField(sb, "studentId", student.studentId, first = true)
        appendField(sb, "name", student.name)
        appendField(sb, "email", student.email)
        appendField(sb, "userUid", student.userUid)
        appendNullableField(sb, "mobileNumber", student.mobileNumber)
        appendField(sb, "courseTitle", student.courseTitle)
        appendField(sb, "batchLabel", student.batchLabel)
        appendField(sb, "approvalStatus", student.approvalStatus.name)
        appendField(sb, "accountStatus", student.accountStatus.name)
        appendBoolField(sb, "passwordResetRequired", student.passwordResetRequired)
        appendNullableField(sb, "rejectionReason", student.rejectionReason)
        appendNullableField(sb, "disabledReason", student.disabledReason)
        appendNullableField(sb, "suspendedReason", student.suspendedReason)
        appendBoolField(sb, "isProfileLoaded", student.isProfileLoaded)
        appendBoolField(sb, "isGuest", student.isGuest)
        sb.append('}')
        return sb.toString()
    }

    fun decodeStudent(json: String?): StudentAccount? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val obj = JsonParser(json).parseValue() as? Map<*, *> ?: return null
            StudentAccount(
                studentId = obj.str("studentId"),
                name = obj.str("name").ifBlank { "Safety Student" },
                email = obj.str("email"),
                userUid = obj.str("userUid"),
                mobileNumber = obj.optStr("mobileNumber"),
                courseTitle = obj.str("courseTitle").ifBlank { "Fire & Safety Training" },
                batchLabel = obj.str("batchLabel").ifBlank { "Assigned by Institute" },
                approvalStatus = ApprovalStatus.fromRaw(obj.optStr("approvalStatus")),
                accountStatus = AccountStatus.fromRaw(obj.optStr("accountStatus")),
                passwordResetRequired = obj.bool("passwordResetRequired"),
                rejectionReason = obj.optStr("rejectionReason"),
                disabledReason = obj.optStr("disabledReason"),
                suspendedReason = obj.optStr("suspendedReason"),
                isProfileLoaded = obj.bool("isProfileLoaded"),
                isGuest = obj.bool("isGuest")
            )
        }.getOrNull()
    }

    fun encodeCatalog(catalog: DynamicCatalogState): String {
        val sb = StringBuilder(2048)
        sb.append('{')
        sb.append("\"courses\":[")
        catalog.courses.forEachIndexed { i, c ->
            if (i > 0) sb.append(',')
            encodeCourse(sb, c)
        }
        sb.append("],\"mockTests\":[")
        catalog.mockTests.forEachIndexed { i, t ->
            if (i > 0) sb.append(',')
            encodeMockTest(sb, t)
        }
        sb.append("],\"liveClasses\":[")
        catalog.liveClasses.forEachIndexed { i, lc ->
            if (i > 0) sb.append(',')
            encodeLiveClass(sb, lc)
        }
        sb.append("],\"certificates\":[")
        catalog.certificates.forEachIndexed { i, cert ->
            if (i > 0) sb.append(',')
            encodeCertificate(sb, cert)
        }
        sb.append("],\"notes\":[")
        catalog.notes.forEachIndexed { i, note ->
            if (i > 0) sb.append(',')
            encodeNote(sb, note)
        }
        sb.append("],\"announcements\":[")
        catalog.announcements.forEachIndexed { i, ann ->
            if (i > 0) sb.append(',')
            encodeAnnouncement(sb, ann)
        }
        sb.append("]}")
        return sb.toString()
    }

    fun decodeCatalog(json: String?): DynamicCatalogState? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val obj = JsonParser(json).parseValue() as? Map<*, *> ?: return null
            val courses = (obj["courses"] as? List<*>)?.mapNotNull { decodeCourse(it as? Map<*, *>) }.orEmpty()
            val mockTests = (obj["mockTests"] as? List<*>)?.mapNotNull { decodeMockTest(it as? Map<*, *>) }.orEmpty()
            val liveClasses = (obj["liveClasses"] as? List<*>)?.mapNotNull { decodeLiveClass(it as? Map<*, *>) }.orEmpty()
            val certificates = (obj["certificates"] as? List<*>)?.mapNotNull { decodeCertificate(it as? Map<*, *>) }.orEmpty()
            val notes = (obj["notes"] as? List<*>)?.mapNotNull { decodeNote(it as? Map<*, *>) }.orEmpty()
            val announcements = (obj["announcements"] as? List<*>)?.mapNotNull { decodeAnnouncement(it as? Map<*, *>) }.orEmpty()
            DynamicCatalogState(
                isLoading = false,
                courses = courses,
                mockTests = mockTests,
                liveClasses = liveClasses,
                certificates = certificates,
                notes = notes,
                announcements = announcements,
                errorMessage = null
            )
        }.getOrNull()
    }

    private fun encodeCourse(sb: StringBuilder, c: Course) {
        sb.append('{')
        appendField(sb, "id", c.id, first = true)
        appendField(sb, "title", c.title)
        appendField(sb, "category", c.category.name)
        appendField(sb, "instructorName", c.instructorName)
        appendField(sb, "subtitle", c.subtitle)
        appendField(sb, "overview", c.overview)
        appendField(sb, "estimatedHours", c.estimatedHours)
        appendNullableField(sb, "thumbnailStoragePath", c.thumbnailStoragePath)
        appendNullableField(sb, "thumbnailUrl", c.thumbnailUrl)
        appendField(sb, "rating", c.rating)
        appendField(sb, "enrolledLabel", c.enrolledLabel)
        sb.append(",\"modules\":[")
        c.modules.forEachIndexed { idx, m ->
            if (idx > 0) sb.append(',')
            sb.append('{')
            appendField(sb, "id", m.id, first = true)
            appendField(sb, "courseId", m.courseId)
            appendField(sb, "title", m.title)
            appendField(sb, "description", m.description)
            appendIntField(sb, "order", m.order)
            sb.append('}')
        }
        sb.append("],\"lessons\":[")
        c.lessons.forEachIndexed { idx, l ->
            if (idx > 0) sb.append(',')
            encodeLesson(sb, l)
        }
        sb.append("]}")
    }

    private fun decodeCourse(obj: Map<*, *>?): Course? {
        if (obj == null) return null
        val id = obj.str("id").ifBlank { return null }
        val modules = (obj["modules"] as? List<*>)?.mapNotNull { raw ->
            val m = raw as? Map<*, *> ?: return@mapNotNull null
            CourseModule(
                id = m.str("id"),
                courseId = m.str("courseId"),
                title = m.str("title"),
                description = m.str("description"),
                order = m.int("order")
            )
        }.orEmpty()
        val lessons = (obj["lessons"] as? List<*>)?.mapNotNull { decodeLesson(it as? Map<*, *>) }.orEmpty()
        return Course(
            id = id,
            title = obj.str("title"),
            category = CourseCategory.fromRaw(obj.optStr("category")),
            instructorName = obj.str("instructorName"),
            subtitle = obj.str("subtitle"),
            overview = obj.str("overview"),
            estimatedHours = obj.str("estimatedHours"),
            thumbnailStoragePath = obj.optStr("thumbnailStoragePath"),
            thumbnailUrl = obj.optStr("thumbnailUrl"),
            rating = obj.str("rating"),
            enrolledLabel = obj.str("enrolledLabel"),
            modules = modules,
            lessons = lessons
        )
    }

    private fun encodeLesson(sb: StringBuilder, l: LessonItem) {
        sb.append('{')
        appendField(sb, "id", l.id, first = true)
        appendField(sb, "courseId", l.courseId)
        appendField(sb, "moduleId", l.moduleId)
        appendIntField(sb, "orderNumber", l.orderNumber)
        appendField(sb, "subjectName", l.subjectName)
        appendField(sb, "title", l.title)
        appendField(sb, "durationLabel", l.durationLabel)
        appendIntField(sb, "durationMinutes", l.durationMinutes)
        appendField(sb, "instructorName", l.instructorName)
        appendField(sb, "description", l.description)
        sb.append(",\"videoTakeaways\":[")
        l.videoTakeaways.forEachIndexed { idx, item ->
            if (idx > 0) sb.append(',')
            sb.append('"').append(escape(item)).append('"')
        }
        sb.append(']')
        appendNullableField(sb, "videoStoragePath", l.videoStoragePath)
        appendNullableField(sb, "videoExternalUrl", l.videoExternalUrl)
        appendNullableField(sb, "videoReferenceUrl", l.videoReferenceUrl)
        appendNullableField(sb, "pdfStoragePath", l.pdfStoragePath)
        sb.append(",\"pdfMaterial\":")
        val pdf = l.pdfMaterial
        if (pdf == null) {
            sb.append("null")
        } else {
            sb.append('{')
            appendField(sb, "id", pdf.id, first = true)
            appendField(sb, "title", pdf.title)
            appendField(sb, "fileName", pdf.fileName)
            appendIntField(sb, "pageCount", pdf.pageCount)
            appendField(sb, "summary", pdf.summary)
            sb.append(",\"sections\":[")
            pdf.sections.forEachIndexed { sIdx, sec ->
                if (sIdx > 0) sb.append(',')
                sb.append('{')
                appendField(sb, "heading", sec.heading, first = true)
                sb.append(",\"bullets\":[")
                sec.bullets.forEachIndexed { bIdx, b ->
                    if (bIdx > 0) sb.append(',')
                    sb.append('"').append(escape(b)).append('"')
                }
                sb.append("]}")
            }
            sb.append("]}")
        }
        sb.append('}')
    }

    private fun decodeLesson(obj: Map<*, *>?): LessonItem? {
        if (obj == null) return null
        val id = obj.str("id").ifBlank { return null }
        val takeaways = (obj["videoTakeaways"] as? List<*>)?.mapNotNull { it as? String }.orEmpty()
        val pdfObj = obj["pdfMaterial"] as? Map<*, *>
        val pdfMaterial = pdfObj?.let { p ->
            val sections = (p["sections"] as? List<*>)?.mapNotNull { rawSec ->
                val s = rawSec as? Map<*, *> ?: return@mapNotNull null
                PdfSection(
                    heading = s.str("heading"),
                    bullets = (s["bullets"] as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                )
            }.orEmpty()
            PdfMaterial(
                id = p.str("id"),
                title = p.str("title"),
                fileName = p.str("fileName"),
                pageCount = p.int("pageCount"),
                summary = p.str("summary"),
                sections = sections
            )
        }
        return LessonItem(
            id = id,
            courseId = obj.str("courseId"),
            moduleId = obj.str("moduleId"),
            orderNumber = obj.int("orderNumber"),
            subjectName = obj.str("subjectName"),
            title = obj.str("title"),
            durationLabel = obj.str("durationLabel"),
            durationMinutes = obj.int("durationMinutes", defaultValue = 1),
            instructorName = obj.str("instructorName"),
            description = obj.str("description"),
            videoTakeaways = takeaways,
            videoStoragePath = obj.optStr("videoStoragePath"),
            videoExternalUrl = obj.optStr("videoExternalUrl"),
            videoReferenceUrl = obj.optStr("videoReferenceUrl"),
            pdfStoragePath = obj.optStr("pdfStoragePath"),
            pdfMaterial = pdfMaterial
        )
    }

    private fun encodeMockTest(sb: StringBuilder, t: MockTest) {
        sb.append('{')
        appendField(sb, "id", t.id, first = true)
        appendField(sb, "title", t.title)
        appendField(sb, "description", t.description)
        appendNullableField(sb, "courseId", t.courseId)
        appendField(sb, "mode", t.mode.name)
        appendIntField(sb, "passingScore", t.passingScore)
        appendIntField(sb, "estimatedMinutes", t.estimatedMinutes)
        appendDoubleField(sb, "negativeMarking", t.negativeMarking)
        appendIntField(sb, "questionCount", t.questionCount)
        appendBoolField(sb, "showExplanationsAfterSubmit", t.showExplanationsAfterSubmit)
        sb.append(",\"questions\":").append(AttemptJsonCodec.encodeQuestions(t.questions))
        sb.append('}')
    }

    private fun decodeMockTest(obj: Map<*, *>?): MockTest? {
        if (obj == null) return null
        val id = obj.str("id").ifBlank { return null }
        val rawQuestions = obj["questions"] as? List<*>
        val questions = rawQuestions?.mapNotNull { rawQ ->
            val q = rawQ as? Map<*, *> ?: return@mapNotNull null
            MockQuestion(
                id = q.str("id").ifBlank { return@mapNotNull null },
                index = q.int("index"),
                prompt = q.str("prompt"),
                options = (q["options"] as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
                topic = q.str("topic").ifBlank { "Fire & Safety" },
                marks = q.int("marks", defaultValue = 1)
            )
        }.orEmpty()
        val mode = if (obj.str("mode").equals("PRACTICE", ignoreCase = true)) {
            TestMode.PRACTICE
        } else {
            TestMode.EXAM
        }
        return MockTest(
            id = id,
            title = obj.str("title"),
            description = obj.str("description"),
            courseId = obj.optStr("courseId"),
            mode = mode,
            passingScore = obj.int("passingScore", defaultValue = 3),
            estimatedMinutes = obj.int("estimatedMinutes", defaultValue = 10),
            negativeMarking = obj.double("negativeMarking"),
            questionCount = obj.int("questionCount"),
            showExplanationsAfterSubmit = obj.bool("showExplanationsAfterSubmit", defaultValue = true),
            questions = questions
        )
    }

    private fun encodeLiveClass(sb: StringBuilder, lc: LiveClassItem) {
        sb.append('{')
        appendField(sb, "id", lc.id, first = true)
        appendField(sb, "courseId", lc.courseId)
        appendField(sb, "title", lc.title)
        appendField(sb, "instructorName", lc.instructorName)
        appendLongField(sb, "scheduledAtMillis", lc.scheduledAtMillis)
        appendIntField(sb, "durationMinutes", lc.durationMinutes)
        appendField(sb, "meetingUrl", lc.meetingUrl)
        sb.append('}')
    }

    private fun decodeLiveClass(obj: Map<*, *>?): LiveClassItem? {
        if (obj == null) return null
        val id = obj.str("id").ifBlank { return null }
        return LiveClassItem(
            id = id,
            courseId = obj.str("courseId"),
            title = obj.str("title"),
            instructorName = obj.str("instructorName"),
            scheduledAtMillis = obj.long("scheduledAtMillis"),
            durationMinutes = obj.int("durationMinutes", defaultValue = 30),
            meetingUrl = obj.str("meetingUrl")
        )
    }

    private fun encodeCertificate(sb: StringBuilder, c: CertificateItem) {
        sb.append('{')
        appendField(sb, "id", c.id, first = true)
        appendField(sb, "courseId", c.courseId)
        appendField(sb, "courseTitle", c.courseTitle)
        appendField(sb, "certificateNumber", c.certificateNumber)
        appendField(sb, "storagePath", c.storagePath)
        appendLongField(sb, "issuedAtMillis", c.issuedAtMillis)
        appendBoolField(sb, "revoked", c.revoked)
        sb.append('}')
    }

    private fun decodeCertificate(obj: Map<*, *>?): CertificateItem? {
        if (obj == null) return null
        val id = obj.str("id").ifBlank { return null }
        return CertificateItem(
            id = id,
            courseId = obj.str("courseId"),
            courseTitle = obj.str("courseTitle"),
            certificateNumber = obj.str("certificateNumber"),
            storagePath = obj.str("storagePath"),
            issuedAtMillis = obj.long("issuedAtMillis"),
            revoked = obj.bool("revoked")
        )
    }

    private fun encodeNote(sb: StringBuilder, n: PersonalNote) {
        sb.append('{')
        appendField(sb, "id", n.id, first = true)
        appendNullableField(sb, "courseId", n.courseId)
        appendNullableField(sb, "lessonId", n.lessonId)
        appendField(sb, "title", n.title)
        appendField(sb, "content", n.content)
        appendLongField(sb, "updatedAtMillis", n.updatedAtMillis)
        sb.append('}')
    }

    private fun decodeNote(obj: Map<*, *>?): PersonalNote? {
        if (obj == null) return null
        val id = obj.str("id").ifBlank { return null }
        return PersonalNote(
            id = id,
            courseId = obj.optStr("courseId"),
            lessonId = obj.optStr("lessonId"),
            title = obj.str("title"),
            content = obj.str("content"),
            updatedAtMillis = obj.long("updatedAtMillis")
        )
    }

    private fun encodeAnnouncement(sb: StringBuilder, a: Announcement) {
        sb.append('{')
        appendField(sb, "id", a.id, first = true)
        appendField(sb, "title", a.title)
        appendField(sb, "dateLabel", a.dateLabel)
        appendField(sb, "message", a.message)
        appendField(sb, "tag", a.tag)
        sb.append('}')
    }

    private fun decodeAnnouncement(obj: Map<*, *>?): Announcement? {
        if (obj == null) return null
        val id = obj.str("id").ifBlank { return null }
        return Announcement(
            id = id,
            title = obj.str("title"),
            dateLabel = obj.str("dateLabel"),
            message = obj.str("message"),
            tag = obj.str("tag")
        )
    }

    private fun appendField(sb: StringBuilder, key: String, value: String, first: Boolean = false) {
        if (!first) sb.append(',')
        sb.append('"').append(key).append("\":\"").append(escape(value)).append('"')
    }

    private fun appendNullableField(sb: StringBuilder, key: String, value: String?) {
        sb.append(",\"").append(key).append("\":")
        if (value == null) sb.append("null") else sb.append('"').append(escape(value)).append('"')
    }

    private fun appendIntField(sb: StringBuilder, key: String, value: Int) {
        sb.append(",\"").append(key).append("\":").append(value)
    }

    private fun appendLongField(sb: StringBuilder, key: String, value: Long) {
        sb.append(",\"").append(key).append("\":").append(value)
    }

    private fun appendDoubleField(sb: StringBuilder, key: String, value: Double) {
        sb.append(",\"").append(key).append("\":").append(value)
    }

    private fun appendBoolField(sb: StringBuilder, key: String, value: Boolean) {
        sb.append(",\"").append(key).append("\":").append(value)
    }

    private fun Map<*, *>.str(key: String): String = (this[key] as? String).orEmpty()
    private fun Map<*, *>.optStr(key: String): String? = (this[key] as? String)?.takeIf { it.isNotBlank() }
    private fun Map<*, *>.int(key: String, defaultValue: Int = 0): Int = (this[key] as? Number)?.toInt() ?: defaultValue
    private fun Map<*, *>.long(key: String, defaultValue: Long = 0L): Long = (this[key] as? Number)?.toLong() ?: defaultValue
    private fun Map<*, *>.double(key: String, defaultValue: Double = 0.0): Double = (this[key] as? Number)?.toDouble() ?: defaultValue
    private fun Map<*, *>.bool(key: String, defaultValue: Boolean = false): Boolean = (this[key] as? Boolean) ?: defaultValue

    private fun escape(raw: String): String {
        val sb = StringBuilder(raw.length + 8)
        for (ch in raw) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }

    private class JsonParser(private val src: String) {
        private var pos = 0

        fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= src.length) error("Unexpected end of JSON")
            return when (src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't', 'f' -> parseBoolean()
                'n' -> parseNull()
                else -> parseNumber()
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (pos < src.length && src[pos] == '}') {
                pos++
                return map
            }
            while (pos < src.length) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                require(pos < src.length && src[pos] == ':')
                pos++
                map[key] = parseValue()
                skipWhitespace()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                    continue
                }
                if (pos < src.length && src[pos] == '}') {
                    pos++
                    return map
                }
                error("Malformed JSON object")
            }
            error("Unterminated JSON object")
        }

        private fun parseArray(): List<Any?> {
            pos++
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (pos < src.length && src[pos] == ']') {
                pos++
                return list
            }
            while (pos < src.length) {
                list.add(parseValue())
                skipWhitespace()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                    continue
                }
                if (pos < src.length && src[pos] == ']') {
                    pos++
                    return list
                }
                error("Malformed JSON array")
            }
            error("Unterminated JSON array")
        }

        private fun parseString(): String {
            require(src[pos] == '"')
            pos++
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                if (ch == '"') return sb.toString()
                if (ch == '\\') {
                    val esc = src[pos++]
                    when (esc) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'u' -> {
                            val hex = src.substring(pos, pos + 4)
                            pos += 4
                            sb.append(hex.toInt(16).toChar())
                        }
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(ch)
                }
            }
            error("Unterminated JSON string")
        }

        private fun parseBoolean(): Boolean {
            return if (src.startsWith("true", pos)) {
                pos += 4
                true
            } else if (src.startsWith("false", pos)) {
                pos += 5
                false
            } else {
                error("Invalid boolean")
            }
        }

        private fun parseNull(): Any? {
            require(src.startsWith("null", pos))
            pos += 4
            return null
        }

        private fun parseNumber(): Number {
            val start = pos
            while (pos < src.length && src[pos] in "0123456789-+eE.") {
                pos++
            }
            val token = src.substring(start, pos)
            return if ('.' in token || 'e' in token || 'E' in token) {
                token.toDouble()
            } else {
                token.toLong()
            }
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) {
                pos++
            }
        }
    }
}

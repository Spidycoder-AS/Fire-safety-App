package com.example.data.local

import com.example.data.model.GradedQuestionFeedback
import com.example.data.model.MockQuestion

/**
 * Dependency-free, pure Kotlin JSON serializer/parser for caching sanitized
 * question payloads and post-submission server feedback inside Room.
 */
object AttemptJsonCodec {

    fun encodeQuestions(questions: List<MockQuestion>): String {
        if (questions.isEmpty()) return "[]"
        val sb = StringBuilder("[")
        questions.forEachIndexed { idx, q ->
            if (idx > 0) sb.append(',')
            sb.append('{')
            sb.append("\"id\":\"").append(escape(q.id)).append("\",")
            sb.append("\"index\":").append(q.index).append(',')
            sb.append("\"prompt\":\"").append(escape(q.prompt)).append("\",")
            sb.append("\"topic\":\"").append(escape(q.topic)).append("\",")
            sb.append("\"marks\":").append(q.marks).append(',')
            sb.append("\"options\":[")
            q.options.forEachIndexed { optIdx, opt ->
                if (optIdx > 0) sb.append(',')
                sb.append('"').append(escape(opt)).append('"')
            }
            sb.append("]}")
        }
        sb.append(']')
        return sb.toString()
    }

    fun decodeQuestions(json: String?): List<MockQuestion> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val parsed = JsonParser(json).parseValue() as? List<*> ?: return emptyList()
            parsed.mapNotNull { item ->
                val obj = item as? Map<*, *> ?: return@mapNotNull null
                val id = obj["id"] as? String ?: return@mapNotNull null
                val index = (obj["index"] as? Number)?.toInt() ?: 0
                val prompt = obj["prompt"] as? String ?: ""
                val topic = (obj["topic"] as? String).orEmpty().ifBlank { "Fire & Safety" }
                val marks = (obj["marks"] as? Number)?.toInt() ?: 1
                val options = (obj["options"] as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                MockQuestion(
                    id = id,
                    index = index,
                    prompt = prompt,
                    options = options,
                    topic = topic,
                    marks = marks
                )
            }.sortedBy { it.index }
        }.getOrDefault(emptyList())
    }

    fun encodeGradedFeedback(feedback: List<GradedQuestionFeedback>): String {
        if (feedback.isEmpty()) return "[]"
        val sb = StringBuilder("[")
        feedback.forEachIndexed { idx, f ->
            if (idx > 0) sb.append(',')
            sb.append('{')
            sb.append("\"questionIndex\":").append(f.questionIndex).append(',')
            sb.append("\"questionId\":\"").append(escape(f.questionId)).append("\",")
            sb.append("\"selectedOptionIndex\":").append(f.selectedOptionIndex?.toString() ?: "null").append(',')
            sb.append("\"correctOptionIndex\":").append(f.correctOptionIndex).append(',')
            sb.append("\"isCorrect\":").append(f.isCorrect).append(',')
            sb.append("\"explanation\":").append(
                f.explanation?.let { "\"${escape(it)}\"" } ?: "null"
            )
            sb.append('}')
        }
        sb.append(']')
        return sb.toString()
    }

    fun decodeGradedFeedback(json: String?): List<GradedQuestionFeedback> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val parsed = JsonParser(json).parseValue() as? List<*> ?: return emptyList()
            parsed.mapNotNull { item ->
                val obj = item as? Map<*, *> ?: return@mapNotNull null
                val questionIndex = (obj["questionIndex"] as? Number)?.toInt() ?: return@mapNotNull null
                val questionId = obj["questionId"] as? String ?: ""
                val selectedOptionIndex = (obj["selectedOptionIndex"] as? Number)?.toInt()
                val correctOptionIndex = (obj["correctOptionIndex"] as? Number)?.toInt() ?: return@mapNotNull null
                val isCorrect = obj["isCorrect"] as? Boolean ?: false
                val explanation = obj["explanation"] as? String
                GradedQuestionFeedback(
                    questionIndex = questionIndex,
                    questionId = questionId,
                    selectedOptionIndex = selectedOptionIndex,
                    correctOptionIndex = correctOptionIndex,
                    isCorrect = isCorrect,
                    explanation = explanation
                )
            }.sortedBy { it.questionIndex }
        }.getOrDefault(emptyList())
    }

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
            pos++ // '{'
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
                val value = parseValue()
                map[key] = value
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
            pos++ // '['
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

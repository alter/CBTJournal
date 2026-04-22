package com.alter.cbtjournal.domain.usecase

import com.alter.cbtjournal.domain.model.AlternativeThought
import com.alter.cbtjournal.domain.model.AutomaticThought
import com.alter.cbtjournal.domain.model.Emotion
import com.alter.cbtjournal.domain.model.EntryPhase
import com.alter.cbtjournal.domain.model.JournalEntry
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject

data class ParseResult(
    val entry: JournalEntry,
    val error: String? = null,
    val debugDump: String? = null
)

class LlmResponseParser @Inject constructor() {

    private val json = Json { ignoreUnknownKeys = true }

    private fun extractJson(raw: String): String {
        var s = raw.trim()
        s = s.removePrefix("```json").removePrefix("```").trim()
        s = s.removeSuffix("```").trim()
        s = s.trimStart('`').trimEnd('`').trim()
        val firstBrace = s.indexOf('{')
        if (firstBrace < 0) return s
        s = s.substring(firstBrace)

        if (looksDoubleEscaped(s)) {
            s = s
                .replace("\\\"", "\"")
                .replace("\\n", "\n")
                .replace("\\t", "\t")
                .replace("\\r", "\r")
        }

        val balanced = extractFirstBalancedObject(s)
        if (balanced != null) return balanced

        val truncated = truncateAtLastValidPoint(s)
        return repairJson(truncated)
    }

    private fun looksDoubleEscaped(s: String): Boolean {
        val head = s.take(80)
        return head.contains("\\\"") || head.contains("\\n") && !head.contains("\n")
    }

    private fun truncateAtLastValidPoint(input: String): String {
        var inString = false
        var escape = false
        var lastSafe = -1
        var depth = 0
        for (i in input.indices) {
            val c = input[i]
            if (escape) { escape = false; continue }
            if (c == '\\') { escape = true; continue }
            if (c == '"') { inString = !inString; if (!inString) lastSafe = i; continue }
            if (inString) continue
            when (c) {
                '{', '[' -> depth++
                '}', ']' -> { depth--; lastSafe = i }
                ',' -> lastSafe = i - 1
            }
        }
        if (lastSafe < 0) return input
        return input.substring(0, lastSafe + 1)
    }

    private fun extractFirstBalancedObject(input: String): String? {
        var inString = false
        var escape = false
        var depth = 0
        for (i in input.indices) {
            val c = input[i]
            if (escape) { escape = false; continue }
            if (c == '\\') { escape = true; continue }
            if (c == '"') { inString = !inString; continue }
            if (inString) continue
            when (c) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return input.substring(0, i + 1)
                }
            }
        }
        return null
    }

    private fun repairJson(input: String): String {
        val sb = StringBuilder()
        var inString = false
        var escape = false
        var braceDepth = 0
        var bracketDepth = 0
        for (c in input) {
            sb.append(c)
            if (escape) { escape = false; continue }
            if (c == '\\') { escape = true; continue }
            if (c == '"') { inString = !inString; continue }
            if (inString) continue
            when (c) {
                '{' -> braceDepth++
                '}' -> braceDepth--
                '[' -> bracketDepth++
                ']' -> bracketDepth--
            }
        }
        if (inString) sb.append('"')
        var s = sb.toString().trimEnd().trimEnd(',')
        repeat(bracketDepth) { s += "]" }
        repeat(braceDepth) { s += "}" }
        return s
    }

    private fun tryParseJsonObject(cleaned: String): kotlinx.serialization.json.JsonObject {
        return try {
            json.parseToJsonElement(cleaned).jsonObject
        } catch (e: Exception) {
            val unescaped = cleaned
                .replace("\\\"", "\"")
                .replace("\\n", "\n")
                .replace("\\t", "\t")
                .replace("\\\\", "\\")
            json.parseToJsonElement(repairJson(unescaped)).jsonObject
        }
    }

    fun parse(rawText: String, llmJson: String, existingEntry: JournalEntry? = null): ParseResult {
        val cleaned = extractJson(llmJson)
        return try {
            val obj = tryParseJsonObject(cleaned)
            val emotions = runCatching {
                obj["emotions"]?.jsonArray?.mapNotNull { e ->
                    val eo = e.jsonObject
                    val name = eo["name"]?.jsonPrimitive?.content
                    val intensity = runCatching { eo["intensityBefore"]?.jsonPrimitive?.int }.getOrNull() ?: 50
                    if (name.isNullOrBlank()) null else Emotion(name = name, intensityBefore = intensity)
                }
            }.getOrNull() ?: emptyList()
            val automaticThoughts = runCatching {
                obj["automaticThoughts"]?.jsonArray?.mapNotNull { t ->
                    val to = t.jsonObject
                    val text = to["text"]?.jsonPrimitive?.content
                    if (text.isNullOrBlank()) null else AutomaticThought(
                        text = text,
                        isHotThought = runCatching { to["isHotThought"]?.jsonPrimitive?.boolean }.getOrNull() ?: false,
                        beliefRatingBefore = runCatching { to["beliefRating"]?.jsonPrimitive?.int }.getOrNull() ?: 50
                    )
                }
            }.getOrNull() ?: emptyList()
            val evidenceFor = runCatching {
                obj["evidenceFor"]?.jsonArray?.mapNotNull { it.jsonPrimitive?.content?.takeIf { s -> s.isNotBlank() } }
            }.getOrNull() ?: emptyList()
            val evidenceAgainst = runCatching {
                obj["evidenceAgainst"]?.jsonArray?.mapNotNull { it.jsonPrimitive?.content?.takeIf { s -> s.isNotBlank() } }
            }.getOrNull() ?: emptyList()
            val alternativeThoughts = runCatching {
                obj["alternativeThoughts"]?.jsonArray?.mapNotNull { a ->
                    val ao = a.jsonObject
                    val text = ao["text"]?.jsonPrimitive?.content
                    if (text.isNullOrBlank()) null else AlternativeThought(
                        text = text,
                        beliefRating = runCatching { ao["beliefRating"]?.jsonPrimitive?.int }.getOrNull() ?: 50
                    )
                }
            }.getOrNull() ?: emptyList()
            val outcomeEmotions = runCatching {
                obj["outcomeEmotions"]?.jsonArray?.mapNotNull { e ->
                    val eo = e.jsonObject
                    val name = eo["name"]?.jsonPrimitive?.content
                    val intensity = runCatching { eo["intensityBefore"]?.jsonPrimitive?.int }.getOrNull() ?: 50
                    if (name.isNullOrBlank()) null else Emotion(name = name, intensityBefore = intensity)
                }
            }.getOrNull() ?: emptyList()
            val situation = obj["situation"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: rawText
            val base = existingEntry ?: JournalEntry(
                situationDate = System.currentTimeMillis(),
                createdAt = 0, updatedAt = 0,
                situation = rawText,
                rawDictation = rawText,
                phase = EntryPhase.DRAFT
            )
            ParseResult(
                entry = base.copy(
                    situation = situation,
                    rawDictation = rawText,
                    phase = if (situation.isNotBlank()) EntryPhase.PHASE_1_COMPLETE else EntryPhase.DRAFT,
                    emotions = emotions,
                    automaticThoughts = automaticThoughts,
                    evidenceFor = evidenceFor,
                    evidenceAgainst = evidenceAgainst,
                    alternativeThoughts = alternativeThoughts,
                    outcomeEmotions = outcomeEmotions
                )
            )
        } catch (e: Exception) {
            val base = existingEntry ?: JournalEntry(
                situationDate = System.currentTimeMillis(),
                createdAt = 0, updatedAt = 0,
                situation = rawText,
                rawDictation = rawText,
                phase = EntryPhase.DRAFT
            )
            val dump = buildString {
                appendLine("=== ERROR ===")
                appendLine(e.javaClass.simpleName + ": " + (e.message ?: "no message"))
                appendLine()
                appendLine("=== RAW USER TEXT (${rawText.length} chars) ===")
                appendLine(rawText)
                appendLine()
                appendLine("=== RAW LLM RESPONSE (${llmJson.length} chars) ===")
                appendLine(llmJson)
                appendLine()
                appendLine("=== EXTRACTED/CLEANED JSON (${cleaned.length} chars) ===")
                appendLine(cleaned)
                appendLine()
                appendLine("=== STACK TRACE ===")
                appendLine(e.stackTraceToString())
            }
            ParseResult(
                entry = base,
                error = "Парсинг JSON не удался: ${e.message}",
                debugDump = dump
            )
        }
    }
}

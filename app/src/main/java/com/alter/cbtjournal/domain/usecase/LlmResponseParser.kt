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

data class ParseResult(val entry: JournalEntry, val error: String? = null)

class LlmResponseParser @Inject constructor() {

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(rawText: String, llmJson: String, existingEntry: JournalEntry? = null): ParseResult {
        return try {
            val obj = json.parseToJsonElement(llmJson).jsonObject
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
        } catch (_: Exception) {
            val base = existingEntry ?: JournalEntry(
                situationDate = System.currentTimeMillis(),
                createdAt = 0, updatedAt = 0,
                situation = rawText,
                rawDictation = rawText,
                phase = EntryPhase.DRAFT
            )
            ParseResult(
                entry = base,
                error = "Не удалось разобрать ответ модели. Сохранено как черновик."
            )
        }
    }
}

package com.alter.cbtjournal.presentation.dictation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alter.cbtjournal.domain.model.AlternativeThought
import com.alter.cbtjournal.domain.model.AutomaticThought
import com.alter.cbtjournal.domain.model.Emotion
import com.alter.cbtjournal.domain.model.EntryPhase
import com.alter.cbtjournal.domain.model.JournalEntry
import com.alter.cbtjournal.domain.repository.SttRepository
import com.alter.cbtjournal.domain.usecase.CreateEntryFromDictationUseCase
import com.alter.cbtjournal.domain.usecase.StructureTextWithLlmUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject

@HiltViewModel
class DictationViewModel @Inject constructor(
    private val sttRepository: SttRepository,
    private val structureText: StructureTextWithLlmUseCase,
    private val createEntry: CreateEntryFromDictationUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(DictationState())
    val state: StateFlow<DictationState> = _state.asStateFlow()

    private val json = Json { ignoreUnknownKeys = true }

    init {
        viewModelScope.launch {
            sttRepository.isModelReady.collect { ready ->
                _state.update { it.copy(isModelReady = ready) }
            }
        }
        viewModelScope.launch {
            sttRepository.partialResult.collect { text ->
                _state.update { it.copy(partialText = text) }
            }
        }
    }

    fun toggleRecording() {
        viewModelScope.launch {
            if (_state.value.isRecording) {
                try {
                    sttRepository.stopListening()
                    _state.update { it.copy(isRecording = false, finalText = it.partialText) }
                } catch (e: Exception) {
                    _state.update { it.copy(isRecording = false, parseError = e.message ?: "Ошибка остановки записи") }
                }
            } else {
                try {
                    sttRepository.startListening()
                    _state.update { it.copy(isRecording = true, partialText = "", finalText = "") }
                } catch (e: Exception) {
                    _state.update { it.copy(parseError = e.message ?: "Ошибка запуска записи") }
                }
            }
        }
    }

    fun processAndSave() {
        if (_state.value.isProcessing) return
        val rawText = _state.value.finalText.ifBlank { _state.value.partialText }
        if (rawText.isBlank()) return

        viewModelScope.launch {
            _state.update { it.copy(isProcessing = true, parseError = null) }
            try {
                val llmResponse = structureText(rawText)
                val parseResult = parseLlmResponse(rawText, llmResponse)
                val id = createEntry(parseResult.entry)
                if (parseResult.error != null) {
                    _state.update { it.copy(isProcessing = false, savedEntryId = id, parseError = parseResult.error) }
                } else {
                    _state.update { it.copy(isProcessing = false, savedEntryId = id) }
                }
            } catch (e: Exception) {
                val fallbackEntry = JournalEntry(
                    situationDate = System.currentTimeMillis(),
                    createdAt = 0, updatedAt = 0,
                    situation = rawText,
                    rawDictation = rawText,
                    phase = EntryPhase.DRAFT
                )
                val id = createEntry(fallbackEntry)
                _state.update {
                    it.copy(
                        isProcessing = false,
                        savedEntryId = id,
                        parseError = "Не удалось обработать текст. Сохранено как черновик."
                    )
                }
            }
        }
    }

    fun onTextChanged(text: String) {
        _state.update { it.copy(finalText = text) }
    }

    fun onSavedConsumed() {
        _state.update { it.copy(savedEntryId = null) }
    }

    private data class ParseResult(val entry: JournalEntry, val error: String? = null)

    private fun parseLlmResponse(rawText: String, llmJson: String): ParseResult {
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
            ParseResult(
                entry = JournalEntry(
                    situationDate = System.currentTimeMillis(),
                    createdAt = 0, updatedAt = 0,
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
            ParseResult(
                entry = JournalEntry(
                    situationDate = System.currentTimeMillis(),
                    createdAt = 0, updatedAt = 0,
                    situation = rawText,
                    rawDictation = rawText,
                    phase = EntryPhase.DRAFT
                ),
                error = "Не удалось разобрать ответ модели. Сохранено как черновик."
            )
        }
    }

    override fun onCleared() {
        sttRepository.stopRecordingSync()
    }
}

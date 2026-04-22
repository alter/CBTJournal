package com.alter.cbtjournal.presentation.dictation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alter.cbtjournal.data.llm.LlmModelStatus
import com.alter.cbtjournal.domain.model.EntryPhase
import com.alter.cbtjournal.domain.model.JournalEntry
import com.alter.cbtjournal.domain.repository.LlmRepository
import com.alter.cbtjournal.domain.repository.SttRepository
import com.alter.cbtjournal.domain.usecase.CreateEntryFromDictationUseCase
import com.alter.cbtjournal.domain.usecase.LlmResponseParser
import com.alter.cbtjournal.domain.usecase.StructureTextWithLlmUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DictationViewModel @Inject constructor(
    private val sttRepository: SttRepository,
    private val llmRepository: LlmRepository,
    private val structureText: StructureTextWithLlmUseCase,
    private val createEntry: CreateEntryFromDictationUseCase,
    private val llmResponseParser: LlmResponseParser
) : ViewModel() {

    private val _state = MutableStateFlow(DictationState())
    val state: StateFlow<DictationState> = _state.asStateFlow()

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
        viewModelScope.launch {
            llmRepository.modelStatus.collect { status ->
                _state.update {
                    it.copy(
                        isLlmReady = status is LlmModelStatus.Ready,
                        isLlmInitializing = status is LlmModelStatus.Initializing
                    )
                }
            }
        }
        viewModelScope.launch {
            llmRepository.generationProgress.collect { progress ->
                _state.update { it.copy(llmProgress = progress) }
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
            _state.update { it.copy(isProcessing = true, parseError = null, parseDebugDump = null) }
            try {
                val llmResponse = structureText(rawText)
                val parseResult = llmResponseParser.parse(rawText, llmResponse)
                val id = createEntry(parseResult.entry)
                if (parseResult.error != null) {
                    _state.update { it.copy(
                        isProcessing = false,
                        savedEntryId = id,
                        parseError = parseResult.error,
                        parseDebugDump = parseResult.debugDump
                    )}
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
                        parseError = "Не удалось обработать текст. Сохранено как черновик.",
                        parseDebugDump = "=== EXCEPTION ===\n${e.javaClass.name}: ${e.message}\n\n=== STACK TRACE ===\n${e.stackTraceToString()}"
                    )
                }
            }
        }
    }

    fun saveAsDraft() {
        val rawText = _state.value.finalText.ifBlank { _state.value.partialText }
        if (rawText.isBlank()) return
        viewModelScope.launch {
            val entry = JournalEntry(
                situationDate = System.currentTimeMillis(),
                createdAt = 0, updatedAt = 0,
                situation = rawText,
                rawDictation = rawText,
                phase = EntryPhase.DRAFT
            )
            val id = createEntry(entry)
            _state.update { it.copy(savedEntryId = id) }
        }
    }

    fun onTextChanged(text: String) {
        _state.update { it.copy(finalText = text) }
    }

    fun onSavedConsumed() {
        _state.update { it.copy(savedEntryId = null) }
    }

    fun onParseErrorDismissed() {
        _state.update { it.copy(parseError = null, parseDebugDump = null) }
    }

    override fun onCleared() {
        sttRepository.release()
    }
}
